package com.example.repositories;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.models.SolicitacaoCA;
import com.example.models.StatusSolicitacao;

import jakarta.persistence.LockModeType;

public interface SolicitacaoCARepository
        extends JpaRepository<SolicitacaoCA, Long> {

    // Buscar solicitações do aluno
    List<SolicitacaoCA> findByAlunoIdOrderByDataSolicitacaoDesc(
            Long alunoId);

    // Buscar solicitações por status
    List<SolicitacaoCA> findByStatusOrderByDataSolicitacaoAsc(
            StatusSolicitacao status);

    // Buscar atendimentos do responsável
    List<SolicitacaoCA> findByResponsavelIdOrderByDataAtendimentoAsc(
            Long responsavelId);

    // Listar todas as solicitações
    List<SolicitacaoCA> findAllByOrderByDataSolicitacaoDesc();

    // Verificar conflitos de horário do aluno
    boolean existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long alunoId,
            LocalDate dataAtendimento,
            StatusSolicitacao status,
            LocalTime horaFim,
            LocalTime horaInicio);

    // Verificar conflitos de horário do responsável
    boolean existsByResponsavelIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long responsavelId,
            LocalDate dataAtendimento,
            StatusSolicitacao status,
            LocalTime horaFim,
            LocalTime horaInicio);

    // Verificar conflitos de horário da sala
    boolean existsBySalaIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long salaId,
            LocalDate dataAtendimento,
            StatusSolicitacao status,
            LocalTime horaFim,
            LocalTime horaInicio);

    // Verificar vínculos com disciplinas e salas
    boolean existsByDisciplinaId(Long disciplinaId);

    boolean existsBySalaId(Long salaId);

    // Buscar atendimentos da sala a partir de uma data
    List<SolicitacaoCA> findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
            Long salaId,
            StatusSolicitacao status,
            LocalDate dataAtendimento);

    // Buscar atendimentos do responsável a partir de uma data
    List<SolicitacaoCA> findByResponsavelIdAndStatusAndDataAtendimentoGreaterThanEqual(
            Long responsavelId,
            StatusSolicitacao status,
            LocalDate dataAtendimento);

    // Buscar atendimentos da disciplina a partir de uma data
    List<SolicitacaoCA> findByDisciplinaIdAndStatusAndDataAtendimentoGreaterThanEqual(
            Long disciplinaId,
            StatusSolicitacao status,
            LocalDate dataAtendimento);

    // Buscar solicitação com bloqueio
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SolicitacaoCA s WHERE s.id = :id")
    Optional<SolicitacaoCA> buscarParaAlteracao(
            @Param("id") Long id);
}