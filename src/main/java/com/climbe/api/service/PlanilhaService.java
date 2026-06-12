package com.climbe.api.service;

import com.climbe.api.dto.projeto.CriarPlanilhaRequest;
import com.climbe.api.dto.projeto.PlanilhaResumoResponse;
import com.climbe.api.model.Contrato;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.Planilha;
import com.climbe.api.model.PlanilhaBackup;
import com.climbe.api.model.Usuario;
import com.climbe.api.repository.ContratoRepository;
import com.climbe.api.repository.PlanilhaBackupRepository;
import com.climbe.api.repository.PlanilhaRepository;
import com.climbe.api.repository.UsuarioRepository;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.external.util.GoogleSheetsUrlParser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class PlanilhaService {

    private final PlanilhaRepository planilhaRepository;
    private final ContratoRepository contratoRepository;
    private final PlanilhaBackupRepository planilhaBackupRepository;
    private final UsuarioRepository usuarioRepository;

    public PlanilhaService(PlanilhaRepository planilhaRepository,
                           ContratoRepository contratoRepository,
                           PlanilhaBackupRepository planilhaBackupRepository,
                           UsuarioRepository usuarioRepository) {
        this.planilhaRepository = planilhaRepository;
        this.contratoRepository = contratoRepository;
        this.planilhaBackupRepository = planilhaBackupRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public PlanilhaResumoResponse criar(Integer contratoId, CriarPlanilhaRequest request, Authentication auth) {
        if (request == null || request.nome() == null || request.nome().isBlank()
            || request.urlGoogleSheets() == null || request.urlGoogleSheets().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Os campos 'nome' e 'urlGoogleSheets' são obrigatórios");
        }
        if (!GoogleSheetsUrlParser.isValida(request.urlGoogleSheets())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "URL do Google Sheets inválida");
        }

        Contrato contrato = contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato não encontrado"));
        if (contrato.getDataConfirmacao() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O projeto não está confirmado");
        }

        Planilha p = new Planilha();
        p.setContrato(contrato);
        p.setNome(request.nome());
        p.setUrlGoogleSheets(request.urlGoogleSheets());
        p.setBloqueada(true);
        p.setDataCriacao(LocalDateTime.now());
        p.setCriadoPor(resolverUsuarioAutenticado(auth));

        Planilha salvo = planilhaRepository.save(p);
        return toResumoResponse(salvo);
    }

    @Transactional(readOnly = true)
    public List<PlanilhaResumoResponse> listar(Integer contratoId, Authentication auth) {
        Contrato contrato = contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato não encontrado"));

        if (hasRole(auth, "ROLE_EMPRESA")) {
            Integer empresaIdLogado = ((EmpresaPrincipal) auth.getPrincipal()).getId();
            Empresa empresa = contrato.getProposta() != null ? contrato.getProposta().getEmpresa() : null;
            if (empresa == null || !empresaIdLogado.equals(empresa.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            if (contrato.getDataLiberacaoFerramentas() == null) {
                return List.of();
            }
            return planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contratoId)
                .stream().map(this::toResumoResponse).toList();
        }
        if (hasRole(auth, "ROLE_ADMIN")) {
            return planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contratoId)
                .stream().map(this::toResumoResponse).toList();
        }
        if (hasRole(auth, "ROLE_FUNCIONARIO")) {
            Integer usuarioId = ((UsuarioPrincipal) auth.getPrincipal()).getId();
            if (!ehResponsavelOuEquipe(contrato, usuarioId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
            }
            return planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contratoId)
                .stream().map(this::toResumoResponse).toList();
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
    }

    /** Listagem interna sem validação de role (usada pelo ProjetoService já autorizado). */
    @Transactional(readOnly = true)
    public List<PlanilhaResumoResponse> listarInterno(Integer contratoId) {
        return planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(contratoId)
            .stream().map(this::toResumoResponse).toList();
    }

    public void remover(Integer contratoId, Integer planilhaId) {
        Contrato contrato = contratoRepository.findById(contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato não encontrado"));
        Planilha planilha = planilhaRepository.findByIdAndContratoId(planilhaId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planilha não encontrada"));
        if (contrato.getDataLiberacaoFerramentas() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Ferramentas já liberadas; remoção bloqueada");
        }
        planilhaBackupRepository.deleteByPlanilhaId(planilhaId);
        planilhaRepository.delete(planilha);
    }

    public PlanilhaResumoResponse toResumoResponse(Planilha p) {
        Optional<PlanilhaBackup> ultimo = planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(p.getId());
        LocalDateTime ultimoBackupEm = ultimo.map(PlanilhaBackup::getDataBackup).orElse(null);
        String ultimoStatus = ultimo.map(PlanilhaBackup::getStatus).orElse(null);
        return new PlanilhaResumoResponse(
            p.getId(),
            p.getNome(),
            p.getUrlGoogleSheets(),
            p.getBloqueada(),
            p.getDataCriacao(),
            ultimoBackupEm,
            ultimoStatus
        );
    }

    private Usuario resolverUsuarioAutenticado(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioPrincipal up)) {
            return null;
        }
        return usuarioRepository.findById(up.getId()).orElse(null);
    }

    private boolean ehResponsavelOuEquipe(Contrato contrato, Integer usuarioId) {
        boolean ehResponsavel = contrato.getProfissionalResponsavel() != null
            && usuarioId.equals(contrato.getProfissionalResponsavel().getId());
        boolean ehEquipe = contrato.getEquipe() != null && contrato.getEquipe().stream()
            .anyMatch(u -> usuarioId.equals(u.getId()));
        return ehResponsavel || ehEquipe;
    }

    private boolean hasRole(Authentication auth, String role) {
        if (auth == null) return false;
        for (GrantedAuthority a : auth.getAuthorities()) {
            if (role.equals(a.getAuthority())) return true;
        }
        return false;
    }
}
