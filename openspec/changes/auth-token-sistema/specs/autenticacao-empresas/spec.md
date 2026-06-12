## ADDED Requirements

### Requirement: Login de empresa cliente por email e senha
O sistema SHALL autenticar empresas clientes Climbe via `POST /auth/empresa/login` com email e senha. Em caso de sucesso, SHALL retornar um JWT contendo as claims `sub` (email da empresa), `id`, `tipo` = "EMPRESA", `razaoSocial` e `roles` = ["EMPRESA"]. A autenticação SHALL usar o campo `Empresa.email` como identificador.

#### Scenario: Login com credenciais válidas de empresa
- **WHEN** `POST /auth/empresa/login` com `{ "email": "contato@cliente.com", "senha": "senha123" }` e a empresa existe com senha correta
- **THEN** sistema retorna `200 OK` com body `{ "token": "<jwt>", "tipo": "EMPRESA", "razaoSocial": "Cliente Ltda" }`

#### Scenario: Login com senha incorreta de empresa
- **WHEN** `POST /auth/empresa/login` com email de empresa existente mas senha errada
- **THEN** sistema retorna `401 Unauthorized` com mensagem `"Credenciais inválidas"`

#### Scenario: Login com CNPJ de empresa não cadastrada
- **WHEN** `POST /auth/empresa/login` com email que não existe na tabela `empresas`
- **THEN** sistema retorna `401 Unauthorized` com mensagem `"Credenciais inválidas"`

### Requirement: Campo de senha na entidade Empresa
A entidade `Empresa` SHALL ter um campo `senhaHash` (VARCHAR 60) para armazenar o hash BCrypt da senha de acesso da empresa ao sistema. Este campo SHALL ser preenchido pelo admin ao cadastrar a empresa no sistema (Tópico 5 do fluxo).

#### Scenario: Empresa cadastrada sem senha não consegue login
- **WHEN** `POST /auth/empresa/login` para uma empresa que não possui `senhaHash` configurado
- **THEN** sistema retorna `401 Unauthorized`

#### Scenario: Empresa com senhaHash válido consegue login
- **WHEN** `POST /auth/empresa/login` para empresa com `senhaHash` configurado e senha correta
- **THEN** sistema retorna `200 OK` com JWT válido
