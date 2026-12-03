
# Treino Java IAM

Projeto de Identity and Access Management (IAM) desenvolvido em Java e Spring Boot, com integração entre provedores de identidade, autenticação multifator, controle de acesso baseado em papéis e gerenciamento do ciclo de vida de identidades.

O projeto simula um ambiente corporativo de gestão de identidades e acessos, integrando Keycloak, OpenLDAP, Active Directory e PostgreSQL.

## Objetivos

- Implementar uma solução de gerenciamento de identidades e acessos.
- Integrar diferentes fontes de identidade.
- Aplicar autenticação e autorização utilizando padrões de mercado.
- Implementar controle de acesso baseado em papéis (RBAC).
- Aplicar autenticação multifator (MFA).
- Gerenciar o status das identidades.
- Registrar e consultar eventos de auditoria de acesso.
- Aplicar conceitos de arquitetura hexagonal, segurança de APIs e testes automatizados.
- Disponibilizar um ambiente de laboratório reproduzível.

## Stack tecnológica

| Tecnologia | Finalidade |
|---|---|
| Java 21 | Linguagem principal |
| Spring Boot 4.1.3 | Framework backend |
| Spring Security | Autenticação e autorização |
| Spring Data JPA | Persistência de dados |
| Hibernate | Mapeamento objeto-relacional |
| PostgreSQL 16 | Banco de dados relacional |
| Flyway | Versionamento do banco de dados |
| Keycloak | Identity Provider (IdP) |
| OpenLDAP | Diretório de identidades |
| Samba Active Directory | Diretório compatível com AD |
| OAuth 2.0 | Autorização |
| OpenID Connect | Autenticação |
| JWT | Tokens de acesso |
| TOTP | Autenticação multifator |
| LDAPS | Comunicação segura com diretórios |
| Docker e Docker Compose | Infraestrutura conteinerizada |
| Swagger / OpenAPI | Documentação e testes da API |
| JUnit 5 | Testes automatizados |
| Mockito | Simulação de dependências |
| MockMvc | Testes da camada web |
| Maven | Build e gerenciamento de dependências |
| Git e GitHub | Controle de versão |
| Linux e VirtualBox | Ambiente do Active Directory |

## Funcionalidades

### Gerenciamento de identidades

- Cadastro de usuários.
- Consulta de usuários.
- Consulta da identidade autenticada.
- Ativação de identidades.
- Bloqueio de identidades.
- Alteração para status pendente.
- Vinculação de identidades locais ao Keycloak pelo identificador `sub` do JWT.

### Autenticação

- Autenticação centralizada pelo Keycloak.
- Integração com OpenLDAP.
- Integração com Active Directory.
- Federação de usuários.
- OAuth 2.0 Authorization Code Flow com PKCE.
- OpenID Connect.
- Autenticação multifator com senha e OTP.
- Validação de tokens JWT.

### Autorização

- Role-Based Access Control (RBAC).
- Controle de acesso por endpoint.
- Verificação de permissões.
- Validação do status da identidade autenticada.
- Restrição de operações administrativas.
- Restrição de consultas a identidades de terceiros.

### Auditoria

- Registro das verificações de acesso.
- Registro de decisões permitidas e negadas.
- Identificação da permissão solicitada.
- Registro do motivo da decisão.
- Registro de data e hora.
- Consultas paginadas.
- Filtros por e-mail e resultado da verificação.

## Arquitetura

O backend utiliza uma arquitetura baseada em portas e adaptadores, organizada por domínio funcional.

A separação entre domínio, aplicação e infraestrutura reduz o acoplamento entre as regras de negócio e as tecnologias utilizadas.

### Módulos

| Módulo | Responsabilidade |
|---|---|
| `identidade` | Gerenciamento e resolução de identidades |
| `acesso` | Verificação de permissões e decisões de acesso |
| `rbac` | Exposição dos papéis e permissões |
| `auditoria` | Registro e consulta das verificações de acesso |
| `shared` | Configurações, segurança e tratamento de exceções |

### Organização arquitetural

- **Domain:** entidades, enums e regras de domínio.
- **Application:** serviços e casos de uso.
- **Ports:** contratos entre aplicação e adaptadores.
- **Adapters:** integração com HTTP, persistência e mecanismos de autenticação.
- **Shared:** configurações e componentes compartilhados.

## Integração de identidades

O Keycloak atua como provedor central de identidade, integrando diferentes fontes de usuários.

### Keycloak

- Gerenciamento de autenticação.
- Emissão de tokens JWT.
- Configuração de clientes OAuth 2.0.
- Gerenciamento de roles.
- Autenticação multifator.
- Federação de identidades.

### OpenLDAP

- Diretório de usuários e grupos.
- Federação de identidades com o Keycloak.
- Autenticação de usuários provenientes de um diretório externo.

### Active Directory

- Controlador de domínio baseado em Samba.
- Integração com o Keycloak por LDAP seguro (LDAPS).
- Utilização de certificados TLS.
- Organização de usuários em unidades organizacionais.
- Gerenciamento de grupos.
- Conta de serviço dedicada à integração.
- Resolução DNS e infraestrutura Kerberos.

O Active Directory é executado em uma máquina virtual Linux, separadamente dos containers Docker.

Consulte a documentação em [Configuração do Active Directory](docs/active-directory.md).

## Modelo de autorização

O sistema utiliza três papéis principais:

| Permissão | ADMIN | GESTOR | USER |
|---|:---:|:---:|:---:|
| CRIAR_USUARIO | Sim | Não | Não |
| DELETAR_USUARIO | Sim | Não | Não |
| VER_RELATORIO | Sim | Sim | Não |
| APROVAR_ACESSO | Sim | Sim | Não |
| VER_PERFIL | Sim | Sim | Sim |

As permissões acima representam o modelo de domínio utilizado nas verificações de acesso. A existência de uma permissão não implica necessariamente a existência de um endpoint correspondente.

A autorização das requisições HTTP é realizada pelo Spring Security, utilizando as roles presentes no JWT e o status da identidade cadastrada no banco local.

### Status das identidades

| Status | Descrição |
|---|---|
| ATIVO | Identidade habilitada para operações autorizadas |
| BLOQUEADO | Identidade impedida de executar operações protegidas |
| PENDENTE | Identidade aguardando ativação |

Identidades bloqueadas ou pendentes podem consultar o próprio perfil, mas não podem executar as demais operações protegidas.

A restrição é aplicada mesmo quando o token JWT foi emitido antes da alteração do status.

### Consulta de permissões

- `USER`: consulta exclusivamente as próprias permissões.
- `GESTOR`: pode consultar permissões de outras identidades.
- `ADMIN`: pode consultar permissões de outras identidades.

A identidade responsável pela requisição é determinada pela autenticação, e não pelo e-mail informado no corpo da requisição.

## Segurança

O projeto implementa os seguintes controles:

- Autenticação centralizada.
- Autenticação multifator obrigatória.
- Validação da assinatura do JWT.
- Validação do emissor, audiência e expiração do token.
- Validação dos métodos de autenticação `pwd` e `otp` pelo claim `amr`.
- Authorization Code Flow com PKCE.
- Controle de acesso baseado em roles.
- Verificação do status da identidade autenticada.
- Vinculação de identidades pelo subject do JWT.
- Validação de e-mail no processo de vinculação inicial.
- Restrição de consultas não autorizadas.
- Comunicação segura com o Active Directory por LDAPS.
- Gerenciamento de credenciais por variáveis de ambiente.
- Separação entre administrador do Keycloak e administrador da aplicação.
- Política de negação por padrão para endpoints não autorizados.
- Sessões stateless na API.
- Revisão de dependências com vulnerabilidades identificadas.

## Endpoints da API

| Método | Endpoint | Acesso |
|---|---|---|
| GET | `/usuarios/me` | Autenticado |
| GET | `/usuarios` | ADMIN, GESTOR |
| GET | `/usuarios/{email}` | ADMIN, GESTOR |
| POST | `/usuarios` | ADMIN |
| PATCH | `/usuarios/{email}/bloquear` | ADMIN |
| PATCH | `/usuarios/{email}/ativar` | ADMIN |
| PATCH | `/usuarios/{email}/marcar-pendente` | ADMIN |
| POST | `/acessos/verificar` | Identidade ativa |
| GET | `/auditoria/acessos` | ADMIN, GESTOR |
| GET | `/rbac/roles` | ADMIN, GESTOR |
| GET | `/rbac/permissoes` | ADMIN, GESTOR |

Com exceção de `/usuarios/me`, os endpoints protegidos exigem uma identidade ativa e vinculada ao banco local, além das permissões aplicáveis.

### Exemplo de verificação de acesso

POST `/acessos/verificar`

```json
{
  "email": "iam.admin@example.com",
  "permissao": "CRIAR_USUARIO"
}
```

Exemplo de resposta:

```json
{
  "usuario": "Administrador IAM",
  "permissao": "CRIAR_USUARIO",
  "acessoPermitido": true,
  "motivo": "Usuário possui permissão e status ativo"
}
```

## Persistência

O PostgreSQL é utilizado para armazenar as identidades locais e os registros de auditoria.

As alterações estruturais do banco são gerenciadas pelo Flyway, garantindo o versionamento das migrations.

### Principais tabelas

| Tabela | Responsabilidade |
|---|---|
| `usuarios` | Identidades, roles, status e vínculo com o Keycloak |
| `tentativas_acesso` | Histórico das verificações de acesso |

As credenciais de autenticação e a configuração do MFA são gerenciadas pelo provedor de identidade.

## Infraestrutura

O Docker Compose é utilizado para executar os seguintes serviços:

| Serviço | Responsabilidade |
|---|---|
| `postgres` | Banco de dados da aplicação |
| `keycloak-postgres` | Banco de dados do Keycloak |
| `keycloak` | Provedor de identidade |
| `openldap` | Diretório de identidades |

O Samba Active Directory é executado em uma máquina virtual Linux com comunicação pela rede Host-Only do VirtualBox.

## Executando o projeto

### Pré-requisitos

- Java 21.
- Git.
- Docker.
- Docker Compose.
- Windows PowerShell para os comandos apresentados.
- VirtualBox e máquina virtual Linux para a integração com Active Directory.
- Aplicativo autenticador compatível com TOTP.

O Maven Wrapper está incluído no projeto.

### 1. Clonar o repositório

```powershell
git clone https://github.com/GustavoMPrado/treino-java-iam.git
cd treino-java-iam
```

### 2. Configurar as variáveis de ambiente

Crie o arquivo `.env` a partir do modelo disponibilizado:

```powershell
Copy-Item .env.example .env
```

Configure as seguintes variáveis:

```dotenv
APP_DB_PASSWORD=
KEYCLOAK_DB_PASSWORD=
KEYCLOAK_ADMIN_PASSWORD=
LDAP_ADMIN_PASSWORD=
AD_BIND_PASSWORD=
```

Utilize credenciais fortes e compatíveis com os respectivos serviços.

A variável `AD_BIND_PASSWORD` deve corresponder à senha da conta de serviço utilizada na integração com o Active Directory.

O arquivo `.env` não deve ser versionado.

### 3. Configurar o Active Directory

Siga as instruções em:

[Configuração do Active Directory](docs/active-directory.md)

A configuração atual utiliza:

- Domínio: `AD.TREINO.TEST`.
- Controlador de domínio: `dc1.ad.treino.test`.
- Endereço IP: `192.168.56.101`.
- Comunicação LDAPS: porta `636`.
- Certificado CA: `certs/samba-ca.pem`.

Caso o ambiente utilize outro endereço IP ou domínio, será necessário adequar as configurações correspondentes.

### 4. Inicializar os containers

```powershell
docker compose up -d --wait
```

Verifique os serviços:

```powershell
docker compose ps
```

O Keycloak está configurado para importar o realm `treino-java-iam` durante a inicialização de um ambiente novo.

O arquivo de configuração do realm está localizado em:

```text
keycloak/import/treino-java-iam-realm.json
```

As credenciais de integração são fornecidas por variáveis de ambiente.

### 5. Executar a aplicação

```powershell
.\mvnw.cmd spring-boot:run
```

O Flyway executará as migrations necessárias durante a inicialização.

### 6. Provisionar o administrador inicial

Em uma instalação nova, execute o procedimento descrito em:

[Provisionamento do administrador inicial](docs/admin-bootstrap.md)

Esse procedimento cria a identidade administrativa no Keycloak, cadastra a identidade correspondente no PostgreSQL e estabelece o vínculo entre ambos.

### 7. Acessar os serviços

| Serviço | Endereço |
|---|---|
| API REST | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI | http://localhost:8080/v3/api-docs |
| Keycloak | http://localhost:8081 |
| PostgreSQL da aplicação | localhost:5432 |

### 8. Autenticar no Swagger

1. Acesse o Swagger UI.
2. Clique em Authorize.
3. Utilize o cliente `treino-java-iam-app`.
4. Selecione o scope `openid`.
5. Autentique-se com uma identidade válida.
6. Informe o código OTP.
7. Execute os endpoints permitidos para a identidade.

A audiência esperada pela API é `treino-java-iam-api`.

Para identidades provenientes dos diretórios externos, também é necessário cadastrar a identidade correspondente na aplicação antes de utilizar os endpoints protegidos.

## Testes automatizados

O projeto utiliza JUnit, Mockito e MockMvc para validar regras de negócio, integração entre componentes e comportamento da camada web.

### Cenários cobertos

- Cadastro e consulta de identidades.
- Alteração de status.
- Verificação de permissões.
- Registro e consulta de auditoria.
- Validação de dados.
- Tratamento de exceções.
- Vinculação de identidades.
- Conversão de roles do Keycloak.
- Validação dos métodos de autenticação multifator.
- Requisições autenticadas e não autenticadas.
- Operações administrativas.
- Restrições de acesso a terceiros.
- Bloqueio de identidades pendentes e bloqueadas.
- Consulta do próprio perfil independentemente do status.

### Executar os testes

```powershell
.\mvnw.cmd clean verify
```

### Validação manual

O ambiente de desenvolvimento foi validado utilizando Swagger UI e PowerShell, incluindo:

- Autenticação pelo Keycloak.
- Autenticação de usuários provenientes do OpenLDAP.
- Autenticação de usuários provenientes do Active Directory.
- Autenticação multifator.
- Acesso administrativo.
- Restrições de usuários comuns.
- Bloqueio de operações com tokens emitidos anteriormente à alteração de status.

## Documentação complementar

- [Configuração do Active Directory](docs/active-directory.md)
- [Provisionamento do administrador inicial](docs/admin-bootstrap.md)

## Considerações sobre o ambiente

Este projeto foi desenvolvido como um laboratório de Identity and Access Management, aplicando conceitos utilizados em ambientes corporativos.

Não se trata de uma solução certificada ou preparada para utilização direta em produção.

A implantação em produção exigiria controles adicionais de segurança, gestão de segredos, monitoramento, recuperação de desastres, alta disponibilidade e revisão das configurações de infraestrutura.

## Roadmap

### Backend

- [x] API REST com Java e Spring Boot.
- [x] Arquitetura de portas e adaptadores.
- [x] PostgreSQL e Flyway.
- [x] Integração com Keycloak.
- [x] Federação com OpenLDAP.
- [x] Federação com Active Directory.
- [x] OAuth 2.0 e OpenID Connect.
- [x] JWT e MFA.
- [x] RBAC.
- [x] Gerenciamento de identidades.
- [x] Auditoria.
- [x] Docker Compose.
- [x] Swagger / OpenAPI.
- [x] Testes automatizados.

### Frontend

- [ ] Angular e TypeScript.
- [ ] Angular Material.
- [ ] Integração com Keycloak.
- [ ] Rotas protegidas por RBAC.
- [ ] Dashboard administrativo.
- [ ] Gerenciamento de identidades.
- [ ] Consulta de permissões.
- [ ] Consulta de auditoria.
- [ ] Testes automatizados.

## Autor

**Gustavo Marinho Prado Alves**

Desenvolvimento Backend Java | Spring Boot | Identity and Access Management | Identity Security

GitHub: https://github.com/GustavoMPrado
