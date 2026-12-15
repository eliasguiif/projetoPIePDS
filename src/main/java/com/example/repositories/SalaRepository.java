package com.example.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.models.Sala;

import jakarta.persistence.LockModeType;

public interface SalaRepository extends JpaRepository<Sala, Long> {

    // Listar todas as salas em ordem alfabética
    List<Sala> findAllByOrderByNomeAsc();

    // Listar salas ativas
    List<Sala> findByAtivoTrueOrderByNomeAsc();

    // Verificar existência de sala pelo nome
    boolean existsByNomeIgnoreCase(String nome);

    // Buscar sala com bloqueio para reserva
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sala s WHERE s.id = :id")
    Optional<Sala> buscarParaReserva(@Param("id") Long id);
}