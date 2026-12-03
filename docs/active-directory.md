# Active Directory — Samba AD DC

## 1. Objetivo

Reproduzir um ambiente corporativo de gerenciamento de identidades
utilizando Samba Active Directory, integrado ao Keycloak por LDAPS.

O Active Directory funciona como provedor externo de identidades.
A autenticação multifator e a emissão de tokens são realizadas pelo
Keycloak, enquanto a API Java controla permissões e registra auditorias.

## 2. Ambiente utilizado

| Componente | Configuração |
|---|---|
| Virtualização | VirtualBox |
| Sistema operacional | Kali Linux |
| Samba | 4.21.4 |
| Hostname | dc1 |
| FQDN | dc1.ad.treino.test |
| Realm | AD.TREINO.TEST |
| Domínio NetBIOS | TREINOAD |
| Endereço IP | 192.168.56.101 |
| DNS Forwarder | 1.1.1.1 |
| Protocolo de integração | LDAPS |
| Porta LDAPS | 636 |

## 3. Configuração de rede

A máquina virtual utiliza dois adaptadores de rede:

- eth0: NAT, para acesso à internet.
- eth1: Host-Only, para comunicação com o Windows e o Keycloak.

Configuração estática da interface eth1:

```text
auto eth1
iface eth1 inet static
    address 192.168.56.101
    netmask 255.255.255.0
```

A rota padrão deve permanecer na interface NAT.

Configurar o hostname:

```bash
sudo hostnamectl set-hostname dc1
```

Adicionar ao arquivo `/etc/hosts`:

```text
192.168.56.101 dc1.ad.treino.test dc1
```

Validar:

```bash
hostname -f
ip -br addr
ip route
```

## 4. Instalação do Samba

Os comandos de provisionamento desta seção devem ser executados
somente em uma instalação nova, sem domínio existente.

```bash
sudo apt update
sudo apt install samba-ad-dc krb5-user winbind smbclient ldap-utils dnsutils openssl
```

Desativar os serviços Samba convencionais:

```bash
sudo systemctl disable --now smbd nmbd winbind
```

Preservar o arquivo de configuração inicial:

```bash
sudo mv /etc/samba/smb.conf /etc/samba/smb.conf.bak
```

Provisionar o domínio:

```bash
sudo samba-tool domain provision --interactive --use-rfc2307
```

Informar os seguintes parâmetros:

| Parâmetro | Valor |
|---|---|
| Realm | AD.TREINO.TEST |
| Domain | TREINOAD |
| Server Role | dc |
| DNS Backend | SAMBA_INTERNAL |
| DNS Forwarder | 1.1.1.1 |

Definir uma senha forte para o Administrator do domínio.

## 5. Configuração do Domain Controller

No arquivo `/etc/samba/smb.conf`, configurar a seção global:

```ini
[global]
    bind interfaces only = Yes
    dns forwarder = 1.1.1.1
    interfaces = lo eth1
    netbios name = DC1
    realm = AD.TREINO.TEST
    server role = active directory domain controller
    workgroup = TREINOAD
    idmap_ldb:use rfc2307 = yes
```

Preservar as seções sysvol e netlogon geradas pelo Samba.

Configurar o Kerberos:

```bash
sudo cp /var/lib/samba/private/krb5.conf /etc/krb5.conf
```

Configurar o resolvedor DNS do servidor para utilizar:

```text
search ad.treino.test
nameserver 192.168.56.101
```

Garantir que essa configuração seja persistente após reinicializações.

Iniciar o Domain Controller:

```bash
sudo systemctl enable --now samba-ad-dc
```

## 6. Validação do DNS e Kerberos

```bash
sudo systemctl is-active samba-ad-dc
sudo testparm -s
dig A dc1.ad.treino.test
dig SRV _ldap._tcp.ad.treino.test
dig SRV _kerberos._tcp.ad.treino.test
kinit Administrator@AD.TREINO.TEST
klist
```

Resultados esperados:

- Serviço samba-ad-dc ativo.
- Resolução do hostname para 192.168.56.101.
- Registros SRV de LDAP e Kerberos disponíveis.
- Ticket Kerberos válido.

## 7. Usuários e grupos

Criar a unidade organizacional:

```bash
sudo samba-tool ou create "OU=Employees,DC=ad,DC=treino,DC=test"
```

Criar a conta de integração:

```bash
sudo samba-tool user create svc-keycloak
```

Criar o usuário de demonstração:

```bash
sudo samba-tool user create ad.employee1 --userou="OU=Employees" --given-name="Employee" --surname="AD" --mail-address="ad.employee1@example.com"
```

Definir senhas fortes quando solicitado.

Criar o grupo de acesso:

```bash
sudo samba-tool group add IAM-Users
sudo samba-tool group addmembers IAM-Users ad.employee1
```

Validar:

```bash
sudo samba-tool ou list
sudo samba-tool user show ad.employee1
sudo samba-tool group listmembers IAM-Users
```

A conta svc-keycloak deve permanecer sem privilégios administrativos.

## 8. Configuração LDAPS

O Samba utiliza certificados TLS para proteger a comunicação LDAP.

O certificado público da autoridade certificadora está localizado em:

```text
/var/lib/samba/private/tls/ca.pem
```

Copiar somente esse certificado público para o seguinte caminho
no projeto Java:

```text
certs/samba-ca.pem
```

Em um novo provisionamento, utilizar o certificado da nova autoridade
certificadora, substituindo o certificado de demonstração do projeto.

Nunca compartilhar ou versionar as chaves privadas do servidor.

Validar a conexão TLS no Linux:

```bash
sudo openssl s_client -connect dc1.ad.treino.test:636 -servername dc1.ad.treino.test -CAfile /var/lib/samba/private/tls/ca.pem -verify_hostname dc1.ad.treino.test -verify_return_error
```

Resultado esperado:

```text
Verify return code: 0 (ok)
```

## 9. Integração com Keycloak

O Docker Compose disponibiliza o certificado do Samba no truststore
do Keycloak e configura a resolução do hostname do Domain Controller.

O realm treino-java-iam contém o provedor active-directory.

| Parâmetro | Valor |
|---|---|
| Vendor | Active Directory |
| Connection URL | ldaps://dc1.ad.treino.test:636 |
| Edit Mode | READ_ONLY |
| Username LDAP Attribute | sAMAccountName |
| UUID LDAP Attribute | objectGUID |
| Users DN | OU=Employees,DC=ad,DC=treino,DC=test |
| Bind DN | CN=svc-keycloak,CN=Users,DC=ad,DC=treino,DC=test |
| Search Scope | Subtree |
| Truststore SPI | Always |
| Trust Email | Off |
| Sync Registrations | Off |

A senha da conta svc-keycloak deve ser configurada na variável
AD_BIND_PASSWORD do arquivo .env.

O arquivo .env não deve ser versionado.

## 10. Mapeamento de grupos e roles

O grupo IAM-Users do Active Directory é sincronizado pelo mapper
LDAP do Keycloak.

A role USER é atribuída ao grupo correspondente no Keycloak.

O usuário ad.employee1 recebe essa role por meio da associação
ao grupo IAM-Users.

## 11. Validação integrada

Com a máquina virtual ligada, iniciar os containers e a aplicação Java.

No Swagger, autenticar-se com ad.employee1 utilizando MFA.

Em uma instalação nova, é necessário cadastrar a identidade
correspondente na aplicação e verificar seu e-mail antes da
vinculação inicial pelo JWT.

| Endpoint | Resultado esperado |
|---|---|
| GET /usuarios/me | HTTP 200 |
| GET /usuarios | HTTP 403 |

Esses testes demonstram a autenticação federada e a aplicação
das restrições de acesso baseadas em roles.

## 12. Considerações de segurança

- Comunicação com o Active Directory protegida por LDAPS.
- Validação do certificado TLS do servidor.
- Conta de integração sem privilégios administrativos.
- Federação de usuários em modo somente leitura.
- Credenciais armazenadas fora do controle de versão.
- MFA centralizado no Keycloak.
- Autorização baseada em RBAC.
- Ambiente isolado para desenvolvimento e aprendizado.

Este ambiente representa um laboratório de IAM e não uma
infraestrutura dimensionada para produção.

## 13. Referências

- https://wiki.samba.org/index.php/Setting_up_Samba_as_an_Active_Directory_Domain_Controller
- https://www.samba.org/samba/docs/current/man-html/samba-tool.8.html
- https://www.keycloak.org/documentation