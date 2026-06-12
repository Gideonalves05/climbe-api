package com.climbe.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "planilhas")
public class Planilha {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_planilha")
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "contrato_id")
    private Contrato contrato;

    @Column(name = "nome", length = 255, nullable = false)
    private String nome;

    @Column(name = "url_google_sheets", length = 500)
    private String urlGoogleSheets;

    @Column(name = "bloqueada")
    private Boolean bloqueada;

    @Column(name = "permissao_visualizacao", length = 255)
    private String permissaoVisualizacao;

    @ManyToOne
    @JoinColumn(name = "criado_por_id")
    private Usuario criadoPor;

    @Column(name = "data_criacao", nullable = false)
    private LocalDateTime dataCriacao;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Contrato getContrato() { return contrato; }
    public void setContrato(Contrato contrato) { this.contrato = contrato; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getUrlGoogleSheets() { return urlGoogleSheets; }
    public void setUrlGoogleSheets(String urlGoogleSheets) { this.urlGoogleSheets = urlGoogleSheets; }

    public Boolean getBloqueada() { return bloqueada; }
    public void setBloqueada(Boolean bloqueada) { this.bloqueada = bloqueada; }

    public String getPermissaoVisualizacao() { return permissaoVisualizacao; }
    public void setPermissaoVisualizacao(String permissaoVisualizacao) { this.permissaoVisualizacao = permissaoVisualizacao; }

    public Usuario getCriadoPor() { return criadoPor; }
    public void setCriadoPor(Usuario criadoPor) { this.criadoPor = criadoPor; }

    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDateTime dataCriacao) { this.dataCriacao = dataCriacao; }
}
