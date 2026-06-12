## Context

O Tópico 2 (`proposal-lifecycle-management`) entregou a `Proposta` com ciclo de vida completo: uma proposta termina em `APROVADA` (estado terminal) quando a empresa cliente aceita. O Tópico 3 parte daí — a partir de uma proposta `APROVADA`, a Climbe formaliza o trabalho em um `Contrato`.

A entidade `Contrato` já existe como scaffold mínimo: `id`, `proposta` (ManyToOne), `dataInicio`, `dataFim`, `status` (String). Falta tudo o que dá vida ao contrato: documento anexado, valor, profissional responsável, equipe e a máquina de estados.

O padrão de referência é o `PropostaService` do Tópico 2: máquina de estados explícita validada no service, arquivo no filesystem via `ArquivoService`, notificações por papel, e acesso de `ROLE_EMPRESA` restrito à própria empresa pelo `empresaId` do JWT. O Tópico 3 replica esse padrão para o contrato.

**Stakeholders**: Analistas/Representantes Comerciais da Climbe (`ROLE_ADMIN`/`ROLE_FUNCIONARIO`), profissionais da Climbe designados ao trabalho (`Usuario`), usuários da empresa contratante (`ROLE_EMPRESA`).

## Goals / Non-Goals

**Goals:**
- Criar `Contrato` somente a partir de uma `Proposta` com status `APROVADA`, no máximo um contrato por proposta
- Implementar máquina de estados do contrato com transições restritas por papel (Climbe vs. empresa cliente)
- Designar um profissional responsável principal e um elenco (equipe) de profissionais ao contrato
- Anexar e servir o documento do contrato reusando `ArquivoService`
- Permitir que `ROLE_EMPRESA` consulte, inicie análise, aprove ou recuse contratos próprios
- Disparar notificações nas transições e na designação de equipe
- Deixar o contrato `APROVADO` como gatilho documentado para o Tópico 4

**Non-Goals:**
- A execução do trabalho em si (Tópico 4) — apenas o estado `APROVADO` é o ponto de entrada
- Assinatura digital ou geração automática do PDF do contrato
- Versionamento de documentos ou múltiplos arquivos por contrato
- Armazenamento em nuvem — filesystem local é suficiente, como no Tópico 2
- Faturamento, pagamento ou controle financeiro do `valor`
- Aditivos contratuais ou renovação de contrato

## Decisions

### 1. Contrato derivado de proposta `APROVADA`, um por proposta

**Decisão**: `POST /contratos` recebe `propostaId` e exige que a proposta esteja em status `APROVADA`; caso contrário retorna `409 Conflict`. Se já existir contrato para aquela proposta, retorna `409 Conflict`. A empresa do contrato é derivada de `proposta.getEmpresa()` — não é informada no request.

**Alternativa descartada**: Permitir criar contrato a partir de qualquer proposta — descartado porque quebra a integridade do fluxo Climbe (contrato só faz sentido após aceite comercial).

**Alternativa descartada**: Vários contratos por proposta — descartado por não haver caso de uso neste escopo; mantém o modelo simples (`1:1` lógico).

### 2. Máquina de estados explícita no `ContratoService`

**Decisão**: Validar transições no service comparando o `status` atual com o novo estado solicitado, lançando `ResponseStatusException` com `409 Conflict` para transições inválidas — mesmo padrão do `PropostaService`.

**Transições permitidas**:
```
RASCUNHO   →  ENVIADO     (Climbe: enviar — exige profissionalResponsavel e documento)
RASCUNHO   →  CANCELADO   (Climbe: cancelar)
ENVIADO    →  EM_ANALISE  (Empresa: iniciar análise)
ENVIADO    →  CANCELADO   (Climbe: cancelar)
EM_ANALISE →  APROVADO    (Empresa: aprovar — gatilho do Tópico 4)
EM_ANALISE →  RECUSADO    (Empresa: recusar)
EM_ANALISE →  CANCELADO   (Climbe: cancelar)
RECUSADO   →  CANCELADO   (Climbe: cancelar)
RECUSADO   →  RASCUNHO    (Climbe: reabrir para edição — implícito via editar)
```

**Observação**: `APROVADO` é estado terminal — não pode ser cancelado nem reaberto. `CANCELADO` também é terminal.

### 3. `StatusContrato` como classe de constantes

**Decisão**: Criar `model/StatusContrato.java` com constantes `String` (`RASCUNHO`, `ENVIADO`, `EM_ANALISE`, `APROVADO`, `RECUSADO`, `CANCELADO`), espelhando `StatusProposta`. Mantém consistência com o restante da base e evita migração de schema para `enum`.

### 4. Profissional responsável + equipe (elenco)

**Decisão**: O `Contrato` tem um `profissionalResponsavel` (`ManyToOne Usuario`, o líder do trabalho) e uma `equipe` (`ManyToMany Usuario`, via tabela de junção `contrato_equipe`). Endpoints dedicados gerenciam a designação:
- `PUT /contratos/{id}/responsavel` define/troca o responsável principal
- `POST /contratos/{id}/equipe` adiciona um profissional ao elenco
- `DELETE /contratos/{id}/equipe/{usuarioId}` remove um profissional do elenco

A designação só é permitida enquanto o contrato está em `RASCUNHO` ou `RECUSADO` (estados editáveis). Apenas `Usuario` da Climbe (não empresas) podem ser designados.

**Alternativa descartada**: Único responsável sem equipe — descartado pois o requisito é o "elenco" de profissionais designados ao trabalho.

**Alternativa descartada**: Modelar a equipe como entidade própria (`MembroEquipe` com papel) — descartado por excesso de estrutura para este escopo; `ManyToMany` simples é suficiente.

### 5. Envio exige contrato completo

**Decisão**: A transição `RASCUNHO → ENVIADO` valida que o contrato tem `profissionalResponsavel` definido e documento (`arquivoPath`) anexado. Sem isso retorna `409 Conflict`. Garante que a empresa cliente nunca recebe um contrato incompleto para análise.

### 6. Documento do contrato no filesystem, reusando `ArquivoService`

**Decisão**: Reusar `ArquivoService` para salvar/servir/deletar o documento do contrato. O `POST /contratos` aceita `multipart/form-data` com o arquivo; `GET /contratos/{id}/documento` faz streaming autenticado. Mesma estratégia de path relativo (`arquivoPath`) + nome original (`arquivoNome`) do Tópico 2.

### 7. Empresa cliente acessa somente contratos da própria empresa

**Decisão**: O JWT de `ROLE_EMPRESA` inclui `empresaId`. O service filtra contratos pela empresa da proposta vinculada (`contrato.getProposta().getEmpresa()`), usando o `empresaId` extraído do token — sem aceitar `empresaId` do request. A empresa cliente só enxerga contratos em status `ENVIADO`, `EM_ANALISE`, `APROVADO` ou `RECUSADO` (não vê `RASCUNHO` nem `CANCELADO`).

### 8. Edição restrita a estados editáveis

**Decisão**: `PUT /contratos/{id}` permite atualizar `dataInicio`, `dataFim`, `valor` e/ou o documento somente quando o status é `RASCUNHO` ou `RECUSADO`. Editar um contrato `RECUSADO` o move de volta a `RASCUNHO` (implícito), espelhando a reativação de proposta do Tópico 2. Ao substituir o documento, o arquivo anterior é deletado do filesystem.

### 9. Notificações por transição

**Decisão**: Reusar o padrão de notificação do `PropostaService`:
- Ao designar responsável/adicionar à equipe → notifica o `Usuario` designado
- Ao enviar contrato (`ENVIADO`) → notifica a empresa cliente
- Ao aprovar (`APROVADO`) → notifica `ADMIN`/`FUNCIONARIO` e o profissional responsável
- Ao recusar (`RECUSADO`) → notifica `ADMIN`/`FUNCIONARIO` com a justificativa

Falhas no envio de notificação não abortam a transição (best-effort, como no Tópico 2).

## Risks / Trade-offs

- **Risco: Arquivo de documento órfão no disco se a transação de banco falhar** → Mitigação: salvar o arquivo primeiro, persistir a entidade em seguida; em caso de falha na persistência, deletar o arquivo (mesmo padrão do `PropostaService.criarProposta`).
- **Risco: Profissional designado é removido/inativado depois da designação** → Mitigação: aceitar como limitação deste escopo; a designação aponta para o `Usuario` e a UI pode exibir a situação. Não há revalidação automática.
- **Risco: Empresa cliente vê um contrato e ele é cancelado em paralelo** → Mitigação: a máquina de estados rejeita transições inválidas com `409`; `CANCELADO` deixa de ser visível para a empresa.
- **Trade-off: `EM_ANALISE` como transição explícita do cliente** → Aumenta chamadas do cliente mas dá visibilidade real de engajamento à Climbe; consistente com o Tópico 2.
- **Trade-off: `valor` como `DECIMAL` sem semântica financeira** → O campo é informativo neste escopo; controle financeiro real fica fora de escopo.
- **Migração de schema**: A tabela `contratos` ganha colunas novas e surge a tabela de junção `contrato_equipe`. Ambiente de desenvolvimento sem dados de produção; o schema JPA (`ddl-auto`) cobre a alteração.
