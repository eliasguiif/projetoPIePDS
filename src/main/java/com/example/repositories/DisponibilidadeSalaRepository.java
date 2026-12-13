package com.example.repositories;

import java.util.List;
import java.time.DayOfWeek;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.DisponibilidadeSala;

public interface DisponibilidadeSalaRepository
        extends JpaRepository<DisponibilidadeSala, Long> {

    List<DisponibilidadeSala> findBySalaIdOrderByDiaSemanaAscHoraInicioAsc(Long salaId);

    List<DisponibilidadeSala> findBySalaIdAndDiaSemana(
            Long salaId, DayOfWeek diaSemana);

    List<DisponibilidadeSala> findByDiaSemanaAndSalaAtivoTrue(
            DayOfWeek diaSemana);
    
    void deleteBySalaId(Long salaId);
}
