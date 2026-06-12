# relatorio-projeto Specification

## Purpose
TBD - created by archiving change topico-8-relatorio-encerramento. Update Purpose after archive.
## Requirements
### Requirement: Relatorio armazena versão consolidada do projeto

A entidade `Relatorio` SHALL ter os campos `id`, `contrato` (`@ManyToOne` para `Contrato`, NOT NULL), `versao` (Integer, NOT NULL, inicial 1), `tituloProjeto` (String 255, snapshot do momento), `analiseConsolidada` (TEXT, nullable enquanto em rascunho), `urlPdf` (String 500, path relativo no storage), `apresentadoEm` (LocalDateTime, nullable), `criadoPor` (`@ManyToOne Usuario`, nullable), `dataCriacao` (LocalDateTime, NOT NULL). A versão SHALL ser incrementada a cada nova geração; cada versão SHALL persistir um arquivo PDF em `{storage-path}/{contratoId}/v{versao}.pdf`.

#### Scenario: Primeira geração persiste relatório versão 1
- **WHEN** `POST /projetos/10/relatorio` em contrato sem `Relatorio` previamente associado
- **THEN** sistema cria `Relatorio` com `versao=1`, `urlPdf="10/v1.pdf"`, `dataCriacao=now()` e `criadoPor=usuárioAutenticado`

#### Scenario: Re-geração incrementa versão
- **WHEN** `POST /projetos/10/relatorio` em contrato que já tem `Relatorio` na versão 1
- **THEN** sistema atualiza o `Relatorio` para `versao=2`, regrava `urlPdf="10/v2.pdf"`, mantém histórico no disco e atualiza `dataCriacao=now()`

### Requirement: Climbe gera relatório consolidado do projeto

O sistema SHALL disponibilizar `POST /projetos/{id}/relatorio` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` (responsável ou membro da equipe). A operação SHALL ser permitida somente quando `Contrato.dataLiberacaoFerramentas != null` e `Contrato.dataEncerramento == null`; else `409 Conflict`. O corpo SHALL aceitar `analiseConsolidada` (String, opcional). O sistema SHALL agregar em snapshot: identificação da empresa, equipe, marcos do contrato (datas de confirmação, finalização do elenco, liberação das ferramentas), reuniões com `status=REALIZADA`, planilhas vinculadas (com último backup), e a `analiseConsolidada` informada. O sistema SHALL gerar o PDF via `PdfRelatorioGenerator` e persistir em `{storage-path}/{contratoId}/v{versao}.pdf`. O sistema SHALL registrar notificação `PROJETO_RELATORIO_GERADO` para o profissional responsável e cada membro da equipe (sem incluir a empresa cliente). O endpoint SHALL retornar `200 OK` (ou `201 Created` na primeira geração) com `RelatorioResponse`.

#### Scenario: Climbe gera relatório na primeira vez
- **WHEN** `POST /projetos/10/relatorio` com body `{ "analiseConsolidada": "Projeto entregue dentro do prazo, metas atingidas." }` e contrato 10 liberado e não-encerrado
- **THEN** sistema retorna `201 Created` com `RelatorioResponse` (versão 1, `urlPdf` populado, `apresentadoEm=null`), persiste o PDF em disco e notifica responsável + equipe com `PROJETO_RELATORIO_GERADO`

#### Scenario: Re-geração sobrescreve a análise consolidada
- **WHEN** `POST /projetos/10/relatorio` em projeto já com relatório v1, body `{ "analiseConsolidada": "Revisão após reunião final." }`
- **THEN** sistema retorna `200 OK` com `versao=2`, novo `urlPdf`, e mantém `apresentadoEm` (se já estiver setado, **não** reseta)

#### Scenario: Geração em projeto ainda não liberado
- **WHEN** `POST /projetos/10/relatorio` em contrato com `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Geração em projeto encerrado
- **WHEN** `POST /projetos/10/relatorio` em contrato com `dataEncerramento != null`
- **THEN** sistema retorna `409 Conflict` indicando que o projeto está encerrado

#### Scenario: Empresa cliente não pode gerar
- **WHEN** `POST /projetos/10/relatorio` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Falha na geração do PDF
- **WHEN** `POST /projetos/10/relatorio` e o `PdfRelatorioGenerator` lança exceção interna
- **THEN** sistema retorna `500 Internal Server Error` com mensagem `"falha-na-geracao-do-pdf"`, e o `Relatorio` no banco **não** é alterado (transação rollback)

### Requirement: Visualização online do relatório em JSON

O sistema SHALL disponibilizar `GET /projetos/{id}/relatorio` retornando `RelatorioResponse` com todas as seções consolidadas: `identificacao` (empresa, responsável, contatos), `equipe` (responsável + membros), `marcos` (datas de confirmação, finalização do elenco, liberação de ferramentas, encerramento se houver), `reunioes` (lista resumida das REALIZADA), `planilhas` (lista resumida com último backup), `analiseConsolidada`, `versao`, `geradoEm`, `apresentadoEm`, `urlDownload` (URL relativa para o endpoint de PDF), `criadoPor`. O endpoint SHALL ser visível para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` (responsável ou membro da equipe) sempre que o relatório existir, e para `ROLE_EMPRESA` dona do contrato somente quando `Relatorio.apresentadoEm != null`. Se o relatório não existir, retorna `404 Not Found`.

#### Scenario: Funcionário da equipe lê relatório em rascunho
- **WHEN** `GET /projetos/10/relatorio` com token `ROLE_FUNCIONARIO` membro da equipe, relatório com `apresentadoEm=null`
- **THEN** sistema retorna `200 OK` com `RelatorioResponse` completo

#### Scenario: Empresa cliente lê relatório após apresentação
- **WHEN** `GET /projetos/10/relatorio` com token `ROLE_EMPRESA` dona, relatório com `apresentadoEm != null`
- **THEN** sistema retorna `200 OK` com `RelatorioResponse` completo

#### Scenario: Empresa cliente tenta ler antes da apresentação
- **WHEN** `GET /projetos/10/relatorio` com token `ROLE_EMPRESA` dona, relatório com `apresentadoEm=null`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Relatório inexistente
- **WHEN** `GET /projetos/10/relatorio` em projeto sem `Relatorio`
- **THEN** sistema retorna `404 Not Found`

### Requirement: Download do PDF do relatório

O sistema SHALL disponibilizar `GET /projetos/{id}/relatorio/pdf` retornando o arquivo binário com `Content-Type: application/pdf` e `Content-Disposition: attachment; filename="relatorio-projeto-{contratoId}-v{versao}.pdf"`. A matriz de visibilidade SHALL ser idêntica ao GET do JSON (equipe sempre; empresa apenas após apresentação). O sistema SHALL ler o arquivo de `{storage-path}/{urlPdf}` e validar que o path resolvido permanece dentro do `storage-path` (proteção contra path traversal). Se o relatório ou o arquivo não existir, retorna `404 Not Found`.

#### Scenario: Funcionário baixa PDF
- **WHEN** `GET /projetos/10/relatorio/pdf` com token `ROLE_FUNCIONARIO` da equipe
- **THEN** sistema retorna `200 OK` com `application/pdf` e o conteúdo binário do arquivo

#### Scenario: Empresa cliente baixa PDF após apresentação
- **WHEN** `GET /projetos/10/relatorio/pdf` com token `ROLE_EMPRESA` dona, relatório apresentado
- **THEN** sistema retorna `200 OK` com `application/pdf`

#### Scenario: Empresa cliente tenta baixar antes da apresentação
- **WHEN** `GET /projetos/10/relatorio/pdf` com token `ROLE_EMPRESA` dona, `apresentadoEm=null`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Arquivo do PDF ausente no disco
- **WHEN** `GET /projetos/10/relatorio/pdf` em relatório cujo arquivo `{contratoId}/v{versao}.pdf` foi deletado externamente
- **THEN** sistema retorna `404 Not Found`

### Requirement: Climbe marca apresentação final do relatório

O sistema SHALL disponibilizar `POST /projetos/{id}/relatorio/apresentar` para `ROLE_ADMIN` e `ROLE_FUNCIONARIO` (responsável ou membro da equipe). A operação SHALL ser permitida somente quando:

- O `Relatorio` existir; else `404 Not Found`.
- `Relatorio.apresentadoEm == null`; else `409 Conflict`.
- `Relatorio.analiseConsolidada` não for nulo nem vazio (após `trim`); else `409 Conflict` com mensagem `"analise-consolidada-obrigatoria"`.

Ao marcar, o sistema SHALL gravar `apresentadoEm = LocalDateTime.now()` e notificar a empresa cliente, o profissional responsável e cada membro da equipe com `tipo=PROJETO_RELATORIO_APRESENTADO`. Retorna `200 OK` com `RelatorioResponse`.

#### Scenario: Apresentação concluída
- **WHEN** `POST /projetos/10/relatorio/apresentar` em projeto com relatório gerado, análise preenchida e `apresentadoEm=null`
- **THEN** sistema retorna `200 OK` com `apresentadoEm` populado e notifica empresa, responsável e equipe

#### Scenario: Apresentação já feita
- **WHEN** `POST /projetos/10/relatorio/apresentar` em relatório com `apresentadoEm != null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Apresentação sem análise consolidada
- **WHEN** `POST /projetos/10/relatorio/apresentar` em relatório com `analiseConsolidada=null` ou string em branco
- **THEN** sistema retorna `409 Conflict` indicando que a análise é obrigatória

#### Scenario: Relatório não gerado
- **WHEN** `POST /projetos/10/relatorio/apresentar` em projeto sem `Relatorio`
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Empresa cliente não pode marcar apresentação
- **WHEN** `POST /projetos/10/relatorio/apresentar` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: ProjetoResponse expõe resumo do relatório

O DTO `ProjetoResponse` SHALL incluir o campo `relatorio` (`RelatorioResumoResponse`, nullable) com `id`, `versao`, `geradoEm`, `apresentadoEm`, `urlDownload`. Para `ROLE_ADMIN`/`ROLE_FUNCIONARIO`, o resumo SHALL aparecer sempre que o relatório existir. Para `ROLE_EMPRESA`, o resumo SHALL aparecer somente quando `apresentadoEm != null` (antes disso, o campo é `null`).

#### Scenario: Empresa cliente vê resumo após apresentação
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona, relatório com `apresentadoEm != null`
- **THEN** sistema retorna `200 OK` com `relatorio` populado

#### Scenario: Empresa cliente não vê resumo antes da apresentação
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona, relatório com `apresentadoEm=null`
- **THEN** sistema retorna `200 OK` com `relatorio=null`

#### Scenario: Funcionário sempre vê resumo
- **WHEN** `GET /projetos/10` com token `ROLE_FUNCIONARIO` da equipe, relatório existente em rascunho
- **THEN** sistema retorna `200 OK` com `relatorio` populado independente de `apresentadoEm`

