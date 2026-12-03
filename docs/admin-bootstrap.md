
# Provisionamento do administrador inicial

## Objetivo

Este documento descreve o procedimento de criação do primeiro administrador da aplicação Treino Java IAM.

O administrador da aplicação é uma identidade independente do administrador do Keycloak, respeitando a separação de responsabilidades entre o provedor de identidade e a aplicação.

## Pré-requisitos

- Docker e Docker Compose.
- Variáveis de ambiente configuradas no arquivo `.env`.
- PostgreSQL em execução.
- Keycloak em execução.
- Realm `treino-java-iam` importado.
- Role `ADMIN` disponível no realm.
- Migrations do Flyway executadas.

Em uma instalação nova, inicie a aplicação Java previamente para que o Flyway crie as tabelas necessárias.

## Identidade administrativa

| Atributo | Valor |
|---|---|
| Username | `iam.admin` |
| Nome | Administrador IAM |
| E-mail | `iam.admin@example.com` |
| Role | `ADMIN` |
| Status | `ATIVO` |
| MFA | Obrigatório |
| Provedor | Keycloak |

O endereço de e-mail utilizado é fictício e destinado exclusivamente ao ambiente de laboratório.

## 1. Inicialização da infraestrutura

Execute na raiz do projeto:

```powershell
docker compose up -d --wait
```

## 2. Verificação de administradores existentes

```powershell
docker compose exec -T postgres psql -U postgres -d treino_java_iam -c "SELECT email, role, status, keycloak_subject IS NOT NULL AS vinculado FROM usuarios WHERE role = 'ADMIN';"
```

Em uma instalação nova, o resultado esperado é:

```text
(0 rows)
```

## 3. Autenticação administrativa no Keycloak

```powershell
$cli = "/opt/keycloak/bin/kcadm.sh"

docker compose exec keycloak $cli config credentials --server http://localhost:8080 --realm master --user admin
```

Informe a senha configurada na variável `KEYCLOAK_ADMIN_PASSWORD`.

Verifique os administradores existentes no realm da aplicação:

```powershell
docker compose exec -T keycloak $cli get roles/ADMIN/users -r treino-java-iam --fields id,username,email,enabled,emailVerified
```

Em uma instalação nova, o resultado esperado é uma lista vazia.

## 4. Geração de senha

Gere uma senha utilizando um gerador criptograficamente seguro:

```powershell
$bytes = New-Object byte[] 16
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes) + "Aa1!"
$rng.Dispose()
```

Armazene a senha em um local seguro. Não registre credenciais no código-fonte ou no repositório Git.

## 5. Provisionamento do administrador

Execute o procedimento abaixo uma única vez em uma instalação sem administrador provisionado:

```powershell
& {
    $cli = "/opt/keycloak/bin/kcadm.sh"
    $realm = "treino-java-iam"

    $securePassword = Read-Host "Defina a senha do iam.admin" -AsSecureString
    $password = [System.Net.NetworkCredential]::new("", $securePassword).Password

    if ($password.Length -lt 12) {
        throw "Utilize uma senha com pelo menos 12 caracteres"
    }

    $user = @{
        username = "iam.admin"
        firstName = "Administrador"
        lastName = "IAM"
        email = "iam.admin@example.com"
        enabled = $true
        emailVerified = $true
        requiredActions = @("CONFIGURE_TOTP")
        credentials = @(
            @{
                type = "password"
                value = $password
                temporary = $false
            }
        )
    } | ConvertTo-Json -Depth 5 -Compress

    $id = ($user | docker compose exec -T keycloak $cli create users -r $realm -f - -i | Out-String).Trim()

    if ($LASTEXITCODE -ne 0 -or $id -notmatch '^[a-fA-F0-9-]{36}$') {
        throw "Falha na criacao do administrador"
    }

    docker compose exec -T keycloak $cli add-roles -r $realm --uid $id --rolename ADMIN

    if ($LASTEXITCODE -ne 0) {
        throw "Falha na atribuicao da role ADMIN"
    }

    docker compose exec -T postgres psql -U postgres -d treino_java_iam -v ON_ERROR_STOP=1 -c "INSERT INTO usuarios (id, nome, email, role, status, keycloak_subject) VALUES (gen_random_uuid(), 'Administrador IAM', 'iam.admin@example.com', 'ADMIN', 'ATIVO', '$id');"

    if ($LASTEXITCODE -ne 0) {
        throw "Falha no cadastro do administrador local"
    }

    Write-Host "Administrador IAM provisionado com sucesso"
}
```

Resultado esperado:

```text
INSERT 0 1
Administrador IAM provisionado com sucesso
```

O procedimento não é idempotente nem constitui uma transação distribuída entre o Keycloak e o PostgreSQL. Em caso de falha parcial, verifique o estado de ambos os sistemas antes de executá-lo novamente.

## 6. Vinculação da identidade

O identificador do usuário criado no Keycloak é armazenado na coluna `keycloak_subject` da tabela `usuarios`.

Esse identificador corresponde ao claim `sub` do JWT emitido pelo Keycloak.

A vinculação permite identificar o usuário autenticado independentemente do endereço de e-mail informado em uma requisição.

## 7. Configuração do MFA

Inicie a aplicação:

```powershell
.\mvnw.cmd spring-boot:run
```

Acesse:

http://localhost:8080/swagger-ui/index.html

1. Clique em Authorize.
2. Selecione o scope `openid`.
3. Autentique-se como `iam.admin`.
4. Configure o OTP utilizando um aplicativo autenticador.
5. Informe um nome para o dispositivo.
6. Confirme o código OTP.

Caso o primeiro token emitido durante o cadastramento do OTP não contenha os métodos de autenticação exigidos, encerre a sessão e autentique-se novamente utilizando senha e OTP.

A aplicação exige os métodos `pwd` e `otp` no claim `amr` do JWT.

## 8. Validação

| Método | Endpoint | Resultado esperado |
|---|---|---|
| GET | `/usuarios/me` | HTTP 200 |
| GET | `/usuarios` | HTTP 200 |
| GET | `/rbac/roles` | HTTP 200 |
| POST | `/acessos/verificar` | HTTP 200 |

Para verificar as permissões do administrador, utilize:

```json
{
  "email": "iam.admin@example.com",
  "permissao": "DELETAR_USUARIO"
}
```

Resposta esperada:

```json
{
  "usuario": "Administrador IAM",
  "permissao": "DELETAR_USUARIO",
  "acessoPermitido": true,
  "motivo": "Usuário possui permissão e status ativo"
}
```

## 9. Regras de segurança

- Separação entre administração do Keycloak e administração da aplicação.
- Autenticação multifator obrigatória.
- Validação de assinatura, emissor, audiência e validade do JWT.
- Controle de acesso baseado em roles.
- Verificação do status da identidade no banco local.
- Bloqueio de operações protegidas para identidades com status `BLOQUEADO` ou `PENDENTE`.
- Permissão de consulta ao próprio perfil por identidades vinculadas, mesmo quando bloqueadas ou pendentes.
- Proibição de consultas a terceiros por usuários sem privilégios administrativos ou de gestão.
- Proibição de armazenamento de senhas e tokens no repositório.

## 10. Considerações sobre o ambiente

Este procedimento destina-se ao ambiente de laboratório do projeto.

Em ambientes de produção, o provisionamento administrativo deve seguir políticas formais de segurança, verificação de identidade, gestão de segredos, segregação de funções e auditoria.

## 11. Validação do procedimento

O provisionamento foi executado e validado em 3 de dezembro de 2026, utilizando Keycloak, PostgreSQL, Swagger UI e autenticação multifator.

Os testes confirmaram o acesso administrativo e as restrições aplicadas às identidades comuns, bloqueadas e pendentes.
