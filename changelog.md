# Changelog

Este arquivo registra as mudanças relevantes do projeto. O formato segue
[Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/).

## [Unreleased]

### Added

- Swagger UI em `/swagger-ui/index.html`, usando o contrato existente em
  `openapi.yaml`, disponibilizado em `/openapi.yaml`.
- `PATCH /api/user/{username}` para atualizar parcialmente nome, senha e roles
  de um usuário.
- Payload dedicado para criar roles, contendo somente o nome; o ID é gerado
  pelo MongoDB.
- Suíte de testes unitários e de integração para regras de negócio, recursos
  HTTP, autenticação, autorização e respostas descritas no OpenAPI.

### Changed

- Rotas sem handler passam a responder `404 ENDPOINT_NOT_FOUND` sem exigir
  autenticação; handlers MVC existentes exigem autenticação por padrão e
  regras específicas preservam as permissões de cada recurso.
- Matchers de autorização limitados aos métodos e caminhos efetivamente usados;
  o filtro JWT ignora rotas públicas e caminhos sem handler MVC.
- Segredo de assinatura JWT externo via `JWT_SECRET`, compartilhado pelos
  filtros e validado para ter pelo menos 32 bytes.
- `POST /api/user/save` valida `username`: 3–32 caracteres, formato restrito
  e rejeição de valores compostos por um único caractere repetido.
- Upgrade da plataforma para Java 25 LTS e Spring Boot 4.2.1, com Springdoc
  OpenAPI 3.3.0 e starters modulares do Spring Boot 4.
- Migração dos mappers e nós JSON para Jackson 3, mantendo os defaults mais
  próximos ao Jackson 2 para preservar o comportamento da API.
- Configuração explícita do annotation processor Lombok para compilação com
  JDKs recentes e atualização do pacote de `AutoConfigureMockMvc` para Boot 4.
- `GET /api/users` permite `ROLE_USER` e `ROLE_SUPER_ADMIN`.
- Atualizações de usuários, criação de roles e atribuição de roles exigem
  `ROLE_SUPER_ADMIN`.
- Criação de usuários permite `ROLE_ADMIN` e `ROLE_SUPER_ADMIN`.
- Respostas de usuários não serializam o campo de senha.
- O filtro de autorização ignora tokens Bearer na rota de refresh para que o
  controller valide o refresh token recebido.
- Documentação README e contrato OpenAPI atualizados para refletir rotas,
  permissões e formatos de payload atuais.

### Security

- A listagem de usuários exige uma role autorizada.
- Rotas MVC novas ficam autenticadas por padrão; rotas inexistentes continuam
  chegando ao tratamento HTTP 404.
- O segredo JWT não fica mais codificado no código-fonte.
- O ID de uma role não pode ser fornecido no endpoint de criação, evitando
  atualizações acidentais de registros existentes por ID.
- Respostas da API não expõem senhas armazenadas.

### Tests

- `mvn test`: 59 testes passaram na última execução da suíte completa.
- `mvn clean install` com Java 25: 59 testes passaram e o artefato foi instalado.
