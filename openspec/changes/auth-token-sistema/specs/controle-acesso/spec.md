## ADDED Requirements

### Requirement: SecurityFilterChain com rotas públicas e protegidas
O sistema SHALL configurar um `SecurityFilterChain` que libere acesso público apenas às rotas de autenticação e documentação. Todas as demais rotas SHALL exigir autenticação válida. O filtro JWT SHALL ser registrado antes do `UsernamePasswordAuthenticationFilter`.

#### Scenario: Rota de login é acessível sem autenticação
- **WHEN** `POST /auth/login` ou `POST /auth/empresa/login` sem header `Authorization`
- **THEN** sistema processa a requisição normalmente (não retorna 401 antes de chegar ao controller)

#### Scenario: Rota protegida sem token retorna 401
- **WHEN** `GET /api/**` sem header `Authorization`
- **THEN** sistema retorna `401 Unauthorized`

#### Scenario: Swagger UI é acessível sem autenticação (ambiente dev)
- **WHEN** `GET /swagger-ui.html` sem header `Authorization`
- **THEN** sistema retorna a interface Swagger sem exigir login

### Requirement: Autorização por role nas rotas da API
O sistema SHALL controlar o acesso a endpoints futuros com base no role do principal autenticado. `ADMIN` SHALL ter acesso a todas as rotas. `FUNCIONARIO` SHALL ter acesso às rotas operacionais do fluxo Climbe. `EMPRESA` SHALL ter acesso apenas às rotas destinadas às empresas clientes.

#### Scenario: Admin acessa rota restrita a ADMIN
- **WHEN** requisição com JWT de role `ADMIN` para `GET /admin/**`
- **THEN** sistema permite o acesso

#### Scenario: Funcionário tenta acessar rota de ADMIN
- **WHEN** requisição com JWT de role `FUNCIONARIO` para `GET /admin/**`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Empresa tenta acessar rota de funcionários
- **WHEN** requisição com JWT de role `EMPRESA` para `GET /api/contratos` (rota de funcionários)
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Resposta de erro padronizada para falhas de autenticação
O sistema SHALL retornar respostas de erro em JSON para falhas de autenticação e autorização, sem redirecionar para página de login HTML (comportamento padrão do Spring Security para form login).

#### Scenario: 401 retorna JSON, não redirect HTML
- **WHEN** requisição sem token para rota protegida
- **THEN** sistema retorna `{ "error": "Não autorizado", "status": 401 }` com `Content-Type: application/json`

#### Scenario: 403 retorna JSON, não página de erro HTML
- **WHEN** usuário autenticado com role insuficiente acessa rota restrita
- **THEN** sistema retorna `{ "error": "Acesso negado", "status": 403 }` com `Content-Type: application/json`
