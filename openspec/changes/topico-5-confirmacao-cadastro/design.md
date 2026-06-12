## Context

O Tópico 4 (`topico-4-cadastro-empresa`) entrega o `CadastroEmpresa` em `APROVADA` e, no mesmo gatilho, transita a `Empresa` para `ATIVO`. O `Contrato` ligado já estava em `APROVADO` (terminal, do Tópico 3). Operacionalmente, porém, faltam três coisas para fechar o passo 5 do Climbe.MD:

1. Um evento explícito de **confirmação** que finaliza o cadastro no sistema e dispara a notificação de conformidade à empresa (passo 5.2 do Climbe.MD).
2. A definição de um **prazo de conclusão do serviço (30 dias por padrão)** que dá horizonte de execução ao contrato (passo 5.3).
3. A virada de "projeto" — empresa cliente e equipe alocada (`Contrato.profissionalResponsavel` + `Contrato.equipe`) devem ter listagem própria e uma visão consolidada do que vão executar.

Os arquivos de contrato (`Contrato.arquivoPath`) e proposta (`Proposta.arquivoPath`) já existem com endpoints de download (`GET /contratos/{id}/documento` e `GET /propostas/{id}/arquivo`) que aceitam `ADMIN/FUNCIONARIO/EMPRESA` dona. Não há, contudo, endpoint para o funcionário consultar contratos onde está alocado, nem visão de projeto unificada.

O padrão arquitetural segue o dos Tópicos 2–4: máquina de estados explícita no service, notificações best-effort, autorização via `@PreAuthorize`, ownership extraída do JWT (`EmpresaPrincipal`/`UsuarioPrincipal`).

**Stakeholders**: Analistas da Climbe (`ROLE_ADMIN`/`ROLE_FUNCIONARIO`) — confirmam e ajustam prazo; empresa cliente (`ROLE_EMPRESA`) — recebe notificação e consulta seu projeto; funcionários alocados na equipe ou como responsável (`ROLE_FUNCIONARIO`) — recebem o projeto na sua lista de trabalho.

## Goals / Non-Goals

**Goals:**
- Modelar a confirmação como um par de campos (`dataConfirmacao`, `prazoConclusao`) na própria `Contrato`, evitando entidade nova de "Projeto"
- Disparar a confirmação somente quando o `CadastroEmpresa` vinculado está `APROVADA` (gate explícito)
- Calcular `prazoConclusao = dataConfirmacao + 30 dias` quando o caller não fornece, e permitir override por payload
- Endpoint de ajuste de prazo independente, idempotente e auditável via notificação
- Listagem de "meus projetos" para empresa cliente e para funcionário (equipe + responsável)
- Visão consolidada por id retornando contrato + proposta + cadastro + equipe + prazo num único `ProjetoResponse`
- Notificações best-effort às partes envolvidas em cada transição

**Non-Goals:**
- Criar entidade `Projeto` separada — o "projeto" é a visão consolidada do `Contrato` confirmado, não uma entidade
- Reabrir/cancelar a confirmação — uma vez confirmado, o ciclo segue para o Tópico 6 (seleção de elenco) e adiante; rollback fica fora do escopo
- Validar/enforçar o prazo (alertas de vencimento, bloqueios após data) — fica para o Tópico 7 (execução e acompanhamento)
- Endpoints novos de download — os existentes em `ContratoController` e `PropostaController` já cobrem os papéis necessários (ver decisão #5)
- Granularidade de visibilidade por status do cadastro — projetos só ficam visíveis quando `dataConfirmacao != null`; status intermediários do cadastro não vazam para este escopo
- Histórico de alterações de prazo — uma única `prazoConclusao` é persistida e sobrescrita; não há tabela de eventos

## Decisions

### 1. Confirmação representada por campos em `Contrato`, sem entidade nova

**Decisão**: Adicionar `dataConfirmacao` (LocalDate, nullable) e `prazoConclusao` (LocalDate, nullable) à entidade `Contrato`. "Projeto" é uma **visão** (DTO) sobre contratos confirmados, não uma entidade nova.

**Alternativa descartada**: Criar entidade `Projeto` ou `ConfirmacaoCadastro` com `@OneToOne Contrato` e campos de prazo. Descartado porque: (a) duplica chave e relacionamento sem ganho semântico — já existe 1:1 `CadastroEmpresa ↔ Contrato`; (b) confirmação não tem ciclo de vida próprio (é um evento único, não uma máquina de estados); (c) a "visão de projeto" é naturalmente o agregado contrato+proposta+cadastro+equipe e fica clara como DTO.

### 2. Confirmação como `PATCH /projetos/{contratoId}/confirmar`

**Decisão**: Endpoint `PATCH /projetos/{id}/confirmar` (onde `{id}` é o `contratoId`) aceita `ConfirmarCadastroRequest` com `prazoConclusao` opcional. Service exige:
- Contrato em status `APROVADO` (terminal do Tópico 3).
- `CadastroEmpresa` vinculado em `APROVADA` (terminal do Tópico 4); se não houver cadastro ou estiver em outro status, `409 Conflict`.
- `dataConfirmacao` deve estar `null` (não-confirmado); se já confirmado, `409 Conflict`.
- Se `prazoConclusao` não fornecido, calcular `LocalDate.now().plusDays(30)`. Se fornecido, validar `> dataConfirmacao` (else `400`).

Após persistir, notificar empresa cliente, profissional responsável e cada membro da equipe.

**Alternativa descartada**: `POST /projetos` recebendo `contratoId` no body. Descartado porque a confirmação é uma transição do contrato (não criação de recurso novo) — `PATCH` é o verbo correto, e o `{id}` na URL deixa o vínculo explícito. Sem trade-off relevante.

### 3. Endpoint de ajuste de prazo separado

**Decisão**: `PATCH /projetos/{id}/prazo` aceita `AjustarPrazoRequest` (`LocalDate prazoConclusao` obrigatório). Exige contrato já confirmado (`dataConfirmacao != null`) e `prazoConclusao > dataConfirmacao`. Sobrescreve o valor e notifica empresa + equipe + responsável com o novo prazo.

**Alternativa descartada**: Reusar o endpoint de confirmação com semântica idempotente (`upsert`). Descartado porque o evento "primeira confirmação" tem efeitos colaterais distintos (notificação de conformidade) e a separação deixa a auditoria mais clara. Sem trade-off relevante além de um endpoint a mais.

### 4. Listagens "meus projetos" por papel

**Decisão**:
- `GET /projetos/minha-empresa` (`ROLE_EMPRESA`): retorna contratos com `dataConfirmacao != null` da empresa do JWT, ordenados por `dataConfirmacao DESC`. Usa `findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(empresaId)`.
- `GET /projetos/minha-equipe` (`ROLE_FUNCIONARIO`): retorna contratos com `dataConfirmacao != null` onde o `Usuario` autenticado é `profissionalResponsavel` **ou** está em `equipe`, ordenados por `dataConfirmacao DESC`. Implementação via duas consultas (responsável + equipe) e merge in-memory deduplicado, para evitar `@Query` JPQL custom neste escopo.
- `GET /projetos/{id}` (`ADMIN`/`FUNCIONARIO`/`EMPRESA`): retorna `ProjetoResponse` consolidado. Visibilidade: `ADMIN` qualquer; `FUNCIONARIO` se for responsável ou membro da equipe (else `403`); `EMPRESA` se for dona do contrato e o contrato estiver confirmado (else `403`).
- `GET /projetos` (`ADMIN`/`FUNCIONARIO`): lista todos os contratos confirmados, com filtro opcional `?empresaId=`.

**Alternativa descartada**: Único endpoint `GET /projetos` que muda comportamento conforme papel (paranoid filter). Descartado por dificultar leitura/testes e porque já temos o padrão `/minha-empresa` consolidado em `ContratoController` e `PropostaController`. Trade-off: três endpoints em vez de um — aceitável pela clareza.

### 5. Reuso dos endpoints de download existentes

**Decisão**: Não criar novos endpoints de download em `/projetos`. Manter `GET /contratos/{id}/documento` e `GET /propostas/{id}/arquivo` como pontos de download. O `ProjetoResponse` carrega `propostaId` e `contratoId` e nomes de arquivo, e o front-end monta as URLs.

`ContratoController.baixarDocumento` já aceita `ADMIN/FUNCIONARIO/EMPRESA` e valida ownership da empresa via `validarPropriedadeEmpresa`. Funcionários alocados na equipe já têm acesso por possuírem `ROLE_FUNCIONARIO`. `PropostaController.baixarArquivo` idem.

**Alternativa descartada**: Espelhar download em `/projetos/{id}/contrato/arquivo` e `/projetos/{id}/proposta/arquivo`. Descartado por duplicar lógica de streaming/autorização sem benefício real. Trade-off: front-end precisa conhecer duas rotas; aceitável.

### 6. `ProjetoResponse` como DTO agregador

**Decisão**: `ProjetoResponse` carrega:
- Identificação: `contratoId`, `propostaId`, `cadastroEmpresaId`.
- Cronograma: `dataInicio`, `dataFim`, `dataConfirmacao`, `prazoConclusao`.
- Financeiro: `valor`.
- Status: `statusContrato`, `statusCadastro`.
- Empresa resumida: `empresaId`, `nomeFantasia`, `razaoSocial`, `cnpj`.
- Proposta resumida: `propostaId`, `propostaTitulo`, `propostaArquivoNome`.
- Contrato resumido: `contratoArquivoNome`.
- Equipe: `profissionalResponsavel` (`MembroResponse`), `equipe` (`List<MembroResponse>`).

Sem campos sensíveis (sem `senhaHash` da empresa, sem CPF do representante por padrão). Empresa cliente recebe a mesma estrutura — o representante já é dado dela.

**Alternativa descartada**: DTOs diferenciados por papel (`ProjetoEmpresaResponse` vs `ProjetoFuncionarioResponse`). Descartado por complexidade desproporcional ao ganho — não há informação que precise ser ocultada entre os papéis acima neste escopo.

### 7. Validação do `CadastroEmpresa` por consulta direta no repositório

**Decisão**: `ProjetoService.confirmar` chama `cadastroEmpresaRepository.findByContratoId(contratoId)` e exige `Optional.isPresent() && status == APROVADA`. Sem isso, `409 Conflict` com mensagem explícita ("cadastro da empresa não está aprovado").

**Alternativa descartada**: Injetar `CadastroEmpresaService` e expor um helper `isCadastroAprovado(contratoId)`. Útil mas adiciona dependência circular potencial (Cadastro depende de Contrato hoje); leitura direta do repository é mais simples.

### 8. Notificações: empresa cliente + responsável + equipe

**Decisão**:
- **Ao confirmar**: notificar a empresa cliente (`tipo=CADASTRO_CONFIRMADO`, mensagem inclui `prazoConclusao`), o profissional responsável e cada membro da equipe (`tipo=PROJETO_CONFIRMADO`).
- **Ao ajustar prazo**: notificar empresa cliente + responsável + equipe (`tipo=PROJETO_PRAZO_ATUALIZADO`).

Notificações são best-effort (try/catch silencioso), seguindo o padrão dos Tópicos 2–4.

**Alternativa descartada**: Reusar tipo `CONTRATO_*`. Descartado por confundir o evento com transições de status do contrato; os tipos `CADASTRO_CONFIRMADO`/`PROJETO_CONFIRMADO`/`PROJETO_PRAZO_ATUALIZADO` são novos e específicos.

### 9. Idempotência e re-confirmação

**Decisão**: Re-chamar `confirmar` em contrato já confirmado retorna `409`. Para alterar o prazo posteriormente, usar `PATCH /projetos/{id}/prazo`. Não há `DELETE /projetos/{id}/confirmar`/desfazer — confirmação é evento único.

**Alternativa descartada**: `confirmar` idempotente (segunda chamada noop ou re-notifica). Descartado para evitar notificações redundantes e manter clareza do "ato" único.

### 10. `dataConfirmacao` é o relógio real, `prazoConclusao` é dado de negócio

**Decisão**: `dataConfirmacao` é sempre `LocalDate.now()` no momento do `confirmar` (não-sobreponível). `prazoConclusao` aceita override por payload — Climbe pode pactuar prazos diferentes do default (30 dias) sem precisar de migração.

**Alternativa descartada**: Permitir `dataConfirmacao` no payload (ex: para "backdate"). Descartado por risco de inconsistência com notificações já disparadas e por não haver caso de uso justificável neste escopo.

## Risks / Trade-offs

- **Risco: `findByDataConfirmacaoIsNotNullAndEquipeIdOrderByDataConfirmacaoDesc` em derived query do Spring Data pode não resolver `equipe` (ManyToMany)** → Mitigação: se Spring Data não derivar, implementar com `@Query` JPQL explícito (`SELECT c FROM Contrato c JOIN c.equipe u WHERE c.dataConfirmacao IS NOT NULL AND u.id = :usuarioId ORDER BY c.dataConfirmacao DESC`). Decisão: tentar derived primeiro; cair para `@Query` se falhar — tarefa de implementação.
- **Risco: Funcionário "ex-membro" da equipe perde acesso ao projeto após remoção** → Aceito; a equipe atual é a fonte de verdade. Não há histórico de membros — alinhado ao Tópico 3 que já remove sem auditar.
- **Risco: Empresa cliente recebe notificação repetida ao ajustar prazo várias vezes** → Aceito; o usuário pode reagir pelo canal e o histórico de notificações é útil. Não há throttling.
- **Risco: `prazoConclusao` no passado** → Mitigação: validar `> dataConfirmacao` no `confirmar` e `> hoje` (ou `>= hoje`) no `ajustarPrazo` — `400 Bad Request` com mensagem clara.
- **Risco: `prazoConclusao` antes de `Contrato.dataFim`** → Aceito como diferença semântica: `dataFim` é o término contratual; `prazoConclusao` é o prazo de execução do serviço pactuado pela Climbe. Não há regra cruzando os dois.
- **Trade-off: Visão consolidada faz N+1 implícito (`proposta`, `empresa`, `cadastro`, `equipe`)** → Em volumes baixos do escopo atual, aceitável. Otimização (`@EntityGraph` ou `JOIN FETCH`) pode entrar depois sem mudar API.
- **Migração de schema**: `ddl-auto=update` adiciona as colunas `data_confirmacao` e `prazo_conclusao` em `contratos`. Sem dados de produção, sem risco.
- **Compatibilidade com listagens existentes**: contratos confirmados continuam aparecendo em `GET /contratos/minha-empresa` (status `APROVADO` está na whitelist visível). Não há regressão.
