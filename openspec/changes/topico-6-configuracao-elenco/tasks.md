## 1. Dependências e Configuração Externa

- [x] 1.1 Adicionar dependências no `pom.xml`: `com.google.api-client:google-api-client`, `com.google.apis:google-api-services-drive`, `com.google.auth:google-auth-library-oauth2-http` (versões compatíveis com Spring Boot 4.x / Java 21)
- [x] 1.2 Em `application.properties` adicionar `climbe.google.credentials-path=` (vazio em dev), `climbe.google.application-name=Climbe API`, `climbe.google.copy-folder-id=` (opcional)
- [x] 1.3 Em `application-test.properties` (criar se não existir) garantir `climbe.google.credentials-path=` vazio para forçar o `NoopGoogleSheetsClient`/mock

## 2. Modelo de Dados

- [x] 2.1 Adicionar em `model/Contrato.java` os campos `elencoFinalizadoEm` (LocalDateTime, `@Column(name = "elenco_finalizado_em")`, nullable) e `dataLiberacaoFerramentas` (LocalDateTime, `@Column(name = "data_liberacao_ferramentas")`, nullable) com getters/setters
- [x] 2.2 Atualizar `model/Planilha.java`: adicionar `nome` (`@Column(name = "nome", length = 255, nullable = false)`), `criadoPor` (`@ManyToOne @JoinColumn(name = "criado_por_id")`, nullable), `dataCriacao` (`@Column(name = "data_criacao", nullable = false)` LocalDateTime); manter `bloqueada` (Boolean, default `true` via setter no construtor de fábrica do service) e `permissaoVisualizacao` (sem mudança neste tópico)
- [x] 2.3 Criar `model/PlanilhaBackup.java` (`@Entity @Table(name = "planilha_backups")`) com `id` (IDENTITY), `planilha` (`@ManyToOne` para `Planilha`, `@JoinColumn(name = "planilha_id")`, NOT NULL), `urlCopia` (length 500, nullable), `nomeCopia` (length 255, NOT NULL), `googleFileId` (length 255, nullable), `status` (length 20), `mensagemErro` (`@Column(columnDefinition = "TEXT")`, nullable), `dataBackup` (LocalDateTime, NOT NULL), `criadoPor` (`@ManyToOne Usuario`, nullable), getters/setters
- [ ] 2.4 Verificar que `ddl-auto=update` adiciona as colunas em `contratos` e `planilhas` e cria a tabela `planilha_backups` (executar `./mvnw spring-boot:run` localmente e checar schema)

## 3. Repositórios

- [x] 3.1 Criar `repository/PlanilhaRepository.java` (extends `JpaRepository<Planilha, Integer>`) com `List<Planilha> findByContratoIdOrderByDataCriacaoAsc(Integer contratoId)` e `Optional<Planilha> findByIdAndContratoId(Integer id, Integer contratoId)`
- [x] 3.2 Criar `repository/PlanilhaBackupRepository.java` (extends `JpaRepository<PlanilhaBackup, Integer>`) com `Optional<PlanilhaBackup> findFirstByPlanilhaIdOrderByDataBackupDesc(Integer planilhaId)` e `List<PlanilhaBackup> findByPlanilhaIdOrderByDataBackupDesc(Integer planilhaId)`

## 4. DTOs (`dto/projeto/`)

- [x] 4.1 Criar `dto/projeto/AjustarResponsavelProjetoRequest` (record) com `Integer usuarioId` (validar `@NotNull` no service)
- [x] 4.2 Criar `dto/projeto/AdicionarMembroProjetoRequest` (record) com `Integer usuarioId`
- [x] 4.3 Criar `dto/projeto/CriarPlanilhaRequest` (record) com `String nome` e `String urlGoogleSheets`
- [x] 4.4 Criar `dto/projeto/PlanilhaResumoResponse` (record) com `Integer id`, `String nome`, `String urlGoogleSheets`, `Boolean bloqueada`, `LocalDateTime dataCriacao`, `LocalDateTime ultimoBackupEm`, `String ultimoBackupStatus`
- [x] 4.5 Criar `dto/projeto/PlanilhaBackupResponse` (record) com `Integer id`, `String urlCopia`, `String nomeCopia`, `String googleFileId`, `String status`, `String mensagemErro`, `LocalDateTime dataBackup`
- [x] 4.6 Criar `dto/projeto/FinalizarElencoResponse` (record) com `ProjetoResponse projeto` e `List<PlanilhaBackupResponse> backupsExecutados`
- [x] 4.7 Atualizar `dto/projeto/ProjetoResponse.java`: incluir `LocalDateTime elencoFinalizadoEm`, `LocalDateTime dataLiberacaoFerramentas`, `List<PlanilhaResumoResponse> planilhas`

## 5. Cliente Google Sheets (boundary externo)

- [x] 5.1 Criar `service/external/GoogleSheetsClient.java` (interface) com método `CopiaResultado copiar(String urlOriginal, String nomeCopia)` e classe interna/record `CopiaResultado(boolean sucesso, String googleFileId, String urlCopia, String mensagemErro)`
- [x] 5.2 Criar `service/external/util/GoogleSheetsUrlParser.java`: método `String extrairFileId(String url)` usando regex `\/d\/([a-zA-Z0-9_-]+)`; lança `IllegalArgumentException` se não casar
- [x] 5.3 Criar `service/external/GoogleSheetsClientImpl.java` (`@Component @ConditionalOnProperty(name = "climbe.google.credentials-path", matchIfMissing = false)`) usando `Drive` (`com.google.api.services.drive.Drive`) com service account: chama `drive.files().copy(fileId, new File().setName(nomeCopia).setParents(folderId != null ? List.of(folderId) : null)).execute()`; mapeia exceção `GoogleJsonResponseException` em `CopiaResultado.sucesso=false` com mensagem
- [x] 5.4 Criar `service/external/NoopGoogleSheetsClient.java` (`@Component @ConditionalOnMissingBean(GoogleSheetsClient.class)`) retornando `CopiaResultado.sucesso=false, mensagemErro="Google Sheets não configurado"` — permite o app subir em dev
- [x] 5.5 Criar `config/GoogleSheetsConfig.java`: lê `climbe.google.credentials-path`, `climbe.google.application-name`, `climbe.google.copy-folder-id`; cria beans `GoogleCredentials` (via `GoogleCredentials.fromStream(new FileInputStream(path)).createScoped(List.of(DriveScopes.DRIVE_FILE))`) e `Drive` (via `new Drive.Builder(...).setApplicationName(...).build()`) somente quando o path está presente

## 6. Service — Planilhas e Backup

- [x] 6.1 Criar `service/PlanilhaService.java` com dependências (`PlanilhaRepository`, `ContratoRepository`, `PlanilhaBackupRepository`, `UsuarioRepository`)
- [x] 6.2 Implementar `criar(Integer contratoId, CriarPlanilhaRequest req, Usuario autenticado)`: valida contrato existe e `dataConfirmacao != null` (`409`); valida URL casa com regex do Google Sheets (`400`); cria `Planilha` com `bloqueada=true`, `dataCriacao=now()`, `criadoPor=autenticado`; persiste; retorna `PlanilhaResumoResponse`
- [x] 6.3 Implementar `listar(Integer contratoId, Authentication auth)`: aplica visibilidade — ADMIN/FUNCIONARIO da equipe retorna lista completa; EMPRESA dona com `dataLiberacaoFerramentas != null` retorna lista; EMPRESA dona com `dataLiberacaoFerramentas == null` retorna lista vazia; outros → `403`
- [x] 6.4 Implementar `remover(Integer contratoId, Integer planilhaId)`: valida planilha existe e pertence ao contrato (`404`); valida `dataLiberacaoFerramentas == null` (`409`); deleta (cascade em PlanilhaBackup via `@OnDelete` ou explicit `deleteByPlanilhaId`)
- [x] 6.5 Implementar `toResumoResponse(Planilha p)`: consulta `findFirstByPlanilhaIdOrderByDataBackupDesc` para popular `ultimoBackupEm`/`ultimoBackupStatus`
- [x] 6.6 Criar `service/PlanilhaBackupService.java` com dependências (`GoogleSheetsClient`, `PlanilhaBackupRepository`, `PlanilhaRepository`, `UsuarioRepository`)
- [x] 6.7 Implementar `backupar(Integer contratoId, Integer planilhaId, Usuario autenticado)`: valida planilha pertence ao contrato (`404`); monta `nomeCopia = planilha.nome + " [BACKUP " + DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(LocalDateTime.now()) + "]"`; chama `googleSheetsClient.copiar(planilha.urlGoogleSheets, nomeCopia)`; persiste `PlanilhaBackup` com resultado (status `SUCESSO`/`FALHA`, mensagem truncada em 2000 chars); retorna `PlanilhaBackupResponse` + booleano de sucesso (para o controller mapear 201 vs 502)
- [x] 6.8 Implementar `listarBackups(Integer contratoId, Integer planilhaId)`: valida planilha pertence ao contrato; chama `findByPlanilhaIdOrderByDataBackupDesc`; mapeia para DTO
- [x] 6.9 Implementar `ultimoBackupSucesso(Integer planilhaId)`: retorna `true` se `findFirstByPlanilhaIdOrderByDataBackupDesc` existe e tem `status=SUCESSO`

## 7. Service — Configuração de Elenco e Desbloqueio (em `ProjetoService`)

- [x] 7.1 Adicionar em `service/ProjetoService.java` injeções para `PlanilhaRepository`, `PlanilhaBackupService` (resolver ciclo se necessário via `@Lazy`)
- [x] 7.2 Implementar `ajustarResponsavelProjeto(Integer contratoId, Integer usuarioId)`: valida `dataConfirmacao != null && elencoFinalizadoEm == null` (`409`); valida usuário existe (`404`); seta `profissionalResponsavel`; notifica novo responsável (`PROJETO_ELENCO_AJUSTADO`); retorna `ProjetoResponse`
- [x] 7.3 Implementar `adicionarMembroProjeto(Integer contratoId, Integer usuarioId)`: mesmas validações; verifica membro não-duplicado (`409`); adiciona à `equipe`; notifica membro
- [x] 7.4 Implementar `removerMembroProjeto(Integer contratoId, Integer usuarioId)`: valida janela; valida membro presente (`404`); remove; notifica membro removido
- [x] 7.5 Implementar `finalizarElenco(Integer contratoId)`: valida `dataConfirmacao != null`, `elencoFinalizadoEm == null`, `profissionalResponsavel != null`, `equipe.size() >= 1` (cada uma `409` com mensagem específica); seta `elencoFinalizadoEm=now()`; para cada planilha do contrato, chama `planilhaBackupService.backupar` (best-effort, coletando resultados); notifica empresa + responsável + equipe (`PROJETO_ELENCO_FINALIZADO`); retorna `FinalizarElencoResponse` com `projeto` e `backupsExecutados`
- [x] 7.6 Implementar `desbloquearFerramentas(Integer contratoId)`: valida `elencoFinalizadoEm != null`, `dataLiberacaoFerramentas == null` (`409`); busca planilhas; para cada planilha, valida `ultimoBackupSucesso` — se alguma falha, retorna `409` com lista de IDs/nomes pendentes; em transação, marca todas as planilhas `bloqueada=false` e `Contrato.dataLiberacaoFerramentas=now()`; notifica empresa + responsável + equipe (`PROJETO_FERRAMENTAS_LIBERADAS`, msg `"N planilhas liberadas"`); retorna `ProjetoResponse`
- [x] 7.7 Atualizar `toResponse(Contrato c, ...)` para popular `elencoFinalizadoEm`, `dataLiberacaoFerramentas` e `planilhas` (lista resumida via `planilhaService.listar` respeitando ownership/role do caller)

## 8. Controller

- [x] 8.1 Em `controller/ProjetoController.java`, adicionar `PUT /projetos/{id}/responsavel` (`@PreAuthorize("hasAnyRole('ADMIN','FUNCIONARIO')")`) recebendo `AjustarResponsavelProjetoRequest`
- [x] 8.2 Adicionar `POST /projetos/{id}/equipe` e `DELETE /projetos/{id}/equipe/{usuarioId}` (mesmos roles)
- [x] 8.3 Adicionar `POST /projetos/{id}/elenco/finalizar` retornando `FinalizarElencoResponse`
- [x] 8.4 Adicionar `POST /projetos/{id}/ferramentas/desbloquear`
- [x] 8.5 Adicionar `POST /projetos/{id}/planilhas` (201 Created) e `GET /projetos/{id}/planilhas`
- [x] 8.6 Adicionar `POST /projetos/{id}/planilhas/{planilhaId}/backup` — mapear `sucesso=true` para `201 Created`, `sucesso=false` para `502 Bad Gateway` (`ResponseEntity.status(502).body(...)`)
- [x] 8.7 Adicionar `GET /projetos/{id}/planilhas/{planilhaId}/backups`
- [x] 8.8 Adicionar `DELETE /projetos/{id}/planilhas/{planilhaId}` (204 No Content)
- [x] 8.9 Anotar todos os novos endpoints com `@Operation`, `@SecurityRequirement`, `@ApiResponse` para `200`/`201`/`204`/`400`/`403`/`404`/`409`/`502`

## 9. Notificações

- [x] 9.1 No `ProjetoService`, adicionar helpers `notificarMembroAjuste(Usuario u, String acao)` (`PROJETO_ELENCO_AJUSTADO`), `notificarFinalizacaoElenco(...)` (`PROJETO_ELENCO_FINALIZADO`), `notificarDesbloqueio(int qtdPlanilhas)` (`PROJETO_FERRAMENTAS_LIBERADAS`) — todos best-effort `try/catch` silencioso
- [x] 9.2 Reusar `NotificacaoRepository` e o padrão de mensagem dos Tópicos 4 e 5

## 10. Testes

- [x] 10.1 Teste `PlanilhaServiceTest.criar_sucesso`, `criar_falha_contratoNaoConfirmado` (`409`), `criar_falha_urlInvalida` (`400`)
- [x] 10.2 Teste `PlanilhaServiceTest.listar_funcionarioEquipeVeTodas`, `empresaAntesDaLiberacao_listaVazia`, `empresaAposLiberacao_veTodas`, `funcionarioForaDaEquipe_403`
- [x] 10.3 Teste `PlanilhaServiceTest.remover_sucesso`, `remover_falha_aposLiberacao` (`409`), `remover_falha_planilhaInexistente` (`404`)
- [x] 10.4 Teste `PlanilhaBackupServiceTest.backupar_sucesso_persisteRegistro` (mock `GoogleSheetsClient` retorna sucesso)
- [x] 10.5 Teste `PlanilhaBackupServiceTest.backupar_falha_persisteFALHA_eRetornaIndicadorDeFalha` (mock retorna sucesso=false)
- [x] 10.6 Teste `PlanilhaBackupServiceTest.listarBackups_ordemDescendente`
- [x] 10.7 Teste `PlanilhaBackupServiceTest.ultimoBackupSucesso_true_quandoUltimoSUCESSO` e `_false_quandoUltimoFALHA` e `_false_quandoSemBackups`
- [x] 10.8 Teste `ProjetoServiceTest.ajustarResponsavelProjeto_sucesso_eNotifica`, `_falha_quandoElencoFinalizado` (`409`), `_falha_quandoUsuarioInexistente` (`404`), `_falha_quandoContratoNaoConfirmado` (`409`)
- [x] 10.9 Teste `ProjetoServiceTest.adicionarMembroProjeto_sucesso_eNotifica`, `_falha_quandoJaMembro` (`409`), `_falha_quandoElencoFinalizado` (`409`)
- [x] 10.10 Teste `ProjetoServiceTest.removerMembroProjeto_sucesso_eNotifica`, `_falha_quandoNaoMembro` (`404`), `_falha_quandoElencoFinalizado` (`409`)
- [x] 10.11 Teste `ProjetoServiceTest.finalizarElenco_sucesso_disparaBackups_eNotificaTodos` (com mock `GoogleSheetsClient` SUCESSO)
- [x] 10.12 Teste `ProjetoServiceTest.finalizarElenco_sucesso_semPlanilhas_backupsExecutadosVazio`
- [x] 10.13 Teste `ProjetoServiceTest.finalizarElenco_sucesso_comBackupFALHA_retornaResposta_eRegistraFalha`
- [x] 10.14 Teste `ProjetoServiceTest.finalizarElenco_falha_quandoElencoVazio` (`409`), `_quandoSemResponsavel` (`409`), `_quandoJaFinalizado` (`409`), `_quandoContratoNaoConfirmado` (`409`)
- [x] 10.15 Teste `ProjetoServiceTest.desbloquearFerramentas_sucesso_todasPlanilhasComUltimoSUCESSO_marcaBloqueadaFalse_eGravaData_eNotifica`
- [x] 10.16 Teste `ProjetoServiceTest.desbloquearFerramentas_sucesso_semPlanilhas_marcaData`
- [x] 10.17 Teste `ProjetoServiceTest.desbloquearFerramentas_falha_quandoPlanilhaSemBackup` (`409`), `_quandoUltimoBackupFALHA` (`409`), `_quandoElencoNaoFinalizado` (`409`), `_quandoJaLiberado` (`409`)
- [x] 10.18 Teste `ProjetoServiceTest.toResponse_populaElencoFinalizadoEm_eDataLiberacao_eListaPlanilhasRespeitandoRole` (FUNCIONARIO vê todas; EMPRESA pré-liberação vê vazia; EMPRESA pós-liberação vê todas)
- [x] 10.19 Teste integração `ProjetoControllerIT` para os novos endpoints: `PUT /responsavel`, `POST /equipe`, `DELETE /equipe/{id}`, `POST /elenco/finalizar`, `POST /ferramentas/desbloquear`, `POST /planilhas`, `GET /planilhas`, `POST /planilhas/{pid}/backup` (200 e 502), `GET /planilhas/{pid}/backups`, `DELETE /planilhas/{pid}`
- [x] 10.20 Teste `GoogleSheetsUrlParserTest`: URL válida extrai fileId; URL sem `/d/` lança `IllegalArgumentException`
- [x] 10.21 Garantir `application-test.properties` força `NoopGoogleSheetsClient` ausente (mock injetado via `@MockBean GoogleSheetsClient` nos testes que precisam controlar o comportamento)

## 11. Validação Manual

- [x] 11.1 `./mvnw clean package` passa (build limpo)
- [x] 11.2 `./mvnw test` passa (todos os testes verdes)
- [ ] 11.3 Subir app local (`./mvnw spring-boot:run`) e verificar schema: colunas em `contratos`/`planilhas` e tabela `planilha_backups` criadas
- [ ] 11.4 Validar via Swagger UI (`/swagger-ui.html`) que os novos endpoints aparecem em `Projetos` e que os `@ApiResponse` de erro estão documentados
- [ ] 11.5 Smoke test do fluxo completo no Swagger/curl: confirmar contrato → ajustar responsável via projeto → adicionar membro → cadastrar planilha → backup manual (com mock/no-op respondendo FALHA, observar 502) → finalizar elenco → desbloquear (observar 409 por backups faltando) → ajustar credenciais reais ou stub para SUCESSO → re-finalizar/refazer backup → desbloquear com sucesso
