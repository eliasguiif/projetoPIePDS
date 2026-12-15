package com.example.repositories;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.CancelamentoCA;

public interface CancelamentoCARepository
        extends JpaRepository<CancelamentoCA, Long> {


    // Verificar se uma ocorrencia foi cancelada

    boolean existsByCaIdAndDataAtendimento(
            Long caId,
            LocalDate dataAtendimento);


    // Buscar cancelamentos de um CA

    List<CancelamentoCA> findByCaIdOrderByDataAtendimentoDesc(
            Long caId);


    // Buscar cancelamentos em uma determinada data

    List<CancelamentoCA> findByDataAtendimento(
            LocalDate dataAtendimento);


    // Verificar se um CA possui historico de cancelamentos

    boolean existsByCaId(Long caId);

}