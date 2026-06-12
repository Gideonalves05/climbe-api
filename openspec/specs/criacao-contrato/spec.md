# criacao-contrato Specification

## Purpose
TBD - created by archiving change topico-3-contrato. Update Purpose after archive.
## Requirements
### Requirement: Criação de contrato a partir de proposta aprovada
O sistema SHALL disponibilizar `POST /contratos` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, aceitando `multipart/form-data` com os campos `propostaId` (obrigatório), `dataInicio` (obrigatório), `dataFim` (obrigatório), `valor` (obrigatório) e `documento` (obrigatório — o arquivo do contrato). O contrato SHALL ser criado somente quando a proposta referenciada tiver status `APROVADA`. O documento SHALL ser salvo no filesystem e `arquivoPath` e `arquivoNome` SHALL ser persistidos. O contrato SHALL ser criado com status `RASCUNHO` e `dataCriacao` igual à data atual. A empresa do contrato SHALL ser derivada da proposta vinculada.

#### Scenario: Criação de contrato com proposta aprovada
- **WHEN** `POST /contratos` multipart com `propostaId` de uma proposta `APROVADA`, datas, valor e documento PDF por FUNCIONARIO
- **THEN** sistema retorna `201 Created` com o contrato em status `RASCUNHO`, `arquivoNome`, `dataCriacao` e dados da proposta vinculada

#### Scenario: Tentativa de criar contrato de proposta não aprovada
- **WHEN** `POST /contratos` com `propostaId` de uma proposta com status `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict` indicando que o contrato exige uma proposta aprovada

#### Scenario: Tentativa de criar segundo contrato para a mesma proposta
- **WHEN** `POST /contratos` com `propostaId` de uma proposta que já possui um contrato
- **THEN** sistema retorna `409 Conflict` indicando que a proposta já possui contrato

#### Scenario: Criação sem documento retorna erro
- **WHEN** `POST /contratos` multipart sem o campo `documento`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Empresa cliente não pode criar contrato
- **WHEN** `POST /contratos` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Listagem e consulta de contratos pela Climbe
O sistema SHALL disponibilizar `GET /contratos` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, retornando todos os contratos ordenados por `dataCriacao` decrescente, com filtro opcional `?propostaId=` ou `?empresaId=`. O sistema SHALL disponibilizar `GET /contratos/{id}` para consulta de um contrato específico.

#### Scenario: Climbe lista todos os contratos
- **WHEN** `GET /contratos` com token FUNCIONARIO
- **THEN** sistema retorna `200 OK` com a lista de contratos ordenada por `dataCriacao` decrescente

#### Scenario: Climbe consulta contrato por ID
- **WHEN** `GET /contratos/1` com token FUNCIONARIO e contrato 1 existente
- **THEN** sistema retorna `200 OK` com os dados do contrato, profissional responsável, equipe e proposta vinculada

#### Scenario: Consulta de contrato inexistente
- **WHEN** `GET /contratos/999` com contrato 999 inexistente
- **THEN** sistema retorna `404 Not Found`

### Requirement: Download do documento do contrato
O sistema SHALL disponibilizar `GET /contratos/{id}/documento` para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` e `ROLE_EMPRESA`, fazendo streaming do documento com `Content-Disposition: attachment`. `ROLE_EMPRESA` SHALL acessar apenas o documento de contratos da própria empresa em status `ENVIADO`, `EM_ANALISE`, `APROVADO` ou `RECUSADO`.

#### Scenario: Climbe baixa documento do contrato
- **WHEN** `GET /contratos/1/documento` com token FUNCIONARIO
- **THEN** sistema retorna `200 OK` com o arquivo e cabeçalho `Content-Disposition: attachment`

#### Scenario: Empresa cliente baixa documento de contrato visível
- **WHEN** `GET /contratos/1/documento` com token `ROLE_EMPRESA` da empresa vinculada e contrato em status `ENVIADO`
- **THEN** sistema retorna `200 OK` com o arquivo do contrato

#### Scenario: Empresa cliente não acessa documento de outra empresa
- **WHEN** `GET /contratos/1/documento` com token `ROLE_EMPRESA` de empresa diferente da vinculada ao contrato
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Edição de contrato pela Climbe
O sistema SHALL disponibilizar `PUT /contratos/{id}` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, aceitando `multipart/form-data` com `dataInicio`, `dataFim`, `valor` e/ou `documento` (todos opcionais), permitido somente quando o status for `RASCUNHO` ou `RECUSADO`. Ao substituir o documento, o arquivo anterior SHALL ser deletado do filesystem. Editar um contrato `RECUSADO` SHALL transitar seu status para `RASCUNHO`.

#### Scenario: Climbe edita valor de contrato em rascunho
- **WHEN** `PUT /contratos/1` multipart com `valor` atualizado e contrato 1 em status `RASCUNHO`
- **THEN** sistema retorna `200 OK` com o contrato atualizado

#### Scenario: Edição de contrato recusado retorna a rascunho
- **WHEN** `PUT /contratos/1` com dados válidos e contrato 1 em status `RECUSADO`
- **THEN** sistema retorna `200 OK` e o contrato passa para status `RASCUNHO`

#### Scenario: Substituição do documento remove o arquivo anterior
- **WHEN** `PUT /contratos/1` multipart com novo `documento` e contrato 1 em status `RASCUNHO`
- **THEN** sistema retorna `200 OK` com `arquivoNome` atualizado e o documento anterior removido do disco

#### Scenario: Tentativa de editar contrato enviado
- **WHEN** `PUT /contratos/1` com contrato 1 em status `ENVIADO`
- **THEN** sistema retorna `409 Conflict` indicando que o contrato não pode ser editado nesse status

### Requirement: Envio do contrato para a empresa cliente
O sistema SHALL disponibilizar `PATCH /contratos/{id}/enviar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, transitando o contrato de `RASCUNHO` para `ENVIADO`. O envio SHALL exigir que o contrato tenha `profissionalResponsavel` definido e documento anexado. Ao enviar, o sistema SHALL registrar notificação para a empresa cliente vinculada.

#### Scenario: Climbe envia contrato completo
- **WHEN** `PATCH /contratos/1/enviar` com contrato 1 em `RASCUNHO`, com profissional responsável e documento
- **THEN** sistema retorna `200 OK` com o contrato em status `ENVIADO` e notificação criada para a empresa cliente

#### Scenario: Tentativa de enviar contrato sem profissional responsável
- **WHEN** `PATCH /contratos/1/enviar` com contrato 1 sem `profissionalResponsavel`
- **THEN** sistema retorna `409 Conflict` indicando que o contrato precisa de profissional responsável antes do envio

#### Scenario: Tentativa de enviar contrato fora de RASCUNHO
- **WHEN** `PATCH /contratos/1/enviar` com contrato 1 em status `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

### Requirement: Cancelamento de contrato pela Climbe
O sistema SHALL disponibilizar `PATCH /contratos/{id}/cancelar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, transitando o contrato de `RASCUNHO`, `ENVIADO`, `EM_ANALISE` ou `RECUSADO` para `CANCELADO`. Contrato com status `APROVADO` NÃO SHALL ser cancelado.

#### Scenario: Climbe cancela contrato em rascunho
- **WHEN** `PATCH /contratos/1/cancelar` com contrato 1 em status `RASCUNHO`
- **THEN** sistema retorna `200 OK` com o contrato em status `CANCELADO`

#### Scenario: Tentativa de cancelar contrato aprovado
- **WHEN** `PATCH /contratos/1/cancelar` com contrato 1 em status `APROVADO`
- **THEN** sistema retorna `409 Conflict` indicando que contrato aprovado não pode ser cancelado

