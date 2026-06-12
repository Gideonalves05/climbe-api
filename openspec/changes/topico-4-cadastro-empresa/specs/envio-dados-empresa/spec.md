## ADDED Requirements

### Requirement: Empresa cliente lista suas solicitações de cadastro
O sistema SHALL disponibilizar `GET /cadastros-empresa/minha-empresa` para `ROLE_EMPRESA`, retornando as solicitações de cadastro cuja empresa (via contrato → proposta) corresponde ao `empresaId` extraído do JWT. O `empresaId` NÃO SHALL ser aceito como parâmetro do request.

#### Scenario: Empresa cliente lista suas solicitações
- **WHEN** `GET /cadastros-empresa/minha-empresa` com token `ROLE_EMPRESA`
- **THEN** sistema retorna `200 OK` com as solicitações vinculadas à empresa autenticada

#### Scenario: Empresa cliente não acessa solicitação de outra empresa
- **WHEN** `GET /cadastros-empresa/{id}` com token `ROLE_EMPRESA` para solicitação de empresa diferente
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Empresa cliente atualiza o cadastro completo
O sistema SHALL disponibilizar `PATCH /cadastros-empresa/{id}/dados` para `ROLE_EMPRESA`, aceitando body JSON com os campos do cadastro completo (`cnpj`, `logradouro`, `numero`, `bairro`, `cidade`, `uf`, `cep`, `telefone`, `representanteNome`, `representanteCpf`). A atualização SHALL ser permitida somente quando a solicitação estiver em `PENDENTE_PREENCHIMENTO` e a empresa autenticada for a vinculada. Os campos enviados SHALL ser gravados na entidade `Empresa`; campos não enviados SHALL ser mantidos.

#### Scenario: Empresa cliente atualiza cadastro em solicitação pendente
- **WHEN** `PATCH /cadastros-empresa/1/dados` com body contendo `cnpj`, endereço e dados do representante e solicitação em status `PENDENTE_PREENCHIMENTO`
- **THEN** sistema retorna `200 OK` com a `Empresa` atualizada (cnpj, endereço, representante refletidos)

#### Scenario: Tentativa de atualizar cadastro em solicitação aprovada
- **WHEN** `PATCH /cadastros-empresa/1/dados` com solicitação em status `APROVADA`
- **THEN** sistema retorna `409 Conflict` indicando que o cadastro só pode ser alterado durante preenchimento

#### Scenario: Tentativa de atualizar cadastro de outra empresa
- **WHEN** `PATCH /cadastros-empresa/1/dados` com token `ROLE_EMPRESA` de empresa diferente da vinculada
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Empresa cliente envia documento
O sistema SHALL disponibilizar `POST /cadastros-empresa/{id}/documentos` para `ROLE_EMPRESA`, aceitando `multipart/form-data` com `tipoDocumento` (obrigatório) e `arquivo` (obrigatório). O envio SHALL ser permitido somente quando a solicitação estiver em `PENDENTE_PREENCHIMENTO` e a empresa autenticada for a vinculada. O arquivo SHALL ser salvo no filesystem e o `Documento` criado com `validado = PENDENTE`, `dataEnvio` igual à data atual, `arquivoPath`, `arquivoNome`, `tipoDocumento` e referência à solicitação.

#### Scenario: Empresa envia documento PDF
- **WHEN** `POST /cadastros-empresa/1/documentos` multipart com `tipoDocumento="CONTRATO_SOCIAL"` e arquivo PDF, solicitação em `PENDENTE_PREENCHIMENTO`
- **THEN** sistema retorna `201 Created` com o documento criado, `validado = PENDENTE`, `arquivoNome` e `dataEnvio` preenchidos

#### Scenario: Envio sem arquivo retorna erro
- **WHEN** `POST /cadastros-empresa/1/documentos` multipart sem o campo `arquivo`
- **THEN** sistema retorna `400 Bad Request`

#### Scenario: Tentativa de enviar documento em solicitação não-PENDENTE
- **WHEN** `POST /cadastros-empresa/1/documentos` com solicitação em status `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict`

### Requirement: Empresa cliente lista e remove documentos da solicitação
O sistema SHALL disponibilizar `GET /cadastros-empresa/{id}/documentos` para `ROLE_EMPRESA`, retornando os documentos vinculados à solicitação da empresa autenticada. O sistema SHALL disponibilizar `DELETE /cadastros-empresa/{id}/documentos/{docId}` para `ROLE_EMPRESA`, removendo um documento da solicitação somente quando `validado = PENDENTE` ou `validado = REJEITADO` e a solicitação estiver em `PENDENTE_PREENCHIMENTO`. Documentos `APROVADO` NÃO SHALL ser removidos pela empresa. O arquivo SHALL ser deletado do filesystem ao remover.

#### Scenario: Empresa cliente lista seus documentos
- **WHEN** `GET /cadastros-empresa/1/documentos` com token `ROLE_EMPRESA` da empresa vinculada
- **THEN** sistema retorna `200 OK` com a lista de documentos da solicitação

#### Scenario: Empresa remove documento pendente
- **WHEN** `DELETE /cadastros-empresa/1/documentos/5` com documento 5 em `validado = PENDENTE`
- **THEN** sistema retorna `204 No Content`, documento removido do banco e arquivo removido do disco

#### Scenario: Tentativa de remover documento aprovado
- **WHEN** `DELETE /cadastros-empresa/1/documentos/5` com documento em `validado = APROVADO`
- **THEN** sistema retorna `409 Conflict` indicando que documento aprovado não pode ser removido

### Requirement: Empresa cliente submete a solicitação para análise
O sistema SHALL disponibilizar `PATCH /cadastros-empresa/{id}/submeter` para `ROLE_EMPRESA`, transitando a solicitação de `PENDENTE_PREENCHIMENTO` para `EM_ANALISE`. A submissão SHALL exigir que a `Empresa` tenha `cnpj`, endereço (`logradouro`, `cidade`, `uf`, `cep`) e dados do representante (`representanteNome`, `representanteCpf`) preenchidos, e que ao menos um documento esteja vinculado à solicitação. Ao submeter, `dataSubmissao` SHALL ser preenchida com a data atual e notificação SHALL ser registrada para `ADMIN`/`FUNCIONARIO`.

#### Scenario: Empresa submete solicitação completa
- **WHEN** `PATCH /cadastros-empresa/1/submeter` com cadastro preenchido, ao menos um documento e solicitação em `PENDENTE_PREENCHIMENTO`
- **THEN** sistema retorna `200 OK` com a solicitação em status `EM_ANALISE`, `dataSubmissao` preenchida e notificação criada para ADMIN/FUNCIONARIO

#### Scenario: Submissão com cadastro incompleto
- **WHEN** `PATCH /cadastros-empresa/1/submeter` com `Empresa.cnpj` ausente
- **THEN** sistema retorna `409 Conflict` indicando que o cadastro está incompleto

#### Scenario: Submissão sem documentos
- **WHEN** `PATCH /cadastros-empresa/1/submeter` com solicitação sem documentos
- **THEN** sistema retorna `409 Conflict` indicando que ao menos um documento é necessário

#### Scenario: Tentativa de submeter solicitação fora de PENDENTE_PREENCHIMENTO
- **WHEN** `PATCH /cadastros-empresa/1/submeter` com solicitação em status `EM_ANALISE`
- **THEN** sistema retorna `409 Conflict`
