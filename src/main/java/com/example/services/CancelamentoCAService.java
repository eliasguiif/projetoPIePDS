package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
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

    @Autowired
    private CancelamentoCARepository cancelamentoCARepository;

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;


    // Cancelar uma ocorrencia de CA fixo

    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelarOcorrencia(
            Long caId,
            LocalDate dataAtendimento,
            Authentication authentication) {


        // Buscar usuario responsavel pelo cancelamento

        Usuario usuario = usuarioRepository
                .buscarParaInscricao(authentication.getName());

        if (usuario == null) {

            throw new IllegalArgumentException(
                    "Usuário não encontrado.");

        }


        // Verificar se o usuario e administrador

        boolean isAdmin = authentication
                .getAuthorities()
                .stream()
                .anyMatch(autoridade ->
                        autoridade.getAuthority()
                                .equals("ROLE_ADMIN"));


        // Buscar CA com bloqueio

        CentroAprendizagem ca = centroAprendizagemRepository
                .buscarParaInscricao(caId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Centro de Aprendizagem não encontrado."));


        // Verificar permissao

        if (!isAdmin && !ca.getResponsavel()
                .getId().equals(usuario.getId())) {

            throw new IllegalArgumentException(
                    "Você não possui permissão para cancelar este CA.");

        }


        // Verificar se o CA esta ativo

        if (!ca.isAtivo()) {

            throw new IllegalArgumentException(
                    "Este CA está desativado.");

        }


        // Verificar data informada

        if (dataAtendimento == null) {

            throw new IllegalArgumentException(
                    "Informe a data do atendimento.");

        }


        // Verificar dia da semana

        if (dataAtendimento.getDayOfWeek() != ca.getDiaSemana()) {

            throw new IllegalArgumentException(
                    "A data informada não corresponde ao dia deste CA.");

        }


        // Data e horario atual

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        // Calcular prazo de cancelamento

        LocalDateTime prazoCancelamento = dataAtendimento
                .minusDays(1)
                .atTime(17, 0);


        // Verificar prazo

        if (agora.isAfter(prazoCancelamento)) {

            throw new IllegalArgumentException(
                    "O prazo de cancelamento deste atendimento foi encerrado.");

        }


        // Verificar se a ocorrencia ja foi cancelada

        if (cancelamentoCARepository
                .existsByCaIdAndDataAtendimento(
                        caId,
                        dataAtendimento)) {

            throw new IllegalArgumentException(
                    "Este atendimento já foi cancelado.");

        }


        // Registrar cancelamento

        CancelamentoCA cancelamento = new CancelamentoCA();

        cancelamento.setCa(ca);
        cancelamento.setDataAtendimento(dataAtendimento);
        cancelamento.setDataCancelamento(agora);
        cancelamento.setCanceladoPor(usuario);

        cancelamentoCARepository.save(cancelamento);


        // Buscar inscricoes confirmadas daquela data

        List<InscricaoCA> inscricoes = inscricaoCARepository
                .findByCaIdAndDataAtendimentoAndStatus(
                        caId,
                        dataAtendimento,
                        StatusInscricao.CONFIRMADA);


        // Cancelar todas as inscricoes confirmadas

        for (InscricaoCA inscricao : inscricoes) {

            inscricao.setStatus(StatusInscricao.CANCELADA);

        }


        // Salvar inscricoes canceladas

        inscricaoCARepository.saveAll(inscricoes);

    }

}