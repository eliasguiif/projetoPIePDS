package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import com.example.models.CentroAprendizagem;
import com.example.models.Disciplina;
import com.example.models.InscricaoCA;
import com.example.models.SolicitacaoCA;
import com.example.models.StatusInscricao;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.DisciplinaRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;


@Service
public class SolicitacaoCAService {


    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private DisciplinaRepository disciplinaRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;



    // Cadastrar uma nova solicitacao

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void solicitar(

            String matricula,

            Long disciplinaId,

            LocalDate dataAtendimento,

            LocalTime horaInicio,

            LocalTime horaFim,

            String assunto) {



        // Identificar e bloquear o usuario durante a operacao

        Usuario aluno = usuarioRepository
                .buscarParaInscricao(matricula);


        if (aluno == null) {

            throw new IllegalArgumentException(
                    "Usuário não encontrado.");

        }



        // Validar os campos obrigatorios

        if (disciplinaId == null ||
                dataAtendimento == null ||
                horaInicio == null ||
                horaFim == null) {

            throw new IllegalArgumentException(
                    "Preencha todos os campos obrigatórios.");

        }



        // Buscar a disciplina

        Disciplina disciplina = disciplinaRepository
                .findById(disciplinaId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Disciplina não encontrada."));


        if (!disciplina.isAtivo()) {

            throw new IllegalArgumentException(
                    "Esta disciplina está indisponível.");

        }



        // Validar os horarios

        if (!horaFim.isAfter(horaInicio)) {

            throw new IllegalArgumentException(
                    "O horário de término deve ser posterior "
                    + "ao horário de início.");

        }



        // Validar o prazo da solicitacao

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        LocalDateTime prazo = dataAtendimento
                .minusDays(1)
                .atTime(17, 0);


        if (agora.isAfter(prazo)) {

            throw new IllegalArgumentException(
                    "As solicitações devem ser realizadas "
                    + "até as 17h do dia anterior ao atendimento.");

        }



        // Validar o assunto

        if (assunto == null || assunto.isBlank()) {

            throw new IllegalArgumentException(
                    "Informe o assunto do atendimento.");

        }


        assunto = assunto.trim();


        if (assunto.length() > 1000) {

            throw new IllegalArgumentException(
                    "O assunto deve possuir até 1000 caracteres.");

        }



        // Verificar conflitos com CAs fixos

        List<InscricaoCA> inscricoes =
                inscricaoCARepository
                .findByAlunoIdAndDataAtendimentoAndStatus(

                        aluno.getId(),

                        dataAtendimento,

                        StatusInscricao.CONFIRMADA);



        for (InscricaoCA inscricao : inscricoes) {

            CentroAprendizagem ca = inscricao.getCa();


            boolean conflito =
                    horaInicio.isBefore(ca.getHoraFim())
                    &&
                    horaFim.isAfter(ca.getHoraInicio());


            if (conflito) {

                throw new IllegalArgumentException(
                        "Você já possui um CA confirmado "
                        + "nesse horário.");

            }

        }



        // Verificar conflitos com solicitacoes aceitas

        boolean conflitoAceitas = solicitacaoCARepository
                .existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(

                        aluno.getId(),

                        dataAtendimento,

                        StatusSolicitacao.ACEITA,

                        horaFim,

                        horaInicio);


        if (conflitoAceitas) {

            throw new IllegalArgumentException(
                    "Você já possui outro atendimento "
                    + "confirmado nesse horário.");

        }



        // Verificar conflitos com solicitacoes pendentes

        boolean conflitoPendentes = solicitacaoCARepository
                .existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(

                        aluno.getId(),

                        dataAtendimento,

                        StatusSolicitacao.PENDENTE,

                        horaFim,

                        horaInicio);


        if (conflitoPendentes) {

            throw new IllegalArgumentException(
                    "Você já possui uma solicitação "
                    + "pendente nesse horário.");

        }



        // Criar a solicitacao

        SolicitacaoCA solicitacao = new SolicitacaoCA();


        solicitacao.setAluno(aluno);

        solicitacao.setDisciplina(disciplina);

        solicitacao.setDataAtendimento(dataAtendimento);

        solicitacao.setHoraInicio(horaInicio);

        solicitacao.setHoraFim(horaFim);

        solicitacao.setAssunto(assunto);

        solicitacao.setStatus(StatusSolicitacao.PENDENTE);

        solicitacao.setDataSolicitacao(agora);



        // Salvar no banco de dados

        solicitacaoCARepository.save(solicitacao);


    }
 // Cancelar uma solicitacao

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(Long solicitacaoId, String matricula) {


        // Identificar e bloquear o usuario

        Usuario aluno = usuarioRepository
                .buscarParaInscricao(matricula);


        if (aluno == null) {

            throw new IllegalArgumentException(
                    "Usuário não encontrado.");

        }


        // Buscar e bloquear a solicitacao

        SolicitacaoCA solicitacao = solicitacaoCARepository
                .buscarParaAlteracao(solicitacaoId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Solicitação não encontrada."));


        // Verificar se a solicitacao pertence ao usuario

        if (!solicitacao.getAluno().getId().equals(aluno.getId())) {

            throw new IllegalArgumentException(
                    "Você não pode cancelar esta solicitação.");

        }


        // Verificar se o status permite cancelamento

        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE
                &&
            solicitacao.getStatus() != StatusSolicitacao.ACEITA) {

            throw new IllegalArgumentException(
                    "Esta solicitação não pode ser cancelada.");

        }


        // Data e horario atual

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        // Verificar se o atendimento ja comecou

        LocalDateTime inicioAtendimento = solicitacao
                .getDataAtendimento()
                .atTime(solicitacao.getHoraInicio());


        if (!agora.isBefore(inicioAtendimento)) {

            throw new IllegalArgumentException(
                    "O horário deste atendimento já chegou.");

        }


        // Verificar prazo para solicitacoes aceitas

        if (solicitacao.getStatus() == StatusSolicitacao.ACEITA) {


            LocalDateTime prazo = solicitacao
                    .getDataAtendimento()
                    .minusDays(1)
                    .atTime(17, 0);


            if (agora.isAfter(prazo)) {

                throw new IllegalArgumentException(
                        "O prazo de cancelamento foi encerrado.");

            }

        }


        // Alterar o status

        solicitacao.setStatus(StatusSolicitacao.CANCELADA);


        // Salvar alteracao

        solicitacaoCARepository.save(solicitacao);

    }
}