## Why

Com o sistema de autenticação pronto, o primeiro passo operacional do fluxo Climbe pode ser implementado: a captação do contratante. Sem isso, não há como iniciar nenhum processo dentro do sistema — tudo começa pelo registro da empresa interessada, pela reunião inicial e pela proposta comercial.

## What Changes

- Endpoint para registrar dados iniciais da empresa interessada (Nome, nome fantasia, e-mail, contato) — cria a empresa com status `LEAD`, sem exigir CNPJ ou dados completos (que só chegam no Tópico 4/5)
- Endpoints para criar, consultar e atualizar reuniões com a empresa contratante
- Endpoints para criar e consultar o Documento de Proposta Comercial (realizado por Analista ou Representante Comercial)
- Notificação automática quando a proposta comercial é criada (notifica os envolvidos conforme nota geral do fluxo)
- Adição do campo `status` à entidade `Empresa` (valores: `LEAD`, `EM_ANALISE`, `ATIVO`, `INATIVO`)
- Adição dos campos `titulo` e `conteudo` (TEXT) à entidade `Proposta`

## Capabilities

### New Capabilities

- `captacao-lead`: Registro inicial de empresa interessada com dados mínimos (nome, fantasia, email, contato); cria Empresa com status LEAD
- `agendamento-reuniao`: Criação, consulta e gestão de reuniões com empresa contratante; atualização de status da reunião
- `proposta-comercial`: Elaboração e consulta do Documento de Proposta Comercial vinculado a uma empresa; notificação ao criar

### Modified Capabilities

## Impact

- `model/Empresa.java`: adição do campo `status`
- `model/Proposta.java`: adição dos campos `titulo` e `conteudo`
- Novos: `repository/PropostaRepository`, `repository/ReuniaoRepository`
- Novos: `service/CaptacaoService`, `service/ReuniaoService`, `service/PropostaService`
- Novos: `controller/CaptacaoController` (`/captacao/**`), `controller/ReuniaoController` (`/reunioes/**`), `controller/PropostaController` (`/propostas/**`)
- Novos DTOs em `dto/captacao/`, `dto/reuniao/`, `dto/proposta/`
- Todas as rotas protegidas por `ROLE_ADMIN` ou `ROLE_FUNCIONARIO` (empresas clientes não acessam)
