package com.example.repositories;

import java.time.DayOfWeek;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.DisponibilidadeSala;

public interface DisponibilidadeSalaRepository
        extends JpaRepository<DisponibilidadeSala, Long> {

    // Listar horários da sala em ordem cronológica
    List<DisponibilidadeSala> findBySalaIdOrderByDiaSemanaAscHoraInicioAsc(
            Long salaId);

    // Buscar horários da sala por dia da semana
    List<DisponibilidadeSala> findBySalaIdAndDiaSemana(
            Long salaId, DayOfWeek diaSemana);

    // Buscar disponibilidades de salas ativas
    List<DisponibilidadeSala> findByDiaSemanaAndSalaAtivoTrue(
            DayOfWeek diaSemana);

    // Excluir disponibilidades da sala
    void deleteBySalaId(Long salaId);
}