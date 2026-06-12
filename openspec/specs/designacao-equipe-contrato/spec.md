# designacao-equipe-contrato Specification

## Purpose
TBD - created by archiving change topico-3-contrato. Update Purpose after archive.
## Requirements
### Requirement: Designação do profissional responsável
O sistema SHALL disponibilizar `PUT /contratos/{id}/responsavel` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo no body o `usuarioId` do profissional responsável principal pelo trabalho do contrato. O `usuarioId` SHALL referenciar um `Usuario` da Climbe existente. A designação SHALL ser permitida somente quando o contrato estiver em status `RASCUNHO` ou `RECUSADO`. Ao designar, o sistema SHALL registrar notificação para o profissional designado.

#### Scenario: Climbe designa profissional responsável
- **WHEN** `PUT /contratos/1/responsavel` com body `{ "usuarioId": 5 }` e contrato 1 em status `RASCUNHO`
- **THEN** sistema retorna `200 OK` com o contrato exibindo o profissional responsável e notificação criada para o usuário 5

#### Scenario: Troca do profissional responsável
- **WHEN** `PUT /contratos/1/responsavel` com novo `usuarioId` e contrato 1 que já possui responsável
- **THEN** sistema retorna `200 OK` com o contrato exibindo o novo profissional responsável

#### Scenario: Designação com usuário inexistente
- **WHEN** `PUT /contratos/1/responsavel` com `usuarioId` que não corresponde a nenhum `Usuario`
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Tentativa de designar responsável em contrato não editável
- **WHEN** `PUT /contratos/1/responsavel` com contrato 1 em status `ENVIADO`
- **THEN** sistema retorna `409 Conflict` indicando que a designação não é permitida nesse status

#### Scenario: Empresa cliente não pode designar responsável
- **WHEN** `PUT /contratos/1/responsavel` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Gestão do elenco de profissionais da equipe
O sistema SHALL disponibilizar `POST /contratos/{id}/equipe` para adicionar um profissional ao elenco da equipe do contrato e `DELETE /contratos/{id}/equipe/{usuarioId}` para removê-lo, ambos para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`. As operações SHALL ser permitidas somente quando o contrato estiver em status `RASCUNHO` ou `RECUSADO`. Cada profissional SHALL constar no máximo uma vez na equipe. Ao adicionar um profissional, o sistema SHALL registrar notificação para o profissional adicionado.

#### Scenario: Climbe adiciona profissional à equipe
- **WHEN** `POST /contratos/1/equipe` com body `{ "usuarioId": 7 }` e contrato 1 em status `RASCUNHO`
- **THEN** sistema retorna `200 OK` com o usuário 7 incluído na equipe e notificação criada para ele

#### Scenario: Adição de profissional já presente na equipe
- **WHEN** `POST /contratos/1/equipe` com `usuarioId` de um profissional já presente na equipe
- **THEN** sistema retorna `409 Conflict` indicando que o profissional já integra a equipe

#### Scenario: Climbe remove profissional da equipe
- **WHEN** `DELETE /contratos/1/equipe/7` com contrato 1 em status `RASCUNHO` e usuário 7 na equipe
- **THEN** sistema retorna `200 OK` com o usuário 7 removido da equipe

#### Scenario: Tentativa de alterar equipe em contrato não editável
- **WHEN** `POST /contratos/1/equipe` com contrato 1 em status `APROVADO`
- **THEN** sistema retorna `409 Conflict` indicando que a equipe não pode ser alterada nesse status

### Requirement: Consulta da equipe do contrato
O sistema SHALL disponibilizar `GET /contratos/{id}/equipe` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, retornando o profissional responsável e a lista de profissionais que integram o elenco do contrato.

#### Scenario: Climbe consulta a equipe do contrato
- **WHEN** `GET /contratos/1/equipe` com token FUNCIONARIO e contrato 1 com responsável e equipe definidos
- **THEN** sistema retorna `200 OK` com o profissional responsável e a lista de profissionais da equipe

#### Scenario: Consulta de equipe de contrato sem designações
- **WHEN** `GET /contratos/1/equipe` com contrato 1 sem responsável nem equipe
- **THEN** sistema retorna `200 OK` com responsável nulo e equipe vazia

