## 1. Modelo de Dados

- [x] 1.1 Criar `model/StatusCadastroEmpresa.java` com as constantes `PENDENTE_PREENCHIMENTO`, `EM_ANALISE`, `APROVADA`, `RECUSADA`
- [x] 1.2 Criar `model/StatusDocumento.java` com as constantes `PENDENTE`, `APROVADO`, `REJEITADO`
- [x] 1.3 Criar `model/StatusEmpresa.java` com as constantes `LEAD`, `EM_ANALISE`, `ATIVO`, `INATIVO`
- [x] 1.4 Criar `model/CadastroEmpresa.java` (entidade, tabela `cadastros_empresa`) com: `id`, `contrato` (`@ManyToOne`), `status`, `dataCriacao`, `dataSubmissao` (nullable), `dataValidacao` (nullable), `justificativaRecusa` (TEXT, nullable), `analista` (`@ManyToOne Usuario`, nullable)
- [x] 1.5 Estender `model/Documento.java`: adicionar `arquivoPath` (VARCHAR 500), `arquivoNome` (VARCHAR 255), `motivoRejeicao` (TEXT, nullable), `dataEnvio` (LocalDate), `dataValidacao` (LocalDate, nullable) e relação `cadastroEmpresa` (`@ManyToOne CadastroEmpresa`); remover o campo `url` da classe Java (coluna fica residual no banco)
- [x] 1.6 Substituir literais `"LEAD"` em `CaptacaoService` por `StatusEmpresa.LEAD` (e `findByStatus("LEAD")`)
- [x] 1.7 Verificar que `ddl-auto=update` cria a tabela `cadastros_empresa` e as novas colunas em `documentos`

## 2. Repositórios

- [x] 2.1 Criar `repository/CadastroEmpresaRepository`: `findByContratoId(Integer contratoId)`, `findAllByOrderByDataCriacaoDesc()`, `findByStatusOrderByDataCriacaoDesc(String status)`, `findByContratoPropostaEmpresaIdOrderByDataCriacaoDesc(Integer empresaId)`
- [x] 2.2 Criar `repository/DocumentoRepository`: `findByCadastroEmpresaIdOrderByDataEnvioDesc(Integer cadastroId)`, `findByCadastroEmpresaIdAndValidadoIn(Integer cadastroId, List<String>)`

## 3. DTOs

- [x] 3.1 Criar `dto/cadastro/CriarCadastroRequest` (`Integer contratoId`)
- [x] 3.2 Criar `dto/cadastro/AtualizarDadosEmpresaRequest` com campos opcionais: `cnpj`, `logradouro`, `numero`, `bairro`, `cidade`, `uf`, `cep`, `telefone`, `representanteNome`, `representanteCpf`
- [x] 3.3 Criar `dto/cadastro/CadastroEmpresaResponse` com id, status, datas, justificativaRecusa, analistaId/nome, contratoId, empresaId, nomeFantasia, lista resumida de documentos
- [x] 3.4 Criar `dto/cadastro/DocumentoResponse` com id, tipoDocumento, arquivoNome, validado, motivoRejeicao, dataEnvio, dataValidacao, analistaId/nome
- [x] 3.5 Criar `dto/cadastro/RejeitarDocumentoRequest` (`String motivo`)
- [x] 3.6 Criar `dto/cadastro/RecusarCadastroRequest` (`String justificativa`)

## 4. CadastroEmpresaService — Abertura, Consulta e Ciclo de Vida

- [x] 4.1 Criar `service/CadastroEmpresaService` com dependências (`CadastroEmpresaRepository`, `ContratoRepository`, `DocumentoRepository`, `EmpresaRepository`, `UsuarioRepository`, `NotificacaoRepository`, `ArquivoService`)
- [x] 4.2 Implementar `abrirSolicitacao(contratoId)`: valida contrato `APROVADO`, rejeita duplicata por contrato com `409`, cria solicitação `PENDENTE_PREENCHIMENTO`, notifica empresa cliente
- [x] 4.3 Implementar `listar(status, empresaId)` e `buscarPorId(id)` (Climbe); aplicar validação de visibilidade quando `ROLE_EMPRESA`
- [x] 4.4 Implementar `listarMinhaEmpresa(empresaIdLogado)` filtrando por empresa via contrato/proposta
- [x] 4.5 Implementar `reabrir(id, callerIsEmpresa, empresaIdLogado)`: valida transição `RECUSADA → PENDENTE_PREENCHIMENTO`; para empresa, valida propriedade
- [x] 4.6 Definir conjuntos de status (editáveis pela empresa, visíveis) e helpers de validação reusados pelas transições

## 5. CadastroEmpresaService — Cadastro e Documentos da Empresa

- [x] 5.1 Implementar `atualizarDadosEmpresa(id, request, empresaIdLogado)`: valida status `PENDENTE_PREENCHIMENTO` e propriedade, atualiza campos não-nulos em `Empresa`
- [x] 5.2 Implementar `enviarDocumento(id, tipoDocumento, arquivo, empresaIdLogado)`: valida status e propriedade, salva arquivo via `ArquivoService`, cria `Documento` com `validado = PENDENTE`, `dataEnvio = LocalDate.now()`; rollback do arquivo em falha de persistência
- [x] 5.3 Implementar `listarDocumentos(id, empresaIdLogado)` para a empresa cliente
- [x] 5.4 Implementar `removerDocumento(id, docId, empresaIdLogado)`: valida status `PENDENTE_PREENCHIMENTO`, propriedade, `validado != APROVADO`; deleta arquivo do disco e a entidade

## 6. CadastroEmpresaService — Submissão

- [x] 6.1 Implementar `submeter(id, empresaIdLogado)`: valida status `PENDENTE_PREENCHIMENTO` e propriedade
- [x] 6.2 Validar cadastro completo da Empresa (`cnpj`, `logradouro`, `cidade`, `uf`, `cep`, `representanteNome`, `representanteCpf` não-nulos/em-branco); `409` se incompleto
- [x] 6.3 Validar presença de ao menos um documento vinculado à solicitação; `409` se vazio
- [x] 6.4 Transitar para `EM_ANALISE`, gravar `dataSubmissao`, notificar ADMIN/FUNCIONARIO

## 7. CadastroEmpresaService — Validação Climbe

- [x] 7.1 Implementar `aprovarDocumento(id, docId, emailFuncionarioLogado)`: valida status da solicitação `EM_ANALISE`, transição do documento `PENDENTE → APROVADO`, grava `analista` + `dataValidacao`, notifica empresa cliente
- [x] 7.2 Implementar `rejeitarDocumento(id, docId, motivo, emailFuncionarioLogado)`: similar, transição `PENDENTE → REJEITADO`, persiste `motivoRejeicao`, notifica empresa cliente
- [x] 7.3 Implementar `aprovarCadastro(id, emailFuncionarioLogado)`: valida `EM_ANALISE → APROVADA`, exige todos documentos `APROVADO` (sem PENDENTE/REJEITADO), grava `analista` + `dataValidacao`, transita `Empresa.status = ATIVO`, notifica empresa cliente
- [x] 7.4 Implementar `recusarCadastro(id, justificativa, emailFuncionarioLogado)`: valida `EM_ANALISE → RECUSADA`, persiste `justificativaRecusa`, grava `analista` + `dataValidacao`, notifica empresa cliente

## 8. CadastroEmpresaService — Download e Helpers

- [x] 8.1 Implementar `servirArquivoDocumento(id, docId)`: valida `ROLE_EMPRESA` é dona via cadastro→contrato→proposta→empresa; retorna `Resource` via `ArquivoService.carregar`
- [x] 8.2 Implementar `validarPropriedadeEmpresa(cadastro, empresaIdLogado)` e helper para extrair empresa do cadastro
- [x] 8.3 Implementar helpers de notificação (empresa cliente, ADMIN/FUNCIONARIO, analista), best-effort

## 9. Controller

- [x] 9.1 Criar `controller/CadastroEmpresaController` com `@RequestMapping("/cadastros-empresa")`, anotações Swagger e `@SecurityRequirement(name = "Bearer")`
- [x] 9.2 Adicionar `POST /cadastros-empresa` (`ADMIN`/`FUNCIONARIO`) e `GET /cadastros-empresa` (Climbe, filtros)
- [x] 9.3 Adicionar `GET /cadastros-empresa/{id}` (Climbe e empresa dona) e `GET /cadastros-empresa/minha-empresa` (`ROLE_EMPRESA`)
- [x] 9.4 Adicionar `PATCH /cadastros-empresa/{id}/reabrir` (Climbe e empresa dona)
- [x] 9.5 Adicionar `PATCH /cadastros-empresa/{id}/dados` (`ROLE_EMPRESA`)
- [x] 9.6 Adicionar `POST /cadastros-empresa/{id}/documentos` (multipart, `ROLE_EMPRESA`), `GET /cadastros-empresa/{id}/documentos` (`ROLE_EMPRESA` e Climbe), `DELETE /cadastros-empresa/{id}/documentos/{docId}` (`ROLE_EMPRESA`)
- [x] 9.7 Adicionar `PATCH /cadastros-empresa/{id}/submeter` (`ROLE_EMPRESA`)
- [x] 9.8 Adicionar `PATCH /cadastros-empresa/{id}/documentos/{docId}/aprovar` e `.../rejeitar` (`ADMIN`/`FUNCIONARIO`)
- [x] 9.9 Adicionar `PATCH /cadastros-empresa/{id}/aprovar` e `PATCH /cadastros-empresa/{id}/recusar` (`ADMIN`/`FUNCIONARIO`)
- [x] 9.10 Adicionar `GET /cadastros-empresa/{id}/documentos/{docId}/arquivo` (`ADMIN`/`FUNCIONARIO`/`EMPRESA`)
- [x] 9.11 Aplicar `@PreAuthorize` em todos os endpoints conforme papéis definidos nas specs

## 10. Testes

- [x] 10.1 Testes de transições de status da solicitação (válidas e inválidas) no `CadastroEmpresaService`
- [x] 10.2 Teste de abertura: contrato `APROVADO` ok, contrato não aprovado `409`, solicitação duplicada `409`
- [x] 10.3 Teste de submissão: bloqueio quando cadastro incompleto ou sem documentos
- [x] 10.4 Testes de validação de documento: aprovar, rejeitar (com motivo obrigatório), rejeição em status inválido
- [x] 10.5 Teste de aprovação do cadastro: bloqueio quando há documento PENDENTE ou REJEITADO; sucesso transita `Empresa.status = ATIVO`
- [x] 10.6 Teste de recusa e reabertura: documentos preservados após recusa; reabertura volta a `PENDENTE_PREENCHIMENTO`
- [x] 10.7 Teste de envio/remoção de documento: empresa não remove documento `APROVADO`; rollback do arquivo em falha de persistência
- [x] 10.8 Testes de autorização: `ROLE_EMPRESA` não acessa cadastro de outra empresa; Climbe-only endpoints rejeitam `ROLE_EMPRESA`
- [x] 10.9 Testes de integração do controller para endpoints principais (abrir, atualizar dados, enviar documento, submeter, aprovar documento, aprovar cadastro, recusar, download)
