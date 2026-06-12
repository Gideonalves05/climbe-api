## Why

O Tópico 7 (`topico-7-execucao-acompanhamento`) habilita a execução do projeto com reuniões de acompanhamento entre Climbe e empresa cliente. O passo 8 do Climbe.MD ("Relatório e Encerramento") fecha o ciclo: a equipe do projeto **consolida o relatório final** (situação do contrato, marcos atingidos, reuniões realizadas, planilhas operadas, prazo cumprido), **gera/exporta um PDF** persistente, expõe uma **visualização online** estruturada (JSON renderizável pelo front), realiza a **apresentação final** para a empresa cliente, e marca o **fim do fluxo** com encerramento formal do contrato. Hoje a entidade `Relatorio` (existente em `model/Relatorio.java`) tem apenas `contrato_id`, `url_pdf` e `data_envio` — sem endpoints, sem serviço, sem geração de PDF, e sem nenhum conceito de "projeto encerrado". O Climbe.MD pede o registro definitivo do trabalho e o "Fim" do fluxo — o Tópico 8 entrega exatamente isso, encerrando o ciclo administrativo iniciado no Tópico 1.

## What Changes

- Extensão da entidade `Relatorio` com campos consolidados em runtime no momento da geração: `tituloProjeto`, `dataConfirmacao`, `prazoConclusao`, `dataEncerramento` (snapshot do momento), `analiseConsolidada` (TEXT, escrita pela equipe), `apresentadoEm` (LocalDateTime), `versao` (Integer, incrementa em re-geração), `criadoPor` (`@ManyToOne Usuario`), `dataCriacao` (LocalDateTime). A coluna `url_pdf` persiste o caminho do PDF gerado em disco.
- Extensão de `Contrato` com `dataEncerramento` (LocalDateTime, nullable). `dataEncerramento != null` indica o projeto **encerrado** — a partir desse ponto, agendamento/edição de reuniões (Tópico 7) e desbloqueio/finalização (Tópico 6) ficam congelados (`409`).
- Endpoint `POST /projetos/{id}/relatorio` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` (responsável ou membro da equipe) **gerarem (ou re-gerarem) o relatório** do projeto. Pré-condição: `Contrato.dataLiberacaoFerramentas != null && Contrato.dataEncerramento == null` (projeto em execução); else `409`. Recebe body `{ "analiseConsolidada": "<texto>" }` (opcional na 1ª geração; obrigatório na finalização). O service: cria/atualiza o `Relatorio` (incrementa `versao`), agrega snapshot (proposta + cadastro + planilhas + reuniões realizadas), gera o PDF via OpenPDF em `storage/relatorios/{contratoId}/v{versao}.pdf`, persiste `urlPdf`, retorna `RelatorioResponse`.
- Endpoint `GET /projetos/{id}/relatorio` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` (equipe) e `ROLE_EMPRESA` dona retornarem a **visualização online**: JSON estruturado com todas as seções (`identificacao`, `equipe`, `marcos`, `reunioes`, `planilhas`, `analiseConsolidada`, `versao`, `geradoEm`, `apresentadoEm`). Empresa cliente só vê **após `apresentadoEm != null`**; else `403` (ou `404` por questão de UX, decidir em design).
- Endpoint `GET /projetos/{id}/relatorio/pdf` retorna o arquivo PDF binário (`application/pdf`). Mesma matriz de visibilidade do JSON. `404 Not Found` se o relatório ainda não foi gerado.
- Endpoint `POST /projetos/{id}/relatorio/apresentar` para `ROLE_ADMIN`/`ROLE_FUNCIONARIO` (responsável ou ADMIN) marcarem a **apresentação final** (8.4). Pré-condição: relatório gerado (`urlPdf != null`), `apresentadoEm == null`. Seta `apresentadoEm = now()`. Dispara notificação `PROJETO_RELATORIO_APRESENTADO` para empresa, responsável e equipe.
- Endpoint `POST /projetos/{id}/encerrar` exclusivo para `ROLE_ADMIN` (somente o analista chefe encerra). Pré-condição: relatório gerado E apresentado (`apresentadoEm != null`); `Contrato.dataEncerramento == null`. Seta `Contrato.dataEncerramento = now()`, marca `Contrato.status = "ENCERRADO"` (novo valor no `StatusContrato`), e notifica empresa cliente, responsável e equipe (`tipo=PROJETO_ENCERRADO`). Retorna `ProjetoResponse` final.
- **Modificações nos gatings dos Tópicos 6 e 7** (cobertas em `modified capabilities` abaixo): agendamento, edição, mudança de status, deleção de reuniões (Tópico 7); finalização de elenco e desbloqueio de ferramentas (Tópico 6) — todos passam a exigir `Contrato.dataEncerramento == null` adicionalmente às suas pré-condições atuais. Esta é a barreira terminal do passo 8.5 ("Fim do fluxo").
- Geração de PDF via **OpenPDF** (`com.github.librepdf:openpdf`, Apache 2.0 — fork ativo do iText 4) — sem dependência paga. Layout: capa (logo/título/empresa/projeto), seção de identificação (CNPJ, fantasia, responsável Climbe, prazos), seção de equipe (responsável + membros), marcos (datas de confirmação, finalização elenco, liberação ferramentas, encerramento se houver), reuniões realizadas (data + título + status), planilhas (nome + url + último backup), análise consolidada (texto livre), rodapé com versão + data de geração.
- Armazenamento de PDF em filesystem local: `climbe.relatorios.storage-path` (default `./storage/relatorios`). Cada projeto tem pasta `{contratoId}/`, cada versão tem arquivo `v{N}.pdf`. Mesma estratégia já usada para outros documentos do projeto (consistente com o padrão).
- Inclusão de `dataEncerramento` (LocalDateTime) e `relatorio` (`RelatorioResumoResponse` com `id`, `versao`, `geradoEm`, `apresentadoEm`, `urlDownload`) na visão consolidada `GET /projetos/{id}` quando o caller tem visibilidade. Empresa cliente só vê o `relatorio` após `apresentadoEm != null`.
- Adição de `ENCERRADO` ao conjunto de valores semânticos de `Contrato.status` (campo `String`). Sem migração de enum — é continuação do padrão atual baseado em string.
- Notificações:
  - `PROJETO_RELATORIO_GERADO` — emitido em `POST /relatorio` (criação ou re-geração) — alvo: empresa cliente (somente se já houve apresentação anterior, para evitar leak) + responsável + equipe. Decisão de envio em design.
  - `PROJETO_RELATORIO_APRESENTADO` — emitido em `apresentar` — alvos: empresa + responsável + equipe.
  - `PROJETO_ENCERRADO` — emitido em `encerrar` — alvos: empresa + responsável + equipe.

## Capabilities

### New Capabilities

- `relatorio-projeto`: Geração/regeneração de relatório consolidado do projeto, exportação em PDF, visualização online estruturada, marcação de apresentação final ao cliente. Cobre os passos 8.2, 8.3 e 8.4 do Climbe.MD.
- `encerramento-projeto`: Encerramento formal do contrato (`dataEncerramento`, `status=ENCERRADO`) com pré-condição de relatório apresentado; bloqueio das operações dos Tópicos 6 e 7 a partir desse marco. Cobre o passo 8.5 do Climbe.MD ("Fim do fluxo").

### Modified Capabilities

<!-- Tópicos 6 (configuracao-elenco-projeto, desbloqueio-ferramentas-projeto) e 7 (reunioes-acompanhamento-projeto) ainda não foram arquivados em openspec/specs/; portanto a extensão dos gatings desses tópicos para incluir `Contrato.dataEncerramento == null` está coberta dentro de encerramento-projeto (requisito "Contrato encerrado bloqueia mutações"). Quando esses tópicos forem arquivados, a regra ficará materializada no spec consolidado. -->


## Impact

- `model/Contrato.java`: novo campo `dataEncerramento` (LocalDateTime, nullable, `@Column(name = "data_encerramento")`); semântica: `dataEncerramento != null` ⇒ projeto encerrado, operações dos Tópicos 6 e 7 bloqueadas.
- `model/Relatorio.java`: ampliação significativa — adicionar `versao` (Integer, NOT NULL, default 1), `tituloProjeto` (length 255), `analiseConsolidada` (`@Column(columnDefinition = "TEXT")`), `apresentadoEm` (LocalDateTime, nullable), `criadoPor` (`@ManyToOne Usuario`, nullable), `dataCriacao` (LocalDateTime, NOT NULL); o existente `urlPdf` passa a referenciar caminho relativo no `storage-path`; `dataEnvio` (LocalDate) é mantida por compatibilidade mas sem novo uso (poderá ser depreciada em future change).
- `repository/RelatorioRepository.java` (novo): `Optional<Relatorio> findByContratoId(Integer contratoId)`, `Optional<Relatorio> findFirstByContratoIdOrderByVersaoDesc(Integer contratoId)`.
- `service/RelatorioService.java` (novo): orquestra geração, agregação (consulta planilhas, reuniões, equipe), chamada ao `PdfRelatorioGenerator`, persistência, leitura.
- `service/PdfRelatorioGenerator.java` (novo, boundary): interface `byte[] gerar(RelatorioContexto ctx)` + impl `OpenPdfRelatorioGenerator` usando `com.github.librepdf:openpdf` (PdfWriter, Document, Paragraph, Table). Em test, mock retornando bytes fixos.
- `service/RelatorioStorage.java` (novo): wrapper sobre filesystem — `Path salvar(Integer contratoId, Integer versao, byte[] bytes)` e `Resource carregar(String relativePath)`. Base path lido de `climbe.relatorios.storage-path`.
- `service/ProjetoService.java`: novo método `encerrar(Integer contratoId, Authentication auth)` (valida ADMIN, pré-condições, transação para marcar `dataEncerramento` + `status="ENCERRADO"`, notifica). Atualiza pré-condições internas dos métodos do Tópico 6 (`finalizarElenco`, `desbloquearFerramentas`) para incluir `dataEncerramento == null`. `toResponse(...)` ganha `dataEncerramento`, `relatorio` (resumo) e mapeia status `ENCERRADO`.
- `service/ProjetoReuniaoService.java` (criado no Tópico 7): atualiza pré-condições de `agendar`, `atualizar`, `atualizarStatus`, `remover` para incluir `Contrato.dataEncerramento == null`.
- `controller/ProjetoController.java`: novos endpoints `POST /relatorio`, `GET /relatorio`, `GET /relatorio/pdf`, `POST /relatorio/apresentar`, `POST /encerrar`. Anotações `@PreAuthorize`, `@ApiResponse`, `@Operation`.
- Novos DTOs em `dto/projeto/`:
  - `GerarRelatorioRequest` (`String analiseConsolidada` — opcional na 1ª geração, obrigatório no fluxo de apresentação).
  - `RelatorioResponse` (visualização online consolidada — seções `identificacao`, `equipe`, `marcos`, `reunioes` (resumido), `planilhas` (resumido), `analiseConsolidada`, `versao`, `geradoEm`, `apresentadoEm`, `urlDownload`, `criadoPor`).
  - `RelatorioResumoResponse` (`Integer id`, `Integer versao`, `LocalDateTime geradoEm`, `LocalDateTime apresentadoEm`, `String urlDownload`).
  - `ProjetoResponse` ganha `LocalDateTime dataEncerramento` e `RelatorioResumoResponse relatorio` (nullable).
- `pom.xml`: adicionar dependência `com.github.librepdf:openpdf` (versão estável, ~1.3.x ou 2.x).
- `application.properties`: chave nova `climbe.relatorios.storage-path=./storage/relatorios` (criado em runtime se ausente).
- `config/SecurityConfig`: sem mudanças.
- Reuso de `NotificacaoRepository` para notificações best-effort.
- Schema (`ddl-auto=update`): adiciona `data_encerramento` em `contratos`; em `relatorios` adiciona `versao`, `titulo_projeto`, `analise_consolidada`, `apresentado_em`, `criado_por_id`, `data_criacao`.
- Diretório `./storage/relatorios/` deve ser criado/escrito em runtime; em ambiente Docker, recomendar volume nomeado em `compose.yaml` (documentado em `HELP.md` — fora do escopo dos tasks core).
