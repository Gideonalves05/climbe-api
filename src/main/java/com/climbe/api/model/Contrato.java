package com.climbe.api.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "contratos")
public class Contrato {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_contrato")
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "proposta_id")
    private Proposta proposta;

    @Column(name = "data_inicio")
    private LocalDate dataInicio;

    @Column(name = "data_fim")
    private LocalDate dataFim;

    @Column(name = "status", length = 255)
    private String status;

    @Column(name = "valor", precision = 15, scale = 2)
    private BigDecimal valor;

    @Column(name = "arquivo_path", length = 500)
    private String arquivoPath;

    @Column(name = "arquivo_nome", length = 255)
    private String arquivoNome;

    @Column(name = "data_criacao")
    private LocalDate dataCriacao;

    @Column(name = "data_confirmacao")
    private LocalDate dataConfirmacao;

    @Column(name = "prazo_conclusao")
    private LocalDate prazoConclusao;

    @Column(name = "elenco_finalizado_em")
    private LocalDateTime elencoFinalizadoEm;

    @Column(name = "data_liberacao_ferramentas")
    private LocalDateTime dataLiberacaoFerramentas;

    @Column(name = "data_encerramento")
    private LocalDateTime dataEncerramento;

    @Column(name = "justificativa_recusa", columnDefinition = "TEXT")
    private String justificativaRecusa;

    @ManyToOne
    @JoinColumn(name = "profissional_responsavel_id")
    private Usuario profissionalResponsavel;

    @ManyToMany
    @JoinTable(
        name = "contrato_equipe",
        joinColumns = @JoinColumn(name = "id_contrato"),
        inverseJoinColumns = @JoinColumn(name = "id_usuario")
    )
    private List<Usuario> equipe = new ArrayList<>();

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Proposta getProposta() { return proposta; }
    public void setProposta(Proposta proposta) { this.proposta = proposta; }

    public LocalDate getDataInicio() { return dataInicio; }
    public void setDataInicio(LocalDate dataInicio) { this.dataInicio = dataInicio; }

    public LocalDate getDataFim() { return dataFim; }
    public void setDataFim(LocalDate dataFim) { this.dataFim = dataFim; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }

    public String getArquivoPath() { return arquivoPath; }
    public void setArquivoPath(String arquivoPath) { this.arquivoPath = arquivoPath; }

    public String getArquivoNome() { return arquivoNome; }
    public void setArquivoNome(String arquivoNome) { this.arquivoNome = arquivoNome; }

    public LocalDate getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDate dataCriacao) { this.dataCriacao = dataCriacao; }

    public LocalDate getDataConfirmacao() { return dataConfirmacao; }
    public void setDataConfirmacao(LocalDate dataConfirmacao) { this.dataConfirmacao = dataConfirmacao; }

    public LocalDate getPrazoConclusao() { return prazoConclusao; }
    public void setPrazoConclusao(LocalDate prazoConclusao) { this.prazoConclusao = prazoConclusao; }

    public LocalDateTime getElencoFinalizadoEm() { return elencoFinalizadoEm; }
    public void setElencoFinalizadoEm(LocalDateTime elencoFinalizadoEm) { this.elencoFinalizadoEm = elencoFinalizadoEm; }

    public LocalDateTime getDataLiberacaoFerramentas() { return dataLiberacaoFerramentas; }
    public void setDataLiberacaoFerramentas(LocalDateTime dataLiberacaoFerramentas) { this.dataLiberacaoFerramentas = dataLiberacaoFerramentas; }

    public LocalDateTime getDataEncerramento() { return dataEncerramento; }
    public void setDataEncerramento(LocalDateTime dataEncerramento) { this.dataEncerramento = dataEncerramento; }

    public String getJustificativaRecusa() { return justificativaRecusa; }
    public void setJustificativaRecusa(String justificativaRecusa) { this.justificativaRecusa = justificativaRecusa; }

    public Usuario getProfissionalResponsavel() { return profissionalResponsavel; }
    public void setProfissionalResponsavel(Usuario profissionalResponsavel) { this.profissionalResponsavel = profissionalResponsavel; }

    public List<Usuario> getEquipe() { return equipe; }
    public void setEquipe(List<Usuario> equipe) { this.equipe = equipe; }
}
