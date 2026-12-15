package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import com.example.models.StatusSolicitacao;
import com.example.repositories.SolicitacaoCARepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import com.example.repositories.CancelamentoCARepository;
import com.example.models.CentroAprendizagem;
import com.example.models.InscricaoCA;
import com.example.models.StatusInscricao;
import com.example.models.Usuario;

import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.UsuarioRepository;

@Service
public class InscricaoCAService {

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private CancelamentoCARepository cancelamentoCARepository;
    
    // Calcular o proximo atendimento

 // Calcular o proximo atendimento nao cancelado

    public LocalDate calcularProximaData(
            CentroAprendizagem ca,
            LocalDateTime agora) {

        LocalDate hoje = agora.toLocalDate();

        LocalDate proximaData = hoje.with(
                TemporalAdjusters.nextOrSame(ca.getDiaSemana()));


        // Verificar se o atendimento de hoje ja terminou

        if (proximaData.equals(hoje)
                && !agora.toLocalTime().isBefore(ca.getHoraFim())) {

            proximaData = proximaData.plusWeeks(1);

        }


        // Ignorar ocorrencias canceladas

        while (cancelamentoCARepository
                .existsByCaIdAndDataAtendimento(
                        ca.getId(),
                        proximaData)) {

            proximaData = proximaData.plusWeeks(1);

        }

        return proximaData;

    }


    // Realizar inscricao

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void inscrever(
            Long caId,
            String matricula,
            LocalDate dataAtendimento) {


        // Buscar aluno

        Usuario aluno = usuarioRepository
                .buscarParaInscricao(matricula);

        if (aluno == null) {

            throw new IllegalArgumentException(
                    "Usuário não encontrado.");

        }


        // Buscar CA

        CentroAprendizagem ca = centroAprendizagemRepository
                .buscarParaInscricao(caId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Centro de Aprendizagem não encontrado."));


        // Verificar disponibilidade do CA

        if (!ca.isAtivo()
                || !ca.getDisciplina().isAtivo()
                || !ca.getSala().isAtivo()) {

            throw new IllegalArgumentException(
                    "Este CA está indisponível.");

        }


        // Data e horario atual

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


     // Impedir inscricao em ocorrencia cancelada

        if (cancelamentoCARepository
                .existsByCaIdAndDataAtendimento(
                        caId,
                        dataAtendimento)) {

            throw new IllegalArgumentException(
                    "Este atendimento foi cancelado pelo responsável. "
                    + "Atualize a página para consultar a próxima ocorrência.");

        }
        
        // Verificar data do atendimento

        LocalDate proximaData = calcularProximaData(ca, agora);

        if (!proximaData.equals(dataAtendimento)) {

            throw new IllegalArgumentException(
                    "A data do atendimento mudou. Atualize a página.");

        }


        // Verificar prazo

        LocalDateTime prazo = proximaData
                .minusDays(1)
                .atTime(17, 0);

        if (agora.isAfter(prazo)) {

            throw new IllegalArgumentException(
                    "O prazo de inscrição foi encerrado.");

        }


        // Buscar inscricao existente

        InscricaoCA inscricao = inscricaoCARepository
                .findByCaIdAndAlunoIdAndDataAtendimento(
                        caId,
                        aluno.getId(),
                        proximaData)
                .orElse(null);


        // Impedir inscricao duplicada

        if (inscricao != null
                && inscricao.getStatus()
                    == StatusInscricao.CONFIRMADA) {

            throw new IllegalArgumentException(
                    "Você já está inscrito neste atendimento.");

        }


        // Verificar quantidade de vagas

        long inscritos = inscricaoCARepository
                .countByCaIdAndDataAtendimentoAndStatus(
                        caId,
                        proximaData,
                        StatusInscricao.CONFIRMADA);

        if (inscritos >= ca.getLimiteAlunos()) {

            throw new IllegalArgumentException(
                    "Não existem mais vagas disponíveis.");

        }


        // Buscar outros atendimentos do aluno na mesma data

        List<InscricaoCA> outrasInscricoes =
                inscricaoCARepository
                    .findByAlunoIdAndDataAtendimentoAndStatus(
                            aluno.getId(),
                            proximaData,
                            StatusInscricao.CONFIRMADA);


        // Verificar conflitos de horario

        for (InscricaoCA outra : outrasInscricoes) {

            CentroAprendizagem outroCA = outra.getCa();

            boolean conflito =
                    ca.getHoraInicio().isBefore(outroCA.getHoraFim())
                    &&
                    ca.getHoraFim().isAfter(outroCA.getHoraInicio());

            if (conflito) {

                throw new IllegalArgumentException(
                        "Você já possui outro CA nesse horário.");

            }

        }

     // Verificar conflitos com solicitacoes aceitas

        boolean conflitoSolicitacao =
                solicitacaoCARepository
                .existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(

                        aluno.getId(),

                        proximaData,

                        StatusSolicitacao.ACEITA,

                        ca.getHoraFim(),

                        ca.getHoraInicio());


        if (conflitoSolicitacao) {

            throw new IllegalArgumentException(
                    "Você já possui um atendimento solicitado "
                    + "e confirmado nesse horário.");

        }
        // Criar inscricao ou recuperar uma cancelada

        if (inscricao == null) {

            inscricao = new InscricaoCA();

        }

        inscricao.setCa(ca);

        inscricao.setAluno(aluno);

        inscricao.setDataAtendimento(proximaData);

        inscricao.setDataInscricao(agora);

        inscricao.setStatus(StatusInscricao.CONFIRMADA);


        // Salvar no banco

        inscricaoCARepository.save(inscricao);

    }


    // Cancelar inscricao

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(
            Long caId,
            String matricula,
            LocalDate dataAtendimento) {


        Usuario aluno = usuarioRepository
                .buscarParaInscricao(matricula);

        if (aluno == null) {

            throw new IllegalArgumentException(
                    "Usuário não encontrado.");

        }


        centroAprendizagemRepository
                .buscarParaInscricao(caId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Centro de Aprendizagem não encontrado."));


        InscricaoCA inscricao = inscricaoCARepository
                .findByCaIdAndAlunoIdAndDataAtendimento(
                        caId,
                        aluno.getId(),
                        dataAtendimento)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Inscrição não encontrada."));


        if (inscricao.getStatus() != StatusInscricao.CONFIRMADA) {

            throw new IllegalArgumentException(
                    "Esta inscrição já foi cancelada.");

        }


        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        LocalDateTime prazo = dataAtendimento
                .minusDays(1)
                .atTime(17, 0);


        if (agora.isAfter(prazo)) {

            throw new IllegalArgumentException(
                    "O prazo de cancelamento foi encerrado.");

        }


        inscricao.setStatus(StatusInscricao.CANCELADA);

        inscricaoCARepository.save(inscricao);

    }

}