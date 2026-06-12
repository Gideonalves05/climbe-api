## ADDED Requirements

### Requirement: Empresa cliente lista seus projetos confirmados
O sistema SHALL disponibilizar `GET /projetos/minha-empresa` para `ROLE_EMPRESA`, retornando a lista de contratos confirmados (`dataConfirmacao != null`) cuja `proposta.empresa.id` é igual ao `empresaId` do JWT, ordenados por `dataConfirmacao DESC`. Cada item SHALL ser um `ProjetoResponse` consolidado (contrato + proposta + cadastro + equipe + prazo). Contratos não-confirmados (mesmo em `APROVADO`) SHALL NOT aparecer nesta lista.

#### Scenario: Empresa lista seus projetos confirmados
- **WHEN** `GET /projetos/minha-empresa` com token `ROLE_EMPRESA` para empresa com 2 contratos confirmados e 1 em `APROVADO` não-confirmado
- **THEN** sistema retorna `200 OK` com array de 2 `ProjetoResponse` ordenados por `dataConfirmacao` DESC

#### Scenario: Empresa sem projetos confirmados
- **WHEN** `GET /projetos/minha-empresa` com token `ROLE_EMPRESA` cuja empresa não tem contratos confirmados
- **THEN** sistema retorna `200 OK` com array vazio

#### Scenario: Empresa não vê projetos de outra empresa
- **WHEN** `GET /projetos/minha-empresa` com token `ROLE_EMPRESA` da empresa A
- **THEN** sistema retorna `200 OK` apenas com projetos cuja `empresa.id` corresponde ao JWT — nunca da empresa B

#### Scenario: Funcionário não acessa endpoint da empresa
- **WHEN** `GET /projetos/minha-empresa` com token `ROLE_FUNCIONARIO`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Funcionário lista projetos onde está alocado
O sistema SHALL disponibilizar `GET /projetos/minha-equipe` para `ROLE_FUNCIONARIO`, retornando a lista de contratos confirmados (`dataConfirmacao != null`) onde o `Usuario` autenticado é o `profissionalResponsavel` **ou** está em `Contrato.equipe`, ordenados por `dataConfirmacao DESC`, sem duplicatas (um usuário pode ser ambos). `ROLE_ADMIN` também SHALL ter acesso ao endpoint e SHALL ver os contratos confirmados onde aparece como responsável ou na equipe.

#### Scenario: Funcionário lista projetos como membro da equipe
- **WHEN** `GET /projetos/minha-equipe` com token `ROLE_FUNCIONARIO` de usuário membro da equipe de 3 contratos confirmados
- **THEN** sistema retorna `200 OK` com array de 3 `ProjetoResponse`

#### Scenario: Funcionário lista projetos como responsável e equipe sem duplicação
- **WHEN** `GET /projetos/minha-equipe` para usuário que é responsável do contrato 10 e está na equipe do contrato 10 e do contrato 20
- **THEN** sistema retorna `200 OK` com 2 `ProjetoResponse` distintos (10 e 20), sem repetir o 10

#### Scenario: Funcionário não vê contratos não-confirmados
- **WHEN** `GET /projetos/minha-equipe` para usuário na equipe de um contrato `APROVADO` ainda não-confirmado
- **THEN** o contrato em questão NÃO SHALL aparecer no resultado

#### Scenario: Empresa cliente não acessa endpoint da equipe
- **WHEN** `GET /projetos/minha-equipe` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe lista todos os projetos confirmados
O sistema SHALL disponibilizar `GET /projetos` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, retornando todos os contratos confirmados, ordenados por `dataConfirmacao DESC`. Filtro opcional `?empresaId=` SHALL restringir a uma empresa específica.

#### Scenario: Climbe lista todos os projetos confirmados
- **WHEN** `GET /projetos` por `ROLE_ADMIN` com 5 contratos confirmados no sistema
- **THEN** sistema retorna `200 OK` com array de 5 `ProjetoResponse`

#### Scenario: Climbe filtra por empresa
- **WHEN** `GET /projetos?empresaId=3` por `ROLE_FUNCIONARIO`
- **THEN** sistema retorna `200 OK` apenas com projetos da empresa 3

#### Scenario: Empresa cliente não acessa listagem global
- **WHEN** `GET /projetos` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Consulta de projeto por id com visão consolidada
O sistema SHALL disponibilizar `GET /projetos/{contratoId}` para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` e `ROLE_EMPRESA`, retornando um `ProjetoResponse` consolidado contendo: id e status do contrato, `dataInicio`, `dataFim`, `dataConfirmacao`, `prazoConclusao`, `valor`, `arquivoNome` do contrato, dados resumidos da proposta (`id`, `titulo`, `arquivoNome`), dados resumidos da empresa cliente (`id`, `razaoSocial`, `nomeFantasia`, `cnpj`), dados resumidos do `CadastroEmpresa` vinculado (`id`, `status`, `dataValidacao`), e dados resumidos da equipe (`profissionalResponsavel` e lista de `equipe`, cada um com `id` e `nomeCompleto`).

O endpoint SHALL exigir contrato confirmado (`dataConfirmacao != null`); else `404 Not Found` para preservar a semântica de "projeto não existe ainda" (uniforme entre papéis). Autorização:

- `ROLE_ADMIN` SHALL acessar qualquer projeto confirmado.
- `ROLE_FUNCIONARIO` SHALL acessar somente projetos onde é responsável ou está na equipe; else `403 Forbidden`.
- `ROLE_EMPRESA` SHALL acessar somente projetos cuja `empresa.id` corresponde ao JWT; else `403 Forbidden`.

#### Scenario: Empresa cliente consulta seu projeto
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` da empresa dona do contrato 10 (confirmado)
- **THEN** sistema retorna `200 OK` com `ProjetoResponse` completo

#### Scenario: Funcionário consulta projeto onde está alocado
- **WHEN** `GET /projetos/10` com token `ROLE_FUNCIONARIO` que é membro da equipe do contrato 10
- **THEN** sistema retorna `200 OK` com `ProjetoResponse` completo

#### Scenario: Funcionário não consulta projeto onde não está alocado
- **WHEN** `GET /projetos/10` com token `ROLE_FUNCIONARIO` que não é responsável nem membro da equipe
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Empresa não consulta projeto de outra empresa
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` da empresa B (contrato é da empresa A)
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Consulta de contrato não confirmado
- **WHEN** `GET /projetos/10` com contrato em `APROVADO` mas `dataConfirmacao == null`
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Consulta de contrato inexistente
- **WHEN** `GET /projetos/9999`
- **THEN** sistema retorna `404 Not Found`
