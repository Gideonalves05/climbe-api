package com.climbe.api.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "relatorios")
public class Relatorio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_relatorio")
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "contrato_id")
    private Contrato contrato;

    @Column(name = "versao", nullable = false)
    private Integer versao;

    @Column(name = "titulo_projeto", length = 255)
    private String tituloProjeto;

    @Column(name = "analise_consolidada", columnDefinition = "TEXT")
    private String analiseConsolidada;

    @Column(name = "url_pdf", length = 500)
    private String urlPdf;

    @Column(name = "apresentado_em")
    private LocalDateTime apresentadoEm;

    @ManyToOne
    @JoinColumn(name = "criado_por_id")
    private Usuario criadoPor;

    @Column(name = "data_criacao", nullable = false)
    private LocalDateTime dataCriacao;

    @Column(name = "data_envio")
    private LocalDate dataEnvio;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Contrato getContrato() { return contrato; }
    public void setContrato(Contrato contrato) { this.contrato = contrato; }

    public Integer getVersao() { return versao; }
    public void setVersao(Integer versao) { this.versao = versao; }

    public String getTituloProjeto() { return tituloProjeto; }
    public void setTituloProjeto(String tituloProjeto) { this.tituloProjeto = tituloProjeto; }

    public String getAnaliseConsolidada() { return analiseConsolidada; }
    public void setAnaliseConsolidada(String analiseConsolidada) { this.analiseConsolidada = analiseConsolidada; }

    public String getUrlPdf() { return urlPdf; }
    public void setUrlPdf(String urlPdf) { this.urlPdf = urlPdf; }

    public LocalDateTime getApresentadoEm() { return apresentadoEm; }
    public void setApresentadoEm(LocalDateTime apresentadoEm) { this.apresentadoEm = apresentadoEm; }

    public Usuario getCriadoPor() { return criadoPor; }
    public void setCriadoPor(Usuario criadoPor) { this.criadoPor = criadoPor; }

    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDateTime dataCriacao) { this.dataCriacao = dataCriacao; }

    public LocalDate getDataEnvio() { return dataEnvio; }
    public void setDataEnvio(LocalDate dataEnvio) { this.dataEnvio = dataEnvio; }
}
