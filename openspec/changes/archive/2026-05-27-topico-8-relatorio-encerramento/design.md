## Context

O passo 8 do Climbe.MD é a conclusão administrativa do ciclo iniciado no Tópico 1: a equipe consolida o que foi feito ao longo dos Tópicos 1–7 num **relatório final** com PDF exportável e visualização online, faz a **apresentação ao cliente**, e o analista chefe **encerra formalmente** o contrato. A partir do encerramento, o projeto está "finalizado" — agendar/editar reuniões, finalizar elenco, desbloquear ferramentas, tudo congela.

A entidade `Relatorio` já existe no modelo (`model/Relatorio.java`) mas é praticamente um placeholder: `id`, `contrato`, `urlPdf` (String, 255), `dataEnvio` (LocalDate). Não há `RelatorioRepository`, `RelatorioService`, nem endpoints. O `Contrato` tem `status` (String) com valores semânticos `RASCUNHO`, `APROVADO`, `RECUSADO` definidos em `StatusContrato` — mas o uso atual é via comparação direta com strings, e novos valores entram naturalmente.

A geração de PDF é a parte mais "rica" deste tópico: o PDF precisa consolidar dados de várias entidades (`Contrato`, `Proposta`, `Empresa`, `Usuario`, `Planilha`, `Reuniao`) e ser persistente para download repetível. A escolha entre bibliotecas Java livres recai sobre **OpenPDF** (fork ativo do iText 4 sob LGPL/MPL, pacote `com.github.librepdf:openpdf`), que tem API simples (Document/Paragraph/Table) e zero atrito legal para uso comercial — diferente do iText 7 (AGPL para uso não-comercial).

**Stakeholders**: Analista chefe (`ROLE_ADMIN`) — único autorizado a encerrar; responsável e equipe (`ROLE_FUNCIONARIO`) — geram/regeram relatório e marcam apresentação; empresa cliente (`ROLE_EMPRESA`) — recebe notificações em todos os eventos, vê o relatório apenas após `apresentadoEm != null`, vê o status final encerrado.

## Goals / Non-Goals

**Goals:**
- Geração consolidada do relatório em PDF a partir dos dados existentes nos Tópicos 1–7 (sem dependência de input manual extenso além de uma `analiseConsolidada` textual).
- Visualização online (JSON estruturado) para o front renderizar — uma única chamada agrupa todos os dados.
- Suporte a re-geração com versionamento simples (`versao` incremental); cada geração persiste novo PDF em disco e atualiza ponteiro do `Relatorio`.
- Marcador explícito de "apresentado" (`apresentadoEm`) que controla visibilidade para empresa cliente.
- Encerramento formal do projeto via `Contrato.dataEncerramento` + `Contrato.status = "ENCERRADO"`, que congela os Tópicos 6 e 7.
- Empresa cliente notificada em todos os marcos do Tópico 8 — alinhado com a nota geral do Climbe.MD.

**Non-Goals:**
- Geração assíncrona / fila de jobs: PDF é gerado síncronamente na chamada (timeout default do servlet é suficiente para o volume esperado).
- Cache distribuído / CDN para PDFs: armazenamento local em filesystem, suficiente para single-node Docker dev e single-region prod.
- Histórico permanente de versões antigas acessível via API: persistimos no disco por questão operacional, mas só a versão mais recente é exposta via endpoints (legado fica como audit-only).
- Assinatura digital do PDF: fora do escopo; pode entrar em change futura.
- Reabertura de projeto encerrado: encerramento é terminal. Para "reabrir", criaria-se novo projeto (proposta nova → contrato novo).
- Template customizável de PDF por contrato: layout é único, hardcoded no `OpenPdfRelatorioGenerator`.
- Internacionalização do PDF: layout em pt-BR (consistente com o resto do projeto).
- Substituição da entidade `Relatorio` por estrutura nova: ampliamos, não reescrevemos — `dataEnvio` (LocalDate) permanece como vestígio, depreciada em uso, sem migração destrutiva.

## Decisions

### 1. Encerramento modelado por timestamp + valor de status

**Decisão**: Adicionar `Contrato.dataEncerramento` (LocalDateTime, nullable) **e** atualizar `Contrato.status = "ENCERRADO"` no momento do encerramento. O timestamp é a fonte de verdade para "encerrado?"; o status é redundante mas útil para listagens/filtros do front sem JOIN/parse de datetime.

`StatusContrato` é uma classe de constantes (atualmente `RASCUNHO`, `APROVADO`, `RECUSADO`); adicionamos `ENCERRADO`. Listagens existentes que filtram por `APROVADO` continuam funcionando (contratos encerrados não aparecem); novas listagens podem filtrar por `ENCERRADO` para histórico.

**Alternativa descartada**: Só timestamp, sem mexer no `status`. Descartado: o status é o discriminador usado nos controllers para filtros e relatórios administrativos; ter um valor explícito reduz fricção no front.

**Alternativa descartada**: Só status, sem timestamp. Descartado: perderíamos a auditoria temporal e o gating preciso dos Tópicos 6 e 7 ficaria semanticamente confuso (`status == ENCERRADO` é um valor, não um marco temporal — para `dataLiberacaoFerramentas != null && dataEncerramento == null` o timestamp é mais natural).

### 2. Tópicos 6 e 7 ganham gating `dataEncerramento == null`

**Decisão**: Como mudança em `modified capabilities`, todos os endpoints que mutam o projeto na fase de execução (Tópico 6: `finalizarElenco`, `desbloquearFerramentas`; Tópico 7: `agendar`/`atualizar`/`atualizarStatus`/`remover` reuniões) recebem pré-condição adicional `Contrato.dataEncerramento == null`. Em caso contrário, `409 Conflict` com mensagem `"projeto-encerrado"`.

Operações de leitura (GET) continuam abertas — projeto encerrado continua consultável por equipe e empresa cliente.

**Alternativa descartada**: Apenas verificar `status != "ENCERRADO"`. Descartado: usar o timestamp diretamente é mais robusto (string status pode ser alterado por bug; timestamp é gravado uma única vez em transação atômica).

### 3. Geração síncrona de PDF via OpenPDF

**Decisão**: `RelatorioService.gerar` executa síncronamente:

1. Agrega dados do contrato (proposta → empresa, equipe, responsável, planilhas via `PlanilhaRepository`, reuniões via `ReuniaoRepository.findByContratoId...`).
2. Monta `RelatorioContexto` (struct interno com tudo o que o layout precisa).
3. Chama `PdfRelatorioGenerator.gerar(ctx)` que retorna `byte[]`.
4. Persiste o `byte[]` via `RelatorioStorage.salvar(contratoId, versao, bytes)` em `{storage-path}/{contratoId}/v{versao}.pdf`.
5. Cria ou atualiza o `Relatorio` no banco: incrementa `versao`, grava `urlPdf` (caminho relativo `{contratoId}/v{versao}.pdf`), `dataCriacao=now()`, `criadoPor=autenticado`, `analiseConsolidada`, snapshot de `tituloProjeto`.

Re-geração: nova chamada incrementa `versao` e gera novo arquivo. Arquivos antigos permanecem no disco (audit), mas a API só expõe o mais recente. Limpeza fica fora do escopo (cronjob futuro pode tratar).

**Alternativa descartada**: Geração assíncrona com fila + webhook. Descartado: o volume é baixo (1 PDF por projeto encerrando, tipicamente <1MB), latência síncrona é tolerável (<3s no caso pessimista).

**Alternativa descartada**: iText 7 / Apache PDFBox. iText 7 tem licença AGPL para uso comercial não-pago; PDFBox tem API mais low-level (sem tabelas/parágrafos nativos). OpenPDF (fork do iText 4) tem licença permissiva (LGPL/MPL) e API simples — escolha pragmática.

### 4. Filesystem como storage, paths relativos no banco

**Decisão**: `climbe.relatorios.storage-path` (default `./storage/relatorios`) é a raiz; cada contrato tem subpasta `{contratoId}/`; cada versão tem arquivo `v{N}.pdf`. O `Relatorio.urlPdf` armazena o **path relativo** (`{contratoId}/v{versao}.pdf`), não absoluto — permite trocar a base em prod sem mexer no DB. O endpoint `GET /relatorio/pdf` lê `{storage-path}/{urlPdf}` via `Resource` do Spring e retorna `application/pdf`.

Em prod (Docker), o diretório é volume montado (a documentar no `compose.yaml`; fora do escopo dos tasks deste change). Em dev, o diretório `./storage/relatorios` é relativo ao working dir do app.

**Alternativa descartada**: S3 / object storage. Descartado por (a) dependência externa não justificada no escopo atual; (b) zero infra de bucket. Migração futura é trivial — basta trocar `RelatorioStorage` implementação.

### 5. Visibilidade do relatório para empresa cliente: só após apresentação

**Decisão**: `GET /projetos/{id}/relatorio` e `GET /projetos/{id}/relatorio/pdf`:

- `ROLE_ADMIN`/`ROLE_FUNCIONARIO` (equipe) — sempre que o relatório existir, podem ler (inclusive versões em rascunho antes de apresentar).
- `ROLE_EMPRESA` (dona) — só pode ler se `Relatorio.apresentadoEm != null`. Antes disso, retorna `403 Forbidden` (escolha entre 403 e 404: 403 escolhido porque o relatório existe, só não está liberado — UX mais transparente; alternativa: 404 para esconder existência).

**Alternativa descartada**: Empresa cliente sempre vê o relatório quando existe. Descartado: o Climbe.MD descreve "apresentação final" como evento — o analista decide quando o relatório está pronto para o cliente.

### 6. Pré-condição de encerramento: relatório gerado E apresentado

**Decisão**: `POST /projetos/{id}/encerrar`:

1. Valida `ROLE_ADMIN` (exclusivo do analista chefe — alinhado com a centralidade do encerramento).
2. Valida `Contrato.dataLiberacaoFerramentas != null` (projeto em execução).
3. Valida `Contrato.dataEncerramento == null` (não encerrado).
4. Valida existência de `Relatorio` (relatório gerado).
5. Valida `Relatorio.apresentadoEm != null` (apresentação final feita).
6. Em transação: seta `dataEncerramento = now()`, `status = "ENCERRADO"`.
7. Dispara notificação `PROJETO_ENCERRADO` para empresa + responsável + equipe.

**Alternativa descartada**: Permitir encerrar sem apresentação prévia (gate puramente em relatório existente). Descartado: o Climbe.MD especifica apresentação como pré-fim; sem isso o cliente recebe encerramento sem "fechar contas" visualmente.

### 7. `analiseConsolidada` é input do analista, texto livre

**Decisão**: O único input textual do analista no `POST /relatorio` é `analiseConsolidada` (TEXT no banco). Tudo o mais é agregado automaticamente (datas, equipe, reuniões, planilhas). Na primeira geração `analiseConsolidada` pode vir vazia (`null`/`""`) — para preview / rascunho. Para `apresentar`, exigir que `Relatorio.analiseConsolidada != null && !trim().isEmpty()` (else `409`).

**Alternativa descartada**: Permitir apresentar relatório sem análise consolidada. Descartado: "apresentação final" sem análise textual é só uma lista de dados — viola o espírito do passo 8.

### 8. Endpoint dedicado de apresentação separado da geração

**Decisão**: `apresentar` é endpoint separado de `gerar`. Não há um "POST /relatorio?apresentar=true" combinado.

**Razão**: separa intenção. Gerar é operacional (qualquer membro da equipe pode iterar); apresentar é decisão de marcar como apresentado ao cliente (ato com efeito sobre visibilidade da empresa). Endpoints separados deixam logs claros e reduzem risco de apresentar acidentalmente.

**Alternativa descartada**: Combinar em `POST /relatorio { "apresentar": true }`. Descartado por clareza.

### 9. Notificação de geração: empresa cliente fica de fora (até apresentação)

**Decisão**: `PROJETO_RELATORIO_GERADO` é notificada apenas para responsável + equipe interna — **não** para empresa cliente. Isso evita "spoiler" de versões em rascunho.

`PROJETO_RELATORIO_APRESENTADO` é onde a empresa cliente recebe ciência pela primeira vez do relatório (e ganha acesso a ele).

**Alternativa descartada**: Sempre notificar empresa em gerações. Descartado: spam e leak de rascunho.

### 10. Status `ENCERRADO` adicionado a `StatusContrato`

**Decisão**: Adicionar constante `ENCERRADO = "ENCERRADO"` em `StatusContrato`. Listagens existentes que filtram por `status == "APROVADO"` continuam não devolvendo encerrados (comportamento desejado — o fluxo terminou). Operadores que precisem listar projetos encerrados filtram explicitamente por `ENCERRADO` (endpoint de listagem fica fora do escopo deste change — feature futura, se necessária).

`Contrato.status` permanece `String` (sem migração para enum). Mudança aditiva e retro-compatível.

### 11. Snapshot do título e datas no `Relatorio` para auditoria

**Decisão**: `Relatorio.tituloProjeto`, `Relatorio.dataConfirmacao`, `Relatorio.prazoConclusao`, `Relatorio.dataEncerramento` (no `Relatorio`, não no `Contrato` — snapshot do momento) são gravados na geração. Razão: se depois alguém ajustar dados do contrato (por bug, por re-validação administrativa), o PDF gerado fica autocontido e o JSON da visualização ainda reflete o que era verdade na geração — não precisa re-gerar para auditoria. Os dados "vivos" no JSON consolidado (`identificacao`, `marcos`) podem voltar a usar `Contrato` para o usuário ver estado atual; o snapshot é redundância intencional.

**Alternativa descartada**: Computar tudo do contrato vivo. Descartado: re-gerações podem ficar inconsistentes com PDFs antigos.

### 12. PDF layout fixo, simples e enxuto

**Decisão**: Layout único:

```
[Capa]
  - Logo (placeholder textual "CLIMBE" por ora)
  - Título: "Relatório Final do Projeto"
  - Empresa cliente (fantasia + CNPJ)
  - Versão + Data de geração
[Seção 1 — Identificação]
  - CNPJ, razão social, fantasia, representante, contatos
  - Responsável Climbe, equipe
[Seção 2 — Marcos]
  - Data de confirmação, prazo de conclusão, elenco finalizado em, ferramentas liberadas em, encerrado em (se houver)
[Seção 3 — Reuniões Realizadas]
  - Tabela: Data, Hora, Título, Status (apenas REALIZADA)
[Seção 4 — Planilhas Operadas]
  - Tabela: Nome, URL, Último Backup (data + status)
[Seção 5 — Análise Consolidada]
  - Texto livre do analista (parágrafo simples, quebra de linhas preservada)
[Rodapé]
  - Versão N • Gerado por <usuário> • <timestamp>
```

Sem CSS, sem fontes externas — fonte default do OpenPDF (Helvetica). Cabeçalhos com `Paragraph` em fonte maior + bold.

**Alternativa descartada**: Layout HTML→PDF via wkhtmltopdf / Flying Saucer. Descartado: dependência binária externa (wkhtmltopdf) ou peso extra (Flying Saucer). Layout simples direto no OpenPDF é suficiente.

## Risks / Trade-offs

- **Risco: PDF gerado fica grande / lento se houver muitas reuniões/planilhas** → Aceito; volume esperado é baixo (dezenas, não centenas). Mitigação: paginação manual via `Document.newPage()` entre seções.
- **Risco: `OpenPDF` lança exceção em runtime (encoding, conteúdo malformado em `analiseConsolidada`)** → Mitigação: try/catch no `gerar` que retorna `500` com mensagem `"falha-na-geracao-do-pdf"`; o `Relatorio` no banco **não é atualizado** se a geração falhou (transação rollback).
- **Risco: storage local cresce sem limpeza** → Aceito; documentar em `HELP.md` (fora do escopo dos tasks); cronjob futuro de retenção.
- **Risco: Empresa cliente recebe notificação antes de poder ler o relatório** → Mitigação: `PROJETO_RELATORIO_GERADO` não é enviada para empresa; só `PROJETO_RELATORIO_APRESENTADO`, que coincide com liberação de leitura.
- **Risco: `Contrato.status = "ENCERRADO"` quebra listagens que filtram por `APROVADO`** → Aceito: comportamento desejado (encerrados saem do "pipeline ativo"); filtros existentes não precisam mudar para continuar funcionando como hoje.
- **Risco: Modificações nos gatings dos Tópicos 6 e 7 introduzem regressões** → Mitigação: específica suíte de testes adicionada em `tasks` validando que operações dos Tópicos 6 e 7 retornam `409` quando `dataEncerramento != null`.
- **Risco: Re-geração apaga "histórico" de versões antigas no front** → Mitigação: arquivos antigos permanecem em disco com `v{N}.pdf` (auditável manualmente); endpoint público só expõe a versão mais recente. Lista de versões antigas via API fica fora do escopo.
- **Risco: `apresentadoEm` ser irreversível pode causar erro humano** → Mitigação: warning no Swagger; sem rollback formal. Trade-off: simplicidade vs flexibilidade — escolhido simplicidade.
- **Risco: dependência `openpdf` tem CVEs antigas (libs Java de PDF historicamente)** → Mitigação: usar versão estável atual; monitorar via Dependabot.
- **Risco: Path traversal em `GET /relatorio/pdf` se `urlPdf` for manipulado no banco** → Mitigação: `urlPdf` no banco é gravado pelo próprio service (nunca recebido de cliente); validação adicional no `RelatorioStorage.carregar` que `Path.normalize().startsWith(basePath)`.
- **Trade-off: Layout PDF não customizável por projeto** → Aceitável; alinhado com escopo mínimo do Climbe.MD.
- **Compatibilidade com Tópicos 1–7**: somente os gatings dos Tópicos 6 e 7 ganham pré-condição adicional (`dataEncerramento == null`); listagens, leitura e operações em projetos não-encerrados permanecem idênticas.
- **Migração de schema**: `ddl-auto=update` adiciona `data_encerramento` em `contratos`; adiciona `versao`, `titulo_projeto`, `analise_consolidada`, `apresentado_em`, `criado_por_id`, `data_criacao` em `relatorios`. Sem dados em produção, sem risco.
