## ADDED Requirements

### Requirement: Geração de JWT com claims padronizadas
O sistema SHALL gerar tokens JWT assinados com algoritmo HS256 usando segredo configurável via `jwt.secret` em `application.properties`. O token SHALL conter as claims: `sub` (email), `id` (ID do principal), `tipo` ("USUARIO" ou "EMPRESA"), `roles` (lista), e dados de identificação adicionais conforme o tipo. A expiração SHALL ser configurável via `jwt.expiration` (em milissegundos, padrão: 86400000 = 24h).

#### Scenario: Token gerado para usuário contém claims obrigatórias
- **WHEN** login bem-sucedido de `Usuario`
- **THEN** o JWT decodificado contém `sub`, `id`, `tipo = "USUARIO"`, `cargo`, `permissoes`, `roles` e `exp` válido

#### Scenario: Token gerado para empresa contém claims obrigatórias
- **WHEN** login bem-sucedido de `Empresa`
- **THEN** o JWT decodificado contém `sub`, `id`, `tipo = "EMPRESA"`, `razaoSocial`, `roles = ["EMPRESA"]` e `exp` válido

### Requirement: Validação de JWT em requisições protegidas
O `JwtAuthenticationFilter` SHALL interceptar todas as requisições com header `Authorization: Bearer <token>`. SHALL validar assinatura, expiração e integridade do token. Se válido, SHALL popular o `SecurityContextHolder` com o principal correspondente. Se inválido ou ausente, SHALL deixar a requisição continuar sem autenticação (o `SecurityFilterChain` negará o acesso conforme as regras de autorização).

#### Scenario: Requisição com token válido é autenticada
- **WHEN** `GET /api/qualquer-rota` com header `Authorization: Bearer <token-valido>`
- **THEN** `SecurityContextHolder` é populado com o principal e a requisição prossegue

#### Scenario: Requisição com token expirado é rejeitada
- **WHEN** `GET /api/qualquer-rota` com token cujo `exp` é anterior ao momento atual
- **THEN** filtro não popula `SecurityContextHolder` e a requisição recebe `401 Unauthorized`

#### Scenario: Requisição com token de assinatura inválida é rejeitada
- **WHEN** `GET /api/qualquer-rota` com token manipulado (assinatura incorreta)
- **THEN** filtro não popula `SecurityContextHolder` e a requisição recebe `401 Unauthorized`

#### Scenario: Requisição sem token em rota pública é permitida
- **WHEN** `POST /auth/login` sem header `Authorization`
- **THEN** filtro não interfere e a requisição é processada normalmente

### Requirement: Configuração do segredo via variável de ambiente
O segredo JWT SHALL ser lido de `${JWT_SECRET:climbe-secret-default}` em `application.properties` para suportar configuração por ambiente sem expor o valor real no repositório.

#### Scenario: Segredo configurado via variável de ambiente
- **WHEN** aplicação sobe com variável de ambiente `JWT_SECRET=meu-segredo-producao`
- **THEN** tokens gerados usam esse segredo e tokens gerados com outro segredo são rejeitados
