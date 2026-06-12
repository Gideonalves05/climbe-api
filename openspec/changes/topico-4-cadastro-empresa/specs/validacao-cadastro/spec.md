## ADDED Requirements

### Requirement: Climbe valida documento individualmente
O sistema SHALL disponibilizar `PATCH /cadastros-empresa/{id}/documentos/{docId}/aprovar` e `PATCH /cadastros-empresa/{id}/documentos/{docId}/rejeitar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`. A aprovação SHALL transitar o documento de `PENDENTE` para `APROVADO`. A rejeição SHALL receber body com `motivo` (obrigatório) e transitar o documento de `PENDENTE` para `REJEITADO`, persistindo `motivoRejeicao`. Ambas as operações SHALL ser permitidas somente quando a solicitação estiver em `EM_ANALISE`. Em qualquer transição o sistema SHALL registrar o `analista` (o `Usuario` autenticado) e a `dataValidacao`, e SHALL registrar notificação para a empresa cliente sobre o resultado da validação do documento.

#### Scenario: Climbe aprova documento pendente
- **WHEN** `PATCH /cadastros-empresa/1/documentos/5/aprovar` por FUNCIONARIO com documento em `validado = PENDENTE` e solicitação em `EM_ANALISE`
- **THEN** sistema retorna `200 OK` com `validado = APROVADO`, `analista` preenchido com o funcionário autenticado e `dataValidacao` preenchida; notificação criada para a empresa cliente

#### Scenario: Climbe rejeita documento com motivo
- **WHEN** `PATCH /cadastros-empresa/1/documentos/5/rejeitar` com body `{ "motivo": "Imagem ilegível" }` e documento em `validado = PENDENTE`
- **THEN** sistema retorna `200 OK` com `validado = REJEITADO`, `motivoRejeicao = "Imagem ilegível"`, `analista` e `dataValidacao` preenchidos; notificação criada para a empresa cliente

#### Scenario: Rejeição sem motivo retorna erro
- **WHEN** `PATCH /cadastros-empresa/1/documentos/5/rejeitar` sem campo `motivo`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Validação de documento em solicitação não EM_ANALISE
- **WHEN** `PATCH /cadastros-empresa/1/documentos/5/aprovar` com solicitação em `PENDENTE_PREENCHIMENTO`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Validação de documento já validado
- **WHEN** `PATCH /cadastros-empresa/1/documentos/5/aprovar` com documento em `validado = APROVADO`
- **THEN** sistema retorna `409 Conflict` indicando que o documento já foi validado

### Requirement: Climbe aprova o cadastro completo e ativa a empresa
O sistema SHALL disponibilizar `PATCH /cadastros-empresa/{id}/aprovar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, transitando a solicitação de `EM_ANALISE` para `APROVADA`. A aprovação SHALL ser bloqueada com `409 Conflict` se houver algum documento da solicitação em status `PENDENTE` ou `REJEITADO`. Ao aprovar, o sistema SHALL registrar `dataValidacao` e `analista`, gravar `Empresa.status = ATIVO`, e registrar notificação para a empresa cliente informando a ativação.

#### Scenario: Climbe aprova cadastro com todos os documentos aprovados
- **WHEN** `PATCH /cadastros-empresa/1/aprovar` com solicitação em `EM_ANALISE` e todos os documentos em `APROVADO`
- **THEN** sistema retorna `200 OK` com a solicitação em status `APROVADA`, `Empresa.status` atualizado para `ATIVO` e notificação criada para a empresa cliente

#### Scenario: Tentativa de aprovar cadastro com documento pendente
- **WHEN** `PATCH /cadastros-empresa/1/aprovar` com algum documento em `validado = PENDENTE`
- **THEN** sistema retorna `409 Conflict` indicando que há documento sem validação

#### Scenario: Tentativa de aprovar cadastro com documento rejeitado
- **WHEN** `PATCH /cadastros-empresa/1/aprovar` com algum documento em `validado = REJEITADO`
- **THEN** sistema retorna `409 Conflict` indicando que há documento rejeitado

#### Scenario: Tentativa de aprovar solicitação não EM_ANALISE
- **WHEN** `PATCH /cadastros-empresa/1/aprovar` com solicitação em `PENDENTE_PREENCHIMENTO`
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

#### Scenario: Empresa cliente não pode aprovar cadastro
- **WHEN** `PATCH /cadastros-empresa/1/aprovar` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe recusa a solicitação com justificativa
O sistema SHALL disponibilizar `PATCH /cadastros-empresa/{id}/recusar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo body com `justificativa` (obrigatória) e transitando a solicitação de `EM_ANALISE` para `RECUSADA`. Ao recusar, o sistema SHALL persistir `justificativaRecusa`, `dataValidacao` e `analista`, manter todos os documentos previamente enviados (com seus status), e registrar notificação para a empresa cliente com a justificativa.

#### Scenario: Climbe recusa solicitação com justificativa
- **WHEN** `PATCH /cadastros-empresa/1/recusar` com body `{ "justificativa": "Dados do representante divergentes" }` e solicitação em `EM_ANALISE`
- **THEN** sistema retorna `200 OK` com a solicitação em status `RECUSADA`, `justificativaRecusa` persistida, documentos preservados e notificação criada para a empresa cliente

#### Scenario: Recusa sem justificativa retorna erro
- **WHEN** `PATCH /cadastros-empresa/1/recusar` sem campo `justificativa`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Tentativa de recusar solicitação aprovada
- **WHEN** `PATCH /cadastros-empresa/1/recusar` com solicitação em status `APROVADA`
- **THEN** sistema retorna `409 Conflict`

### Requirement: Download autenticado de documento
O sistema SHALL disponibilizar `GET /cadastros-empresa/{id}/documentos/{docId}/arquivo` para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` e `ROLE_EMPRESA`, fazendo streaming do arquivo do documento com `Content-Disposition: attachment`. `ROLE_EMPRESA` SHALL acessar apenas documentos da própria empresa (verificada via `cadastro → contrato → proposta → empresa`).

#### Scenario: Climbe baixa documento
- **WHEN** `GET /cadastros-empresa/1/documentos/5/arquivo` com token FUNCIONARIO
- **THEN** sistema retorna `200 OK` com o arquivo e cabeçalho `Content-Disposition: attachment`

#### Scenario: Empresa cliente baixa documento próprio
- **WHEN** `GET /cadastros-empresa/1/documentos/5/arquivo` com token `ROLE_EMPRESA` da empresa vinculada
- **THEN** sistema retorna `200 OK` com o arquivo

#### Scenario: Empresa cliente não baixa documento de outra empresa
- **WHEN** `GET /cadastros-empresa/1/documentos/5/arquivo` com token `ROLE_EMPRESA` de empresa diferente
- **THEN** sistema retorna `403 Forbidden`
