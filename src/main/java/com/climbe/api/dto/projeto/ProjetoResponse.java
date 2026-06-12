package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjetoResponse(
    Integer contratoId,
    String statusContrato,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataInicio,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataFim,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataConfirmacao,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate prazoConclusao,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime elencoFinalizadoEm,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime dataLiberacaoFerramentas,
    BigDecimal valor,
    String contratoArquivoNome,
    PropostaResumoResponse proposta,
    EmpresaResumoResponse empresa,
    CadastroResumoResponse cadastro,
    MembroResumoResponse profissionalResponsavel,
    List<MembroResumoResponse> equipe,
    List<PlanilhaResumoResponse> planilhas,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime dataUltimaReuniao,
    List<ReuniaoAcompanhamentoResumoResponse> reunioesAcompanhamento,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime dataEncerramento,
    RelatorioResumoResponse relatorio
) {}
