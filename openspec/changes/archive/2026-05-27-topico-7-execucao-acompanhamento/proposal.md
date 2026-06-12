## Why

O Tópico 6 (`topico-6-configuracao-elenco`) entrega o projeto pronto para execução: elenco travado (`elencoFinalizadoEm != null`) e ferramentas liberadas (`dataLiberacaoFerramentas != null`). O passo 7 do Climbe.MD ("Execução e Acompanhamento") cobre a fase em que o projeto está rodando de fato — o analista chefe e a equipe **agendam reuniões periódicas com o Contratante** para acompanhar o andamento, e cada agendamento/alteração/cancelamento **notifica todos os envolvidos** (empresa cliente + responsável + equipe). Hoje a entidade `Reuniao` (do Tópico 1) só conhece `empresa_id` e está limitada à fase pré-contrato (captação); não há vínculo com `Contrato`, não há autorização por equipe do projeto, e o `ReuniaoController` só aceita `ROLE_ADMIN`/`ROLE_FUNCIONARIO` e não notifica empresa cliente. O Tópico 7 adiciona o eixo de reuniões da fase de execução sem quebrar o uso do Tópico 1: estende `Reuniao` com `contrato_id` opcional e introduz endpoints novos sob `/projetos/{id}/reunioes` com gating de fase, ownership e notificações em todos os eventos.

## What Changes

- Extensão de `Reuniao` com campo opcional `contrato` (`@ManyToOne` para `Contrato`, nullable). Reuniões com `contrato == null` permanecem com a semântica do Tópico 1 (pré-contrato, vinculadas apenas à `Empresa`); reuniões com `contrato != null` são **reuniões de acompanhamento de projeto** (Tópico 7) e ficam visíveis também para a empresa cliente.
- Endpoint `POST /projetos/{id}/reunioes` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` (analista chefe, profissional responsável ou membro da equipe) agendarem reunião de acompanhamento. Pré-condição: `Contrato.dataLiberacaoFerramentas != null` (projeto em execução); else `409 Conflict`. Recebe `titulo`, `data`, `hora`, `presencial`, `local`, `pauta`, `participantesIds` (opcional — equipe interna a convocar). A `empresa` da `Reuniao` é populada automaticamente a partir de `Contrato.proposta.empresa`. Status inicial `AGENDADA`. Retorna `201 Created` com `ReuniaoAcompanhamentoResponse`. (Observação: o Tópico 8 introduzirá uma checagem adicional de "projeto não-encerrado" que se somará a esta pré-condição.)
- Endpoint `GET /projetos/{id}/reunioes` para listar reuniões de acompanhamento do projeto, ordenadas por data desc. Visível a `ROLE_ADMIN`/`ROLE_FUNCIONARIO` da equipe **e** à `ROLE_EMPRESA` dona do contrato.
- Endpoint `GET /projetos/{id}/reunioes/{reuniaoId}` para detalhe individual. Mesma matriz de visibilidade. `404 Not Found` se a reunião não pertence ao projeto.
- Endpoint `PATCH /projetos/{id}/reunioes/{reuniaoId}` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` ajustarem campos da reunião (`titulo`, `data`, `hora`, `presencial`, `local`, `pauta`, `participantesIds`) enquanto `status == AGENDADA`. Notifica empresa + responsável + equipe com `tipo=PROJETO_REUNIAO_ATUALIZADA`.
- Endpoint `PATCH /projetos/{id}/reunioes/{reuniaoId}/status` para mover a reunião entre `AGENDADA → REALIZADA`, `AGENDADA → CANCELADA`. Transição inversa não permitida (`409`). `REALIZADA` dispara notificação `PROJETO_REUNIAO_REALIZADA`; `CANCELADA` dispara `PROJETO_REUNIAO_CANCELADA`.
- Endpoint `DELETE /projetos/{id}/reunioes/{reuniaoId}` apenas para `ROLE_ADMIN`, e somente quando `status == AGENDADA`. Notifica empresa + equipe com `PROJETO_REUNIAO_CANCELADA` (mensagem indicando remoção).
- Notificações em todos os eventos do passo 7.3:
  - `PROJETO_REUNIAO_AGENDADA` — ao criar; alvos: empresa cliente, profissional responsável, equipe e participantes internos selecionados (dedupe).
  - `PROJETO_REUNIAO_ATUALIZADA` — ao editar campos.
  - `PROJETO_REUNIAO_REALIZADA` — ao marcar `REALIZADA`.
  - `PROJETO_REUNIAO_CANCELADA` — ao marcar `CANCELADA` ou deletar.
  - Todas best-effort (try/catch silencioso), mesmo padrão dos Tópicos 2–6.
- Endpoints do Tópico 1 (`/reunioes`) permanecem inalterados — continuam restritos a `ROLE_ADMIN`/`ROLE_FUNCIONARIO`, continuam aceitando apenas `empresaId`, e a `ReuniaoService.criarReuniao` continua criando reunião com `contrato == null` (pré-contrato).
- Inclusão de `dataUltimaReuniao` (LocalDateTime, derivado em runtime) e `reunioesAcompanhamento` (`List<ReuniaoAcompanhamentoResumoResponse>` resumida) na visão consolidada `GET /projetos/{id}` quando o caller é `ADMIN`/`FUNCIONARIO` da equipe ou `EMPRESA` dona. Sem novas colunas no `Contrato`.

## Capabilities

### New Capabilities

- `reunioes-acompanhamento-projeto`: Agendamento, edição, mudança de status, cancelamento e listagem de reuniões de acompanhamento durante a fase de execução do projeto (`dataLiberacaoFerramentas != null && dataEncerramento == null`). Inclui autorização por equipe do projeto e empresa cliente, e notificações em cada evento. Cobre os passos 7.2 e 7.3 do Climbe.MD.

### Modified Capabilities

<!-- Os Tópicos 1 e 6 ainda não foram arquivados em openspec/specs/; portanto as alterações em ProjetoResponse e a extensão de Reuniao com `contrato_id` ficam cobertas dentro de reunioes-acompanhamento-projeto. -->

## Impact

- `model/Reuniao.java`: novo campo `contrato` (`@ManyToOne @JoinColumn(name = "contrato_id")`, nullable). Reuniões pré-contrato continuam com `contrato == null`; reuniões de acompanhamento têm `contrato != null`. Sem mudança em outros campos.
- `repository/ReuniaoRepository.java`: novos métodos `List<Reuniao> findByContratoIdOrderByDataDescHoraDesc(Integer contratoId)`, `Optional<Reuniao> findByIdAndContratoId(Integer id, Integer contratoId)`.
- `service/ProjetoReuniaoService.java` (novo): orquestra criação/edição/status/cancelamento de reuniões com gating de fase (`dataLiberacaoFerramentas != null`, `dataEncerramento == null`), validação de ownership e notificações best-effort.
- `service/ProjetoService.java`: novo método auxiliar `getContratoEmExecucao(Integer id)` que valida `dataLiberacaoFerramentas != null` (`409` específico). `toResponse(...)` ganha population de `dataUltimaReuniao` e `reunioesAcompanhamento` quando o caller tem visibilidade.
- `controller/ProjetoController.java`: novos endpoints `POST/GET/PATCH/DELETE /projetos/{id}/reunioes[/{reuniaoId}][/status]` com `@PreAuthorize` e `@ApiResponse` (`200`/`201`/`204`/`400`/`403`/`404`/`409`). Tag mantida em `Projetos`.
- Novos DTOs em `dto/projeto/`:
  - `AgendarReuniaoProjetoRequest` (`String titulo`, `LocalDate data`, `LocalTime hora`, `Boolean presencial`, `String local`, `String pauta`, `List<Integer> participantesIds`).
  - `AtualizarReuniaoProjetoRequest` (mesmos campos, todos opcionais — payload `PATCH`).
  - `AtualizarStatusReuniaoRequest` (`String status` — AGENDADA/REALIZADA/CANCELADA, com transições validadas).
  - `ReuniaoAcompanhamentoResponse` (`Integer id`, `Integer contratoId`, `Integer empresaId`, `String empresaNome`, `String titulo`, `LocalDate data`, `LocalTime hora`, `Boolean presencial`, `String local`, `String pauta`, `String status`, `List<ParticipanteInfo> participantes`).
  - `ReuniaoAcompanhamentoResumoResponse` (`Integer id`, `String titulo`, `LocalDate data`, `LocalTime hora`, `String status`).
  - `ProjetoResponse` ganha `LocalDateTime dataUltimaReuniao` (computado: max(data+hora) dentre reuniões com `status=AGENDADA||REALIZADA`; null se vazio) e `List<ReuniaoAcompanhamentoResumoResponse> reunioesAcompanhamento`.
- `application.properties`: sem novas chaves.
- `config/SecurityConfig`: sem mudanças (autorização via `@PreAuthorize`).
- Reuso de `NotificacaoRepository` para notificações best-effort (mesmo padrão dos Tópicos 2–6).
- Schema (`ddl-auto=update`): adiciona coluna `contrato_id` em `reunioes`.
