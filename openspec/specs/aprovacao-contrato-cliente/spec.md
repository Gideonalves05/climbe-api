# aprovacao-contrato-cliente Specification

## Purpose
TBD - created by archiving change topico-3-contrato. Update Purpose after archive.
## Requirements
### Requirement: Empresa cliente consulta seus contratos
O sistema SHALL disponibilizar `GET /contratos/minha-empresa` para `ROLE_EMPRESA`, retornando os contratos cuja proposta pertence à empresa autenticada, em status `ENVIADO`, `EM_ANALISE`, `APROVADO` ou `RECUSADO`. A empresa SHALL ser identificada pelo `empresaId` extraído do JWT, sem aceitar `empresaId` como parâmetro do request.

#### Scenario: Empresa cliente lista contratos visíveis
- **WHEN** `GET /contratos/minha-empresa` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `200 OK` com os contratos da empresa em status `ENVIADO`, `EM_ANALISE`, `APROVADO` ou `RECUSADO`

#### Scenario: Contratos em rascunho não aparecem para a empresa
- **WHEN** `GET /contratos/minha-empresa` com token `ROLE_EMPRESA` e a empresa possui um contrato em status `RASCUNHO`
- **THEN** sistema retorna `200 OK` e o contrato em `RASCUNHO` NÃO consta na lista

#### Scenario: Empresa cliente não acessa contrato de outra empresa
- **WHEN** `GET /contratos/{id}` com token `ROLE_EMPRESA` para um contrato de empresa diferente
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Empresa cliente inicia análise do contrato
O sistema SHALL disponibilizar `PATCH /contratos/{id}/iniciar-analise` para `ROLE_EMPRESA`, transitando o contrato de `ENVIADO` para `EM_ANALISE`. A operação SHALL ser permitida somente para contratos da empresa autenticada.

#### Scenario: Empresa cliente inicia análise
- **WHEN** `PATCH /contratos/1/iniciar-analise` com token `ROLE_EMPRESA` da empresa vinculada e contrato 1 em status `ENVIADO`
- **THEN** sistema retorna `200 OK` com o contrato em status `EM_ANALISE`

#### Scenario: Tentativa de iniciar análise de contrato não enviado
- **WHEN** `PATCH /contratos/1/iniciar-analise` com contrato 1 em status `RASCUNHO`
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

#### Scenario: Empresa cliente não inicia análise de contrato de outra empresa
- **WHEN** `PATCH /contratos/1/iniciar-analise` com token `ROLE_EMPRESA` de empresa diferente da vinculada
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Empresa cliente aprova o contrato
O sistema SHALL disponibilizar `PATCH /contratos/{id}/aprovar` para `ROLE_EMPRESA`, transitando o contrato de `EM_ANALISE` para `APROVADO`. A operação SHALL ser permitida somente para contratos da empresa autenticada. Ao aprovar, o sistema SHALL registrar notificação para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` e para o profissional responsável. O status `APROVADO` é terminal e marca o ponto de partida do Tópico 4.

#### Scenario: Empresa cliente aprova contrato em análise
- **WHEN** `PATCH /contratos/1/aprovar` com token `ROLE_EMPRESA` da empresa vinculada e contrato 1 em status `EM_ANALISE`
- **THEN** sistema retorna `200 OK` com o contrato em status `APROVADO` e notificações criadas para a Climbe e para o profissional responsável

#### Scenario: Tentativa de aprovar contrato não em análise
- **WHEN** `PATCH /contratos/1/aprovar` com contrato 1 em status `ENVIADO`
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

#### Scenario: Contrato aprovado não pode ser alterado
- **WHEN** qualquer transição (`enviar`, `cancelar`, `recusar`, edição) é solicitada sobre um contrato em status `APROVADO`
- **THEN** sistema retorna `409 Conflict` indicando que `APROVADO` é um estado terminal

### Requirement: Empresa cliente recusa o contrato
O sistema SHALL disponibilizar `PATCH /contratos/{id}/recusar` para `ROLE_EMPRESA`, transitando o contrato de `EM_ANALISE` para `RECUSADO`, com body opcional contendo `justificativa`. A operação SHALL ser permitida somente para contratos da empresa autenticada. A `justificativa` SHALL ser persistida em `justificativaRecusa`. Ao recusar, o sistema SHALL registrar notificação para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` com a justificativa, quando fornecida.

#### Scenario: Empresa cliente recusa contrato com justificativa
- **WHEN** `PATCH /contratos/1/recusar` com body `{ "justificativa": "Prazo inviável" }` e contrato 1 em status `EM_ANALISE`
- **THEN** sistema retorna `200 OK` com o contrato em status `RECUSADO`, `justificativaRecusa` persistida e notificação criada para a Climbe

#### Scenario: Empresa cliente recusa contrato sem justificativa
- **WHEN** `PATCH /contratos/1/recusar` sem body e contrato 1 em status `EM_ANALISE`
- **THEN** sistema retorna `200 OK` com o contrato em status `RECUSADO`

#### Scenario: Tentativa de recusar contrato não em análise
- **WHEN** `PATCH /contratos/1/recusar` com contrato 1 em status `APROVADO`
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

