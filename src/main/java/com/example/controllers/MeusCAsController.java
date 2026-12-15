package com.example.controllers;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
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

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final LocalTime HORARIO_LIMITE =
            LocalTime.of(17, 0);

    private static final String PAGINA_CAS =
            "redirect:/meus-cas";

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

    // Exibir CAs do responsável
    @GetMapping
    public String meusCAs(
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Usuario responsavel = usuarioRepository
                .findByMatricula(authentication.getName());

        if (responsavel == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Usuário não encontrado.",
                    "redirect:/");
        }

        boolean isAdmin = isAdmin(authentication);

        // O administrador pode visualizar todos os CAs
        List<CentroAprendizagem> cas = isAdmin
                ? centroAprendizagemRepository.findAll()
                : centroAprendizagemRepository
                        .findByResponsavelId(responsavel.getId());

        cas.sort(Comparator
                .comparing(CentroAprendizagem::getDiaSemana)
                .thenComparing(CentroAprendizagem::getHoraInicio));

        long casAtivos = cas.stream()
                .filter(CentroAprendizagem::isAtivo)
                .count();

        Map<Long, Long> inscritosPorCA = new HashMap<>();
        Map<Long, LocalDate> proximasDatas = new HashMap<>();
        Map<Long, Boolean> ocorrenciasCanceladas = new HashMap<>();

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        LocalDate dataMinimaCancelamento =
                agora.toLocalDate().plusDays(
                        agora.toLocalTime().isAfter(HORARIO_LIMITE)
                                ? 2 : 1);

        // Informações das próximas ocorrências
        for (CentroAprendizagem ca : cas) {

            if (!ca.isAtivo()) {
                continue;
            }

            Long caId = ca.getId();

            LocalDate proximaData = calcularProximaData(ca, agora);

            long inscritos = inscricaoCARepository
                    .countByCaIdAndDataAtendimentoAndStatus(
                            caId,
                            proximaData,
                            StatusInscricao.CONFIRMADA);

            boolean cancelada = cancelamentoCARepository
                    .existsByCaIdAndDataAtendimento(
                            caId, proximaData);

            inscritosPorCA.put(caId, inscritos);
            proximasDatas.put(caId, proximaData);
            ocorrenciasCanceladas.put(caId, cancelada);
        }

        model.addAttribute("cas", cas);
        model.addAttribute("casAtivos", casAtivos);
        model.addAttribute("inscritosPorCA", inscritosPorCA);
        model.addAttribute("proximasDatas", proximasDatas);
        model.addAttribute("ocorrenciasCanceladas", ocorrenciasCanceladas);
        model.addAttribute("dataMinimaCancelamento", dataMinimaCancelamento);
        model.addAttribute("responsavel", responsavel);
        model.addAttribute("isAdmin", isAdmin);

        adicionarOpcoesFormulario(model);

        return "meus-cas/index";
    }

    // Cadastrar CA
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

        Usuario responsavel = usuarioRepository
                .findByMatricula(authentication.getName());

        if (responsavel == null) {
            return redirecionarErro(
                    redirectAttributes,
                    "Usuário não encontrado.",
                    PAGINA_CAS);
        }

        Disciplina disciplina = disciplinaRepository
                .findById(disciplinaId).orElse(null);

        Sala sala = salaRepository
                .findById(salaId).orElse(null);

        try {
            validarDadosCA(
                    disciplina,
                    sala,
                    diaSemana,
                    horaInicio,
                    horaFim,
                    limiteAlunos);

            validarConflitos(
                    salaId,
                    responsavel.getId(),
                    diaSemana,
                    horaInicio,
                    horaFim,
                    null);

            CentroAprendizagem ca = new CentroAprendizagem();

            ca.setResponsavel(responsavel);
            ca.setAtivo(true);

            preencherCA(
                    ca,
                    disciplina,
                    sala,
                    diaSemana,
                    horaInicio,
                    horaFim,
                    limiteAlunos);

            centroAprendizagemRepository.save(ca);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Centro de Aprendizagem cadastrado com sucesso!");

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return PAGINA_CAS;
    }

    // Excluir CA
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @PostMapping("/{id}/excluir")
    public String excluirCA(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            CentroAprendizagem ca = centroAprendizagemRepository
                    .buscarParaInscricao(id)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Centro de Aprendizagem não encontrado."));

            validarPermissao(ca, authentication);

            // Impedir exclusão com inscrições ainda não encerradas
            if (possuiInscricoesFuturas(ca)) {
                throw new IllegalArgumentException(
                        "Este CA possui alunos inscritos "
                        + "e não pode ser excluído.");
            }

            // Excluir inscrições vinculadas
            inscricaoCARepository.deleteByCaId(id);
            inscricaoCARepository.flush();

            // Excluir cancelamentos vinculados
            cancelamentoCARepository.deleteByCaId(id);
            cancelamentoCARepository.flush();

            // Excluir CA
            centroAprendizagemRepository.delete(ca);
            centroAprendizagemRepository.flush();

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Centro de Aprendizagem excluído com sucesso!");

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return PAGINA_CAS;
    }

    // Exibir formulário de edição
    @GetMapping("/{id}/editar")
    public String editarCA(
            @PathVariable Long id,
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            CentroAprendizagem ca = buscarCA(id);

            validarPermissao(ca, authentication);

            model.addAttribute("ca", ca);

            adicionarOpcoesFormulario(model);

            return "meus-cas/editar";

        } catch (IllegalArgumentException e) {
            return redirecionarErro(
                    redirectAttributes,
                    e.getMessage(),
                    PAGINA_CAS);
        }
    }

    // Salvar alterações do CA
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

        CentroAprendizagem ca;

        try {
            ca = buscarCA(id);

            validarPermissao(ca, authentication);

        } catch (IllegalArgumentException e) {
            return redirecionarErro(
                    redirectAttributes,
                    e.getMessage(),
                    PAGINA_CAS);
        }

        Disciplina disciplina = disciplinaRepository
                .findById(disciplinaId).orElse(null);

        Sala sala = salaRepository
                .findById(salaId).orElse(null);

        try {
            validarDadosCA(
                    disciplina,
                    sala,
                    diaSemana,
                    horaInicio,
                    horaFim,
                    limiteAlunos);

            validarConflitos(
                    salaId,
                    ca.getResponsavel().getId(),
                    diaSemana,
                    horaInicio,
                    horaFim,
                    id);

            // Impedir alterações com inscrições futuras
            if (possuiInscricoesFuturas(ca)) {
                throw new IllegalArgumentException(
                        "Este CA possui alunos inscritos em atendimentos "
                        + "que ainda não foram encerrados. "
                        + "Não é possível editá-lo.");
            }

            preencherCA(
                    ca,
                    disciplina,
                    sala,
                    diaSemana,
                    horaInicio,
                    horaFim,
                    limiteAlunos);

            centroAprendizagemRepository.save(ca);

            redirectAttributes.addFlashAttribute(
                    "mensagem",
                    "Centro de Aprendizagem atualizado com sucesso!");

            return PAGINA_CAS;

        } catch (IllegalArgumentException e) {
            return redirecionarErro(
                    redirectAttributes,
                    e.getMessage(),
                    PAGINA_CAS + "/" + id + "/editar");
        }
    }

    // Ativar ou desativar CA
    @PostMapping("/{id}/alterar-status")
    public String alterarStatusCA(
            @PathVariable Long id,
            @RequestParam boolean ativo,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            CentroAprendizagem ca = buscarCA(id);

            validarPermissao(ca, authentication);

            if (ca.isAtivo() == ativo) {
                return PAGINA_CAS;
            }

            // Revalidar disponibilidade antes da reativação
            if (ativo) {
                validarDadosCA(
                        ca.getDisciplina(),
                        ca.getSala(),
                        ca.getDiaSemana(),
                        ca.getHoraInicio(),
                        ca.getHoraFim(),
                        ca.getLimiteAlunos());

                validarConflitos(
                        ca.getSala().getId(),
                        ca.getResponsavel().getId(),
                        ca.getDiaSemana(),
                        ca.getHoraInicio(),
                        ca.getHoraFim(),
                        ca.getId());
            }

            // Impedir desativação com inscrições futuras
            if (!ativo && possuiInscricoesFuturas(ca)) {
                throw new IllegalArgumentException(
                        "Este CA possui alunos inscritos em atendimentos "
                        + "que ainda não foram encerrados. "
                        + "Não é possível desativá-lo.");
            }

            ca.setAtivo(ativo);

            centroAprendizagemRepository.save(ca);

            String mensagem = ativo
                    ? "Centro de Aprendizagem reativado com sucesso!"
                    : "Centro de Aprendizagem desativado com sucesso!";

            redirectAttributes.addFlashAttribute(
                    "mensagem", mensagem);

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "erro", e.getMessage());
        }

        return PAGINA_CAS;
    }

    // Buscar salas disponíveis para o horário informado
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

        if (!horaFim.isAfter(horaInicio)) {
            return resultado;
        }

        // Verificar permissão durante a edição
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

        List<Sala> salas = salaRepository
                .findByAtivoTrueOrderByNomeAsc();

        for (Sala sala : salas) {

            boolean disponivel = salaDisponivel(
                    sala.getId(),
                    diaSemana,
                    horaInicio,
                    horaFim);

            if (!disponivel) {
                continue;
            }

            boolean conflito = possuiConflitoSala(
                    sala.getId(),
                    diaSemana,
                    horaInicio,
                    horaFim,
                    caId);

            if (!conflito) {
                resultado.add(Map.of(
                        "id", sala.getId(),
                        "nome", sala.getNome()));
            }
        }

        return resultado;
    }

    // Cancelar uma ocorrência do CA fixo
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
                    "erro", e.getMessage());
        }

        return PAGINA_CAS;
    }

    // Buscar CA pelo ID
    private CentroAprendizagem buscarCA(Long id) {
        return centroAprendizagemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Centro de Aprendizagem não encontrado."));
    }

    // Verificar se o usuário é administrador
    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities()
                .stream()
                .anyMatch(papel ->
                        "ROLE_ADMIN".equals(papel.getAuthority()));
    }

    // Verificar permissão de gerenciamento
    private boolean podeGerenciarCA(
            CentroAprendizagem ca,
            Authentication authentication) {

        return isAdmin(authentication)
                || authentication.getName()
                        .equals(ca.getResponsavel().getMatricula());
    }

    // Validar permissão de gerenciamento
    private void validarPermissao(
            CentroAprendizagem ca,
            Authentication authentication) {

        if (!podeGerenciarCA(ca, authentication)) {
            throw new IllegalArgumentException(
                    "Você não possui permissão para gerenciar este CA.");
        }
    }

    // Adicionar opções dos formulários
    private void adicionarOpcoesFormulario(Model model) {

        model.addAttribute("disciplinas",
                disciplinaRepository.findByAtivoTrueOrderByNomeAsc());

        model.addAttribute("salas",
                salaRepository.findByAtivoTrueOrderByNomeAsc());

        model.addAttribute("diasSemana", DayOfWeek.values());
    }

    // Calcular próxima ocorrência semanal
    private LocalDate calcularProximaData(
            CentroAprendizagem ca,
            LocalDateTime agora) {

        LocalDate hoje = agora.toLocalDate();

        LocalDate proximaData = hoje.with(
                TemporalAdjusters.nextOrSame(ca.getDiaSemana()));

        if (proximaData.equals(hoje)
                && !agora.toLocalTime().isBefore(ca.getHoraFim())) {

            proximaData = proximaData.plusWeeks(1);
        }

        return proximaData;
    }

    // Preencher dados do CA
    private void preencherCA(
            CentroAprendizagem ca,
            Disciplina disciplina,
            Sala sala,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim,
            int limiteAlunos) {

        ca.setDisciplina(disciplina);
        ca.setSala(sala);
        ca.setDiaSemana(diaSemana);
        ca.setHoraInicio(horaInicio);
        ca.setHoraFim(horaFim);
        ca.setLimiteAlunos(limiteAlunos);
    }

    // Validar dados e disponibilidade do CA
    private void validarDadosCA(
            Disciplina disciplina,
            Sala sala,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim,
            int limiteAlunos) {

        if (disciplina == null || !disciplina.isAtivo()) {
            throw new IllegalArgumentException(
                    "Disciplina indisponível.");
        }

        if (sala == null || !sala.isAtivo()) {
            throw new IllegalArgumentException(
                    "Sala indisponível.");
        }

        if (!horaFim.isAfter(horaInicio)) {
            throw new IllegalArgumentException(
                    "O horário final deve ser posterior ao inicial.");
        }

        if (limiteAlunos <= 0) {
            throw new IllegalArgumentException(
                    "O limite de alunos deve ser maior que zero.");
        }

        if (!salaDisponivel(
                sala.getId(),
                diaSemana,
                horaInicio,
                horaFim)) {

            throw new IllegalArgumentException(
                    "A sala não está disponível no horário informado.");
        }
    }

    // Verificar disponibilidade cadastrada pelo administrador
    private boolean salaDisponivel(
            Long salaId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim) {

        return disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(salaId, diaSemana)
                .stream()
                .anyMatch(horario ->
                        !horaInicio.isBefore(horario.getHoraInicio())
                        && !horaFim.isAfter(horario.getHoraFim()));
    }

    // Verificar conflito com outros CAs na sala
    private boolean possuiConflitoSala(
            Long salaId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim,
            Long caId) {

        if (caId == null) {
            return centroAprendizagemRepository
                    .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
                            salaId,
                            diaSemana,
                            horaFim,
                            horaInicio);
        }

        return centroAprendizagemRepository
                .existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                        salaId,
                        diaSemana,
                        horaFim,
                        horaInicio,
                        caId);
    }

    // Verificar conflito com outros CAs do responsável
    private boolean possuiConflitoResponsavel(
            Long responsavelId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim,
            Long caId) {

        if (caId == null) {
            return centroAprendizagemRepository
                    .existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
                            responsavelId,
                            diaSemana,
                            horaFim,
                            horaInicio);
        }

        return centroAprendizagemRepository
                .existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
                        responsavelId,
                        diaSemana,
                        horaFim,
                        horaInicio,
                        caId);
    }

    // Validar conflitos de horários
    private void validarConflitos(
            Long salaId,
            Long responsavelId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim,
            Long caId) {

        // Conflitos com CAs fixos
        if (possuiConflitoSala(
                salaId,
                diaSemana,
                horaInicio,
                horaFim,
                caId)) {

            throw new IllegalArgumentException(
                    "Já existe um CA nesta sala durante esse horário.");
        }

        if (possuiConflitoResponsavel(
                responsavelId,
                diaSemana,
                horaInicio,
                horaFim,
                caId)) {

            throw new IllegalArgumentException(
                    "O responsável já possui um CA nesse horário.");
        }

        LocalDate hoje = LocalDate.now(FUSO_HORARIO);

        // Conflitos com atendimentos solicitados
        List<SolicitacaoCA> solicitacoesSala =
                solicitacaoCARepository
                .findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        salaId,
                        StatusSolicitacao.ACEITA,
                        hoje);

        if (possuiConflitoSolicitacao(
                solicitacoesSala,
                diaSemana,
                horaInicio,
                horaFim)) {

            throw new IllegalArgumentException(
                    "Esta sala possui um atendimento solicitado "
                    + "que conflita com o horário informado.");
        }

        List<SolicitacaoCA> solicitacoesResponsavel =
                solicitacaoCARepository
                .findByResponsavelIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        responsavelId,
                        StatusSolicitacao.ACEITA,
                        hoje);

        if (possuiConflitoSolicitacao(
                solicitacoesResponsavel,
                diaSemana,
                horaInicio,
                horaFim)) {

            throw new IllegalArgumentException(
                    "O responsável possui um atendimento solicitado "
                    + "que conflita com esse horário.");
        }
    }

    // Verificar sobreposição com atendimentos solicitados
    private boolean possuiConflitoSolicitacao(
            List<SolicitacaoCA> solicitacoes,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFim) {

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        return solicitacoes.stream()
                .filter(solicitacao -> agora.isBefore(
                        solicitacao.getDataAtendimento()
                                .atTime(solicitacao.getHoraFim())))
                .filter(solicitacao ->
                        solicitacao.getDataAtendimento()
                                .getDayOfWeek() == diaSemana)
                .anyMatch(solicitacao ->
                        horaInicio.isBefore(solicitacao.getHoraFim())
                        && horaFim.isAfter(solicitacao.getHoraInicio()));
    }

    // Verificar inscrições ainda não encerradas
    private boolean possuiInscricoesFuturas(
            CentroAprendizagem ca) {

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        List<InscricaoCA> inscricoes = inscricaoCARepository
                .findByCaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                        ca.getId(),
                        StatusInscricao.CONFIRMADA,
                        agora.toLocalDate());

        return inscricoes.stream()
                .anyMatch(inscricao -> agora.isBefore(
                        inscricao.getDataAtendimento()
                                .atTime(ca.getHoraFim())));
    }

    // Redirecionar com mensagem de erro
    private String redirecionarErro(
            RedirectAttributes redirectAttributes,
            String mensagem,
            String destino) {

        redirectAttributes.addFlashAttribute("erro", mensagem);

        return destino;
    }
}