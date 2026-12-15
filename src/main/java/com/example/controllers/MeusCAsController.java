package com.example.controllers;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.models.CentroAprendizagem;
import com.example.models.Disciplina;
import com.example.models.DisponibilidadeSala;
import com.example.models.InscricaoCA;
import com.example.models.Sala;
import com.example.models.SolicitacaoCA;
import com.example.models.StatusInscricao;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.CancelamentoCARepository;
import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.DisciplinaRepository;
import com.example.repositories.DisponibilidadeSalaRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.SalaRepository;
import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;

import com.example.services.CancelamentoCAService;


@Controller
@RequestMapping("/meus-cas")
@PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
public class MeusCAsController {

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

    @Autowired
    private DisciplinaRepository disciplinaRepository;

    @Autowired
    private SalaRepository salaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private DisponibilidadeSalaRepository disponibilidadeSalaRepository;

    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private CancelamentoCAService cancelamentoCAService;

    @Autowired
    private CancelamentoCARepository cancelamentoCARepository;


    // Exibir pagina Meus CAs

    @GetMapping
    public String meusCAs(
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Usuario responsavel = usuarioRepository
                .findByMatricula(authentication.getName());

        if (responsavel == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Usuário não encontrado.");

            return "redirect:/";
        }

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(papel ->
                        "ROLE_ADMIN".equals(papel.getAuthority()));

        List<CentroAprendizagem> cas;

        if (isAdmin) {

            cas = centroAprendizagemRepository.findAll();

        } else {

            cas = centroAprendizagemRepository
                    .findByResponsavelId(responsavel.getId());
        }

        cas.sort(
                Comparator.comparing(CentroAprendizagem::getDiaSemana)
                .thenComparing(CentroAprendizagem::getHoraInicio)
        );

        long casAtivos = cas.stream()
                .filter(CentroAprendizagem::isAtivo)
                .count();

        Map<Long, Long> inscritosPorCA = new HashMap<>();

        Map<Long, LocalDate> proximasDatas = new HashMap<>();

        Map<Long, Boolean> ocorrenciasCanceladas = new HashMap<>();

        ZonedDateTime momentoAtual =
                ZonedDateTime.now(ZoneId.of("America/Fortaleza"));

        LocalDate hoje = momentoAtual.toLocalDate();

        LocalTime agora = momentoAtual.toLocalTime();


        // Definir data minima para cancelamento de ocorrencias

        LocalDate dataMinimaCancelamento = hoje.plusDays(1);

        if (agora.isAfter(LocalTime.of(17, 0))) {

            dataMinimaCancelamento = hoje.plusDays(2);

        }

        model.addAttribute(
                "dataMinimaCancelamento",
                dataMinimaCancelamento);


        for (CentroAprendizagem ca : cas) {

            if (!ca.isAtivo()) {

                continue;

            }

            LocalDate proximaData = hoje.with(
                    TemporalAdjusters.nextOrSame(ca.getDiaSemana())
            );

            if (proximaData.equals(hoje)
                    && !agora.isBefore(ca.getHoraFim())) {

                proximaData = proximaData.plusWeeks(1);

            }

            long inscritos = inscricaoCARepository
                    .countByCaIdAndDataAtendimentoAndStatus(
                            ca.getId(),
                            proximaData,
                            StatusInscricao.CONFIRMADA
                    );

            inscritosPorCA.put(ca.getId(), inscritos);

            proximasDatas.put(ca.getId(), proximaData);


            // Verificar se a proxima ocorrencia foi cancelada

            ocorrenciasCanceladas.put(
                    ca.getId(),
                    cancelamentoCARepository
                            .existsByCaIdAndDataAtendimento(
                                    ca.getId(),
                                    proximaData));

        }

        model.addAttribute("inscritosPorCA", inscritosPorCA);

        model.addAttribute("proximasDatas", proximasDatas);

        model.addAttribute(
                "ocorrenciasCanceladas",
                ocorrenciasCanceladas);

        model.addAttribute("cas", cas);

        model.addAttribute("casAtivos", casAtivos);

        model.addAttribute("disciplinas",
                disciplinaRepository.findByAtivoTrueOrderByNomeAsc());

        model.addAttribute("salas",
                salaRepository.findByAtivoTrueOrderByNomeAsc());

        model.addAttribute("diasSemana", DayOfWeek.values());

        model.addAttribute("responsavel", responsavel);

        model.addAttribute("isAdmin", isAdmin);

        return "meus-cas/index";
    }


    // Cadastrar novo CA

    @PostMapping("/cadastrar")
    public String cadastrarCA(

            @RequestParam Long disciplinaId,

            @RequestParam Long salaId,

            @RequestParam DayOfWeek diaSemana,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaInicio,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaFim,

            @RequestParam int limiteAlunos,

            Authentication authentication,

            RedirectAttributes redirectAttributes) {


        // Identificar responsavel

        Usuario responsavel = usuarioRepository
                .findByMatricula(authentication.getName());

        if (responsavel == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Usuário não encontrado.");

            return "redirect:/meus-cas";
        }


        // Verificar disciplina

        Disciplina disciplina = disciplinaRepository
                .findById(disciplinaId).orElse(null);

        if (disciplina == null || !disciplina.isAtivo()) {

            redirectAttributes.addFlashAttribute("erro",
                    "Disciplina indisponível.");

            return "redirect:/meus-cas";
        }


        // Verificar sala

        Sala sala = salaRepository
                .findById(salaId).orElse(null);

        if (sala == null || !sala.isAtivo()) {

            redirectAttributes.addFlashAttribute("erro",
                    "Sala indisponível.");

            return "redirect:/meus-cas";
        }


        // Validar horario

        if (!horaFim.isAfter(horaInicio)) {

            redirectAttributes.addFlashAttribute("erro",
                    "O horário final deve ser posterior ao inicial.");

            return "redirect:/meus-cas";
        }


        // Validar limite de alunos

        if (limiteAlunos <= 0) {

            redirectAttributes.addFlashAttribute("erro",
                    "O limite de alunos deve ser maior que zero.");

            return "redirect:/meus-cas";
        }


        // Consultar disponibilidade da sala

        List<DisponibilidadeSala> horarios =
                disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(salaId, diaSemana);

        boolean salaDisponivel = horarios.stream()
                .anyMatch(horario ->

                    !horaInicio.isBefore(horario.getHoraInicio())

                    &&

                    !horaFim.isAfter(horario.getHoraFim())
                );

        if (!salaDisponivel) {

            redirectAttributes.addFlashAttribute("erro",
                    "A sala não está disponível no horário informado.");

            return "redirect:/meus-cas";
        }


        // Verificar conflito de horario da sala

        boolean conflitoSala = centroAprendizagemRepository
                .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
                        salaId,
                        diaSemana,
                        horaFim,
                        horaInicio
                );

        if (conflitoSala) {

            redirectAttributes.addFlashAttribute("erro",
                    "Já existe um CA nesta sala durante esse horário.");

            return "redirect:/meus-cas";
        }


        // Verificar conflito de horario do responsavel

        boolean conflitoResponsavel = centroAprendizagemRepository
                .existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
                        responsavel.getId(),
                        diaSemana,
                        horaFim,
                        horaInicio
                );

        if (conflitoResponsavel) {

            redirectAttributes.addFlashAttribute("erro",
                    "Você já possui um CA durante esse horário.");

            return "redirect:/meus-cas";
        }


        // Data atual

        LocalDate hoje = LocalDate.now(
                ZoneId.of("America/Fortaleza"));


        // Buscar atendimentos solicitados da sala

        List<SolicitacaoCA> solicitacoesSala =
                solicitacaoCARepository
                .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        salaId,
                        StatusSolicitacao.ACEITA,
                        hoje);


        // Verificar conflitos da sala

        if (possuiConflitoSolicitacao(
                solicitacoesSala,
                diaSemana,
                horaInicio,
                horaFim)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Esta sala possui um atendimento solicitado "
                    + "e confirmado que conflita com o horário informado.");

            return "redirect:/meus-cas";

        }


        // Buscar atendimentos solicitados do responsavel

        List<SolicitacaoCA> solicitacoesResponsavel =
                solicitacaoCARepository
                .findByResponsavelIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        responsavel.getId(),
                        StatusSolicitacao.ACEITA,
                        hoje);


        // Verificar conflitos do responsavel

        if (possuiConflitoSolicitacao(
                solicitacoesResponsavel,
                diaSemana,
                horaInicio,
                horaFim)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Você possui um atendimento solicitado "
                    + "e confirmado que conflita com esse horário.");

            return "redirect:/meus-cas";

        }


        // Criar novo CA

        CentroAprendizagem ca = new CentroAprendizagem();

        ca.setResponsavel(responsavel);
        ca.setDisciplina(disciplina);
        ca.setSala(sala);
        ca.setDiaSemana(diaSemana);
        ca.setHoraInicio(horaInicio);
        ca.setHoraFim(horaFim);
        ca.setLimiteAlunos(limiteAlunos);
        ca.setAtivo(true);

        centroAprendizagemRepository.save(ca);

        redirectAttributes.addFlashAttribute("mensagem",
                "Centro de Aprendizagem cadastrado com sucesso!");

        return "redirect:/meus-cas";
    }


    // Excluir CA

    @PostMapping("/{id}/excluir")
    public String excluirCA(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {


        // Buscar CA

        CentroAprendizagem ca = centroAprendizagemRepository
                .findById(id).orElse(null);

        if (ca == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Centro de Aprendizagem não encontrado.");

            return "redirect:/meus-cas";
        }


        // Verificar permissao

        if (!podeGerenciarCA(ca, authentication)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Você não possui permissão para excluir este CA.");

            return "redirect:/meus-cas";
        }


        // Verificar se o CA possui inscricoes

        if (inscricaoCARepository.existsByCaId(id)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Este CA possui inscrições vinculadas "
                    + "e não pode ser excluído.");

            return "redirect:/meus-cas";
        }


        // Proteger historico de cancelamentos

        if (cancelamentoCARepository.existsByCaId(id)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Este CA possui histórico de cancelamentos "
                    + "e não pode ser excluído.");

            return "redirect:/meus-cas";

        }


        // Excluir CA

        centroAprendizagemRepository.delete(ca);

        redirectAttributes.addFlashAttribute("mensagem",
                "Centro de Aprendizagem excluído com sucesso!");

        return "redirect:/meus-cas";
    }


    // Exibir pagina de edicao

    @GetMapping("/{id}/editar")
    public String editarCA(
            @PathVariable Long id,
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        CentroAprendizagem ca = centroAprendizagemRepository
                .findById(id).orElse(null);

        if (ca == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Centro de Aprendizagem não encontrado.");

            return "redirect:/meus-cas";
        }

        if (!podeGerenciarCA(ca, authentication)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Você não possui permissão para editar este CA.");

            return "redirect:/meus-cas";
        }

        model.addAttribute("ca", ca);

        model.addAttribute("disciplinas",
                disciplinaRepository.findByAtivoTrueOrderByNomeAsc());

        model.addAttribute("salas",
                salaRepository.findByAtivoTrueOrderByNomeAsc());

        model.addAttribute("diasSemana", DayOfWeek.values());

        return "meus-cas/editar";
    }


    // Salvar edicao do CA

    @PostMapping("/{id}/editar")
    public String salvarEdicaoCA(

            @PathVariable Long id,

            @RequestParam Long disciplinaId,

            @RequestParam Long salaId,

            @RequestParam DayOfWeek diaSemana,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaInicio,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaFim,

            @RequestParam int limiteAlunos,

            Authentication authentication,

            RedirectAttributes redirectAttributes) {


        // Buscar CA

        CentroAprendizagem ca = centroAprendizagemRepository
                .findById(id).orElse(null);

        if (ca == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Centro de Aprendizagem não encontrado.");

            return "redirect:/meus-cas";
        }


        // Verificar permissao

        if (!podeGerenciarCA(ca, authentication)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Você não possui permissão para editar este CA.");

            return "redirect:/meus-cas";
        }


        String paginaEdicao = "redirect:/meus-cas/" + id + "/editar";


        // Validar disciplina

        Disciplina disciplina = disciplinaRepository
                .findById(disciplinaId).orElse(null);

        if (disciplina == null || !disciplina.isAtivo()) {

            redirectAttributes.addFlashAttribute("erro",
                    "Disciplina indisponível.");

            return paginaEdicao;
        }


        // Validar sala

        Sala sala = salaRepository
                .findById(salaId).orElse(null);

        if (sala == null || !sala.isAtivo()) {

            redirectAttributes.addFlashAttribute("erro",
                    "Sala indisponível.");

            return paginaEdicao;
        }


        // Validar horarios

        if (!horaFim.isAfter(horaInicio)) {

            redirectAttributes.addFlashAttribute("erro",
                    "O horário final deve ser posterior ao inicial.");

            return paginaEdicao;
        }


        // Validar limite de alunos

        if (limiteAlunos <= 0) {

            redirectAttributes.addFlashAttribute("erro",
                    "O limite de alunos deve ser maior que zero.");

            return paginaEdicao;
        }


        // Verificar disponibilidade da sala

        List<DisponibilidadeSala> horarios =
                disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(salaId, diaSemana);

        boolean salaDisponivel = horarios.stream()
                .anyMatch(horario ->

                    !horaInicio.isBefore(horario.getHoraInicio())

                    &&

                    !horaFim.isAfter(horario.getHoraFim())
                );

        if (!salaDisponivel) {

            redirectAttributes.addFlashAttribute("erro",
                    "A sala não está disponível no horário informado.");

            return paginaEdicao;
        }


        // Verificar conflitos na sala, ignorando o proprio CA

        boolean conflitoSala = centroAprendizagemRepository
                .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                        salaId,
                        diaSemana,
                        horaFim,
                        horaInicio,
                        id
                );

        if (conflitoSala) {

            redirectAttributes.addFlashAttribute("erro",
                    "Já existe outro CA nesta sala durante esse horário.");

            return paginaEdicao;
        }


        // Verificar conflitos do responsavel original

        boolean conflitoResponsavel = centroAprendizagemRepository
                .existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                        ca.getResponsavel().getId(),
                        diaSemana,
                        horaFim,
                        horaInicio,
                        id
                );

        if (conflitoResponsavel) {

            redirectAttributes.addFlashAttribute("erro",
                    "O responsável já possui outro CA nesse horário.");

            return paginaEdicao;
        }


        // Verificar conflitos com atendimentos solicitados

        LocalDate hoje = LocalDate.now(
                ZoneId.of("America/Fortaleza"));


        // Buscar atendimentos confirmados da sala

        List<SolicitacaoCA> solicitacoesSala =
                solicitacaoCARepository
                .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        salaId,
                        StatusSolicitacao.ACEITA,
                        hoje);


        // Verificar conflitos da sala

        if (possuiConflitoSolicitacao(
                solicitacoesSala,
                diaSemana,
                horaInicio,
                horaFim)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Esta sala possui um atendimento solicitado "
                    + "que conflita com o horário informado.");

            return paginaEdicao;

        }


        // Buscar atendimentos confirmados do responsavel

        List<SolicitacaoCA> solicitacoesResponsavel =
                solicitacaoCARepository
                .findByResponsavelIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        ca.getResponsavel().getId(),
                        StatusSolicitacao.ACEITA,
                        hoje);


        // Verificar conflitos do responsavel

        if (possuiConflitoSolicitacao(
                solicitacoesResponsavel,
                diaSemana,
                horaInicio,
                horaFim)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "O responsável possui um atendimento solicitado "
                    + "que conflita com esse horário.");

            return paginaEdicao;

        }


        // Impedir alteracoes em CAs com atendimentos confirmados

        if (possuiInscricoesFuturas(ca)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Este CA possui alunos inscritos em atendimentos "
                    + "que ainda não foram encerrados. "
                    + "Não é possível editá-lo.");

            return paginaEdicao;

        }


        // Atualizar informacoes

        ca.setDisciplina(disciplina);
        ca.setSala(sala);
        ca.setDiaSemana(diaSemana);
        ca.setHoraInicio(horaInicio);
        ca.setHoraFim(horaFim);
        ca.setLimiteAlunos(limiteAlunos);


        // Salvar alteracoes

        centroAprendizagemRepository.save(ca);

        redirectAttributes.addFlashAttribute("mensagem",
                "Centro de Aprendizagem atualizado com sucesso!");

        return "redirect:/meus-cas";
    }


    // Verificar permissao para gerenciar CA

    private boolean podeGerenciarCA(
            CentroAprendizagem ca,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(papel ->
                        "ROLE_ADMIN".equals(papel.getAuthority()));

        boolean isResponsavel = authentication.getName()
                .equals(ca.getResponsavel().getMatricula());

        return isAdmin || isResponsavel;
    }


    // Ativar ou desativar CA

    @PostMapping("/{id}/alterar-status")
    public String alterarStatusCA(
            @PathVariable Long id,
            @RequestParam boolean ativo,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {


        // Buscar CA

        CentroAprendizagem ca = centroAprendizagemRepository
                .findById(id).orElse(null);

        if (ca == null) {

            redirectAttributes.addFlashAttribute("erro",
                    "Centro de Aprendizagem não encontrado.");

            return "redirect:/meus-cas";
        }


        // Verificar permissao

        if (!podeGerenciarCA(ca, authentication)) {

            redirectAttributes.addFlashAttribute("erro",
                    "Você não possui permissão para alterar este CA.");

            return "redirect:/meus-cas";
        }


        // Verificar se o CA ja possui o status solicitado

        if (ca.isAtivo() == ativo) {

            return "redirect:/meus-cas";
        }


        // Validacoes para reativacao

        if (ativo) {


            // Verificar disciplina

            if (!ca.getDisciplina().isAtivo()) {

                redirectAttributes.addFlashAttribute("erro",
                        "Não é possível reativar o CA. "
                        + "A disciplina está desabilitada.");

                return "redirect:/meus-cas";
            }


            // Verificar sala

            if (!ca.getSala().isAtivo()) {

                redirectAttributes.addFlashAttribute("erro",
                        "Não é possível reativar o CA. "
                        + "A sala está desabilitada.");

                return "redirect:/meus-cas";
            }


            // Verificar disponibilidade da sala

            List<DisponibilidadeSala> horarios =
                    disponibilidadeSalaRepository
                    .findBySalaIdAndDiaSemana(
                            ca.getSala().getId(),
                            ca.getDiaSemana()
                    );

            boolean salaDisponivel = horarios.stream()
                    .anyMatch(horario ->

                        !ca.getHoraInicio()
                            .isBefore(horario.getHoraInicio())

                        &&

                        !ca.getHoraFim()
                            .isAfter(horario.getHoraFim())
                    );

            if (!salaDisponivel) {

                redirectAttributes.addFlashAttribute("erro",
                        "A sala não está mais disponível "
                        + "no horário deste CA.");

                return "redirect:/meus-cas";
            }


            // Verificar conflito de horario da sala

            boolean conflitoSala = centroAprendizagemRepository
                    .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                            ca.getSala().getId(),
                            ca.getDiaSemana(),
                            ca.getHoraFim(),
                            ca.getHoraInicio(),
                            ca.getId()
                    );

            if (conflitoSala) {

                redirectAttributes.addFlashAttribute("erro",
                        "Já existe outro CA ocupando esta sala "
                        + "durante esse horário.");

                return "redirect:/meus-cas";
            }


            // Verificar conflito do responsavel

            boolean conflitoResponsavel = centroAprendizagemRepository
                    .existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                            ca.getResponsavel().getId(),
                            ca.getDiaSemana(),
                            ca.getHoraFim(),
                            ca.getHoraInicio(),
                            ca.getId()
                    );

            if (conflitoResponsavel) {

                redirectAttributes.addFlashAttribute("erro",
                        "O responsável já possui outro CA "
                        + "durante esse horário.");

                return "redirect:/meus-cas";
            }


            // Verificar conflitos com atendimentos solicitados

            LocalDate hoje = LocalDate.now(
                    ZoneId.of("America/Fortaleza"));


            // Buscar atendimentos confirmados da sala

            List<SolicitacaoCA> solicitacoesSala =
                    solicitacaoCARepository
                    .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                            ca.getSala().getId(),
                            StatusSolicitacao.ACEITA,
                            hoje);


            // Verificar conflitos da sala

            if (possuiConflitoSolicitacao(
                    solicitacoesSala,
                    ca.getDiaSemana(),
                    ca.getHoraInicio(),
                    ca.getHoraFim())) {

                redirectAttributes.addFlashAttribute(
                        "erro",
                        "Não foi possível reativar o CA. "
                        + "A sala possui um atendimento solicitado "
                        + "nesse horário.");

                return "redirect:/meus-cas";

            }


            // Buscar atendimentos confirmados do responsavel

            List<SolicitacaoCA> solicitacoesResponsavel =
                    solicitacaoCARepository
                    .findByResponsavelIdAndStatusAndDataAtendimentoGreaterThanEqual(
                            ca.getResponsavel().getId(),
                            StatusSolicitacao.ACEITA,
                            hoje);


            // Verificar conflitos do responsavel

            if (possuiConflitoSolicitacao(
                    solicitacoesResponsavel,
                    ca.getDiaSemana(),
                    ca.getHoraInicio(),
                    ca.getHoraFim())) {

                redirectAttributes.addFlashAttribute(
                        "erro",
                        "Não foi possível reativar o CA. "
                        + "O responsável possui outro atendimento "
                        + "nesse horário.");

                return "redirect:/meus-cas";

            }
        }


        // Impedir desativacao com atendimentos confirmados

        if (!ativo && possuiInscricoesFuturas(ca)) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    "Este CA possui alunos inscritos em atendimentos "
                    + "que ainda não foram encerrados. "
                    + "Não é possível desativá-lo.");

            return "redirect:/meus-cas";

        }


        // Alterar status

        ca.setAtivo(ativo);

        centroAprendizagemRepository.save(ca);


        // Mensagem de sucesso

        if (ativo) {

            redirectAttributes.addFlashAttribute("mensagem",
                    "Centro de Aprendizagem reativado com sucesso!");

        } else {

            redirectAttributes.addFlashAttribute("mensagem",
                    "Centro de Aprendizagem desativado com sucesso!");
        }

        return "redirect:/meus-cas";
    }


    // Buscar salas disponiveis

    @GetMapping("/salas-disponiveis")
    @ResponseBody
    public List<Map<String, Object>> buscarSalasDisponiveis(

            @RequestParam DayOfWeek diaSemana,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaInicio,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime horaFim,

            @RequestParam(required = false) Long caId,

            Authentication authentication) {

        List<Map<String, Object>> resultado = new ArrayList<>();


        // Verificar se o horario e valido

        if (!horaFim.isAfter(horaInicio)) {

            return resultado;
        }


        // Verificar permissao quando estiver editando um CA

        if (caId != null) {

            CentroAprendizagem ca = centroAprendizagemRepository
                    .findById(caId).orElse(null);

            if (ca == null) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND);
            }

            if (!podeGerenciarCA(ca, authentication)) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN);
            }
        }


        // Buscar todas as salas habilitadas

        List<Sala> salas =
                salaRepository.findByAtivoTrueOrderByNomeAsc();


        for (Sala sala : salas) {


            // Verificar disponibilidade cadastrada pelo admin

            List<DisponibilidadeSala> horarios =
                    disponibilidadeSalaRepository
                    .findBySalaIdAndDiaSemana(
                            sala.getId(),
                            diaSemana
                    );

            boolean disponivel = horarios.stream()
                    .anyMatch(horario ->

                        !horaInicio.isBefore(horario.getHoraInicio())

                        &&

                        !horaFim.isAfter(horario.getHoraFim())
                    );

            if (!disponivel) {

                continue;
            }


            // Verificar conflitos com outros CAs

            boolean conflito;

            if (caId == null) {

                conflito = centroAprendizagemRepository
                        .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
                                sala.getId(),
                                diaSemana,
                                horaFim,
                                horaInicio
                        );

            } else {

                conflito = centroAprendizagemRepository
                        .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                                sala.getId(),
                                diaSemana,
                                horaFim,
                                horaInicio,
                                caId
                        );
            }


            // Adicionar sala ao resultado

            if (!conflito) {

                resultado.add(Map.of(
                        "id", sala.getId(),
                        "nome", sala.getNome()
                ));
            }
        }

        return resultado;
    }


    // Verificar conflito com atendimentos solicitados

    private boolean possuiConflitoSolicitacao(

            List<SolicitacaoCA> solicitacoes,

            DayOfWeek diaSemana,

            LocalTime horaInicio,

            LocalTime horaFim) {


        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));


        return solicitacoes.stream()


                // Ignorar atendimentos encerrados

                .filter(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                        .atTime(solicitacao.getHoraFim())))


                // Verificar o dia da semana

                .filter(solicitacao ->
                        solicitacao.getDataAtendimento()
                        .getDayOfWeek() == diaSemana)


                // Verificar sobreposicao dos horarios

                .anyMatch(solicitacao ->

                        horaInicio.isBefore(
                                solicitacao.getHoraFim())

                        &&

                        horaFim.isAfter(
                                solicitacao.getHoraInicio()));

    }


    // Verificar se o CA possui inscricoes ainda nao encerradas

    private boolean possuiInscricoesFuturas(
            CentroAprendizagem ca) {

        LocalDateTime agora = LocalDateTime.now(
                ZoneId.of("America/Fortaleza"));

        List<InscricaoCA> inscricoes =
                inscricaoCARepository
                .findByCaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        ca.getId(),
                        StatusInscricao.CONFIRMADA,
                        agora.toLocalDate());

        return inscricoes.stream()
                .anyMatch(inscricao -> agora.isBefore(
                        inscricao.getDataAtendimento()
                        .atTime(ca.getHoraFim())));

    }


    // Cancelar uma ocorrencia de CA fixo

    @PostMapping("/{id}/cancelar-ocorrencia")
    public String cancelarOcorrencia(

            @PathVariable Long id,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dataAtendimento,

            Authentication authentication,

            RedirectAttributes redirectAttributes) {

        try {

            cancelamentoCAService.cancelarOcorrencia(
                    id,
                    dataAtendimento,
                    authentication);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Ocorrência cancelada com sucesso. "
                    + "As inscrições desta data foram canceladas.");

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "erro",
                    e.getMessage());

        }

        return "redirect:/meus-cas";

    }

}