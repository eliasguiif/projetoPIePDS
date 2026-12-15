package com.example.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.models.Disciplina;
import com.example.models.InscricaoCA;
import com.example.models.Sala;
import com.example.models.SolicitacaoCA;
import com.example.models.StatusInscricao;
import com.example.models.StatusSolicitacao;
import com.example.models.Usuario;

import com.example.repositories.CentroAprendizagemRepository;
import com.example.repositories.DisciplinaRepository;
import com.example.repositories.DisponibilidadeSalaRepository;
import com.example.repositories.InscricaoCARepository;
import com.example.repositories.SalaRepository;
import com.example.repositories.SolicitacaoCARepository;
import com.example.repositories.UsuarioRepository;

@Service
public class SolicitacaoCAService {

    private static final ZoneId FUSO_HORARIO =
            ZoneId.of("America/Fortaleza");

    private static final LocalTime HORARIO_LIMITE =
            LocalTime.of(17, 0);

    private static final int LIMITE_ASSUNTO = 1000;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private SolicitacaoCARepository solicitacaoCARepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private DisciplinaRepository disciplinaRepository;

    @Autowired
    private InscricaoCARepository inscricaoCARepository;

    @Autowired
    private SalaRepository salaRepository;

    @Autowired
    private DisponibilidadeSalaRepository disponibilidadeSalaRepository;

    @Autowired
    private CentroAprendizagemRepository centroAprendizagemRepository;

    // Cadastrar solicitação
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void solicitar(
            String matricula,
            Long disciplinaId,
            LocalDate dataAtendimento,
            LocalTime horaInicio,
            LocalTime horaFim,
            String assunto) {

        Usuario aluno = buscarUsuarioComBloqueio(matricula);

        // Validar campos obrigatórios
        if (disciplinaId == null
                || dataAtendimento == null
                || horaInicio == null
                || horaFim == null) {

            throw new IllegalArgumentException(
                    "Preencha todos os campos obrigatórios.");
        }

        Disciplina disciplina = disciplinaRepository
                .findById(disciplinaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Disciplina não encontrada."));

        validarDisciplina(disciplina);

        if (!horaFim.isAfter(horaInicio)) {
            throw new IllegalArgumentException(
                    "O horário de término deve ser posterior "
                    + "ao horário de início.");
        }

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        // Verificar prazo da solicitação
        if (agora.isAfter(calcularPrazo(dataAtendimento))) {
            throw new IllegalArgumentException(
                    "As solicitações devem ser realizadas "
                    + "até as 17h do dia anterior ao atendimento.");
        }

        assunto = validarAssunto(assunto);

        // Verificar conflitos do aluno
        if (possuiConflitoInscricao(
                aluno.getId(),
                dataAtendimento,
                horaInicio,
                horaFim)) {

            throw new IllegalArgumentException(
                    "Você já possui um CA confirmado nesse horário.");
        }

        if (possuiConflitoAluno(
                aluno.getId(),
                dataAtendimento,
                horaInicio,
                horaFim,
                StatusSolicitacao.ACEITA)) {

            throw new IllegalArgumentException(
                    "Você já possui outro atendimento "
                    + "confirmado nesse horário.");
        }

        if (possuiConflitoAluno(
                aluno.getId(),
                dataAtendimento,
                horaInicio,
                horaFim,
                StatusSolicitacao.PENDENTE)) {

            throw new IllegalArgumentException(
                    "Você já possui uma solicitação "
                    + "pendente nesse horário.");
        }

        // Criar solicitação
        SolicitacaoCA solicitacao = new SolicitacaoCA();

        solicitacao.setAluno(aluno);
        solicitacao.setDisciplina(disciplina);
        solicitacao.setDataAtendimento(dataAtendimento);
        solicitacao.setHoraInicio(horaInicio);
        solicitacao.setHoraFim(horaFim);
        solicitacao.setAssunto(assunto);
        solicitacao.setStatus(StatusSolicitacao.PENDENTE);
        solicitacao.setDataSolicitacao(agora);

        solicitacaoCARepository.save(solicitacao);
    }

    // Cancelar solicitação pelo aluno
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(Long solicitacaoId, String matricula) {

        Usuario aluno = buscarUsuarioComBloqueio(matricula);

        SolicitacaoCA solicitacao =
                buscarSolicitacaoComBloqueio(solicitacaoId);

        // Verificar propriedade da solicitação
        if (!solicitacao.getAluno().getId().equals(aluno.getId())) {
            throw new IllegalArgumentException(
                    "Você não pode cancelar esta solicitação.");
        }

        StatusSolicitacao status = solicitacao.getStatus();

        if (status != StatusSolicitacao.PENDENTE
                && status != StatusSolicitacao.ACEITA) {

            throw new IllegalArgumentException(
                    "Esta solicitação não pode ser cancelada.");
        }

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        validarInicioAtendimento(solicitacao, agora);

        // Solicitações aceitas possuem prazo de cancelamento
        if (status == StatusSolicitacao.ACEITA
                && agora.isAfter(
                        calcularPrazo(solicitacao.getDataAtendimento()))) {

            throw new IllegalArgumentException(
                    "O prazo de cancelamento foi encerrado.");
        }

        solicitacao.setStatus(StatusSolicitacao.CANCELADA);

        solicitacaoCARepository.save(solicitacao);
    }

    // Buscar salas disponíveis
    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(readOnly = true)
    public List<Sala> buscarSalasDisponiveis(Long solicitacaoId) {

        SolicitacaoCA solicitacao = buscarSolicitacao(solicitacaoId);

        validarSolicitacaoPendente(solicitacao);

        return salaRepository.findByAtivoTrueOrderByNomeAsc()
                .stream()
                .filter(sala -> salaDisponivel(sala, solicitacao))
                .toList();
    }

    // Aceitar solicitação
    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void aceitar(
            Long solicitacaoId,
            Long salaId,
            String matricula) {

        SolicitacaoCA registro = buscarSolicitacao(solicitacaoId);

        Usuario professor = usuarioRepository.findByMatricula(matricula);

        if (professor == null) {
            throw new IllegalArgumentException(
                    "Usuário não encontrado.");
        }

        Usuario aluno = registro.getAluno();

        // Bloquear usuários em ordem de ID
        bloquearUsuarios(aluno, professor);

        SolicitacaoCA solicitacao =
                buscarSolicitacaoComBloqueio(solicitacaoId);

        // Atualizar entidade após o bloqueio
        entityManager.refresh(solicitacao);

        validarSolicitacaoPendente(solicitacao);

        // Buscar sala com bloqueio
        Sala sala = salaRepository.buscarParaReserva(salaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Sala não encontrada."));

        if (!salaDisponivel(sala, solicitacao)) {
            throw new IllegalArgumentException(
                    "Esta sala não está mais disponível.");
        }

        validarConflitosProfessor(professor, solicitacao);
        validarConflitosAluno(aluno, solicitacao);

        // Confirmar atendimento
        solicitacao.setResponsavel(professor);
        solicitacao.setSala(sala);
        solicitacao.setStatus(StatusSolicitacao.ACEITA);

        solicitacaoCARepository.save(solicitacao);
    }

    // Recusar solicitação
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recusar(Long solicitacaoId) {

        SolicitacaoCA solicitacao =
                buscarSolicitacaoComBloqueio(solicitacaoId);

        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) {
            throw new IllegalArgumentException(
                    "Somente solicitações pendentes podem ser recusadas.");
        }

        solicitacao.setStatus(StatusSolicitacao.RECUSADA);

        solicitacaoCARepository.save(solicitacao);
    }

    // Cancelar atendimento pelo responsável
    @PreAuthorize("hasAnyRole('PROFESSOR', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelarAtendimento(
            Long solicitacaoId,
            String matricula,
            boolean isAdmin) {

        SolicitacaoCA solicitacao =
                buscarSolicitacaoComBloqueio(solicitacaoId);

        if (solicitacao.getStatus() != StatusSolicitacao.ACEITA) {
            throw new IllegalArgumentException(
                    "Este atendimento não está confirmado.");
        }

        // Verificar permissão
        if (!isAdmin
                && (solicitacao.getResponsavel() == null
                || !matricula.equals(
                        solicitacao.getResponsavel().getMatricula()))) {

            throw new IllegalArgumentException(
                    "Você não possui permissão para cancelar este atendimento.");
        }

        LocalDateTime agora = LocalDateTime.now(FUSO_HORARIO);

        if (agora.isAfter(
                calcularPrazo(solicitacao.getDataAtendimento()))) {

            throw new IllegalArgumentException(
                    "O prazo de cancelamento deste atendimento foi encerrado.");
        }

        // Liberar sala e retornar solicitação para pendente
        solicitacao.setResponsavel(null);
        solicitacao.setSala(null);
        solicitacao.setStatus(StatusSolicitacao.PENDENTE);

        solicitacaoCARepository.save(solicitacao);
    }

    // Buscar usuário com bloqueio
    private Usuario buscarUsuarioComBloqueio(String matricula) {

        Usuario usuario = usuarioRepository
                .buscarParaInscricao(matricula);

        if (usuario == null) {
            throw new IllegalArgumentException(
                    "Usuário não encontrado.");
        }

        return usuario;
    }

    // Buscar solicitação
    private SolicitacaoCA buscarSolicitacao(Long id) {

        return solicitacaoCARepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Solicitação não encontrada."));
    }

    // Buscar solicitação com bloqueio
    private SolicitacaoCA buscarSolicitacaoComBloqueio(Long id) {

        return solicitacaoCARepository.buscarParaAlteracao(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Solicitação não encontrada."));
    }

    // Bloquear usuários em ordem de ID
    private void bloquearUsuarios(Usuario aluno, Usuario professor) {

        if (aluno.getId().compareTo(professor.getId()) <= 0) {

            usuarioRepository.buscarParaInscricao(aluno.getMatricula());

            if (!aluno.getId().equals(professor.getId())) {
                usuarioRepository.buscarParaInscricao(
                        professor.getMatricula());
            }

        } else {

            usuarioRepository.buscarParaInscricao(
                    professor.getMatricula());

            usuarioRepository.buscarParaInscricao(
                    aluno.getMatricula());
        }
    }

    // Calcular prazo limite
    private LocalDateTime calcularPrazo(LocalDate dataAtendimento) {

        return dataAtendimento.minusDays(1)
                .atTime(HORARIO_LIMITE);
    }

    // Validar disciplina
    private void validarDisciplina(Disciplina disciplina) {

        if (!disciplina.isAtivo()) {
            throw new IllegalArgumentException(
                    "Esta disciplina está indisponível.");
        }
    }

    // Validar assunto
    private String validarAssunto(String assunto) {

        if (assunto == null || assunto.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe o assunto do atendimento.");
        }

        assunto = assunto.trim();

        if (assunto.length() > LIMITE_ASSUNTO) {
            throw new IllegalArgumentException(
                    "O assunto deve possuir até 1000 caracteres.");
        }

        return assunto;
    }

    // Verificar se o atendimento já começou
    private void validarInicioAtendimento(
            SolicitacaoCA solicitacao,
            LocalDateTime agora) {

        LocalDateTime inicio = solicitacao.getDataAtendimento()
                .atTime(solicitacao.getHoraInicio());

        if (!agora.isBefore(inicio)) {
            throw new IllegalArgumentException(
                    "O horário deste atendimento já chegou.");
        }
    }

    // Validar solicitação pendente
    private void validarSolicitacaoPendente(
            SolicitacaoCA solicitacao) {

        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) {
            throw new IllegalArgumentException(
                    "Esta solicitação não está mais pendente.");
        }

        validarDisciplina(solicitacao.getDisciplina());

        validarInicioAtendimento(
                solicitacao,
                LocalDateTime.now(FUSO_HORARIO));
    }

    // Verificar disponibilidade da sala
    private boolean salaDisponivel(
            Sala sala,
            SolicitacaoCA solicitacao) {

        if (!sala.isAtivo()) {
            return false;
        }

        LocalDate data = solicitacao.getDataAtendimento();
        LocalTime inicio = solicitacao.getHoraInicio();
        LocalTime fim = solicitacao.getHoraFim();

        // Verificar horários cadastrados
        boolean horarioPermitido = disponibilidadeSalaRepository
                .findBySalaIdAndDiaSemana(
                        sala.getId(), data.getDayOfWeek())
                .stream()
                .anyMatch(horario ->
                        !inicio.isBefore(horario.getHoraInicio())
                        && !fim.isAfter(horario.getHoraFim()));

        if (!horarioPermitido) {
            return false;
        }

        // Verificar conflitos com CAs fixos
        boolean conflitoCA = centroAprendizagemRepository
                .contarConflitosSalaNaData(
                        sala.getId(),
                        data.getDayOfWeek(),
                        fim,
                        inicio,
                        data) > 0;

        if (conflitoCA) {
            return false;
        }

        // Verificar conflitos com solicitações aceitas
        return !solicitacaoCARepository
                .existsBySalaIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
                        sala.getId(),
                        data,
                        StatusSolicitacao.ACEITA,
                        fim,
                        inicio);
    }

    // Verificar conflitos com inscrições em CAs fixos
    private boolean possuiConflitoInscricao(
            Long alunoId,
            LocalDate dataAtendimento,
            LocalTime horaInicio,
            LocalTime horaFim) {

        return inscricaoCARepository
                .findByAlunoIdAndDataAtendimentoAndStatus(
                        alunoId,
                        dataAtendimento,
                        StatusInscricao.CONFIRMADA)
                .stream()
                .map(InscricaoCA::getCa)
                .anyMatch(ca ->
                        horaInicio.isBefore(ca.getHoraFim())
                        && horaFim.isAfter(ca.getHoraInicio()));
    }

    // Verificar conflitos com solicitações do aluno
    private boolean possuiConflitoAluno(
            Long alunoId,
            LocalDate dataAtendimento,
            LocalTime horaInicio,
            LocalTime horaFim,
            StatusSolicitacao status) {

        return solicitacaoCARepository
                .existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
                        alunoId,
                        dataAtendimento,
                        status,
                        horaFim,
                        horaInicio);
    }

    // Validar conflitos do professor
    private void validarConflitosProfessor(
            Usuario professor,
            SolicitacaoCA solicitacao) {

        LocalDate data = solicitacao.getDataAtendimento();
        LocalTime inicio = solicitacao.getHoraInicio();
        LocalTime fim = solicitacao.getHoraFim();

        boolean conflitoCA = centroAprendizagemRepository
                .contarConflitosProfessorNaData(
                        professor.getId(),
                        data.getDayOfWeek(),
                        fim,
                        inicio,
                        data) > 0;

        if (conflitoCA) {
            throw new IllegalArgumentException(
                    "Você possui um CA fixo nesse horário.");
        }

        boolean conflitoSolicitacao = solicitacaoCARepository
                .existsByResponsavelIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
                        professor.getId(),
                        data,
                        StatusSolicitacao.ACEITA,
                        fim,
                        inicio);

        if (conflitoSolicitacao) {
            throw new IllegalArgumentException(
                    "Você já possui outro atendimento nesse horário.");
        }
    }

    // Validar conflitos do aluno
    private void validarConflitosAluno(
            Usuario aluno,
            SolicitacaoCA solicitacao) {

        LocalDate data = solicitacao.getDataAtendimento();
        LocalTime inicio = solicitacao.getHoraInicio();
        LocalTime fim = solicitacao.getHoraFim();

        if (possuiConflitoInscricao(
                aluno.getId(), data, inicio, fim)) {

            throw new IllegalArgumentException(
                    "O aluno possui um CA confirmado nesse horário.");
        }

        if (possuiConflitoAluno(
                aluno.getId(),
                data,
                inicio,
                fim,
                StatusSolicitacao.ACEITA)) {

            throw new IllegalArgumentException(
                    "O aluno já possui outro atendimento nesse horário.");
        }
    }
}