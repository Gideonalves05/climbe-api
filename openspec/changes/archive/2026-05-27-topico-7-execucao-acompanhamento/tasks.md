## 1. Modelo de Dados

- [x] 1.1 Adicionar em `model/Reuniao.java` o campo `contrato` (`@ManyToOne @JoinColumn(name = "contrato_id")`, nullable) com getter/setter
- [ ] 1.2 Verificar que `ddl-auto=update` adiciona a coluna `contrato_id` em `reunioes` (executar `./mvnw spring-boot:run` localmente e checar schema)

## 2. Repositório

- [x] 2.1 Em `repository/ReuniaoRepository.java`, adicionar `List<Reuniao> findByContratoIdOrderByDataDescHoraDesc(Integer contratoId)` e `Optional<Reuniao> findByIdAndContratoId(Integer id, Integer contratoId)`

## 3. DTOs (`dto/projeto/`)

- [x] 3.1 Criar `dto/projeto/AgendarReuniaoProjetoRequest` (record) com `String titulo`, `LocalDate data` (`@NotNull`), `LocalTime hora`, `Boolean presencial`, `String local`, `String pauta`, `List<Integer> participantesIds`
- [x] 3.2 Criar `dto/projeto/AtualizarReuniaoProjetoRequest` (record) com `String titulo`, `LocalDate data`, `LocalTime hora`, `Boolean presencial`, `String local`, `String pauta`, `List<Integer> participantesIds` — todos opcionais
- [x] 3.3 Criar `dto/projeto/AtualizarStatusReuniaoRequest` (record) com `String status` (`@NotBlank`)
- [x] 3.4 Criar `dto/projeto/ReuniaoAcompanhamentoResponse` (record) com `Integer id`, `Integer contratoId`, `Integer empresaId`, `String empresaNome`, `String titulo`, `LocalDate data`, `LocalTime hora`, `Boolean presencial`, `String local`, `String pauta`, `String status`, `List<ParticipanteInfo> participantes` (record interna com `Integer id`, `String nomeCompleto`)
- [x] 3.5 Criar `dto/projeto/ReuniaoAcompanhamentoResumoResponse` (record) com `Integer id`, `String titulo`, `LocalDate data`, `LocalTime hora`, `String status`
- [x] 3.6 Atualizar `dto/projeto/ProjetoResponse.java`: incluir `LocalDateTime dataUltimaReuniao` e `List<ReuniaoAcompanhamentoResumoResponse> reunioesAcompanhamento`

## 4. Service — Reunião de Acompanhamento

- [x] 4.1 Criar `service/ProjetoReuniaoService.java` com dependências (`ReuniaoRepository`, `ContratoRepository`, `UsuarioRepository`, `NotificacaoRepository`)
- [x] 4.2 Implementar `agendar(Integer contratoId, AgendarReuniaoProjetoRequest req, Authentication auth)`: busca contrato (`404` se ausente); valida `dataLiberacaoFerramentas != null` (`409` `"projeto-nao-em-execucao"`); valida ownership do caller (ADMIN sempre, FUNCIONARIO somente se é responsável ou membro da equipe → `403`); valida `data + (hora||00:00) > now()` com tolerância 1 min (`400`); resolve participantes via `findAllById` e valida diferença (`404` listando IDs faltantes); cria `Reuniao` com `contrato = contrato`, `empresa = contrato.getProposta().getEmpresa()`, status `"AGENDADA"`, participantes; salva; chama `notificarReuniaoAgendada`; retorna `toResponse`
- [x] 4.3 Implementar `listar(Integer contratoId, Authentication auth)`: valida ownership (ADMIN/FUNCIONARIO equipe vê tudo; EMPRESA dona vê tudo; outros `403`); chama `findByContratoIdOrderByDataDescHoraDesc`; mapeia para `ReuniaoAcompanhamentoResponse`; retorna lista
- [x] 4.4 Implementar `buscar(Integer contratoId, Integer reuniaoId, Authentication auth)`: valida ownership; `findByIdAndContratoId` ou `404`; retorna `ReuniaoAcompanhamentoResponse`
- [x] 4.5 Implementar `atualizar(Integer contratoId, Integer reuniaoId, AtualizarReuniaoProjetoRequest req, Authentication auth)`: valida ownership e `status == AGENDADA` (`409`); aplica campos presentes; valida `data + hora > now()` se algum mudou (`400`); resolve participantes se presentes (`404`); detecta `mudou` (qualquer diff); salva; se mudou, chama `notificarReuniaoAtualizada`; retorna `toResponse`
- [x] 4.6 Implementar `atualizarStatus(Integer contratoId, Integer reuniaoId, String novoStatus, Authentication auth)`: valida `novoStatus ∈ {AGENDADA, REALIZADA, CANCELADA}` (`400`); valida ownership; lê `statusAtual`; se igual, retorna `200` sem ação; valida transição (`AGENDADA → REALIZADA|CANCELADA`; resto `409`); seta status; salva; dispara notificação correspondente (`PROJETO_REUNIAO_REALIZADA` ou `PROJETO_REUNIAO_CANCELADA`); retorna `toResponse`
- [x] 4.7 Implementar `remover(Integer contratoId, Integer reuniaoId, Authentication auth)`: valida `ROLE_ADMIN` (no service via authentication); valida pertence ao contrato; valida `status == AGENDADA` (`409`); deleta; dispara `PROJETO_REUNIAO_CANCELADA`; retorna `void`
- [x] 4.8 Implementar helpers `notificarReuniaoAgendada(Reuniao r)`, `notificarReuniaoAtualizada(Reuniao r)`, `notificarReuniaoRealizada(Reuniao r)`, `notificarReuniaoCancelada(Reuniao r)`: dedupe por `usuario.id`; alvos = empresa + responsável + equipe + participantes (para agendada/atualizada/cancelada); só empresa+responsável+equipe para realizada; mensagem inclui título e data formatada; try/catch silencioso
- [x] 4.9 Implementar `toResponse(Reuniao r)` que mapeia para `ReuniaoAcompanhamentoResponse` e `toResumo(Reuniao r)` que mapeia para `ReuniaoAcompanhamentoResumoResponse`

## 5. Service — Integração com `ProjetoService`

- [x] 5.1 Em `service/ProjetoService.java`, injetar `ReuniaoRepository` (ou `ProjetoReuniaoService` via `@Lazy` para evitar ciclo)
- [x] 5.2 Em `toResponse(Contrato c, Authentication auth)`, popular `dataUltimaReuniao` (max(`data` + (`hora`||00:00)) entre reuniões com `status ∈ {AGENDADA, REALIZADA}` e `contrato.id = c.id`; null se vazio) e `reunioesAcompanhamento` (lista resumida ordenada por data desc) quando o caller tem visibilidade (ADMIN, FUNCIONARIO equipe/responsável, EMPRESA dona)
- [x] 5.3 Quando o caller é `EMPRESA` mas o contrato tem `dataLiberacaoFerramentas == null`, manter `reunioesAcompanhamento` como `[]` e `dataUltimaReuniao` como `null` (sem reuniões nessa fase)

## 6. Controller

- [x] 6.1 Em `controller/ProjetoController.java`, injetar `ProjetoReuniaoService`
- [x] 6.2 Adicionar `POST /projetos/{id}/reunioes` (`@PreAuthorize("hasAnyRole('ADMIN','FUNCIONARIO')")`) recebendo `AgendarReuniaoProjetoRequest`; retorna `201 Created` com `ReuniaoAcompanhamentoResponse`
- [x] 6.3 Adicionar `GET /projetos/{id}/reunioes` (`@PreAuthorize("hasAnyRole('ADMIN','FUNCIONARIO','EMPRESA')")`); retorna `200 OK` com `List<ReuniaoAcompanhamentoResponse>`
- [x] 6.4 Adicionar `GET /projetos/{id}/reunioes/{reuniaoId}` (mesmos roles); retorna `ReuniaoAcompanhamentoResponse`
- [x] 6.5 Adicionar `PATCH /projetos/{id}/reunioes/{reuniaoId}` (`hasAnyRole('ADMIN','FUNCIONARIO')`) recebendo `AtualizarReuniaoProjetoRequest`
- [x] 6.6 Adicionar `PATCH /projetos/{id}/reunioes/{reuniaoId}/status` (`hasAnyRole('ADMIN','FUNCIONARIO')`) recebendo `AtualizarStatusReuniaoRequest`
- [x] 6.7 Adicionar `DELETE /projetos/{id}/reunioes/{reuniaoId}` (`hasRole('ADMIN')`); retorna `204 No Content`
- [x] 6.8 Anotar todos os novos endpoints com `@Operation`, `@SecurityRequirement(name = "Bearer")`, `@ApiResponse` para `200`/`201`/`204`/`400`/`403`/`404`/`409`

## 7. Notificações

- [x] 7.1 Confirmar reuso de `NotificacaoRepository` e padrão de mensagem dos Tópicos 5 e 6 (tipo + mensagem com data/título)
- [x] 7.2 Garantir dedupe por `usuario.id` ao notificar (evita notificação duplicada quando responsável também é participante listado)

## 8. Testes

- [x] 8.1 Teste `ProjetoReuniaoServiceTest.agendar_sucesso_contratoLiberado_notificaTodos`
- [x] 8.2 Teste `ProjetoReuniaoServiceTest.agendar_falha_contratoNaoLiberado_409`
- [x] 8.3 Teste `ProjetoReuniaoServiceTest.agendar_falha_dataNoPassado_400`
- [x] 8.4 Teste `ProjetoReuniaoServiceTest.agendar_falha_participanteInexistente_404`
- [x] 8.5 Teste `ProjetoReuniaoServiceTest.agendar_falha_funcionarioForaDaEquipe_403`
- [x] 8.6 Teste `ProjetoReuniaoServiceTest.listar_funcionarioEquipeVeTodas`, `empresaDonaVeTodas`, `empresaOutroProjeto_403`, `projetoNaoLiberado_listaVazia`
- [x] 8.7 Teste `ProjetoReuniaoServiceTest.buscar_sucesso`, `buscar_falha_reuniaoForaDoProjeto_404`
- [x] 8.8 Teste `ProjetoReuniaoServiceTest.atualizar_sucesso_dispara_PROJETO_REUNIAO_ATUALIZADA`, `atualizar_semMudancaEfetiva_naoNotifica`, `atualizar_falha_reuniaoRealizada_409`, `atualizar_falha_reuniaoCancelada_409`, `atualizar_falha_dataNoPassado_400`
- [x] 8.9 Teste `ProjetoReuniaoServiceTest.atualizarStatus_AGENDADA_para_REALIZADA_notifica`, `_para_CANCELADA_notifica`, `_idempotente_naoNotifica`, `_invalido_REALIZADA_para_AGENDADA_409`, `_invalido_CANCELADA_para_REALIZADA_409`, `_statusInvalido_400`
- [x] 8.10 Teste `ProjetoReuniaoServiceTest.remover_sucesso_admin_AGENDADA_204_notifica`, `remover_falha_funcionario_403`, `remover_falha_statusRealizada_409`
- [x] 8.11 Teste `ProjetoServiceTest.toResponse_populaDataUltimaReuniao_eListaResumida_paraFuncionarioEquipe`
- [x] 8.12 Teste `ProjetoServiceTest.toResponse_empresaDonaVeReunioes_aposLiberacao`, `_empresaDonaPreLiberacao_listaVazia`
- [ ] 8.13 Teste integração `ProjetoControllerIT` para `POST/GET/PATCH/DELETE /projetos/{id}/reunioes`, `PATCH /status`, validando códigos HTTP (`200`/`201`/`204`/`400`/`403`/`404`/`409`)
- [x] 8.14 Garantir que `ReuniaoControllerIT` (Tópico 1) **continua passando** sem mudanças (regression check)

## 9. Validação Manual

- [x] 9.1 `./mvnw clean package` passa (build limpo)
- [x] 9.2 `./mvnw test` passa (todos os testes verdes, inclusive os do Tópico 1)
- [ ] 9.3 Subir app local (`./mvnw spring-boot:run`) e verificar schema: coluna `contrato_id` em `reunioes` criada (nullable)
- [ ] 9.4 Validar via Swagger UI (`/swagger-ui.html`) que os novos endpoints aparecem em `Projetos` e que os `@ApiResponse` de erro estão documentados
- [ ] 9.5 Smoke test do fluxo completo no Swagger/curl: confirmar contrato → finalizar elenco → desbloquear ferramentas → agendar reunião → empresa lista reuniões → editar reunião → marcar REALIZADA → criar segunda reunião → cancelar (PATCH status) → tentar deletar realizada (esperar 409) → admin deleta agendada (204)
