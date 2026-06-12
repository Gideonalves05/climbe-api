## Why

O Tópico 4 entrega o `CadastroEmpresa` em `APROVADA` e a `Empresa` em `ATIVO`, mas o ciclo do Climbe.MD passo 5 ainda não está fechado: falta a confirmação formal do cadastro (notificação de conformidade à empresa cliente — passo 5.2), a definição do **prazo de conclusão do serviço (30 dias por padrão — passo 5.3)** e a virada operacional que abre a visão de "projeto" para a empresa cliente e para a equipe alocada. Hoje os arquivos de contrato e proposta já têm endpoints de download (`GET /contratos/{id}/documento` e `GET /propostas/{id}/arquivo`), mas faltam: um endpoint para o funcionário ver os contratos onde foi alocado na equipe; uma visão unificada de "projeto" (contrato + proposta + cadastro + equipe + prazo) para empresa e equipe; e o evento explícito de confirmação que dispara a notificação e ativa o prazo. O Tópico 5 fecha essa lacuna e marca o "Avança para o Próximo Passo" do passo 5.4.

## What Changes

- Endpoint para a Climbe (`ADMIN`/`FUNCIONARIO`) confirmar o cadastro de um contrato cujo `CadastroEmpresa` está `APROVADA`; ao confirmar, grava `dataConfirmacao` (hoje) e `prazoConclusao` (default `dataConfirmacao + 30 dias`, sobreponível por payload) e notifica a empresa cliente e a equipe alocada
- Uma confirmação por contrato: re-chamar o endpoint em contrato já confirmado retorna `409`
- Endpoint para a Climbe ajustar `prazoConclusao` de um contrato já confirmado (`PATCH`), com notificação à empresa cliente e à equipe
- Endpoint para a empresa cliente (`ROLE_EMPRESA`) listar seus projetos confirmados (contratos com `dataConfirmacao != null`) e ver detalhes consolidados (contrato, proposta, cadastro, prazo, equipe resumida)
- Endpoint para o funcionário (`ROLE_FUNCIONARIO`) listar os contratos confirmados onde está na `Contrato.equipe` ou é `profissionalResponsavel`
- Endpoint para consulta de um projeto por id (`GET /projetos/{id}`), acessível a `ADMIN`/`FUNCIONARIO` da equipe e à empresa cliente dona
- Notificações: ao confirmar (empresa cliente e equipe alocada); ao alterar `prazoConclusao` (empresa cliente e equipe)

## Capabilities

### New Capabilities

- `confirmacao-cadastro`: Climbe confirma formalmente o cadastro da empresa após aprovação no Tópico 4, registra `dataConfirmacao`, define o `prazoConclusao` do serviço (default 30 dias) e dispara a notificação de conformidade à empresa e à equipe alocada — gatilho do passo 5 do Climbe.MD
- `visibilidade-projeto`: Empresa cliente e funcionários alocados listam e consultam os projetos confirmados que lhes pertencem, com visão consolidada de contrato, proposta, cadastro e equipe

### Modified Capabilities

## Impact

- `model/Contrato.java`: adição dos campos `dataConfirmacao` (LocalDate, nullable) e `prazoConclusao` (LocalDate, nullable); semântica: `dataConfirmacao != null` ⇒ contrato confirmado/visível como projeto
- `model/StatusContrato.java`: nenhuma constante nova; confirmação é representada pelo par `dataConfirmacao/prazoConclusao`, mantendo `APROVADO` como status terminal do Tópico 3
- `repository/ContratoRepository`: novos métodos `findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(Integer empresaId)` e `findByDataConfirmacaoIsNotNullAndEquipeIdOrderByDataConfirmacaoDesc(Integer usuarioId)`; o segundo cobre apenas `equipe` (responsável já entra na consulta via `OR`) — ver design para a query
- Novo `service/ProjetoService`: confirmação, ajuste de prazo, listagens por empresa e por funcionário, visão consolidada por id, helpers de visibilidade
- Novo `controller/ProjetoController` (`/projetos/**`)
- Novos DTOs em `dto/projeto/`: `ConfirmarCadastroRequest` (`LocalDate prazoConclusao` opcional), `AjustarPrazoRequest` (`LocalDate prazoConclusao`), `ProjetoResponse` (id contrato, status, datas, prazo, valor, empresa resumida, proposta resumida, cadastro resumido, responsável e equipe)
- Reuso de `repository/CadastroEmpresaRepository.findByContratoId` para validar elegibilidade da confirmação
- Reuso de `repository/NotificacaoRepository` para notificações best-effort
- `config/SecurityConfig`: nenhum filtro novo; autorização via `@PreAuthorize` (`ADMIN`/`FUNCIONARIO` para confirmar/ajustar; `ROLE_EMPRESA` para listar/consultar como dona; `ROLE_FUNCIONARIO` para listar/consultar como equipe alocada)
- Sem novos endpoints de download — os endpoints existentes (`GET /contratos/{id}/documento` e `GET /propostas/{id}/arquivo`) já cobrem ADMIN/FUNCIONARIO e empresa dona
