package com.climbe.api.service;

import com.climbe.api.dto.projeto.PlanilhaBackupResponse;
import com.climbe.api.model.Planilha;
import com.climbe.api.model.PlanilhaBackup;
import com.climbe.api.repository.PlanilhaBackupRepository;
import com.climbe.api.repository.PlanilhaRepository;
import com.climbe.api.repository.UsuarioRepository;
import com.climbe.api.service.PlanilhaBackupService.BackupResultado;
import com.climbe.api.service.external.GoogleSheetsClient;
import com.climbe.api.service.external.GoogleSheetsClient.CopiaResultado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlanilhaBackupServiceTest {

    @Mock GoogleSheetsClient googleSheetsClient;
    @Mock PlanilhaBackupRepository planilhaBackupRepository;
    @Mock PlanilhaRepository planilhaRepository;
    @Mock UsuarioRepository usuarioRepository;

    @InjectMocks PlanilhaBackupService service;

    Planilha planilha;

    @BeforeEach
    void setUp() {
        planilha = new Planilha();
        planilha.setId(300);
        planilha.setNome("Operacional");
        planilha.setUrlGoogleSheets("https://docs.google.com/spreadsheets/d/abc/edit");
        lenient().when(planilhaBackupRepository.save(any(PlanilhaBackup.class)))
            .thenAnswer(i -> { PlanilhaBackup pb = i.getArgument(0); pb.setId(1); return pb; });
    }

    @Test
    void backupar_sucesso_persisteRegistro() {
        when(planilhaRepository.findByIdAndContratoId(300, 100)).thenReturn(Optional.of(planilha));
        when(googleSheetsClient.copiar(anyString(), anyString()))
            .thenReturn(CopiaResultado.sucesso("copy-id", "https://docs.google.com/spreadsheets/d/copy-id"));

        BackupResultado r = service.backupar(100, 300, null);

        assertThat(r.sucesso()).isTrue();
        assertThat(r.response().status()).isEqualTo("SUCESSO");
        assertThat(r.response().googleFileId()).isEqualTo("copy-id");
        verify(planilhaBackupRepository).save(any(PlanilhaBackup.class));
    }

    @Test
    void backupar_falha_persisteFALHA_eRetornaIndicadorDeFalha() {
        when(planilhaRepository.findByIdAndContratoId(300, 100)).thenReturn(Optional.of(planilha));
        when(googleSheetsClient.copiar(anyString(), anyString()))
            .thenReturn(CopiaResultado.falha("Permission denied"));

        BackupResultado r = service.backupar(100, 300, null);

        assertThat(r.sucesso()).isFalse();
        assertThat(r.response().status()).isEqualTo("FALHA");
        assertThat(r.response().mensagemErro()).isEqualTo("Permission denied");
        assertThat(r.response().urlCopia()).isNull();
    }

    @Test
    void backupar_planilhaInexistente_404() {
        when(planilhaRepository.findByIdAndContratoId(999, 100)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.backupar(100, 999, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void listarBackups_ordemDescendente() {
        when(planilhaRepository.findByIdAndContratoId(300, 100)).thenReturn(Optional.of(planilha));
        PlanilhaBackup a = backup(1, "SUCESSO", LocalDateTime.now().minusDays(1));
        PlanilhaBackup b = backup(2, "FALHA", LocalDateTime.now());
        when(planilhaBackupRepository.findByPlanilhaIdOrderByDataBackupDesc(300))
            .thenReturn(List.of(b, a));

        List<PlanilhaBackupResponse> resp = service.listarBackups(100, 300);

        assertThat(resp).hasSize(2);
        assertThat(resp.get(0).id()).isEqualTo(2);
        assertThat(resp.get(1).id()).isEqualTo(1);
    }

    @Test
    void ultimoBackupSucesso_true_quandoUltimoSUCESSO() {
        when(planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(300))
            .thenReturn(Optional.of(backup(1, "SUCESSO", LocalDateTime.now())));

        assertThat(service.ultimoBackupSucesso(300)).isTrue();
    }

    @Test
    void ultimoBackupSucesso_false_quandoUltimoFALHA() {
        when(planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(300))
            .thenReturn(Optional.of(backup(1, "FALHA", LocalDateTime.now())));

        assertThat(service.ultimoBackupSucesso(300)).isFalse();
    }

    @Test
    void ultimoBackupSucesso_false_quandoSemBackups() {
        when(planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(300))
            .thenReturn(Optional.empty());

        assertThat(service.ultimoBackupSucesso(300)).isFalse();
    }

    @Test
    void backuparInterno_naoDependeDeAutenticacao() {
        when(googleSheetsClient.copiar(anyString(), anyString()))
            .thenReturn(CopiaResultado.sucesso("x", "https://docs.google.com/spreadsheets/d/x"));

        BackupResultado r = service.backuparInterno(planilha, null);

        assertThat(r.sucesso()).isTrue();
        assertThat(r.response().status()).isEqualTo("SUCESSO");
    }

    private PlanilhaBackup backup(int id, String status, LocalDateTime when) {
        PlanilhaBackup pb = new PlanilhaBackup();
        pb.setId(id);
        pb.setPlanilha(planilha);
        pb.setStatus(status);
        pb.setNomeCopia("copia-" + id);
        pb.setDataBackup(when);
        return pb;
    }
}
