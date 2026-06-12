## Context

O Tópico 1 criou a estrutura básica de `Proposta` com `status = PENDENTE` e conteúdo em texto livre (`conteudo` TEXT). O Tópico 2 estende esse modelo com:

1. Conteúdo como arquivo (upload de PDF/documento) em vez de texto no banco
2. Ciclo de vida com transições de status controladas por ator (Climbe vs. empresa cliente)
3. Acesso da empresa cliente (`ROLE_EMPRESA`) ao seu próprio conjunto de propostas

**Stakeholders**: Analistas/Representantes Comerciais da Climbe (ADMIN/FUNCIONARIO), Usuários da empresa contratante (ROLE_EMPRESA).

## Goals / Non-Goals

**Goals:**
- Substituir `conteudo` TEXT por referência a arquivo armazenado no filesystem local
- Implementar máquina de estados para `Proposta` com transições restritas por papel
- Permitir que `ROLE_EMPRESA` consulte, inicie análise, aprove ou recuse propostas próprias
- Permitir que Climbe ative, inative e edite propostas
- Disparar notificações nas transições relevantes

**Non-Goals:**
- Armazenamento em nuvem (S3, GCS) — filesystem local é suficiente neste tópico
- Versionamento de arquivos de proposta
- Assinatura digital ou PDF gerado pelo sistema
- Múltiplos arquivos por proposta

## Decisions

### 1. Arquivo no filesystem local, path no banco

**Decisão**: Salvar o arquivo em diretório configurável (ex: `uploads/propostas/`) e armazenar `arquivoPath` (caminho relativo) e `arquivoNome` (nome original) na entidade.

**Alternativa descartada**: Armazenar o arquivo como BLOB no MySQL — descartado por degradar performance de queries e dificultar migração futura para cloud storage.

**Alternativa descartada**: Usar UUID como nome de arquivo e não guardar nome original — descartado pois o nome original tem valor para exibição.

### 2. Máquina de estados explícita no service

**Decisão**: Validar transições no `PropostaService` comparando o `status` atual com o novo estado solicitado antes de persistir. Lançar `IllegalStateException` (HTTP 409) para transições inválidas.

**Transições permitidas**:
```
PENDENTE  →  ATIVADA   (Climbe: ativar)
PENDENTE  →  INATIVADA (Climbe: inativar)
ATIVADA   →  EM_ANALISE (Empresa: iniciar análise)
ATIVADA   →  INATIVADA  (Climbe: inativar)
EM_ANALISE → APROVADA  (Empresa: aprovar)
EM_ANALISE → RECUSADA  (Empresa: recusar)
EM_ANALISE → INATIVADA (Climbe: inativar)
RECUSADA   → INATIVADA (Climbe: inativar)
INATIVADA  → PENDENTE  (Climbe: reativar para edição — via editar)
```

**Observação**: `APROVADA` é estado terminal. Climbe não pode inativar proposta aprovada.

### 3. Empresa cliente acessa somente propostas da própria empresa

**Decisão**: O JWT do usuário `ROLE_EMPRESA` inclui `empresaId`. O service filtra propostas pelo `empresaId` extraído do token, sem aceitar `empresaId` do request como parâmetro de filtragem para clientes.

**Alternativa descartada**: Receber `empresaId` no path e validar autorização — descartado pois exige checagem extra e abre brecha a enumeração.

### 4. Edição restrita a estados editáveis

**Decisão**: Climbe pode editar `titulo` e/ou arquivo somente quando status for `PENDENTE` ou `INATIVADA`. Em outros estados a proposta já foi ou está sendo analisada.

### 5. Servir arquivo via endpoint autenticado

**Decisão**: `GET /propostas/{id}/arquivo` faz streaming do arquivo com `Content-Disposition: attachment`. Acesso exige token válido e autorização (ROLE_EMPRESA só acessa arquivo de proposta da própria empresa em status `ATIVADA`, `EM_ANALISE`, `APROVADA` ou `RECUSADA`; ADMIN/FUNCIONARIO acessa qualquer).

## Risks / Trade-offs

- **Risco: Arquivo órfão no disco se transação de banco falhar** → Mitigação: fazer upload do arquivo primeiro, guardar path temporário, persistir entidade; se persistência falhar, deletar arquivo do disco.
- **Risco: Disco cheio em produção** → Mitigação: aceitar como limitation neste tópico; volumetria de propostas é baixa.
- **Risco: Migração de propostas existentes** (`conteudo` TEXT → arquivo) → Proposta criada no Tópico 1 em ambiente de dev; não há dados de produção. Schema migration remove `conteudo` e adiciona `arquivo_path`/`arquivo_nome`.
- **Trade-off: EM_ANALISE como transição explícita do cliente** → Aumenta o número de chamadas do cliente mas dá visibilidade real de engajamento à Climbe; preferível a inferir pelo acesso ao arquivo.
