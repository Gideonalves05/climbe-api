## ADDED Requirements

### Requirement: Criação de reunião com empresa contratante
O sistema SHALL permitir criar uma reunião via `POST /reunioes` com os campos: `empresaId`, `titulo`, `data` (ISO 8601: yyyy-MM-dd), `hora` (HH:mm), `presencial` (boolean), `local` (opcional), `pauta` (opcional) e `participantesIds` (lista de IDs de usuários). A reunião SHALL ser criada com `status = "AGENDADA"`.

#### Scenario: Criação de reunião com dados válidos
- **WHEN** `POST /reunioes` com empresa existente, data futura, e usuários participantes válidos
- **THEN** sistema retorna `201 Created` com os dados da reunião e `status = "AGENDADA"`

#### Scenario: Criação de reunião com empresaId inexistente
- **WHEN** `POST /reunioes` com `empresaId` que não existe no banco
- **THEN** sistema retorna `404 Not Found` com mensagem `"Empresa não encontrada"`

#### Scenario: Criação de reunião sem data retorna erro
- **WHEN** `POST /reunioes` sem campo `data`
- **THEN** sistema retorna `400 Bad Request`

### Requirement: Consulta de reunião por ID
O sistema SHALL disponibilizar `GET /reunioes/{id}` retornando os dados completos da reunião, incluindo empresa e participantes.

#### Scenario: Consulta de reunião existente
- **WHEN** `GET /reunioes/1` com token válido e reunião com id=1 existe
- **THEN** sistema retorna `200 OK` com dados da reunião

#### Scenario: Consulta de reunião inexistente
- **WHEN** `GET /reunioes/999` e reunião não existe
- **THEN** sistema retorna `404 Not Found`

### Requirement: Listagem de reuniões por empresa
O sistema SHALL disponibilizar `GET /reunioes?empresaId={id}` retornando todas as reuniões de uma empresa, ordenadas por data descendente. Sem filtro, retorna todas as reuniões.

#### Scenario: Listagem filtrada por empresa
- **WHEN** `GET /reunioes?empresaId=5` com empresa existente
- **THEN** sistema retorna `200 OK` com lista de reuniões daquela empresa

### Requirement: Atualização de status da reunião
O sistema SHALL permitir atualizar o status de uma reunião via `PATCH /reunioes/{id}/status` com body `{ "status": "REALIZADA" }`. Valores válidos: `AGENDADA`, `REALIZADA`, `CANCELADA`. Apenas ADMIN e FUNCIONARIO acessam.

#### Scenario: Marcar reunião como realizada
- **WHEN** `PATCH /reunioes/1/status` com `{ "status": "REALIZADA" }` por FUNCIONARIO
- **THEN** sistema retorna `200 OK` e persiste o novo status

#### Scenario: Status inválido retorna erro
- **WHEN** `PATCH /reunioes/1/status` com `{ "status": "INVALIDO" }`
- **THEN** sistema retorna `400 Bad Request` com mensagem `"Status inválido"`
