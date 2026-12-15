package com.example.repositories;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.InscricaoCA;
import com.example.models.StatusInscricao;

public interface InscricaoCARepository
        extends JpaRepository<InscricaoCA, Long> {

    // Contar inscrições de uma ocorrência
    long countByCaIdAndDataAtendimentoAndStatus(
            Long caId,
            LocalDate dataAtendimento,
            StatusInscricao status);

    // Verificar se o CA possui inscrições
    boolean existsByCaId(Long caId);

    // Buscar inscrição específica
    Optional<InscricaoCA> findByCaIdAndAlunoIdAndDataAtendimento(
            Long caId,
            Long alunoId,
            LocalDate dataAtendimento);

    // Verificar se o aluno já está inscrito
    boolean existsByCaIdAndAlunoIdAndDataAtendimentoAndStatus(
            Long caId,
            Long alunoId,
            LocalDate dataAtendimento,
            StatusInscricao status);

    // Buscar histórico de inscrições do aluno
    List<InscricaoCA> findByAlunoIdOrderByDataAtendimentoDesc(
            Long alunoId);

    // Buscar inscrições do aluno em determinada data
    List<InscricaoCA> findByAlunoIdAndDataAtendimentoAndStatus(
            Long alunoId,
            LocalDate dataAtendimento,
            StatusInscricao status);

    // Buscar inscrições do CA a partir de uma data
    List<InscricaoCA> findByCaIdAndStatusAndDataAtendimentoGreaterThanEqual(
            Long caId,
            StatusInscricao status,
            LocalDate dataAtendimento);

    // Buscar inscrições de uma ocorrência
    List<InscricaoCA> findByCaIdAndDataAtendimentoAndStatus(
            Long caId,
            LocalDate dataAtendimento,
            StatusInscricao status);
    
    // Excluir inscrições vinculadas ao CA
    void deleteByCaId(Long caId);
}