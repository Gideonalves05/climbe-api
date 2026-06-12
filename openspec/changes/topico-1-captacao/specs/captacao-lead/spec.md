## ADDED Requirements

### Requirement: Registro inicial de empresa interessada (lead)
O sistema SHALL permitir que um FUNCIONARIO ou ADMIN registre os dados iniciais de uma empresa interessada via `POST /captacao/leads` com os campos: `nomeFantasia`, `email` e `contato` (nome do responsável). O campo `razaoSocial` SHALL ser obrigatório apenas para diferenciação interna; `cnpj`, endereço e dados do representante ficam nulos. A empresa SHALL ser criada com `status = "LEAD"`.

#### Scenario: Registro de lead com dados mínimos válidos
- **WHEN** `POST /captacao/leads` com `{ "nomeFantasia": "Empresa X", "razaoSocial": "Empresa X Ltda", "email": "contato@x.com", "contato": "João Silva" }` por usuário autenticado com ROLE_FUNCIONARIO
- **THEN** sistema retorna `201 Created` com os dados da empresa criada, incluindo `id` e `status = "LEAD"`

#### Scenario: Registro de lead sem email retorna erro
- **WHEN** `POST /captacao/leads` sem campo `email`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Empresa não autenticada não acessa o endpoint
- **WHEN** `POST /captacao/leads` com token de ROLE_EMPRESA
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Listagem de leads
O sistema SHALL disponibilizar `GET /captacao/leads` retornando todas as empresas com `status = "LEAD"`, ordenadas pela mais recente. Apenas FUNCIONARIO e ADMIN acessam.

#### Scenario: Listar leads existentes
- **WHEN** `GET /captacao/leads` com token de FUNCIONARIO
- **THEN** sistema retorna `200 OK` com lista de empresas com `status = "LEAD"`

#### Scenario: Sem leads cadastrados retorna lista vazia
- **WHEN** `GET /captacao/leads` e não há empresas com status LEAD
- **THEN** sistema retorna `200 OK` com `[]`

### Requirement: Campo status na entidade Empresa
A entidade `Empresa` SHALL ter um campo `status` (VARCHAR 50) com os valores permitidos: `LEAD`, `EM_ANALISE`, `ATIVO`, `INATIVO`. Empresas criadas via captação recebem `status = "LEAD"`. Empresas criadas via cadastro completo (Tópico 5) recebem `status = "ATIVO"`.

#### Scenario: Empresa criada via captação tem status LEAD
- **WHEN** empresa é criada via `POST /captacao/leads`
- **THEN** o campo `status` no banco é `"LEAD"`
