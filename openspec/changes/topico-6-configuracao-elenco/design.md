## Context

Após o Tópico 5 (`topico-5-confirmacao-cadastro`), o `Contrato` está em `APROVADO` + `dataConfirmacao != null` e há um `ProjetoResponse` consolidado em `/projetos/{id}`. A equipe (`profissionalResponsavel` + `equipe`) foi definida no Tópico 3 e, por especificação do `designacao-equipe-contrato`, **só pode ser alterada em `RASCUNHO`/`RECUSADO`**. Não há, hoje, mecanismo de revisão de elenco no domínio do "projeto", nem CRUD para `Planilha` (a entidade existe com `urlGoogleSheets`/`bloqueada`/`permissaoVisualizacao` mas sem repositório, serviço ou controller). Operacionalmente, o passo 6 do Climbe.MD pede três coisas em sequência: (a) revisar/ajustar e travar o elenco para o projeto; (b) realizar cópia de segurança das planilhas vinculadas; (c) desbloquear as ferramentas para empresa cliente + equipe alocada.

O padrão arquitetural segue o já estabelecido nos Tópicos 2–5: máquina de transições explícita no service via campos da própria entidade `Contrato`, notificações best-effort, autorização via `@PreAuthorize`, ownership extraída do JWT. Diferentemente dos tópicos anteriores, este introduz **dependência externa real** (Google Sheets API via Drive `files.copy`), o que exige um boundary bem definido (interface `GoogleSheetsClient`) e bean alternativo em testes.

**Stakeholders**: Analista chefe (`ROLE_ADMIN`/`ROLE_FUNCIONARIO`) — ajusta/finaliza elenco, dispara backup, libera ferramentas; empresa cliente (`ROLE_EMPRESA`) — recebe notificações nas três transições, ganha visibilidade das planilhas pós-liberação; equipe alocada (`ROLE_FUNCIONARIO`) — recebe notificações e acesso às planilhas pós-liberação.

## Goals / Non-Goals

**Goals:**
- Modelar elenco-pós-confirmação como **fase paralela** ao estado do contrato (campos `elencoFinalizadoEm`, `dataLiberacaoFerramentas`), sem introduzir status novo em `StatusContrato`.
- Permitir ajuste do `profissionalResponsavel`/`equipe` somente no espaço entre "contrato confirmado" e "elenco finalizado" (`dataConfirmacao != null && elencoFinalizadoEm == null`); endpoints do Tópico 3 continuam exclusivos da fase pré-aprovação.
- Implementar backup real via Google Sheets API, isolado atrás de uma interface `GoogleSheetsClient` injetável (real em prod, mock em test).
- Persistir histórico de backups em `PlanilhaBackup` para auditoria; manter `Planilha` simples.
- Desbloqueio é atômico ao projeto (uma chamada libera todas as planilhas) e depende de elenco finalizado + backups bem-sucedidos.
- Reusar `Contrato.equipe`/`profissionalResponsavel` em vez de duplicar relacionamentos — a "equipe do projeto" é a mesma equipe do contrato.
- Notificações best-effort (try/catch silencioso) em cada transição, mesmo padrão dos Tópicos 2–5.

**Non-Goals:**
- Histórico de mudanças no elenco (tabela de eventos de adição/remoção): única equipe corrente, sem auditoria temporal.
- Re-bloquear ferramentas após desbloqueio: o evento é único; "fechamento" do projeto fica para o Tópico 8.
- Versionamento de planilhas (múltiplas versões "ativas" da mesma planilha): cada planilha é única; backups são cópias.
- Sincronização contínua com Google Sheets: o sistema apenas faz `copy` pontual.
- Granularidade de permissão por usuário no Google Drive: `files.copy` cria a cópia no Drive da Climbe; compartilhamento permanece manual.
- Endpoints específicos por tipo de ferramenta (pastas/documentos/contratos): documentos/contratos/proposta já têm download controlado por role nos seus controllers existentes; o "desbloqueio" deste tópico **só altera estado de planilhas** + marca a data global. Front decide o que mostrar.
- Reabrir ou desfazer `finalizar` do elenco: única finalização por projeto. Para mudanças posteriores, o ciclo seguirá para Tópico 7.
- CRUD de `Planilha` no Tópico 3 (criação durante rascunho do contrato): planilhas só podem ser cadastradas após confirmação (`dataConfirmacao != null`) — a Climbe só configura ferramentas quando o projeto vira "real".

## Decisions

### 1. Fase de configuração de elenco modelada por timestamps, não por status novo

**Decisão**: Adicionar `Contrato.elencoFinalizadoEm` (LocalDateTime, nullable) e `Contrato.dataLiberacaoFerramentas` (LocalDateTime, nullable). O status do contrato permanece `APROVADO` durante todo o Tópico 6. A janela de edição do elenco do projeto é `dataConfirmacao != null && elencoFinalizadoEm == null`. A janela de liberação é `elencoFinalizadoEm != null && dataLiberacaoFerramentas == null`.

**Alternativa descartada**: Novos status em `StatusContrato` (`EM_CONFIGURACAO`, `EM_EXECUCAO`). Descartado porque o "status" do contrato no Climbe.MD é administrativo/comercial (rascunho/aprovado/recusado) e poluí-lo com fases operacionais quebra a semântica usada pelos Tópicos 2–3 e pelos relatórios. Timestamps são mais expressivos, permitem reconstrução do ciclo e não exigem migração de enum.

### 2. Reuso do `Contrato.equipe`/`profissionalResponsavel` com novos endpoints sob `/projetos/{id}/...`

**Decisão**: Não criar `ProjetoEquipe` separado — os endpoints novos manipulam exatamente os mesmos campos da `Contrato`. Os endpoints do Tópico 3 (`/contratos/{id}/responsavel|equipe`) e os novos (`/projetos/{id}/responsavel|equipe`) têm regras de gating mutuamente exclusivas:

- Tópico 3 (`/contratos/...`): `status ∈ {RASCUNHO, RECUSADO}` (sem importar `dataConfirmacao`).
- Tópico 6 (`/projetos/...`): `dataConfirmacao != null && elencoFinalizadoEm == null` (sem importar `status`).

Como contratos confirmados estão em `APROVADO` (e nunca voltarão a `RASCUNHO`), as janelas não se sobrepõem na prática. Isso evita duplicar relacionamentos e mantém uma única fonte de verdade para "quem é a equipe deste contrato/projeto".

**Alternativa descartada**: Reusar os endpoints do Tópico 3 e relaxar a condição (`RASCUNHO/RECUSADO || dataConfirmacao != null`). Descartado porque (a) muda o contrato existente, exigindo retest e atualização do spec `designacao-equipe-contrato`; (b) confunde semântica — pre-aprovação e pós-confirmação são fases distintas com auditoria/notificação distintas. Trade-off: dois conjuntos de endpoints parecidos — aceitável por clareza.

### 3. `POST /projetos/{id}/elenco/finalizar` como gatilho composto

**Decisão**: O endpoint `POST /projetos/{id}/elenco/finalizar`:

1. Valida `dataConfirmacao != null` (else `409`) e `elencoFinalizadoEm == null` (else `409`).
2. Valida `profissionalResponsavel != null` e `equipe.size() >= 1` (else `409` — não faz sentido finalizar elenco vazio).
3. Grava `Contrato.elencoFinalizadoEm = LocalDateTime.now()`.
4. Dispara backup para **cada `Planilha` vinculada** ao contrato (chamando `PlanilhaBackupService.backupar` em cada uma, best-effort; falhas são registradas em `PlanilhaBackup` com `status=FALHA`).
5. Notifica empresa cliente + responsável + equipe (`tipo=PROJETO_ELENCO_FINALIZADO`).
6. Retorna `ProjetoResponse` com o estado atualizado **e** um campo `backupsExecutados` na resposta (List<PlanilhaBackupResponse>) só desta chamada, para o front mostrar o resultado por planilha.

Se o projeto não tem planilhas cadastradas, o passo (4) é noop e o retorno traz `backupsExecutados=[]`. O desbloqueio (`/ferramentas/desbloquear`) ainda exigirá que cada planilha tenha **pelo menos um backup `SUCESSO`**; sem planilhas, exige só que `elencoFinalizadoEm != null` (caso trivial).

**Alternativa descartada**: Separar em três endpoints (`finalizar`, `backup-todas`, `desbloquear`) sequenciais. Descartado porque o passo 6 do Climbe.MD descreve uma sequência atômica do ponto de vista do analista; bundle reduz cliques e mantém auditoria coerente. Trade-off: endpoint maior — aceitável; o `desbloquear` ainda é separado para dar controle quando backups precisam ser refeitos.

### 4. Backup real via Google Sheets API isolado por interface

**Decisão**: Definir `interface GoogleSheetsClient { CopiaResultado copiar(String urlOriginal, String nomeCopia); }` em `service/external/` e implementar com `com.google.api.services.drive.Drive` usando service account (autenticada com JSON em `climbe.google.credentials-path`). O método:

- Extrai `fileId` da URL via regex `\/d\/([a-zA-Z0-9_-]+)`.
- Chama `drive.files().copy(fileId, new File().setName(nomeCopia)).execute()`.
- Retorna `CopiaResultado` com `googleFileId`, `urlCopia` (`https://docs.google.com/spreadsheets/d/{id}`) ou erro encapsulado.
- Em prod: `@Profile("!test")`; em teste: `@Profile("test")` registra um `MockGoogleSheetsClient` configurável por test.

A `Drive` é construída uma única vez no boot via `@Configuration GoogleSheetsConfig` lendo `climbe.google.credentials-path` e `climbe.google.application-name`. Escopo: `DriveScopes.DRIVE_FILE`.

**Alternativa descartada**: Chamar a API diretamente via `WebClient`/HTTP cru. Descartado por complexidade desproporcional (auth JWT, refresh, paginação) — a biblioteca oficial resolve isso.

**Alternativa descartada**: OAuth de usuário (cada analista autentica). Descartado porque o backup precisa ser não-interativo (pode ser chamado em `finalizar`); service account é a escolha correta para automação.

### 5. `PlanilhaBackup` como fonte da verdade para "tem backup recente?"

**Decisão**: Cada chamada de backup gera um `PlanilhaBackup` (sucesso ou falha). A pré-condição para desbloquear é: `findFirstByPlanilhaIdOrderByDataBackupDesc(planilhaId).status == "SUCESSO"` para **todas** as planilhas do projeto. Não basta "existe ao menos um sucesso histórico" — se o último foi falha, considera-se que houve regressão e o analista precisa refazer.

**Alternativa descartada**: Boolean `Planilha.backupOk` sincronizado por hook. Descartado por duplicar estado já presente em `PlanilhaBackup` e gerar risco de divergência.

### 6. Desbloqueio atômico via `POST /projetos/{id}/ferramentas/desbloquear`

**Decisão**: O endpoint:

1. Valida `elencoFinalizadoEm != null` (else `409`).
2. Valida `dataLiberacaoFerramentas == null` (else `409` — já liberado).
3. Para cada `Planilha` do contrato, valida que o último `PlanilhaBackup` tem `status=SUCESSO`. Se alguma falhar nessa checagem, retorna `409` com lista das planilhas em falta. Não há liberação parcial.
4. Em uma transação: marca todas as `Planilha.bloqueada = false` e `Contrato.dataLiberacaoFerramentas = LocalDateTime.now()`.
5. Notifica empresa + responsável + equipe (`tipo=PROJETO_FERRAMENTAS_LIBERADAS`, mensagem contém quantidade de planilhas liberadas).

**Alternativa descartada**: Desbloqueio por planilha individual (`POST /projetos/{id}/planilhas/{pid}/desbloquear`). Descartado porque o passo 6.4 fala em desbloqueio das ferramentas como conjunto, e a sequência operacional fica mais clara — granularidade não traz ganho real no escopo atual.

### 7. CRUD de Planilha restrito a projetos confirmados

**Decisão**: `POST /projetos/{id}/planilhas` exige `Contrato.dataConfirmacao != null` (else `409`). Não há equivalente sob `/contratos/{id}/planilhas` no Tópico 3 — planilhas pertencem ao projeto, não ao contrato pré-aprovação. Criar com `bloqueada = true` por default. `DELETE` permitido apenas se `dataLiberacaoFerramentas == null` (depois disso, fluxo de execução pode estar usando — outra fase tratará).

**Alternativa descartada**: Permitir criação a qualquer momento. Descartado para evitar planilhas órfãs em contratos que nunca virarão projeto.

### 8. Visibilidade da empresa cliente nas planilhas

**Decisão**: `GET /projetos/{id}/planilhas` retorna a lista para `ADMIN/FUNCIONARIO` da equipe sempre; para `ROLE_EMPRESA` dona, **só após `dataLiberacaoFerramentas != null`** (else lista vazia ou `403` — escolha: lista vazia para evitar enumeração). A `Planilha.urlGoogleSheets` ainda aparece para o front montar o link, mas o compartilhamento real no Google Drive permanece responsabilidade manual (fora do escopo da API).

**Alternativa descartada**: Filtrar por `bloqueada=false` em vez de pelo `dataLiberacaoFerramentas`. Funcionalmente equivalente hoje, mas `dataLiberacaoFerramentas` é o "evento" do tópico — checar no evento é mais explícito.

### 9. `ProjetoResponse` ganha planilhas e timestamps

**Decisão**: `ProjetoResponse` ganha:

- `elencoFinalizadoEm` (LocalDateTime, nullable).
- `dataLiberacaoFerramentas` (LocalDateTime, nullable).
- `planilhas` (`List<PlanilhaResumoResponse>`) — vazio para `ROLE_EMPRESA` antes da liberação; sempre populado para `ADMIN/FUNCIONARIO`.

`PlanilhaResumoResponse` inclui `ultimoBackupEm` e `ultimoBackupStatus` (lookup via `findFirstByPlanilhaIdOrderByDataBackupDesc`) para o front mostrar prontidão do projeto sem outra chamada.

**Alternativa descartada**: Endpoint separado para os timestamps (`GET /projetos/{id}/status-elenco`). Descartado: visão consolidada já é o ponto de entrada para o projeto.

### 10. Notificações: tipos novos por evento

**Decisão**:

- `PROJETO_ELENCO_AJUSTADO` — emitido ao adicionar/remover membro ou trocar responsável pós-confirmação (notifica o afetado: novo membro / membro removido / novo responsável). Não notifica em massa para evitar ruído.
- `PROJETO_ELENCO_FINALIZADO` — emitido em `finalizar`, para empresa + responsável + cada membro da equipe.
- `PROJETO_FERRAMENTAS_LIBERADAS` — emitido em `desbloquear`, para empresa + responsável + cada membro.
- Backups não geram notificação dedicada — barulhento e o resultado já volta na resposta do endpoint que disparou.

**Alternativa descartada**: Reusar tipos do Tópico 5 (`PROJETO_*`). Descartado por confundir auditoria com transições do passo 5.

### 11. Erros da Google API são `502 Bad Gateway`

**Decisão**: Quando `GoogleSheetsClient.copiar` lança exceção (auth, quota, planilha inexistente, sem permissão na pasta de destino), o backup individual é registrado como `FALHA` com `mensagemErro` truncada em 2000 chars. O endpoint `POST /backup` retorna `502 Bad Gateway` se a chamada externa falhou (semanticamente correto: upstream errou). Em `finalizar`, falhas são silenciadas no nível do endpoint (retorna `200` com `backupsExecutados` mostrando os FALHA) — o analista usa o detalhe para refazer.

**Alternativa descartada**: `500 Internal Server Error`. Descartado: a falha é externa, não interna; `502` é mais informativo. Trade-off: alguns clientes tratam `5xx` uniformemente — aceitável.

### 12. Configuração e credenciais Google

**Decisão**: Propriedades:

- `climbe.google.credentials-path` (default: vazio em test, esperado no prod) — caminho do JSON da service account.
- `climbe.google.application-name=Climbe API`.
- `climbe.google.copy-folder-id` (opcional) — pasta no Drive onde as cópias são colocadas; se vazio, cópia fica na raiz da service account.

`GoogleSheetsConfig` cria os beans `GoogleCredentials`, `Drive` e `GoogleSheetsClient` somente quando `climbe.google.credentials-path` não-vazio; com vazio, registra um `NoopGoogleSheetsClient` que retorna `FALHA` com mensagem "Google Sheets não configurado" — permite o app subir em dev sem credenciais e ainda assim mostrar o caminho do erro.

**Alternativa descartada**: Falhar boot se `credentials-path` ausente. Descartado: trava ambientes locais; melhor permitir boot com no-op explícito.

## Risks / Trade-offs

- **Risco: Falhas intermitentes da Google API durante `finalizar` deixam projeto em estado parcial** → Mitigação: backup é registrado por planilha; analista refaz via `POST /backup` individual; `desbloquear` só passa quando todas têm sucesso. Trade-off: dois passos no caminho infeliz.
- **Risco: Service account perde acesso à planilha (compartilhamento revogado)** → `GoogleSheetsClient.copiar` retorna erro 403/404 do Drive; persistido como `FALHA`; mensagem clara. Documentar no README a necessidade de compartilhar a planilha com o email da service account.
- **Risco: URL do Google Sheets em formato inesperado quebra o regex de extração de fileId** → Validação no `PlanilhaService` durante `POST /planilhas` rejeita URL sem `\/d\/{id}` (`400 Bad Request`).
- **Risco: Dependências google-api-client pesadas no classpath / startup mais lento** → Aceito; trade-off conhecido. Em test, beans são substituídos por mocks (sem load de credenciais).
- **Risco: `LocalDateTime` em vez de `Instant` para timestamps quebra fusos horários em deploy multi-região** → Aceito para coerência com os timestamps existentes do projeto (`dataConfirmacao` é `LocalDate`); o servidor é single-region por ora.
- **Risco: Concorrência: dois analistas chamam `finalizar` simultaneamente** → `JPA` com `@Version` no `Contrato` resolveria; sem version atualmente, o segundo verá `elencoFinalizadoEm != null` e retornará `409` na re-leitura — aceitável.
- **Risco: Reuso de `Contrato.equipe` pode confundir analistas que esperam "elenco do projeto" como entidade distinta** → Mitigação: documentação no Swagger explicitando a equivalência; espelhar nomes no DTO (`equipeProjeto`).
- **Risco: `dataLiberacaoFerramentas` vazar para empresa cliente antes da hora** → Mitigação: `ProjetoResponse` para empresa só popula `planilhas` quando `dataLiberacaoFerramentas != null`; os timestamps em si são visíveis (a empresa sabe que ainda não foi liberado é informação benigna).
- **Trade-off: Endpoints `/projetos/{id}/responsavel|equipe` espelham os de `/contratos/{id}/...`** → Aceitável; gating diferente justifica a separação. Documentação Swagger deve referenciar a outra para evitar confusão.
- **Trade-off: Sem histórico granular de backups bem-sucedidos antigos** → `PlanilhaBackup` persiste todos, então de fato há histórico; o que não há é "qual backup foi o usado pelo desbloqueio" (não é persistido). Aceitável: desbloqueio sempre considera o mais recente.
- **Migração de schema**: `ddl-auto=update` adiciona `elenco_finalizado_em` e `data_liberacao_ferramentas` em `contratos`; cria tabela `planilha_backups`; adiciona `nome`/`criado_por_id`/`data_criacao` em `planilhas`. Sem dados de produção, sem risco.
- **Compatibilidade com Tópicos 1–5**: nenhum endpoint existente muda comportamento. `ProjetoResponse` ganha campos opcionais (clientes existentes continuam funcionando).
