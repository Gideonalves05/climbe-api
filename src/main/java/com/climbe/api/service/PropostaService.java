package com.climbe.api.service;

import com.climbe.api.dto.PropostaResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.*;
import com.climbe.api.security.EmpresaPrincipal;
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
public class PropostaService {

    private static final Set<String> CARGOS_ADMIN = Set.of("ADM", "CEO", "CMO", "CSO");
    private static final List<String> STATUSES_VISIVEIS_EMPRESA =
        List.of(StatusProposta.ATIVADA, StatusProposta.EM_ANALISE,
                StatusProposta.APROVADA, StatusProposta.RECUSADA);
    private static final Set<String> STATUSES_EDITAVEIS =
        Set.of(StatusProposta.PENDENTE, StatusProposta.INATIVADA);
    private static final Set<String> STATUSES_INATIVAVEIS =
        Set.of(StatusProposta.PENDENTE, StatusProposta.ATIVADA,
               StatusProposta.EM_ANALISE, StatusProposta.RECUSADA);

    private final PropostaRepository propostaRepository;
    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final ArquivoService arquivoService;

    public PropostaService(PropostaRepository propostaRepository,
                           EmpresaRepository empresaRepository,
                           UsuarioRepository usuarioRepository,
                           NotificacaoRepository notificacaoRepository,
                           ArquivoService arquivoService) {
        this.propostaRepository = propostaRepository;
        this.empresaRepository = empresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoRepository = notificacaoRepository;
        this.arquivoService = arquivoService;
    }

    // ── Criação ──────────────────────────────────────────────────────────────

    public PropostaResponse criarProposta(Integer empresaId, String titulo,
                                          MultipartFile arquivo, String emailLogado) {
        Empresa empresa = empresaRepository.findById(empresaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa não encontrada"));

        Usuario usuarioLogado = usuarioRepository.findByEmail(emailLogado)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado"));

        String arquivoPath = salvarArquivoOuLancar(arquivo);

        Proposta proposta = new Proposta();
        proposta.setEmpresa(empresa);
        proposta.setUsuario(usuarioLogado);
        proposta.setTitulo(titulo);
        proposta.setArquivoPath(arquivoPath);
        proposta.setArquivoNome(arquivo.getOriginalFilename());
        proposta.setStatus(StatusProposta.PENDENTE);
        proposta.setDataCriacao(LocalDate.now());

        Proposta salva;
        try {
            salva = propostaRepository.save(proposta);
        } catch (Exception e) {
            arquivoService.deletar(arquivoPath);
            throw e;
        }

        notificarAdmins(empresa, salva, "NOVA_PROPOSTA",
            "Nova proposta comercial criada para " + empresa.getNomeFantasia() + ": " + salva.getTitulo());

        return toResponse(salva);
    }

    // ── Edição ───────────────────────────────────────────────────────────────

    public PropostaResponse editar(Integer id, String titulo, MultipartFile arquivo) {
        Proposta proposta = buscarEntidadeOuLancar(id);

        if (!STATUSES_EDITAVEIS.contains(proposta.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Proposta só pode ser editada quando PENDENTE ou INATIVADA");
        }

        if (arquivo != null && !arquivo.isEmpty()) {
            String pathAntigo = proposta.getArquivoPath();
            String novoPath = salvarArquivoOuLancar(arquivo);
            proposta.setArquivoPath(novoPath);
            proposta.setArquivoNome(arquivo.getOriginalFilename());
            arquivoService.deletar(pathAntigo);
        }

        if (titulo != null && !titulo.isBlank()) {
            proposta.setTitulo(titulo);
        }

        proposta.setStatus(StatusProposta.PENDENTE);
        return toResponse(propostaRepository.save(proposta));
    }

    // ── Transições de status (Climbe) ─────────────────────────────────────────

    public PropostaResponse ativar(Integer id) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        validarTransicao(proposta, StatusProposta.PENDENTE, "ativar");
        proposta.setStatus(StatusProposta.ATIVADA);
        Proposta salva = propostaRepository.save(proposta);
        notificarEmpresa(salva.getEmpresa(), salva, "PROPOSTA_DISPONIVEL",
            "Uma proposta comercial está disponível para sua análise: " + salva.getTitulo());
        return toResponse(salva);
    }

    public PropostaResponse inativar(Integer id) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        if (!STATUSES_INATIVAVEIS.contains(proposta.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Proposta aprovada não pode ser inativada");
        }
        proposta.setStatus(StatusProposta.INATIVADA);
        return toResponse(propostaRepository.save(proposta));
    }

    // ── Transições de status (Empresa cliente) ────────────────────────────────

    public PropostaResponse iniciarAnalise(Integer id, Integer empresaIdLogado) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(proposta, empresaIdLogado);
        validarTransicao(proposta, StatusProposta.ATIVADA, "iniciar análise");
        proposta.setStatus(StatusProposta.EM_ANALISE);
        return toResponse(propostaRepository.save(proposta));
    }

    public PropostaResponse aprovar(Integer id, Integer empresaIdLogado) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(proposta, empresaIdLogado);
        validarTransicao(proposta, StatusProposta.EM_ANALISE, "aprovar");
        proposta.setStatus(StatusProposta.APROVADA);
        Proposta salva = propostaRepository.save(proposta);
        notificarTodosFuncionarios(salva.getEmpresa(), salva, "PROPOSTA_APROVADA",
            "Proposta aprovada pela empresa " + salva.getEmpresa().getNomeFantasia() + ": " + salva.getTitulo());
        return toResponse(salva);
    }

    public PropostaResponse recusar(Integer id, Integer empresaIdLogado, String justificativa) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        validarPropriedadeEmpresa(proposta, empresaIdLogado);
        validarTransicao(proposta, StatusProposta.EM_ANALISE, "recusar");
        proposta.setStatus(StatusProposta.RECUSADA);
        proposta.setJustificativaRecusa(justificativa);
        Proposta salva = propostaRepository.save(proposta);
        String msg = "Proposta recusada pela empresa " + salva.getEmpresa().getNomeFantasia()
            + ": " + salva.getTitulo()
            + (justificativa != null && !justificativa.isBlank() ? " — Motivo: " + justificativa : "");
        notificarTodosFuncionarios(salva.getEmpresa(), salva, "PROPOSTA_RECUSADA", msg);
        return toResponse(salva);
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PropostaResponse buscarPorId(Integer id) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && isEmpresa(auth)) {
            Integer empresaIdLogado = getEmpresaId(auth);
            if (!proposta.getEmpresa().getId().equals(empresaIdLogado)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            if (!STATUSES_VISIVEIS_EMPRESA.contains(proposta.getStatus())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
        }
        return toResponse(proposta);
    }

    @Transactional(readOnly = true)
    public List<PropostaResponse> listarPorEmpresa(Integer empresaId) {
        List<Proposta> propostas = empresaId != null
            ? propostaRepository.findByEmpresaIdOrderByDataCriacaoDesc(empresaId)
            : propostaRepository.findAllByOrderByDataCriacaoDesc();
        return propostas.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PropostaResponse> listarMinhaEmpresa(Integer empresaIdLogado) {
        return propostaRepository
            .findByEmpresaIdAndStatusInOrderByDataCriacaoDesc(empresaIdLogado, STATUSES_VISIVEIS_EMPRESA)
            .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public org.springframework.core.io.Resource servirArquivo(Integer id) {
        Proposta proposta = buscarEntidadeOuLancar(id);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && isEmpresa(auth)) {
            Integer empresaIdLogado = getEmpresaId(auth);
            if (!proposta.getEmpresa().getId().equals(empresaIdLogado)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            if (!STATUSES_VISIVEIS_EMPRESA.contains(proposta.getStatus())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
        }
        return arquivoService.carregar(proposta.getArquivoPath());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Proposta buscarEntidadeOuLancar(Integer id) {
        return propostaRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposta não encontrada"));
    }

    private void validarTransicao(Proposta proposta, String statusEsperado, String acao) {
        if (!statusEsperado.equals(proposta.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Não é possível " + acao + " uma proposta com status " + proposta.getStatus());
        }
    }

    private void validarPropriedadeEmpresa(Proposta proposta, Integer empresaId) {
        if (!proposta.getEmpresa().getId().equals(empresaId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        }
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

    private void notificarAdmins(Empresa empresa, Proposta proposta, String tipo, String mensagem) {
        try {
            List<Usuario> admins = usuarioRepository.findByCargoNomeCargoIn(CARGOS_ADMIN);
            for (Usuario admin : admins) {
                Notificacao n = new Notificacao();
                n.setUsuario(admin);
                n.setMensagem(mensagem);
                n.setDataEnvio(LocalDate.now());
                n.setTipo(tipo);
                notificacaoRepository.save(n);
            }
        } catch (Exception ignored) {
        }
    }

    private void notificarTodosFuncionarios(Empresa empresa, Proposta proposta, String tipo, String mensagem) {
        try {
            List<Usuario> todos = usuarioRepository.findAll().stream()
                .filter(u -> !"INATIVO".equals(u.getSituacao()))
                .toList();
            for (Usuario u : todos) {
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

    private void notificarEmpresa(Empresa empresa, Proposta proposta, String tipo, String mensagem) {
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

    private PropostaResponse toResponse(Proposta p) {
        return new PropostaResponse(
            p.getId(),
            p.getTitulo(),
            p.getArquivoNome(),
            p.getStatus(),
            p.getJustificativaRecusa(),
            p.getDataCriacao(),
            p.getEmpresa() != null ? p.getEmpresa().getId() : null,
            p.getEmpresa() != null ? p.getEmpresa().getNomeFantasia() : null,
            p.getUsuario() != null ? p.getUsuario().getId() : null,
            p.getUsuario() != null ? p.getUsuario().getNomeCompleto() : null
        );
    }
}
