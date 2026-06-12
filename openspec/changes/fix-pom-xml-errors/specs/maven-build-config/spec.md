## ADDED Requirements

### Requirement: pom.xml deve ser XML válido
O arquivo `pom.xml` SHALL ser sintaticamente válido conforme o schema Maven POM 4.0.0, sem caracteres espúrios ou tags aninhadas incorretamente.

#### Scenario: Maven consegue parsear o pom.xml
- **WHEN** o comando `./mvnw validate` é executado
- **THEN** o Maven conclui sem erros de parsing XML

### Requirement: Dependências declaradas devem existir no repositório Maven
Todos os artifact IDs declarados em `<dependencies>` SHALL existir e ser resolvíveis pelo Maven Central ou repositório configurado.

#### Scenario: Resolução de dependências bem-sucedida
- **WHEN** o comando `./mvnw dependency:resolve` é executado
- **THEN** todas as dependências são resolvidas sem erros de artifact não encontrado

### Requirement: Ausência de dependências duplicadas
Cada dependência (groupId + artifactId + scope) SHALL aparecer no máximo uma vez no bloco `<dependencies>`.

#### Scenario: Sem duplicatas no bloco de dependências
- **WHEN** o `pom.xml` é inspecionado
- **THEN** nenhum par (groupId, artifactId) aparece mais de uma vez no mesmo escopo