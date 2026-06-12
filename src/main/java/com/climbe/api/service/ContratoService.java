package com.climbe.api.service;

import com.climbe.api.dto.contrato.ContratoResponse;
import com.climbe.api.dto.contrato.EquipeContratoResponse;
import com.climbe.api.dto.contrato.MembroContratoResponse;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class ContratoService {

    private static final List<String> STATUSES_VISIVEIS_EMPRESA =
        List.of(StatusContrato.ENVIADO, StatusContrato.EM_ANALISE,
                StatusContrato.APROVADO, StatusContrato.RECUSADO);
    private static final Set<String> STATUSES_EDITAVEIS =
        Set.of(StatusContrato.RASCUNHO, StatusContrato.RECUSADO);
    private static final Set<String> STATUSES_CANCELAVEIS =
        Set.of(StatusContrato.RASCUNHO, StatusContrato.ENVIADO,
               StatusContrato.EM_ANALISE, StatusContrato.RECUSADO);

    private final ContratoRepository contratoRepository;
    private final PropostaRepository propostaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final ArquivoService arquivoService;

    public ContratoService(ContratoRepository contratoRepository,
                           PropostaRepository propostaRepository,
                           UsuarioRepository usuarioRepository,
                           NotificacaoRepository notificacaoRepository,
                           ArquivoService arquivoService) {
        this.contratoRepository = contratoRepository;
        this.propostaRepository = propostaRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoRepository = notificacaoRepository;
        this.arquivoService = arquivoService;
    }

    // ── Criação ──────────────────────────────────────────────────────────────

    public ContratoResponse criarContrato(Integer propostaId, LocalDate dataInicio, LocalDate dataFim,
                                           BigDecimal valor, MultipartFile documento) {
        Proposta proposta = propostaRepository.findById(propostaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposta não encontrada"));

        if (!StatusProposta.APROVADA.equals(proposta.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato só pode ser criado a partir de uma proposta APROVADA");
        }
        if (contratoRepository.findByPropostaId(propostaId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "A proposta já possui um contrato");
        }

        String arquivoPath = salvarArquivoOuLancar(documento);

        Contrato contrato = new Contrato();
        contrato.setProposta(proposta);
        contrato.setDataInicio(dataInicio);
        contrato.setDataFim(dataFim);
        contrato.setValor(valor);
        contrato.setArquivoPath(arquivoPath);
        contrato.setArquivoNome(documento.getOriginalFilename());
        contrato.setStatus(StatusContrato.RASCUNHO);
        contrato.setDataCriacao(LocalDate.now());

        Contrato salvo;
        try {
            salvo = contratoRepository.save(contrato);
        } catch (Exception e) {
            arquivoService.deletar(arquivoPath);
            throw e;
        }
        return toResponse(salvo);
    }

    // ── Edição ───────────────────────────────────────────────────────────────

    public ContratoResponse editar(Integer id, LocalDate dataInicio, LocalDate dataFim,
                                    BigDecimal valor, MultipartFile documento) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarEditavel(contrato);

        if (documento != null && !documento.isEmpty()) {
            String pathAntigo = contrato.getArquivoPath();
            String novoPath = salvarArquivoOuLancar(documento);
            contrato.setArquivoPath(novoPath);
            contrato.setArquivoNome(documento.getOriginalFilename());
            arquivoService.deletar(pathAntigo);
        }
        if (dataInicio != null) {
            contrato.setDataInicio(dataInicio);
        }
        if (dataFim != null) {
            contrato.setDataFim(dataFim);
        }
        if (valor != null) {
            contrato.setValor(valor);
        }

        contrato.setStatus(StatusContrato.RASCUNHO);
        return toResponse(contratoRepository.save(contrato));
    }

    @Transactional(readOnly = true)
    public Resource servirDocumento(Integer id) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && isEmpresa(auth)) {
            validarPropriedadeEmpresa(contrato, getEmpresaId(auth));
            if (!STATUSES_VISIVEIS_EMPRESA.contains(contrato.getStatus())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
        }
        return arquivoService.carregar(contrato.getArquivoPath());
    }

    // ── Transições de status (Climbe) ─────────────────────────────────────────

    public ContratoResponse enviar(Integer id) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarTransicao(contrato, StatusContrato.RASCUNHO, "enviar");
        if (contrato.getProfissionalResponsavel() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato precisa de um profissional responsável antes do envio");
        }
        if (contrato.getArquivoPath() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato precisa de um documento anexado antes do envio");
        }
        contrato.setStatus(StatusContrato.ENVIADO);
        Contrato salvo = contratoRepository.save(contrato);
        notificarEmpresa(salvo.getProposta().getEmpresa(), "CONTRATO_ENVIADO",
            "Um contrato está disponível para sua análise.");
        return toResponse(salvo);
    }

    public ContratoResponse cancelar(Integer id) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        if (StatusContrato.APROVADO.equals(contrato.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Contrato aprovado não pode ser cancelado");
        }
        if (!STATUSES_CANCELAVEIS.contains(contrato.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Não é possível cancelar um contrato com status " + contrato.getStatus());
        }
        contrato.setStatus(StatusContrato.CANCELADO);
        return toResponse(contratoRepository.save(contrato));
    }

    // ── Transições de status (Empresa cliente) ────────────────────────────────

    public ContratoResponse iniciarAnalise(Integer id, Integer empresaIdLogado) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(contrato, empresaIdLogado);
        validarTransicao(contrato, StatusContrato.ENVIADO, "iniciar análise");
        contrato.setStatus(StatusContrato.EM_ANALISE);
        return toResponse(contratoRepository.save(contrato));
    }

    public ContratoResponse aprovar(Integer id, Integer empresaIdLogado) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(contrato, empresaIdLogado);
        validarTransicao(contrato, StatusContrato.EM_ANALISE, "aprovar");
        contrato.setStatus(StatusContrato.APROVADO);
        Contrato salvo = contratoRepository.save(contrato);
        String nomeFantasia = salvo.getProposta().getEmpresa().getNomeFantasia();
        notificarFuncionarios("CONTRATO_APROVADO",
            "Contrato aprovado pela empresa " + nomeFantasia);
        notificarUsuario(salvo.getProfissionalResponsavel(), "CONTRATO_APROVADO",
            "O contrato sob sua responsabilidade foi aprovado pela empresa " + nomeFantasia);
        return toResponse(salvo);
    }

    public ContratoResponse recusar(Integer id, Integer empresaIdLogado, String justificativa) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(contrato, empresaIdLogado);
        validarTransicao(contrato, StatusContrato.EM_ANALISE, "recusar");
        contrato.setStatus(StatusContrato.RECUSADO);
        contrato.setJustificativaRecusa(justificativa);
        Contrato salvo = contratoRepository.save(contrato);
        String msg = "Contrato recusado pela empresa "
            + salvo.getProposta().getEmpresa().getNomeFantasia()
            + (justificativa != null && !justificativa.isBlank() ? " — Motivo: " + justificativa : "");
        notificarFuncionarios("CONTRATO_RECUSADO", msg);
        return toResponse(salvo);
    }

    // ── Designação de equipe (Climbe) ─────────────────────────────────────────

    public ContratoResponse designarResponsavel(Integer id, Integer usuarioId) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarEditavel(contrato);
        Usuario usuario = buscarUsuarioOuLancar(usuarioId);
        contrato.setProfissionalResponsavel(usuario);
        Contrato salvo = contratoRepository.save(contrato);
        notificarUsuario(usuario, "DESIGNACAO_CONTRATO",
            "Você foi designado como profissional responsável por um contrato.");
        return toResponse(salvo);
    }

    public ContratoResponse adicionarMembroEquipe(Integer id, Integer usuarioId) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarEditavel(contrato);
        Usuario usuario = buscarUsuarioOuLancar(usuarioId);
        boolean jaPresente = contrato.getEquipe().stream()
            .anyMatch(u -> u.getId().equals(usuarioId));
        if (jaPresente) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O profissional já integra a equipe do contrato");
        }
        contrato.getEquipe().add(usuario);
        Contrato salvo = contratoRepository.save(contrato);
        notificarUsuario(usuario, "DESIGNACAO_CONTRATO",
            "Você foi designado para a equipe de um contrato.");
        return toResponse(salvo);
    }

    public ContratoResponse removerMembroEquipe(Integer id, Integer usuarioId) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        validarEditavel(contrato);
        contrato.getEquipe().removeIf(u -> u.getId().equals(usuarioId));
        return toResponse(contratoRepository.save(contrato));
    }

    @Transactional(readOnly = true)
    public EquipeContratoResponse consultarEquipe(Integer id) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        return new EquipeContratoResponse(
            toMembro(contrato.getProfissionalResponsavel()),
            contrato.getEquipe().stream().map(this::toMembro).toList()
        );
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ContratoResponse> listarContratos(Integer propostaId, Integer empresaId) {
        List<Contrato> contratos;
        if (propostaId != null) {
            contratos = contratoRepository.findByPropostaId(propostaId).map(List::of).orElseGet(List::of);
        } else if (empresaId != null) {
            contratos = contratoRepository.findByPropostaEmpresaIdOrderByDataCriacaoDesc(empresaId);
        } else {
            contratos = contratoRepository.findAllByOrderByDataCriacaoDesc();
        }
        return contratos.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ContratoResponse buscarPorId(Integer id) {
        Contrato contrato = buscarEntidadeOuLancar(id);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && isEmpresa(auth)) {
            validarPropriedadeEmpresa(contrato, getEmpresaId(auth));
            if (!STATUSES_VISIVEIS_EMPRESA.contains(contrato.getStatus())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
        }
        return toResponse(contrato);
    }

    @Transactional(readOnly = true)
    public List<ContratoResponse> listarMinhaEmpresa(Integer empresaIdLogado) {
        return contratoRepository
            .findByPropostaEmpresaIdAndStatusInOrderByDataCriacaoDesc(empresaIdLogado, STATUSES_VISIVEIS_EMPRESA)
            .stream().map(this::toResponse).toList();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Contrato buscarEntidadeOuLancar(Integer id) {
        return contratoRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato não encontrado"));
    }

    private Usuario buscarUsuarioOuLancar(Integer usuarioId) {
        return usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
    }

    private void validarTransicao(Contrato contrato, String statusEsperado, String acao) {
        if (!statusEsperado.equals(contrato.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Não é possível " + acao + " um contrato com status " + contrato.getStatus());
        }
    }

    private void validarEditavel(Contrato contrato) {
        if (!STATUSES_EDITAVEIS.contains(contrato.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato só pode ser alterado quando RASCUNHO ou RECUSADO");
        }
    }

    private void validarPropriedadeEmpresa(Contrato contrato, Integer empresaId) {
        Empresa empresa = contrato.getProposta().getEmpresa();
        if (empresa == null || !empresa.getId().equals(empresaId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        }
    }

    private String salvarArquivoOuLancar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Documento é obrigatório");
        }
        try {
            return arquivoService.salvar(arquivo);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erro ao salvar documento");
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
                notificarUsuario(u, tipo, mensagem);
            }
        } catch (Exception ignored) {
        }
    }

    private void notificarUsuario(Usuario usuario, String tipo, String mensagem) {
        if (usuario == null) return;
        try {
            Notificacao n = new Notificacao();
            n.setUsuario(usuario);
            n.setMensagem(mensagem);
            n.setDataEnvio(LocalDate.now());
            n.setTipo(tipo);
            notificacaoRepository.save(n);
        } catch (Exception ignored) {
        }
    }

    private MembroContratoResponse toMembro(Usuario u) {
        if (u == null) return null;
        return new MembroContratoResponse(u.getId(), u.getNomeCompleto());
    }

    private ContratoResponse toResponse(Contrato c) {
        Proposta proposta = c.getProposta();
        Empresa empresa = proposta != null ? proposta.getEmpresa() : null;
        return new ContratoResponse(
            c.getId(),
            c.getStatus(),
            c.getDataInicio(),
            c.getDataFim(),
            c.getValor(),
            c.getArquivoNome(),
            c.getJustificativaRecusa(),
            c.getDataCriacao(),
            proposta != null ? proposta.getId() : null,
            proposta != null ? proposta.getTitulo() : null,
            empresa != null ? empresa.getId() : null,
            empresa != null ? empresa.getNomeFantasia() : null,
            toMembro(c.getProfissionalResponsavel()),
            c.getEquipe().stream().map(this::toMembro).toList()
        );
    }
}
