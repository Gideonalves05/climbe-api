package com.climbe.api.service;

import com.climbe.api.dto.projeto.AgendarReuniaoProjetoRequest;
import com.climbe.api.dto.projeto.AtualizarReuniaoProjetoRequest;
import com.climbe.api.dto.projeto.ReuniaoAcompanhamentoResponse;
import com.climbe.api.dto.projeto.ReuniaoAcompanhamentoResumoResponse;
import com.climbe.api.model.Contrato;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.Notificacao;
import com.climbe.api.model.Proposta;
import com.climbe.api.model.Reuniao;
import com.climbe.api.model.Usuario;
import com.climbe.api.repository.ContratoRepository;
import com.climbe.api.repository.NotificacaoRepository;
import com.climbe.api.repository.ReuniaoRepository;
import com.climbe.api.repository.UsuarioRepository;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional
public class ProjetoReuniaoService {

    private static final Set<String> STATUS_VALIDOS = Set.of("AGENDADA", "REALIZADA", "CANCELADA");
    private static final DateTimeFormatter MENSAGEM_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ReuniaoRepository reuniaoRepository;
    private final ContratoRepository contratoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoRepository notificacaoRepository;

    public ProjetoReuniaoService(ReuniaoRepository reuniaoRepository,
                                 ContratoRepository contratoRepository,
                                 UsuarioRepository usuarioRepository,
                                 NotificacaoRepository notificacaoRepository) {
        this.reuniaoRepository = reuniaoRepository;
        this.contratoRepository = contratoRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoRepository = notificacaoRepository;
    }

    // ── Operações ─────────────────────────────────────────────────────────────

    public ReuniaoAcompanhamentoResponse agendar(Integer contratoId,
                                                 AgendarReuniaoProjetoRequest req,
                                                 Authentication auth) {
        Contrato contrato = buscarContratoEmExecucao(contratoId);
        validarOwnershipMutacao(contrato, auth);

        LocalDate data = req != null ? req.data() : null;
        if (data == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "data é obrigatório");
        }
        LocalTime hora = req.hora();
        validarDataFutura(data, hora);

        List<Usuario> participantes = resolverParticipantes(req.participantesIds());

        Reuniao reuniao = new Reuniao();
        reuniao.setContrato(contrato);
        reuniao.setEmpresa(contrato.getProposta() != null ? contrato.getProposta().getEmpresa() : null);
        reuniao.setTitulo(req.titulo());
        reuniao.setData(data);
        reuniao.setHora(hora);
        reuniao.setPresencial(req.presencial());
        reuniao.setLocal(req.local());
        reuniao.setPauta(req.pauta());
        reuniao.setStatus("AGENDADA");
        reuniao.setParticipantes(participantes);

        Reuniao salva = reuniaoRepository.save(reuniao);
        notificarReuniaoAgendada(salva);
        return toResponse(salva);
    }

    @Transactional(readOnly = true)
    public List<ReuniaoAcompanhamentoResponse> listar(Integer contratoId, Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarOwnershipLeitura(contrato, auth);

        if (hasRole(auth, "ROLE_EMPRESA") && contrato.getDataLiberacaoFerramentas() == null) {
            return List.of();
        }

        return reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(contratoId)
            .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ReuniaoAcompanhamentoResponse buscar(Integer contratoId, Integer reuniaoId, Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarOwnershipLeitura(contrato, auth);
        Reuniao reuniao = reuniaoRepository.findByIdAndContratoId(reuniaoId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Reunião não encontrada para este projeto"));
        return toResponse(reuniao);
    }

    public ReuniaoAcompanhamentoResponse atualizar(Integer contratoId,
                                                   Integer reuniaoId,
                                                   AtualizarReuniaoProjetoRequest req,
                                                   Authentication auth) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarNaoEncerrado(contrato);
        validarOwnershipMutacao(contrato, auth);
        Reuniao reuniao = reuniaoRepository.findByIdAndContratoId(reuniaoId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Reunião não encontrada para este projeto"));
        if (!"AGENDADA".equals(reuniao.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Apenas reuniões com status AGENDADA podem ser editadas");
        }

        boolean mudou = false;
        if (req != null) {
            if (req.titulo() != null && !Objects.equals(req.titulo(), reuniao.getTitulo())) {
                reuniao.setTitulo(req.titulo());
                mudou = true;
            }
            LocalDate novaData = req.data();
            LocalTime novaHora = req.hora();
            if (novaData != null && !novaData.equals(reuniao.getData())) {
                reuniao.setData(novaData);
                mudou = true;
            }
            if (novaHora != null && !novaHora.equals(reuniao.getHora())) {
                reuniao.setHora(novaHora);
                mudou = true;
            }
            if (req.data() != null || req.hora() != null) {
                validarDataFutura(reuniao.getData(), reuniao.getHora());
            }
            if (req.presencial() != null && !req.presencial().equals(reuniao.getPresencial())) {
                reuniao.setPresencial(req.presencial());
                mudou = true;
            }
            if (req.local() != null && !Objects.equals(req.local(), reuniao.getLocal())) {
                reuniao.setLocal(req.local());
                mudou = true;
            }
            if (req.pauta() != null && !Objects.equals(req.pauta(), reuniao.getPauta())) {
                reuniao.setPauta(req.pauta());
                mudou = true;
            }
            if (req.participantesIds() != null) {
                List<Usuario> novos = resolverParticipantes(req.participantesIds());
                if (!mesmaListaDeIds(reuniao.getParticipantes(), novos)) {
                    reuniao.setParticipantes(novos);
                    mudou = true;
                }
            }
        }

        Reuniao salva = reuniaoRepository.save(reuniao);
        if (mudou) {
            notificarReuniaoAtualizada(salva);
        }
        return toResponse(salva);
    }

    public ReuniaoAcompanhamentoResponse atualizarStatus(Integer contratoId,
                                                         Integer reuniaoId,
                                                         String novoStatus,
                                                         Authentication auth) {
        if (novoStatus == null || !STATUS_VALIDOS.contains(novoStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Status inválido. Use AGENDADA, REALIZADA ou CANCELADA");
        }
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarNaoEncerrado(contrato);
        validarOwnershipMutacao(contrato, auth);
        Reuniao reuniao = reuniaoRepository.findByIdAndContratoId(reuniaoId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Reunião não encontrada para este projeto"));

        String atual = reuniao.getStatus();
        if (novoStatus.equals(atual)) {
            return toResponse(reuniao);
        }
        if (!"AGENDADA".equals(atual)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Transição inválida: reunião em " + atual + " não pode mudar para " + novoStatus);
        }
        reuniao.setStatus(novoStatus);
        Reuniao salva = reuniaoRepository.save(reuniao);

        if ("REALIZADA".equals(novoStatus)) {
            notificarReuniaoRealizada(salva);
        } else if ("CANCELADA".equals(novoStatus)) {
            notificarReuniaoCancelada(salva);
        }
        return toResponse(salva);
    }

    public void remover(Integer contratoId, Integer reuniaoId, Authentication auth) {
        if (!hasRole(auth, "ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas ADMIN pode remover reuniões");
        }
        Contrato contrato = buscarContratoOuLancar(contratoId);
        validarNaoEncerrado(contrato);
        Reuniao reuniao = reuniaoRepository.findByIdAndContratoId(reuniaoId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Reunião não encontrada para este projeto"));
        if (!"AGENDADA".equals(reuniao.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Apenas reuniões AGENDADA podem ser removidas. Para cancelar reuniões já realizadas/canceladas use o histórico.");
        }
        reuniaoRepository.delete(reuniao);
        notificarReuniaoCancelada(reuniao);
    }

    // ── Helpers para ProjetoService.toResponse(...) ───────────────────────────

    @Transactional(readOnly = true)
    public List<ReuniaoAcompanhamentoResumoResponse> listarResumoInterno(Integer contratoId) {
        return reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(contratoId)
            .stream().map(this::toResumo).toList();
    }

    public LocalDateTime calcularDataUltimaReuniao(List<ReuniaoAcompanhamentoResumoResponse> resumos,
                                                   List<Reuniao> reunioesCompletas) {
        // Caller passa as reuniões já carregadas para evitar query duplicada
        LocalDateTime max = null;
        for (Reuniao r : reunioesCompletas) {
            if (!"AGENDADA".equals(r.getStatus()) && !"REALIZADA".equals(r.getStatus())) continue;
            LocalDateTime dt = combinarDataHora(r.getData(), r.getHora());
            if (dt != null && (max == null || dt.isAfter(max))) {
                max = dt;
            }
        }
        return max;
    }

    @Transactional(readOnly = true)
    public List<Reuniao> carregarReunioes(Integer contratoId) {
        return reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(contratoId);
    }

    // ── Autorização ───────────────────────────────────────────────────────────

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

    private void validarOwnershipLeitura(Contrato contrato, Authentication auth) {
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

    // ── Validações ────────────────────────────────────────────────────────────

    private Contrato buscarContratoEmExecucao(Integer contratoId) {
        Contrato contrato = buscarContratoOuLancar(contratoId);
        if (contrato.getDataLiberacaoFerramentas() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Projeto ainda não está em execução (ferramentas não liberadas)");
        }
        if (contrato.getDataEncerramento() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "projeto-encerrado");
        }
        return contrato;
    }

    private Contrato buscarContratoOuLancar(Integer contratoId) {
        return contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Projeto não encontrado"));
    }

    private void validarNaoEncerrado(Contrato contrato) {
        if (contrato.getDataEncerramento() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "projeto-encerrado");
        }
    }

    private void validarDataFutura(LocalDate data, LocalTime hora) {
        LocalDateTime dt = combinarDataHora(data, hora);
        LocalDateTime tolerancia = LocalDateTime.now().minusMinutes(1);
        if (dt == null || !dt.isAfter(tolerancia)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "A reunião deve estar agendada para o futuro");
        }
    }

    private LocalDateTime combinarDataHora(LocalDate data, LocalTime hora) {
        if (data == null) return null;
        return data.atTime(hora != null ? hora : LocalTime.MIDNIGHT);
    }

    private List<Usuario> resolverParticipantes(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return new ArrayList<>();
        List<Usuario> achados = usuarioRepository.findAllById(ids);
        if (achados.size() != ids.size()) {
            Set<Integer> achadosIds = new HashSet<>();
            for (Usuario u : achados) achadosIds.add(u.getId());
            List<Integer> faltantes = new ArrayList<>();
            for (Integer id : ids) if (!achadosIds.contains(id)) faltantes.add(id);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Usuário(s) não encontrado(s): " + faltantes);
        }
        return new ArrayList<>(achados);
    }

    private boolean mesmaListaDeIds(List<Usuario> a, List<Usuario> b) {
        Set<Integer> sa = new HashSet<>();
        if (a != null) for (Usuario u : a) sa.add(u.getId());
        Set<Integer> sb = new HashSet<>();
        if (b != null) for (Usuario u : b) sb.add(u.getId());
        return sa.equals(sb);
    }

    // ── Notificações ──────────────────────────────────────────────────────────

    private void notificarReuniaoAgendada(Reuniao r) {
        String msg = "Reunião agendada: " + tituloOuPadrao(r) + " em " + formatarDataHora(r) + ".";
        notificarPartesEnvolvidas(r, "PROJETO_REUNIAO_AGENDADA", msg, true);
    }

    private void notificarReuniaoAtualizada(Reuniao r) {
        String msg = "Reunião atualizada: " + tituloOuPadrao(r) + " em " + formatarDataHora(r) + ".";
        notificarPartesEnvolvidas(r, "PROJETO_REUNIAO_ATUALIZADA", msg, true);
    }

    private void notificarReuniaoRealizada(Reuniao r) {
        String msg = "Reunião realizada: " + tituloOuPadrao(r) + " em " + formatarDataHora(r) + ".";
        notificarPartesEnvolvidas(r, "PROJETO_REUNIAO_REALIZADA", msg, false);
    }

    private void notificarReuniaoCancelada(Reuniao r) {
        String msg = "Reunião cancelada: " + tituloOuPadrao(r) + " em " + formatarDataHora(r) + ".";
        notificarPartesEnvolvidas(r, "PROJETO_REUNIAO_CANCELADA", msg, true);
    }

    private void notificarPartesEnvolvidas(Reuniao r, String tipo, String mensagem, boolean incluirParticipantes) {
        Contrato c = r.getContrato();
        if (c == null) return;
        Empresa empresa = c.getProposta() != null ? c.getProposta().getEmpresa() : null;
        notificarEmpresa(empresa, tipo, mensagem);

        Map<Integer, Usuario> alvos = new LinkedHashMap<>();
        if (c.getProfissionalResponsavel() != null) {
            alvos.put(c.getProfissionalResponsavel().getId(), c.getProfissionalResponsavel());
        }
        if (c.getEquipe() != null) {
            for (Usuario u : c.getEquipe()) {
                alvos.putIfAbsent(u.getId(), u);
            }
        }
        if (incluirParticipantes && r.getParticipantes() != null) {
            for (Usuario u : r.getParticipantes()) {
                alvos.putIfAbsent(u.getId(), u);
            }
        }
        for (Usuario u : alvos.values()) {
            notificarUsuario(u, tipo, mensagem);
        }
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

    private String tituloOuPadrao(Reuniao r) {
        return (r.getTitulo() != null && !r.getTitulo().isBlank()) ? r.getTitulo() : "(sem título)";
    }

    private String formatarDataHora(Reuniao r) {
        LocalDateTime dt = combinarDataHora(r.getData(), r.getHora());
        return dt != null ? MENSAGEM_FMT.format(dt) : "(sem data)";
    }

    // ── Mapeamento ────────────────────────────────────────────────────────────

    public ReuniaoAcompanhamentoResponse toResponse(Reuniao r) {
        Contrato c = r.getContrato();
        Proposta proposta = c != null ? c.getProposta() : null;
        Empresa empresa = proposta != null ? proposta.getEmpresa() : null;
        List<ReuniaoAcompanhamentoResponse.ParticipanteInfo> participantes = r.getParticipantes() == null
            ? List.of()
            : r.getParticipantes().stream()
                .map(u -> new ReuniaoAcompanhamentoResponse.ParticipanteInfo(u.getId(), u.getNomeCompleto()))
                .toList();
        return new ReuniaoAcompanhamentoResponse(
            r.getId(),
            c != null ? c.getId() : null,
            empresa != null ? empresa.getId() : null,
            empresa != null ? empresa.getNomeFantasia() : null,
            r.getTitulo(),
            r.getData(),
            r.getHora(),
            r.getPresencial(),
            r.getLocal(),
            r.getPauta(),
            r.getStatus(),
            participantes
        );
    }

    public ReuniaoAcompanhamentoResumoResponse toResumo(Reuniao r) {
        return new ReuniaoAcompanhamentoResumoResponse(
            r.getId(),
            r.getTitulo(),
            r.getData(),
            r.getHora(),
            r.getStatus()
        );
    }

}
