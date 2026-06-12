package com.climbe.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "planilha_backups")
public class PlanilhaBackup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_planilha_backup")
    private Integer id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "planilha_id", nullable = false)
    private Planilha planilha;

    @Column(name = "url_copia", length = 500)
    private String urlCopia;

    @Column(name = "nome_copia", length = 255, nullable = false)
    private String nomeCopia;

    @Column(name = "google_file_id", length = 255)
    private String googleFileId;

    @Column(name = "status", length = 20, nullable = false)
    private String status;

    @Column(name = "mensagem_erro", columnDefinition = "TEXT")
    private String mensagemErro;

    @Column(name = "data_backup", nullable = false)
    private LocalDateTime dataBackup;

    @ManyToOne
    @JoinColumn(name = "criado_por_id")
    private Usuario criadoPor;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Planilha getPlanilha() { return planilha; }
    public void setPlanilha(Planilha planilha) { this.planilha = planilha; }

    public String getUrlCopia() { return urlCopia; }
    public void setUrlCopia(String urlCopia) { this.urlCopia = urlCopia; }

    public String getNomeCopia() { return nomeCopia; }
    public void setNomeCopia(String nomeCopia) { this.nomeCopia = nomeCopia; }

    public String getGoogleFileId() { return googleFileId; }
    public void setGoogleFileId(String googleFileId) { this.googleFileId = googleFileId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMensagemErro() { return mensagemErro; }
    public void setMensagemErro(String mensagemErro) { this.mensagemErro = mensagemErro; }

    public LocalDateTime getDataBackup() { return dataBackup; }
    public void setDataBackup(LocalDateTime dataBackup) { this.dataBackup = dataBackup; }

    public Usuario getCriadoPor() { return criadoPor; }
    public void setCriadoPor(Usuario criadoPor) { this.criadoPor = criadoPor; }
}
