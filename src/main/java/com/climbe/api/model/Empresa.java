package com.climbe.api.model;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "empresas")
public class Empresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_empresa")
    private Integer id;

    @Column(name = "razao_social", length = 255)
    private String razaoSocial;

    @Column(name = "nome_fantasia", length = 255)
    private String nomeFantasia;

    @Column(name = "cnpj", length = 18)
    private String cnpj;

    @Column(name = "logradouro", length = 255)
    private String logradouro;

    @Column(name = "numero", length = 255)
    private String numero;

    @Column(name = "bairro", length = 255)
    private String bairro;

    @Column(name = "cidade", length = 255)
    private String cidade;

    @Column(name = "uf", length = 255)
    private String uf;

    @Column(name = "cep", length = 255)
    private String cep;

    @Column(name = "telefone", length = 50)
    private String telefone;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "senha_hash", length = 60)
    private String senhaHash;

    @Column(name = "status", length = 50)
    private String status;

    @Column(name = "representante_nome", length = 255)
    private String representanteNome;

    @Column(name = "representante_cpf", length = 14)
    private String representanteCpf;

    @Column(name = "representante_contato", length = 50)
    private String representanteContato;

    @ManyToMany
    @JoinTable(
        name = "empresa_servico",
        joinColumns = @JoinColumn(name = "id_empresa"),
        inverseJoinColumns = @JoinColumn(name = "id_servico")
    )
    private List<Servico> servicos;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getRazaoSocial() { return razaoSocial; }
    public void setRazaoSocial(String razaoSocial) { this.razaoSocial = razaoSocial; }

    public String getNomeFantasia() { return nomeFantasia; }
    public void setNomeFantasia(String nomeFantasia) { this.nomeFantasia = nomeFantasia; }

    public String getCnpj() { return cnpj; }
    public void setCnpj(String cnpj) { this.cnpj = cnpj; }

    public String getLogradouro() { return logradouro; }
    public void setLogradouro(String logradouro) { this.logradouro = logradouro; }

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public String getBairro() { return bairro; }
    public void setBairro(String bairro) { this.bairro = bairro; }

    public String getCidade() { return cidade; }
    public void setCidade(String cidade) { this.cidade = cidade; }

    public String getUf() { return uf; }
    public void setUf(String uf) { this.uf = uf; }

    public String getCep() { return cep; }
    public void setCep(String cep) { this.cep = cep; }

    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getSenhaHash() { return senhaHash; }
    public void setSenhaHash(String senhaHash) { this.senhaHash = senhaHash; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRepresentanteNome() { return representanteNome; }
    public void setRepresentanteNome(String representanteNome) { this.representanteNome = representanteNome; }

    public String getRepresentanteCpf() { return representanteCpf; }
    public void setRepresentanteCpf(String representanteCpf) { this.representanteCpf = representanteCpf; }

    public String getRepresentanteContato() { return representanteContato; }
    public void setRepresentanteContato(String representanteContato) { this.representanteContato = representanteContato; }

    public List<Servico> getServicos() { return servicos; }
    public void setServicos(List<Servico> servicos) { this.servicos = servicos; }
}
