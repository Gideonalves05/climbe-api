## ADDED Requirements

### Requirement: Climbe desbloqueia as ferramentas do projeto

O sistema SHALL disponibilizar `POST /projetos/{id}/ferramentas/desbloquear` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, sem body. A operação SHALL ser permitida somente quando:

- O contrato tiver `elencoFinalizadoEm != null`; else `409 Conflict`.
- O contrato tiver `dataLiberacaoFerramentas == null`; else `409 Conflict`.
- Cada `Planilha` vinculada ao contrato tiver, como `PlanilhaBackup` mais recente, um registro com `status = SUCESSO`; else `409 Conflict` com lista das planilhas pendentes no corpo do erro. Contratos sem planilhas cadastradas SHALL passar nesta validação.

Em uma transação única, o sistema SHALL marcar `Planilha.bloqueada = false` em todas as planilhas do contrato e gravar `Contrato.dataLiberacaoFerramentas = LocalDateTime.now()`. Após persistir, o sistema SHALL registrar notificações para a empresa cliente, o `profissionalResponsavel` e cada membro da `equipe` com `tipo=PROJETO_FERRAMENTAS_LIBERADAS`, contendo na mensagem a quantidade de planilhas liberadas. O endpoint SHALL retornar `200 OK` com o `ProjetoResponse` atualizado.

#### Scenario: Climbe desbloqueia ferramentas com backups OK
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` com `elencoFinalizadoEm = 2026-05-26T10:00`, `dataLiberacaoFerramentas == null` e duas planilhas, cada uma com `PlanilhaBackup` mais recente em `SUCESSO`
- **THEN** sistema retorna `200 OK` com `dataLiberacaoFerramentas` preenchido, ambas as planilhas com `bloqueada = false`; notificações criadas para empresa, responsável e cada membro da equipe

#### Scenario: Desbloqueio sem planilhas cadastradas
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` com `elencoFinalizadoEm != null` e nenhuma `Planilha` vinculada
- **THEN** sistema retorna `200 OK` com `dataLiberacaoFerramentas` preenchido

#### Scenario: Backup mais recente falhou
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` com planilha cujo `PlanilhaBackup` mais recente é `FALHA`
- **THEN** sistema retorna `409 Conflict` com mensagem listando as planilhas pendentes

#### Scenario: Planilha sem nenhum backup
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` com planilha que nunca teve backup
- **THEN** sistema retorna `409 Conflict` com mensagem listando as planilhas pendentes

#### Scenario: Desbloqueio antes da finalização do elenco
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` com `elencoFinalizadoEm == null`
- **THEN** sistema retorna `409 Conflict` indicando que o elenco ainda não foi finalizado

#### Scenario: Re-desbloqueio
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` em projeto já com `dataLiberacaoFerramentas != null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Empresa cliente não pode desbloquear
- **WHEN** `POST /projetos/10/ferramentas/desbloquear` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: ProjetoResponse expõe planilhas no estado de liberação

O DTO `ProjetoResponse` SHALL incluir o campo `planilhas` (`List<PlanilhaResumoResponse>`) refletindo as planilhas vinculadas ao contrato. Para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` da equipe, a lista SHALL ser populada com todas as planilhas (incluindo `bloqueada = true`). Para `ROLE_EMPRESA` dona, a lista SHALL ser populada apenas quando `dataLiberacaoFerramentas != null`; em caso contrário, SHALL retornar lista vazia.

#### Scenario: Funcionário vê planilhas antes da liberação
- **WHEN** `GET /projetos/10` com token `ROLE_FUNCIONARIO` membro, `dataLiberacaoFerramentas == null` e 2 planilhas bloqueadas
- **THEN** sistema retorna `200 OK` com `planilhas` contendo 2 entradas `bloqueada = true`

#### Scenario: Empresa cliente não vê planilhas antes da liberação
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona e `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `200 OK` com `planilhas = []`

#### Scenario: Empresa cliente vê planilhas após liberação
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona e `dataLiberacaoFerramentas = 2026-05-27T09:00`
- **THEN** sistema retorna `200 OK` com `planilhas` populadas, todas com `bloqueada = false`
