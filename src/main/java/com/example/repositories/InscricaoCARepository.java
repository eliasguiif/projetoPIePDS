package com.example.repositories;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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


    // Buscar uma inscricao especifica

    Optional<InscricaoCA> findByCaIdAndAlunoIdAndDataAtendimento(
            Long caId,
            Long alunoId,
            LocalDate dataAtendimento);


    // Verificar se o aluno ja esta inscrito

    boolean existsByCaIdAndAlunoIdAndDataAtendimentoAndStatus(
            Long caId,
            Long alunoId,
            LocalDate dataAtendimento,
            StatusInscricao status);


    // Buscar inscricoes do aluno em uma determinada data

    List<InscricaoCA> findByAlunoIdAndDataAtendimentoAndStatus(
            Long alunoId,
            LocalDate dataAtendimento,
            StatusInscricao status);
 // Buscar todas as inscricoes de um aluno

    List<InscricaoCA> findByAlunoIdOrderByDataAtendimentoDesc(
            Long alunoId);
 // Buscar inscricoes confirmadas a partir de uma data

    List<InscricaoCA>
        findByCaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                Long caId,
                StatusInscricao status,
                LocalDate dataAtendimento);
 // Buscar inscricoes confirmadas de uma ocorrencia

    List<InscricaoCA> findByCaIdAndDataAtendimentoAndStatus(
            Long caId,
            LocalDate dataAtendimento,
            StatusInscricao status);
}