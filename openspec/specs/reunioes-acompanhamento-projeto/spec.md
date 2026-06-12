# reunioes-acompanhamento-projeto Specification

## Purpose
TBD - created by archiving change topico-7-execucao-acompanhamento. Update Purpose after archive.
## Requirements
### Requirement: Reuniao carrega vínculo opcional com Contrato

A entidade `Reuniao` SHALL ter o campo opcional `contrato` (`@ManyToOne` para `Contrato`, nullable). Reuniões pré-contrato (Tópico 1) SHALL manter `contrato == null` e `empresa != null`. Reuniões de acompanhamento de projeto (Tópico 7) SHALL ter `contrato != null` e `empresa` populado a partir de `contrato.proposta.empresa`. O sistema SHALL persistir a coluna `contrato_id` (nullable) na tabela `reunioes`.

#### Scenario: Reunião pré-contrato sem vínculo de contrato
- **WHEN** `POST /reunioes` (endpoint do Tópico 1) cria uma reunião informando `empresaId`
- **THEN** a `Reuniao` SHALL ser persistida com `contrato == null` e `empresa` igual à empresa informada

#### Scenario: Reunião de acompanhamento com vínculo de contrato
- **WHEN** `POST /projetos/10/reunioes` cria uma reunião de acompanhamento
- **THEN** a `Reuniao` SHALL ser persistida com `contrato.id = 10` e `empresa = contrato.proposta.empresa`

### Requirement: Climbe agenda reunião de acompanhamento de projeto em execução

O sistema SHALL disponibilizar `POST /projetos/{id}/reunioes` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` agendarem reunião de acompanhamento. A operação SHALL ser permitida somente quando o `Contrato` referenciado tiver `dataLiberacaoFerramentas != null`; else `409 Conflict` com mensagem indicando que o projeto não está em execução. O corpo SHALL aceitar `titulo` (String, opcional), `data` (LocalDate, obrigatório), `hora` (LocalTime, opcional), `presencial` (Boolean, opcional), `local` (String, opcional), `pauta` (String, opcional), `participantesIds` (`List<Integer>`, opcional). A `data` combinada com `hora` (se ausente, 00:00) SHALL ser posterior a `LocalDateTime.now()`; else `400 Bad Request`. A `Reuniao` criada SHALL ter `status="AGENDADA"` e `empresa = contrato.proposta.empresa`. Ao agendar, o sistema SHALL registrar notificação `tipo=PROJETO_REUNIAO_AGENDADA` para a empresa cliente, o profissional responsável, cada membro da equipe e cada participante interno selecionado (dedupe por `usuario.id`). O endpoint retorna `201 Created` com `ReuniaoAcompanhamentoResponse`.

#### Scenario: Climbe agenda reunião em projeto liberado
- **WHEN** `POST /projetos/10/reunioes` com body `{ "titulo": "Status semanal #1", "data": "2026-06-02", "hora": "14:00", "pauta": "Revisão das metas da semana", "participantesIds": [3, 7] }` e contrato 10 com `dataLiberacaoFerramentas != null`
- **THEN** sistema retorna `201 Created` com a reunião persistida (`contratoId=10`, `status=AGENDADA`) e cria notificações `PROJETO_REUNIAO_AGENDADA` para empresa, responsável, equipe e usuários 3 e 7 (sem duplicação)

#### Scenario: Agendamento em projeto ainda não liberado
- **WHEN** `POST /projetos/10/reunioes` com contrato 10 com `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `409 Conflict` indicando que o projeto ainda não está em execução

#### Scenario: Agendamento com data no passado
- **WHEN** `POST /projetos/10/reunioes` com `data` e `hora` cuja combinação é anterior a `LocalDateTime.now()`
- **THEN** sistema retorna `400 Bad Request` indicando que a reunião precisa estar agendada para o futuro

#### Scenario: Agendamento com participante inexistente
- **WHEN** `POST /projetos/10/reunioes` com `participantesIds: [3, 9999]` e usuário 9999 inexistente
- **THEN** sistema retorna `404 Not Found` listando os IDs de usuários não encontrados

#### Scenario: Empresa cliente não pode agendar
- **WHEN** `POST /projetos/10/reunioes` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Funcionário fora da equipe não pode agendar
- **WHEN** `POST /projetos/10/reunioes` com token `ROLE_FUNCIONARIO` que não é responsável nem membro da equipe do contrato 10
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Listagem e detalhe das reuniões de acompanhamento

O sistema SHALL disponibilizar `GET /projetos/{id}/reunioes` e `GET /projetos/{id}/reunioes/{reuniaoId}` para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` membros da equipe ou responsável e `ROLE_EMPRESA` dona do contrato. A listagem SHALL retornar apenas reuniões com `contrato.id == {id}`, ordenadas por `data desc, hora desc`. O detalhe SHALL retornar `404 Not Found` se a reunião não pertence ao projeto informado.

#### Scenario: Empresa cliente lista reuniões do seu projeto
- **WHEN** `GET /projetos/10/reunioes` com token `ROLE_EMPRESA` dona do contrato 10
- **THEN** sistema retorna `200 OK` com a lista das reuniões de acompanhamento do projeto ordenadas por data desc

#### Scenario: Funcionário da equipe lista reuniões
- **WHEN** `GET /projetos/10/reunioes` com token `ROLE_FUNCIONARIO` membro da equipe do contrato 10
- **THEN** sistema retorna `200 OK` com a lista completa das reuniões de acompanhamento

#### Scenario: Empresa cliente acessa reunião de outro projeto
- **WHEN** `GET /projetos/10/reunioes` com token `ROLE_EMPRESA` dona de outro contrato
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Detalhe de reunião não pertencente ao projeto
- **WHEN** `GET /projetos/10/reunioes/99` em que a reunião 99 não tem `contrato.id = 10`
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Listagem em projeto não liberado retorna vazia
- **WHEN** `GET /projetos/10/reunioes` com contrato 10 com `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `200 OK` com lista vazia

### Requirement: Climbe edita reunião de acompanhamento agendada

O sistema SHALL disponibilizar `PATCH /projetos/{id}/reunioes/{reuniaoId}` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` (responsável ou membro da equipe) atualizarem campos da reunião. A operação SHALL ser permitida somente quando `Reuniao.status == "AGENDADA"`; else `409 Conflict`. O corpo SHALL aceitar `titulo`, `data`, `hora`, `presencial`, `local`, `pauta`, `participantesIds`, todos opcionais; campos ausentes SHALL preservar o valor atual. O campo `participantesIds`, quando presente, SHALL substituir integralmente a lista de participantes. Se `data` ou `hora` mudarem, a combinação resultante SHALL ser maior que `LocalDateTime.now()`; else `400`. Ao atualizar, se ao menos um campo mudou, o sistema SHALL registrar notificação `PROJETO_REUNIAO_ATUALIZADA` para empresa cliente, responsável, equipe e participantes da reunião resultante.

#### Scenario: Climbe move data da reunião agendada
- **WHEN** `PATCH /projetos/10/reunioes/45` com body `{ "data": "2026-06-09", "hora": "15:30" }` e reunião 45 com `status=AGENDADA`
- **THEN** sistema retorna `200 OK` com a reunião atualizada e notifica `PROJETO_REUNIAO_ATUALIZADA` para empresa, responsável, equipe e participantes

#### Scenario: Edição sem mudança efetiva não dispara notificação
- **WHEN** `PATCH /projetos/10/reunioes/45` com body que repete os valores atuais
- **THEN** sistema retorna `200 OK` com a reunião inalterada e **não** registra notificação

#### Scenario: Edição de reunião realizada
- **WHEN** `PATCH /projetos/10/reunioes/45` em reunião com `status=REALIZADA`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Edição de reunião cancelada
- **WHEN** `PATCH /projetos/10/reunioes/45` em reunião com `status=CANCELADA`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Empresa cliente não pode editar
- **WHEN** `PATCH /projetos/10/reunioes/45` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Transição de status da reunião de acompanhamento

O sistema SHALL disponibilizar `PATCH /projetos/{id}/reunioes/{reuniaoId}/status` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` (responsável ou membro da equipe) atualizarem o status. Transições válidas SHALL ser `AGENDADA → REALIZADA` e `AGENDADA → CANCELADA`. Qualquer outra transição SHALL retornar `409 Conflict`. Se `novoStatus == statusAtual`, o sistema SHALL retornar `200 OK` sem notificar (idempotência). Em transição válida, o sistema SHALL registrar notificação `PROJETO_REUNIAO_REALIZADA` (quando `→ REALIZADA`) ou `PROJETO_REUNIAO_CANCELADA` (quando `→ CANCELADA`) para empresa cliente, responsável e equipe.

#### Scenario: Marcar reunião como realizada
- **WHEN** `PATCH /projetos/10/reunioes/45/status` com body `{ "status": "REALIZADA" }` e reunião 45 em `AGENDADA`
- **THEN** sistema retorna `200 OK` com `status=REALIZADA` e notifica `PROJETO_REUNIAO_REALIZADA` para empresa, responsável e equipe

#### Scenario: Cancelar reunião agendada
- **WHEN** `PATCH /projetos/10/reunioes/45/status` com body `{ "status": "CANCELADA" }` e reunião 45 em `AGENDADA`
- **THEN** sistema retorna `200 OK` com `status=CANCELADA` e notifica `PROJETO_REUNIAO_CANCELADA` para empresa, responsável, equipe e participantes

#### Scenario: Transição inválida REALIZADA → AGENDADA
- **WHEN** `PATCH /projetos/10/reunioes/45/status` com body `{ "status": "AGENDADA" }` e reunião em `REALIZADA`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Transição inválida CANCELADA → REALIZADA
- **WHEN** `PATCH /projetos/10/reunioes/45/status` com body `{ "status": "REALIZADA" }` e reunião em `CANCELADA`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Status idempotente
- **WHEN** `PATCH /projetos/10/reunioes/45/status` com body `{ "status": "REALIZADA" }` e reunião já em `REALIZADA`
- **THEN** sistema retorna `200 OK` sem alterar a reunião e sem registrar nova notificação

#### Scenario: Status inválido
- **WHEN** `PATCH /projetos/10/reunioes/45/status` com body `{ "status": "PENDENTE" }`
- **THEN** sistema retorna `400 Bad Request` indicando que o status deve ser AGENDADA, REALIZADA ou CANCELADA

### Requirement: Climbe remove reunião agendada

O sistema SHALL disponibilizar `DELETE /projetos/{id}/reunioes/{reuniaoId}` exclusivo para `ROLE_ADMIN`. A operação SHALL ser permitida somente quando `Reuniao.status == "AGENDADA"`; else `409 Conflict`. Ao remover, o sistema SHALL excluir a reunião e registrar notificação `PROJETO_REUNIAO_CANCELADA` para empresa cliente, responsável, equipe e participantes. Retorna `204 No Content`.

#### Scenario: Admin remove reunião agendada
- **WHEN** `DELETE /projetos/10/reunioes/45` com token `ROLE_ADMIN` e reunião 45 em `AGENDADA`
- **THEN** sistema retorna `204 No Content`, deleta a reunião e notifica `PROJETO_REUNIAO_CANCELADA`

#### Scenario: Funcionário tenta remover reunião
- **WHEN** `DELETE /projetos/10/reunioes/45` com token `ROLE_FUNCIONARIO`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Remoção de reunião realizada
- **WHEN** `DELETE /projetos/10/reunioes/45` em reunião com `status=REALIZADA`
- **THEN** sistema retorna `409 Conflict` (use cancelamento via status para preservar histórico)

#### Scenario: Remoção de reunião cancelada
- **WHEN** `DELETE /projetos/10/reunioes/45` em reunião com `status=CANCELADA`
- **THEN** sistema retorna `409 Conflict`

### Requirement: ProjetoResponse expõe reuniões de acompanhamento

O DTO `ProjetoResponse` SHALL incluir `dataUltimaReuniao` (LocalDateTime, nullable; derivado em runtime como max(data+hora) das reuniões com `status ∈ {AGENDADA, REALIZADA}` vinculadas ao contrato) e `reunioesAcompanhamento` (`List<ReuniaoAcompanhamentoResumoResponse>`, ordenada por data desc). A lista SHALL ser populada para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` membros da equipe ou responsável, e `ROLE_EMPRESA` dona do contrato; outros callers verão lista vazia ou serão bloqueados pelo controller.

#### Scenario: Empresa cliente consulta projeto e vê reuniões
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona e projeto com 3 reuniões de acompanhamento (1 REALIZADA, 1 AGENDADA, 1 CANCELADA)
- **THEN** sistema retorna `200 OK` com `reunioesAcompanhamento` contendo as 3 entradas (resumo: id, título, data, hora, status) ordenadas por data desc, e `dataUltimaReuniao` igual ao max(data+hora) entre AGENDADA e REALIZADA

#### Scenario: Projeto sem reuniões
- **WHEN** `GET /projetos/10` com projeto sem reuniões de acompanhamento
- **THEN** sistema retorna `200 OK` com `reunioesAcompanhamento = []` e `dataUltimaReuniao = null`

