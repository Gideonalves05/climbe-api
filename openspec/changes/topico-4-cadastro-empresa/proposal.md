## Why

Com o contrato aprovado no Tópico 3, o trabalho começa: para iniciar a execução a Climbe precisa do cadastro completo da empresa contratante (CNPJ, endereço, representante) e dos documentos de habilitação. Hoje a empresa só tem dados mínimos de LEAD (Tópico 1). O Tópico 4 implementa a coleta estruturada desses dados pela própria empresa, na plataforma, com validação Climbe item a item e aceite final que transita a empresa para `ATIVO`.

## What Changes

- Endpoint para a Climbe (`ADMIN`/`FUNCIONARIO`) abrir uma solicitação de cadastro a partir de um contrato `APROVADO`; uma solicitação por contrato; ao abrir, notifica a empresa cliente
- Endpoint para a empresa cliente (`ROLE_EMPRESA`) atualizar seu cadastro completo (CNPJ, endereço completo, dados do representante) vinculado à solicitação aberta
- Endpoint para a empresa cliente enviar documentos (upload tipado) vinculados à solicitação; permite múltiplos documentos com `tipoDocumento` livre
- Endpoint para a empresa cliente listar documentos enviados e remover documento ainda não validado
- Endpoint para a empresa cliente submeter a solicitação para análise da Climbe (exige cadastro preenchido e ao menos um documento)
- Endpoint para a Climbe validar documentos individualmente (aprovar ou rejeitar com `motivoRejeicao` + analista registrado)
- Endpoint para a Climbe aprovar o cadastro como um todo (somente quando todos os documentos estão `APROVADO`) — transita a empresa para `ATIVO` e marca a solicitação como `APROVADA`
- Endpoint para a Climbe recusar a solicitação com justificativa; empresa pode reabrir e reenviar
- Endpoint para download autenticado de cada documento (`ADMIN`/`FUNCIONARIO` ou empresa cliente dona)
- Notificações: ao abrir solicitação (empresa cliente); ao submeter (ADMIN/FUNCIONARIO); ao validar documento (empresa cliente); ao aprovar cadastro (empresa cliente, com transição para `ATIVO`); ao recusar (empresa cliente)
- Máquina de estados da solicitação: `PENDENTE_PREENCHIMENTO` → `EM_ANALISE` → `APROVADA` | `RECUSADA`; `RECUSADA` pode voltar a `PENDENTE_PREENCHIMENTO` via reabertura
- Máquina de estados do documento (campo `validado`): `PENDENTE` → `APROVADO` | `REJEITADO`

## Capabilities

### New Capabilities

- `solicitacao-cadastro`: Climbe abre, consulta e administra a solicitação de cadastro vinculada a um contrato aprovado; controla o status da solicitação e dispara notificações
- `envio-dados-empresa`: Empresa cliente preenche o cadastro completo, envia/remove documentos e submete a solicitação para análise da Climbe
- `validacao-cadastro`: Climbe valida documentos individualmente (aprovar/rejeitar), aprova ou recusa o cadastro como um todo e ativa a empresa quando aprovado

### Modified Capabilities

## Impact

- `model/Empresa.java`: nenhum novo campo (estruturas de CNPJ/endereço/representante já existem); valores de `status` consolidados via novo `StatusEmpresa` (constantes `LEAD`, `EM_ANALISE`, `ATIVO`, `INATIVO`); transição para `ATIVO` é orquestrada pelo Tópico 4
- `model/Documento.java`: adição dos campos `arquivoPath` (VARCHAR 500), `arquivoNome` (VARCHAR 255), `motivoRejeicao` (TEXT, nullable), `dataEnvio` (DATE), `dataValidacao` (DATE) e relação `cadastroEmpresa` (`@ManyToOne CadastroEmpresa`); coluna legada `url` deixa de ser usada pela aplicação
- Novo `model/CadastroEmpresa.java`: entidade vinculada a um `Contrato` (1:1 lógico), com `status`, `dataCriacao`, `dataSubmissao`, `dataValidacao`, `justificativaRecusa` e `analista` (Usuario)
- Novo `model/StatusCadastroEmpresa.java`: constantes (`PENDENTE_PREENCHIMENTO`, `EM_ANALISE`, `APROVADA`, `RECUSADA`)
- Novo `model/StatusDocumento.java`: constantes (`PENDENTE`, `APROVADO`, `REJEITADO`)
- Novo `model/StatusEmpresa.java`: constantes (`LEAD`, `EM_ANALISE`, `ATIVO`, `INATIVO`) — alinha valores usados em `CaptacaoService` e demais lugares
- Novos `repository/CadastroEmpresaRepository` e `repository/DocumentoRepository`
- Novo `service/CadastroEmpresaService`: abertura, máquina de estados, atualização de cadastro, validação de documentos, notificações
- Novo `controller/CadastroEmpresaController` (`/cadastros-empresa/**`)
- Novos DTOs em `dto/cadastro/`
- Reuso de `service/ArquivoService` para os documentos da empresa
- `config/SecurityConfig`: autorização por papel via `@PreAuthorize` (`ADMIN`/`FUNCIONARIO` para Climbe; `EMPRESA` para empresa cliente)
