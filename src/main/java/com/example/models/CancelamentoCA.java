package com.example.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Impedir cancelamentos duplicados da mesma ocorrência
@Entity
@Table(uniqueConstraints = {
    @UniqueConstraint(columnNames = {
        "ca_id", "data_atendimento"
    })
})
public class CancelamentoCA {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // CA vinculado ao cancelamento
    @ManyToOne(optional = false)
    @JoinColumn(name = "ca_id", nullable = false)
    private CentroAprendizagem ca;

    // Data da ocorrência cancelada
    @Column(name = "data_atendimento", nullable = false)
    private LocalDate dataAtendimento;

    // Data e horário do cancelamento
    @Column(nullable = false)
    private LocalDateTime dataCancelamento;

    // Usuário responsável pelo cancelamento
    @ManyToOne(optional = false)
    @JoinColumn(name = "cancelado_por_id", nullable = false)
    private Usuario canceladoPor;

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

    public LocalDate getDataAtendimento() {
        return dataAtendimento;
    }

    public void setDataAtendimento(LocalDate dataAtendimento) {
        this.dataAtendimento = dataAtendimento;
    }

    public LocalDateTime getDataCancelamento() {
        return dataCancelamento;
    }

    public void setDataCancelamento(LocalDateTime dataCancelamento) {
        this.dataCancelamento = dataCancelamento;
    }

    public Usuario getCanceladoPor() {
        return canceladoPor;
    }

    public void setCanceladoPor(Usuario canceladoPor) {
        this.canceladoPor = canceladoPor;
    }
}