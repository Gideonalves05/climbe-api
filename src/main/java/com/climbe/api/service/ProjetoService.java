package com.climbe.api.service;

import com.climbe.api.dto.projeto.*;
import com.climbe.api.model.*;
import com.climbe.api.repository.*;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.PlanilhaBackupService.BackupResultado;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class ProjetoService {

    private static final int PRAZO_DEFAULT_DIAS = 30;

    private final ContratoRepository contratoRepository;
    private final CadastroEmpresaRepository cadastroEmpresaRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PlanilhaRepository planilhaRepository;
    private final PlanilhaService planilhaService;
    private final PlanilhaBackupService planilhaBackupService;
    private final ProjetoReuniaoService projetoReuniaoService;
    private final RelatorioService relatorioService;

    public ProjetoService(ContratoRepository contratoRepository,
                          CadastroEmpresaRepository cadastroEmpresaRepository,
                          NotificacaoRepository notificacaoRepository,
                          UsuarioRepository usuarioRepository,
                          PlanilhaRepository planilhaRepository,
                          PlanilhaService planilhaService,
                          PlanilhaBackupService planilhaBackupService,
                          @Lazy ProjetoReuniaoService projetoReuniaoService,
                          @Lazy RelatorioService relatorioService) {
        this.contratoRepository = contratoRepository;
        this.cadastroEmpresaRepository = cadastroEmpresaRepository;
        this.notificacaoRepository = notificacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.planilhaRepository = planilhaRepository;
        this.planilhaService = planilhaService;
        this.planilhaBackupService = planilhaBackupService;
        this.projetoReuniaoService = projetoReuniaoService;
        this.relatorioService = relatorioService;
    }

    // ── Confirmação ──────────────────────────────────────────────────────────

    public ProjetoResponse confirmar(Integer contratoId, LocalDate prazoConclusao) {
        Contrato contrato = buscarContratoOuLancar(contratoId);

        if (!StatusContrato.APROVADO.equals(contrato.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato precisa estar APROVADO para ser confirmado");
        }
        if (contrato.getDataConfirmacao() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato já foi confirmado");
        }

        CadastroEmpresa cadastro = cadastroEmpresaRepository.findByContratoId(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                "O cadastro da empresa não foi iniciado para este contrato"));
        if (!StatusCadastroEmpresa.APROVADA.equals(cadastro.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O cadastro da empresa não está aprovado");
        }

        LocalDate hoje = LocalDate.now();
        LocalDate prazoFinal = prazoConclusao != null ? prazoConclusao : hoje.plusDays(PRAZO_DEFAULT_DIAS);
        if (!prazoFinal.isAfter(hoje)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "O prazo de conclusão deve ser posterior à data de confirmação");
        }

        contrato.setDataConfirmacao(hoje);
        contrato.setPrazoConclusao(prazoFinal);
        Contrato salvo = contratoRepository.save(contrato);

        Empresa empresa = salvo.getProposta() != null ? salvo.getProposta().getEmpresa() : null;
        String mensagemEmpresa = "Seu cadastro foi confirmado. Prazo de conclusão do serviço: " + prazoFinal + ".";
        notificarEmpresa(empresa, "CADASTRO_CONFIRMADO", mensagemEmpresa);

        String mensagemEquipe = "Projeto confirmado. Prazo de conclusão: " + prazoFinal + ".";
        notificarUsuario(salvo.getProfissionalResponsavel(), "PROJETO_CONFIRMADO", mensagemEquipe);
        notificarEquipe(salvo.getEquipe(), "PROJETO_CONFIRMADO", mensagemEquipe);

        return toResponse(salvo);
    }

    // ── Ajuste de prazo ──────────────────────────────────────────────────────

    public ProjetoResponse ajustarPrazo(Integer contratoId, LocalDate prazoConclusao) {
        if (prazoConclusao == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "prazoConclusao é obrigatório");
        }
        Contrato contrato = buscarContratoOuLancar(contratoId);
        if (contrato.getDataConfirmacao() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato ainda não foi confirmado");
        }
        if (!prazoConclusao.isAfter(contrato.getDataConfirmacao())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "O prazo de conclusão deve ser posterior à data de confirmação");
        }

        contrato.setPrazoConclusao(prazoConclusao);
        Contrato salvo = contratoRepository.save(contrato);

        Empresa empresa = salvo.getProposta() != null ? salvo.getProposta().getEmpresa() : null;
        String mensagem = "Prazo do projeto atualizado para " + prazoConclusao + ".";
        notificarEmpresa(empresa, "PROJETO_PRAZO_ATUALIZADO", mensagem);
        notificarUsuario(salvo.getProfissionalResponsavel(), "PROJETO_PRAZO_ATUALIZADO", mensagem);
        notificarEquipe(salvo.getEquipe(), "PROJETO_PRAZO_ATUALIZADO", mensagem);

        return toResponse(salvo);
    }

    // ── Configuração de Elenco (Tópico 6) ────────────────────────────────────

    public ProjetoResponse ajustarResponsavelProjeto(Integer contratoId, Integer usuarioId) {
        if (usuarioId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "usuarioId é obrigatório");
        }
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarJanelaAjusteElenco(contrato);

        Usuario novoResponsavel = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));

        contrato.setProfissionalResponsavel(novoResponsavel);
        Contrato salvo = contratoRepository.save(contrato);

        notificarUsuario(novoResponsavel, "PROJETO_ELENCO_AJUSTADO",
            "Você foi designado como profissional responsável do projeto " + contrato.getId() + ".");
        return toResponse(salvo);
    }

    public ProjetoResponse adicionarMembroProjeto(Integer contratoId, Integer usuarioId) {
        if (usuarioId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "usuarioId é obrigatório");
        }
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarJanelaAjusteElenco(contrato);

        Usuario novoMembro = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));

        List<Usuario> equipe = contrato.getEquipe();
        if (equipe == null) {
            equipe = new ArrayList<>();
            contrato.setEquipe(equipe);
        }
        boolean jaExiste = equipe.stream().anyMatch(u -> usuarioId.equals(u.getId()));
        if (jaExiste) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O profissional já integra a equipe do projeto");
        }
        equipe.add(novoMembro);
        Contrato salvo = contratoRepository.save(contrato);

        notificarUsuario(novoMembro, "PROJETO_ELENCO_AJUSTADO",
            "Você foi adicionado à equipe do projeto " + contrato.getId() + ".");
        return toResponse(salvo);
    }

    public ProjetoResponse removerMembroProjeto(Integer contratoId, Integer usuarioId) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarJanelaAjusteElenco(contrato);

        List<Usuario> equipe = contrato.getEquipe();
        Usuario removido = equipe == null ? null : equipe.stream()
            .filter(u -> usuarioId.equals(u.getId()))
            .findFirst().orElse(null);
        if (removido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Profissional não integra a equipe do projeto");
        }
        equipe.remove(removido);
        Contrato salvo = contratoRepository.save(contrato);

        notificarUsuario(removido, "PROJETO_ELENCO_AJUSTADO",
            "Você foi removido da equipe do projeto " + contrato.getId() + ".");
        return toResponse(salvo);
    }

    public FinalizarElencoResponse finalizarElenco(Integer contratoId) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        if (contrato.getDataEncerramento() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "projeto-encerrado");
        }
        if (contrato.getDataConfirmacao() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato ainda não foi confirmado");
        }
        if (contrato.getElencoFinalizadoEm() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O elenco do projeto já foi finalizado");
        }
        if (contrato.getProfissionalResponsavel() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O projeto precisa ter um profissional responsável antes de finalizar o elenco");
        }
        if (contrato.getEquipe() == null || contrato.getEquipe().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "A equipe do projeto não pode estar vazia");
        }

        contrato.setElencoFinalizadoEm(LocalDateTime.now());
        Contrato salvo = contratoRepository.save(contrato);

        List<Planilha> planilhas = planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contratoId);
        List<PlanilhaBackupResponse> backupsExecutados = new ArrayList<>();
        for (Planilha p : planilhas) {
            BackupResultado r = planilhaBackupService.backuparInterno(p, contrato.getProfissionalResponsavel());
            backupsExecutados.add(r.response());
        }

        Empresa empresa = salvo.getProposta() != null ? salvo.getProposta().getEmpresa() : null;
        String msg = "Elenco do projeto " + salvo.getId() + " finalizado.";
        notificarEmpresa(empresa, "PROJETO_ELENCO_FINALIZADO", msg);
        notificarUsuario(salvo.getProfissionalResponsavel(), "PROJETO_ELENCO_FINALIZADO", msg);
        notificarEquipe(salvo.getEquipe(), "PROJETO_ELENCO_FINALIZADO", msg);

        return new FinalizarElencoResponse(toResponse(salvo), backupsExecutados);
    }

    public ProjetoResponse desbloquearFerramentas(Integer contratoId) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        if (contrato.getDataEncerramento() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "projeto-encerrado");
        }
        if (contrato.getElencoFinalizadoEm() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O elenco do projeto ainda não foi finalizado");
        }
        if (contrato.getDataLiberacaoFerramentas() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "As ferramentas do projeto já foram liberadas");
        }

        List<Planilha> planilhas = planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contratoId);
        List<String> pendentes = new ArrayList<>();
        for (Planilha p : planilhas) {
            if (!planilhaBackupService.ultimoBackupSucesso(p.getId())) {
                pendentes.add("[" + p.getId() + "] " + p.getNome());
            }
        }
        if (!pendentes.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Planilhas sem backup mais recente bem-sucedido: " + String.join(", ", pendentes));
        }

        for (Planilha p : planilhas) {
            p.setBloqueada(false);
        }
        planilhaRepository.saveAll(planilhas);
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        Contrato salvo = contratoRepository.save(contrato);

        Empresa empresa = salvo.getProposta() != null ? salvo.getProposta().getEmpresa() : null;
        String msg = planilhas.size() + " planilha(s) liberada(s) para o projeto " + salvo.getId() + ".";
        notificarEmpresa(empresa, "PROJETO_FERRAMENTAS_LIBERADAS", msg);
        notificarUsuario(salvo.getProfissionalResponsavel(), "PROJETO_FERRAMENTAS_LIBERADAS", msg);
        notificarEquipe(salvo.getEquipe(), "PROJETO_FERRAMENTAS_LIBERADAS", msg);

        return toResponse(salvo);
    }

    // ── Encerramento (Tópico 8) ──────────────────────────────────────────────

    public ProjetoResponse encerrar(Integer contratoId, Authentication auth) {
        if (!hasRole(auth, "ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Apenas o analista chefe (ADMIN) pode encerrar o projeto");
        }
        Contrato contrato = buscarContratoOuLancar(contratoId);
        if (contrato.getDataLiberacaoFerramentas() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Projeto ainda não está em execução");
        }
        if (contrato.getDataEncerramento() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Projeto já está encerrado");
        }
        Relatorio relatorio = relatorioService == null ? null
            : relatorioService.buscarRelatorioParaEncerramento(contratoId);
        if (relatorio == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "relatorio-nao-gerado");
        }
        if (relatorio.getApresentadoEm() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "relatorio-nao-apresentado");
        }

        contrato.setDataEncerramento(LocalDateTime.now());
        contrato.setStatus(StatusContrato.ENCERRADO);
        Contrato salvo = contratoRepository.save(contrato);

        Empresa empresa = salvo.getProposta() != null ? salvo.getProposta().getEmpresa() : null;
        String msg = "Projeto " + salvo.getId() + " encerrado.";
        notificarEmpresa(empresa, "PROJETO_ENCERRADO", msg);
        notificarUsuario(salvo.getProfissionalResponsavel(), "PROJETO_ENCERRADO", msg);
        notificarEquipe(salvo.getEquipe(), "PROJETO_ENCERRADO", msg);

        return toResponse(salvo);
    }

    private void validarJanelaAjusteElenco(Contrato contrato) {
        if (contrato.getDataConfirmacao() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O contrato ainda não foi confirmado");
        }
        if (contrato.getElencoFinalizadoEm() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O elenco do projeto já foi finalizado");
        }
    }

    // ── Listagens ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ProjetoResponse> listarMinhaEmpresa(Integer empresaIdLogado) {
        return contratoRepository
            .findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(empresaIdLogado)
            .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ProjetoResponse> listarMinhaEquipe(Integer usuarioIdLogado) {
        List<Contrato> comoResponsavel = contratoRepository
            .findByDataConfirmacaoIsNotNullAndProfissionalResponsavelIdOrderByDataConfirmacaoDesc(usuarioIdLogado);
        List<Contrato> comoEquipe = contratoRepository.findConfirmadosByEquipeUsuarioId(usuarioIdLogado);

        Map<Integer, Contrato> dedup = new LinkedHashMap<>();
        for (Contrato c : comoResponsavel) {
            dedup.put(c.getId(), c);
        }
        for (Contrato c : comoEquipe) {
            dedup.putIfAbsent(c.getId(), c);
        }
        List<Contrato> ordenado = new ArrayList<>(dedup.values());
        ordenado.sort((a, b) -> b.getDataConfirmacao().compareTo(a.getDataConfirmacao()));
        return ordenado.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ProjetoResponse> listarTodos(Integer empresaIdOpcional) {
        List<Contrato> contratos = empresaIdOpcional != null
            ? contratoRepository.findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(empresaIdOpcional)
            : contratoRepository.findByDataConfirmacaoIsNotNullOrderByDataConfirmacaoDesc();
        return contratos.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProjetoResponse buscarPorId(Integer contratoId) {
        Contrato contrato = contratoRepository.findById(contratoId)
            .filter(c -> c.getDataConfirmacao() != null)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Projeto não encontrado"));

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        validarAcessoBusca(contrato, auth);
        return toResponse(contrato);
    }

    // ── Autorização ──────────────────────────────────────────────────────────

    private void validarAcessoBusca(Contrato contrato, Authentication auth) {
        if (auth == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        }
        if (hasRole(auth, "ROLE_ADMIN")) {
            return;
        }
        if (hasRole(auth, "ROLE_EMPRESA")) {
            Empresa empresa = contrato.getProposta() != null ? contrato.getProposta().getEmpresa() : null;
            Integer empresaId = empresa != null ? empresa.getId() : null;
            Integer empresaLogada = ((EmpresaPrincipal) auth.getPrincipal()).getId();
            if (empresaId == null || !empresaId.equals(empresaLogada)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            return;
        }
        if (hasRole(auth, "ROLE_FUNCIONARIO")) {
            Integer usuarioId = ((UsuarioPrincipal) auth.getPrincipal()).getId();
            boolean ehResponsavel = contrato.getProfissionalResponsavel() != null
                && usuarioId.equals(contrato.getProfissionalResponsavel().getId());
            boolean ehEquipe = contrato.getEquipe() != null && contrato.getEquipe().stream()
                .anyMatch(u -> usuarioId.equals(u.getId()));
            if (!ehResponsavel && !ehEquipe) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
    }

    private boolean hasRole(Authentication auth, String role) {
        if (auth == null) return false;
        for (GrantedAuthority a : auth.getAuthorities()) {
            if (role.equals(a.getAuthority())) return true;
        }
        return false;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Contrato buscarContratoOuLancar(Integer contratoId) {
        return contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato não encontrado"));
    }

    private void notificarEmpresa(Empresa empresa, String tipo, String mensagem) {
        if (empresa == null) return;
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

    private void notificarEquipe(List<Usuario> equipe, String tipo, String mensagem) {
        if (equipe == null) return;
        for (Usuario u : equipe) {
            notificarUsuario(u, tipo, mensagem);
        }
    }

    ProjetoResponse toResponse(Contrato c) {
        Proposta proposta = c.getProposta();
        Empresa empresa = proposta != null ? proposta.getEmpresa() : null;

        PropostaResumoResponse propostaResumo = proposta != null
            ? new PropostaResumoResponse(proposta.getId(), proposta.getTitulo(), proposta.getArquivoNome())
            : null;
        EmpresaResumoResponse empresaResumo = empresa != null
            ? new EmpresaResumoResponse(empresa.getId(), empresa.getRazaoSocial(),
                empresa.getNomeFantasia(), empresa.getCnpj())
            : null;

        CadastroResumoResponse cadastroResumo = cadastroEmpresaRepository.findByContratoId(c.getId())
            .map(ce -> new CadastroResumoResponse(ce.getId(), ce.getStatus(), ce.getDataValidacao()))
            .orElse(null);

        MembroResumoResponse responsavel = toMembro(c.getProfissionalResponsavel());
        List<MembroResumoResponse> equipe = c.getEquipe() == null
            ? List.of()
            : c.getEquipe().stream().map(this::toMembro).toList();

        List<PlanilhaResumoResponse> planilhas = montarPlanilhasParaResposta(c);
        ReunioesResumoResultado reunioesResumo = montarReunioesParaResposta(c);
        RelatorioResumoResponse relatorio = montarRelatorioParaResposta(c);

        return new ProjetoResponse(
            c.getId(),
            c.getStatus(),
            c.getDataInicio(),
            c.getDataFim(),
            c.getDataConfirmacao(),
            c.getPrazoConclusao(),
            c.getElencoFinalizadoEm(),
            c.getDataLiberacaoFerramentas(),
            c.getValor(),
            c.getArquivoNome(),
            propostaResumo,
            empresaResumo,
            cadastroResumo,
            responsavel,
            equipe,
            planilhas,
            reunioesResumo.dataUltimaReuniao(),
            reunioesResumo.reunioes(),
            c.getDataEncerramento(),
            relatorio
        );
    }

    private RelatorioResumoResponse montarRelatorioParaResposta(Contrato c) {
        if (relatorioService == null) return null;
        return relatorioService.resumoParaProjeto(c.getId(),
            SecurityContextHolder.getContext().getAuthentication());
    }

    private ReunioesResumoResultado montarReunioesParaResposta(Contrato c) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return ReunioesResumoResultado.VAZIO;

        boolean isEmpresa = hasRole(auth, "ROLE_EMPRESA");
        boolean isFuncionario = hasRole(auth, "ROLE_FUNCIONARIO") || hasRole(auth, "ROLE_ADMIN");
        if (!isEmpresa && !isFuncionario) return ReunioesResumoResultado.VAZIO;

        if (isEmpresa && c.getDataLiberacaoFerramentas() == null) {
            return ReunioesResumoResultado.VAZIO;
        }

        List<Reuniao> reunioes = projetoReuniaoService.carregarReunioes(c.getId());
        if (reunioes.isEmpty()) return ReunioesResumoResultado.VAZIO;

        List<ReuniaoAcompanhamentoResumoResponse> resumos = reunioes.stream()
            .map(projetoReuniaoService::toResumo).toList();
        java.time.LocalDateTime dataUltima = projetoReuniaoService
            .calcularDataUltimaReuniao(resumos, reunioes);
        return new ReunioesResumoResultado(dataUltima, resumos);
    }

    private record ReunioesResumoResultado(
        java.time.LocalDateTime dataUltimaReuniao,
        List<ReuniaoAcompanhamentoResumoResponse> reunioes
    ) {
        static final ReunioesResumoResultado VAZIO = new ReunioesResumoResultado(null, List.of());
    }

    private List<PlanilhaResumoResponse> montarPlanilhasParaResposta(Contrato c) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return List.of();

        if (hasRole(auth, "ROLE_EMPRESA")) {
            if (c.getDataLiberacaoFerramentas() == null) {
                return List.of();
            }
            return planilhaService.listarInterno(c.getId());
        }
        if (hasRole(auth, "ROLE_ADMIN") || hasRole(auth, "ROLE_FUNCIONARIO")) {
            return planilhaService.listarInterno(c.getId());
        }
        return List.of();
    }

    private MembroResumoResponse toMembro(Usuario u) {
        if (u == null) return null;
        return new MembroResumoResponse(u.getId(), u.getNomeCompleto());
    }
}
