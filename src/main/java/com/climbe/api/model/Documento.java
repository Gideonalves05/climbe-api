package com.climbe.api.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "documentos")
public class Documento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_documento")
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "empresa_id")
    private Empresa empresa;

    @ManyToOne
    @JoinColumn(name = "cadastro_empresa_id")
    private CadastroEmpresa cadastroEmpresa;

    @Column(name = "tipo_documento", length = 255)
    private String tipoDocumento;

    @Column(name = "arquivo_path", length = 500)
    private String arquivoPath;

    @Column(name = "arquivo_nome", length = 255)
    private String arquivoNome;

    @Column(name = "validado", length = 50)
    private String validado;

    @Column(name = "motivo_rejeicao", columnDefinition = "TEXT")
    private String motivoRejeicao;

    @Column(name = "data_envio")
    private LocalDate dataEnvio;

    @Column(name = "data_validacao")
    private LocalDate dataValidacao;

    @ManyToOne
    @JoinColumn(name = "analista_id")
    private Usuario analista;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Empresa getEmpresa() { return empresa; }
    public void setEmpresa(Empresa empresa) { this.empresa = empresa; }

    public CadastroEmpresa getCadastroEmpresa() { return cadastroEmpresa; }
    public void setCadastroEmpresa(CadastroEmpresa cadastroEmpresa) { this.cadastroEmpresa = cadastroEmpresa; }

    public String getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(String tipoDocumento) { this.tipoDocumento = tipoDocumento; }

    public String getArquivoPath() { return arquivoPath; }
    public void setArquivoPath(String arquivoPath) { this.arquivoPath = arquivoPath; }

    public String getArquivoNome() { return arquivoNome; }
    public void setArquivoNome(String arquivoNome) { this.arquivoNome = arquivoNome; }

    public String getValidado() { return validado; }
    public void setValidado(String validado) { this.validado = validado; }

    public String getMotivoRejeicao() { return motivoRejeicao; }
    public void setMotivoRejeicao(String motivoRejeicao) { this.motivoRejeicao = motivoRejeicao; }

    public LocalDate getDataEnvio() { return dataEnvio; }
    public void setDataEnvio(LocalDate dataEnvio) { this.dataEnvio = dataEnvio; }

    public LocalDate getDataValidacao() { return dataValidacao; }
    public void setDataValidacao(LocalDate dataValidacao) { this.dataValidacao = dataValidacao; }

    public Usuario getAnalista() { return analista; }
    public void setAnalista(Usuario analista) { this.analista = analista; }
}
