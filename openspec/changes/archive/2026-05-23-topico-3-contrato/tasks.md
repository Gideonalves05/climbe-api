## 1. Modelo de Dados

- [x] 1.1 Criar `model/StatusContrato.java` com as constantes `RASCUNHO`, `ENVIADO`, `EM_ANALISE`, `APROVADO`, `RECUSADO`, `CANCELADO`
- [x] 1.2 Estender `model/Contrato.java`: adicionar `valor` (BigDecimal), `arquivoPath` (VARCHAR 500), `arquivoNome` (VARCHAR 255), `dataCriacao` (LocalDate) e `justificativaRecusa` (TEXT, nullable)
- [x] 1.3 Adicionar a `model/Contrato.java` a relação `profissionalResponsavel` (`@ManyToOne Usuario`)
- [x] 1.4 Adicionar a `model/Contrato.java` a relação `equipe` (`@ManyToMany Usuario` via tabela de junção `contrato_equipe`)
- [x] 1.5 Verificar/ajustar o schema JPA (`ddl-auto`) para refletir as novas colunas e a tabela `contrato_equipe`

## 2. Repositório

- [x] 2.1 Criar `repository/ContratoRepository` com `findAllByOrderByDataCriacaoDesc()`
- [x] 2.2 Adicionar query `findByPropostaId(Integer propostaId)` para checar contrato existente por proposta
- [x] 2.3 Adicionar queries de filtro: por `proposta.empresa.id` e por `status` (incluindo `findByPropostaEmpresaIdAndStatusInOrderByDataCriacaoDesc`)

## 3. DTOs

- [x] 3.1 Criar `dto/contrato/ContratoResponse` com id, status, datas, valor, `arquivoNome`, `justificativaRecusa`, `dataCriacao`, dados da proposta/empresa, profissional responsável e equipe
- [x] 3.2 Criar `dto/contrato/DesignarResponsavelRequest` com campo `usuarioId`
- [x] 3.3 Criar `dto/contrato/AdicionarMembroEquipeRequest` com campo `usuarioId`
- [x] 3.4 Criar `dto/contrato/RecusarContratoRequest` com campo `justificativa` (opcional)
- [x] 3.5 Criar `dto/contrato/EquipeContratoResponse` com profissional responsável e lista de profissionais da equipe

## 4. ContratoService — Criação e Edição

- [x] 4.1 Criar `service/ContratoService` com as dependências (`ContratoRepository`, `PropostaRepository`, `UsuarioRepository`, `NotificacaoRepository`, `ArquivoService`)
- [x] 4.2 Implementar `criarContrato(...)`: valida proposta `APROVADA`, rejeita se já houver contrato para a proposta, salva documento via `ArquivoService` (`uploads/contratos/`), persiste contrato com status `RASCUNHO`; deleta o arquivo se a persistência falhar
- [x] 4.3 Implementar `editar(id, dataInicio, dataFim, valor, documento)`: valida status `RASCUNHO` ou `RECUSADO`, substitui documento (deletando o anterior), atualiza campos enviados, transiciona `RECUSADO → RASCUNHO`
- [x] 4.4 Implementar `servirDocumento(id)`: valida autorização por papel e status, retorna `Resource` do documento para streaming

## 5. ContratoService — Máquina de Estados

- [x] 5.1 Definir conjuntos de status (editáveis, canceláveis, visíveis para empresa) e helper `validarTransicao(...)`
- [x] 5.2 Implementar `enviar(id)`: valida `RASCUNHO → ENVIADO`, exige `profissionalResponsavel` e documento, notifica a empresa cliente
- [x] 5.3 Implementar `cancelar(id)`: valida transições para `CANCELADO`, rejeita contrato `APROVADO` com `409`
- [x] 5.4 Implementar `iniciarAnalise(id, empresaIdLogado)`: valida `ENVIADO → EM_ANALISE` e propriedade da empresa
- [x] 5.5 Implementar `aprovar(id, empresaIdLogado)`: valida `EM_ANALISE → APROVADO`, notifica ADMIN/FUNCIONARIO e o profissional responsável
- [x] 5.6 Implementar `recusar(id, empresaIdLogado, justificativa)`: valida `EM_ANALISE → RECUSADO`, persiste `justificativaRecusa`, notifica ADMIN/FUNCIONARIO

## 6. ContratoService — Designação de Equipe

- [x] 6.1 Implementar `designarResponsavel(id, usuarioId)`: valida status editável, valida `Usuario` existente, define `profissionalResponsavel`, notifica o designado
- [x] 6.2 Implementar `adicionarMembroEquipe(id, usuarioId)`: valida status editável, rejeita duplicata com `409`, adiciona à equipe, notifica o profissional
- [x] 6.3 Implementar `removerMembroEquipe(id, usuarioId)`: valida status editável, remove o profissional da equipe
- [x] 6.4 Implementar `consultarEquipe(id)`: retorna `EquipeContratoResponse` com responsável e equipe

## 7. ContratoService — Consultas e Autorização

- [x] 7.1 Implementar `listarContratos(propostaId, empresaId)` e `buscarPorId(id)` para a Climbe
- [x] 7.2 Implementar `listarMinhaEmpresa(empresaIdLogado)` filtrando por empresa da proposta e status visíveis
- [x] 7.3 Implementar validação de propriedade da empresa (`empresaId` do JWT) reusada em consulta, download e transições do cliente
- [x] 7.4 Implementar helpers de notificação (empresa cliente, ADMIN/FUNCIONARIO, profissional designado), best-effort como no `PropostaService`

## 8. Controller

- [x] 8.1 Criar `controller/ContratoController` com `@RequestMapping("/contratos")` e anotações Swagger
- [x] 8.2 Adicionar `POST /contratos` (multipart, `ADMIN`/`FUNCIONARIO`) e `GET /contratos` com filtros
- [x] 8.3 Adicionar `GET /contratos/{id}` (`ADMIN`/`FUNCIONARIO`/`EMPRESA`) e `GET /contratos/{id}/documento` (download autenticado)
- [x] 8.4 Adicionar `PUT /contratos/{id}` (multipart, edição), `PATCH /contratos/{id}/enviar` e `PATCH /contratos/{id}/cancelar`
- [x] 8.5 Adicionar `PUT /contratos/{id}/responsavel`, `POST /contratos/{id}/equipe`, `DELETE /contratos/{id}/equipe/{usuarioId}` e `GET /contratos/{id}/equipe`
- [x] 8.6 Adicionar `GET /contratos/minha-empresa`, `PATCH /contratos/{id}/iniciar-analise`, `PATCH /contratos/{id}/aprovar` e `PATCH /contratos/{id}/recusar` (`ROLE_EMPRESA`)
- [x] 8.7 Aplicar `@PreAuthorize` em todos os endpoints conforme os papéis definidos nas specs

## 9. Testes

- [x] 9.1 Testes de transição de status válidas e inválidas no `ContratoService` (incluindo `APROVADO` terminal e bloqueio de cancelar aprovado)
- [x] 9.2 Teste de criação: contrato a partir de proposta `APROVADA`, rejeição de proposta não aprovada e de contrato duplicado por proposta
- [x] 9.3 Testes de designação: responsável, adição/remoção de equipe, rejeição de duplicata e de alteração em status não editável
- [x] 9.4 Teste do envio: bloqueio quando falta profissional responsável ou documento
- [x] 9.5 Testes de integração dos endpoints do cliente (listar, iniciar análise, aprovar, recusar, download)
- [x] 9.6 Testes de autorização: `ROLE_EMPRESA` não acessa contratos de outra empresa nem endpoints da Climbe; contratos `RASCUNHO`/`CANCELADO` não aparecem para a empresa
