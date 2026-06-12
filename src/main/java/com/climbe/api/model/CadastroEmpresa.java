package com.climbe.api.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "cadastros_empresa")
public class CadastroEmpresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cadastro_empresa")
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "contrato_id")
    private Contrato contrato;

    @Column(name = "status", length = 50)
    private String status;

    @Column(name = "data_criacao")
    private LocalDate dataCriacao;

    @Column(name = "data_submissao")
    private LocalDate dataSubmissao;

    @Column(name = "data_validacao")
    private LocalDate dataValidacao;

    @Column(name = "justificativa_recusa", columnDefinition = "TEXT")
    private String justificativaRecusa;

    @ManyToOne
    @JoinColumn(name = "analista_id")
    private Usuario analista;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Contrato getContrato() { return contrato; }
    public void setContrato(Contrato contrato) { this.contrato = contrato; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDate dataCriacao) { this.dataCriacao = dataCriacao; }

    public LocalDate getDataSubmissao() { return dataSubmissao; }
    public void setDataSubmissao(LocalDate dataSubmissao) { this.dataSubmissao = dataSubmissao; }

    public LocalDate getDataValidacao() { return dataValidacao; }
    public void setDataValidacao(LocalDate dataValidacao) { this.dataValidacao = dataValidacao; }

    public String getJustificativaRecusa() { return justificativaRecusa; }
    public void setJustificativaRecusa(String justificativaRecusa) { this.justificativaRecusa = justificativaRecusa; }

    public Usuario getAnalista() { return analista; }
    public void setAnalista(Usuario analista) { this.analista = analista; }
}
