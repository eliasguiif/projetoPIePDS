package com.example.controllers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.format.annotation.DateTimeFormat;

import com.example.repositories.UsuarioRepository;
import com.example.services.InscricaoCAService;

import java.time.DayOfWeek;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.RequestParam;

import com.example.models.Disciplina;
import com.example.models.Usuario;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.example.models.CentroAprendizagem;
import com.example.models.StatusInscricao;

import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.InscricaoCARepository;

@Controller
@RequestMapping("/centros-aprendizagem")
@PreAuthorize("isAuthenticated()")
public class CentrosAprendizagemController {

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private InscricaoCAService inscricaoCAService;

    @GetMapping
    public String listarCAs(
            @RequestParam(required = false) Long disciplinaId,
            @RequestParam(required = false) Long responsavelId,
            @RequestParam(required = false) DayOfWeek diaSemana,
            Model model,
            Authentication authentication) {

        Usuario usuario = usuarioRepository
                .findByMatricula(authentication.getName());


    	
    	// Buscar todos os CAs ativos

    	List<CentroAprendizagem> todosCAs =
    	        centroAprendizagemRepository.findByAtivoTrue();


    	// Disciplinas que possuem CAs ativos

    	List<Disciplina> disciplinas = todosCAs.stream()
    	        .map(CentroAprendizagem::getDisciplina)
    	        .distinct()
    	        .sorted(Comparator.comparing(Disciplina::getNome))
    	        .collect(Collectors.toList());


    	// Responsaveis que possuem CAs ativos

    	List<Usuario> responsaveis = todosCAs.stream()
    	        .map(CentroAprendizagem::getResponsavel)
    	        .distinct()
    	        .sorted(Comparator.comparing(Usuario::getNome))
    	        .collect(Collectors.toList());


    	// Aplicar os filtros selecionados

    	List<CentroAprendizagem> cas = todosCAs.stream()

    	        .filter(ca -> disciplinaId == null
    	                || disciplinaId.equals(
    	                        ca.getDisciplina().getId()))

    	        .filter(ca -> responsavelId == null
    	                || responsavelId.equals(
    	                        ca.getResponsavel().getId()))

    	        .filter(ca -> diaSemana == null
    	                || ca.getDiaSemana().equals(diaSemana))

    	        .collect(Collectors.toList());


        // Ordenar por dia da semana e horario

        cas.sort(
            Comparator.comparing(CentroAprendizagem::getDiaSemana)
                .thenComparing(CentroAprendizagem::getHoraInicio)
        );


        // Mapas de informacoes dos CAs

        Map<Long, LocalDate> proximasDatas = new HashMap<>();

        Map<Long, Long> inscritosPorCA = new HashMap<>();

        Map<Long, Long> vagasPorCA = new HashMap<>();

        Map<Long, Boolean> inscricoesAbertas = new HashMap<>();

        Map<Long, LocalDateTime> prazosInscricao = new HashMap<>();
        Map<Long, Boolean> usuarioInscrito = new HashMap<>();

        // Data e horario atual

        ZonedDateTime momentoAtual =
                ZonedDateTime.now(ZoneId.of("America/Fortaleza"));

        LocalDate hoje = momentoAtual.toLocalDate();

        LocalTime agora = momentoAtual.toLocalTime();

        LocalDateTime dataHoraAtual =
                momentoAtual.toLocalDateTime();


        for (CentroAprendizagem ca : cas) {

            // Calcular o proximo atendimento

            LocalDate proximaData = hoje.with(
                TemporalAdjusters.nextOrSame(ca.getDiaSemana())
            );


            // Se o atendimento de hoje ja terminou,
            // considerar a proxima semana

            if (proximaData.equals(hoje)
                    && !agora.isBefore(ca.getHoraFim())) {

                proximaData = proximaData.plusWeeks(1);

            }


            // Prazo de inscricao: 17h do dia anterior

            LocalDateTime prazo = proximaData
                    .minusDays(1)
                    .atTime(17, 0);


            // Verificar se o prazo ainda esta aberto

            boolean prazoAberto =
                    !dataHoraAtual.isAfter(prazo);


            // Contabilizar inscricoes confirmadas

            long inscritos = inscricaoCARepository
                    .countByCaIdAndDataAtendimentoAndStatus(
                        ca.getId(),
                        proximaData,
                        StatusInscricao.CONFIRMADA
                    );


            // Calcular vagas restantes

            long vagas = Math.max(
                    0,
                    ca.getLimiteAlunos() - inscritos
            );


            // Armazenar informacoes

            proximasDatas.put(ca.getId(), proximaData);

            inscritosPorCA.put(ca.getId(), inscritos);

            vagasPorCA.put(ca.getId(), vagas);

            inscricoesAbertas.put(ca.getId(), prazoAberto);

            prazosInscricao.put(ca.getId(), prazo);
            boolean inscrito = usuario != null
                    && inscricaoCARepository
                        .existsByCaIdAndAlunoIdAndDataAtendimentoAndStatus(
                                ca.getId(),
                                usuario.getId(),
                                proximaData,
                                StatusInscricao.CONFIRMADA);

            usuarioInscrito.put(ca.getId(), inscrito);

        }


        // Enviar informacoes para o HTML

        model.addAttribute("cas", cas);

        model.addAttribute("proximasDatas", proximasDatas);

        model.addAttribute("inscritosPorCA", inscritosPorCA);

        model.addAttribute("vagasPorCA", vagasPorCA);

        model.addAttribute("inscricoesAbertas", inscricoesAbertas);

        model.addAttribute("prazosInscricao", prazosInscricao);

        model.addAttribute("usuarioInscrito", usuarioInscrito);
     // Opcoes dos filtros

        model.addAttribute("disciplinas", disciplinas);

        model.addAttribute("responsaveis", responsaveis);

        model.addAttribute("diasSemana", DayOfWeek.values());


        // Filtros selecionados

        model.addAttribute("disciplinaSelecionada", disciplinaId);

        model.addAttribute("responsavelSelecionado", responsavelId);

        model.addAttribute("diaSelecionado", diaSemana);
        
        return "centros-aprendizagem/index";

    }
 // Realizar inscricao

    @PostMapping("/{id}/inscrever")
    @PreAuthorize("hasAnyRole('ALUNO', 'ADMIN')")
    public String inscrever(
            @PathVariable Long id,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dataAtendimento,

            Authentication authentication,

            RedirectAttributes redirectAttributes) {

        try {

            inscricaoCAService.inscrever(
                    id,
                    authentication.getName(),
                    dataAtendimento);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Inscrição realizada com sucesso!");

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    e.getMessage());

        }

        return "redirect:/centros-aprendizagem";

    }


    // Cancelar inscricao

    @PostMapping("/{id}/cancelar-inscricao")
    @PreAuthorize("hasAnyRole('ALUNO', 'ADMIN')")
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

        return "redirect:/centros-aprendizagem";

    }

}