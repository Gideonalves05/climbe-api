## 1. Migração de Modelo de Dados

- [x] 1.1 Remover campo `conteudo` (TEXT) da entidade `Proposta` e adicionar `arquivoPath` (VARCHAR 500) e `arquivoNome` (VARCHAR 255)
- [x] 1.2 Adicionar campo `justificativaRecusa` (TEXT, nullable) à entidade `Proposta`
- [x] 1.3 Atualizar enum `StatusProposta` com os novos valores: `ATIVADA`, `INATIVADA`, `EM_ANALISE`, `APROVADA`, `RECUSADA`
- [x] 1.4 Atualizar script de migration SQL (ou schema JPA) para refletir as alterações de colunas

## 2. Armazenamento de Arquivos

- [x] 2.1 Criar componente `ArquivoService` responsável por salvar arquivo no filesystem local (`uploads/propostas/`) e retornar o path relativo
- [x] 2.2 Adicionar método de deleção de arquivo por path no `ArquivoService`
- [x] 2.3 Criar configuração de propriedade `app.uploads.dir` para o diretório base de uploads

## 3. Atualização do PropostaService — Criação e Edição

- [x] 3.1 Atualizar `PropostaService.criar(...)` para aceitar `MultipartFile`, salvar arquivo via `ArquivoService` e persistir `arquivoPath` e `arquivoNome`
- [x] 3.2 Implementar método `editar(id, titulo, arquivo)` no `PropostaService`: valida status (`PENDENTE` ou `INATIVADA`), substitui arquivo se enviado (deletando o anterior), atualiza titulo se enviado, transiciona status para `PENDENTE`
- [x] 3.3 Implementar método `servirArquivo(id, usuarioAutenticado)` no `PropostaService`: valida autorização por papel e status, retorna `Resource` do arquivo para streaming

## 4. Máquina de Estados no PropostaService

- [x] 4.1 Implementar método `ativar(id)`: valida `PENDENTE → ATIVADA`, dispara notificação para usuários da empresa
- [x] 4.2 Implementar método `inativar(id)`: valida transições permitidas (`PENDENTE/ATIVADA/EM_ANALISE/RECUSADA → INATIVADA`), rejeita `APROVADA` com 409
- [x] 4.3 Implementar método `iniciarAnalise(id, empresaId)`: valida `ATIVADA → EM_ANALISE` e que proposta pertence à empresa
- [x] 4.4 Implementar método `aprovar(id, empresaId)`: valida `EM_ANALISE → APROVADA`, dispara notificações para ADMIN/FUNCIONARIO
- [x] 4.5 Implementar método `recusar(id, empresaId, justificativa)`: valida `EM_ANALISE → RECUSADA`, persiste `justificativaRecusa`, dispara notificações para ADMIN/FUNCIONARIO

## 5. Notificações

- [x] 5.1 Ao ativar proposta: criar notificação para todos os usuários vinculados à empresa da proposta (ROLE_EMPRESA)
- [x] 5.2 Ao aprovar proposta: criar notificação para todos os usuários ADMIN/FUNCIONARIO com referência à proposta e empresa
- [x] 5.3 Ao recusar proposta: criar notificação para todos os usuários ADMIN/FUNCIONARIO com justificativa (se fornecida)

## 6. DTOs e Controller

- [x] 6.1 Atualizar `PropostaRequestDTO` para multipart: remover `conteudo`, adicionar `MultipartFile arquivo`
- [x] 6.2 Atualizar `PropostaResponseDTO` para incluir `arquivoNome`, `justificativaRecusa` e novo `status`
- [x] 6.3 Criar `RecusarPropostaDTO` com campo `justificativa` (opcional)
- [x] 6.4 Atualizar `POST /propostas` no controller para `consumes = MULTIPART_FORM_DATA`
- [x] 6.5 Adicionar `PUT /propostas/{id}` (multipart) para edição com validação de status
- [x] 6.6 Adicionar `GET /propostas/{id}/arquivo` para download autenticado do arquivo
- [x] 6.7 Adicionar `PATCH /propostas/{id}/ativar` (apenas ADMIN/FUNCIONARIO)
- [x] 6.8 Adicionar `PATCH /propostas/{id}/inativar` (apenas ADMIN/FUNCIONARIO)
- [x] 6.9 Adicionar `GET /propostas/minha-empresa` (apenas ROLE_EMPRESA) para listagem filtrada por empresa do token
- [x] 6.10 Adicionar `PATCH /propostas/{id}/iniciar-analise` (apenas ROLE_EMPRESA)
- [x] 6.11 Adicionar `PATCH /propostas/{id}/aprovar` (apenas ROLE_EMPRESA)
- [x] 6.12 Adicionar `PATCH /propostas/{id}/recusar` com body `RecusarPropostaDTO` (apenas ROLE_EMPRESA)

## 7. Segurança e Autorização

- [x] 7.1 Garantir que `ROLE_EMPRESA` somente acessa propostas filtradas pelo `empresaId` extraído do JWT (sem aceitar empresaId como parâmetro de filtragem)
- [x] 7.2 Garantir que `GET /propostas/{id}` respeita regras de visibilidade: ROLE_EMPRESA acessa apenas propostas da própria empresa em status ATIVADA, EM_ANALISE, APROVADA ou RECUSADA
- [x] 7.3 Configurar permissões de rota no `SecurityFilterChain` para novos endpoints

## 8. Testes

- [x] 8.1 Testes para `ArquivoService`: salvar, servir e deletar arquivo
- [x] 8.2 Testes para transições de status válidas e inválidas no `PropostaService`
- [x] 8.3 Testes de integração para `POST /propostas` com multipart
- [x] 8.4 Testes de integração para endpoints de ciclo de vida (ativar, inativar, editar)
- [x] 8.5 Testes de integração para endpoints do cliente (listar, iniciar análise, aprovar, recusar, download)
- [x] 8.6 Testes de autorização: ROLE_EMPRESA não acessa propostas de outra empresa; ROLE_EMPRESA não inativa/ativa
