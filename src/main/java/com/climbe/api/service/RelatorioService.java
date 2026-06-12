package com.climbe.api.service;

import com.climbe.api.dto.projeto.GerarRelatorioRequest;
import com.climbe.api.dto.projeto.RelatorioResponse;
import com.climbe.api.dto.projeto.RelatorioResumoResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.ContratoRepository;
import com.climbe.api.repository.NotificacaoRepository;
import com.climbe.api.repository.PlanilhaBackupRepository;
import com.climbe.api.repository.PlanilhaRepository;
import com.climbe.api.repository.RelatorioRepository;
import com.climbe.api.repository.ReuniaoRepository;
import com.climbe.api.repository.UsuarioRepository;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.relatorio.PdfRelatorioGenerator;
import com.climbe.api.service.relatorio.RelatorioContexto;
import com.climbe.api.service.relatorio.RelatorioStorage;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class RelatorioService {

    private final RelatorioRepository relatorioRepository;
    private final ContratoRepository contratoRepository;
    private final PlanilhaRepository planilhaRepository;
    private final PlanilhaBackupRepository planilhaBackupRepository;
    private final ReuniaoRepository reuniaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PdfRelatorioGenerator pdfGenerator;
    private final RelatorioStorage storage;
    private final NotificacaoRepository notificacaoRepository;

    public RelatorioService(RelatorioRepository relatorioRepository,
                            ContratoRepository contratoRepository,
                            PlanilhaRepository planilhaRepository,
                            PlanilhaBackupRepository planilhaBackupRepository,
                            ReuniaoRepository reuniaoRepository,
                            UsuarioRepository usuarioRepository,
                            PdfRelatorioGenerator pdfGenerator,
                            RelatorioStorage storage,
                            NotificacaoRepository notificacaoRepository) {
        this.relatorioRepository = relatorioRepository;
        this.contratoRepository = contratoRepository;
        this.planilhaRepository = planilhaRepository;
        this.planilhaBackupRepository = planilhaBackupRepository;
        this.reuniaoRepository = reuniaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.pdfGenerator = pdfGenerator;
        this.storage = storage;
        this.notificacaoRepository = notificacaoRepository;
    }

    public static record GeracaoResultado(RelatorioResponse response, boolean primeiraGeracao) {}

    // ── gerar / regerar ───────────────────────────────────────────────────────

    public GeracaoResultado gerar(Integer contratoId, GerarRelatorioRequest req, Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        if (contrato.getDataLiberacaoFerramentas() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Projeto ainda não está em execução (ferramentas não liberadas)");
        }
        if (contrato.getDataEncerramento() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Projeto encerrado: relatório não pode ser regenerado");
        }
        validarOwnershipMutacao(contrato, auth);

        Optional<Relatorio> existente = relatorioRepository.findByContratoId(contratoId);
        int novaVersao = existente.map(r -> r.getVersao() == null ? 1 : r.getVersao() + 1).orElse(1);

        String analise = req != null ? req.analiseConsolidada() : null;
        if (analise == null && existente.isPresent()) {
            analise = existente.get().getAnaliseConsolidada();
        }

        RelatorioContexto ctx = montarContexto(contrato, novaVersao, analise, auth);
        byte[] pdfBytes;
        try {
            pdfBytes = pdfGenerator.gerar(ctx);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "falha-na-geracao-do-pdf");
        }
        String urlPdf;
        try {
            urlPdf = storage.salvar(contratoId, novaVersao, pdfBytes);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "falha-na-geracao-do-pdf");
        }

        boolean primeiraGeracao = existente.isEmpty();
        Relatorio relatorio = existente.orElseGet(Relatorio::new);
        relatorio.setContrato(contrato);
        relatorio.setVersao(novaVersao);
        relatorio.setTituloProjeto(contrato.getProposta() != null ? contrato.getProposta().getTitulo() : null);
        relatorio.setAnaliseConsolidada(analise);
        relatorio.setUrlPdf(urlPdf);
        if (relatorio.getDataCriacao() == null) {
            relatorio.setDataCriacao(LocalDateTime.now());
        } else {
            relatorio.setDataCriacao(LocalDateTime.now());
        }
        Usuario autenticado = usuarioAutenticado(auth);
        if (autenticado != null) relatorio.setCriadoPor(autenticado);
        Relatorio salvo = relatorioRepository.save(relatorio);

        if (primeiraGeracao) {
            notificarEquipe(contrato, "PROJETO_RELATORIO_GERADO",
                "Relatório do projeto " + contrato.getId() + " foi gerado (versão " + novaVersao + ").");
        } else {
            notificarEquipe(contrato, "PROJETO_RELATORIO_GERADO",
                "Relatório do projeto " + contrato.getId() + " foi regenerado (versão " + novaVersao + ").");
        }

        return new GeracaoResultado(toResponse(salvo, contrato, ctx), primeiraGeracao);
    }

    @Transactional(readOnly = true)
    public RelatorioResponse obter(Integer contratoId, Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        Relatorio relatorio = relatorioRepository.findByContratoId(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Relatório não gerado para este projeto"));
        validarOwnershipLeitura(contrato, relatorio, auth);
        RelatorioContexto ctx = montarContexto(contrato, relatorio.getVersao(),
            relatorio.getAnaliseConsolidada(), auth);
        return toResponse(relatorio, contrato, ctx);
    }

    public static record PdfResultado(Resource resource, String filename) {}

    @Transactional(readOnly = true)
    public PdfResultado obterPdf(Integer contratoId, Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        Relatorio relatorio = relatorioRepository.findByContratoId(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Relatório não gerado para este projeto"));
        validarOwnershipLeitura(contrato, relatorio, auth);
        try {
            Resource res = storage.carregar(relatorio.getUrlPdf());
            String filename = "relatorio-projeto-" + contratoId + "-v" + relatorio.getVersao() + ".pdf";
            return new PdfResultado(res, filename);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Arquivo do PDF não encontrado: " + e.getMessage());
        }
    }

    public RelatorioResponse apresentar(Integer contratoId, Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        Relatorio relatorio = relatorioRepository.findByContratoId(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Relatório não gerado para este projeto"));
        validarOwnershipMutacao(contrato, auth);
        if (relatorio.getApresentadoEm() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Relatório já foi apresentado");
        }
        String analise = relatorio.getAnaliseConsolidada();
        if (analise == null || analise.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "analise-consolidada-obrigatoria");
        }
        relatorio.setApresentadoEm(LocalDateTime.now());
        Relatorio salvo = relatorioRepository.save(relatorio);
        notificarTodos(contrato, "PROJETO_RELATORIO_APRESENTADO",
            "Relatório do projeto " + contrato.getId() + " foi apresentado.");
        RelatorioContexto ctx = montarContexto(contrato, salvo.getVersao(),
            salvo.getAnaliseConsolidada(), auth);
        return toResponse(salvo, contrato, ctx);
    }

    @Transactional(readOnly = true)
    public Relatorio buscarRelatorioParaEncerramento(Integer contratoId) {
        return relatorioRepository.findByContratoId(contratoId).orElse(null);
    }

    // ── resumo para ProjetoResponse ───────────────────────────────────────────

    @Transactional(readOnly = true)
    public RelatorioResumoResponse resumoParaProjeto(Integer contratoId, Authentication auth) {
        Optional<Relatorio> opt = relatorioRepository.findByContratoId(contratoId);
        if (opt.isEmpty()) return null;
        Relatorio r = opt.get();
        if (auth != null && hasRole(auth, "ROLE_EMPRESA") && r.getApresentadoEm() == null) {
            return null;
        }
        return new RelatorioResumoResponse(
            r.getId(), r.getVersao(), r.getDataCriacao(), r.getApresentadoEm(),
            "/projetos/" + contratoId + "/relatorio/pdf"
        );
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private RelatorioContexto montarContexto(Contrato contrato, int versao, String analise, Authentication auth) {
        Empresa empresa = contrato.getProposta() != null ? contrato.getProposta().getEmpresa() : null;
        RelatorioContexto.Identificacao ident = empresa != null
            ? new RelatorioContexto.Identificacao(
                empresa.getCnpj(), empresa.getRazaoSocial(), empresa.getNomeFantasia(),
                empresa.getRepresentanteNome(),
                montarContatos(empresa))
            : null;

        Usuario respUsr = contrato.getProfissionalResponsavel();
        List<String> membros = contrato.getEquipe() == null ? List.of()
            : contrato.getEquipe().stream().map(Usuario::getNomeCompleto).toList();
        RelatorioContexto.Equipe equipe = new RelatorioContexto.Equipe(
            respUsr != null ? respUsr.getNomeCompleto() : null, membros);

        RelatorioContexto.Marcos marcos = new RelatorioContexto.Marcos(
            contrato.getDataConfirmacao(), contrato.getPrazoConclusao(),
            contrato.getElencoFinalizadoEm(), contrato.getDataLiberacaoFerramentas(),
            contrato.getDataEncerramento());

        List<Reuniao> reunioes = reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(contrato.getId());
        List<RelatorioContexto.Reuniao> reunioesRelatorio = new ArrayList<>();
        for (Reuniao r : reunioes) {
            if (!"REALIZADA".equals(r.getStatus())) continue;
            reunioesRelatorio.add(new RelatorioContexto.Reuniao(
                r.getData(), r.getHora(), r.getTitulo(), r.getStatus()));
        }

        List<Planilha> planilhas = planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contrato.getId());
        List<RelatorioContexto.Planilha> planilhasRelatorio = new ArrayList<>();
        for (Planilha p : planilhas) {
            Optional<PlanilhaBackup> ultimo = planilhaBackupRepository
                .findFirstByPlanilhaIdOrderByDataBackupDesc(p.getId());
            planilhasRelatorio.add(new RelatorioContexto.Planilha(
                p.getNome(), p.getUrlGoogleSheets(),
                ultimo.map(PlanilhaBackup::getDataBackup).orElse(null),
                ultimo.map(PlanilhaBackup::getStatus).orElse(null)));
        }

        Usuario autenticado = usuarioAutenticado(auth);
        String criadoPorNome = autenticado != null ? autenticado.getNomeCompleto() : null;

        String titulo = contrato.getProposta() != null ? contrato.getProposta().getTitulo() : null;

        return new RelatorioContexto(
            contrato.getId(), versao, titulo, analise, criadoPorNome,
            LocalDateTime.now(), ident, equipe, marcos, reunioesRelatorio, planilhasRelatorio);
    }

    private String montarContatos(Empresa empresa) {
        StringBuilder sb = new StringBuilder();
        if (empresa.getEmail() != null) sb.append(empresa.getEmail());
        if (empresa.getTelefone() != null) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(empresa.getTelefone());
        }
        if (empresa.getRepresentanteContato() != null) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(empresa.getRepresentanteContato());
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private RelatorioResponse toResponse(Relatorio r, Contrato c, RelatorioContexto ctx) {
        List<RelatorioResponse.ReuniaoResumida> reunioes = ctx.reunioes().stream()
            .map(x -> new RelatorioResponse.ReuniaoResumida(x.data(), x.hora(), x.titulo(), x.status()))
            .toList();
        List<RelatorioResponse.PlanilhaResumida> planilhas = ctx.planilhas().stream()
            .map(x -> new RelatorioResponse.PlanilhaResumida(
                x.nome(), x.urlGoogleSheets(), x.ultimoBackupEm(), x.ultimoBackupStatus()))
            .toList();
        RelatorioResponse.IdentificacaoSecao ident = ctx.identificacao() != null
            ? new RelatorioResponse.IdentificacaoSecao(
                ctx.identificacao().cnpj(), ctx.identificacao().razaoSocial(),
                ctx.identificacao().fantasia(), ctx.identificacao().representante(),
                ctx.identificacao().contatos())
            : null;
        RelatorioResponse.EquipeSecao equipe = ctx.equipe() != null
            ? new RelatorioResponse.EquipeSecao(ctx.equipe().responsavelNome(), ctx.equipe().membros())
            : null;
        RelatorioResponse.MarcosSecao marcos = ctx.marcos() != null
            ? new RelatorioResponse.MarcosSecao(
                ctx.marcos().dataConfirmacao(), ctx.marcos().prazoConclusao(),
                ctx.marcos().elencoFinalizadoEm(), ctx.marcos().dataLiberacaoFerramentas(),
                ctx.marcos().dataEncerramento())
            : null;
        return new RelatorioResponse(
            r.getId(), c.getId(), r.getVersao(), r.getDataCriacao(), r.getApresentadoEm(),
            "/projetos/" + c.getId() + "/relatorio/pdf",
            r.getAnaliseConsolidada(),
            r.getCriadoPor() != null ? r.getCriadoPor().getNomeCompleto() : null,
            ident, equipe, marcos, reunioes, planilhas
        );
    }

    // ── notificações ──────────────────────────────────────────────────────────

    private void notificarEquipe(Contrato c, String tipo, String mensagem) {
        if (c.getProfissionalResponsavel() != null) {
            notificarUsuario(c.getProfissionalResponsavel(), tipo, mensagem);
        }
        if (c.getEquipe() != null) {
            Integer respId = c.getProfissionalResponsavel() != null
                ? c.getProfissionalResponsavel().getId() : null;
            for (Usuario u : c.getEquipe()) {
                if (respId != null && respId.equals(u.getId())) continue;
                notificarUsuario(u, tipo, mensagem);
            }
        }
    }

    private void notificarTodos(Contrato c, String tipo, String mensagem) {
        Empresa empresa = c.getProposta() != null ? c.getProposta().getEmpresa() : null;
        notificarEmpresa(empresa, tipo, mensagem);
        notificarEquipe(c, tipo, mensagem);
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

    private void notificarUsuario(Usuario u, String tipo, String mensagem) {
        if (u == null) return;
        try {
            Notificacao n = new Notificacao();
            n.setUsuario(u);
            n.setMensagem(mensagem);
            n.setDataEnvio(LocalDate.now());
            n.setTipo(tipo);
            notificacaoRepository.save(n);
        } catch (Exception ignored) {
        }
    }

    // ── autorização ───────────────────────────────────────────────────────────

    private Contrato buscarContratoOuLancar(Integer contratoId) {
        return contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Projeto não encontrado"));
    }

    private void validarOwnershipMutacao(Contrato contrato, Authentication auth) {
        if (auth == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        }
        if (hasRole(auth, "ROLE_ADMIN")) return;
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

    private void validarOwnershipLeitura(Contrato contrato, Relatorio relatorio, Authentication auth) {
        if (auth == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        }
        if (hasRole(auth, "ROLE_ADMIN")) return;
        if (hasRole(auth, "ROLE_EMPRESA")) {
            Empresa empresa = contrato.getProposta() != null ? contrato.getProposta().getEmpresa() : null;
            Integer empresaId = empresa != null ? empresa.getId() : null;
            Integer empresaLogada = ((EmpresaPrincipal) auth.getPrincipal()).getId();
            if (empresaId == null || !empresaId.equals(empresaLogada)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            if (relatorio.getApresentadoEm() == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Relatório ainda não foi apresentado para o cliente");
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

    private Usuario usuarioAutenticado(Authentication auth) {
        if (auth == null) return null;
        Object principal = auth.getPrincipal();
        if (principal instanceof UsuarioPrincipal up) {
            return usuarioRepository.findById(up.getId()).orElse(null);
        }
        return null;
    }
}
