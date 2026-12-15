package com.example.controllers;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.models.Disciplina;
import com.example.models.DisponibilidadeSala;
import com.example.models.Sala;
import com.example.models.SolicitacaoCA;
import com.example.models.StatusSolicitacao;

import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.DisciplinaRepository;
import com.example.repositories.DisponibilidadeSalaRepository;
import com.example.repositories.SalaRepository;
import com.example.repositories.SolicitacaoCARepository;

@Controller
@RequestMapping("/administrativo")
@PreAuthorize("hasRole('ADMIN')")
public class AdministracaoController {

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final String PAGINA_ADMIN =
            "redirect:/administrativo";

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

    // Página administrativa
    @GetMapping
    public String administracao(Model model) {

        model.addAttribute("disciplinas",
                disciplinaRepository.findAllByOrderByNomeAsc());

        model.addAttribute("salas",
                salaRepository.findAllByOrderByNomeAsc());

        return "administrativo/index";
    }


    // GERENCIAMENTO DE DISCIPLINAS

    // Cadastrar disciplina
    @PostMapping("/disciplinas/cadastrar")
    public String cadastrarDisciplina(
            @RequestParam String nome,
            RedirectAttributes redirectAttributes) {

        nome = nome.trim();

        if (!nomeValido(nome)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Informe um nome válido para a disciplina.",
                    PAGINA_ADMIN);
        }

        if (disciplinaRepository.existsByNomeIgnoreCase(nome)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Essa disciplina já está cadastrada.",
                    PAGINA_ADMIN);
        }

        Disciplina disciplina = new Disciplina();

        disciplina.setNome(nome);
        disciplina.setAtivo(false);

        disciplinaRepository.save(disciplina);

        return redirecionarSucesso(
                redirectAttributes,
                "Disciplina cadastrada com sucesso!",
                PAGINA_ADMIN);
    }

    // Ativar ou desativar disciplina
    @PostMapping("/disciplinas/{id}/alterar-status")
    public String alterarStatusDisciplina(
            @PathVariable Long id,
            @RequestParam boolean ativo,
            RedirectAttributes redirectAttributes) {

        Disciplina disciplina = disciplinaRepository
                .findById(id).orElse(null);

        if (disciplina == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Disciplina não encontrada.",
                    PAGINA_ADMIN);
        }

        // Proteger atendimentos confirmados
        if (!ativo) {

            LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

            List<SolicitacaoCA> solicitacoes =
                    solicitacaoCARepository
                    .findByDisciplinaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                            id,
                            StatusSolicitacao.ACEITA,
                            agora.toLocalDate());

            if (possuiAtendimentosFuturos(solicitacoes, agora)) {
                return redirecionarErro(
                        redirectAttributes,
                        "Esta disciplina possui atendimentos confirmados "
                        + "que ainda não foram encerrados.",
                        PAGINA_ADMIN);
            }
        }

        disciplina.setAtivo(ativo);

        disciplinaRepository.save(disciplina);

        return redirecionarSucesso(
                redirectAttributes,
                "Disponibilidade da disciplina atualizada!",
                PAGINA_ADMIN);
    }

    // Excluir disciplina
    @PostMapping("/disciplinas/{id}/excluir")
    public String excluirDisciplina(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Disciplina disciplina = disciplinaRepository
                .findById(id).orElse(null);

        if (disciplina == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Disciplina não encontrada.",
                    PAGINA_ADMIN);
        }

        // Preservar vínculos com CAs
        if (centroAprendizagemRepository.existsByDisciplinaId(id)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Esta disciplina possui CAs vinculados. "
                    + "Você pode desabilitá-la, mas não excluí-la.",
                    PAGINA_ADMIN);
        }

        // Preservar vínculos com solicitações
        if (solicitacaoCARepository.existsByDisciplinaId(id)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Esta disciplina possui solicitações vinculadas "
                    + "e não pode ser excluída.",
                    PAGINA_ADMIN);
        }

        disciplinaRepository.delete(disciplina);

        return redirecionarSucesso(
                redirectAttributes,
                "Disciplina excluída com sucesso!",
                PAGINA_ADMIN);
    }


    // GERENCIAMENTO DE SALAS

    // Cadastrar sala
    @PostMapping("/salas/cadastrar")
    public String cadastrarSala(
            @RequestParam String nome,
            RedirectAttributes redirectAttributes) {

        nome = nome.trim();

        if (!nomeValido(nome)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Informe um nome válido para a sala.",
                    PAGINA_ADMIN);
        }

        if (salaRepository.existsByNomeIgnoreCase(nome)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Essa sala já está cadastrada.",
                    PAGINA_ADMIN);
        }

        Sala sala = new Sala();

        sala.setNome(nome);
        sala.setAtivo(false);

        salaRepository.save(sala);

        return redirecionarSucesso(
                redirectAttributes,
                "Sala cadastrada com sucesso!",
                PAGINA_ADMIN);
    }

    // Ativar ou desativar sala
    @PostMapping("/salas/{id}/alterar-status")
    public String alterarStatusSala(
            @PathVariable Long id,
            @RequestParam boolean ativo,
            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Sala não encontrada.",
                    PAGINA_ADMIN);
        }

        // Proteger atendimentos confirmados
        if (!ativo) {

            LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

            List<SolicitacaoCA> solicitacoes =
                    buscarAtendimentosSala(id, agora.toLocalDate());

            if (possuiAtendimentosFuturos(solicitacoes, agora)) {
                return redirecionarErro(
                        redirectAttributes,
                        "Esta sala possui atendimentos confirmados "
                        + "que ainda não foram encerrados.",
                        PAGINA_ADMIN);
            }
        }

        sala.setAtivo(ativo);

        salaRepository.save(sala);

        return redirecionarSucesso(
                redirectAttributes,
                "Disponibilidade da sala atualizada!",
                PAGINA_ADMIN);
    }

    // Excluir sala
    @Transactional
    @PostMapping("/salas/{id}/excluir")
    public String excluirSala(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Sala não encontrada.",
                    PAGINA_ADMIN);
        }

        // Preservar vínculos com CAs
        if (centroAprendizagemRepository.existsBySalaId(id)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Esta sala possui CAs vinculados. "
                    + "Você pode desabilitá-la, mas não excluí-la.",
                    PAGINA_ADMIN);
        }

        // Preservar vínculos com solicitações
        if (solicitacaoCARepository.existsBySalaId(id)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Esta sala possui solicitações vinculadas "
                    + "e não pode ser excluída.",
                    PAGINA_ADMIN);
        }

        // Remover disponibilidades antes da sala
        disponibilidadeSalaRepository.deleteBySalaId(id);
        disponibilidadeSalaRepository.flush();

        salaRepository.delete(sala);

        return redirecionarSucesso(
                redirectAttributes,
                "Sala excluída com sucesso!",
                PAGINA_ADMIN);
    }


    // GERENCIAMENTO DE HORÁRIOS

    // Exibir horários da sala
    @GetMapping("/salas/{id}/horarios")
    public String horariosSala(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {

        Sala sala = salaRepository.findById(id).orElse(null);

        if (sala == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Sala não encontrada.",
                    PAGINA_ADMIN);
        }

        List<DisponibilidadeSala> horarios =
                disponibilidadeSalaRepository
                .findBySalaIdOrderByDiaSemanaAscHoraInicioAsc(id);

        horarios.sort(Comparator
                .comparing(DisponibilidadeSala::getDiaSemana)
                .thenComparing(DisponibilidadeSala::getHoraInicio));

        model.addAttribute("sala", sala);
        model.addAttribute("horarios", horarios);
        model.addAttribute("diasSemana", DayOfWeek.values());

        return "administrativo/horarios";
    }

    // Cadastrar disponibilidade da sala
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

        String destino = paginaHorarios(id);

        if (sala == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Sala não encontrada.",
                    PAGINA_ADMIN);
        }

        if (!horaFim.isAfter(horaInicio)) {
            return redirecionarErro(
                    redirectAttributes,
                    "O horário final deve ser posterior ao inicial.",
                    destino);
        }

        // Verificar sobreposição de horários
        boolean conflito = disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(id, diaSemana)
                .stream()
                .anyMatch(horario ->
                        horaInicio.isBefore(horario.getHoraFim())
                        && horaFim.isAfter(horario.getHoraInicio()));

        if (conflito) {
            return redirecionarErro(
                    redirectAttributes,
                    "Já existe uma disponibilidade nesse período.",
                    destino);
        }

        DisponibilidadeSala disponibilidade =
                new DisponibilidadeSala();

        disponibilidade.setSala(sala);
        disponibilidade.setDiaSemana(diaSemana);
        disponibilidade.setHoraInicio(horaInicio);
        disponibilidade.setHoraFim(horaFim);

        disponibilidadeSalaRepository.save(disponibilidade);

        return redirecionarSucesso(
                redirectAttributes,
                "Disponibilidade cadastrada com sucesso!",
                destino);
    }

    // Excluir disponibilidade da sala
    @PostMapping("/salas/{id}/horarios/{horarioId}/excluir")
    public String excluirHorario(
            @PathVariable Long id,
            @PathVariable Long horarioId,
            RedirectAttributes redirectAttributes) {

        String destino = paginaHorarios(id);

        DisponibilidadeSala horario =
                disponibilidadeSalaRepository
                .findById(horarioId).orElse(null);

        if (horario == null
                || !horario.getSala().getId().equals(id)) {

            return redirecionarErro(
                    redirectAttributes,
                    "Disponibilidade não encontrada.",
                    destino);
        }

        // Proteger atendimentos que dependem do horário
        if (possuiAtendimentosDependentes(horario)) {
            return redirecionarErro(
                    redirectAttributes,
                    "Este horário não pode ser removido, pois "
                    + "existem atendimentos confirmados que "
                    + "dependem dessa disponibilidade.",
                    destino);
        }

        disponibilidadeSalaRepository.delete(horario);

        return redirecionarSucesso(
                redirectAttributes,
                "Disponibilidade removida com sucesso!",
                destino);
    }


    // MÉTODOS AUXILIARES

    // Validar nome de sala ou disciplina
    private boolean nomeValido(String nome) {

        return !nome.isEmpty() && nome.length() <= 255;
    }

    // Buscar atendimentos confirmados da sala
    private List<SolicitacaoCA> buscarAtendimentosSala(
            Long salaId,
            LocalDate data) {

        return solicitacaoCARepository
                .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        salaId,
                        StatusSolicitacao.ACEITA,
                        data);
    }

    // Verificar se o atendimento ainda não terminou
    private boolean atendimentoNaoEncerrado(
            SolicitacaoCA solicitacao,
            LocalDateTime agora) {

        return agora.isBefore(
                solicitacao.getDataAtendimento()
                        .atTime(solicitacao.getHoraFim()));
    }

    // Verificar atendimentos ainda não encerrados
    private boolean possuiAtendimentosFuturos(
            List<SolicitacaoCA> solicitacoes,
            LocalDateTime agora) {

        return solicitacoes.stream()
                .anyMatch(solicitacao ->
                        atendimentoNaoEncerrado(solicitacao, agora));
    }

    // Verificar dependência de uma disponibilidade
    private boolean possuiAtendimentosDependentes(
            DisponibilidadeSala horario) {

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        Long salaId = horario.getSala().getId();

        List<SolicitacaoCA> solicitacoes =
                buscarAtendimentosSala(
                        salaId, agora.toLocalDate());

        List<DisponibilidadeSala> outrosHorarios =
                disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(
                        salaId,
                        horario.getDiaSemana())
                .stream()
                .filter(h -> !h.getId().equals(horario.getId()))
                .toList();

        for (SolicitacaoCA solicitacao : solicitacoes) {

            if (!atendimentoNaoEncerrado(solicitacao, agora)) {
                continue;
            }

            if (solicitacao.getDataAtendimento().getDayOfWeek()
                    != horario.getDiaSemana()) {
                continue;
            }

            // Verificar se outro horário comporta o atendimento
            boolean possuiOutraDisponibilidade =
                    outrosHorarios.stream()
                    .anyMatch(h ->
                            !solicitacao.getHoraInicio()
                                    .isBefore(h.getHoraInicio())
                            && !solicitacao.getHoraFim()
                                    .isAfter(h.getHoraFim()));

            if (!possuiOutraDisponibilidade) {
                return true;
            }
        }

        return false;
    }

    // Redirecionar para os horários da sala
    private String paginaHorarios(Long salaId) {

        return PAGINA_ADMIN + "/salas/" + salaId + "/horarios";
    }

    // Redirecionar com mensagem de erro
    private String redirecionarErro(
            RedirectAttributes redirectAttributes,
            String mensagem,
            String destino) {

        redirectAttributes.addFlashAttribute("erro", mensagem);

        return destino;
    }

    // Redirecionar com mensagem de sucesso
    private String redirecionarSucesso(
            RedirectAttributes redirectAttributes,
            String mensagem,
            String destino) {

        redirectAttributes.addFlashAttribute("mensagem", mensagem);

        return destino;
    }
}