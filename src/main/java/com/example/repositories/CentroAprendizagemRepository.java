package com.example.repositories;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.models.CentroAprendizagem;

import jakarta.persistence.LockModeType;

public interface CentroAprendizagemRepository
        extends JpaRepository<CentroAprendizagem, Long> {

    // Buscar CAs por responsável
    List<CentroAprendizagem> findByResponsavelId(Long responsavelId);

    // Buscar CAs ativos
    List<CentroAprendizagem> findByAtivoTrue();

    // Buscar CAs ativos por disciplina
    List<CentroAprendizagem> findByDisciplinaIdAndAtivoTrue(
            Long disciplinaId);

    // Buscar CAs ativos por dia da semana
    List<CentroAprendizagem> findByDiaSemanaAndAtivoTrue(
            DayOfWeek diaSemana);

    // Verificar vínculos com salas e disciplinas
    boolean existsBySalaId(Long salaId);

    boolean existsByDisciplinaId(Long disciplinaId);

    // Verificar conflito de horário da sala
    boolean existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long salaId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio);

    // Verificar conflito de horário do responsável
    boolean existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long responsavelId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio);

    // Verificar conflito de sala durante a edição
    boolean existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
            Long salaId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio,
            Long id);

    // Verificar conflito do responsável durante a edição
    boolean existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
            Long responsavelId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio,
            Long id);

    // Buscar CA com bloqueio
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ca FROM CentroAprendizagem ca WHERE ca.id = :id")
    Optional<CentroAprendizagem> buscarParaInscricao(
            @Param("id") Long id);

    // Verificar conflitos de sala em uma data específica
    @Query("""
        SELECT COUNT(ca)
        FROM CentroAprendizagem ca
        WHERE ca.sala.id = :salaId
        AND ca.diaSemana = :diaSemana
        AND ca.ativo = true
        AND ca.horaInicio < :horaFim
        AND ca.horaFim > :horaInicio
        AND NOT EXISTS (
            SELECT c.id
            FROM CancelamentoCA c
            WHERE c.ca.id = ca.id
            AND c.dataAtendimento = :dataAtendimento
        )
        """)
    long contarConflitosSalaNaData(
            @Param("salaId") Long salaId,
            @Param("diaSemana") DayOfWeek diaSemana,
            @Param("horaFim") LocalTime horaFim,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("dataAtendimento") LocalDate dataAtendimento);

    // Verificar conflitos do professor em uma data específica
    @Query("""
        SELECT COUNT(ca)
        FROM CentroAprendizagem ca
        WHERE ca.responsavel.id = :responsavelId
        AND ca.diaSemana = :diaSemana
        AND ca.ativo = true
        AND ca.horaInicio < :horaFim
        AND ca.horaFim > :horaInicio
        AND NOT EXISTS (
            SELECT c.id
            FROM CancelamentoCA c
            WHERE c.ca.id = ca.id
            AND c.dataAtendimento = :dataAtendimento
        )
        """)
    long contarConflitosProfessorNaData(
            @Param("responsavelId") Long responsavelId,
            @Param("diaSemana") DayOfWeek diaSemana,
            @Param("horaFim") LocalTime horaFim,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("dataAtendimento") LocalDate dataAtendimento);
}