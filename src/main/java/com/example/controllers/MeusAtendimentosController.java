package com.example.controllers;

import java.util.List;
import com.example.models.StatusSolicitacao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalTime;

import com.example.repositories.DisciplinaRepository;
import com.example.services.SolicitacaoCAService;
import com.example.models.InscricaoCA;
import com.example.models.Usuario;

import com.example.repositories.InscricaoCARepository;
import com.example.repositories.UsuarioRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import com.example.models.StatusInscricao;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.example.models.SolicitacaoCA;
import com.example.repositories.SolicitacaoCARepository;
import com.example.services.InscricaoCAService;

@Controller
@RequestMapping("/meus-atendimentos")
@PreAuthorize("hasAnyRole('ALUNO', 'ADMIN')")
public class MeusAtendimentosController {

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
    
    @GetMapping
    public String meusAtendimentos(
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {


        // Identificar o usuario conectado

        Usuario usuario = usuarioRepository
                .findByMatricula(authentication.getName());


        if (usuario == null) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Usuário não encontrado.");

            return "redirect:/";

        }


        // Buscar todas as inscricoes do usuario

        List<InscricaoCA> inscricoes = inscricaoCARepository
                .findByAlunoIdOrderByDataAtendimentoDesc(
                        usuario.getId());

     // Buscar solicitacoes realizadas pelo aluno

        List<SolicitacaoCA> solicitacoes =
                solicitacaoCARepository
                        .findByAlunoIdOrderByDataSolicitacaoDesc(
                                usuario.getId());
        
     // Listas de atendimentos

        List<InscricaoCA> proximos = new ArrayList<>();

        List<InscricaoCA> encerrados = new ArrayList<>();

        List<InscricaoCA> cancelados = new ArrayList<>();


        // Informacoes sobre cancelamento

        Map<Long, Boolean> podeCancelar = new HashMap<>();

        Map<Long, LocalDateTime> prazosCancelamento = new HashMap<>();


        // Data e horario atual

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));
        
     // Classificar as inscricoes

        for (InscricaoCA inscricao : inscricoes) {

            // Verificar se a inscricao foi cancelada

            if (inscricao.getStatus() == StatusInscricao.CANCELADA) {

                cancelados.add(inscricao);

                continue;

            }


            // Calcular o termino do atendimento

            LocalDateTime termino = inscricao
                    .getDataAtendimento()
                    .atTime(inscricao.getCa().getHoraFim());


            // Verificar se o atendimento terminou

            if (!agora.isBefore(termino)) {

                encerrados.add(inscricao);

            } else {

                proximos.add(inscricao);


                // Calcular prazo de cancelamento

                LocalDateTime prazo = inscricao
                        .getDataAtendimento()
                        .minusDays(1)
                        .atTime(17, 0);


                // Verificar se ainda pode cancelar

                boolean cancelamentoPermitido =
                        !agora.isAfter(prazo);


                podeCancelar.put(
                        inscricao.getId(),
                        cancelamentoPermitido);

                prazosCancelamento.put(
                        inscricao.getId(),
                        prazo);

            }

        }
     // Ordenar proximos atendimentos

        proximos.sort(
                Comparator.comparing(InscricaoCA::getDataAtendimento)
                        .thenComparing(
                                inscricao -> inscricao.getCa().getHoraInicio()));

     // Enviar listas para o HTML

        model.addAttribute("proximos", proximos);

        model.addAttribute("encerrados", encerrados);

        model.addAttribute("cancelados", cancelados);

     // Classificar atendimentos solicitados

        List<SolicitacaoCA> solicitacoesProximas = new ArrayList<>();

        List<SolicitacaoCA> solicitacoesEncerradas = new ArrayList<>();

        List<SolicitacaoCA> solicitacoesCanceladas = new ArrayList<>();

        List<SolicitacaoCA> solicitacoesRecusadas = new ArrayList<>();


        for (SolicitacaoCA solicitacao : solicitacoes) {

            switch (solicitacao.getStatus()) {

                case ACEITA:

                    LocalDateTime termino = solicitacao
                            .getDataAtendimento()
                            .atTime(solicitacao.getHoraFim());

                    if (agora.isBefore(termino)) {

                        solicitacoesProximas.add(solicitacao);

                    } else {

                        solicitacoesEncerradas.add(solicitacao);

                    }

                    break;


                case CANCELADA:

                    solicitacoesCanceladas.add(solicitacao);

                    break;


                case RECUSADA:

                    solicitacoesRecusadas.add(solicitacao);

                    break;


                default:

                    break;

            }

        }


        // Ordenar os proximos atendimentos solicitados

        solicitacoesProximas.sort(
                Comparator.comparing(SolicitacaoCA::getDataAtendimento)
                        .thenComparing(SolicitacaoCA::getHoraInicio));


        // Enviar listas para o HTML

        model.addAttribute("solicitacoesProximas",
                solicitacoesProximas);

        model.addAttribute("solicitacoesEncerradas",
                solicitacoesEncerradas);

        model.addAttribute("solicitacoesCanceladas",
                solicitacoesCanceladas);

        model.addAttribute("solicitacoesRecusadas",
                solicitacoesRecusadas);
        // Indicadores

        model.addAttribute("totalProximos",
                proximos.size() + solicitacoesProximas.size());

        model.addAttribute("totalEncerrados",
                encerrados.size() + solicitacoesEncerradas.size());

        model.addAttribute("totalCancelados",
                cancelados.size() + solicitacoesCanceladas.size());


        // Informacoes sobre cancelamento

        model.addAttribute("podeCancelar", podeCancelar);

        model.addAttribute("prazosCancelamento", prazosCancelamento);


        // Usuario conectado

        model.addAttribute("usuario", usuario);

     // Enviar solicitacoes para o HTML

     // Verificar quais solicitacoes podem ser canceladas

        Map<Long, Boolean> podeCancelarSolicitacao = new HashMap<>();


        for (SolicitacaoCA solicitacao : solicitacoes) {


            LocalDateTime inicioAtendimento = solicitacao
                    .getDataAtendimento()
                    .atTime(solicitacao.getHoraInicio());


            boolean permitido = false;


            if (agora.isBefore(inicioAtendimento)) {


                if (solicitacao.getStatus() == StatusSolicitacao.PENDENTE) {

                    permitido = true;

                } else if (solicitacao.getStatus() == StatusSolicitacao.ACEITA) {


                    LocalDateTime prazo = solicitacao
                            .getDataAtendimento()
                            .minusDays(1)
                            .atTime(17, 0);


                    permitido = !agora.isAfter(prazo);

                }

            }


            podeCancelarSolicitacao.put(
                    solicitacao.getId(),
                    permitido);

        }


        model.addAttribute(
                "podeCancelarSolicitacao",
                podeCancelarSolicitacao);
        
     // Exibir somente solicitacoes pendentes

        model.addAttribute("solicitacoes", solicitacoes.stream()
                .filter(s -> s.getStatus() == StatusSolicitacao.PENDENTE)
                .toList());

        return "meus-atendimentos/index";

    }
 // Cancelar inscricao em um atendimento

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
                    "erro",
                    e.getMessage());

        }


        return "redirect:/meus-atendimentos";

    }
 // Abrir formulario de solicitacao

    @GetMapping("/solicitar")
    public String formularioSolicitacao(Model model) {


        // Buscar disciplinas ativas

        model.addAttribute(
                "disciplinas",
                disciplinaRepository
                        .findByAtivoTrueOrderByNomeAsc());


        // Calcular a primeira data permitida

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        LocalDate dataMinima = agora
                .toLocalDate()
                .plusDays(1);


        if (agora.toLocalTime().isAfter(
                LocalTime.of(17, 0))) {

            dataMinima = dataMinima.plusDays(1);

        }


        model.addAttribute("dataMinima", dataMinima);


        return "meus-atendimentos/solicitar";

    }
 // Receber e cadastrar uma solicitacao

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
                    "erro",
                    e.getMessage());


            // Preservar os dados preenchidos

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
 // Cancelar uma solicitacao de atendimento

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
                    "erro",
                    e.getMessage());

        }


        return "redirect:/meus-atendimentos";

    }
}