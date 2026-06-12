## ADDED Requirements

### Requirement: Entidade Planilha carrega metadados e referência ao contrato

A entidade `Planilha` SHALL ter os campos `id` (PK), `contrato` (`@ManyToOne Contrato`, obrigatório), `nome` (VARCHAR(255), obrigatório), `urlGoogleSheets` (VARCHAR(500), obrigatório, formato `https://docs.google.com/spreadsheets/d/{fileId}/...`), `bloqueada` (BOOLEAN, default `true`), `permissaoVisualizacao` (VARCHAR(255), opcional), `criadoPor` (`@ManyToOne Usuario`, nullable) e `dataCriacao` (TIMESTAMP, NOT NULL). Cada `Planilha` SHALL pertencer a exatamente um `Contrato`.

#### Scenario: Planilha persistida com defaults
- **WHEN** uma `Planilha` é criada via `POST /projetos/{id}/planilhas`
- **THEN** o registro SHALL conter `bloqueada = true`, `dataCriacao = now()` e `criadoPor` = usuário autenticado

### Requirement: Climbe cadastra planilha em projeto confirmado

O sistema SHALL disponibilizar `POST /projetos/{id}/planilhas` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo body `{ "nome": <string>, "urlGoogleSheets": <string> }`. A operação SHALL exigir que o contrato tenha `dataConfirmacao != null` (else `409 Conflict`). A `urlGoogleSheets` SHALL casar com o padrão `https://docs.google.com/spreadsheets/d/{fileId}/...`; URLs inválidas SHALL retornar `400 Bad Request`. Ao criar, o sistema SHALL persistir `bloqueada = true` e retornar `201 Created` com `PlanilhaResumoResponse`.

#### Scenario: Climbe cadastra planilha em projeto confirmado
- **WHEN** `POST /projetos/10/planilhas` com body `{ "nome": "Operacional", "urlGoogleSheets": "https://docs.google.com/spreadsheets/d/1AbC.../edit" }` e contrato 10 confirmado
- **THEN** sistema retorna `201 Created` com o `PlanilhaResumoResponse` (incluindo `bloqueada = true`, `ultimoBackupEm = null`)

#### Scenario: Cadastro em contrato não confirmado
- **WHEN** `POST /projetos/10/planilhas` com contrato 10 que tem `dataConfirmacao == null`
- **THEN** sistema retorna `409 Conflict` indicando que o projeto não está confirmado

#### Scenario: URL do Google Sheets inválida
- **WHEN** `POST /projetos/10/planilhas` com `urlGoogleSheets = "https://example.com/foo"`
- **THEN** sistema retorna `400 Bad Request` indicando URL inválida

#### Scenario: Campos obrigatórios ausentes
- **WHEN** `POST /projetos/10/planilhas` sem `nome` ou sem `urlGoogleSheets`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Empresa cliente não pode cadastrar planilha
- **WHEN** `POST /projetos/10/planilhas` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Listagem de planilhas do projeto

O sistema SHALL disponibilizar `GET /projetos/{id}/planilhas` retornando `List<PlanilhaResumoResponse>`. Para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` da equipe (responsável ou membro), a lista SHALL ser retornada integralmente independente do estado de bloqueio. Para `ROLE_EMPRESA` dona do contrato, a lista SHALL ser retornada apenas se `dataLiberacaoFerramentas != null`; caso contrário SHALL retornar lista vazia (`200 OK` com `[]`).

Cada `PlanilhaResumoResponse` SHALL incluir `id`, `nome`, `urlGoogleSheets`, `bloqueada`, `dataCriacao`, `ultimoBackupEm` (timestamp do último `PlanilhaBackup`, nullable) e `ultimoBackupStatus` (`SUCESSO`, `FALHA` ou `null`).

#### Scenario: Funcionário da equipe lista planilhas em qualquer estado
- **WHEN** `GET /projetos/10/planilhas` com token `ROLE_FUNCIONARIO` membro da equipe, projeto com 2 planilhas (bloqueadas) e nenhum backup
- **THEN** sistema retorna `200 OK` com 2 entradas, `bloqueada = true`, `ultimoBackupEm = null`, `ultimoBackupStatus = null`

#### Scenario: Empresa cliente lista planilhas antes da liberação
- **WHEN** `GET /projetos/10/planilhas` com token `ROLE_EMPRESA` dona e `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `200 OK` com lista vazia

#### Scenario: Empresa cliente lista planilhas após liberação
- **WHEN** `GET /projetos/10/planilhas` com token `ROLE_EMPRESA` dona e `dataLiberacaoFerramentas = 2026-05-27T09:00`
- **THEN** sistema retorna `200 OK` com as planilhas do projeto, `bloqueada = false`

#### Scenario: Funcionário fora da equipe
- **WHEN** `GET /projetos/10/planilhas` com token `ROLE_FUNCIONARIO` que não é responsável nem membro
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe aciona backup manual de planilha via Google Sheets API

O sistema SHALL disponibilizar `POST /projetos/{id}/planilhas/{planilhaId}/backup` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, sem body. O endpoint SHALL extrair o `fileId` da `urlGoogleSheets` e chamar o serviço externo Google Drive (`files.copy`) com o nome `"{planilha.nome} [BACKUP {YYYY-MM-DD HH:mm}]"`. Em sucesso, SHALL persistir um `PlanilhaBackup` com `status = SUCESSO`, `urlCopia` (formato `https://docs.google.com/spreadsheets/d/{googleFileId}`), `googleFileId`, `dataBackup = now()`, `criadoPor` = autenticado; e retornar `201 Created` com `PlanilhaBackupResponse`. Em falha da API externa, SHALL persistir `PlanilhaBackup` com `status = FALHA`, `mensagemErro` truncada em 2000 chars; e retornar `502 Bad Gateway` com a representação do registro persistido.

#### Scenario: Backup bem-sucedido
- **WHEN** `POST /projetos/10/planilhas/3/backup` com Google API respondendo com cópia criada (`fileId = abc123`)
- **THEN** sistema retorna `201 Created` com `PlanilhaBackupResponse` contendo `status = SUCESSO`, `googleFileId = abc123`, `urlCopia` populada

#### Scenario: Falha da Google API
- **WHEN** `POST /projetos/10/planilhas/3/backup` com Google API lançando exceção (403 do Drive)
- **THEN** sistema retorna `502 Bad Gateway` com `PlanilhaBackupResponse` contendo `status = FALHA` e `mensagemErro` com a descrição do erro

#### Scenario: Planilha inexistente no projeto
- **WHEN** `POST /projetos/10/planilhas/999/backup` com planilha 999 inexistente ou pertencente a outro contrato
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Empresa cliente não pode acionar backup
- **WHEN** `POST /projetos/10/planilhas/3/backup` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Histórico de backups da planilha

O sistema SHALL disponibilizar `GET /projetos/{id}/planilhas/{planilhaId}/backups` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` da equipe, retornando `List<PlanilhaBackupResponse>` ordenada por `dataBackup` descendente. Cada `PlanilhaBackupResponse` SHALL conter `id`, `urlCopia` (nullable se `status=FALHA`), `nomeCopia`, `googleFileId` (nullable), `status`, `mensagemErro` (nullable), `dataBackup`.

#### Scenario: Listagem de backups
- **WHEN** `GET /projetos/10/planilhas/3/backups` com 3 backups históricos
- **THEN** sistema retorna `200 OK` com 3 entradas ordenadas por `dataBackup DESC`

#### Scenario: Planilha sem backups
- **WHEN** `GET /projetos/10/planilhas/3/backups` sem backups
- **THEN** sistema retorna `200 OK` com lista vazia

#### Scenario: Empresa cliente não acessa histórico de backups
- **WHEN** `GET /projetos/10/planilhas/3/backups` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe remove planilha antes da liberação

O sistema SHALL disponibilizar `DELETE /projetos/{id}/planilhas/{planilhaId}` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`. A operação SHALL ser permitida somente quando `Contrato.dataLiberacaoFerramentas == null`; após a liberação, SHALL retornar `409 Conflict`. A remoção SHALL excluir em cascata os `PlanilhaBackup` associados (registros do banco; não afeta as cópias no Google Drive).

#### Scenario: Remoção antes da liberação
- **WHEN** `DELETE /projetos/10/planilhas/3` com `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `204 No Content` e remove planilha + backups

#### Scenario: Remoção após liberação
- **WHEN** `DELETE /projetos/10/planilhas/3` com `dataLiberacaoFerramentas != null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Planilha inexistente
- **WHEN** `DELETE /projetos/10/planilhas/999` planilha inexistente
- **THEN** sistema retorna `404 Not Found`

### Requirement: Entidade PlanilhaBackup persiste auditoria de cópias

A entidade `PlanilhaBackup` SHALL ter os campos `id` (PK), `planilha` (`@ManyToOne Planilha`, obrigatório), `urlCopia` (VARCHAR(500), nullable), `nomeCopia` (VARCHAR(255), obrigatório), `googleFileId` (VARCHAR(255), nullable), `status` (VARCHAR(20) — `SUCESSO` ou `FALHA`), `mensagemErro` (TEXT, nullable), `dataBackup` (TIMESTAMP, NOT NULL) e `criadoPor` (`@ManyToOne Usuario`, nullable).

#### Scenario: Backup falho persistido com erro
- **WHEN** `Google Sheets API` lança exceção durante `POST /projetos/{id}/planilhas/{planilhaId}/backup`
- **THEN** o registro `PlanilhaBackup` SHALL ter `status = FALHA`, `urlCopia = null`, `googleFileId = null` e `mensagemErro` com a descrição do erro
