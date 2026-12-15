package com.example.controllers;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.models.Sala;
import com.example.models.SolicitacaoCA;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;

import com.example.services.SolicitacaoCAService;

@Controller
@RequestMapping("/solicitacoes")
@PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
public class SolicitacoesController {

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final LocalTime HORARIO_LIMITE =
            LocalTime.of(17, 0);

    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private SolicitacaoCAService solicitacaoCAService;

    // Listar solicitações e atendimentos assumidos
    @GetMapping
    public String listarSolicitacoes(
            Model model,
            Authentication authentication) {

        Usuario usuario = usuarioRepository
                .findByMatricula(authentication.getName());

        if (usuario == null) {
            return "redirect:/";
        }

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        // Buscar solicitações pendentes disponíveis
        List<SolicitacaoCA> pendentes = solicitacaoCARepository
                .findByStatusOrderByDataSolicitacaoAsc(
                        StatusSolicitacao.PENDENTE)
                .stream()
                .filter(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                                .atTime(solicitacao.getHoraInicio())))
                .filter(solicitacao ->
                        solicitacao.getDisciplina().isAtivo())
                .toList();

        // Buscar atendimentos assumidos ainda não encerrados
        List<SolicitacaoCA> assumidos = solicitacaoCARepository
                .findByResponsavelIdOrderByDataAtendimentoAsc(
                        usuario.getId())
                .stream()
                .filter(solicitacao ->
                        solicitacao.getStatus() == StatusSolicitacao.ACEITA)
                .filter(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                                .atTime(solicitacao.getHoraFim())))
                .toList();

        // Verificar prazo de cancelamento
        Map<Long, Boolean> podeCancelarAtendimento = new HashMap<>();

        for (SolicitacaoCA solicitacao : assumidos) {

            LocalDateTime prazo = solicitacao.getDataAtendimento()
                    .minusDays(1)
                    .atTime(HORARIO_LIMITE);

            podeCancelarAtendimento.put(
                    solicitacao.getId(),
                    !agora.isAfter(prazo));
        }

        model.addAttribute("pendentes", pendentes);
        model.addAttribute("assumidos", assumidos);
        model.addAttribute("totalPendentes", pendentes.size());
        model.addAttribute("totalAssumidos", assumidos.size());
        model.addAttribute("podeCancelarAtendimento",
                podeCancelarAtendimento);
        model.addAttribute("isAdmin", isAdmin(authentication));

        return "solicitacoes/index";
    }

    // Exibir formulário de aprovação
    @GetMapping("/{id}/aceitar")
    public String formularioAceitar(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            SolicitacaoCA solicitacao = solicitacaoCARepository
                    .findById(id)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Solicitação não encontrada."));

            List<Sala> salas = solicitacaoCAService
                    .buscarSalasDisponiveis(id);

            model.addAttribute("solicitacao", solicitacao);
            model.addAttribute("salas", salas);

            return "solicitacoes/aceitar";

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());

            return "redirect:/solicitacoes";
        }
    }

    // Aceitar solicitação
    @PostMapping("/{id}/aceitar")
    public String aceitarSolicitacao(
            @PathVariable Long id,
            @RequestParam Long salaId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            solicitacaoCAService.aceitar(
                    id,
                    salaId,
                    authentication.getName());

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Solicitação aceita com sucesso!");

            return "redirect:/solicitacoes";

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());

            return "redirect:/solicitacoes/" + id + "/aceitar";
        }
    }

    // Recusar solicitação (exclusivo do administrador)
    @PostMapping("/{id}/recusar")
    @PreAuthorize("hasRole('ADMIN')")
    public String recusarSolicitacao(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            solicitacaoCAService.recusar(id);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Solicitação recusada com sucesso.");

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return "redirect:/solicitacoes";
    }

    // Cancelar atendimento e retornar solicitação para pendente
    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    public String cancelarAtendimento(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            solicitacaoCAService.cancelarAtendimento(
                    id,
                    authentication.getName(),
                    isAdmin(authentication));

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Atendimento cancelado. "
                    + "A solicitação voltou para pendente.");

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return "redirect:/solicitacoes";
    }

    // Verificar se o usuário é administrador
    private boolean isAdmin(Authentication authentication) {

        return authentication.getAuthorities()
                .stream()
                .anyMatch(autoridade ->
                        "ROLE_ADMIN".equals(autoridade.getAuthority()));
    }
}