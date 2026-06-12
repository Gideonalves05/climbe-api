## ADDED Requirements

### Requirement: Contrato carrega data de confirmação e prazo de conclusão
A entidade `Contrato` SHALL ter os campos `dataConfirmacao` (DATE, nullable) e `prazoConclusao` (DATE, nullable). Um contrato com `dataConfirmacao != null` SHALL ser considerado **confirmado** e qualificado como projeto operacional. Um contrato com `dataConfirmacao == null` SHALL ser considerado **não-confirmado** e SHALL NOT aparecer nas listagens de projetos da empresa cliente nem dos funcionários da equipe.

#### Scenario: Contrato recém-aprovado não é projeto
- **WHEN** um `Contrato` está em status `APROVADO` com `dataConfirmacao = null`
- **THEN** ele NÃO SHALL aparecer em `GET /projetos/minha-empresa` nem em `GET /projetos/minha-equipe`

#### Scenario: Contrato confirmado vira projeto
- **WHEN** um `Contrato` está em status `APROVADO` com `dataConfirmacao = 2026-05-25`
- **THEN** ele SHALL aparecer em `GET /projetos/minha-empresa` para a empresa cliente vinculada e em `GET /projetos/minha-equipe` para os membros da equipe e o profissional responsável

### Requirement: Climbe confirma o cadastro e abre o projeto
O sistema SHALL disponibilizar `PATCH /projetos/{contratoId}/confirmar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo body opcional `{ "prazoConclusao": "YYYY-MM-DD" }`. A operação SHALL ser permitida somente quando:

- O `Contrato` referenciado existir e estar em status `APROVADO` (status terminal do Tópico 3); else `409 Conflict`.
- O `CadastroEmpresa` vinculado ao contrato existir e estar em status `APROVADA` (status terminal do Tópico 4); else `409 Conflict`.
- O contrato ainda não estiver confirmado (`dataConfirmacao == null`); else `409 Conflict`.

Ao confirmar, o sistema SHALL gravar `Contrato.dataConfirmacao = LocalDate.now()` (não-sobreponível por payload) e `Contrato.prazoConclusao` com o valor recebido no body **ou**, na sua ausência, `dataConfirmacao + 30 dias`. Se o `prazoConclusao` recebido for `<= dataConfirmacao`, o sistema SHALL retornar `400 Bad Request`.

Ao confirmar, o sistema SHALL registrar notificações para: (a) a empresa cliente do contrato (`tipo=CADASTRO_CONFIRMADO`, mensagem inclui `prazoConclusao`), (b) o `profissionalResponsavel` do contrato (`tipo=PROJETO_CONFIRMADO`) se houver, e (c) cada membro da `equipe` do contrato (`tipo=PROJETO_CONFIRMADO`).

#### Scenario: Climbe confirma cadastro sem prazo no payload
- **WHEN** `PATCH /projetos/10/confirmar` por `ROLE_FUNCIONARIO` sem body, com contrato em `APROVADO`, cadastro em `APROVADA` e `dataConfirmacao == null`
- **THEN** sistema retorna `200 OK` com `dataConfirmacao = hoje`, `prazoConclusao = hoje + 30 dias`; notificações criadas para empresa cliente, responsável e equipe

#### Scenario: Climbe confirma cadastro com prazo customizado
- **WHEN** `PATCH /projetos/10/confirmar` com body `{ "prazoConclusao": "2026-08-25" }` (60 dias depois de hoje 2026-05-25)
- **THEN** sistema retorna `200 OK` com `dataConfirmacao = 2026-05-25` e `prazoConclusao = 2026-08-25`

#### Scenario: Prazo no payload é anterior à data de confirmação
- **WHEN** `PATCH /projetos/10/confirmar` com body `{ "prazoConclusao": "2026-05-20" }` em 2026-05-25
- **THEN** sistema retorna `400 Bad Request` com mensagem indicando que o prazo deve ser posterior à data de confirmação

#### Scenario: Confirmação de contrato não aprovado
- **WHEN** `PATCH /projetos/10/confirmar` com contrato em status `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Confirmação sem cadastro aprovado
- **WHEN** `PATCH /projetos/10/confirmar` com contrato em `APROVADO` mas `CadastroEmpresa` em `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict` indicando que o cadastro da empresa não está aprovado

#### Scenario: Confirmação sem cadastro existente
- **WHEN** `PATCH /projetos/10/confirmar` com contrato em `APROVADO` mas sem `CadastroEmpresa` vinculado
- **THEN** sistema retorna `409 Conflict` indicando que o cadastro da empresa não foi iniciado

#### Scenario: Re-confirmação retorna conflito
- **WHEN** `PATCH /projetos/10/confirmar` com contrato já confirmado (`dataConfirmacao != null`)
- **THEN** sistema retorna `409 Conflict` indicando que o contrato já está confirmado

#### Scenario: Empresa cliente não pode confirmar
- **WHEN** `PATCH /projetos/10/confirmar` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Climbe ajusta o prazo de conclusão de um projeto confirmado
O sistema SHALL disponibilizar `PATCH /projetos/{contratoId}/prazo` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO`, recebendo body obrigatório `{ "prazoConclusao": "YYYY-MM-DD" }`. A operação SHALL ser permitida somente quando o contrato estiver confirmado (`dataConfirmacao != null`); else `409 Conflict`. O `prazoConclusao` enviado SHALL ser `> dataConfirmacao`; else `400 Bad Request`.

Ao ajustar, o sistema SHALL sobrescrever `Contrato.prazoConclusao` e SHALL registrar notificações para a empresa cliente, o `profissionalResponsavel` e cada membro da `equipe` com `tipo=PROJETO_PRAZO_ATUALIZADO` e mensagem contendo o novo prazo.

#### Scenario: Climbe estende o prazo
- **WHEN** `PATCH /projetos/10/prazo` com body `{ "prazoConclusao": "2026-09-25" }` para contrato confirmado em 2026-05-25 com prazo atual 2026-06-24
- **THEN** sistema retorna `200 OK` com `prazoConclusao = 2026-09-25`; notificações criadas para empresa, responsável e equipe

#### Scenario: Ajuste em contrato não confirmado
- **WHEN** `PATCH /projetos/10/prazo` com contrato em `APROVADO` mas `dataConfirmacao == null`
- **THEN** sistema retorna `409 Conflict` indicando que o contrato ainda não foi confirmado

#### Scenario: Novo prazo anterior à confirmação
- **WHEN** `PATCH /projetos/10/prazo` com body `{ "prazoConclusao": "2026-05-20" }` para contrato confirmado em 2026-05-25
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Payload sem prazo
- **WHEN** `PATCH /projetos/10/prazo` sem campo `prazoConclusao`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Empresa cliente não pode ajustar prazo
- **WHEN** `PATCH /projetos/10/prazo` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`
