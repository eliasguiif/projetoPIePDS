package com.example.repositories;

import java.time.DayOfWeek;

import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.LocalTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.CentroAprendizagem;

public interface CentroAprendizagemRepository
        extends JpaRepository<CentroAprendizagem, Long> {

    // Buscar todos os CAs de um responsavel

    List<CentroAprendizagem> findByResponsavelId(Long responsavelId);


    // Buscar todos os CAs ativos

    List<CentroAprendizagem> findByAtivoTrue();


    // Buscar CAs ativos de uma determinada disciplina

    List<CentroAprendizagem> findByDisciplinaIdAndAtivoTrue(
            Long disciplinaId);


    // Buscar CAs ativos de um determinado dia

    List<CentroAprendizagem> findByDiaSemanaAndAtivoTrue(
            DayOfWeek diaSemana);


    // Verificar conflito de horario em uma sala

    boolean existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long salaId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio);


    // Verificar conflito de horario do responsavel

    boolean existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long responsavelId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio);


    // Verificar se uma sala possui CAs vinculados

    boolean existsBySalaId(Long salaId);


    // Verificar se uma disciplina possui CAs vinculados

    boolean existsByDisciplinaId(Long disciplinaId);

 // Verificar conflito de sala durante a edicao

    boolean existsBySalaIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
            Long salaId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio,
            Long id);


    // Verificar conflito do responsavel durante a edicao

    boolean existsByResponsavelIdAndDiaSemanaAndAtivoTrueAndHoraInicioLessThanAndHoraFimGreaterThanAndIdNot(
            Long responsavelId,
            DayOfWeek diaSemana,
            LocalTime horaFim,
            LocalTime horaInicio,
            Long id);
 // Buscar CA com bloqueio durante a inscricao

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ca FROM CentroAprendizagem ca WHERE ca.id = :id")
    Optional<CentroAprendizagem> buscarParaInscricao(
            @Param("id") Long id);
 // Verificar conflito de sala em uma data especifica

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



    // Verificar conflito de professor em uma data especifica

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