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
- O ID de uma role não pode ser fornecido no endpoint de criação, evitando
  atualizações acidentais de registros existentes por ID.
- Respostas da API não expõem senhas armazenadas.

### Tests

- `mvn test`: 59 testes passaram na última execução da suíte completa.
