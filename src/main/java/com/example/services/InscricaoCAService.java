package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.models.CentroAprendizagem;
import com.example.models.InscricaoCA;
import com.example.models.StatusInscricao;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.CancelamentoCARepository;
import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;

@Service
public class InscricaoCAService {

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final LocalTime HORARIO_LIMITE =
            LocalTime.of(17, 0);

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

    // Calcular próximo atendimento não cancelado
    public LocalDate calcularProximaData(
            CentroAprendizagem ca,
            LocalDateTime agora) {

        LocalDate hoje = agora.toLocalDate();

        LocalDate proximaData = hoje.with(
                TemporalAdjusters.nextOrSame(ca.getDiaSemana()));

        if (proximaData.equals(hoje)
                && !agora.toLocalTime().isBefore(ca.getHoraFim())) {

            proximaData = proximaData.plusWeeks(1);
        }

        // Ignorar ocorrências canceladas
        while (cancelamentoCARepository
                .existsByCaIdAndDataAtendimento(
                        ca.getId(), proximaData)) {

            proximaData = proximaData.plusWeeks(1);
        }

        return proximaData;
    }

    // Realizar inscrição
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void inscrever(
            Long caId,
            String matricula,
            LocalDate dataAtendimento) {

        Usuario aluno = buscarAluno(matricula);
        CentroAprendizagem ca = buscarCA(caId);

        // Verificar disponibilidade do CA
        if (!ca.isAtivo()
                || !ca.getDisciplina().isAtivo()
                || !ca.getSala().isAtivo()) {

            throw new IllegalArgumentException(
                    "Este CA está indisponível.");
        }

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        // Verificar cancelamento da ocorrência
        if (cancelamentoCARepository
                .existsByCaIdAndDataAtendimento(
                        caId, dataAtendimento)) {

            throw new IllegalArgumentException(
                    "Este atendimento foi cancelado pelo responsável. "
                    + "Atualize a página para consultar a próxima ocorrência.");
        }

        LocalDate proximaData = calcularProximaData(ca, agora);

        if (!proximaData.equals(dataAtendimento)) {
            throw new IllegalArgumentException(
                    "A data do atendimento mudou. Atualize a página.");
        }

        // Verificar prazo de inscrição
        if (agora.isAfter(calcularPrazo(proximaData))) {
            throw new IllegalArgumentException(
                    "O prazo de inscrição foi encerrado.");
        }

        InscricaoCA inscricao = inscricaoCARepository
                .findByCaIdAndAlunoIdAndDataAtendimento(
                        caId,
                        aluno.getId(),
                        proximaData)
                .orElse(null);

        // Impedir inscrição duplicada
        if (inscricao != null
                && inscricao.getStatus() == StatusInscricao.CONFIRMADA) {

            throw new IllegalArgumentException(
                    "Você já está inscrito neste atendimento.");
        }

        // Verificar vagas e conflitos
        validarVagas(ca, proximaData);
        validarConflitos(aluno, ca, proximaData);

        // Criar inscrição ou recuperar uma cancelada
        if (inscricao == null) {
            inscricao = new InscricaoCA();
        }

        inscricao.setCa(ca);
        inscricao.setAluno(aluno);
        inscricao.setDataAtendimento(proximaData);
        inscricao.setDataInscricao(agora);
        inscricao.setStatus(StatusInscricao.CONFIRMADA);

        inscricaoCARepository.save(inscricao);
    }

    // Cancelar inscrição
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(
            Long caId,
            String matricula,
            LocalDate dataAtendimento) {

        Usuario aluno = buscarAluno(matricula);

        buscarCA(caId);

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

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        // Verificar prazo de cancelamento
        if (agora.isAfter(calcularPrazo(dataAtendimento))) {
            throw new IllegalArgumentException(
                    "O prazo de cancelamento foi encerrado.");
        }

        inscricao.setStatus(StatusInscricao.CANCELADA);

        inscricaoCARepository.save(inscricao);
    }

    // Buscar aluno com bloqueio
    private Usuario buscarAluno(String matricula) {

        Usuario aluno = usuarioRepository
                .buscarParaInscricao(matricula);

        if (aluno == null) {
            throw new IllegalArgumentException(
                    "Usuário não encontrado.");
        }

        return aluno;
    }

    // Buscar CA com bloqueio
    private CentroAprendizagem buscarCA(Long caId) {

        return centroAprendizagemRepository
                .buscarParaInscricao(caId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Centro de Aprendizagem não encontrado."));
    }

    // Calcular prazo de inscrição e cancelamento
    private LocalDateTime calcularPrazo(LocalDate dataAtendimento) {

        return dataAtendimento.minusDays(1)
                .atTime(HORARIO_LIMITE);
    }

    // Verificar vagas disponíveis
    private void validarVagas(
            CentroAprendizagem ca,
            LocalDate dataAtendimento) {

        long inscritos = inscricaoCARepository
                .countByCaIdAndDataAtendimentoAndStatus(
                        ca.getId(),
                        dataAtendimento,
                        StatusInscricao.CONFIRMADA);

        if (inscritos >= ca.getLimiteAlunos()) {
            throw new IllegalArgumentException(
                    "Não existem mais vagas disponíveis.");
        }
    }

    // Verificar conflitos de horários
    private void validarConflitos(
            Usuario aluno,
            CentroAprendizagem ca,
            LocalDate dataAtendimento) {

        List<InscricaoCA> outrasInscricoes =
                inscricaoCARepository
                .findByAlunoIdAndDataAtendimentoAndStatus(
                        aluno.getId(),
                        dataAtendimento,
                        StatusInscricao.CONFIRMADA);

        // Conflitos com CAs fixos
        boolean conflitoCA = outrasInscricoes.stream()
                .map(InscricaoCA::getCa)
                .anyMatch(outroCA ->
                        ca.getHoraInicio().isBefore(outroCA.getHoraFim())
                        && ca.getHoraFim().isAfter(outroCA.getHoraInicio()));

        if (conflitoCA) {
            throw new IllegalArgumentException(
                    "Você já possui outro CA nesse horário.");
        }

        // Conflitos com solicitações aceitas
        boolean conflitoSolicitacao = solicitacaoCARepository
                .existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
                        aluno.getId(),
                        dataAtendimento,
                        StatusSolicitacao.ACEITA,
                        ca.getHoraFim(),
                        ca.getHoraInicio());

        if (conflitoSolicitacao) {
            throw new IllegalArgumentException(
                    "Você já possui um atendimento solicitado "
                    + "e confirmado nesse horário.");
        }
    }
}