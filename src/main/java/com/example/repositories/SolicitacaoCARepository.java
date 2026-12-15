package com.example.repositories;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.models.SolicitacaoCA;
import com.example.models.StatusSolicitacao;

import jakarta.persistence.LockModeType;

public interface SolicitacaoCARepository
        extends JpaRepository<SolicitacaoCA, Long> {


    // Buscar todas as solicitacoes de um aluno

    List<SolicitacaoCA>
        findByAlunoIdOrderByDataSolicitacaoDesc(
                Long alunoId);


    // Buscar solicitacoes por status

    List<SolicitacaoCA>
        findByStatusOrderByDataSolicitacaoAsc(
                StatusSolicitacao status);


    // Buscar atendimentos de um professor

    List<SolicitacaoCA>
        findByResponsavelIdOrderByDataAtendimentoAsc(
                Long responsavelId);


    // Buscar todas as solicitacoes

    List<SolicitacaoCA>
        findAllByOrderByDataSolicitacaoDesc();


    // Verificar conflitos de horario do aluno

    boolean existsByAlunoIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long alunoId,
            LocalDate dataAtendimento,
            StatusSolicitacao status,
            LocalTime horaFim,
            LocalTime horaInicio);


    // Verificar conflitos de horario do professor

    boolean existsByResponsavelIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long responsavelId,
            LocalDate dataAtendimento,
            StatusSolicitacao status,
            LocalTime horaFim,
            LocalTime horaInicio);


    // Verificar conflitos de horario da sala

    boolean existsBySalaIdAndDataAtendimentoAndStatusAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long salaId,
            LocalDate dataAtendimento,
            StatusSolicitacao status,
            LocalTime horaFim,
            LocalTime horaInicio);


    // Verificar se a disciplina possui solicitacoes vinculadas

    boolean existsByDisciplinaId(Long disciplinaId);


    // Verificar se a sala possui solicitacoes vinculadas

    boolean existsBySalaId(Long salaId);


    // Bloquear a solicitacao durante uma alteracao

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SolicitacaoCA s WHERE s.id = :id")
    Optional<SolicitacaoCA> buscarParaAlteracao(
            @Param("id") Long id);
 // Buscar atendimentos futuros de uma sala

    List<SolicitacaoCA>
        findBySalaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                Long salaId,
                StatusSolicitacao status,
                LocalDate dataAtendimento);

 // Verificar vinculos com salas e disciplinas

    
    // Buscar atendimentos futuros de um responsavel

    List<SolicitacaoCA>
        findByResponsavelIdAndStatusAndDataAtendimentoGreaterThanEqual(
                Long responsavelId,
                StatusSolicitacao status,
                LocalDate dataAtendimento);
 // Buscar atendimentos futuros de uma disciplina

    List<SolicitacaoCA>
        findByDisciplinaIdAndStatusAndDataAtendimentoGreaterThanEqual(
                Long disciplinaId,
                StatusSolicitacao status,
                LocalDate dataAtendimento);
}