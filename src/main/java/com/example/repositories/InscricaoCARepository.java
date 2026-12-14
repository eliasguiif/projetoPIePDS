package com.example.repositories;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.InscricaoCA;
import com.example.models.StatusInscricao;

public interface InscricaoCARepository
        extends JpaRepository<InscricaoCA, Long> {

    long countByCaIdAndDataAtendimentoAndStatus(
            Long caId,
            LocalDate dataAtendimento,
            StatusInscricao status);

    boolean existsByCaId(Long caId);

}