package com.example.repositories;

import java.time.DayOfWeek;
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
}