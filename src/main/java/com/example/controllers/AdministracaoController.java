package com.example.controllers;

import com.example.repositories.CentroAprendizagemRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import com.example.models.SolicitacaoCA;
import com.example.models.StatusSolicitacao;
import com.example.repositories.SolicitacaoCARepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.models.Disciplina;
import com.example.repositories.DisciplinaRepository;
import com.example.repositories.SalaRepository;
import com.example.models.Sala;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Comparator;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;

import com.example.models.DisponibilidadeSala;
import com.example.repositories.DisponibilidadeSalaRepository;

@Controller
@RequestMapping("/administrativo")
public class AdministracaoController {

	@Autowired
	private CentroAprendizagemRepository centroAprendizagemRepository;
	
	@Autowired
	private SolicitacaoCARepository solicitacaoCARepository;
	
    @Autowired
    private DisciplinaRepository disciplinaRepository;

    @Autowired
    private SalaRepository salaRepository;
    
    @Autowired
    private DisponibilidadeSalaRepository disponibilidadeSalaRepository;

    @GetMapping
    public String administracao(Model model) {

        model.addAttribute("disciplinas",
                disciplinaRepository.findAllByOrderByNomeAsc());

        model.addAttribute("salas",
                salaRepository.findAllByOrderByNomeAsc());

        return "administrativo/index";
    }

    @PostMapping("/disciplinas/cadastrar")
    public String cadastrarDisciplina(
            @RequestParam String nome,
            RedirectAttributes redirectAttributes) {

        nome = nome.trim();

        if (nome.isEmpty() || nome.length() > 255) {
            redirectAttributes.addFlashAttribute("erro",
                    "Informe um nome válido para a disciplina.");

            return "redirect:/administrativo";
        }

        if (disciplinaRepository.existsByNomeIgnoreCase(nome)) {
            redirectAttributes.addFlashAttribute("erro",
                    "Essa disciplina já está cadastrada.");

            return "redirect:/administrativo";
        }

        Disciplina disciplina = new Disciplina();

        disciplina.setNome(nome);
        disciplina.setAtivo(false);

        disciplinaRepository.save(disciplina);

        redirectAttributes.addFlashAttribute("mensagem",
                "Disciplina cadastrada com sucesso!");

        return "redirect:/administrativo";
    }

    @PostMapping("/disciplinas/{id}/alterar-status")
    public String alterarStatusDisciplina(
            @PathVariable Long id,
            @RequestParam boolean ativo,
            RedirectAttributes redirectAttributes) {

        Disciplina disciplina =
                disciplinaRepository.findById(id).orElse(null);

        if (disciplina == null) {
            redirectAttributes.addFlashAttribute("erro",
                    "Disciplina não encontrada.");

            return "redirect:/administrativo";
        }
     // Verificar se a disciplina pode ser desativada

        if (!ativo) {

            LocalDate hoje = LocalDate.now(
                    ZoneId.of("America/Fortaleza"));

            List<SolicitacaoCA> solicitacoes =
                    solicitacaoCARepository
                    .findByDisciplinaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                            id,
                            StatusSolicitacao.ACEITA,
                            hoje);

            if (possuiAtendimentosFuturos(solicitacoes)) {

                redirectAttributes.addFlashAttribute(
                        "erro",
                        "Esta disciplina possui atendimentos confirmados "
                        + "que ainda não foram encerrados.");

                return "redirect:/administrativo";

            }

        }
        disciplina.setAtivo(ativo);

        disciplinaRepository.save(disciplina);

        redirectAttributes.addFlashAttribute("mensagem",
                "Disponibilidade da disciplina atualizada!");

        return "redirect:/administrativo";
    }
    @PostMapping("/salas/cadastrar")
    public String cadastrarSala(
            @RequestParam String nome,
            RedirectAttributes redirectAttributes) {

        nome = nome.trim();

        if (nome.isEmpty() || nome.length() > 255) {
            redirectAttributes.addFlashAttribute("erro",
                    "Informe um nome válido para a sala.");

            return "redirect:/administrativo";
        }

        if (salaRepository.existsByNomeIgnoreCase(nome)) {
            redirectAttributes.addFlashAttribute("erro",
                    "Essa sala já está cadastrada.");

            return "redirect:/administrativo";
        }

        Sala sala = new Sala();

        sala.setNome(nome);
        sala.setAtivo(false);

        salaRepository.save(sala);

        redirectAttributes.addFlashAttribute("mensagem",
                "Sala cadastrada com sucesso!");

        return "redirect:/administrativo";
    }
    @PostMapping("/salas/{id}/alterar-status")
    public String alterarStatusSala(
            @PathVariable Long id,
            @RequestParam boolean ativo,
            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {
            redirectAttributes.addFlashAttribute("erro",
                    "Sala não encontrada.");

            return "redirect:/administrativo";
        }
     // Verificar se a sala pode ser desativada

        if (!ativo) {

            LocalDate hoje = LocalDate.now(
                    ZoneId.of("America/Fortaleza"));

            List<SolicitacaoCA> solicitacoes =
                    solicitacaoCARepository
                    .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                            id,
                            StatusSolicitacao.ACEITA,
                            hoje);

            if (possuiAtendimentosFuturos(solicitacoes)) {

                redirectAttributes.addFlashAttribute(
                        "erro",
                        "Esta sala possui atendimentos confirmados "
                        + "que ainda não foram encerrados.");

                return "redirect:/administrativo";

            }

        }
        sala.setAtivo(ativo);

        salaRepository.save(sala);

        redirectAttributes.addFlashAttribute("mensagem",
                "Disponibilidade da sala atualizada!");

        return "redirect:/administrativo";
    }
    @GetMapping("/salas/{id}/horarios")
    public String horariosSala(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Sala não encontrada.");

            return "redirect:/administrativo";
        }

        var horarios = disponibilidadeSalaRepository
                .findBySalaIdOrderByDiaSemanaAscHoraInicioAsc(id);

        horarios.sort(
                Comparator.comparing(DisponibilidadeSala::getDiaSemana)
                          .thenComparing(DisponibilidadeSala::getHoraInicio)
        );

        model.addAttribute("sala", sala);
        model.addAttribute("horarios", horarios);
        model.addAttribute("diasSemana", DayOfWeek.values());

        return "administrativo/horarios";
    }
    @PostMapping("/salas/{id}/horarios/cadastrar")
    public String cadastrarHorario(
            @PathVariable Long id,
            @RequestParam DayOfWeek diaSemana,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaInicio,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaFim,

            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Sala não encontrada.");

            return "redirect:/administrativo";
        }

        if (!horaFim.isAfter(horaInicio)) {

            redirectAttributes.addFlashAttribute("erro",
                    "O horário final deve ser posterior ao inicial.");

            return "redirect:/administrativo/salas/" + id + "/horarios";
        }

        var horariosExistentes = disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(id, diaSemana);

        for (DisponibilidadeSala horario : horariosExistentes) {

            boolean sobreposicao =
                    horaInicio.isBefore(horario.getHoraFim())
                    && horaFim.isAfter(horario.getHoraInicio());

            if (sobreposicao) {

                redirectAttributes.addFlashAttribute("erro",
                        "Já existe uma disponibilidade nesse período.");

                return "redirect:/administrativo/salas/" + id + "/horarios";
            }
        }

        DisponibilidadeSala disponibilidade = new DisponibilidadeSala();

        disponibilidade.setSala(sala);
        disponibilidade.setDiaSemana(diaSemana);
        disponibilidade.setHoraInicio(horaInicio);
        disponibilidade.setHoraFim(horaFim);

        disponibilidadeSalaRepository.save(disponibilidade);

        redirectAttributes.addFlashAttribute("mensagem",
                "Disponibilidade cadastrada com sucesso!");

        return "redirect:/administrativo/salas/" + id + "/horarios";
    }
    @PostMapping("/salas/{id}/horarios/{horarioId}/excluir")
    public String excluirHorario(
            @PathVariable Long id,
            @PathVariable Long horarioId,
            RedirectAttributes redirectAttributes) {

        DisponibilidadeSala horario =
                disponibilidadeSalaRepository
                        .findById(horarioId)
                        .orElse(null);

        if (horario == null
                || !horario.getSala().getId().equals(id)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Disponibilidade não encontrada.");

            return "redirect:/administrativo/salas/" + id + "/horarios";
        }
     // Verificar atendimentos confirmados

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));

        List<SolicitacaoCA> solicitacoes =
                solicitacaoCARepository
                .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        id,
                        StatusSolicitacao.ACEITA,
                        agora.toLocalDate());


        // Buscar horarios de disponibilidade

        List<DisponibilidadeSala> outrosHorarios =
                disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(
                        id,
                        horario.getDiaSemana());


        // Verificar cada atendimento

        for (SolicitacaoCA solicitacao : solicitacoes) {

            // Ignorar atendimentos encerrados

            if (!agora.isBefore(
                    solicitacao.getDataAtendimento()
                    .atTime(solicitacao.getHoraFim()))) {

                continue;

            }


            // Ignorar outros dias da semana

            if (solicitacao.getDataAtendimento()
                    .getDayOfWeek() != horario.getDiaSemana()) {

                continue;

            }


            // Verificar se existe outra disponibilidade

            boolean possuiOutraDisponibilidade =
                    outrosHorarios.stream()

                    .filter(h -> !h.getId().equals(horarioId))

                    .anyMatch(h ->

                            !solicitacao.getHoraInicio()
                                    .isBefore(h.getHoraInicio())

                            &&

                            !solicitacao.getHoraFim()
                                    .isAfter(h.getHoraFim()));


            if (!possuiOutraDisponibilidade) {

                redirectAttributes.addFlashAttribute(
                        "erro",
                        "Este horário não pode ser removido, pois "
                        + "existem atendimentos confirmados que "
                        + "dependem dessa disponibilidade.");

                return "redirect:/administrativo/salas/"
                        + id + "/horarios";

            }

        }
        disponibilidadeSalaRepository.delete(horario);

        redirectAttributes.addFlashAttribute("mensagem",
                "Disponibilidade removida com sucesso!");

        return "redirect:/administrativo/salas/" + id + "/horarios";
    }
    @PostMapping("/disciplinas/{id}/excluir")
    public String excluirDisciplina(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Disciplina disciplina = disciplinaRepository
                .findById(id).orElse(null);

        if (disciplina == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Disciplina não encontrada.");

            return "redirect:/administrativo";
        }

        if (centroAprendizagemRepository.existsByDisciplinaId(id)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Esta disciplina possui CAs vinculados. "
                    + "Você pode desabilitá-la, mas não excluí-la.");

            return "redirect:/administrativo";
        }
     // Verificar vinculos com solicitacoes

        if (solicitacaoCARepository.existsByDisciplinaId(id)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Esta disciplina possui solicitações vinculadas "
                    + "e não pode ser excluída.");

            return "redirect:/administrativo";

        }
        disciplinaRepository.delete(disciplina);

        redirectAttributes.addFlashAttribute("mensagem",
                "Disciplina excluída com sucesso!");

        return "redirect:/administrativo";
    }
    @Transactional
    @PostMapping("/salas/{id}/excluir")
    public String excluirSala(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Sala não encontrada.");

            return "redirect:/administrativo";
        }

        if (centroAprendizagemRepository.existsBySalaId(id)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Esta sala possui CAs vinculados. "
                    + "Você pode desabilitá-la, mas não excluí-la.");

            return "redirect:/administrativo";
        }
     // Verificar vinculos com solicitacoes

        if (solicitacaoCARepository.existsBySalaId(id)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Esta sala possui solicitações vinculadas "
                    + "e não pode ser excluída.");

            return "redirect:/administrativo";

        }
        disponibilidadeSalaRepository.deleteBySalaId(id);
        disponibilidadeSalaRepository.flush();

        salaRepository.delete(sala);

        redirectAttributes.addFlashAttribute("mensagem",
                "Sala excluída com sucesso!");

        return "redirect:/administrativo";
    }
 // Verificar atendimentos ainda nao encerrados

    private boolean possuiAtendimentosFuturos(
            List<SolicitacaoCA> solicitacoes) {

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));

        return solicitacoes.stream()
                .anyMatch(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                        .atTime(solicitacao.getHoraFim())));

    }
}