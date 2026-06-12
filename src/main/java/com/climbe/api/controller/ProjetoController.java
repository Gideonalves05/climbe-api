package com.climbe.api.controller;

import com.climbe.api.dto.projeto.AdicionarMembroProjetoRequest;
import com.climbe.api.dto.projeto.AgendarReuniaoProjetoRequest;
import com.climbe.api.dto.projeto.AjustarPrazoRequest;
import com.climbe.api.dto.projeto.AjustarResponsavelProjetoRequest;
import com.climbe.api.dto.projeto.AtualizarReuniaoProjetoRequest;
import com.climbe.api.dto.projeto.AtualizarStatusReuniaoRequest;
import com.climbe.api.dto.projeto.ConfirmarCadastroRequest;
import com.climbe.api.dto.projeto.CriarPlanilhaRequest;
import com.climbe.api.dto.projeto.FinalizarElencoResponse;
import com.climbe.api.dto.projeto.PlanilhaBackupResponse;
import com.climbe.api.dto.projeto.PlanilhaResumoResponse;
import com.climbe.api.dto.projeto.ProjetoResponse;
import com.climbe.api.dto.projeto.GerarRelatorioRequest;
import com.climbe.api.dto.projeto.RelatorioResponse;
import com.climbe.api.dto.projeto.ReuniaoAcompanhamentoResponse;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.PlanilhaBackupService;
import com.climbe.api.service.PlanilhaService;
import com.climbe.api.service.ProjetoReuniaoService;
import com.climbe.api.service.ProjetoService;
import com.climbe.api.service.RelatorioService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/projetos")
@Tag(name = "Projetos", description = "Confirmação, prazo, configuração de elenco, planilhas e desbloqueio de ferramentas")
@SecurityRequirement(name = "Bearer")
public class ProjetoController {

    private final ProjetoService projetoService;
    private final PlanilhaService planilhaService;
    private final PlanilhaBackupService planilhaBackupService;
    private final ProjetoReuniaoService projetoReuniaoService;
    private final RelatorioService relatorioService;

    public ProjetoController(ProjetoService projetoService,
                             PlanilhaService planilhaService,
                             PlanilhaBackupService planilhaBackupService,
                             ProjetoReuniaoService projetoReuniaoService,
                             RelatorioService relatorioService) {
        this.projetoService = projetoService;
        this.planilhaService = planilhaService;
        this.planilhaBackupService = planilhaBackupService;
        this.projetoReuniaoService = projetoReuniaoService;
        this.relatorioService = relatorioService;
    }

    // ── Climbe: confirmação e ajuste de prazo ─────────────────────────────────

    @Operation(
        summary = "Confirmar cadastro",
        description = "Confirma o cadastro da empresa para um contrato APROVADO cujo CadastroEmpresa está APROVADA. Define dataConfirmacao = hoje e prazoConclusao (default hoje + 30 dias). Notifica empresa cliente, profissional responsável e equipe.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Cadastro confirmado",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Prazo inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Contrato não aprovado, cadastro não aprovado ou já confirmado", content = @Content)
        }
    )
    @PatchMapping("/{id}/confirmar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ProjetoResponse> confirmar(
            @PathVariable Integer id,
            @RequestBody(required = false) ConfirmarCadastroRequest request) {
        LocalDate prazo = request != null ? request.prazoConclusao() : null;
        return ResponseEntity.ok(projetoService.confirmar(id, prazo));
    }

    @Operation(
        summary = "Ajustar prazo do projeto",
        description = "Sobrescreve prazoConclusao de um contrato já confirmado. Exige prazo > dataConfirmacao. Notifica empresa, responsável e equipe.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Prazo atualizado",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Prazo ausente ou inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Contrato não confirmado", content = @Content)
        }
    )
    @PatchMapping("/{id}/prazo")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ProjetoResponse> ajustarPrazo(
            @PathVariable Integer id,
            @RequestBody AjustarPrazoRequest request) {
        LocalDate prazo = request != null ? request.prazoConclusao() : null;
        return ResponseEntity.ok(projetoService.ajustarPrazo(id, prazo));
    }

    // ── Tópico 6: ajuste de elenco pós-confirmação ────────────────────────────

    @Operation(
        summary = "Ajustar profissional responsável (pós-confirmação)",
        description = "Permitido somente em projetos confirmados (dataConfirmacao != null) com elenco ainda não finalizado (elencoFinalizadoEm == null).",
        responses = {
            @ApiResponse(responseCode = "200", description = "Responsável atualizado",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "400", description = "usuarioId ausente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato ou usuário não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Contrato não confirmado ou elenco já finalizado", content = @Content)
        }
    )
    @PutMapping("/{id}/responsavel")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ProjetoResponse> ajustarResponsavel(
            @PathVariable Integer id,
            @RequestBody AjustarResponsavelProjetoRequest request) {
        Integer usuarioId = request != null ? request.usuarioId() : null;
        return ResponseEntity.ok(projetoService.ajustarResponsavelProjeto(id, usuarioId));
    }

    @Operation(
        summary = "Adicionar membro à equipe (pós-confirmação)",
        description = "Permitido somente em projetos confirmados com elenco ainda não finalizado.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Membro adicionado",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "400", description = "usuarioId ausente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato ou usuário não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Já é membro, contrato não confirmado ou elenco finalizado", content = @Content)
        }
    )
    @PostMapping("/{id}/equipe")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ProjetoResponse> adicionarMembro(
            @PathVariable Integer id,
            @RequestBody AdicionarMembroProjetoRequest request) {
        Integer usuarioId = request != null ? request.usuarioId() : null;
        return ResponseEntity.ok(projetoService.adicionarMembroProjeto(id, usuarioId));
    }

    @Operation(
        summary = "Remover membro da equipe (pós-confirmação)",
        description = "Permitido somente em projetos confirmados com elenco ainda não finalizado.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Membro removido",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato ou membro não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Contrato não confirmado ou elenco finalizado", content = @Content)
        }
    )
    @DeleteMapping("/{id}/equipe/{usuarioId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ProjetoResponse> removerMembro(
            @PathVariable Integer id,
            @PathVariable Integer usuarioId) {
        return ResponseEntity.ok(projetoService.removerMembroProjeto(id, usuarioId));
    }

    @Operation(
        summary = "Finalizar elenco e disparar backup das planilhas",
        description = "Trava o elenco (responsável + equipe) e dispara backup best-effort de cada planilha vinculada. Retorna o projeto atualizado e a lista de PlanilhaBackup gerados nesta chamada.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Elenco finalizado",
                content = @Content(schema = @Schema(implementation = FinalizarElencoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Pré-condições não atendidas (sem confirmação, já finalizado, sem responsável ou equipe vazia)", content = @Content)
        }
    )
    @PostMapping("/{id}/elenco/finalizar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<FinalizarElencoResponse> finalizarElenco(@PathVariable Integer id) {
        return ResponseEntity.ok(projetoService.finalizarElenco(id));
    }

    @Operation(
        summary = "Desbloquear ferramentas do projeto",
        description = "Marca todas as planilhas como bloqueada=false e grava dataLiberacaoFerramentas. Exige elenco finalizado e que toda planilha tenha o último PlanilhaBackup com status=SUCESSO.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Ferramentas liberadas",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Pré-condições não atendidas (elenco não finalizado, já liberado ou planilhas sem backup)", content = @Content)
        }
    )
    @PostMapping("/{id}/ferramentas/desbloquear")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ProjetoResponse> desbloquearFerramentas(@PathVariable Integer id) {
        return ResponseEntity.ok(projetoService.desbloquearFerramentas(id));
    }

    // ── Planilhas do projeto ──────────────────────────────────────────────────

    @Operation(
        summary = "Cadastrar planilha no projeto",
        description = "Cadastra planilha vinculada a um projeto já confirmado (dataConfirmacao != null). Valida formato da urlGoogleSheets (https://docs.google.com/spreadsheets/d/{fileId}/...).",
        responses = {
            @ApiResponse(responseCode = "201", description = "Planilha criada",
                content = @Content(schema = @Schema(implementation = PlanilhaResumoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes ou URL inválida", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Contrato não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Projeto não confirmado", content = @Content)
        }
    )
    @PostMapping("/{id}/planilhas")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<PlanilhaResumoResponse> criarPlanilha(
            @PathVariable Integer id,
            @RequestBody CriarPlanilhaRequest request) {
        PlanilhaResumoResponse resp = planilhaService.criar(id, request, getAuth());
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @Operation(
        summary = "Listar planilhas do projeto",
        description = "ADMIN/FUNCIONARIO da equipe veem sempre. Empresa cliente só vê após dataLiberacaoFerramentas != null (caso contrário lista vazia)."
    )
    @GetMapping("/{id}/planilhas")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<List<PlanilhaResumoResponse>> listarPlanilhas(@PathVariable Integer id) {
        return ResponseEntity.ok(planilhaService.listar(id, getAuth()));
    }

    @Operation(
        summary = "Remover planilha do projeto",
        description = "Permitido somente antes do desbloqueio (dataLiberacaoFerramentas == null). Remove em cascata os PlanilhaBackup associados.",
        responses = {
            @ApiResponse(responseCode = "204", description = "Planilha removida"),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Planilha não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ferramentas já liberadas", content = @Content)
        }
    )
    @DeleteMapping("/{id}/planilhas/{planilhaId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<Void> removerPlanilha(
            @PathVariable Integer id,
            @PathVariable Integer planilhaId) {
        planilhaService.remover(id, planilhaId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
        summary = "Acionar backup manual de uma planilha",
        description = "Chama Google Drive files.copy. Em sucesso retorna 201 Created com o PlanilhaBackup. Em falha externa retorna 502 Bad Gateway com o registro persistido (status=FALHA).",
        responses = {
            @ApiResponse(responseCode = "201", description = "Backup criado",
                content = @Content(schema = @Schema(implementation = PlanilhaBackupResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Planilha não encontrada", content = @Content),
            @ApiResponse(responseCode = "502", description = "Falha da Google API; backup registrado como FALHA",
                content = @Content(schema = @Schema(implementation = PlanilhaBackupResponse.class)))
        }
    )
    @PostMapping("/{id}/planilhas/{planilhaId}/backup")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<PlanilhaBackupResponse> backupPlanilha(
            @PathVariable Integer id,
            @PathVariable Integer planilhaId) {
        PlanilhaBackupService.BackupResultado r = planilhaBackupService.backupar(id, planilhaId, getAuth());
        HttpStatus status = r.sucesso() ? HttpStatus.CREATED : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status).body(r.response());
    }

    @Operation(summary = "Histórico de backups de uma planilha", description = "Ordenado por dataBackup DESC.")
    @GetMapping("/{id}/planilhas/{planilhaId}/backups")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<PlanilhaBackupResponse>> listarBackups(
            @PathVariable Integer id,
            @PathVariable Integer planilhaId) {
        return ResponseEntity.ok(planilhaBackupService.listarBackups(id, planilhaId));
    }

    // ── Tópico 7: Reuniões de acompanhamento ─────────────────────────────────

    @Operation(
        summary = "Agendar reunião de acompanhamento",
        description = "Cria reunião vinculada ao projeto (Tópico 7). Pré-condição: dataLiberacaoFerramentas != null. Notifica empresa, responsável, equipe e participantes.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Reunião agendada",
                content = @Content(schema = @Schema(implementation = ReuniaoAcompanhamentoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Data ausente/no passado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Projeto ou participante não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Projeto ainda não está em execução", content = @Content)
        }
    )
    @PostMapping("/{id}/reunioes")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ReuniaoAcompanhamentoResponse> agendarReuniao(
            @PathVariable Integer id,
            @Valid @RequestBody AgendarReuniaoProjetoRequest request) {
        ReuniaoAcompanhamentoResponse resp = projetoReuniaoService.agendar(id, request, getAuth());
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @Operation(
        summary = "Listar reuniões de acompanhamento do projeto",
        description = "ADMIN/FUNCIONARIO da equipe veem sempre. Empresa cliente só vê após dataLiberacaoFerramentas != null (caso contrário, lista vazia)."
    )
    @GetMapping("/{id}/reunioes")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<List<ReuniaoAcompanhamentoResponse>> listarReunioes(@PathVariable Integer id) {
        return ResponseEntity.ok(projetoReuniaoService.listar(id, getAuth()));
    }

    @Operation(
        summary = "Detalhe da reunião de acompanhamento",
        responses = {
            @ApiResponse(responseCode = "200", description = "Reunião encontrada",
                content = @Content(schema = @Schema(implementation = ReuniaoAcompanhamentoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reunião não encontrada para este projeto", content = @Content)
        }
    )
    @GetMapping("/{id}/reunioes/{reuniaoId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<ReuniaoAcompanhamentoResponse> buscarReuniao(
            @PathVariable Integer id,
            @PathVariable Integer reuniaoId) {
        return ResponseEntity.ok(projetoReuniaoService.buscar(id, reuniaoId, getAuth()));
    }

    @Operation(
        summary = "Atualizar reunião agendada",
        description = "Permitido somente em reuniões com status AGENDADA. Notifica empresa + responsável + equipe + participantes quando algum campo muda.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Reunião atualizada",
                content = @Content(schema = @Schema(implementation = ReuniaoAcompanhamentoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Data no passado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reunião ou participante não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Status não-AGENDADA", content = @Content)
        }
    )
    @PatchMapping("/{id}/reunioes/{reuniaoId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ReuniaoAcompanhamentoResponse> atualizarReuniao(
            @PathVariable Integer id,
            @PathVariable Integer reuniaoId,
            @RequestBody AtualizarReuniaoProjetoRequest request) {
        return ResponseEntity.ok(projetoReuniaoService.atualizar(id, reuniaoId, request, getAuth()));
    }

    @Operation(
        summary = "Atualizar status da reunião",
        description = "Transições válidas: AGENDADA → REALIZADA ou CANCELADA. Idempotente quando o status já é o desejado.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Status atualizado",
                content = @Content(schema = @Schema(implementation = ReuniaoAcompanhamentoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Status inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reunião não encontrada para este projeto", content = @Content),
            @ApiResponse(responseCode = "409", description = "Transição inválida", content = @Content)
        }
    )
    @PatchMapping("/{id}/reunioes/{reuniaoId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ReuniaoAcompanhamentoResponse> atualizarStatusReuniao(
            @PathVariable Integer id,
            @PathVariable Integer reuniaoId,
            @Valid @RequestBody AtualizarStatusReuniaoRequest request) {
        return ResponseEntity.ok(
            projetoReuniaoService.atualizarStatus(id, reuniaoId, request.status(), getAuth()));
    }

    @Operation(
        summary = "Remover reunião agendada (apenas ADMIN)",
        description = "Permitido somente em reuniões AGENDADA. Para reuniões já realizadas/canceladas use o histórico (não remove).",
        responses = {
            @ApiResponse(responseCode = "204", description = "Reunião removida"),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reunião não encontrada para este projeto", content = @Content),
            @ApiResponse(responseCode = "409", description = "Status diferente de AGENDADA", content = @Content)
        }
    )
    @DeleteMapping("/{id}/reunioes/{reuniaoId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> removerReuniao(
            @PathVariable Integer id,
            @PathVariable Integer reuniaoId) {
        projetoReuniaoService.remover(id, reuniaoId, getAuth());
        return ResponseEntity.noContent().build();
    }

    // ── Tópico 8: Relatório e Encerramento ───────────────────────────────────

    @Operation(
        summary = "Gerar/regenerar relatório do projeto",
        description = "Agrega snapshot e gera PDF. Re-geração incrementa versão e mantém apresentadoEm.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Relatório regenerado",
                content = @Content(schema = @Schema(implementation = RelatorioResponse.class))),
            @ApiResponse(responseCode = "201", description = "Relatório criado pela primeira vez",
                content = @Content(schema = @Schema(implementation = RelatorioResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Projeto não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Projeto não-em-execução ou encerrado", content = @Content),
            @ApiResponse(responseCode = "500", description = "Falha na geração do PDF", content = @Content)
        }
    )
    @PostMapping("/{id}/relatorio")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<RelatorioResponse> gerarRelatorio(
            @PathVariable Integer id,
            @RequestBody(required = false) GerarRelatorioRequest request) {
        RelatorioService.GeracaoResultado r = relatorioService.gerar(id, request, getAuth());
        HttpStatus status = r.primeiraGeracao() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(r.response());
    }

    @Operation(
        summary = "Visualização online do relatório",
        description = "Funcionário equipe: sempre que existir. Empresa cliente: apenas após apresentadoEm != null.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Relatório consolidado",
                content = @Content(schema = @Schema(implementation = RelatorioResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Relatório não gerado", content = @Content)
        }
    )
    @GetMapping("/{id}/relatorio")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<RelatorioResponse> obterRelatorio(@PathVariable Integer id) {
        return ResponseEntity.ok(relatorioService.obter(id, getAuth()));
    }

    @Operation(
        summary = "Download do PDF do relatório",
        description = "Funcionário equipe: sempre que existir. Empresa cliente: apenas após apresentadoEm != null.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Arquivo PDF binário",
                content = @Content(mediaType = "application/pdf")),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Relatório ou arquivo PDF não encontrado", content = @Content)
        }
    )
    @GetMapping("/{id}/relatorio/pdf")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<Resource> baixarRelatorioPdf(@PathVariable Integer id) {
        RelatorioService.PdfResultado r = relatorioService.obterPdf(id, getAuth());
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header("Content-Disposition", "attachment; filename=\"" + r.filename() + "\"")
            .body(r.resource());
    }

    @Operation(
        summary = "Marcar apresentação final do relatório",
        description = "Libera leitura para empresa cliente. Exige análise consolidada preenchida.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Apresentação marcada",
                content = @Content(schema = @Schema(implementation = RelatorioResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Relatório não gerado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Já apresentado ou análise vazia", content = @Content)
        }
    )
    @PostMapping("/{id}/relatorio/apresentar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<RelatorioResponse> apresentarRelatorio(@PathVariable Integer id) {
        return ResponseEntity.ok(relatorioService.apresentar(id, getAuth()));
    }

    @Operation(
        summary = "Encerrar projeto (apenas ADMIN)",
        description = "Fim do fluxo (passo 8.5). Exige relatório gerado e apresentado. Bloqueia operações dos Tópicos 6 e 7 a partir deste ponto.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Projeto encerrado",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Projeto não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Pré-condições não atendidas (sem relatório, sem apresentação, já encerrado ou não-em-execução)", content = @Content)
        }
    )
    @PostMapping("/{id}/encerrar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProjetoResponse> encerrar(@PathVariable Integer id) {
        return ResponseEntity.ok(projetoService.encerrar(id, getAuth()));
    }

    // ── Listagens e consulta ──────────────────────────────────────────────────

    @Operation(summary = "Listar projetos confirmados (Climbe)",
        description = "Lista todos os contratos confirmados (dataConfirmacao != null), ordenados por dataConfirmacao DESC. Filtro opcional ?empresaId=.")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<ProjetoResponse>> listar(
            @RequestParam(required = false) Integer empresaId) {
        return ResponseEntity.ok(projetoService.listarTodos(empresaId));
    }

    @Operation(summary = "Consultar projeto por id",
        description = "ADMIN: qualquer projeto confirmado. FUNCIONARIO: somente onde é responsável ou está na equipe. EMPRESA: somente da própria empresa. Retorna 404 quando contrato não confirmado.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Projeto encontrado",
                content = @Content(schema = @Schema(implementation = ProjetoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Projeto não encontrado", content = @Content)
        }
    )
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<ProjetoResponse> buscarPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(projetoService.buscarPorId(id));
    }

    @Operation(summary = "Listar projetos da minha empresa",
        description = "Lista contratos confirmados da empresa autenticada, ordenados por dataConfirmacao DESC.")
    @GetMapping("/minha-empresa")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<List<ProjetoResponse>> listarMinhaEmpresa() {
        return ResponseEntity.ok(projetoService.listarMinhaEmpresa(getEmpresaIdLogado()));
    }

    @Operation(summary = "Listar projetos onde estou alocado",
        description = "Lista contratos confirmados onde o usuário autenticado é profissional responsável ou está na equipe.")
    @GetMapping("/minha-equipe")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<ProjetoResponse>> listarMinhaEquipe() {
        return ResponseEntity.ok(projetoService.listarMinhaEquipe(getUsuarioIdLogado()));
    }

    private Integer getEmpresaIdLogado() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return ((EmpresaPrincipal) principal).getId();
    }

    private Integer getUsuarioIdLogado() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return ((UsuarioPrincipal) principal).getId();
    }

    private Authentication getAuth() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
