## Why

Com a proposta comercial aprovada no Tópico 2, o fluxo Climbe avança para a formalização: a partir de uma proposta `APROVADA` é preciso elaborar o contrato, designar o profissional responsável e a equipe (elenco) que executará o trabalho, e submeter o contrato à empresa cliente para aceite. A aprovação do contrato é o gatilho para o Tópico 4 (execução do trabalho).

## What Changes

- Endpoint para a Climbe criar um contrato a partir de uma proposta com status `APROVADA` (datas de início/fim, valor e documento do contrato via upload); uma proposta aprovada gera no máximo um contrato
- Endpoint para upload e download do documento do contrato (ex: PDF), reusando o armazenamento em filesystem do Tópico 2
- Endpoints para a Climbe designar o profissional responsável principal e gerir a equipe (elenco) de profissionais vinculados ao contrato
- Endpoint para a Climbe editar um contrato (datas, valor, documento) enquanto o status permitir
- Endpoint para a Climbe enviar o contrato à empresa cliente para análise
- Endpoints para a empresa cliente (`ROLE_EMPRESA`) consultar, iniciar análise, aprovar ou recusar o contrato a ela destinado
- Endpoint para a Climbe cancelar um contrato não aprovado
- Máquina de estados do contrato: `RASCUNHO` → `ENVIADO` → `EM_ANALISE` → `APROVADO` | `RECUSADO`; a Climbe pode mover para `CANCELADO` a partir de qualquer estado exceto `APROVADO`; contrato `RECUSADO` pode voltar a `RASCUNHO` via edição
- Notificações automáticas: ao designar profissional/equipe (notifica os designados), ao enviar contrato (notifica empresa cliente), ao aprovar ou recusar (notifica ADMIN/FUNCIONARIO e o profissional responsável)
- A aprovação do contrato (`APROVADO`) marca o ponto de partida do Tópico 4 — a execução em si fica fora deste escopo

## Capabilities

### New Capabilities

- `criacao-contrato`: Climbe cria, edita, envia e cancela contratos vinculados a uma proposta `APROVADA`; controla o status, o documento anexado e as datas/valor do contrato
- `designacao-equipe-contrato`: Climbe designa o profissional responsável principal e gerencia o elenco de profissionais (equipe) vinculados ao contrato
- `aprovacao-contrato-cliente`: Empresa cliente consulta os contratos a ela enviados, visualiza o documento e registra aprovação ou recusa com justificativa opcional

### Modified Capabilities

## Impact

- `model/Contrato.java`: adição dos campos `valor` (DECIMAL), `arquivoPath` (VARCHAR), `arquivoNome` (VARCHAR), `dataCriacao` (DATE), `justificativaRecusa` (TEXT); relação `profissionalResponsavel` (ManyToOne `Usuario`) e relação `equipe` (ManyToMany `Usuario` via tabela `contrato_equipe`)
- Novo `model/StatusContrato.java`: constantes de status (`RASCUNHO`, `ENVIADO`, `EM_ANALISE`, `APROVADO`, `RECUSADO`, `CANCELADO`)
- Novo `repository/ContratoRepository`: queries por `proposta`, por empresa da proposta e por `status`
- Novo `service/ContratoService`: criação a partir de proposta aprovada, máquina de estados, designação de equipe, validações e notificações
- Novo `controller/ContratoController` (`/contratos/**`)
- Novos DTOs em `dto/contrato/`
- Reuso de `service/ArquivoService` para os documentos de contrato (diretório `uploads/contratos/`)
- `config/SecurityConfig`: autorização por papel via `@PreAuthorize` nos endpoints (`ADMIN`/`FUNCIONARIO` para gestão; `EMPRESA` para análise/aceite)
