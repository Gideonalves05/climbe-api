## ADDED Requirements

### Requirement: Climbe ativa proposta
O sistema SHALL disponibilizar `PATCH /propostas/{id}/ativar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, transitando a proposta de `PENDENTE` para `ATIVADA`. Ao ativar, sistema SHALL registrar notificação para usuários da empresa vinculada, informando que uma proposta está disponível para análise.

#### Scenario: Climbe ativa proposta com sucesso
- **WHEN** `PATCH /propostas/1/ativar` com token FUNCIONARIO e proposta 1 com status PENDENTE
- **THEN** sistema retorna `200 OK` com proposta com status `ATIVADA` e notificações criadas para usuários da empresa vinculada

#### Scenario: Tentativa de ativar proposta não-PENDENTE
- **WHEN** `PATCH /propostas/1/ativar` com proposta 1 com status ATIVADA
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

#### Scenario: Empresa cliente não pode ativar proposta
- **WHEN** `PATCH /propostas/1/ativar` com token ROLE_EMPRESA
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe inativa proposta
O sistema SHALL disponibilizar `PATCH /propostas/{id}/inativar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, transitando a proposta de `PENDENTE`, `ATIVADA`, `EM_ANALISE` ou `RECUSADA` para `INATIVADA`. Proposta com status `APROVADA` NÃO SHALL ser inativada.

#### Scenario: Climbe inativa proposta PENDENTE
- **WHEN** `PATCH /propostas/1/inativar` com proposta 1 com status PENDENTE
- **THEN** sistema retorna `200 OK` com proposta com status `INATIVADA`

#### Scenario: Climbe inativa proposta EM_ANALISE
- **WHEN** `PATCH /propostas/1/inativar` com proposta 1 com status EM_ANALISE
- **THEN** sistema retorna `200 OK` com proposta com status `INATIVADA`

#### Scenario: Tentativa de inativar proposta APROVADA
- **WHEN** `PATCH /propostas/1/inativar` com proposta 1 com status APROVADA
- **THEN** sistema retorna `409 Conflict` com mensagem indicando que proposta aprovada não pode ser inativada

### Requirement: Climbe edita proposta
O sistema SHALL disponibilizar `PUT /propostas/{id}` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, permitindo atualizar `titulo` e/ou substituir o arquivo da proposta, somente quando o status for `PENDENTE` ou `INATIVADA`. O request SHALL ser multipart/form-data com campos `titulo` (opcional) e `arquivo` (opcional). Ao substituir arquivo, o arquivo anterior SHALL ser deletado do filesystem.

#### Scenario: Climbe edita titulo de proposta PENDENTE
- **WHEN** `PUT /propostas/1` multipart com campo `titulo = "Nova Proposta Q3"` e proposta 1 com status PENDENTE
- **THEN** sistema retorna `200 OK` com proposta atualizada com novo `titulo`

#### Scenario: Climbe substitui arquivo de proposta INATIVADA
- **WHEN** `PUT /propostas/1` multipart com campo `arquivo` contendo novo PDF e proposta 1 com status INATIVADA
- **THEN** sistema retorna `200 OK` com `arquivoNome` atualizado e arquivo anterior removido do disco

#### Scenario: Tentativa de editar proposta ATIVADA
- **WHEN** `PUT /propostas/1` com proposta 1 com status ATIVADA
- **THEN** sistema retorna `409 Conflict` com mensagem indicando que proposta ativada não pode ser editada

#### Scenario: Tentativa de editar proposta APROVADA
- **WHEN** `PUT /propostas/1` com proposta 1 com status APROVADA
- **THEN** sistema retorna `409 Conflict`

### Requirement: Upload de arquivo ao criar proposta
O endpoint `POST /propostas` SHALL aceitar `multipart/form-data` com campos `empresaId` (obrigatório), `titulo` (obrigatório) e `arquivo` (obrigatório — o arquivo da proposta). O arquivo SHALL ser salvo no filesystem e `arquivoPath` e `arquivoNome` SHALL ser persistidos na entidade. A proposta SHALL ser criada com status `PENDENTE`.

#### Scenario: Criação de proposta com arquivo válido
- **WHEN** `POST /propostas` multipart com `empresaId=1`, `titulo="Proposta Q2"` e arquivo PDF por FUNCIONARIO
- **THEN** sistema retorna `201 Created` com dados da proposta incluindo `arquivoNome`, `status = PENDENTE`, `dataCriacao` e `usuarioId`

#### Scenario: Criação de proposta sem arquivo retorna erro
- **WHEN** `POST /propostas` multipart sem campo `arquivo`
- **THEN** sistema retorna `400 Bad Request`

### Requirement: Reativação de proposta inativada para edição
O sistema SHALL permitir reativar uma proposta `INATIVADA` para o status `PENDENTE` através da edição (`PUT /propostas/{id}`), de forma que após edição a proposta volte ao ponto de partida do ciclo sem precisar de endpoint dedicado. A transição `INATIVADA → PENDENTE` ocorre implicitamente ao salvar uma edição com sucesso.

#### Scenario: Proposta editada retorna a PENDENTE
- **WHEN** `PUT /propostas/1` com proposta 1 em status INATIVADA e dados válidos
- **THEN** sistema retorna `200 OK` e proposta tem status `PENDENTE`
