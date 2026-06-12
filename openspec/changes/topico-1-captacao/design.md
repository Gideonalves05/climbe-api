## Context

O projeto tem autenticação JWT, entidades JPA (`Empresa`, `Reuniao`, `Proposta`, `Notificacao`, `Usuario`) e repositórios ainda não criados para esses modelos. O Tópico 1 introduz a primeira camada de lógica de negócio real: captura de lead → reunião → proposta comercial. A sequência é linear mas não há força-bruta de transição de estado — o analista navega pelos passos manualmente.

## Goals / Non-Goals

**Goals:**
- CRUD mínimo para Empresa (como lead), Reuniao e Proposta
- Empresa criada no Tópico 1 tem apenas dados básicos; campos completos (CNPJ, endereço) ficam null até o Tópico 5
- Notificação ao criar uma Proposta (persiste no banco via entidade `Notificacao`)
- Todas as rotas protegidas: apenas `ROLE_ADMIN` e `ROLE_FUNCIONARIO` acessam

**Non-Goals:**
- Aprovação/rejeição da proposta (Tópico 2)
- Upload de arquivo PDF da proposta — o conteúdo é texto por enquanto
- Push notification ou e-mail — notificação é só registro em banco
- Paginação nos listagens — versão simples por ora

## Decisions

**D1 — Empresa usada como Lead (não entidade separada)**

A entidade `Empresa` já existe com todos os campos necessários. Adicionar campo `status` (LEAD → EM_ANALISE → ATIVO) resolve o ciclo de vida sem criar uma entidade paralela "Lead". Isso evita duplicidade e já posiciona a empresa para o Tópico 5 (cadastro completo).

Alternativa: criar entidade `Lead` separada e migrar para `Empresa` no Tópico 5 — descartado por complexidade desnecessária neste estágio.

**D2 — Arquitetura Service/Controller em três domínios**

Três pares `Controller + Service`: `Captacao`, `Reuniao`, `Proposta`. Cada um tem suas rotas e lógica de negócio encapsulada. Repositórios JPA diretos sem camada de DAO extra.

**D3 — Notificação síncrona no mesmo request**

Ao criar uma proposta, a notificação é persistida no banco no mesmo transaction. Sem filas ou eventos por ora. O `PropostaService` injeta `NotificacaoRepository` diretamente.

Alternativa: evento Spring (`ApplicationEvent`) — descartado para manter simplicidade; pode ser refatorado no futuro quando tiver mais casos de notificação.

**D4 — Status da Reunião como String controlada**

Os valores válidos de `Reuniao.status` são: `AGENDADA`, `REALIZADA`, `CANCELADA`. Mantidos como String (não Enum) para facilitar persistência e consistência com o restante do modelo. Validação feita no service.

**D5 — Proposta vincula Empresa + Usuario responsável**

`Proposta.usuario` é o analista/representante que criou. Extraído do `SecurityContext` (JWT) no service — o controller não recebe o usuário no body.

## Risks / Trade-offs

- **Empresa com dados incompletos** → `status = "LEAD"` sinaliza isso. Mitigação: endpoints do Tópico 5 só permitem atualização completa quando status for `LEAD` ou `EM_ANALISE`.
- **Sem validação de sequência** → Um analista pode criar proposta sem reunião prévia. Aceitável para MVP; adicionar regra de sequência em iteração futura.
- **Notificação síncrona falha silenciosamente** → Se a persisência da notificação falhar, a proposta ainda é criada (sem rollback). Mitigação: logar o erro e continuar — notificação não é crítica para a operação.

## Migration Plan

1. Adicionar `status` em `Empresa` e `titulo`/`conteudo` em `Proposta` (Hibernate `ddl-auto=update` aplica automaticamente)
2. Criar repositórios, DTOs e services
3. Criar controllers com Swagger
4. Testar via Swagger UI com token de FUNCIONARIO

Rollback: remover os novos controllers/services/repos — as alterações de model são aditivas e não quebram dados existentes.

## Open Questions

- O `conteudo` da proposta tem alguma estrutura predefinida (template) ou é texto livre? → Assumindo texto livre por ora.
- Quem deve ser notificado quando a proposta é criada? → Por ora: todos os usuários com cargo ADM/CEO/CMO/CSO (consulta no banco pelo cargo).
