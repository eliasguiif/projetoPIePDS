package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.ArrayList;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.security.access.prepost.PreAuthorize;

import com.example.models.Sala;
import com.example.models.DisponibilidadeSala;

import com.example.repositories.SalaRepository;
import com.example.repositories.DisponibilidadeSalaRepository;
import com.example.repositories.CentroAprendizagemRepository;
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

	@PersistenceContext
	private EntityManager entityManager;

    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private DisciplinaRepository disciplinaRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private SalaRepository salaRepository;

    @Autowired
    private DisponibilidadeSalaRepository disponibilidadeSalaRepository;

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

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
 // Verificar se uma sala esta disponivel

    private boolean salaDisponivel(
            Sala sala,
            SolicitacaoCA solicitacao) {


        if (!sala.isAtivo()) {

            return false;

        }


        // Verificar os horarios de funcionamento da sala

        List<DisponibilidadeSala> horarios =
                disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(

                        sala.getId(),

                        solicitacao.getDataAtendimento()
                                .getDayOfWeek());


        boolean horarioPermitido = horarios.stream()
                .anyMatch(horario ->

                        !solicitacao.getHoraInicio()
                                .isBefore(horario.getHoraInicio())

                        &&

                        !solicitacao.getHoraFim()
                                .isAfter(horario.getHoraFim()));


        if (!horarioPermitido) {

            return false;

        }


     // Verificar conflitos com CAs fixos na data solicitada

        boolean conflitoCA =
                centroAprendizagemRepository
                .contarConflitosSalaNaData(

                        sala.getId(),

                        solicitacao.getDataAtendimento()
                                .getDayOfWeek(),

                        solicitacao.getHoraFim(),

                        solicitacao.getHoraInicio(),

                        solicitacao.getDataAtendimento()) > 0;


        if (conflitoCA) {

            return false;

        }


        // Verificar conflitos com solicitacoes aceitas

        boolean conflitoSolicitacao =
                solicitacaoCARepository
                .existsBySalaIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(

                        sala.getId(),

                        solicitacao.getDataAtendimento(),

                        StatusSolicitacao.ACEITA,

                        solicitacao.getHoraFim(),

                        solicitacao.getHoraInicio());


        return !conflitoSolicitacao;

    }
 // Buscar salas disponiveis para uma solicitacao

    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(readOnly = true)
    public List<Sala> buscarSalasDisponiveis(
            Long solicitacaoId) {


        SolicitacaoCA solicitacao =
                solicitacaoCARepository
                .findById(solicitacaoId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Solicitação não encontrada."));


        validarSolicitacaoPendente(solicitacao);


        List<Sala> salas =
                salaRepository
                .findByAtivoTrueOrderByNomeAsc();


        List<Sala> salasDisponiveis =
                new ArrayList<>();


        for (Sala sala : salas) {

            if (salaDisponivel(sala, solicitacao)) {

                salasDisponiveis.add(sala);

            }

        }


        return salasDisponiveis;

    }
 // Verificar se a solicitacao ainda pode ser aceita

    private void validarSolicitacaoPendente(
            SolicitacaoCA solicitacao) {


        if (solicitacao.getStatus()
                != StatusSolicitacao.PENDENTE) {

            throw new IllegalArgumentException(
                    "Esta solicitação não está mais pendente.");

        }


        if (!solicitacao.getDisciplina().isAtivo()) {

            throw new IllegalArgumentException(
                    "Esta disciplina está indisponível.");

        }


        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        LocalDateTime inicioAtendimento =
                solicitacao.getDataAtendimento()
                .atTime(solicitacao.getHoraInicio());


        if (!agora.isBefore(inicioAtendimento)) {

            throw new IllegalArgumentException(
                    "O horário deste atendimento já chegou.");

        }

    }
 // Aceitar uma solicitacao de atendimento

    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void aceitar(

            Long solicitacaoId,

            Long salaId,

            String matricula) {


        // Buscar a solicitacao inicialmente

        SolicitacaoCA registro =
                solicitacaoCARepository
                .findById(solicitacaoId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Solicitação não encontrada."));


        // Identificar os usuarios envolvidos

        Usuario professor =
                usuarioRepository.findByMatricula(matricula);


        if (professor == null) {

            throw new IllegalArgumentException(
                    "Usuário não encontrado.");

        }


        Usuario aluno = registro.getAluno();


        // Bloquear os usuarios em ordem de ID

        if (aluno.getId().compareTo(professor.getId()) <= 0) {

            usuarioRepository.buscarParaInscricao(
                    aluno.getMatricula());

            if (!aluno.getId().equals(professor.getId())) {

                usuarioRepository.buscarParaInscricao(
                        professor.getMatricula());

            }

        } else {

            usuarioRepository.buscarParaInscricao(
                    professor.getMatricula());

            usuarioRepository.buscarParaInscricao(
                    aluno.getMatricula());

        }


        // Bloquear a solicitacao

        SolicitacaoCA solicitacao =
                solicitacaoCARepository
                .buscarParaAlteracao(solicitacaoId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Solicitação não encontrada."));


        // Atualizar o estado da entidade apos o bloqueio

        entityManager.refresh(solicitacao);


        validarSolicitacaoPendente(solicitacao);


        // Buscar e bloquear a sala

        Sala sala = salaRepository
                .buscarParaReserva(salaId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Sala não encontrada."));


        if (!salaDisponivel(sala, solicitacao)) {

            throw new IllegalArgumentException(
                    "Esta sala não está mais disponível.");

        }


     // Verificar conflitos do professor na data solicitada

        boolean conflitoProfessorCA =
                centroAprendizagemRepository
                .contarConflitosProfessorNaData(

                        professor.getId(),

                        solicitacao.getDataAtendimento()
                                .getDayOfWeek(),

                        solicitacao.getHoraFim(),

                        solicitacao.getHoraInicio(),

                        solicitacao.getDataAtendimento()) > 0;


        if (conflitoProfessorCA) {

            throw new IllegalArgumentException(
                    "Você possui um CA fixo nesse horário.");

        }


        // Verificar conflitos do professor com
        // outros atendimentos solicitados

        boolean conflitoProfessorSolicitacao =
                solicitacaoCARepository
                .existsByResponsavelIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(

                        professor.getId(),

                        solicitacao.getDataAtendimento(),

                        StatusSolicitacao.ACEITA,

                        solicitacao.getHoraFim(),

                        solicitacao.getHoraInicio());


        if (conflitoProfessorSolicitacao) {

            throw new IllegalArgumentException(
                    "Você já possui outro atendimento nesse horário.");

        }


        // Verificar conflitos do aluno com CAs fixos

        List<InscricaoCA> inscricoes =
                inscricaoCARepository
                .findByAlunoIdAndDataAtendimentoAndStatus(

                        aluno.getId(),

                        solicitacao.getDataAtendimento(),

                        StatusInscricao.CONFIRMADA);


        for (InscricaoCA inscricao : inscricoes) {

            CentroAprendizagem ca = inscricao.getCa();


            boolean conflito =
                    solicitacao.getHoraInicio()
                            .isBefore(ca.getHoraFim())

                    &&

                    solicitacao.getHoraFim()
                            .isAfter(ca.getHoraInicio());


            if (conflito) {

                throw new IllegalArgumentException(
                        "O aluno possui um CA confirmado nesse horário.");

            }

        }


        // Verificar conflitos do aluno com
        // outros atendimentos aceitos

        boolean conflitoAluno =
                solicitacaoCARepository
                .existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(

                        aluno.getId(),

                        solicitacao.getDataAtendimento(),

                        StatusSolicitacao.ACEITA,

                        solicitacao.getHoraFim(),

                        solicitacao.getHoraInicio());


        if (conflitoAluno) {

            throw new IllegalArgumentException(
                    "O aluno já possui outro atendimento nesse horário.");

        }


        // Confirmar o atendimento

        solicitacao.setResponsavel(professor);

        solicitacao.setSala(sala);

        solicitacao.setStatus(StatusSolicitacao.ACEITA);


        solicitacaoCARepository.save(solicitacao);

    }
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recusar(Long solicitacaoId) {

        SolicitacaoCA solicitacao = solicitacaoCARepository
                .buscarParaAlteracao(solicitacaoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Solicitação não encontrada."));

        // Verificar se a solicitacao ainda esta pendente

        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) {

            throw new IllegalArgumentException(
                    "Somente solicitações pendentes podem ser recusadas.");

        }

        // Alterar o status

        solicitacao.setStatus(StatusSolicitacao.RECUSADA);

        solicitacaoCARepository.save(solicitacao);

    }
    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelarAtendimento(
            Long solicitacaoId,
            String matricula,
            boolean isAdmin) {

        // Buscar solicitacao com bloqueio

        SolicitacaoCA solicitacao = solicitacaoCARepository
                .buscarParaAlteracao(solicitacaoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Solicitação não encontrada."));


        // Verificar se o atendimento esta confirmado

        if (solicitacao.getStatus() != StatusSolicitacao.ACEITA) {

            throw new IllegalArgumentException(
                    "Este atendimento não está confirmado.");

        }


        // Verificar permissao do usuario

        if (!isAdmin && (
                solicitacao.getResponsavel() == null
                || !solicitacao.getResponsavel()
                        .getMatricula().equals(matricula))) {

            throw new IllegalArgumentException(
                    "Você não possui permissão para cancelar este atendimento.");

        }


        // Data e horario atual

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        // Calcular prazo de cancelamento

        LocalDateTime prazoCancelamento = solicitacao
                .getDataAtendimento()
                .minusDays(1)
                .atTime(17, 0);


        // Verificar prazo

        if (agora.isAfter(prazoCancelamento)) {

            throw new IllegalArgumentException(
                    "O prazo de cancelamento deste atendimento foi encerrado.");

        }


        // Remover professor responsavel

        solicitacao.setResponsavel(null);


        // Liberar sala

        solicitacao.setSala(null);


        // Retornar solicitacao para pendente

        solicitacao.setStatus(StatusSolicitacao.PENDENTE);


        // Salvar alteracoes

        solicitacaoCARepository.save(solicitacao);

    }
}