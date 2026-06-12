## ADDED Requirements

### Requirement: Listagem de propostas disponíveis para a empresa cliente
O sistema SHALL disponibilizar `GET /propostas/minha-empresa` para usuários com `ROLE_EMPRESA`, retornando apenas propostas vinculadas à empresa do token JWT com status `ATIVADA`, `EM_ANALISE`, `APROVADA` ou `RECUSADA`, ordenadas por `dataCriacao` descendente.

#### Scenario: Cliente lista propostas disponíveis
- **WHEN** `GET /propostas/minha-empresa` com token de ROLE_EMPRESA da empresa 1
- **THEN** sistema retorna `200 OK` com lista de propostas da empresa 1 que têm status ATIVADA, EM_ANALISE, APROVADA ou RECUSADA

#### Scenario: Cliente sem propostas ativas recebe lista vazia
- **WHEN** `GET /propostas/minha-empresa` com token de ROLE_EMPRESA e nenhuma proposta disponível
- **THEN** sistema retorna `200 OK` com lista vazia

#### Scenario: Proposta PENDENTE não aparece na listagem do cliente
- **WHEN** `GET /propostas/minha-empresa` com proposta de status PENDENTE existente para a empresa
- **THEN** proposta PENDENTE não é incluída na resposta

#### Scenario: ADMIN não pode acessar este endpoint
- **WHEN** `GET /propostas/minha-empresa` com token ROLE_ADMIN
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Download do arquivo de proposta pelo cliente
O sistema SHALL disponibilizar `GET /propostas/{id}/arquivo` para `ROLE_EMPRESA`, permitindo download do arquivo apenas se a proposta pertencer à empresa do token e tiver status `ATIVADA`, `EM_ANALISE`, `APROVADA` ou `RECUSADA`. O response SHALL ter `Content-Disposition: attachment` com o nome original do arquivo.

#### Scenario: Cliente faz download de arquivo de proposta disponível
- **WHEN** `GET /propostas/1/arquivo` com token ROLE_EMPRESA da empresa 1 e proposta 1 com status ATIVADA pertencente à empresa 1
- **THEN** sistema retorna `200 OK` com o conteúdo binário do arquivo e header `Content-Disposition: attachment; filename="<arquivoNome>"`

#### Scenario: Cliente tenta baixar arquivo de proposta de outra empresa
- **WHEN** `GET /propostas/2/arquivo` com token ROLE_EMPRESA da empresa 1, sendo proposta 2 da empresa 2
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Cliente tenta baixar arquivo de proposta PENDENTE
- **WHEN** `GET /propostas/3/arquivo` com token ROLE_EMPRESA e proposta 3 com status PENDENTE
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Empresa cliente inicia análise de proposta
O sistema SHALL disponibilizar `PATCH /propostas/{id}/iniciar-analise` para `ROLE_EMPRESA`, transitando a proposta de `ATIVADA` para `EM_ANALISE`. A proposta MUST pertencer à empresa do token.

#### Scenario: Cliente inicia análise com sucesso
- **WHEN** `PATCH /propostas/1/iniciar-analise` com token ROLE_EMPRESA da empresa 1 e proposta 1 com status ATIVADA da empresa 1
- **THEN** sistema retorna `200 OK` com proposta atualizada com status `EM_ANALISE`

#### Scenario: Tentativa de iniciar análise em proposta não-ATIVADA
- **WHEN** `PATCH /propostas/1/iniciar-analise` com proposta 1 com status `PENDENTE`
- **THEN** sistema retorna `409 Conflict` com mensagem de transição inválida

#### Scenario: Tentativa de iniciar análise em proposta de outra empresa
- **WHEN** `PATCH /propostas/2/iniciar-analise` com token ROLE_EMPRESA da empresa 1, sendo proposta 2 da empresa 2
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Empresa cliente aprova proposta
O sistema SHALL disponibilizar `PATCH /propostas/{id}/aprovar` para `ROLE_EMPRESA`, transitando a proposta de `EM_ANALISE` para `APROVADA`. A proposta MUST pertencer à empresa do token. Ao aprovar, sistema SHALL registrar notificação para todos os usuários ADMIN/FUNCIONARIO informando a aprovação.

#### Scenario: Cliente aprova proposta com sucesso
- **WHEN** `PATCH /propostas/1/aprovar` com token ROLE_EMPRESA da empresa 1 e proposta 1 com status EM_ANALISE da empresa 1
- **THEN** sistema retorna `200 OK` com proposta com status `APROVADA` e notificações criadas para ADMIN/FUNCIONARIO

#### Scenario: Tentativa de aprovar proposta não em EM_ANALISE
- **WHEN** `PATCH /propostas/1/aprovar` com proposta 1 com status ATIVADA
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Tentativa de aprovar proposta já aprovada
- **WHEN** `PATCH /propostas/1/aprovar` com proposta 1 com status APROVADA
- **THEN** sistema retorna `409 Conflict`

### Requirement: Empresa cliente recusa proposta
O sistema SHALL disponibilizar `PATCH /propostas/{id}/recusar` para `ROLE_EMPRESA`, transitando a proposta de `EM_ANALISE` para `RECUSADA`. O body pode incluir `justificativa` (texto opcional). A proposta MUST pertencer à empresa do token. Ao recusar, sistema SHALL registrar notificação para todos ADMIN/FUNCIONARIO com a justificativa, se fornecida.

#### Scenario: Cliente recusa proposta com justificativa
- **WHEN** `PATCH /propostas/1/recusar` com body `{ "justificativa": "Valores fora do orçamento" }` e proposta 1 em EM_ANALISE da empresa 1
- **THEN** sistema retorna `200 OK` com proposta com status `RECUSADA` e campo `justificativaRecusa` preenchido; notificações criadas para ADMIN/FUNCIONARIO com a justificativa

#### Scenario: Cliente recusa proposta sem justificativa
- **WHEN** `PATCH /propostas/1/recusar` com body vazio e proposta 1 em EM_ANALISE
- **THEN** sistema retorna `200 OK` com status `RECUSADA` e `justificativaRecusa` nulo

#### Scenario: Tentativa de recusar proposta não em EM_ANALISE
- **WHEN** `PATCH /propostas/1/recusar` com proposta 1 com status ATIVADA
- **THEN** sistema retorna `409 Conflict`
