## Context

O Tópico 3 (`topico-3-contrato`) entrega o `Contrato` em estado `APROVADO`, terminal. O Tópico 4 parte daí: a Climbe abre a coleta estruturada do cadastro completo da empresa contratante e dos documentos de habilitação. Hoje a `Empresa` é criada como `LEAD` no Tópico 1 com dados mínimos (nome, fantasia, email, contato); CNPJ, endereço completo, dados do representante e documentos ficaram explicitamente para os Tópicos 4/5.

A entidade `Documento` já existe como scaffold com `tipoDocumento`, `url`, `validado` (String) e `analista`. Falta o essencial: arquivo no filesystem, máquina de estados de validação, vínculo à solicitação de cadastro e auditoria temporal.

O padrão de referência continua o mesmo do Tópico 2 e 3: máquina de estados explícita no service, arquivo via `ArquivoService`, notificações best-effort, acesso de `ROLE_EMPRESA` restrito pelo `empresaId` do JWT.

**Stakeholders**: Analistas da Climbe (`ROLE_ADMIN`/`ROLE_FUNCIONARIO`) — abrem, validam e ativam; usuários da empresa contratante (`ROLE_EMPRESA`) — preenchem e enviam.

## Goals / Non-Goals

**Goals:**
- Vincular a coleta de dados a um contrato `APROVADO` (1 solicitação por contrato)
- Permitir que a empresa cliente preencha cadastro completo (CNPJ, endereço, representante) na própria entidade `Empresa`
- Permitir upload tipado de múltiplos documentos pela empresa cliente, reusando `ArquivoService`
- Validação individual de cada documento (aprovar/rejeitar com motivo + analista) e aceite final do cadastro pela Climbe
- Aprovação final transita `Empresa.status` para `ATIVO` (gatilho da virada operacional)
- Recusa permite reabertura — o ciclo é iterativo até aceite
- Notificações nas transições e na ação de validação

**Non-Goals:**
- Lista pré-definida e obrigatória de tipos de documento — `tipoDocumento` permanece string livre neste escopo
- Assinatura digital, OCR ou validação automática de CNPJ contra a Receita
- Versionamento de documento (substituição com histórico) — substituir = remover e reenviar
- Múltiplas solicitações ativas para o mesmo contrato — 1:1 lógico contrato↔solicitação
- Operação financeira ou início efetivo da execução (escopo do próximo tópico)

## Decisions

### 1. `CadastroEmpresa` como entidade dedicada vinculada ao contrato

**Decisão**: Criar uma entidade `CadastroEmpresa` (1:1 lógico com `Contrato`), com seu próprio ciclo de vida e auditoria temporal (`dataCriacao`, `dataSubmissao`, `dataValidacao`, `analista`, `justificativaRecusa`). A empresa é navegada por `cadastro.getContrato().getProposta().getEmpresa()`.

**Alternativa descartada**: Embutir o estado de cadastro nos próprios campos da `Empresa` (ex: `Empresa.statusCadastro`). Descartado porque mistura dados estáveis (CNPJ, endereço) com estado transiente do ciclo, e impede reabertura iterativa sem perder histórico mínimo.

### 2. Máquina de estados explícita

**Decisão**: Validar transições no `CadastroEmpresaService` comparando o `status` atual com o novo estado, lançando `ResponseStatusException` com `409` para transições inválidas — mesmo padrão dos Tópicos 2 e 3.

**Transições da solicitação:**
```
PENDENTE_PREENCHIMENTO → EM_ANALISE  (Empresa: submeter — exige cadastro preenchido e ≥1 documento)
EM_ANALISE             → APROVADA    (Climbe: aprovar — exige todos os documentos APROVADO)
EM_ANALISE             → RECUSADA    (Climbe: recusar — com justificativa)
RECUSADA               → PENDENTE_PREENCHIMENTO (Climbe ou empresa: reabrir para reenvio)
```
`APROVADA` é terminal.

**Transições do documento (campo `validado`):**
```
PENDENTE → APROVADO   (Climbe: aprovar)
PENDENTE → REJEITADO  (Climbe: rejeitar — com motivo)
```

### 3. Solicitação aberta manualmente pela Climbe

**Decisão**: `POST /cadastros-empresa` recebe `contratoId` e exige que o contrato esteja `APROVADO`. Não há disparo automático no `aprovar` do Tópico 3 — a abertura é deliberada da Climbe. Se já existir solicitação para o contrato, retorna `409 Conflict`.

**Alternativa descartada**: Disparar a criação no `aprovar` do contrato — descartado por acoplar o Tópico 3 ao 4 e por presumir que toda aprovação dispara imediatamente a coleta; o usuário pediu fluxo manual.

### 4. Cadastro completo persistido na própria `Empresa`

**Decisão**: O endpoint de atualização de cadastro grava direto na entidade `Empresa` (CNPJ, logradouro, número, bairro, cidade, UF, CEP, telefone, `representanteNome`, `representanteCpf`). A `CadastroEmpresa` rastreia o ciclo; os dados finais ficam onde já fazem sentido — em `Empresa`. A empresa cliente só pode atualizar a própria empresa, derivada do JWT.

**Alternativa descartada**: Persistir os campos de cadastro dentro de `CadastroEmpresa` e copiar para `Empresa` ao aprovar — descartado por duplicar campos e exigir migração no aceite.

### 5. `Documento` vinculado à solicitação, não direto à empresa

**Decisão**: Adicionar `cadastroEmpresa` (`@ManyToOne`) em `Documento`. A empresa envia documentos no contexto de uma solicitação específica; cada ciclo (reabertura após recusa) acumula documentos da mesma solicitação. Documentos não removidos ficam para a re-validação.

**Alternativa descartada**: Manter `Documento` vinculado apenas à `Empresa`. Descartado porque a Climbe precisa saber para qual cadastro/ciclo cada documento foi enviado, sobretudo em re-submissões.

### 6. Validação item a item + aceite final, todos APROVADO para fechar

**Decisão**: O analista valida cada `Documento` (`APROVADO`/`REJEITADO`+motivo). A aprovação final do cadastro (`EM_ANALISE → APROVADA`) é bloqueada por `409` se houver algum documento em `PENDENTE` ou `REJEITADO`. Garante que aceite final implica validação completa do conjunto.

### 7. Aprovação final transita `Empresa.status` para `ATIVO`

**Decisão**: Ao aprovar a solicitação, o service também grava `empresa.setStatus(StatusEmpresa.ATIVO)`. Notifica a empresa. Esse é o gatilho operacional da virada — empresa deixa de ser LEAD/em-análise e passa a ser uma empresa ativa da Climbe.

### 8. Recusa não destrói documentos

**Decisão**: `RECUSADA` mantém todos os documentos e dados de cadastro. Reabertura volta a status `PENDENTE_PREENCHIMENTO`; a empresa pode remover documentos `REJEITADO` ou `PENDENTE`, complementar dados e re-submeter. Documentos `APROVADO` permanecem aprovados entre reaberturas.

**Alternativa descartada**: Apagar documentos rejeitados ao recusar — descartado porque o motivo e o histórico têm valor de auditoria.

### 9. `tipoDocumento` como string livre

**Decisão**: Manter `tipoDocumento` como string livre (ex: "CONTRATO_SOCIAL", "COMPROVANTE_ENDERECO"). Cliente e Climbe combinam os tipos esperados fora do schema. Permite evolução sem migração.

**Alternativa descartada**: Enum fixo de tipos exigidos com checklist obrigatório. Útil mas adiciona regra de negócio que ainda não foi definida; deixar livre por enquanto.

### 10. Empresa não remove documento já validado

**Decisão**: `DELETE /cadastros-empresa/{id}/documentos/{docId}` (empresa) só remove documento com `validado = PENDENTE` ou `REJEITADO`. Documentos `APROVADO` ficam imutáveis até nova recusa do cadastro (caso em que a Climbe pode reabrir e re-validar). Evita que a empresa "desfaça" o trabalho de validação do analista.

### 11. Acesso ao documento por arquivo

**Decisão**: `GET /cadastros-empresa/{id}/documentos/{docId}/arquivo` faz streaming autenticado com `Content-Disposition: attachment`. `ROLE_EMPRESA` só acessa documentos da própria empresa (derivada via `cadastro → contrato → proposta → empresa`).

## Risks / Trade-offs

- **Risco: Arquivo de documento órfão se a persistência da entidade falhar** → Mitigação: salvar arquivo primeiro, persistir entidade; em caso de falha, deletar arquivo (mesmo padrão de Proposta/Contrato).
- **Risco: Reabertura iterativa indefinida** → Aceite — neste escopo não há limite de reaberturas; em produção pode-se adicionar contagem. Não é load-bearing agora.
- **Risco: Coluna `url` legada em `Documento`** → Mitigação: a coluna permanece no banco (dev environment, `ddl-auto=update` não derruba colunas) mas deixa de ser usada pelo Java; nova lógica usa `arquivoPath`/`arquivoNome`.
- **Risco: Status `EM_ANALISE` da `Empresa` colide com `EM_ANALISE` da `CadastroEmpresa`** → Trade-off de naming, mas os campos vivem em entidades diferentes; mantido pelo paralelismo semântico.
- **Trade-off: Empresa edita dados estruturais durante PENDENTE_PREENCHIMENTO** → A empresa pode mudar CNPJ enquanto a solicitação está aberta; após `APROVADA` os dados ficam imutáveis para a empresa (Climbe pode ajustar via endpoint próprio fora deste escopo se necessário).
- **Trade-off: Sem checklist de tipos obrigatórios** → Climbe precisa cobrar fora do sistema quais documentos enviar; aceito para manter flexibilidade neste tópico.
- **Migração de schema**: `ddl-auto=update` cria a tabela `cadastros_empresa` e adiciona colunas em `documentos`. Sem dados de produção, sem risco.
