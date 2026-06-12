## ADDED Requirements

### Requirement: Login de funcionário Climbe por email e senha
O sistema SHALL autenticar funcionários e administradores Climbe via `POST /auth/login` com email e senha. Em caso de sucesso, SHALL retornar um JWT contendo as claims `sub` (email), `id`, `tipo` = "USUARIO", `cargo` e `permissoes`. A senha SHALL ser validada contra o hash BCrypt armazenado em `Usuario.senhaHash`.

#### Scenario: Login com credenciais válidas
- **WHEN** `POST /auth/login` com `{ "email": "ana@climbe.com", "senha": "senha123" }` e o email existe em `usuarios` com senha correta
- **THEN** sistema retorna `200 OK` com body `{ "token": "<jwt>", "tipo": "USUARIO", "nome": "Ana Silva", "cargo": "Analista" }`

#### Scenario: Login com senha incorreta
- **WHEN** `POST /auth/login` com email existente mas senha errada
- **THEN** sistema retorna `401 Unauthorized` com mensagem `"Credenciais inválidas"`

#### Scenario: Login com email não cadastrado
- **WHEN** `POST /auth/login` com email que não existe na tabela `usuarios`
- **THEN** sistema retorna `401 Unauthorized` com mensagem `"Credenciais inválidas"`

#### Scenario: Login com campos obrigatórios ausentes
- **WHEN** `POST /auth/login` sem campo `email` ou sem campo `senha`
- **THEN** sistema retorna `400 Bad Request`

### Requirement: Distinção de perfil ADMIN vs FUNCIONARIO
O sistema SHALL atribuir role `ADMIN` ao `Usuario` cujo `Cargo.nomeCargo` seja um dos valores de administração definidos (`ADM`, `CEO`, `CMO`, `CSO`). Todos os demais cargos SHALL receber role `FUNCIONARIO`. O role SHALL ser incluído no JWT como claim `roles`.

#### Scenario: Usuário com cargo ADM recebe role ADMIN
- **WHEN** usuário com `cargo.nomeCargo = "ADM"` faz login com sucesso
- **THEN** o JWT retornado contém `"roles": ["ADMIN"]`

#### Scenario: Usuário com cargo Analista recebe role FUNCIONARIO
- **WHEN** usuário com `cargo.nomeCargo = "Analista"` faz login com sucesso
- **THEN** o JWT retornado contém `"roles": ["FUNCIONARIO"]`

### Requirement: Seed de usuários administradores iniciais
O sistema SHALL garantir, na inicialização, a existência de dois usuários administradores (os dois devs) com cargo `ADM` e senha configurada via `application.properties`. SHALL usar `CommandLineRunner` ou equivalente, criando os usuários apenas se ainda não existirem.

#### Scenario: Seed executado em banco vazio
- **WHEN** a aplicação inicia e não existe nenhum usuário com email dos admins configurados
- **THEN** dois usuários são criados com cargo `ADM`, senhas hasheadas e `situacao = "ATIVO"`

#### Scenario: Seed não duplica usuários existentes
- **WHEN** a aplicação inicia e os admins já existem no banco
- **THEN** nenhum novo registro é criado
