## MODIFIED Requirements

### Requirement: Criação do Documento de Proposta Comercial
O sistema SHALL permitir criar uma proposta comercial via `POST /propostas` como `multipart/form-data` com os campos: `empresaId`, `titulo` e `arquivo` (o documento da proposta como arquivo). O campo `usuario` (responsável pela criação) SHALL ser extraído do token JWT — não é enviado no body. A proposta SHALL ser criada com `status = "PENDENTE"` e `dataCriacao` = data atual. Apenas ADMIN e FUNCIONARIO acessam.

#### Scenario: Criação de proposta com dados válidos
- **WHEN** `POST /propostas` multipart com `empresaId=1`, `titulo="Proposta Comercial Q2"` e arquivo PDF por FUNCIONARIO autenticado
- **THEN** sistema retorna `201 Created` com os dados da proposta, incluindo `id`, `arquivoNome`, `status = "PENDENTE"`, `dataCriacao` e `usuarioId` do criador

#### Scenario: Criação de proposta para empresa inexistente
- **WHEN** `POST /propostas` multipart com `empresaId` que não existe
- **THEN** sistema retorna `404 Not Found` com mensagem `"Empresa não encontrada"`

#### Scenario: Empresa cliente não pode criar proposta
- **WHEN** `POST /propostas` com token de ROLE_EMPRESA
- **THEN** sistema retorna `403 Forbidden`

### Requirement: Campos arquivo na entidade Proposta
A entidade `Proposta` SHALL ter os campos `arquivoPath` (VARCHAR 500, obrigatório — caminho relativo do arquivo no filesystem) e `arquivoNome` (VARCHAR 255, obrigatório — nome original do arquivo enviado pelo usuário). O campo `conteudo` (TEXT) presente no Tópico 1 SHALL ser removido e substituído por esses dois campos.

#### Scenario: Proposta criada armazena caminho e nome do arquivo
- **WHEN** proposta é criada com upload de arquivo `proposta_q2.pdf`
- **THEN** entidade tem `arquivoNome = "proposta_q2.pdf"` e `arquivoPath` com caminho relativo não nulo

#### Scenario: Proposta criada sem arquivo retorna erro
- **WHEN** `POST /propostas` sem campo `arquivo` no multipart
- **THEN** sistema retorna `400 Bad Request`

### Requirement: Consulta de proposta por ID
O sistema SHALL disponibilizar `GET /propostas/{id}` retornando os dados completos da proposta, incluindo empresa e usuário responsável. `ROLE_EMPRESA` acessa somente propostas de sua empresa com status `ATIVADA`, `EM_ANALISE`, `APROVADA` ou `RECUSADA`. `ROLE_ADMIN` e `ROLE_FUNCIONARIO` acessam qualquer proposta.

#### Scenario: Consulta de proposta existente por funcionário
- **WHEN** `GET /propostas/1` com token de FUNCIONARIO
- **THEN** sistema retorna `200 OK` com dados completos da proposta

#### Scenario: Consulta de proposta inexistente
- **WHEN** `GET /propostas/999`
- **THEN** sistema retorna `404 Not Found`

#### Scenario: Cliente consulta proposta PENDENTE da própria empresa
- **WHEN** `GET /propostas/1` com token ROLE_EMPRESA da empresa 1 e proposta 1 com status PENDENTE da empresa 1
- **THEN** sistema retorna `403 Forbidden`
