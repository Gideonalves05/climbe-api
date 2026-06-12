## Why

Com a proposta comercial criada no Tópico 1, o fluxo precisa avançar: a empresa cliente deve poder visualizar, analisar e dar uma resposta formal (aprovação ou recusa), enquanto a Climbe precisa controlar o ciclo de vida da proposta (ativar, inativar, editar). Além disso, o conteúdo da proposta passa a ser um arquivo (ex: PDF) em vez de texto livre no banco.

## What Changes

- O campo `conteudo` da entidade `Proposta` deixa de ser TEXT e passa a ser uma referência a um arquivo enviado via upload (ex: `arquivoPath`)
- Endpoint para upload do arquivo de proposta (substitui o campo `conteudo` na criação)
- Endpoint para a empresa cliente consultar as propostas a ela destinadas (acesso via `ROLE_EMPRESA`)
- Endpoints para a empresa cliente aprovar ou recusar uma proposta
- Endpoints para a Climbe ativar ou inativar uma proposta (apenas ADMIN/FUNCIONARIO)
- Endpoint para a Climbe editar uma proposta (titulo e/ou arquivo) enquanto status permitir
- Transições de status da proposta: `PENDENTE` → `ATIVADA` → `EM_ANALISE` → `APROVADA` | `RECUSADA`; Climbe pode mover para `INATIVADA` a partir de qualquer estado exceto `APROVADA`
- Notificação automática para a empresa cliente quando uma proposta é ativada (ficou disponível para análise)
- Notificação automática para ADMIN/FUNCIONARIO quando empresa cliente aprova ou recusa proposta

## Capabilities

### New Capabilities

- `analise-proposta-cliente`: Empresa cliente consulta as propostas a ela enviadas, visualiza o arquivo e registra aprovação ou recusa com justificativa opcional
- `gestao-ciclo-proposta`: Climbe (ADMIN/FUNCIONARIO) ativa, inativa e edita propostas; controla o status e o arquivo vinculado

### Modified Capabilities

- `proposta-comercial`: Campo `conteudo` substituído por upload de arquivo (`arquivoPath`); criação passa a aceitar multipart com arquivo; status inicial permanece `PENDENTE`

## Impact

- `model/Proposta.java`: substituição de `conteudo` (TEXT) por `arquivoPath` (VARCHAR) e `arquivoNome` (VARCHAR); adição de novos valores de status: `ATIVADA`, `INATIVADA`, `EM_ANALISE`, `APROVADA`, `RECUSADA`
- `model/Empresa.java`: acesso à proposta agora inclui `ROLE_EMPRESA` em endpoints de leitura
- `controller/PropostaController`: novos endpoints de ação (ativar, inativar, editar, aprovar, recusar) e upload de arquivo
- `service/PropostaService`: lógica de transição de status, validações de estado, disparo de notificações
- Armazenamento de arquivo local (filesystem ou diretório configurável) para os arquivos de proposta
- `repository/PropostaRepository`: queries por `empresaId` e `status`
- DTOs atualizados em `dto/proposta/`
