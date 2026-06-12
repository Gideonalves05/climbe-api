## ADDED Requirements

### Requirement: Criação do Documento de Proposta Comercial
O sistema SHALL permitir criar uma proposta comercial via `POST /propostas` com os campos: `empresaId`, `titulo` e `conteudo` (texto livre da proposta). O campo `usuario` (responsável pela criação) SHALL ser extraído do token JWT — não é enviado no body. A proposta SHALL ser criada com `status = "PENDENTE"` e `dataCriacao` = data atual. Apenas ADMIN e FUNCIONARIO acessam.

#### Scenario: Criação de proposta com dados válidos
- **WHEN** `POST /propostas` com `{ "empresaId": 1, "titulo": "Proposta Comercial Q2", "conteudo": "Serviços de..." }` por FUNCIONARIO autenticado
- **THEN** sistema retorna `201 Created` com os dados da proposta, incluindo `id`, `status = "PENDENTE"`, `dataCriacao` e `usuarioId` do criador

#### Scenario: Criação de proposta para empresa inexistente
- **WHEN** `POST /propostas` com `empresaId` que não existe
- **THEN** sistema retorna `404 Not Found` com mensagem `"Empresa não encontrada"`

#### Scenario: Empresa cliente não pode criar proposta
- **WHEN** `POST /propostas` com token de ROLE_EMPRESA
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Campos titulo e conteudo na entidade Proposta
A entidade `Proposta` SHALL ter os campos `titulo` (VARCHAR 255, obrigatório) e `conteudo` (TEXT, obrigatório para armazenar o texto do documento). Esses campos são preenchidos na criação e podem ser atualizados enquanto status for `PENDENTE`.

#### Scenario: Proposta criada sem conteudo retorna erro
- **WHEN** `POST /propostas` sem campo `conteudo`
- **THEN** sistema retorna `400 Bad Request`

### Requirement: Consulta de proposta por ID
O sistema SHALL disponibilizar `GET /propostas/{id}` retornando os dados completos da proposta, incluindo empresa e usuário responsável.

#### Scenario: Consulta de proposta existente
- **WHEN** `GET /propostas/1` com token de FUNCIONARIO
- **THEN** sistema retorna `200 OK` com dados completos da proposta

#### Scenario: Consulta de proposta inexistente
- **WHEN** `GET /propostas/999`
- **THEN** sistema retorna `404 Not Found`

### Requirement: Listagem de propostas por empresa
O sistema SHALL disponibilizar `GET /propostas?empresaId={id}` retornando todas as propostas de uma empresa, ordenadas por dataCriacao descendente.

#### Scenario: Listagem de propostas de uma empresa
- **WHEN** `GET /propostas?empresaId=1` com empresa existente
- **THEN** sistema retorna `200 OK` com lista de propostas

### Requirement: Notificação ao criar proposta comercial
Ao criar uma proposta comercial com sucesso, o sistema SHALL registrar uma notificação no banco para cada usuário com cargo de administração (ADM, CEO, CMO, CSO), com mensagem indicando que uma nova proposta foi criada para a empresa.

#### Scenario: Notificação criada para admins ao criar proposta
- **WHEN** proposta é criada via `POST /propostas` com sucesso
- **THEN** registros em `notificacoes` são criados para cada usuário com cargo ADM/CEO/CMO/CSO, com referência à empresa e à proposta
