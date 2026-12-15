package com.example.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
// Impedir inscrições duplicadas na mesma ocorrência
@Table(uniqueConstraints = {
    @UniqueConstraint(columnNames = {
        "ca_id", "aluno_id", "data_atendimento"
    })
})
public class InscricaoCA {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Relacionamentos da inscrição
    @ManyToOne(optional = false)
    @JoinColumn(name = "ca_id", nullable = false)
    private CentroAprendizagem ca;

    @ManyToOne(optional = false)
    @JoinColumn(name = "aluno_id", nullable = false)
    private Usuario aluno;

    // Data da ocorrência do CA
    @Column(name = "data_atendimento", nullable = false)
    private LocalDate dataAtendimento;

    // Data e horário em que a inscrição foi realizada
    @Column(nullable = false)
    private LocalDateTime dataInscricao;

    // Inscrições são inicialmente confirmadas
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusInscricao status = StatusInscricao.CONFIRMADA;

    // Getters e setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public CentroAprendizagem getCa() {
        return ca;
    }

    public void setCa(CentroAprendizagem ca) {
        this.ca = ca;
    }

    public Usuario getAluno() {
        return aluno;
    }

    public void setAluno(Usuario aluno) {
        this.aluno = aluno;
    }

    public LocalDate getDataAtendimento() {
        return dataAtendimento;
    }

    public void setDataAtendimento(LocalDate dataAtendimento) {
        this.dataAtendimento = dataAtendimento;
    }

    public LocalDateTime getDataInscricao() {
        return dataInscricao;
    }

    public void setDataInscricao(LocalDateTime dataInscricao) {
        this.dataInscricao = dataInscricao;
    }

    public StatusInscricao getStatus() {
        return status;
    }

    public void setStatus(StatusInscricao status) {
        this.status = status;
    }
}