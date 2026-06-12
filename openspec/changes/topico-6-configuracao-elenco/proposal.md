## Why

O Tópico 5 (`topico-5-confirmacao-cadastro`) entrega o `Contrato` confirmado (`dataConfirmacao != null`, `prazoConclusao` definido) e dispara a primeira rodada de notificações. O passo 6 do Climbe.MD ("Seleção e Configuração do Elenco") é a virada entre a confirmação administrativa e a execução: o analista chefe **revisa e ajusta o elenco** que já foi definido no Tópico 3, agora à luz do projeto confirmado; em seguida o sistema **faz a cópia de segurança das planilhas vinculadas ao contrato** via Google Sheets API; e por fim **desbloqueia as ferramentas** (planilhas, e implicitamente pastas/documentos/contratos via permissão) para a empresa cliente e a equipe alocada. Hoje, após a confirmação, a equipe está congelada — `designacao-equipe-contrato` só permite alterações em `RASCUNHO`/`RECUSADO`. Não há endpoint para acionar backup nem para liberar a `Planilha.bloqueada=false`, embora a entidade `Planilha` já exista no modelo. O Tópico 6 fecha essa lacuna entregando os gatilhos operacionais que abrem o projeto para execução no Tópico 7.

## What Changes

- Reabertura controlada da gestão de elenco pós-confirmação: novos endpoints `PUT /projetos/{id}/responsavel`, `POST /projetos/{id}/equipe` e `DELETE /projetos/{id}/equipe/{usuarioId}` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` ajustarem profissional responsável e equipe **em contratos confirmados e ainda não-finalizados** (i.e., `dataConfirmacao != null` e `elencoFinalizadoEm == null`). Os endpoints do Tópico 3 (`/contratos/{id}/responsavel|equipe`) continuam restritos a `RASCUNHO`/`RECUSADO` — não há mudança neles.
- Endpoint `POST /projetos/{id}/elenco/finalizar` para o analista chefe travar o elenco e disparar a sequência operacional do passo 6: marca `Contrato.elencoFinalizadoEm`, dispara backup das planilhas vinculadas, e (em sucesso) habilita o desbloqueio. Notifica empresa cliente, profissional responsável e cada membro da equipe.
- Endpoint `POST /projetos/{id}/planilhas` para cadastrar uma planilha do Google Sheets vinculada ao contrato (URL + nome) — pré-condição para haver algo para backupear/desbloquear; faltava CRUD para a entidade `Planilha`.
- Endpoint `GET /projetos/{id}/planilhas` para listar planilhas do projeto (visível a `ADMIN`/`FUNCIONARIO` da equipe e à empresa cliente dona após desbloqueio).
- Endpoint `POST /projetos/{id}/planilhas/{planilhaId}/backup` para acionar manualmente backup de uma planilha (caso a Climbe queira refazer; chamado também internamente em `finalizar`).
- Integração com **Google Sheets API** para o backup real: o sistema chama `files.copy` no Google Drive da Climbe, gerando uma cópia com sufixo `[BACKUP YYYY-MM-DD HH:mm]`. URL da cópia é persistida na nova entidade `PlanilhaBackup`. Erros da API são reportados ao caller como `502 Bad Gateway` com mensagem de diagnóstico; o estado da `Planilha` original não é afetado.
- Endpoint `POST /projetos/{id}/ferramentas/desbloquear` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` (analista chefe ou responsável) liberar as ferramentas do projeto: marca `Planilha.bloqueada = false` em todas as planilhas vinculadas, grava `Contrato.dataLiberacaoFerramentas`, e notifica empresa + equipe. Pré-condição: `elencoFinalizadoEm != null` (elenco travado) **e** todas as planilhas com pelo menos um backup com sucesso (`PlanilhaBackup` mais recente em status `SUCESSO`).
- Endpoint `GET /projetos/{id}/planilhas/{planilhaId}/backups` para listar o histórico de backups de uma planilha (`ADMIN`/`FUNCIONARIO`).
- Inclusão dos novos atributos (`elencoFinalizadoEm`, `dataLiberacaoFerramentas`) em `ProjetoResponse` e da lista de planilhas (resumida) na visão consolidada `GET /projetos/{id}`.
- Notificações:
  - Ao **alterar elenco pós-confirmação**: novo membro adicionado / responsável trocado recebem `tipo=PROJETO_ELENCO_AJUSTADO`. Membro removido também é notificado.
  - Ao **finalizar elenco**: empresa cliente + responsável + equipe (`tipo=PROJETO_ELENCO_FINALIZADO`).
  - Ao **desbloquear ferramentas**: empresa cliente + responsável + equipe (`tipo=PROJETO_FERRAMENTAS_LIBERADAS`, mensagem inclui contagem de planilhas liberadas).
  - Backup é evento interno — não dispara notificação isolada; o sucesso/falha aparece no resultado da chamada e nos backups listados.

## Capabilities

### New Capabilities

- `configuracao-elenco-projeto`: Gestão da seleção e ajuste do elenco do contrato pós-confirmação (responsável + equipe), travamento explícito do elenco (`finalizar`) que sela a configuração para execução, e notificações associadas. Cobre os passos 6.1 e 6.2 do Climbe.MD.
- `planilhas-projeto`: CRUD básico de planilhas vinculadas ao projeto, integração com Google Sheets API para backup (`files.copy`), histórico de backups persistido em `PlanilhaBackup`, e endpoint manual de backup. Cobre o passo 6.3 do Climbe.MD.
- `desbloqueio-ferramentas-projeto`: Liberação operacional das ferramentas do projeto (planilhas via flag `bloqueada=false`, marcação `dataLiberacaoFerramentas` no contrato), pré-condicionada à finalização do elenco e à existência de backups bem-sucedidos. Notifica todos os envolvidos. Cobre o passo 6.4 do Climbe.MD.

### Modified Capabilities

<!-- Tópico 5 (confirmacao-cadastro) ainda não foi arquivado, portanto a extensão de ProjetoResponse com os novos campos (elencoFinalizadoEm, dataLiberacaoFerramentas, planilhas) está coberta dentro de configuracao-elenco-projeto/planilhas-projeto/desbloqueio-ferramentas-projeto. -->


## Impact

- `model/Contrato.java`: novos campos `elencoFinalizadoEm` (LocalDateTime, nullable) e `dataLiberacaoFerramentas` (LocalDateTime, nullable); semântica: `elencoFinalizadoEm != null` ⇒ elenco travado, alterações via `/projetos/{id}/equipe|responsavel` bloqueadas; `dataLiberacaoFerramentas != null` ⇒ ferramentas liberadas.
- `model/Planilha.java`: campos `nome` (length 255), `criadoPor` (`@ManyToOne Usuario`, nullable), `dataCriacao` (LocalDateTime). O campo existente `bloqueada` passa a ser inicializado como `true` no cadastro. `permissaoVisualizacao` permanece (não há mudança de uso neste tópico).
- `model/PlanilhaBackup.java` (novo): `id`, `planilha` (`@ManyToOne`), `urlCopia` (String), `nomeCopia` (String), `googleFileId` (String, nullable), `status` (String — `SUCESSO`/`FALHA`), `mensagemErro` (TEXT, nullable), `dataBackup` (LocalDateTime), `criadoPor` (`@ManyToOne Usuario`, nullable).
- `repository/PlanilhaRepository.java` (novo): `findByContratoIdOrderByDataCriacaoAsc(Integer contratoId)`, `findByIdAndContratoId(Integer id, Integer contratoId)`.
- `repository/PlanilhaBackupRepository.java` (novo): `findFirstByPlanilhaIdOrderByDataBackupDesc(Integer planilhaId)`, `findByPlanilhaIdOrderByDataBackupDesc(Integer planilhaId)`.
- `service/PlanilhaService.java` (novo): CRUD de `Planilha`, validação de URL do Google Sheets, autorização (ADMIN/FUNCIONARIO criam; EMPRESA lê após liberação).
- `service/GoogleSheetsClient.java` (novo, interface) + `GoogleSheetsClientImpl.java` (impl) usando `google-api-services-drive` + `google-auth-library-oauth2-http`: método `Copia copiar(String urlOriginal, String nomeCopia)`. Autenticação via service account (credenciais em `GOOGLE_APPLICATION_CREDENTIALS` ou propriedade `climbe.google.credentials-path`). Implementação real injetada em prod; mock para testes.
- `service/PlanilhaBackupService.java` (novo): orquestra backup — extrai `fileId` da URL, chama `GoogleSheetsClient.copiar`, persiste `PlanilhaBackup` (com `status=SUCESSO` ou `FALHA` + erro). Backup em finalização do elenco é best-effort por planilha (uma falha não derruba as outras, mas pelo menos um sucesso por planilha é exigido para desbloquear).
- `service/ProjetoService.java`: novos métodos `ajustarResponsavelProjeto`, `adicionarMembroEquipeProjeto`, `removerMembroEquipeProjeto`, `finalizarElenco`, `desbloquearFerramentas`. Validações de pré-condição (confirmado, elenco não-finalizado, backups OK) e notificações best-effort.
- `controller/ProjetoController.java`: novos endpoints sob `/projetos/{id}/...` listados acima; anotações `@PreAuthorize` e `@ApiResponse` para erros (`400`/`403`/`404`/`409`/`502`).
- Novos DTOs em `dto/projeto/`:
  - `AjustarResponsavelProjetoRequest` (`Integer usuarioId`).
  - `AdicionarMembroProjetoRequest` (`Integer usuarioId`).
  - `CriarPlanilhaRequest` (`String nome`, `String urlGoogleSheets`).
  - `PlanilhaResumoResponse` (`Integer id`, `String nome`, `String urlGoogleSheets`, `Boolean bloqueada`, `LocalDateTime dataCriacao`, `LocalDateTime ultimoBackupEm`, `String ultimoBackupStatus`).
  - `PlanilhaBackupResponse` (`Integer id`, `String urlCopia`, `String nomeCopia`, `String status`, `String mensagemErro`, `LocalDateTime dataBackup`).
  - `ProjetoResponse` ganha `elencoFinalizadoEm`, `dataLiberacaoFerramentas`, `List<PlanilhaResumoResponse> planilhas`.
- `pom.xml`: adicionar dependências `com.google.api-client:google-api-client`, `com.google.apis:google-api-services-drive`, `com.google.auth:google-auth-library-oauth2-http`.
- `application.properties`: chave nova `climbe.google.credentials-path` (path ao JSON da service account) e `climbe.google.application-name=Climbe API`. Em testes (`application-test.properties`), o bean `GoogleSheetsClient` é substituído por mock que retorna sucesso/falha controlado.
- `config/SecurityConfig`: nenhum filtro novo; autorização via `@PreAuthorize`.
- Reuso de `NotificacaoRepository` para notificações best-effort (mesmo padrão dos Tópicos 2–5).
- Schema (`ddl-auto=update`): adiciona colunas em `contratos` e `planilhas`, cria tabela `planilha_backups`.
