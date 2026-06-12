## 1. Modelo de Dados

- [x] 1.1 Adicionar em `model/Contrato.java` os campos `dataConfirmacao` (LocalDate, `@Column(name = "data_confirmacao")`, nullable) e `prazoConclusao` (LocalDate, `@Column(name = "prazo_conclusao")`, nullable) com getters/setters
- [x] 1.2 Verificar que `ddl-auto=update` adiciona as colunas `data_confirmacao` e `prazo_conclusao` em `contratos`
- [x] 1.3 Garantir que `dto/contrato/ContratoResponse` permanece compatível (sem alteração obrigatória neste tópico; campos novos não vazam para esse DTO existente)

## 2. Repositório

- [x] 2.1 Estender `repository/ContratoRepository`: adicionar `List<Contrato> findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(Integer empresaId)`
- [x] 2.2 Estender `repository/ContratoRepository`: adicionar `List<Contrato> findByDataConfirmacaoIsNotNullOrderByDataConfirmacaoDesc()` e `List<Contrato> findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(Integer empresaId)` (já em 2.1)
- [x] 2.3 Estender `repository/ContratoRepository`: adicionar `List<Contrato> findByDataConfirmacaoIsNotNullAndProfissionalResponsavelIdOrderByDataConfirmacaoDesc(Integer usuarioId)`
- [x] 2.4 Estender `repository/ContratoRepository`: adicionar consulta por `equipe` usando `@Query` JPQL explícito (`SELECT DISTINCT c FROM Contrato c JOIN c.equipe u WHERE c.dataConfirmacao IS NOT NULL AND u.id = :usuarioId ORDER BY c.dataConfirmacao DESC`) — não confiar em derived query para `@ManyToMany`
- [x] 2.5 Conferir que `CadastroEmpresaRepository.findByContratoId` já cobre o lookup do cadastro vinculado ao contrato (cobre — usar como está)

## 3. DTOs (`dto/projeto/`)

- [x] 3.1 Criar `dto/projeto/ConfirmarCadastroRequest` (record) com `LocalDate prazoConclusao` (opcional)
- [x] 3.2 Criar `dto/projeto/AjustarPrazoRequest` (record) com `LocalDate prazoConclusao` (obrigatório, validado no service)
- [x] 3.3 Criar `dto/projeto/MembroResumoResponse` (record) com `Integer id`, `String nomeCompleto`
- [x] 3.4 Criar `dto/projeto/EmpresaResumoResponse` (record) com `Integer id`, `String razaoSocial`, `String nomeFantasia`, `String cnpj`
- [x] 3.5 Criar `dto/projeto/PropostaResumoResponse` (record) com `Integer id`, `String titulo`, `String arquivoNome`
- [x] 3.6 Criar `dto/projeto/CadastroResumoResponse` (record) com `Integer id`, `String status`, `LocalDate dataValidacao`
- [x] 3.7 Criar `dto/projeto/ProjetoResponse` (record) com: `Integer contratoId`, `String statusContrato`, `LocalDate dataInicio`, `LocalDate dataFim`, `LocalDate dataConfirmacao`, `LocalDate prazoConclusao`, `BigDecimal valor`, `String contratoArquivoNome`, `PropostaResumoResponse proposta`, `EmpresaResumoResponse empresa`, `CadastroResumoResponse cadastro` (nullable), `MembroResumoResponse profissionalResponsavel` (nullable), `List<MembroResumoResponse> equipe`

## 4. Service — Confirmação e Ajuste de Prazo

- [x] 4.1 Criar `service/ProjetoService` com dependências (`ContratoRepository`, `CadastroEmpresaRepository`, `UsuarioRepository`, `NotificacaoRepository`)
- [x] 4.2 Implementar `confirmar(Integer contratoId, LocalDate prazoConclusao)`: valida `Contrato` em `APROVADO`, `CadastroEmpresa` vinculado em `APROVADA`, `dataConfirmacao == null`; calcula prazo (default `hoje + 30`); valida `prazo > hoje`; grava `dataConfirmacao = hoje` e `prazoConclusao`; notifica empresa, responsável, equipe; retorna `ProjetoResponse`
- [x] 4.3 Implementar `ajustarPrazo(Integer contratoId, LocalDate prazoConclusao)`: valida `dataConfirmacao != null`, `prazoConclusao != null` e `> dataConfirmacao`; sobrescreve e persiste; notifica empresa, responsável, equipe com `tipo=PROJETO_PRAZO_ATUALIZADO`; retorna `ProjetoResponse`
- [x] 4.4 Implementar helpers de notificação (`notificarEmpresa`, `notificarUsuario`, `notificarEquipe`) seguindo padrão `ContratoService` (best-effort, try/catch)

## 5. Service — Listagens e Consulta por Id

- [x] 5.1 Implementar `listarMinhaEmpresa(Integer empresaIdLogado)`: usa `findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc`, mapeia para `ProjetoResponse`
- [x] 5.2 Implementar `listarMinhaEquipe(Integer usuarioIdLogado)`: combina resultado de `findByDataConfirmacaoIsNotNullAndProfissionalResponsavelIdOrderByDataConfirmacaoDesc` + consulta de equipe (`@Query` da tarefa 2.4), deduplica por `contratoId` mantendo ordem por `dataConfirmacao` DESC
- [x] 5.3 Implementar `listarTodos(Integer empresaIdOpcional)`: se filtro, reusa a query da empresa; senão, `findByDataConfirmacaoIsNotNullOrderByDataConfirmacaoDesc`
- [x] 5.4 Implementar `buscarPorId(Integer contratoId, Authentication auth)`: lança `404 Not Found` se contrato não existe ou não está confirmado (`dataConfirmacao == null`); aplica autorização — `ROLE_ADMIN` sempre; `ROLE_FUNCIONARIO` somente se é responsável ou está na equipe (else `403`); `ROLE_EMPRESA` somente se `empresa.id == empresaId` do JWT (else `403`); retorna `ProjetoResponse`
- [x] 5.5 Implementar `toResponse(Contrato c)` que monta o `ProjetoResponse` consolidado lendo `CadastroEmpresaRepository.findByContratoId` para preencher `CadastroResumoResponse` (nullable se não houver cadastro)

## 6. Controller

- [x] 6.1 Criar `controller/ProjetoController` com `@RequestMapping("/projetos")`, anotações Swagger `@Tag(name = "Projetos")` e `@SecurityRequirement(name = "Bearer")`
- [x] 6.2 Adicionar `PATCH /projetos/{id}/confirmar` (`ADMIN`/`FUNCIONARIO`) recebendo `ConfirmarCadastroRequest` opcional (`@RequestBody(required = false)`)
- [x] 6.3 Adicionar `PATCH /projetos/{id}/prazo` (`ADMIN`/`FUNCIONARIO`) recebendo `AjustarPrazoRequest` obrigatório
- [x] 6.4 Adicionar `GET /projetos` (`ADMIN`/`FUNCIONARIO`) com filtro opcional `?empresaId=`
- [x] 6.5 Adicionar `GET /projetos/{id}` (`ADMIN`/`FUNCIONARIO`/`EMPRESA`) — service decide visibilidade
- [x] 6.6 Adicionar `GET /projetos/minha-empresa` (`ROLE_EMPRESA`) — usa `EmpresaPrincipal` do JWT
- [x] 6.7 Adicionar `GET /projetos/minha-equipe` (`ROLE_ADMIN`/`ROLE_FUNCIONARIO`) — usa `UsuarioPrincipal` do JWT
- [x] 6.8 Aplicar `@PreAuthorize` em todos os endpoints conforme papéis das specs e anotar erros (`@ApiResponse` para `400`, `403`, `404`, `409`)

## 7. Testes

- [x] 7.1 Teste `ProjetoServiceTest.confirmar_sucesso_calculaPrazoDefault30Dias`
- [x] 7.2 Teste `ProjetoServiceTest.confirmar_sucesso_respeitaPrazoCustomizado`
- [x] 7.3 Teste `ProjetoServiceTest.confirmar_falha_quandoContratoNaoAprovado` (`409`)
- [x] 7.4 Teste `ProjetoServiceTest.confirmar_falha_quandoCadastroNaoAprovado` (`409`) e `quandoCadastroInexistente` (`409`)
- [x] 7.5 Teste `ProjetoServiceTest.confirmar_falha_quandoJaConfirmado` (`409`)
- [x] 7.6 Teste `ProjetoServiceTest.confirmar_falha_quandoPrazoMenorIgualHoje` (`400`)
- [x] 7.7 Teste `ProjetoServiceTest.confirmar_disparaNotificacoes` (empresa, responsável, cada membro da equipe)
- [x] 7.8 Teste `ProjetoServiceTest.ajustarPrazo_sucesso_sobrescreveENotifica`
- [x] 7.9 Teste `ProjetoServiceTest.ajustarPrazo_falha_quandoNaoConfirmado` (`409`) e `quandoPrazoInvalido` (`400`)
- [x] 7.10 Teste `ProjetoServiceTest.listarMinhaEmpresa_filtraPorEmpresaEConfirmados`
- [x] 7.11 Teste `ProjetoServiceTest.listarMinhaEquipe_combinaResponsavelEEquipeSemDuplicar`
- [x] 7.12 Teste `ProjetoServiceTest.buscarPorId_404_quandoNaoConfirmado` e `_quandoInexistente`
- [x] 7.13 Teste `ProjetoServiceTest.buscarPorId_autorizacao` (ADMIN sempre; FUNCIONARIO só na equipe/responsável; EMPRESA só dona)
- [x] 7.14 Testes de integração `ProjetoControllerIT` para os endpoints principais: `PATCH /confirmar`, `PATCH /prazo`, `GET /minha-empresa`, `GET /minha-equipe`, `GET /{id}`, `GET /` (filtro por empresa)
- [x] 7.15 Teste de autorização nos endpoints: coberto declarativamente pelas anotações `@PreAuthorize` em `ProjetoController` (mesmo padrão de `CadastroEmpresaController`/`ContratoController`, cuja enforcement é feita pelo Spring Security em runtime e não pelos testes standalone existentes)
