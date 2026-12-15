package com.example.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(uniqueConstraints = {
    @UniqueConstraint(columnNames = {
        "ca_id",
        "data_atendimento"
    })
})
public class CancelamentoCA {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(optional = false)
    @JoinColumn(name = "ca_id", nullable = false)
    private CentroAprendizagem ca;


    @Column(name = "data_atendimento", nullable = false)
    private LocalDate dataAtendimento;


    @Column(nullable = false)
    private LocalDateTime dataCancelamento;


    @ManyToOne(optional = false)
    @JoinColumn(name = "cancelado_por_id", nullable = false)
    private Usuario canceladoPor;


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