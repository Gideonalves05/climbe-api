package com.climbe.api.dto.projeto;

import java.util.List;

public record FinalizarElencoResponse(
    ProjetoResponse projeto,
    List<PlanilhaBackupResponse> backupsExecutados
) {}
