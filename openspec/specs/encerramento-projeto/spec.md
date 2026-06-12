# encerramento-projeto Specification

## Purpose
TBD - created by archiving change topico-8-relatorio-encerramento. Update Purpose after archive.
## Requirements
### Requirement: Contrato carrega marco de encerramento

A entidade `Contrato` SHALL ter o campo `dataEncerramento` (TIMESTAMP, nullable). Um contrato com `dataEncerramento != null` SHALL estar **encerrado** (passo 8.5 do Climbe.MD — "Fim do fluxo"); a partir desse marco, operações de mutação dos Tópicos 6 (finalização de elenco, desbloqueio de ferramentas) e 7 (agendamento, edição, mudança de status, remoção de reuniões) SHALL retornar `409 Conflict` com mensagem `"projeto-encerrado"`. O valor `ENCERRADO` SHALL ser adicionado ao conjunto de status semânticos válidos para `Contrato.status`.

#### Scenario: Contrato em execução pode receber operações dos Tópicos 6 e 7
- **WHEN** `Contrato` tem `dataLiberacaoFerramentas != null` e `dataEncerramento == null`
- **THEN** operações de finalização de elenco, desbloqueio, agendamento e edição de reuniões SHALL ser permitidas (condicionado às demais pré-condições)

#### Scenario: Contrato encerrado bloqueia mutações
- **WHEN** `Contrato` tem `dataEncerramento = 2026-07-15T18:00`
- **THEN** qualquer chamada a finalização de elenco, desbloqueio, agendamento de reunião, edição ou mudança de status de reunião SHALL retornar `409 Conflict`

### Requirement: Analista chefe encerra o projeto

O sistema SHALL disponibilizar `POST /projetos/{id}/encerrar` exclusivo para `ROLE_ADMIN`. A operação SHALL ser permitida somente quando:

- `Contrato.dataLiberacaoFerramentas != null` (projeto em execução); else `409 Conflict`.
- `Contrato.dataEncerramento == null` (não encerrado); else `409 Conflict`.
- Existir `Relatorio` vinculado ao contrato; else `409 Conflict` com mensagem `"relatorio-nao-gerado"`.
- `Relatorio.apresentadoEm != null` (apresentação final feita); else `409 Conflict` com mensagem `"relatorio-nao-apresentado"`.

Em transação, o sistema SHALL gravar `Contrato.dataEncerramento = LocalDateTime.now()` e `Contrato.status = "ENCERRADO"`, e notificar a empresa cliente, o profissional responsável e cada membro da equipe com `tipo=PROJETO_ENCERRADO`. Retorna `200 OK` com `ProjetoResponse` atualizado.

#### Scenario: Admin encerra projeto após apresentação
- **WHEN** `POST /projetos/10/encerrar` com token `ROLE_ADMIN` e contrato com relatório apresentado
- **THEN** sistema retorna `200 OK` com `dataEncerramento` populado, `status="ENCERRADO"` e notifica empresa, responsável e equipe com `PROJETO_ENCERRADO`

#### Scenario: Funcionário tenta encerrar
- **WHEN** `POST /projetos/10/encerrar` com token `ROLE_FUNCIONARIO`
- **THEN** sistema retorna `403 Forbidden`

#### Scenario: Encerramento sem relatório
- **WHEN** `POST /projetos/10/encerrar` em projeto sem `Relatorio`
- **THEN** sistema retorna `409 Conflict` indicando que o relatório não foi gerado

#### Scenario: Encerramento sem apresentação
- **WHEN** `POST /projetos/10/encerrar` em projeto cujo relatório tem `apresentadoEm=null`
- **THEN** sistema retorna `409 Conflict` indicando que o relatório não foi apresentado

#### Scenario: Encerramento de projeto já encerrado
- **WHEN** `POST /projetos/10/encerrar` em projeto com `dataEncerramento != null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Encerramento de projeto não-em-execução
- **WHEN** `POST /projetos/10/encerrar` em projeto com `dataLiberacaoFerramentas == null`
- **THEN** sistema retorna `409 Conflict`

#### Scenario: Empresa cliente não pode encerrar
- **WHEN** `POST /projetos/10/encerrar` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `403 Forbidden`

### Requirement: ProjetoResponse expõe encerramento

O DTO `ProjetoResponse` SHALL incluir o campo `dataEncerramento` (LocalDateTime, nullable), refletindo o estado de encerramento do contrato. O campo SHALL ser visível para `ROLE_ADMIN`, `ROLE_FUNCIONARIO` (responsável ou membro da equipe) e `ROLE_EMPRESA` dona do contrato. O campo `status` no `ProjetoResponse` SHALL refletir o valor `ENCERRADO` quando aplicável.

#### Scenario: Empresa cliente vê encerramento
- **WHEN** `GET /projetos/10` com token `ROLE_EMPRESA` dona, contrato com `dataEncerramento = 2026-07-15T18:00` e `status = "ENCERRADO"`
- **THEN** sistema retorna `200 OK` com `dataEncerramento = "2026-07-15T18:00:00"` e `status = "ENCERRADO"`

#### Scenario: Projeto em execução tem dataEncerramento nula
- **WHEN** `GET /projetos/10` em projeto liberado mas ainda não encerrado
- **THEN** sistema retorna `200 OK` com `dataEncerramento = null` e `status != "ENCERRADO"`

