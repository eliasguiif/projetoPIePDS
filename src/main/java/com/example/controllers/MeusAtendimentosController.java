package com.example.controllers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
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

import com.example.models.InscricaoCA;
import com.example.models.SolicitacaoCA;
import com.example.models.StatusInscricao;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.DisciplinaRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;

import com.example.services.InscricaoCAService;
import com.example.services.SolicitacaoCAService;

@Controller
@RequestMapping("/meus-atendimentos")
@PreAuthorize("hasAnyRole('ALUNO', 'ADMIN')")
public class MeusAtendimentosController {

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final LocalTime HORARIO_LIMITE =
            LocalTime.of(17, 0);

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private InscricaoCAService inscricaoCAService;

    @Autowired
    private DisciplinaRepository disciplinaRepository;

    @Autowired
    private SolicitacaoCAService solicitacaoCAService;

    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    // Exibir atendimentos do usuário
    @GetMapping
    public String meusAtendimentos(
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Usuario usuario = usuarioRepository
                .findByMatricula(authentication.getName());

        if (usuario == null) {
            redirectAttributes.addFlashAttribute(
                    "erro", "Usuário não encontrado.");

            return "redirect:/";
        }

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        // Buscar inscrições e solicitações
        List<InscricaoCA> inscricoes = inscricaoCARepository
                .findByAlunoIdOrderByDataAtendimentoDesc(
                        usuario.getId());

        List<SolicitacaoCA> solicitacoes = solicitacaoCARepository
                .findByAlunoIdOrderByDataSolicitacaoDesc(
                        usuario.getId());

        List<InscricaoCA> proximos = new ArrayList<>();
        List<InscricaoCA> encerrados = new ArrayList<>();
        List<InscricaoCA> cancelados = new ArrayList<>();

        Map<Long, Boolean> podeCancelar = new HashMap<>();
        Map<Long, LocalDateTime> prazosCancelamento = new HashMap<>();

        // Classificar inscrições em CAs fixos
        for (InscricaoCA inscricao : inscricoes) {

            if (inscricao.getStatus() == StatusInscricao.CANCELADA) {
                cancelados.add(inscricao);
                continue;
            }

            LocalDateTime termino = inscricao.getDataAtendimento()
                    .atTime(inscricao.getCa().getHoraFim());

            if (!agora.isBefore(termino)) {
                encerrados.add(inscricao);
                continue;
            }

            proximos.add(inscricao);

            LocalDateTime prazo = calcularPrazo(
                    inscricao.getDataAtendimento());

            podeCancelar.put(
                    inscricao.getId(),
                    !agora.isAfter(prazo));

            prazosCancelamento.put(
                    inscricao.getId(), prazo);
        }

        List<SolicitacaoCA> solicitacoesPendentes = new ArrayList<>();
        List<SolicitacaoCA> solicitacoesProximas = new ArrayList<>();
        List<SolicitacaoCA> solicitacoesEncerradas = new ArrayList<>();
        List<SolicitacaoCA> solicitacoesCanceladas = new ArrayList<>();
        List<SolicitacaoCA> solicitacoesRecusadas = new ArrayList<>();

        Map<Long, Boolean> podeCancelarSolicitacao = new HashMap<>();

        // Classificar solicitações de atendimento
        for (SolicitacaoCA solicitacao : solicitacoes) {

            switch (solicitacao.getStatus()) {

                case PENDENTE ->
                        solicitacoesPendentes.add(solicitacao);

                case ACEITA -> {

                    LocalDateTime termino = solicitacao
                            .getDataAtendimento()
                            .atTime(solicitacao.getHoraFim());

                    if (agora.isBefore(termino)) {
                        solicitacoesProximas.add(solicitacao);
                    } else {
                        solicitacoesEncerradas.add(solicitacao);
                    }
                }

                case CANCELADA ->
                        solicitacoesCanceladas.add(solicitacao);

                case RECUSADA ->
                        solicitacoesRecusadas.add(solicitacao);
            }

            podeCancelarSolicitacao.put(
                    solicitacao.getId(),
                    podeCancelarSolicitacao(solicitacao, agora));
        }

        // Ordenar próximos atendimentos
        proximos.sort(
                Comparator.comparing(InscricaoCA::getDataAtendimento)
                        .thenComparing(
                                inscricao -> inscricao.getCa()
                                        .getHoraInicio()));

        solicitacoesProximas.sort(
                Comparator.comparing(SolicitacaoCA::getDataAtendimento)
                        .thenComparing(SolicitacaoCA::getHoraInicio));

        // Inscrições em CAs fixos
        model.addAttribute("proximos", proximos);
        model.addAttribute("encerrados", encerrados);
        model.addAttribute("cancelados", cancelados);

        // Solicitações de atendimento
        model.addAttribute("solicitacoes", solicitacoesPendentes);
        model.addAttribute("solicitacoesProximas", solicitacoesProximas);
        model.addAttribute("solicitacoesEncerradas", solicitacoesEncerradas);
        model.addAttribute("solicitacoesCanceladas", solicitacoesCanceladas);
        model.addAttribute("solicitacoesRecusadas", solicitacoesRecusadas);

        // Indicadores
        model.addAttribute("totalProximos",
                proximos.size() + solicitacoesProximas.size());

        model.addAttribute("totalEncerrados",
                encerrados.size() + solicitacoesEncerradas.size());

        model.addAttribute("totalCancelados",
                cancelados.size() + solicitacoesCanceladas.size());

        // Informações de cancelamento
        model.addAttribute("podeCancelar", podeCancelar);
        model.addAttribute("prazosCancelamento", prazosCancelamento);
        model.addAttribute("podeCancelarSolicitacao", podeCancelarSolicitacao);

        model.addAttribute("usuario", usuario);

        return "meus-atendimentos/index";
    }

    // Cancelar inscrição em CA fixo
    @PostMapping("/{id}/cancelar-inscricao")
    public String cancelarInscricao(
            @PathVariable Long id,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dataAtendimento,

            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            inscricaoCAService.cancelar(
                    id,
                    authentication.getName(),
                    dataAtendimento);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Inscrição cancelada com sucesso!");

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return "redirect:/meus-atendimentos";
    }

    // Exibir formulário de solicitação
    @GetMapping("/solicitar")
    public String formularioSolicitacao(Model model) {

        model.addAttribute("disciplinas",
                disciplinaRepository.findByAtivoTrueOrderByNomeAsc());

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        LocalDate dataMinima = agora.toLocalDate().plusDays(1);

        // Após as 17h, solicitar somente a partir de depois de amanhã
        if (agora.toLocalTime().isAfter(HORARIO_LIMITE)) {
            dataMinima = dataMinima.plusDays(1);
        }

        model.addAttribute("dataMinima", dataMinima);

        return "meus-atendimentos/solicitar";
    }

    // Cadastrar solicitação de atendimento
    @PostMapping("/solicitar")
    public String solicitarAtendimento(
            @RequestParam Long disciplinaId,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dataAtendimento,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaInicio,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaFim,

            @RequestParam String assunto,

            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            solicitacaoCAService.solicitar(
                    authentication.getName(),
                    disciplinaId,
                    dataAtendimento,
                    horaInicio,
                    horaFim,
                    assunto);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Solicitação enviada com sucesso! "
                    + "Aguarde a aprovação de um professor.");

            return "redirect:/meus-atendimentos";

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());

            // Preservar os dados do formulário
            redirectAttributes.addFlashAttribute(
                    "disciplinaSelecionada", disciplinaId);

            redirectAttributes.addFlashAttribute(
                    "dataPreenchida", dataAtendimento);

            redirectAttributes.addFlashAttribute(
                    "inicioPreenchido", horaInicio);

            redirectAttributes.addFlashAttribute(
                    "fimPreenchido", horaFim);

            redirectAttributes.addFlashAttribute(
                    "assuntoPreenchido", assunto);

            return "redirect:/meus-atendimentos/solicitar";
        }
    }

    // Cancelar solicitação de atendimento
    @PostMapping("/solicitacoes/{id}/cancelar")
    public String cancelarSolicitacao(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            solicitacaoCAService.cancelar(
                    id,
                    authentication.getName());

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Solicitação cancelada com sucesso!");

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return "redirect:/meus-atendimentos";
    }

    // Prazo de cancelamento: 17h do dia anterior
    private LocalDateTime calcularPrazo(LocalDate dataAtendimento) {

        return dataAtendimento.minusDays(1)
                .atTime(HORARIO_LIMITE);
    }

    // Verificar se a solicitação pode ser cancelada
    private boolean podeCancelarSolicitacao(
            SolicitacaoCA solicitacao,
            LocalDateTime agora) {

        LocalDateTime inicio = solicitacao.getDataAtendimento()
                .atTime(solicitacao.getHoraInicio());

        if (!agora.isBefore(inicio)) {
            return false;
        }

        if (solicitacao.getStatus() == StatusSolicitacao.PENDENTE) {
            return true;
        }

        if (solicitacao.getStatus() == StatusSolicitacao.ACEITA) {
            return !agora.isAfter(
                    calcularPrazo(solicitacao.getDataAtendimento()));
        }

        return false;
    }
}