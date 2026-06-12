## Context

Após o Tópico 6 (`topico-6-configuracao-elenco`), o `Contrato` tem `dataLiberacaoFerramentas != null` e está operacionalmente em execução — equipe sabe quem faz o quê, planilhas estão acessíveis, empresa cliente foi notificada da liberação. O passo 7 do Climbe.MD ("Execução e Acompanhamento") descreve a fase em que o trabalho efetivamente acontece, com **reuniões periódicas de acompanhamento** entre Climbe e a empresa cliente e **notificações em todos os eventos**.

A entidade `Reuniao` já existe desde o Tópico 1 e tem `empresa_id`, `titulo`, `data`, `hora`, `presencial`, `local`, `pauta`, `status` (AGENDADA/REALIZADA/CANCELADA) e `participantes` (ManyToMany `Usuario`). O `ReuniaoController` está sob `/reunioes`, com `@PreAuthorize("hasAnyRole('ADMIN','FUNCIONARIO')")` no nível da classe, e **não notifica a empresa cliente nem permite que ela leia** — adequado para a fase pré-contrato. O passo 7 introduz necessidades novas: vínculo com `Contrato`, visibilidade para `ROLE_EMPRESA` dona, gating "projeto em execução", e notificações a todos os envolvidos em cada transição.

**Stakeholders**: Analista chefe (`ROLE_ADMIN`) — orquestra agendamentos, pode cancelar/remover; profissional responsável e equipe (`ROLE_FUNCIONARIO`) — agendam e atualizam status; empresa cliente (`ROLE_EMPRESA`) — recebe notificações e tem visibilidade de leitura das reuniões do seu projeto.

## Goals / Non-Goals

**Goals:**
- Reutilizar a entidade `Reuniao` em vez de criar `ReuniaoAcompanhamento` separada — discriminação por `contrato_id` nullable.
- Endpoints novos sob `/projetos/{id}/reunioes` com gating de fase (`dataLiberacaoFerramentas != null`), ownership por equipe/empresa e notificações a todos os envolvidos.
- Manter os endpoints do Tópico 1 (`/reunioes`) intactos — zero mudança de comportamento para reuniões pré-contrato.
- Empresa cliente ganha leitura das reuniões do seu projeto e notificação em cada evento — implementação direta do passo 7.3.
- Transições de status explícitas (`AGENDADA → REALIZADA`, `AGENDADA → CANCELADA`), sem voltar atrás, com notificação por transição.
- Notificações best-effort (try/catch silencioso) seguindo o padrão dos Tópicos 2–6.

**Non-Goals:**
- Tipos de reunião (kickoff, retrospectiva, status semanal etc.): tudo é "reunião de acompanhamento" — sem enum dedicado.
- Recorrência automática (semanal/quinzenal): cada reunião é criada explicitamente; agendamento em lote fica fora.
- Integração com calendário externo (Google Calendar/Outlook): a Climbe operacionaliza fora do sistema.
- ATA da reunião / minutos: ATA detalhada vira artefato do Tópico 8 (relatório). O campo `pauta` continua sendo o conteúdo discursivo livre da reunião.
- Anexos por reunião (slides, planilhas específicas): planilhas são tratadas no Tópico 6; outros anexos ficam fora do escopo deste tópico.
- Reagendamento como evento separado (com auditoria do "data anterior"): `PATCH` simples sobrescreve; histórico não é persistido nesta fase.
- Gating por `dataEncerramento` (encerramento do Tópico 8): será adicionado quando o Tópico 8 for proposto/implementado — não bloqueia o Tópico 7.
- Reunião sem `Contrato.dataLiberacaoFerramentas` (projeto ainda em configuração de elenco): bloqueado por `409` — o agendamento com cliente é parte da execução, não da configuração.

## Decisions

### 1. Estender `Reuniao` com `contrato_id` opcional em vez de criar entidade nova

**Decisão**: Adicionar `Reuniao.contrato` (`@ManyToOne` para `Contrato`, nullable, sem cascade). Reuniões do Tópico 1 (pré-contrato) seguem com `contrato == null` e `empresa != null`; reuniões do Tópico 7 (acompanhamento) têm `contrato != null` e `empresa` populado a partir de `contrato.proposta.empresa` no `criar`. A tabela `reunioes` ganha uma coluna `contrato_id` nullable; FK opcional.

**Alternativa descartada**: Criar `ReuniaoAcompanhamento` separada. Descartado porque (a) duplicaria todos os campos e o status-machine; (b) o front teria que tratar duas listas; (c) `participantes` (ManyToMany) seria duplicado também. Reutilização via discriminador é mais barata e mantém a UX consistente.

**Trade-off aceito**: o `ReuniaoController` do Tópico 1 não tem filtro por `contrato_id != null` — `GET /reunioes` continua retornando todas as reuniões (incluindo as do Tópico 7) por padrão. Como esse endpoint só responde a `ADMIN`/`FUNCIONARIO`, o vazamento é interno e aceitável; quando necessário separar, o front filtra pelo campo `contratoId` na resposta. (Opcional follow-up: adicionar `?escopo=PRE_CONTRATO|ACOMPANHAMENTO` no Tópico 1; fora do escopo deste change.)

### 2. Endpoints novos sob `/projetos/{id}/reunioes`, sem tocar em `/reunioes`

**Decisão**: Criar `ProjetoReuniaoService` e adicionar métodos novos ao `ProjetoController` (mantendo a tag `Projetos`). Os endpoints do Tópico 1 (`/reunioes`) permanecem inalterados. As regras de gating (`dataLiberacaoFerramentas != null`), ownership e notificações ficam isoladas no novo serviço — o `ReuniaoService` legado não sofre alteração.

**Alternativa descartada**: Generalizar o `/reunioes` aceitando `contratoId` opcional e relaxando o gate. Descartado porque misturaria duas máquinas de transição/notificação distintas no mesmo serviço; clareza vence economia.

**Trade-off**: Dois conjuntos de endpoints para "reunião" — aceitável, espelha a separação `/contratos` (rascunho) vs `/projetos` (confirmado) já estabelecida nos Tópicos 3 e 6.

### 3. Gating por `dataLiberacaoFerramentas != null`, sem campo novo no `Contrato`

**Decisão**: A janela de agendamento é `Contrato.dataLiberacaoFerramentas != null`. Não há novo campo em `Contrato` neste tópico. Quando o Tópico 8 introduzir `dataEncerramento`, o gating será ampliado para `dataLiberacaoFerramentas != null && dataEncerramento == null` (modificação coberta no Tópico 8).

**Alternativa descartada**: Adicionar `dataEncerramento` neste tópico. Descartado porque (a) não há comportamento de encerramento até o Tópico 8; (b) introduzir um campo sem uso amplia o escopo sem ganho.

### 4. Empresa cliente ganha leitura e notificação; `EmpresaPrincipal` autorizado nos GET

**Decisão**: Os endpoints `GET /projetos/{id}/reunioes` e `GET /projetos/{id}/reunioes/{reuniaoId}` aceitam `ROLE_EMPRESA` além de `ROLE_ADMIN`/`ROLE_FUNCIONARIO`. Ownership: para `EMPRESA`, valida que o `Contrato.proposta.empresa.id == EmpresaPrincipal.id` — else `403`. Para `ADMIN`/`FUNCIONARIO`, valida que está na equipe ou é responsável (padrão dos Tópicos 5 e 6).

Os endpoints de mutação (`POST`, `PATCH`, `DELETE`) seguem exclusivos para `ADMIN`/`FUNCIONARIO`. A empresa cliente é notificada em todos os eventos, mas não pode agendar/editar/cancelar.

**Alternativa descartada**: Permitir empresa cliente solicitar reunião via `POST`. Descartado: o Climbe.MD especifica que o agendamento é feito pelo time da Climbe; pedido formal de reunião pela empresa fica fora do escopo deste tópico (poderia ser uma feature de "solicitação de agenda" futura).

### 5. Status machine restrita: `AGENDADA → REALIZADA | CANCELADA`, sem voltar

**Decisão**: O `PATCH /status` aceita apenas as transições `AGENDADA → REALIZADA` e `AGENDADA → CANCELADA`. Tentativa de transição inversa (`REALIZADA → AGENDADA`, `CANCELADA → AGENDADA`) ou movimento entre `REALIZADA` e `CANCELADA` retorna `409 Conflict`. `REALIZADA` e `CANCELADA` são estados terminais — para refazer, agenda-se outra reunião.

**Alternativa descartada**: Permitir voltar para `AGENDADA`. Descartado: o status indica que algo aconteceu (ou não), e auditoria fica mais clara se cada decisão gera notificação dedicada. Trade-off: pequeno custo operacional em casos de erro humano (cancelou por engano → cria nova) — aceitável.

### 6. `PATCH /reunioes/{reuniaoId}` exige `status == AGENDADA`

**Decisão**: Editar campos (`titulo`, `data`, `hora`, `presencial`, `local`, `pauta`, `participantesIds`) só é permitido enquanto a reunião está `AGENDADA`. Em `REALIZADA` ou `CANCELADA`, retorna `409` — esses estados são finais. `participantesIds` substitui inteiramente a lista (semântica `PUT` num campo, dentro de um `PATCH` parcial — documentado no Swagger).

**Alternativa descartada**: Permitir edição mesmo após `REALIZADA` para corrigir pauta/ata. Descartado: campo `pauta` é a programação, não a ata; ata vira artefato do Tópico 8. Editar histórico embaralha auditoria.

### 7. Notificações: tipos novos por evento

**Decisão**:

- `PROJETO_REUNIAO_AGENDADA` — emitido em `POST`. Alvos: empresa cliente, profissional responsável, cada membro da equipe **e** cada participante interno selecionado (dedupe por `usuario.id`).
- `PROJETO_REUNIAO_ATUALIZADA` — emitido em `PATCH /{id}` quando ao menos um campo mudou. Mesmos alvos.
- `PROJETO_REUNIAO_REALIZADA` — emitido em `PATCH /{id}/status` quando vai para `REALIZADA`. Alvos: empresa + responsável + equipe.
- `PROJETO_REUNIAO_CANCELADA` — emitido em `PATCH /{id}/status` quando vai para `CANCELADA` **e** em `DELETE`. Alvos: empresa + responsável + equipe + participantes internos da reunião.
- Todas best-effort (`try/catch` silencioso), reutilizando `NotificacaoRepository`. Mensagem inclui título da reunião e data/hora formatadas.

**Alternativa descartada**: Um tipo único `PROJETO_REUNIAO_EVENTO` com `subTipo` no payload. Descartado: o `Notificacao.tipo` é a chave de filtro/agregação no front; tipos discretos são mais usáveis.

### 8. `dataUltimaReuniao` computada em runtime no `ProjetoResponse`

**Decisão**: `ProjetoResponse.dataUltimaReuniao` é `LocalDateTime` derivado em runtime a partir das reuniões `AGENDADA||REALIZADA` do contrato (`max(data + hora)`; null se vazio). Não persistido em `Contrato`. A lista `reunioesAcompanhamento` é resumida (sem `pauta` longa) e ordenada por data desc.

Para `EMPRESA`, populamos `reunioesAcompanhamento` sempre que `dataLiberacaoFerramentas != null` (mesma janela em que a empresa começa a ver as ferramentas).

**Alternativa descartada**: Materializar `Contrato.dataUltimaReuniao`. Descartado: estado duplicado com risco de divergência; a lista é pequena (dezenas, no máximo).

### 9. `empresa` da `Reuniao` derivada de `Contrato.proposta.empresa`

**Decisão**: Em `POST /projetos/{id}/reunioes`, o serviço resolve `Reuniao.empresa = contrato.getProposta().getEmpresa()`. O cliente não envia `empresaId`. Isso garante consistência (empresa da reunião de acompanhamento = empresa dona do projeto) e evita ataque de spoof.

Se `Contrato.proposta == null` ou `Contrato.proposta.empresa == null`, retorna `500` (estado interno inconsistente) — não deveria ocorrer após confirmação.

**Alternativa descartada**: Aceitar `empresaId` no body e validar igualdade. Descartado: redundante, gera ponto de erro do cliente sem ganho.

### 10. Validação de data/hora futura para agendamento

**Decisão**: Em `POST` e em `PATCH` quando `data`/`hora` mudam, o serviço valida `data + hora > LocalDateTime.now()` — agendar reunião no passado retorna `400 Bad Request`. Tolerância de 1 minuto para edge cases de relógio. `REALIZADA` pode ser marcada a qualquer momento (inclusive antes da data agendada — registra que "aconteceu antes" se for o caso).

**Alternativa descartada**: Permitir agendamento no passado para "registro retroativo". Descartado: `REALIZADA` já cobre esse uso (criar reunião com data passada + marcar `REALIZADA` imediato é o fluxo retroativo correto, embora exija a `data` futura na criação; alternativa: relaxar o gate quando `participantesIds=[]` — fora do escopo).

Refinamento: se o uso retroativo for relevante, o agendamento aceita data passada quando `req.statusInicial == "REALIZADA"` no `POST` — opcional, decidir em implementação. Por ora, **bloqueia data passada** no `POST` por simplicidade.

## Risks / Trade-offs

- **Risco: `GET /reunioes` (Tópico 1) passa a mostrar também reuniões de acompanhamento** → Aceito: usuários autorizados (`ADMIN`/`FUNCIONARIO`) podem ver ambas as fases sem prejuízo. Front pode filtrar por `contratoId != null` quando precisar de granularidade.
- **Risco: spam de notificações se a equipe é grande e há muitas reuniões** → Aceito; notificações são best-effort e não bloqueiam a operação. Mitigação futura: agrupamento por dia / digest semanal — fora do escopo.
- **Risco: empresa cliente consegue listar reuniões antes da liberação de ferramentas** → Mitigação: `GET /projetos/{id}/reunioes` retorna lista vazia quando `dataLiberacaoFerramentas == null` (não há reuniões nessa fase mesmo). Não há ataque relevante.
- **Risco: cancelamento via `DELETE` perde histórico** → Mitigação: `DELETE` só permitido para `ADMIN` e apenas em `AGENDADA`. Para "cancelar" depois de iniciado, usa-se `PATCH /status → CANCELADA` (preserva o registro).
- **Risco: corrida de mudança de status (dois operadores marcam REALIZADA simultaneamente)** → Aceito; segunda chamada retornará `409` (status já é `REALIZADA`); idempotência via `current.status == novo.status` retorna `200` sem nova notificação (decisão de implementação).
- **Risco: `data + hora` armazenados como `LocalDate + LocalTime` (não Instant)** → Aceito; coerente com o resto do projeto (server single-region).
- **Trade-off: Endpoints duplicam superficialmente os de `/reunioes`** → Aceitável; gating e visibilidade diferem o suficiente para justificar a duplicação.
- **Risco: `participantesIds` referencia `Usuario` inexistente** → Validado no service via `findAllById` + diff; retorna `404` se algum não existir (mensagem com IDs faltantes).
- **Compatibilidade com Tópicos 1–6**: nenhum endpoint existente muda comportamento. `Reuniao` ganha campo opcional. `ProjetoResponse` ganha campos opcionais.
- **Migração de schema**: `ddl-auto=update` adiciona coluna `contrato_id` em `reunioes` (nullable). Sem dados de produção, sem risco.
