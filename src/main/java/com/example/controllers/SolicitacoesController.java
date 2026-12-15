package com.example.controllers;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.Map;
import java.util.HashMap;
import com.example.models.Sala;
import com.example.services.SolicitacaoCAService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.example.models.SolicitacaoCA;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;


@Controller
@RequestMapping("/solicitacoes")
@PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
public class SolicitacoesController {


    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private SolicitacaoCAService solicitacaoCAService;

    @GetMapping
    public String listarSolicitacoes(
            Model model,
            Authentication authentication) {


        // Identificar o usuario conectado

        Usuario usuario = usuarioRepository
                .findByMatricula(authentication.getName());


        if (usuario == null) {

            return "redirect:/";

        }



        // Verificar se o usuario e administrador

        boolean isAdmin = authentication
                .getAuthorities()
                .stream()
                .anyMatch(autoridade ->
                        autoridade.getAuthority()
                                .equals("ROLE_ADMIN"));



        // Data e horario atual

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));



        // Buscar solicitacoes pendentes

        List<SolicitacaoCA> pendentes =
                solicitacaoCARepository
                .findByStatusOrderByDataSolicitacaoAsc(
                        StatusSolicitacao.PENDENTE);



        // Exibir somente solicitacoes que ainda
        // podem ser atendidas

        pendentes = pendentes.stream()

                .filter(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                        .atTime(solicitacao.getHoraInicio())))

                .filter(solicitacao ->
                        solicitacao.getDisciplina().isAtivo())

                .toList();



        // Buscar atendimentos assumidos pelo usuario

        List<SolicitacaoCA> assumidos =
                solicitacaoCARepository
                .findByResponsavelIdOrderByDataAtendimentoAsc(
                        usuario.getId());



        // Exibir somente atendimentos aceitos
        // que ainda nao terminaram

        assumidos = assumidos.stream()

                .filter(solicitacao ->
                        solicitacao.getStatus()
                        == StatusSolicitacao.ACEITA)

                .filter(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                        .atTime(solicitacao.getHoraFim())))

                .toList();


     // Verificar quais atendimentos podem ser cancelados

        Map<Long, Boolean> podeCancelarAtendimento = new HashMap<>();

        for (SolicitacaoCA solicitacao : assumidos) {

            LocalDateTime prazoCancelamento = solicitacao
                    .getDataAtendimento()
                    .minusDays(1)
                    .atTime(17, 0);

            podeCancelarAtendimento.put(
                    solicitacao.getId(),
                    !agora.isAfter(prazoCancelamento));

        }

        model.addAttribute(
                "podeCancelarAtendimento",
                podeCancelarAtendimento);
        // Enviar informacoes para o HTML

        model.addAttribute("pendentes", pendentes);

        model.addAttribute("assumidos", assumidos);

        model.addAttribute("totalPendentes", pendentes.size());

        model.addAttribute("totalAssumidos", assumidos.size());

        model.addAttribute("isAdmin", isAdmin);


        return "solicitacoes/index";

    }
 // Abrir pagina de aprovacao

    @GetMapping("/{id}/aceitar")
    public String formularioAceitar(

            @PathVariable Long id,

            Model model,

            RedirectAttributes redirectAttributes) {


        try {

            SolicitacaoCA solicitacao =
                    solicitacaoCARepository
                    .findById(id)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Solicitação não encontrada."));


            List<Sala> salas =
                    solicitacaoCAService
                    .buscarSalasDisponiveis(id);


            model.addAttribute(
                    "solicitacao", solicitacao);

            model.addAttribute(
                    "salas", salas);


            return "solicitacoes/aceitar";


        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());


            return "redirect:/solicitacoes";
        }
        }
     // Confirmar aprovacao da solicitacao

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
                        "erro",
                        e.getMessage());


                return "redirect:/solicitacoes/" + id + "/aceitar";

            }

        
    }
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
                        "erro",
                        e.getMessage());

            }

            return "redirect:/solicitacoes";

        }
        @PostMapping("/{id}/cancelar")
        @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
        public String cancelarAtendimento(

                @PathVariable Long id,

                Authentication authentication,

                RedirectAttributes redirectAttributes) {

            try {

                boolean isAdmin = authentication
                        .getAuthorities()
                        .stream()
                        .anyMatch(autoridade ->
                                autoridade.getAuthority()
                                        .equals("ROLE_ADMIN"));


                solicitacaoCAService.cancelarAtendimento(
                        id,
                        authentication.getName(),
                        isAdmin);


                redirectAttributes.addFlashAttribute(
                        "mensagem",
                        "Atendimento cancelado. A solicitação voltou para pendente.");

            } catch (IllegalArgumentException e) {

                redirectAttributes.addFlashAttribute(
                        "erro",
                        e.getMessage());

            }

            return "redirect:/solicitacoes";

        }
}