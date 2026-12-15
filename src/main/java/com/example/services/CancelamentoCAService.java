package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.models.CancelamentoCA;
import com.example.models.CentroAprendizagem;
import com.example.models.InscricaoCA;
import com.example.models.StatusInscricao;
import com.example.models.Usuario;

import com.example.repositories.CancelamentoCARepository;
import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.UsuarioRepository;

@Service
public class CancelamentoCAService {

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final LocalTime HORARIO_LIMITE =
            LocalTime.of(17, 0);

    @Autowired
    private CancelamentoCARepository cancelamentoCARepository;

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    // Cancelar ocorrência de CA fixo
    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelarOcorrencia(
            Long caId,
            LocalDate dataAtendimento,
            Authentication authentication) {

        // Buscar usuário com bloqueio
        Usuario usuario = usuarioRepository
                .buscarParaInscricao(authentication.getName());

        if (usuario == null) {
            throw new IllegalArgumentException(
                    "Usuário não encontrado.");
        }

        // Buscar CA com bloqueio
        CentroAprendizagem ca = centroAprendizagemRepository
                .buscarParaInscricao(caId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Centro de Aprendizagem não encontrado."));

        validarPermissao(ca, usuario, authentication);

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        validarCancelamento(ca, dataAtendimento, agora);

        // Registrar cancelamento
        CancelamentoCA cancelamento = new CancelamentoCA();

        cancelamento.setCa(ca);
        cancelamento.setDataAtendimento(dataAtendimento);
        cancelamento.setDataCancelamento(agora);
        cancelamento.setCanceladoPor(usuario);

        cancelamentoCARepository.save(cancelamento);

        cancelarInscricoes(caId, dataAtendimento);
    }

    // Verificar permissão de cancelamento
    private void validarPermissao(
            CentroAprendizagem ca,
            Usuario usuario,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(autoridade ->
                        "ROLE_ADMIN".equals(autoridade.getAuthority()));

        if (!isAdmin
                && !ca.getResponsavel().getId().equals(usuario.getId())) {

            throw new IllegalArgumentException(
                    "Você não possui permissão para cancelar este CA.");
        }
    }

    // Validar cancelamento da ocorrência
    private void validarCancelamento(
            CentroAprendizagem ca,
            LocalDate dataAtendimento,
            LocalDateTime agora) {

        if (!ca.isAtivo()) {
            throw new IllegalArgumentException(
                    "Este CA está desativado.");
        }

        if (dataAtendimento == null) {
            throw new IllegalArgumentException(
                    "Informe a data do atendimento.");
        }

        if (dataAtendimento.getDayOfWeek() != ca.getDiaSemana()) {
            throw new IllegalArgumentException(
                    "A data informada não corresponde ao dia deste CA.");
        }

        // Prazo de cancelamento: 17h do dia anterior
        LocalDateTime prazo = dataAtendimento.minusDays(1)
                .atTime(HORARIO_LIMITE);

        if (agora.isAfter(prazo)) {
            throw new IllegalArgumentException(
                    "O prazo de cancelamento deste atendimento foi encerrado.");
        }

        if (cancelamentoCARepository
                .existsByCaIdAndDataAtendimento(
                        ca.getId(), dataAtendimento)) {

            throw new IllegalArgumentException(
                    "Este atendimento já foi cancelado.");
        }
    }

    // Cancelar inscrições confirmadas da ocorrência
    private void cancelarInscricoes(
            Long caId,
            LocalDate dataAtendimento) {

        List<InscricaoCA> inscricoes = inscricaoCARepository
                .findByCaIdAndDataAtendimentoAndStatus(
                        caId,
                        dataAtendimento,
                        StatusInscricao.CONFIRMADA);

        inscricoes.forEach(inscricao ->
                inscricao.setStatus(StatusInscricao.CANCELADA));

        inscricaoCARepository.saveAll(inscricoes);
    }
}