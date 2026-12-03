
# Fluxo de autenticação e autorização

## Visão geral

A autenticação é centralizada no Keycloak, enquanto a autorização das operações é realizada pelo Spring Security e pelas regras de negócio da aplicação.

O sistema utiliza OAuth 2.0 Authorization Code Flow com PKCE, OpenID Connect, JWT e autenticação multifator.

## 1. Fluxo de autenticação

```mermaid
sequenceDiagram
    actor U as Usuario
    participant C as Cliente / Swagger
    participant K as Keycloak
    participant D as OpenLDAP / Active Directory

    U->>C: Solicita autenticacao
    C->>K: Authorization Request + PKCE
    K->>U: Solicita credenciais

    opt Identidade federada
        K->>D: Valida credenciais
        D-->>K: Resultado da autenticacao
    end

    K->>U: Solicita OTP
    U->>K: Informa codigo OTP
    K->>K: Valida autenticacao multifator
    K-->>C: Authorization Code
    C->>K: Authorization Code + Code Verifier
    K-->>C: Access Token JWT
```

## 2. Validação do token

A API atua como OAuth 2.0 Resource Server.

Os tokens recebidos são submetidos às seguintes validações:

- Assinatura digital.
- Emissor do token.
- Audiência.
- Validade temporal.
- Métodos de autenticação presentes no claim `amr`.

O claim `amr` deve conter:

- `pwd`: autenticação por senha.
- `otp`: autenticação por código temporário.

Tokens inválidos ou ausentes em requisições protegidas resultam em HTTP 401.

## 3. Resolução da identidade autenticada

```mermaid
flowchart TD
    A["JWT validado"] --> B["Extrair subject e dados da identidade"]
    B --> C{"Identidade vinculada ao subject?"}

    C -->|Sim| D["Recuperar usuario local"]
    C -->|Nao| E{"E-mail presente e verificado?"}

    E -->|Nao| F["Rejeitar identidade"]
    E -->|Sim| G["Buscar usuario pelo e-mail"]

    G --> H{"Usuario encontrado?"}
    H -->|Nao| F
    H -->|Sim| I{"Vinculado a outro subject?"}

    I -->|Sim| F
    I -->|Nao| J["Salvar vinculo com subject"]
    J --> D

    D --> K["Identidade resolvida"]
```

O vínculo entre o Keycloak e o PostgreSQL utiliza o claim `sub` do JWT, armazenado na coluna `keycloak_subject`.

A vinculação inicial por e-mail somente é permitida quando o e-mail da identidade está verificado e não existe vínculo conflitante.

## 4. Fluxo de autorização

```mermaid
flowchart TD
    A["Requisicao HTTP protegida"] --> B{"JWT valido?"}

    B -->|Nao| C["HTTP 401"]
    B -->|Sim| D{"Endpoint autorizado para as roles do JWT?"}

    D -->|Nao| E["HTTP 403"]
    D -->|Sim| F{"Consulta do proprio perfil?"}

    F -->|Sim| G["Resolver identidade e retornar perfil"]

    F -->|Nao| H["Resolver identidade autenticada"]
    H --> I{"Identidade resolvida e ATIVA?"}

    I -->|Nao| E
    I -->|Sim| J{"Consulta de permissoes?"}

    J -->|Nao| K["Executar operacao solicitada"]
    J -->|Sim| L{"ADMIN ou GESTOR?"}

    L -->|Sim| M["Executar verificacao de acesso"]
    L -->|Nao| N{"Consulta da propria identidade?"}

    N -->|Nao| E
    N -->|Sim| M

    M --> O["Registrar decisao na auditoria"]
    O --> P["Retornar resultado"]
```

## 5. Separação de responsabilidades

| Componente | Responsabilidade |
|---|---|
| Keycloak | Autenticação e emissão de tokens |
| OpenLDAP | Diretório externo de identidades |
| Active Directory | Diretório corporativo de identidades |
| Spring Security | Validação de JWT e autorização HTTP |
| IdentidadeAutenticadaService | Resolução e vinculação da identidade |
| ControleAcessoService | Verificação de permissões |
| AuditoriaService | Registro das decisões de acesso |
| PostgreSQL | Persistência de identidades e auditoria |

As roles do JWT determinam a autorização dos endpoints HTTP.

As roles armazenadas no domínio determinam o resultado das verificações de permissões realizadas pelo ControleAcessoService.

O status local da identidade estabelece uma restrição adicional às operações protegidas.

## 6. Controle por status

| Status | Consulta do próprio perfil | Demais operações protegidas |
|---|---|---|
| ATIVO | Permitida | Conforme autorização |
| BLOQUEADO | Permitida | HTTP 403 |
| PENDENTE | Permitida | HTTP 403 |

A verificação do status ocorre durante a autorização da requisição.

Dessa forma, uma identidade bloqueada ou pendente perde o acesso às operações protegidas mesmo quando possui um JWT anteriormente emitido e ainda válido.

## 7. Auditoria

As verificações executadas pelo ControleAcessoService registram:

- E-mail da identidade consultada.
- Permissão solicitada.
- Resultado da verificação.
- Motivo da decisão.
- Data e hora.

Uma verificação de permissão pode retornar HTTP 200 com `acessoPermitido: false`.

Esse resultado representa uma decisão de negócio, diferentemente do HTTP 403, que representa uma requisição não autorizada.

Requisições rejeitadas antes da execução do serviço não são registradas por esse mecanismo de auditoria.

## 8. Validações realizadas

- Autenticação administrativa com MFA.
- Autenticação de identidade federada pelo OpenLDAP.
- Autenticação de identidade federada pelo Active Directory.
- Acesso aos endpoints administrativos.
- Consulta das próprias permissões.
- Restrição de consultas a terceiros.
- Restrição de identidades bloqueadas.
- Restrição de identidades pendentes.
- Consulta do próprio perfil por identidades não ativas.
- Aplicação das restrições sobre tokens emitidos anteriormente à mudança de status.

As validações foram realizadas por testes automatizados e testes manuais utilizando Swagger UI e PowerShell.
