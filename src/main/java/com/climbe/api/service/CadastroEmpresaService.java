package com.climbe.api.service;

import com.climbe.api.dto.cadastro.AtualizarDadosEmpresaRequest;
import com.climbe.api.dto.cadastro.CadastroEmpresaResponse;
import com.climbe.api.dto.cadastro.DocumentoResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.*;
import com.climbe.api.security.EmpresaPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class CadastroEmpresaService {

    private static final Set<String> STATUSES_DOCUMENTO_REMOVIVEIS =
        Set.of(StatusDocumento.PENDENTE, StatusDocumento.REJEITADO);

    private final CadastroEmpresaRepository cadastroRepository;
    private final ContratoRepository contratoRepository;
    private final DocumentoRepository documentoRepository;
    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final ArquivoService arquivoService;

    public CadastroEmpresaService(CadastroEmpresaRepository cadastroRepository,
                                  ContratoRepository contratoRepository,
                                  DocumentoRepository documentoRepository,
                                  EmpresaRepository empresaRepository,
                                  UsuarioRepository usuarioRepository,
                                  NotificacaoRepository notificacaoRepository,
                                  ArquivoService arquivoService) {
        this.cadastroRepository = cadastroRepository;
        this.contratoRepository = contratoRepository;
        this.documentoRepository = documentoRepository;
        this.empresaRepository = empresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoRepository = notificacaoRepository;
        this.arquivoService = arquivoService;
    }

    // ── Abertura ──────────────────────────────────────────────────────────────

    public CadastroEmpresaResponse abrirSolicitacao(Integer contratoId) {
        Contrato contrato = contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato não encontrado"));

        if (!StatusContrato.APROVADO.equals(contrato.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "A solicitação de cadastro exige um contrato APROVADO");
        }
        if (cadastroRepository.findByContratoId(contratoId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato já possui uma solicitação de cadastro");
        }

        CadastroEmpresa cadastro = new CadastroEmpresa();
        cadastro.setContrato(contrato);
        cadastro.setStatus(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO);
        cadastro.setDataCriacao(LocalDate.now());
        CadastroEmpresa salvo = cadastroRepository.save(cadastro);

        notificarEmpresa(empresaDoCadastro(salvo), "CADASTRO_SOLICITADO",
            "Foi aberta uma solicitação para envio dos seus dados e documentos.");
        return toResponse(salvo);
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<CadastroEmpresaResponse> listar(String status, Integer empresaId) {
        List<CadastroEmpresa> base;
        if (status != null) {
            base = cadastroRepository.findByStatusOrderByDataCriacaoDesc(status);
        } else if (empresaId != null) {
            base = cadastroRepository.findByContratoPropostaEmpresaIdOrderByDataCriacaoDesc(empresaId);
        } else {
            base = cadastroRepository.findAllByOrderByDataCriacaoDesc();
        }
        return base.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CadastroEmpresaResponse buscarPorId(Integer id) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && isEmpresa(auth)) {
            validarPropriedadeEmpresa(cadastro, getEmpresaId(auth));
        }
        return toResponse(cadastro);
    }

    @Transactional(readOnly = true)
    public List<CadastroEmpresaResponse> listarMinhaEmpresa(Integer empresaIdLogado) {
        return cadastroRepository
            .findByContratoPropostaEmpresaIdOrderByDataCriacaoDesc(empresaIdLogado)
            .stream().map(this::toResponse).toList();
    }

    // ── Reabertura ────────────────────────────────────────────────────────────

    public CadastroEmpresaResponse reabrir(Integer id, boolean callerIsEmpresa, Integer empresaIdLogado) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        if (callerIsEmpresa) {
            validarPropriedadeEmpresa(cadastro, empresaIdLogado);
        }
        if (!StatusCadastroEmpresa.RECUSADA.equals(cadastro.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Apenas solicitações RECUSADAS podem ser reabertas");
        }
        cadastro.setStatus(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO);
        return toResponse(cadastroRepository.save(cadastro));
    }

    // ── Atualização do cadastro pela empresa ──────────────────────────────────

    public CadastroEmpresaResponse atualizarDadosEmpresa(Integer id,
                                                        AtualizarDadosEmpresaRequest req,
                                                        Integer empresaIdLogado) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(cadastro, empresaIdLogado);
        validarStatusPendente(cadastro, "atualizar cadastro");

        Empresa empresa = empresaDoCadastro(cadastro);
        if (req.cnpj() != null) empresa.setCnpj(req.cnpj());
        if (req.logradouro() != null) empresa.setLogradouro(req.logradouro());
        if (req.numero() != null) empresa.setNumero(req.numero());
        if (req.bairro() != null) empresa.setBairro(req.bairro());
        if (req.cidade() != null) empresa.setCidade(req.cidade());
        if (req.uf() != null) empresa.setUf(req.uf());
        if (req.cep() != null) empresa.setCep(req.cep());
        if (req.telefone() != null) empresa.setTelefone(req.telefone());
        if (req.representanteNome() != null) empresa.setRepresentanteNome(req.representanteNome());
        if (req.representanteCpf() != null) empresa.setRepresentanteCpf(req.representanteCpf());
        empresaRepository.save(empresa);
        return toResponse(cadastro);
    }

    // ── Documentos: envio pela empresa ────────────────────────────────────────

    public DocumentoResponse enviarDocumento(Integer id, String tipoDocumento,
                                              MultipartFile arquivo, Integer empresaIdLogado) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(cadastro, empresaIdLogado);
        validarStatusPendente(cadastro, "enviar documento");

        if (tipoDocumento == null || tipoDocumento.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tipoDocumento é obrigatório");
        }
        String path = salvarArquivoOuLancar(arquivo);

        Documento doc = new Documento();
        doc.setCadastroEmpresa(cadastro);
        doc.setEmpresa(empresaDoCadastro(cadastro));
        doc.setTipoDocumento(tipoDocumento);
        doc.setArquivoPath(path);
        doc.setArquivoNome(arquivo.getOriginalFilename());
        doc.setValidado(StatusDocumento.PENDENTE);
        doc.setDataEnvio(LocalDate.now());

        Documento salvo;
        try {
            salvo = documentoRepository.save(doc);
        } catch (Exception e) {
            arquivoService.deletar(path);
            throw e;
        }
        return toDocumentoResponse(salvo);
    }

    @Transactional(readOnly = true)
    public List<DocumentoResponse> listarDocumentos(Integer id, boolean callerIsEmpresa, Integer empresaIdLogado) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        if (callerIsEmpresa) {
            validarPropriedadeEmpresa(cadastro, empresaIdLogado);
        }
        return documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(id)
            .stream().map(this::toDocumentoResponse).toList();
    }

    public void removerDocumento(Integer id, Integer docId, Integer empresaIdLogado) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(cadastro, empresaIdLogado);
        validarStatusPendente(cadastro, "remover documento");

        Documento doc = buscarDocumentoOuLancar(docId);
        if (doc.getCadastroEmpresa() == null || !doc.getCadastroEmpresa().getId().equals(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Documento não encontrado nesta solicitação");
        }
        if (!STATUSES_DOCUMENTO_REMOVIVEIS.contains(doc.getValidado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Documento aprovado não pode ser removido");
        }
        String path = doc.getArquivoPath();
        documentoRepository.delete(doc);
        arquivoService.deletar(path);
    }

    // ── Submissão pela empresa ────────────────────────────────────────────────

    public CadastroEmpresaResponse submeter(Integer id, Integer empresaIdLogado) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(cadastro, empresaIdLogado);
        if (!StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO.equals(cadastro.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Apenas solicitações em PENDENTE_PREENCHIMENTO podem ser submetidas");
        }

        Empresa empresa = empresaDoCadastro(cadastro);
        validarCadastroCompleto(empresa);

        List<Documento> documentos = documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(id);
        if (documentos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "É necessário enviar ao menos um documento antes da submissão");
        }

        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        cadastro.setDataSubmissao(LocalDate.now());
        CadastroEmpresa salvo = cadastroRepository.save(cadastro);
        notificarFuncionarios("CADASTRO_SUBMETIDO",
            "Cadastro submetido para análise pela empresa " + empresa.getNomeFantasia());
        return toResponse(salvo);
    }

    // ── Validação Climbe ──────────────────────────────────────────────────────

    public DocumentoResponse aprovarDocumento(Integer id, Integer docId, String emailFuncionario) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarStatusEmAnalise(cadastro);
        Documento doc = buscarDocumentoDoCadastro(id, docId);
        validarDocumentoPendente(doc);

        doc.setValidado(StatusDocumento.APROVADO);
        doc.setMotivoRejeicao(null);
        doc.setAnalista(buscarUsuarioPorEmail(emailFuncionario));
        doc.setDataValidacao(LocalDate.now());
        Documento salvo = documentoRepository.save(doc);

        notificarEmpresa(empresaDoCadastro(cadastro), "DOCUMENTO_APROVADO",
            "Documento aprovado: " + salvo.getTipoDocumento());
        return toDocumentoResponse(salvo);
    }

    public DocumentoResponse rejeitarDocumento(Integer id, Integer docId, String motivo, String emailFuncionario) {
        if (motivo == null || motivo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "motivo é obrigatório");
        }
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarStatusEmAnalise(cadastro);
        Documento doc = buscarDocumentoDoCadastro(id, docId);
        validarDocumentoPendente(doc);

        doc.setValidado(StatusDocumento.REJEITADO);
        doc.setMotivoRejeicao(motivo);
        doc.setAnalista(buscarUsuarioPorEmail(emailFuncionario));
        doc.setDataValidacao(LocalDate.now());
        Documento salvo = documentoRepository.save(doc);

        notificarEmpresa(empresaDoCadastro(cadastro), "DOCUMENTO_REJEITADO",
            "Documento rejeitado: " + salvo.getTipoDocumento() + " — Motivo: " + motivo);
        return toDocumentoResponse(salvo);
    }

    public CadastroEmpresaResponse aprovarCadastro(Integer id, String emailFuncionario) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarStatusEmAnalise(cadastro);

        List<Documento> docs = documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(id);
        boolean temPendente = docs.stream().anyMatch(d -> StatusDocumento.PENDENTE.equals(d.getValidado()));
        boolean temRejeitado = docs.stream().anyMatch(d -> StatusDocumento.REJEITADO.equals(d.getValidado()));
        if (temPendente) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Há documento sem validação. Aprove ou rejeite todos antes de aprovar o cadastro.");
        }
        if (temRejeitado) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Há documento rejeitado. Não é possível aprovar o cadastro.");
        }

        cadastro.setStatus(StatusCadastroEmpresa.APROVADA);
        cadastro.setDataValidacao(LocalDate.now());
        cadastro.setAnalista(buscarUsuarioPorEmail(emailFuncionario));

        Empresa empresa = empresaDoCadastro(cadastro);
        empresa.setStatus(StatusEmpresa.ATIVO);
        empresaRepository.save(empresa);
        CadastroEmpresa salvo = cadastroRepository.save(cadastro);

        notificarEmpresa(empresa, "CADASTRO_APROVADO",
            "Seu cadastro foi aprovado. A empresa " + empresa.getNomeFantasia() + " está agora ATIVA.");
        return toResponse(salvo);
    }

    public CadastroEmpresaResponse recusarCadastro(Integer id, String justificativa, String emailFuncionario) {
        if (justificativa == null || justificativa.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "justificativa é obrigatória");
        }
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        validarStatusEmAnalise(cadastro);

        cadastro.setStatus(StatusCadastroEmpresa.RECUSADA);
        cadastro.setJustificativaRecusa(justificativa);
        cadastro.setDataValidacao(LocalDate.now());
        cadastro.setAnalista(buscarUsuarioPorEmail(emailFuncionario));
        CadastroEmpresa salvo = cadastroRepository.save(cadastro);

        notificarEmpresa(empresaDoCadastro(cadastro), "CADASTRO_RECUSADO",
            "Seu cadastro foi recusado — Motivo: " + justificativa);
        return toResponse(salvo);
    }

    // ── Download ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Resource servirArquivoDocumento(Integer id, Integer docId) {
        CadastroEmpresa cadastro = buscarEntidadeOuLancar(id);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && isEmpresa(auth)) {
            validarPropriedadeEmpresa(cadastro, getEmpresaId(auth));
        }
        Documento doc = buscarDocumentoDoCadastro(id, docId);
        return arquivoService.carregar(doc.getArquivoPath());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private CadastroEmpresa buscarEntidadeOuLancar(Integer id) {
        return cadastroRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitação não encontrada"));
    }

    private Documento buscarDocumentoOuLancar(Integer docId) {
        return documentoRepository.findById(docId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Documento não encontrado"));
    }

    private Documento buscarDocumentoDoCadastro(Integer cadastroId, Integer docId) {
        Documento doc = buscarDocumentoOuLancar(docId);
        if (doc.getCadastroEmpresa() == null || !doc.getCadastroEmpresa().getId().equals(cadastroId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Documento não encontrado nesta solicitação");
        }
        return doc;
    }

    private Usuario buscarUsuarioPorEmail(String email) {
        return usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado"));
    }

    private Empresa empresaDoCadastro(CadastroEmpresa cadastro) {
        Contrato c = cadastro.getContrato();
        if (c == null || c.getProposta() == null || c.getProposta().getEmpresa() == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Solicitação sem empresa vinculada");
        }
        return c.getProposta().getEmpresa();
    }

    private void validarPropriedadeEmpresa(CadastroEmpresa cadastro, Integer empresaId) {
        Empresa empresa = empresaDoCadastro(cadastro);
        if (!empresa.getId().equals(empresaId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        }
    }

    private void validarStatusPendente(CadastroEmpresa cadastro, String acao) {
        if (!StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO.equals(cadastro.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Não é possível " + acao + " com a solicitação em " + cadastro.getStatus());
        }
    }

    private void validarStatusEmAnalise(CadastroEmpresa cadastro) {
        if (!StatusCadastroEmpresa.EM_ANALISE.equals(cadastro.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Operação só permitida com a solicitação em EM_ANALISE");
        }
    }

    private void validarDocumentoPendente(Documento doc) {
        if (!StatusDocumento.PENDENTE.equals(doc.getValidado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Documento já foi validado");
        }
    }

    private void validarCadastroCompleto(Empresa empresa) {
        if (isBlank(empresa.getCnpj())
            || isBlank(empresa.getLogradouro())
            || isBlank(empresa.getCidade())
            || isBlank(empresa.getUf())
            || isBlank(empresa.getCep())
            || isBlank(empresa.getRepresentanteNome())
            || isBlank(empresa.getRepresentanteCpf())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cadastro incompleto. Preencha CNPJ, endereço e dados do representante.");
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String salvarArquivoOuLancar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Arquivo é obrigatório");
        }
        try {
            return arquivoService.salvar(arquivo);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erro ao salvar arquivo");
        }
    }

    private boolean isEmpresa(Authentication auth) {
        return auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_EMPRESA".equals(a.getAuthority()));
    }

    private Integer getEmpresaId(Authentication auth) {
        return ((EmpresaPrincipal) auth.getPrincipal()).getId();
    }

    private void notificarEmpresa(Empresa empresa, String tipo, String mensagem) {
        try {
            Notificacao n = new Notificacao();
            n.setEmpresa(empresa);
            n.setMensagem(mensagem);
            n.setDataEnvio(LocalDate.now());
            n.setTipo(tipo);
            notificacaoRepository.save(n);
        } catch (Exception ignored) {
        }
    }

    private void notificarFuncionarios(String tipo, String mensagem) {
        try {
            List<Usuario> ativos = usuarioRepository.findAll().stream()
                .filter(u -> !"INATIVO".equals(u.getSituacao()))
                .toList();
            for (Usuario u : ativos) {
                Notificacao n = new Notificacao();
                n.setUsuario(u);
                n.setMensagem(mensagem);
                n.setDataEnvio(LocalDate.now());
                n.setTipo(tipo);
                notificacaoRepository.save(n);
            }
        } catch (Exception ignored) {
        }
    }

    private DocumentoResponse toDocumentoResponse(Documento d) {
        return new DocumentoResponse(
            d.getId(),
            d.getTipoDocumento(),
            d.getArquivoNome(),
            d.getValidado(),
            d.getMotivoRejeicao(),
            d.getDataEnvio(),
            d.getDataValidacao(),
            d.getAnalista() != null ? d.getAnalista().getId() : null,
            d.getAnalista() != null ? d.getAnalista().getNomeCompleto() : null
        );
    }

    private CadastroEmpresaResponse toResponse(CadastroEmpresa c) {
        Empresa empresa = c.getContrato() != null && c.getContrato().getProposta() != null
            ? c.getContrato().getProposta().getEmpresa() : null;
        List<DocumentoResponse> docs = documentoRepository
            .findByCadastroEmpresaIdOrderByDataEnvioDesc(c.getId())
            .stream().map(this::toDocumentoResponse).toList();
        return new CadastroEmpresaResponse(
            c.getId(),
            c.getStatus(),
            c.getDataCriacao(),
            c.getDataSubmissao(),
            c.getDataValidacao(),
            c.getJustificativaRecusa(),
            c.getAnalista() != null ? c.getAnalista().getId() : null,
            c.getAnalista() != null ? c.getAnalista().getNomeCompleto() : null,
            c.getContrato() != null ? c.getContrato().getId() : null,
            empresa != null ? empresa.getId() : null,
            empresa != null ? empresa.getNomeFantasia() : null,
            docs
        );
    }
}
