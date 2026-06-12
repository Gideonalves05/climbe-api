## ADDED Requirements

### Requirement: Contrato carrega marcos da configuração do elenco do projeto

A entidade `Contrato` SHALL ter os campos `elencoFinalizadoEm` (TIMESTAMP, nullable) e `dataLiberacaoFerramentas` (TIMESTAMP, nullable). Um contrato com `dataConfirmacao != null` e `elencoFinalizadoEm == null` SHALL estar na **fase de configuração de elenco** (passo 6 do Climbe.MD), durante a qual o profissional responsável e a equipe podem ser ajustados via endpoints sob `/projetos/{id}/...`. Um contrato com `elencoFinalizadoEm != null` SHALL ter o elenco congelado e os endpoints de ajuste retornarem `409 Conflict`. Um contrato com `dataLiberacaoFerramentas != null` SHALL ter suas ferramentas liberadas para a empresa cliente.

#### Scenario: Contrato confirmado entra em configuração de elenco
- **WHEN** um `Contrato` está em status `APROVADO`, `dataConfirmacao = 2026-05-25`, `elencoFinalizadoEm = null`
- **THEN** o sistema SHALL aceitar ajustes via `/projetos/{id}/responsavel` e `/projetos/{id}/equipe`

#### Scenario: Elenco finalizado bloqueia ajustes
- **WHEN** um `Contrato` tem `elencoFinalizadoEm = 2026-05-26T10:00`
- **THEN** o sistema SHALL retornar `409 Conflict` para `PUT /projetos/{id}/responsavel`, `POST /projetos/{id}/equipe` e `DELETE /projetos/{id}/equipe/{usuarioId}`

### Requirement: Climbe ajusta o profissional responsável do projeto

O sistema SHALL disponibilizar `PUT /projetos/{id}/responsavel` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo body `{ "usuarioId": <int> }`. A operação SHALL ser permitida somente quando o contrato estiver com `dataConfirmacao != null` e `elencoFinalizadoEm == null`. O `usuarioId` SHALL referenciar um `Usuario` da Climbe existente. Ao designar, o sistema SHALL registrar notificação para o novo profissional responsável com `tipo=PROJETO_ELENCO_AJUSTADO`. O endpoint retorna `200 OK` com o `ProjetoResponse` atualizado.

#### Scenario: Climbe troca o profissional responsável de projeto confirmado
- **WHEN** `PUT /projetos/10/responsavel` com body `{ "usuarioId": 5 }`, contrato 10 com `dataConfirmacao != null` e `elencoFinalizadoEm == null`
- **THEN** sistema retorna `200 OK` com `profissionalResponsavel = usuário 5` no `ProjetoResponse` e notificação criada para o usuário 5

#### Scenario: Usuário inexistente
- **WHEN** `PUT /projetos/10/responsavel` com `usuarioId` que não corresponde a nenhum `Usuario`
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Ajuste em projeto com elenco finalizado
- **WHEN** `PUT /projetos/10/responsavel` com contrato 10 que tem `elencoFinalizadoEm != null`
- **THEN** sistema retorna `409 Conflict` indicando que o elenco está finalizado

#### Scenario: Ajuste em contrato não confirmado
- **WHEN** `PUT /projetos/10/responsavel` com contrato 10 com `dataConfirmacao == null`
- **THEN** sistema retorna `409 Conflict` indicando que o contrato não está confirmado

#### Scenario: Empresa cliente não pode ajustar responsável
- **WHEN** `PUT /projetos/10/responsavel` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe ajusta a equipe do projeto

O sistema SHALL disponibilizar `POST /projetos/{id}/equipe` (body `{ "usuarioId": <int> }`) para adicionar membro e `DELETE /projetos/{id}/equipe/{usuarioId}` para remover, ambos para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`. As operações SHALL ser permitidas somente quando `dataConfirmacao != null` e `elencoFinalizadoEm == null`. Cada profissional SHALL constar no máximo uma vez na equipe. Ao adicionar, o sistema SHALL notificar o membro adicionado com `tipo=PROJETO_ELENCO_AJUSTADO`. Ao remover, o sistema SHALL notificar o membro removido com `tipo=PROJETO_ELENCO_AJUSTADO`.

#### Scenario: Climbe adiciona profissional à equipe do projeto
- **WHEN** `POST /projetos/10/equipe` com body `{ "usuarioId": 7 }`, contrato 10 com `dataConfirmacao != null` e `elencoFinalizadoEm == null`
- **THEN** sistema retorna `200 OK` com o `ProjetoResponse` contendo o usuário 7 na equipe e notificação criada para ele

#### Scenario: Adição duplicada
- **WHEN** `POST /projetos/10/equipe` com `usuarioId` de um profissional já presente na equipe
- **THEN** sistema retorna `409 Conflict` indicando que o profissional já integra a equipe

#### Scenario: Climbe remove profissional da equipe do projeto
- **WHEN** `DELETE /projetos/10/equipe/7` com contrato 10 com `dataConfirmacao != null`, `elencoFinalizadoEm == null` e usuário 7 na equipe
- **THEN** sistema retorna `200 OK` com o usuário 7 removido e notificação criada para o usuário 7

#### Scenario: Remoção de membro inexistente na equipe
- **WHEN** `DELETE /projetos/10/equipe/7` com usuário 7 ausente da equipe
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Ajuste em projeto com elenco finalizado
- **WHEN** `POST /projetos/10/equipe` ou `DELETE /projetos/10/equipe/{usuarioId}` com contrato com `elencoFinalizadoEm != null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Empresa cliente não pode ajustar equipe
- **WHEN** `POST /projetos/10/equipe` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe finaliza o elenco do projeto

O sistema SHALL disponibilizar `POST /projetos/{id}/elenco/finalizar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, sem body. A operação SHALL ser permitida somente quando:

- O contrato tiver `dataConfirmacao != null`; else `409 Conflict`.
- O contrato tiver `elencoFinalizadoEm == null`; else `409 Conflict`.
- O contrato tiver `profissionalResponsavel != null` e `equipe.size() >= 1`; else `409 Conflict`.

Ao finalizar, o sistema SHALL gravar `Contrato.elencoFinalizadoEm = LocalDateTime.now()`, disparar **backup** de cada `Planilha` vinculada ao contrato (best-effort: falhas são registradas em `PlanilhaBackup` com `status=FALHA` mas não impedem a finalização) e notificar a empresa cliente, o `profissionalResponsavel` e cada membro da `equipe` com `tipo=PROJETO_ELENCO_FINALIZADO`. O endpoint SHALL retornar `200 OK` com `ProjetoResponse` atualizado e um campo adicional `backupsExecutados: List<PlanilhaBackupResponse>` com o resultado de cada backup desta chamada.

#### Scenario: Climbe finaliza elenco com planilhas e backup bem-sucedido
- **WHEN** `POST /projetos/10/elenco/finalizar` com contrato confirmado, responsável definido, equipe com 2 membros e 1 planilha vinculada cuja cópia no Google Sheets é bem-sucedida
- **THEN** sistema retorna `200 OK` com `elencoFinalizadoEm` preenchido, `backupsExecutados` com 1 entrada `status=SUCESSO`; notificações criadas para empresa, responsável e cada membro da equipe

#### Scenario: Finalização com backup parcialmente falhando
- **WHEN** `POST /projetos/10/elenco/finalizar` com 2 planilhas, sendo uma com cópia falhada na Google API
- **THEN** sistema retorna `200 OK` com `elencoFinalizadoEm` preenchido, `backupsExecutados` com 2 entradas (uma `SUCESSO`, uma `FALHA` com `mensagemErro` populado)

#### Scenario: Finalização sem planilhas
- **WHEN** `POST /projetos/10/elenco/finalizar` com contrato sem planilhas vinculadas
- **THEN** sistema retorna `200 OK` com `elencoFinalizadoEm` preenchido e `backupsExecutados = []`

#### Scenario: Re-finalização
- **WHEN** `POST /projetos/10/elenco/finalizar` em contrato já com `elencoFinalizadoEm != null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Finalização em contrato não confirmado
- **WHEN** `POST /projetos/10/elenco/finalizar` com `dataConfirmacao == null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Finalização sem profissional responsável
- **WHEN** `POST /projetos/10/elenco/finalizar` com contrato sem `profissionalResponsavel`
- **THEN** sistema retorna `409 Conflict` indicando que o profissional responsável é obrigatório

#### Scenario: Finalização com equipe vazia
- **WHEN** `POST /projetos/10/elenco/finalizar` com equipe vazia
- **THEN** sistema retorna `409 Conflict` indicando que a equipe não pode estar vazia

#### Scenario: Empresa cliente não pode finalizar
- **WHEN** `POST /projetos/10/elenco/finalizar` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: ProjetoResponse expõe marcos do passo 6

O DTO `ProjetoResponse` SHALL incluir os campos `elencoFinalizadoEm` (LocalDateTime, nullable) e `dataLiberacaoFerramentas` (LocalDateTime, nullable), refletindo o estado atual dos marcos do passo 6. Esses campos SHALL ser visíveis para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` da equipe e `ROLE_EMPRESA` dona do contrato.

#### Scenario: Empresa consulta projeto e vê marcos
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona, projeto com `elencoFinalizadoEm = 2026-05-26T10:00` e `dataLiberacaoFerramentas = null`
- **THEN** sistema retorna `200 OK` com `elencoFinalizadoEm = 2026-05-26T10:00:00` e `dataLiberacaoFerramentas = null`

#### Scenario: Funcionário da equipe consulta projeto e vê marcos
- **WHEN** `GET /projetos/10` com token `ROLE_FUNCIONARIO` membro da equipe
- **THEN** sistema retorna `200 OK` com os campos `elencoFinalizadoEm` e `dataLiberacaoFerramentas` populados conforme o estado atual
