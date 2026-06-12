## 1. Alterações no Modelo

- [x] 1.1 Adicionar campo `status` (VARCHAR 50) à entidade `Empresa`
- [x] 1.2 Adicionar campo `titulo` (VARCHAR 255) à entidade `Proposta`
- [x] 1.3 Adicionar campo `conteudo` (TEXT) à entidade `Proposta`

## 2. Repositórios

- [x] 2.1 Criar `ReuniaoRepository` (JpaRepository, busca por empresaId com ordenação por data desc)
- [x] 2.2 Criar `PropostaRepository` (JpaRepository, busca por empresaId com ordenação por dataCriacao desc)
- [x] 2.3 Criar `NotificacaoRepository` (JpaRepository, save — já pode existir, verificar)
- [x] 2.4 Adicionar método `findByStatus` em `EmpresaRepository` para listar leads

## 3. DTOs — Captação

- [x] 3.1 Criar `CaptacaoLeadRequest` (nomeFantasia, razaoSocial, email, contato — com `@NotBlank`)
- [x] 3.2 Criar `EmpresaResponse` (id, razaoSocial, nomeFantasia, email, contato, status)

## 4. DTOs — Reunião

- [x] 4.1 Criar `ReuniaoRequest` (empresaId, titulo, data, hora, presencial, local, pauta, participantesIds)
- [x] 4.2 Criar `ReuniaoStatusRequest` (status — com validação de valores permitidos)
- [x] 4.3 Criar `ReuniaoResponse` (todos os campos + nome da empresa + nomes dos participantes)

## 5. DTOs — Proposta

- [x] 5.1 Criar `PropostaRequest` (empresaId, titulo, conteudo — com `@NotBlank`)
- [x] 5.2 Criar `PropostaResponse` (id, titulo, conteudo, status, dataCriacao, empresaId, nomeFantasia, usuarioId, nomeUsuario)

## 6. Service — Captação

- [x] 6.1 Criar `CaptacaoService` com método `registrarLead(CaptacaoLeadRequest)` — cria Empresa com status LEAD
- [x] 6.2 Implementar `listarLeads()` — retorna empresas com status = "LEAD"

## 7. Service — Reunião

- [x] 7.1 Criar `ReuniaoService` com método `criarReuniao(ReuniaoRequest)` — valida empresa, busca participantes, cria com status AGENDADA
- [x] 7.2 Implementar `buscarPorId(Integer id)` — retorna reunião ou lança 404
- [x] 7.3 Implementar `listarPorEmpresa(Integer empresaId)` — filtra opcionalmente por empresa
- [x] 7.4 Implementar `atualizarStatus(Integer id, String status)` — valida status e atualiza

## 8. Service — Proposta + Notificação

- [x] 8.1 Criar `PropostaService` com método `criarProposta(PropostaRequest, Integer usuarioLogadoId)` — cria proposta com status PENDENTE e dataCriacao
- [x] 8.2 Implementar busca de usuário logado a partir do `SecurityContextHolder` dentro do service
- [x] 8.3 Implementar notificação: ao criar proposta, buscar usuários com cargo ADM/CEO/CMO/CSO e salvar Notificacao para cada um
- [x] 8.4 Implementar `buscarPorId(Integer id)` — retorna proposta ou lança 404
- [x] 8.5 Implementar `listarPorEmpresa(Integer empresaId)` — filtra por empresa

## 9. Controller — Captação

- [x] 9.1 Criar `CaptacaoController` com `POST /captacao/leads` — `@PreAuthorize("hasAnyRole('ADMIN','FUNCIONARIO')")`
- [x] 9.2 Criar `GET /captacao/leads` com mesma autorização
- [x] 9.3 Adicionar `@Tag`, `@Operation` e `@ApiResponse` em cada endpoint

## 10. Controller — Reunião

- [x] 10.1 Criar `ReuniaoController` com `POST /reunioes`
- [x] 10.2 Criar `GET /reunioes/{id}`
- [x] 10.3 Criar `GET /reunioes` com parâmetro opcional `?empresaId=`
- [x] 10.4 Criar `PATCH /reunioes/{id}/status`
- [x] 10.5 Adicionar anotações Swagger em todos os endpoints

## 11. Controller — Proposta

- [x] 11.1 Criar `PropostaController` com `POST /propostas`
- [x] 11.2 Criar `GET /propostas/{id}`
- [x] 11.3 Criar `GET /propostas` com parâmetro opcional `?empresaId=`
- [x] 11.4 Adicionar anotações Swagger em todos os endpoints

## 12. Segurança e Configuração

- [x] 12.1 Adicionar `@EnableMethodSecurity` em `SecurityConfig` para habilitar `@PreAuthorize`
- [x] 12.2 Confirmar que rotas `/captacao/**`, `/reunioes/**` e `/propostas/**` estão cobertas pela proteção existente (anyRequest().authenticated())

## 13. Verificação

- [x] 13.1 Build sem erros (`./mvnw clean package -DskipTests`)
- [ ] 13.2 Com Docker ativo: testar `POST /captacao/leads` via Swagger — confirmar criação com status LEAD
- [ ] 13.3 Testar `POST /reunioes` vinculando a empresa criada
- [ ] 13.4 Testar `POST /propostas` e confirmar que notificações são criadas no banco
- [ ] 13.5 Testar `GET /captacao/leads`, `GET /reunioes`, `GET /propostas`
- [ ] 13.6 Confirmar que token de EMPRESA retorna 403 nas rotas acima
