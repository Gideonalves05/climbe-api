## 1. Dependências e Configuração

- [x] 1.1 Adicionar dependência `com.github.librepdf:openpdf` (versão 2.0.x ou 1.3.x estável) no `pom.xml` — compatível com Java 21 / Spring Boot 4.x
- [x] 1.2 Em `application.properties` adicionar `climbe.relatorios.storage-path=./storage/relatorios`
- [x] 1.3 Em `application-test.properties` (criar se não existir) ajustar `climbe.relatorios.storage-path` para um diretório temporário (`${java.io.tmpdir}/climbe-test-relatorios`)
- [x] 1.4 Adicionar `ENCERRADO` como constante em `model/StatusContrato.java`
- [ ] 1.5 Criar diretório `./storage/relatorios/` no checkout (gitignore mantido) — runtime cria automaticamente se ausente

## 2. Modelo de Dados

- [x] 2.1 Adicionar em `model/Contrato.java` o campo `dataEncerramento` (LocalDateTime, `@Column(name = "data_encerramento")`, nullable) com getter/setter
- [x] 2.2 Atualizar `model/Relatorio.java`: adicionar `versao` (Integer, NOT NULL, `@Column(name = "versao")`), `tituloProjeto` (`@Column(name = "titulo_projeto", length = 255)`), `analiseConsolidada` (`@Column(name = "analise_consolidada", columnDefinition = "TEXT")`), `apresentadoEm` (`@Column(name = "apresentado_em")`, LocalDateTime, nullable), `criadoPor` (`@ManyToOne @JoinColumn(name = "criado_por_id")`, nullable), `dataCriacao` (`@Column(name = "data_criacao", nullable = false)` LocalDateTime); ampliar `urlPdf` para `length = 500`; manter `dataEnvio` por compatibilidade (não usar nas novas operações)
- [ ] 2.3 Verificar que `ddl-auto=update` adiciona `data_encerramento` em `contratos` e as novas colunas em `relatorios` (executar `./mvnw spring-boot:run` localmente e checar schema)

## 3. Repositório

- [x] 3.1 Criar `repository/RelatorioRepository.java` (extends `JpaRepository<Relatorio, Integer>`) com `Optional<Relatorio> findByContratoId(Integer contratoId)`

## 4. DTOs (`dto/projeto/`)

- [x] 4.1 Criar `dto/projeto/GerarRelatorioRequest` (record) com `String analiseConsolidada` (opcional)
- [x] 4.2 Criar `dto/projeto/RelatorioResponse` (record) consolidado: `Integer id`, `Integer contratoId`, `Integer versao`, `LocalDateTime geradoEm`, `LocalDateTime apresentadoEm`, `String urlDownload`, `String analiseConsolidada`, `String criadoPor` (nome), `IdentificacaoSecao identificacao`, `EquipeSecao equipe`, `MarcosSecao marcos`, `List<ReuniaoResumida> reunioes`, `List<PlanilhaResumida> planilhas` — usar records internas (`IdentificacaoSecao(String cnpj, String razaoSocial, String fantasia, String representante, String contatos)`, `EquipeSecao(String responsavelNome, List<String> membros)`, `MarcosSecao(LocalDate dataConfirmacao, LocalDate prazoConclusao, LocalDateTime elencoFinalizadoEm, LocalDateTime dataLiberacaoFerramentas, LocalDateTime dataEncerramento)`, `ReuniaoResumida(LocalDate data, LocalTime hora, String titulo, String status)`, `PlanilhaResumida(String nome, String urlGoogleSheets, LocalDateTime ultimoBackupEm, String ultimoBackupStatus)`)
- [x] 4.3 Criar `dto/projeto/RelatorioResumoResponse` (record) com `Integer id`, `Integer versao`, `LocalDateTime geradoEm`, `LocalDateTime apresentadoEm`, `String urlDownload`
- [x] 4.4 Atualizar `dto/projeto/ProjetoResponse.java`: incluir `LocalDateTime dataEncerramento` e `RelatorioResumoResponse relatorio` (nullable)

## 5. Geração de PDF (boundary)

- [x] 5.1 Criar `service/relatorio/PdfRelatorioGenerator.java` (interface) com método `byte[] gerar(RelatorioContexto ctx)` e tipo interno `RelatorioContexto` (record com todos os dados agregados pelo `RelatorioService`)
- [x] 5.2 Criar `service/relatorio/OpenPdfRelatorioGenerator.java` (`@Component @Primary`) implementando `gerar` com OpenPDF: cria `Document`, abre `ByteArrayOutputStream`, chama `PdfWriter.getInstance`, popula capa (Paragraph título + empresa), seção identificação (Paragraph + Table 2 colunas), seção equipe (Paragraph + lista), seção marcos (Table de datas), seção reuniões realizadas (Table), seção planilhas (Table), seção análise consolidada (Paragraph com `Phrase` multi-linha), rodapé (versão + gerador + timestamp); fecha Document; retorna `baos.toByteArray()`
- [x] 5.3 Criar `service/relatorio/RelatorioStorage.java` (`@Component`): construtor com `@Value("${climbe.relatorios.storage-path}")`; método `String salvar(Integer contratoId, Integer versao, byte[] bytes)` → grava em `{base}/{contratoId}/v{versao}.pdf` (cria diretórios se ausentes); retorna path relativo `{contratoId}/v{versao}.pdf`; método `Resource carregar(String relativePath)` → valida `Path.normalize().startsWith(basePath)` (anti-path-traversal); retorna `UrlResource(file:...)`; método `boolean existe(String relativePath)`

## 6. Service — Relatório

- [x] 6.1 Criar `service/RelatorioService.java` com dependências (`RelatorioRepository`, `ContratoRepository`, `PlanilhaRepository`, `PlanilhaBackupRepository`, `ReuniaoRepository`, `UsuarioRepository`, `PdfRelatorioGenerator`, `RelatorioStorage`, `NotificacaoRepository`)
- [x] 6.2 Implementar `gerar(Integer contratoId, GerarRelatorioRequest req, Authentication auth)`: busca contrato (`404`); valida `dataLiberacaoFerramentas != null && dataEncerramento == null` (`409`); valida ownership (ADMIN ou FUNCIONARIO equipe/responsável, else `403`); busca `Relatorio` existente; calcula `versao = (existente?.versao ?? 0) + 1`; agrega `RelatorioContexto` (proposta → empresa, equipe, marcos, reuniões com `status=REALIZADA` via `findByContratoIdOrderByDataDescHoraDesc`, planilhas via `findByContratoIdOrderByDataCriacaoAsc`, último backup por planilha); chama `pdfGenerator.gerar(ctx)`; tenta `storage.salvar(...)` (try/catch — retorna `500` `"falha-na-geracao-do-pdf"` se falhar, sem persistir Relatorio); upserta `Relatorio` (cria ou atualiza versão/urlPdf/analiseConsolidada/criadoPor/dataCriacao/tituloProjeto); **preserva** `apresentadoEm` se já estiver setado; notifica responsável + equipe com `PROJETO_RELATORIO_GERADO` (best-effort); retorna `RelatorioResponse` populando todas as seções a partir do contrato vivo
- [x] 6.3 Implementar `obter(Integer contratoId, Authentication auth)`: busca `Relatorio` (`404` se ausente); valida visibilidade (ADMIN/FUNCIONARIO equipe sempre; EMPRESA dona somente se `apresentadoEm != null`, else `403`); monta e retorna `RelatorioResponse`
- [x] 6.4 Implementar `obterPdf(Integer contratoId, Authentication auth)`: mesma visibilidade do `obter`; carrega `Resource` via `RelatorioStorage.carregar(relatorio.urlPdf)`; valida existência (`404`); retorna `Resource` + `filename` (`relatorio-projeto-{contratoId}-v{versao}.pdf`)
- [x] 6.5 Implementar `apresentar(Integer contratoId, Authentication auth)`: busca `Relatorio` (`404`); valida ADMIN ou FUNCIONARIO equipe (`403`); valida `apresentadoEm == null` (`409`); valida `analiseConsolidada != null && !trim().isEmpty()` (`409` `"analise-consolidada-obrigatoria"`); seta `apresentadoEm=now()`; notifica empresa + responsável + equipe com `PROJETO_RELATORIO_APRESENTADO`; retorna `RelatorioResponse`
- [x] 6.6 Implementar helper `notificar(String tipo, Contrato c, boolean incluirEmpresa, String mensagem)` reutilizando padrão dos Tópicos 5–7 (try/catch silencioso)

## 7. Service — Encerramento e gatings dos Tópicos 6 e 7

- [x] 7.1 Em `service/ProjetoService.java`, adicionar `encerrar(Integer contratoId, Authentication auth)`: valida ADMIN (`403`); busca contrato (`404`); valida `dataLiberacaoFerramentas != null` (`409`); valida `dataEncerramento == null` (`409`); busca `Relatorio` (`409` `"relatorio-nao-gerado"` se ausente); valida `apresentadoEm != null` (`409` `"relatorio-nao-apresentado"`); em transação: seta `dataEncerramento=now()`, `status="ENCERRADO"`; notifica empresa + responsável + equipe com `PROJETO_ENCERRADO`; retorna `ProjetoResponse`
- [x] 7.2 Atualizar `finalizarElenco` e `desbloquearFerramentas` em `ProjetoService.java` para incluir validação `dataEncerramento == null` (`409` `"projeto-encerrado"`)
- [x] 7.3 Atualizar `service/ProjetoReuniaoService.java` (do Tópico 7): em `agendar`, `atualizar`, `atualizarStatus`, `remover`, adicionar validação `Contrato.dataEncerramento == null` (`409` `"projeto-encerrado"`)
- [x] 7.4 Em `ProjetoService.toResponse(...)`, popular `dataEncerramento` (sempre que existir) e `relatorio` (resumo, considerando regra de visibilidade da EMPRESA — só após `apresentadoEm != null`); refletir `status="ENCERRADO"` no DTO

## 8. Controller

- [x] 8.1 Em `controller/ProjetoController.java`, injetar `RelatorioService`
- [x] 8.2 Adicionar `POST /projetos/{id}/relatorio` (`hasAnyRole('ADMIN','FUNCIONARIO')`) recebendo `GerarRelatorioRequest` (opcional, `@RequestBody(required = false)`); retornar `201` na primeira geração e `200` em re-gerações (detectar via flag retornado do service)
- [x] 8.3 Adicionar `GET /projetos/{id}/relatorio` (`hasAnyRole('ADMIN','FUNCIONARIO','EMPRESA')`); retorna `RelatorioResponse`
- [x] 8.4 Adicionar `GET /projetos/{id}/relatorio/pdf` (`hasAnyRole('ADMIN','FUNCIONARIO','EMPRESA')`); retorna `ResponseEntity<Resource>` com `Content-Type=application/pdf`, `Content-Disposition=attachment; filename="relatorio-projeto-{id}-v{versao}.pdf"`
- [x] 8.5 Adicionar `POST /projetos/{id}/relatorio/apresentar` (`hasAnyRole('ADMIN','FUNCIONARIO')`); retorna `RelatorioResponse`
- [x] 8.6 Adicionar `POST /projetos/{id}/encerrar` (`hasRole('ADMIN')`); retorna `ProjetoResponse`
- [x] 8.7 Anotar todos os novos endpoints com `@Operation`, `@SecurityRequirement(name="Bearer")`, `@ApiResponse` para `200`/`201`/`400`/`403`/`404`/`409`/`500`

## 9. Notificações

- [x] 9.1 Reusar `NotificacaoRepository` com tipos novos: `PROJETO_RELATORIO_GERADO`, `PROJETO_RELATORIO_APRESENTADO`, `PROJETO_ENCERRADO`
- [x] 9.2 Garantir dedupe por `usuario.id` quando responsável também é membro da equipe

## 10. Testes

- [x] 10.1 Teste `RelatorioServiceTest.gerar_primeiraVez_persisteVersao1_salvaPdf_notificaEquipe`
- [x] 10.2 Teste `RelatorioServiceTest.gerar_segundaVez_incrementaVersao_preservaApresentadoEm`
- [x] 10.3 Teste `RelatorioServiceTest.gerar_falhaNoStorage_naoPersisteRelatorio_500` (mock `RelatorioStorage.salvar` lançar IOException)
- [x] 10.4 Teste `RelatorioServiceTest.gerar_falha_contratoNaoLiberado_409`, `_projetoEncerrado_409`
- [x] 10.5 Teste `RelatorioServiceTest.gerar_falha_empresa_403`, `_funcionarioForaDaEquipe_403`
- [x] 10.6 Teste `RelatorioServiceTest.obter_funcionarioVeRascunho`, `empresaVeApresentado`, `empresaPreApresentacao_403`, `naoExiste_404`
- [ ] 10.7 Teste `RelatorioServiceTest.obterPdf_funcionario_200_bytes`, `empresaPreApresentacao_403`, `arquivoAusente_404`
- [x] 10.8 Teste `RelatorioServiceTest.apresentar_sucesso_setaApresentadoEm_notifica`, `_falha_jaApresentado_409`, `_falha_analiseVazia_409`, `_falha_relatorioInexistente_404`
- [x] 10.9 Teste `ProjetoServiceTest.encerrar_sucesso_admin_relatorioApresentado_marcaDataEStatus_notifica`
- [x] 10.10 Teste `ProjetoServiceTest.encerrar_falha_funcionario_403`
- [x] 10.11 Teste `ProjetoServiceTest.encerrar_falha_semRelatorio_409`, `_relatorioNaoApresentado_409`, `_jaEncerrado_409`, `_contratoNaoLiberado_409`
- [x] 10.12 Teste `ProjetoServiceTest.finalizarElenco_falha_quandoProjetoEncerrado_409` (regressão Tópico 6 com novo gating)
- [x] 10.13 Teste `ProjetoServiceTest.desbloquearFerramentas_falha_quandoProjetoEncerrado_409`
- [x] 10.14 Teste `ProjetoReuniaoServiceTest.agendar_falha_quandoProjetoEncerrado_409`, `atualizar_falha_quandoProjetoEncerrado_409`, `atualizarStatus_falha_quandoProjetoEncerrado_409`, `remover_falha_quandoProjetoEncerrado_409`
- [x] 10.15 Teste `ProjetoServiceTest.toResponse_populaDataEncerramento_eRelatorioResumo_paraFuncionario`
- [x] 10.16 Teste `ProjetoServiceTest.toResponse_empresaPreApresentacao_relatorioNull`, `_empresaPosApresentacao_relatorioPopulado`
- [x] 10.17 Teste `OpenPdfRelatorioGeneratorTest.gerar_retornaBytesValidos_assinaturaPDF` (verifica que bytes começam com `%PDF-`)
- [x] 10.18 Teste `RelatorioStorageTest.salvar_criaArquivoEDiretorio`, `carregar_pathValido_retornaResource`, `carregar_pathTraversal_lancaException`
- [ ] 10.19 Teste integração `ProjetoControllerIT` para `POST/GET /relatorio`, `GET /relatorio/pdf`, `POST /relatorio/apresentar`, `POST /encerrar` — validar códigos HTTP, `Content-Type=application/pdf` no PDF e regressões dos gatings nos endpoints dos Tópicos 6 e 7
- [x] 10.20 Garantir testes existentes dos Tópicos 6 e 7 continuam passando após a adição do gating `dataEncerramento == null`

## 11. Validação Manual

- [x] 11.1 `./mvnw clean package` passa (build limpo)
- [x] 11.2 `./mvnw test` passa (todos os testes verdes, incluindo regressões dos Tópicos 6 e 7)
- [ ] 11.3 Subir app local (`./mvnw spring-boot:run`); verificar schema: coluna `data_encerramento` em `contratos` e novas colunas em `relatorios`
- [ ] 11.4 Validar via Swagger UI (`/swagger-ui.html`) que os novos endpoints aparecem em `Projetos` com `@ApiResponse` documentados
- [ ] 11.5 Smoke test end-to-end no Swagger/curl: confirmar contrato → finalizar elenco → desbloquear → agendar/realizar 2 reuniões → cadastrar planilha → gerar relatório v1 (sem análise) → re-gerar v2 com análise → tentar apresentar sem análise (esperar 409 — depois de re-gerar com análise, ok) → apresentar → empresa cliente acessa `GET /relatorio` e `/pdf` (200) → encerrar → tentar agendar reunião nova (esperar 409 `projeto-encerrado`) → tentar `finalizar elenco` novamente (esperar 409) → verificar `dataEncerramento` e `status="ENCERRADO"` em `GET /projetos/{id}`
- [ ] 11.6 Abrir o PDF gerado em um leitor real (Preview/Acrobat) e validar visualmente: capa, seções, tabelas, análise consolidada, rodapé
