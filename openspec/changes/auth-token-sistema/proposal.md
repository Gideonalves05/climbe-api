## Why

O sistema Climbe não possui nenhum mecanismo de autenticação implementado. Antes de desenvolver qualquer funcionalidade do fluxo operacional (captação, contratos, documentos), é necessário estabelecer quem pode acessar o sistema e com quais permissões — garantindo que funcionários, administradores e empresas clientes tenham acessos distintos e controlados.

## What Changes

- Adição de autenticação via JWT (geração, validação e refresh de tokens) sobre o Spring Security existente
- Endpoint de login para funcionários Climbe (`/auth/login`) — autenticação por email + senha, retorna JWT com cargo e permissões
- Endpoint de login para empresas clientes (`/auth/empresa/login`) — autenticação por email + senha, retorna JWT com identidade da empresa
- `UserDetailsService` duplo: um para `Usuario` (funcionários/adms), outro para `Empresa` (clientes)
- Filtro JWT (`JwtAuthenticationFilter`) integrado à `SecurityFilterChain`
- Seed de dados inicial: criação dos dois usuários administradores (devs) no banco
- Proteção de rotas: endpoints públicos (login) vs. endpoints protegidos por role/permissão
- Adição da dependência `jjwt` (JJWT library) no `pom.xml`

## Capabilities

### New Capabilities

- `autenticacao-usuarios`: Login de funcionários e admins Climbe via email/senha; retorna JWT com claims de cargo e permissões
- `autenticacao-empresas`: Login de empresas clientes via email/senha; retorna JWT com claims de identificação da empresa
- `jwt-tokens`: Geração, validação, parsing e refresh de tokens JWT com segredo configurável via `application.properties`
- `controle-acesso`: Configuração do `SecurityFilterChain` com regras de autorização por role (ADMIN, FUNCIONARIO, EMPRESA)

### Modified Capabilities

## Impact

- `pom.xml`: adição de `io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson`
- `src/main/java/com/climbe/api/security/`: novos pacotes para filtro JWT, serviços de token e UserDetailsService
- `src/main/java/com/climbe/api/controller/AuthController.java`: endpoints de login
- `src/main/java/com/climbe/api/config/SecurityConfig.java`: `SecurityFilterChain` configurado
- `application.properties`: propriedades `jwt.secret` e `jwt.expiration`
- Entidades já existentes `Usuario`, `Cargo`, `Permissao` e `Empresa` são usadas sem alteração estrutural