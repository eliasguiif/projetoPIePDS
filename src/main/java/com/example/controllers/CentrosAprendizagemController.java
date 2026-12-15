package com.example.controllers;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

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

import com.example.models.CentroAprendizagem;
import com.example.models.Disciplina;
import com.example.models.StatusInscricao;
import com.example.models.Usuario;

import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.UsuarioRepository;

import com.example.services.InscricaoCAService;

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

    // Listar CAs disponíveis
    @GetMapping
    public String listarCAs(
            @RequestParam(required = false) Long disciplinaId,
            @RequestParam(required = false) Long responsavelId,
            @RequestParam(required = false) DayOfWeek diaSemana,
            Model model,
            Authentication authentication) {

        Usuario usuario = usuarioRepository
                .findByMatricula(authentication.getName());

        List<CentroAprendizagem> todosCAs =
                centroAprendizagemRepository.findByAtivoTrue();

        // Opções dos filtros
        List<Disciplina> disciplinas = todosCAs.stream()
                .map(CentroAprendizagem::getDisciplina)
                .distinct()
                .sorted(Comparator.comparing(Disciplina::getNome))
                .toList();

        List<Usuario> responsaveis = todosCAs.stream()
                .map(CentroAprendizagem::getResponsavel)
                .distinct()
                .sorted(Comparator.comparing(Usuario::getNome))
                .toList();

        // Filtrar e ordenar os CAs
        List<CentroAprendizagem> cas = todosCAs.stream()
                .filter(ca -> disciplinaId == null
                        || disciplinaId.equals(ca.getDisciplina().getId()))
                .filter(ca -> responsavelId == null
                        || responsavelId.equals(ca.getResponsavel().getId()))
                .filter(ca -> diaSemana == null
                        || ca.getDiaSemana().equals(diaSemana))
                .sorted(Comparator
                        .comparing(CentroAprendizagem::getDiaSemana)
                        .thenComparing(CentroAprendizagem::getHoraInicio))
                .toList();

        // Informações dos próximos atendimentos
        Map<Long, LocalDate> proximasDatas = new HashMap<>();
        Map<Long, Long> inscritosPorCA = new HashMap<>();
        Map<Long, Long> vagasPorCA = new HashMap<>();
        Map<Long, Boolean> inscricoesAbertas = new HashMap<>();
        Map<Long, LocalDateTime> prazosInscricao = new HashMap<>();
        Map<Long, Boolean> usuarioInscrito = new HashMap<>();

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));

        for (CentroAprendizagem ca : cas) {

            Long caId = ca.getId();

            // Próxima ocorrência não cancelada
            LocalDate proximaData = inscricaoCAService
                    .calcularProximaData(ca, agora);

            // Prazo de inscrição: 17h do dia anterior
            LocalDateTime prazo = proximaData
                    .minusDays(1)
                    .atTime(17, 0);

            boolean prazoAberto = !agora.isAfter(prazo);

            // Calcular inscrições e vagas restantes
            long inscritos = inscricaoCARepository
                    .countByCaIdAndDataAtendimentoAndStatus(
                            caId,
                            proximaData,
                            StatusInscricao.CONFIRMADA);

            long vagas = Math.max(
                    0, ca.getLimiteAlunos() - inscritos);

            // Verificar inscrição do usuário
            boolean inscrito = usuario != null
                    && inscricaoCARepository
                    .existsByCaIdAndAlunoIdAndDataAtendimentoAndStatus(
                            caId,
                            usuario.getId(),
                            proximaData,
                            StatusInscricao.CONFIRMADA);

            proximasDatas.put(caId, proximaData);
            inscritosPorCA.put(caId, inscritos);
            vagasPorCA.put(caId, vagas);
            inscricoesAbertas.put(caId, prazoAberto);
            prazosInscricao.put(caId, prazo);
            usuarioInscrito.put(caId, inscrito);
        }

        // Dados dos CAs
        model.addAttribute("cas", cas);
        model.addAttribute("proximasDatas", proximasDatas);
        model.addAttribute("inscritosPorCA", inscritosPorCA);
        model.addAttribute("vagasPorCA", vagasPorCA);
        model.addAttribute("inscricoesAbertas", inscricoesAbertas);
        model.addAttribute("prazosInscricao", prazosInscricao);
        model.addAttribute("usuarioInscrito", usuarioInscrito);

        // Dados dos filtros
        model.addAttribute("disciplinas", disciplinas);
        model.addAttribute("responsaveis", responsaveis);
        model.addAttribute("diasSemana", DayOfWeek.values());

        model.addAttribute("disciplinaSelecionada", disciplinaId);
        model.addAttribute("responsavelSelecionado", responsavelId);
        model.addAttribute("diaSelecionado", diaSemana);

        return "centros-aprendizagem/index";
    }

    // Realizar inscrição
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
                    "erro", e.getMessage());
        }

        return "redirect:/centros-aprendizagem";
    }

    // Cancelar inscrição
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
                    "erro", e.getMessage());
        }

        return "redirect:/centros-aprendizagem";
    }
}