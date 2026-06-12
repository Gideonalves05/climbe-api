package com.climbe.api.service;

import com.climbe.api.dto.projeto.PlanilhaBackupResponse;
import com.climbe.api.model.Planilha;
import com.climbe.api.model.PlanilhaBackup;
import com.climbe.api.model.Usuario;
import com.climbe.api.repository.PlanilhaBackupRepository;
import com.climbe.api.repository.PlanilhaRepository;
import com.climbe.api.repository.UsuarioRepository;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.external.GoogleSheetsClient;
import com.climbe.api.service.external.GoogleSheetsClient.CopiaResultado;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@Transactional
public class PlanilhaBackupService {

    public static final String STATUS_SUCESSO = "SUCESSO";
    public static final String STATUS_FALHA = "FALHA";

    private static final DateTimeFormatter SUFIXO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int LIMITE_MSG_ERRO = 2000;

    private final GoogleSheetsClient googleSheetsClient;
    private final PlanilhaBackupRepository planilhaBackupRepository;
    private final PlanilhaRepository planilhaRepository;
    private final UsuarioRepository usuarioRepository;

    public PlanilhaBackupService(GoogleSheetsClient googleSheetsClient,
                                 PlanilhaBackupRepository planilhaBackupRepository,
                                 PlanilhaRepository planilhaRepository,
                                 UsuarioRepository usuarioRepository) {
        this.googleSheetsClient = googleSheetsClient;
        this.planilhaBackupRepository = planilhaBackupRepository;
        this.planilhaRepository = planilhaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public record BackupResultado(PlanilhaBackupResponse response, boolean sucesso) {}

    public BackupResultado backupar(Integer contratoId, Integer planilhaId, Authentication auth) {
        Planilha planilha = planilhaRepository.findByIdAndContratoId(planilhaId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planilha não encontrada"));
        return backuparInterno(planilha, resolverUsuarioAutenticado(auth));
    }

    /** Versão interna usada por ProjetoService.finalizarElenco, sem validação extra de role. */
    public BackupResultado backuparInterno(Planilha planilha, Usuario autenticado) {
        String nomeCopia = planilha.getNome() + " [BACKUP " + SUFIXO.format(LocalDateTime.now()) + "]";
        CopiaResultado resultado = googleSheetsClient.copiar(planilha.getUrlGoogleSheets(), nomeCopia);

        PlanilhaBackup pb = new PlanilhaBackup();
        pb.setPlanilha(planilha);
        pb.setNomeCopia(nomeCopia);
        pb.setDataBackup(LocalDateTime.now());
        pb.setCriadoPor(autenticado);

        if (resultado.sucesso()) {
            pb.setStatus(STATUS_SUCESSO);
            pb.setGoogleFileId(resultado.googleFileId());
            pb.setUrlCopia(resultado.urlCopia());
        } else {
            pb.setStatus(STATUS_FALHA);
            pb.setMensagemErro(truncar(resultado.mensagemErro()));
        }

        PlanilhaBackup salvo = planilhaBackupRepository.save(pb);
        return new BackupResultado(toResponse(salvo), resultado.sucesso());
    }

    @Transactional(readOnly = true)
    public List<PlanilhaBackupResponse> listarBackups(Integer contratoId, Integer planilhaId) {
        planilhaRepository.findByIdAndContratoId(planilhaId, contratoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planilha não encontrada"));
        return planilhaBackupRepository.findByPlanilhaIdOrderByDataBackupDesc(planilhaId)
            .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public boolean ultimoBackupSucesso(Integer planilhaId) {
        return planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(planilhaId)
            .map(pb -> STATUS_SUCESSO.equals(pb.getStatus()))
            .orElse(false);
    }

    public PlanilhaBackupResponse toResponse(PlanilhaBackup pb) {
        return new PlanilhaBackupResponse(
            pb.getId(),
            pb.getUrlCopia(),
            pb.getNomeCopia(),
            pb.getGoogleFileId(),
            pb.getStatus(),
            pb.getMensagemErro(),
            pb.getDataBackup()
        );
    }

    private Usuario resolverUsuarioAutenticado(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioPrincipal up)) {
            return null;
        }
        return usuarioRepository.findById(up.getId()).orElse(null);
    }

    private String truncar(String s) {
        if (s == null) return null;
        return s.length() > LIMITE_MSG_ERRO ? s.substring(0, LIMITE_MSG_ERRO) : s;
    }
}
