## ADDED Requirements

### Requirement: Abertura de solicitação de cadastro pela Climbe
O sistema SHALL disponibilizar `POST /cadastros-empresa` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo no body `contratoId`. A solicitação SHALL ser criada somente quando o contrato referenciado tiver status `APROVADO`. Se já existir solicitação para aquele contrato, o sistema SHALL retornar `409 Conflict`. A solicitação SHALL ser criada com status `PENDENTE_PREENCHIMENTO` e `dataCriacao` igual à data atual. Ao abrir, o sistema SHALL registrar notificação para a empresa cliente vinculada, informando que o cadastro está aberto para preenchimento.

#### Scenario: Climbe abre solicitação a partir de contrato aprovado
- **WHEN** `POST /cadastros-empresa` com `{ "contratoId": 1 }` por FUNCIONARIO e contrato 1 em status `APROVADO`
- **THEN** sistema retorna `201 Created` com a solicitação em status `PENDENTE_PREENCHIMENTO`, `dataCriacao` preenchida e notificação criada para a empresa cliente

#### Scenario: Tentativa de abrir solicitação para contrato não aprovado
- **WHEN** `POST /cadastros-empresa` com `contratoId` de contrato em status `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict` indicando que a solicitação exige contrato aprovado

#### Scenario: Tentativa de abrir segunda solicitação para o mesmo contrato
- **WHEN** `POST /cadastros-empresa` com `contratoId` de contrato que já possui solicitação
- **THEN** sistema retorna `409 Conflict` indicando que o contrato já possui solicitação

#### Scenario: Empresa cliente não pode abrir solicitação
- **WHEN** `POST /cadastros-empresa` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Listagem e consulta de solicitações pela Climbe
O sistema SHALL disponibilizar `GET /cadastros-empresa` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, retornando todas as solicitações ordenadas por `dataCriacao` decrescente, com filtros opcionais `?status=` e `?empresaId=`. O sistema SHALL disponibilizar `GET /cadastros-empresa/{id}` para consulta de uma solicitação específica.

#### Scenario: Climbe lista todas as solicitações
- **WHEN** `GET /cadastros-empresa` com token FUNCIONARIO
- **THEN** sistema retorna `200 OK` com a lista de solicitações ordenada por `dataCriacao` decrescente

#### Scenario: Climbe filtra solicitações por status
- **WHEN** `GET /cadastros-empresa?status=EM_ANALISE`
- **THEN** sistema retorna `200 OK` apenas com solicitações em status `EM_ANALISE`

#### Scenario: Climbe consulta solicitação por ID
- **WHEN** `GET /cadastros-empresa/1` com solicitação 1 existente
- **THEN** sistema retorna `200 OK` com os dados da solicitação, contrato vinculado, empresa, status e a lista de documentos enviados

### Requirement: Reabertura de solicitação recusada
O sistema SHALL disponibilizar `PATCH /cadastros-empresa/{id}/reabrir` para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` e `ROLE_EMPRESA` (apenas para sua própria solicitação), transitando a solicitação de `RECUSADA` para `PENDENTE_PREENCHIMENTO`. A reabertura SHALL preservar todos os documentos previamente enviados, mantendo seu status de validação.

#### Scenario: Empresa cliente reabre solicitação recusada
- **WHEN** `PATCH /cadastros-empresa/1/reabrir` com token `ROLE_EMPRESA` da empresa vinculada e solicitação 1 em status `RECUSADA`
- **THEN** sistema retorna `200 OK` com a solicitação em status `PENDENTE_PREENCHIMENTO` e a lista de documentos preservada

#### Scenario: Tentativa de reabrir solicitação aprovada
- **WHEN** `PATCH /cadastros-empresa/1/reabrir` com solicitação 1 em status `APROVADA`
- **THEN** sistema retorna `409 Conflict` indicando que apenas solicitações recusadas podem ser reabertas
