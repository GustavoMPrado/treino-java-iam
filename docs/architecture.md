
# Arquitetura do sistema

## Visão geral

O Treino Java IAM utiliza uma arquitetura baseada em portas e adaptadores, com autenticação centralizada pelo Keycloak e integração com diretórios externos.

## Arquitetura de infraestrutura

```mermaid
flowchart LR
    CLIENT["Cliente / Swagger UI"]
    API["REST API - Spring Boot"]
    KC["Keycloak"]
    LDAP["OpenLDAP"]
    AD["Samba Active Directory"]
    DB[("PostgreSQL - IAM")]
    KCDB[("PostgreSQL - Keycloak")]

    CLIENT -->|"OAuth2 / OIDC + PKCE"| KC
    CLIENT -->|"HTTP + Bearer JWT"| API
    API -->|"Chaves públicas / JWKS"| KC
    API -->|"JPA / Hibernate"| DB
    KC -->|"LDAP"| LDAP
    KC -->|"LDAPS"| AD
    KC --> KCDB
```

## Arquitetura do backend

```mermaid
flowchart TB
    HTTP["Requisições HTTP"]
    SEC["Spring Security"]

    subgraph ADAPTERS_IN["Adaptadores de entrada"]
        UC["UsuarioController"]
        AC["AcessoController"]
        RC["RbacController"]
        AUC["AuditoriaController"]
    end

    subgraph APP["Camada de aplicação"]
        US["UsuarioService"]
        IAS["IdentidadeAutenticadaService"]
        CAS["ControleAcessoService"]
        AUS["AuditoriaService"]
    end

    subgraph DOMAIN["Domínio"]
        U["Usuario"]
        R["Role"]
        P["Permissao"]
        S["StatusUsuario"]
        T["TentativaAcesso"]
    end

    subgraph PORTS["Portas de saída"]
        URP["UsuarioRepositoryPort"]
        ARP["AuditoriaRepositoryPort"]
        IAP["IdentidadeAutenticadaPort"]
    end

    subgraph ADAPTERS_OUT["Adaptadores de saída"]
        URA["UsuarioRepositoryAdapter"]
        ARA["AuditoriaRepositoryAdapter"]
        JWT["JwtIdentidadeAutenticadaAdapter"]
    end

    DB[("PostgreSQL")]

    HTTP --> SEC
    SEC --> UC
    SEC --> AC
    SEC --> RC
    SEC --> AUC
    SEC --> IAS

    UC --> US
    UC --> IAS
    AC --> CAS
    AC --> IAS
    AUC --> AUS
    RC --> R
    RC --> P

    CAS --> US
    CAS --> AUS

    US --> U
    IAS --> U
    U --> R
    U --> S
    R --> P
    AUS --> T

    US --> URP
    IAS --> URP
    IAS --> IAP
    AUS --> ARP

    URP -.-> URA
    ARP -.-> ARA
    IAP -.-> JWT

    URA --> DB
    ARA --> DB
    JWT --> SEC
```

## Responsabilidades arquiteturais

| Camada | Responsabilidade |
|---|---|
| Domínio | Entidades, estados, papéis e permissões |
| Aplicação | Serviços e execução dos casos de uso |
| Portas | Contratos entre aplicação e adaptadores |
| Adaptadores de entrada | Exposição dos recursos HTTP |
| Adaptadores de saída | Persistência e resolução da identidade autenticada |
| Segurança | Validação de tokens e autorização das requisições |

## Decisões arquiteturais

- Organização por domínio funcional.
- Separação entre autenticação e autorização.
- Centralização da autenticação no Keycloak.
- Separação entre credenciais e dados de negócio.
- Utilização de portas para abstração da persistência.
- Controle de acesso baseado em roles e status da identidade.
- API stateless.
- Infraestrutura conteinerizada.
- Active Directory executado em máquina virtual independente.

## Limitações

A arquitetura representa um ambiente de laboratório, sem requisitos de alta disponibilidade ou escalabilidade horizontal.

O diagrama apresenta os principais componentes e suas relações, omitindo detalhes de implementação para facilitar a compreensão.
