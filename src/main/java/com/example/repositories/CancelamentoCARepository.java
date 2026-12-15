package com.example.repositories;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.CancelamentoCA;

public interface CancelamentoCARepository
        extends JpaRepository<CancelamentoCA, Long> {

    // Verificar se uma ocorrência foi cancelada
    boolean existsByCaIdAndDataAtendimento(
            Long caId,
            LocalDate dataAtendimento);

    // Buscar histórico de cancelamentos do CA
    List<CancelamentoCA> findByCaIdOrderByDataAtendimentoDesc(
            Long caId);

    // Buscar cancelamentos por data
    List<CancelamentoCA> findByDataAtendimento(
            LocalDate dataAtendimento);

    // Verificar se o CA possui cancelamentos
    boolean existsByCaId(Long caId);
    
    // Excluir cancelamentos vinculados ao CA
    void deleteByCaId(Long caId);
}