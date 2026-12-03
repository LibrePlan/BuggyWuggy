<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Autenticação Única (OpenID Connect) {#single-sign-on-openid-connect}

Documentação técnica para administradores que conectam o BuggyWuggy a um provedor de identidade
(IdP), como Keycloak, Microsoft Entra ID ou Authentik. A autenticação única é opcional: sem
provedores na configuração, o BuggyWuggy só tem seu próprio login por senha.

## Conteúdo {#contents}

1. [Como funciona](#how-it-works)
2. [Decisões](#decisions)
3. [Configurações](#settings)
4. [Contas: vinculando, criando, espaços reservados](#accounts-linking-creating-placeholders)
5. [Sincronização de grupos](#group-synchronisation)
6. [Login com senha e acesso de emergência](#password-login-and-emergency-access)
7. [Sair do sistema](#logging-out)
8. [Exemplos por provedor de identidade](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Proxy reverso e certificados](#reverse-proxy-and-certificates)
10. [Administração](#administration)
11. [Solução de problemas](#troubleshooting)
12. [Testes](#testing)

## Como funciona {#how-it-works}

BuggyWuggy é uma *parte dependente* de OpenID Connect usando o **fluxo de código de autorização com
PKCE** (S256), como um cliente confidencial (com um segredo do cliente) ou um cliente público (sem).

1. A página de login mostra um botão **Entrar com *name*** por provedor. Ele vincula-se a
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy envia o navegador para o IdP com `state`, `nonce` e um desafio PKCE.
3. Após o login no IdP, o navegador retorna para
   `<BuggyWuggy>/login/oauth2/code/<id>`. BuggyWuggy troca o código pelos tokens por meio de uma
   conexão direta com o IdP, verifica o token ID (assinatura da JWKS do IdP, emissor,
   público-alvo, expiração, nonce) e lê o ponto de extremidade de userinfo.
4. A reivindicação `sub` do IdP é procurada na tabela `user_identity`. Se ainda não for conhecida,
   BuggyWuggy vincula uma conta existente, cria uma ou recusa: veja
   [Contas](#accounts-linking-creating-placeholders).
5. O usuário obtém uma sessão normal do BuggyWuggy (Spring Session no banco de dados), com as
   permissões da conta do BuggyWuggy e chega a `next`.

Fatos importantes:

- **Descoberta.** Apenas o `issuer-uri` é configurado; os pontos de extremidade vêm de
  `<issuer-uri>/.well-known/openid-configuration`. A descoberta ocorre no primeiro login, não no
  início: o BuggyWuggy também inicia quando o IdP está offline. Quando o IdP não pode ser alcançado,
  a página de login informa isso, e a descoberta é tentada novamente após um minuto no mínimo.
- **Nenhum token é armazenado.** Os tokens de acesso e de atualização são descartados após o login. Apenas
  o token ID permanece na sessão do usuário, como `id_token_hint` para sair do IdP.
  O BuggyWuggy não chama APIs do IdP em nome dos usuários.
- **A sessão é do BuggyWuggy.** Sua duração é o tempo de expiração da sessão do BuggyWuggy, não a
  duração dos tokens do IdP. Um usuário desativado no IdP mantém uma sessão do BuggyWuggy já aberta até que expire ou ele saia; desative a conta no BuggyWuggy para
  encerrá-la imediatamente (veja [Administração](#administration)).
- **Vários provedores** podem ser configurados ao mesmo tempo, cada um com suas próprias configurações.
- **O URL de callback** é `<scheme>://<host>/login/oauth2/code/<id>`, obtido da solicitação.
  Tras um proxy reverso, veja [Proxy reverso](#reverse-proxy-and-certificates).

## Decisões {#decisions}

| Tópico | Decisão |
|---|---|
| Protocolo | Apenas OpenID Connect. SAML e LDAP não são suportados; a maioria dos IdPs que falam SAML também fala OIDC. |
| Contas no primeiro login | Por provedor: `create-users` (padrão **falso**: um administrador cria a conta primeiro, para ambientes de alta segurança). |
| Contas existentes | Vinculadas no primeiro login por endereço de e-mail verificado (padrão), por nome de usuário ou não vinculadas de forma alguma. |
| Placeholders de importações | Tornam-se a conta do usuário ao serem vinculadas, então as ocorrências e comentários importados são seus. |
| Grupos | Opcional: a associação aos grupos mapeados do BuggyWuggy segue o IdP. |
| Login com senha | `all`, `system-admins` ou `none`. |
| Autenticação de dois fatores | Um login de sinal único não pede o segundo fator próprio do BuggyWuggy; force MFA no IdP. |
| Sair do sistema | Também no IdP (logout iniciado pelo RP), quando o IdP o suportar. |
| Tokens | Nunca armazenados no banco de dados. |

## Configurações {#settings}

O single sign-on é configurado no arquivo de configuração (veja
[Arquivo de configuração](installation.md#configuration-file)), sob `buggywuggy.security.sso`.
Listas e mapas não podem ser fornecidos bem como variáveis de ambiente, então use o arquivo para provedores;
o segredo do cliente ainda pode vir do ambiente (veja abaixo).

```yaml
buggywuggy:
  security:
    sso:
      password-login: all               # all | system-admins | none
      providers:
        keycloak:                       # the id: lower-case letters, digits and -, at most 40
          display-name: Company login   # on the button "Log in with Company login"
          issuer-uri: https://sso.example.org/realms/example
          client-id: buggywuggy
          client-secret: change-me      # empty: public client (PKCE only)
          scopes: [openid, profile, email]
          username-claim: preferred_username
          create-users: false
          link-users-by: email          # email | username | none
          groups-claim: groups          # empty: no group synchronisation
          group-mapping:
            - idp-group: buggywuggy-admins
              group: administrators
          logout-at-provider: true
```

| Configuração | Padrão | Significado |
|---|---|---|
| `password-login` | `all` | Quem pode fazer login com uma senha BuggyWuggy: todos, apenas administradores do sistema ou ninguém. Variável de ambiente `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Veja [Login com senha](#password-login-and-emergency-access). |
| `providers.<id>` | — | Uma entrada por IdP. O id faz parte dos URLs (`/oauth2/authorization/<id>`, a URL de callback) e é armazenado com cada identidade vinculada: não mude depois, ou todos os usuários serão vinculados novamente. |
| `display-name` | o id | Nome no botão de login e na administração. |
| `issuer-uri` | — (obrigatório) | O emissor exatamente como o IdP escreve no seu documento de descoberta, incluindo um traço final `/` se tiver um. |
| `client-id` | — (obrigatório) | O id do cliente (aplicativo) registrado no IdP. |
| `client-secret` | vazio | O segredo do cliente. Vazio: um cliente público, autenticado apenas por PKCE. |
| `scopes` | `openid, profile, email` | Deve conter `openid`. Adicione o escopo que fornece a reivindicação de grupo se o IdP precisar de um (por exemplo, `groups`). |
| `username-claim` | `preferred_username` | Reivindicação com o nome de usuário para novas contas e para `link-users-by: username`. Deve corresponder às regras de nome de usuário do BuggyWuggy: 2–100 letras, dígitos e `. _ @ + -`. |
| `create-users` | `false` | `true`: alguém que o IdP conhece, mas o BuggyWuggy não obtém uma conta na primeira login, no grupo `users`. `false`: eles são recusados até que um administrador crie a conta. |
| `link-users-by` | `email` | Como um primeiro login encontra uma conta existente: `email` (apenas se o IdP disser que o endereço está verificado, `email_verified`), `username` (o `username-claim`), ou `none`. |
| `groups-claim` | vazio | Reivindicação com os grupos do usuário no IdP (uma lista de nomes, ou um nome). Vazio: os grupos não são sincronizados. |
| `group-mapping` | vazio | Lista de `idp-group` → `group` (um grupo do BuggyWuggy). Precisa de `groups-claim`. |
| `logout-at-provider` | `true` | Fazer logout do BuggyWuggy também encerra a sessão no IdP. |

O segredo do cliente como variável de ambiente, por exemplo, em `/etc/buggywuggy/buggywuggy.env`
(maiúsculas, `.` e `-` tornam-se `_`):

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

O BuggyWuggy recusa-se a iniciar quando um provedor falta `issuer-uri` ou `client-id`, quando os escopos faltam `openid`, quando `group-mapping` é definido sem `groups-claim`, e quando
`password-login` não é `all` enquanto nenhum provedor está configurado (ninguém poderia fazer login).

### O que registrar no IdP {#what-to-register-at-the-idp}

| Item | Valor |
|---|---|
| Tipo de cliente | OpenID Connect, confidencial (com segredo) — ou público com PKCE |
| Concessão / fluxo | Código de autorização (fluxo padrão). Nenhum fluxo implícito, nenhuma concessão de senha. |
| URI de redirecionamento (callback) | `https://bugs.example.org/login/oauth2/code/<id>` |
| URI de redirecionamento após logout | `https://bugs.example.org/login` |
| PKCE | S256 (pode ser obrigatório) |
| Escopos | `openid profile email` (+ o escopo de grupos, se houver) |

## Contas: vinculando, criando, espaços reservados {#accounts-linking-creating-placeholders}

Em cada login, o `sub` (sujeito) do IdP identifica o usuário: ele é estável no IdP, ao contrário
de um nome de usuário ou endereço de e-mail. Um `(provider, sub)` conhecido sempre leva à mesma conta, mesmo
se o nome ou endereço do usuário mudar no IdP.

Na **primeira** login com um provedor (um `sub` desconhecido):

1. **Vincule** uma conta existente, como `link-users-by` diz:
   - `email` — a conta com o mesmo endereço de e-mail (insensível a maiúsculas e minúsculas). Apenas quando o
     IdP define `email_verified: true`; caso contrário, o login é recusado com *"Seu endereço de e-mail
     não está verificado no provedor de identidade"*, porque qualquer pessoa poderia, caso contrário,
     reivindicar uma conta inserindo seu endereço em um IdP que não verifica endereços.
   - `username` — a conta cujo nome de usuário é igual ao `username-claim`. Apenas use isso
     quando os nomes de usuário no IdP são fornecidos por administradores (sem autoregistro),
     porque isso entrega a conta BuggyWuggy a quem tiver esse nome no IdP.
   - `none` — nenhum vinculo; com `create-users: true` uma nova conta é criada, caso contrário o
     login é recusado.
2. Caso contrário, com `create-users: true`, **crie** uma conta: nome de usuário de
   `username-claim`, nome de exibição de `name`, endereço de e-mail de `email`, membro do grupo `users`, sem senha. Recusado quando o nome de usuário ou endereço de e-mail já está sendo usado
   por outra conta (vincule essa, ou pergunte ao administrador).
3. Caso contrário **recuse**: *"Você ainda não tem uma conta BuggyWuggy. Pergunte ao seu administrador para
   criar uma."*

Uma conta pode ser vinculada a uma identidade por provedor. Uma conta inativa não pode fazer login,
também não através de single sign-on.

**Contas apenas com SSO.** Quando um provedor está configurado, um administrador pode criar um usuário
com **Apenas sinal único (sem senha)** (Administração → Usuários → Criar usuário). Tal
usuário só pode fazer login através de um IdP; seu perfil não tem seção de senha, e a lista de usuários mostra-os com o distintivo *Apenas SSO*. Um administrador ainda pode dar a eles uma senha
com **Definir senha**.

**Espaços reservados de importações.** Importadores criam *espaços reservados* para autores que não têm
uma conta BuggyWuggy (inativa, sem senha, sem endereço de e-mail). Quando um primeiro login vincula um
espaço reservado, ele se torna uma conta ativa normal: as ocorrências, comentários e histórico que foram
importados sob esse nome tornam-se do usuário. Como os espaços reservados têm **nenhum endereço de e-mail**,
eles são encontrados com `link-users-by: username` — o nome de usuário do espaço reservado é o nome do
autor no antigo rastreador, então isso só funciona quando isso corresponde ao nome de usuário no IdP. Caso contrário, um administrador pode dar ao espaço reservado o endereço de e-mail do usuário primeiro,
para que `link-users-by: email` o encontre.

**Configuração de alta segurança.** Mantenha `create-users: false` (o padrão) e `link-users-by:
email` ou `username`: apenas contas criadas por um administrador podem fazer login. Faça-as SSO-only
e defina `password-login: system-admins` ou `none`.

## Sincronização de grupos {#group-synchronisation}

Com `groups-claim` e `group-mapping`, a associação de cada **mapeado** grupo do BuggyWuggy
segue o IdP em cada login: um usuário em `idp-group` é adicionado a `group`, um usuário não nele
é removido. Grupos que não aparecem no mapeamento são deixados sozinhos, então eles ainda podem ser
geridos manualmente no BuggyWuggy. Vários grupos do IdP podem mapear para o mesmo grupo do BuggyWuggy; então
a associação de qualquer um deles é suficiente.

- Os grupos do BuggyWuggy devem existir (Administração → Grupos). Um mapeamento para um grupo ausente
  é ignorado com um aviso no log.
- Alterações no IdP entram em vigor no próximo login, não durante uma sessão aberta.
- Mapeamento para `administrators` entrega a administração do BuggyWuggy a quem gerencia esse
  grupo no IdP. A bandeira *Administrador do sistema* nunca é definida por meio de single sign-on.
- Alguns IdPs enviam IDs de grupo ou caminhos completos em vez de nomes (veja os exemplos); escreva-os em
  `idp-group` exatamente como aparecem no token.

## Login com senha e acesso de emergência {#password-login-and-emergency-access}

| `password-login` | Página de login | Login com senha |
|---|---|---|
| `all` | Botões IdP e o formulário de senha abaixo deles | todos com senha |
| `system-admins` | Botões IdP; o formulário de senha atrás do link *Login do administrador com senha* | apenas administradores do sistema |
| `none` | Apenas botões IdP | ninguém (`POST /api/v1/auth/login` responde 403) |

Com `system-admins`, um usuário que não é um administrador do sistema recebe a mesma resposta que uma
senha incorreta, então o formulário de login não diz quais senhas estão certas.

**Acesso de emergência.** Com `system-admins`, um administrador do sistema com senha pode sempre
entrar, também quando o IdP estiver offline — recomendado para produção. Com `none`, uma falha no
IdP bloqueia todos; para entrar, defina `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (ou
`system-admins`) no ambiente e reinicie o BuggyWuggy.

**Autenticação de dois fatores.** A autenticação de dois fatores própria do BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
aplica-se apenas aos logins com senha. Um login de sinal único é confiável pois vem do IdP:
configure MFA lá (em Keycloak: *Autenticação → Ações necessárias → Configurar OTP*, ou
um fluxo condicional OTP; em Entra ID: Acesso condicional).

## Sair do sistema {#logging-out}

Com `logout-at-provider: true` (o padrão), **Sair** no BuggyWuggy encerra a
sessão do BuggyWuggy e depois envia o navegador para a URL de `end_session_endpoint` do IdP com
`id_token_hint`, `client_id` e `post_logout_redirect_uri=<BuggyWuggy>/login`. O IdP encerra
sua própria sessão (então a próxima **Entrar com …** pede a senha novamente) e retorna para
a página de login do BuggyWuggy. Registre essa URL como URI de redirecionamento pós-sair permitido no IdP;
caso contrário, o IdP mostra sua própria página "sair".

Quando o IdP não tem `end_session_endpoint` em seu documento de descoberta (Google, GitLab,
Forgejo), ou com `logout-at-provider: false`, apenas a sessão do BuggyWuggy termina; o usuário permanece
logado no IdP. O logout de canal de volta (o IdP encerrando sessões do BuggyWuggy) não é
suportado.

Para a API REST: `POST /api/v1/auth/logout` responde `204` após um login com senha e `200`
com `{"redirectUrl": "..."}` após um login com sinal único.

## Exemplos por provedor de identidade {#examples-per-identity-provider}

Em todos os exemplos, o BuggyWuggy está em execução em `https://bugs.example.org`. Substitua os nomes de host, ids e segredos.

### Keycloak {#keycloak}

No console de administração do Keycloak (versão 26):

1. Escolha ou crie o reino (aqui `example`).
2. **Clientes → Criar cliente**: digite *OpenID Connect*, ID do cliente `buggywuggy`, nome
   `BuggyWuggy`. Próximo: *Autenticação do cliente* **ligado**, *Fluxo padrão* ligado, *Acesso direto
   concessões* desligado. Próximo:
   - *URIs de redirecionamento válidos*: `https://bugs.example.org/login/oauth2/code/keycloak`
   - *URIs de redirecionamento válidos após logout*: `https://bugs.example.org/login`
   - *Origens da web*: `+`
3. Aba **Credenciais**: copie o *Segredo do cliente*.
4. Aba **Avançado → Configurações avançadas**: *Chave de prova para o desafio de troca de código de troca de código* 
   `S256` (opcional, impõe PKCE).
5. Grupos: **Escopos do cliente → buggywuggy-dedicated → Configurar um novo mapeador → Membro do grupo**:
   nome `groups`, *Nome da reivindicação do token* `groups`, *Caminho completo do grupo* **desligado**, *Adicionar ao token ID*, *token de acesso* e *userinfo* ligado.
6. Certifique-se de que os usuários tenham um endereço de e-mail com *E-mail verificado* ligado (ou deixe o Keycloak verificar
   endereços: *Configurações do reino → Login → Verificar e-mail*).

```yaml
buggywuggy:
  security:
    sso:
      password-login: system-admins
      providers:
        keycloak:
          display-name: Keycloak
          issuer-uri: https://sso.example.org/realms/example
          client-id: buggywuggy
          client-secret: ${KEYCLOAK_SECRET}
          create-users: true
          link-users-by: email
          groups-claim: groups
          group-mapping:
            - idp-group: buggywuggy-admins
              group: administrators
            - idp-group: developers
              group: developers
```

(`${KEYCLOAK_SECRET}` é preenchido a partir da variável de ambiente com esse nome.)

O mesmo cliente como uma **importação de reino** (importação parcial via *Configurações do reino → Ação → Importação parcial*,
ou `kc.sh import`), como usado pelos próprios testes do BuggyWuggy
(`server/src/test/resources/sso/keycloak-realm.json`):

```json
{
  "clientId": "buggywuggy",
  "name": "BuggyWuggy",
  "protocol": "openid-connect",
  "publicClient": false,
  "secret": "change-me",
  "standardFlowEnabled": true,
  "directAccessGrantsEnabled": false,
  "redirectUris": ["https://bugs.example.org/login/oauth2/code/keycloak"],
  "webOrigins": ["+"],
  "attributes": {
    "post.logout.redirect.uris": "https://bugs.example.org/login",
    "pkce.code.challenge.method": "S256"
  },
  "protocolMappers": [{
    "name": "groups",
    "protocol": "openid-connect",
    "protocolMapper": "oidc-group-membership-mapper",
    "config": {
      "full.path": "false", "claim.name": "groups",
      "id.token.claim": "true", "access.token.claim": "true", "userinfo.token.claim": "true"
    }
  }]
}
```

Com *Caminho completo do grupo* ligado, a reivindicação tem `/parent/child` caminhos; escreva `idp-group` da mesma forma.

### Microsoft Entra ID {#microsoft-entra-id}

No centro de administração do Entra: **Registros de aplicativo → Nova inscrição**:

1. Nome `BuggyWuggy`, *Contas apenas neste diretório organizacional*, URI de redirecionamento
   plataforma **Web**: `https://bugs.example.org/login/oauth2/code/entra`.
2. **Autenticação → Web → URIs de redirecionamento**: adicione `https://bugs.example.org/login` também;
   Entra ID só retorna para um URI de redirecionamento pós-saída que está registrado como URI de redirecionamento.
3. **Certificados e segredos → Novo segredo do cliente**: copie o *valor* (não o id). Note a
   data de expiração: os logins no BuggyWuggy falham uma vez que ele expira.
4. **Configuração do token → Adicionar reivindicação opcional → ID**: `email`, `preferred_username`.
   Para grupos: **Adicionar reivindicação de grupos → Grupos de segurança**, reivindicação de token ID *ID do grupo*.
5. Copie o *ID do diretório (inquilino)* e *ID do aplicativo (cliente)* de **Visão geral**.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        entra:
          display-name: Microsoft
          issuer-uri: https://login.microsoftonline.com/<tenant-id>/v2.0
          client-id: <application-id>
          client-secret: ${ENTRA_SECRET}
          username-claim: preferred_username   # the UPN, e.g. alice@example.org
          create-users: true
          link-users-by: username
          groups-claim: groups
          group-mapping:
            - idp-group: 3f2504e0-4f89-11d3-9a0c-0305e82c3301   # object id of the Entra group
              group: administrators
```

Notas:

- Use o ID do inquilino no emissor, não `common` ou `organizations`: o emissor nos
  tokens deve ser igual a `issuer-uri`.
- Entra ID **não** envia `email_verified`, então `link-users-by: email` recusa-se a vincular
  contas existentes. Use `username` (nomes de usuário do BuggyWuggy iguais ao UPN) ou `none`, ou
  deixe os administradores criarem as contas com nomes de usuário correspondentes.
- A reivindicação de grupos contém o **ID do objeto** do grupo, não os nomes. Usuários em mais de 200 grupos
  não recebem nenhuma reivindicação de grupos de todo (*sobrecarga de grupos*); atribua os grupos relevantes ao
  aplicativo (*Aplicações empresariais → BuggyWuggy → Propriedades → Necessário atribuir*, e
  *Configuração do token → Grupos atribuídos ao aplicativo*) para permanecer abaixo disso.

### Authentik {#authentik}

No Authentik: **Aplicações → Fornecedores → Criar → Fornecedor OAuth2/OpenID**:

- *Tipo de cliente* Confidencial; *URIs de redirecionamento*: `https://bugs.example.org/login/oauth2/code/authentik`
  (estrito); chave de assinatura: o certificado padrão.
- *Configurações avançadas do protocolo → Escopos*: `openid`, `email`, `profile` (o mapeamento padrão
  `profile` de escopo inclui a reivindicação `groups` com os nomes do grupo).
- Depois **Aplicações → Criar** com slug `buggywuggy` e este fornecedor.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        authentik:
          display-name: Authentik
          issuer-uri: https://auth.example.org/application/o/buggywuggy/
          client-id: <client id>
          client-secret: ${AUTHENTIK_SECRET}
          create-users: true
          groups-claim: groups
          group-mapping:
            - idp-group: BuggyWuggy Admins
              group: administrators
```

O emissor termina com `/`. O Authentik envia `email_verified: false` a menos que configurado
de outra forma: para `link-users-by: email`, crie um mapeamento de escopo que retorne
`"email_verified": True` para endereços que você confia, ou use `username`.

### Google Workspace {#google-workspace}

No console do Google Cloud da organização: **APIs & Services → OAuth consent screen**
com *Tipo de usuário* **Interno** (apenas contas da organização Workspace), depois
**Credentials → Create credentials → OAuth client ID**, tipo *Web application*, URI de redirecionamento autorizado `https://bugs.example.org/login/oauth2/code/google`.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        google:
          display-name: Google
          issuer-uri: https://accounts.google.com
          client-id: <id>.apps.googleusercontent.com
          client-secret: ${GOOGLE_SECRET}
          username-claim: email        # Google sends no preferred_username
          create-users: false
          link-users-by: email
```

O Google não envia grupos e não tem endpoint de logout. **Importante:** com uma tela de consentimento *Externo* qualquer conta Google do mundo pode logar; então mantenha `create-users: false`, para que apenas contas criadas por um administrador possam acessar.

### GitLab {#gitlab}

No GitLab: **Área de administração → Aplicações → Nova aplicação** (ou sob um grupo: *Configurações →
Aplicações*): URI de redirecionamento `https://bugs.example.org/login/oauth2/code/gitlab`,
*Confidencial* ligado, escopo `openid`, `profile`, `email`.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        gitlab:
          display-name: GitLab
          issuer-uri: https://gitlab.example.org
          client-id: <application id>
          client-secret: ${GITLAB_SECRET}
          create-users: true
          link-users-by: username
          groups-claim: groups
          group-mapping:
            - idp-group: acme/buggywuggy-admins     # full path of the GitLab group
              group: administrators
```

A reivindicação `groups` do GitLab (do ponto final userinfo) possui caminhos completos de grupo. O GitLab não possui
ponto final de logout para aplicações.

### Forgejo {#forgejo}

No Forgejo: **Administração do site → Integrações → Aplicações** (ou *Configurações →
Aplicações* de um utilizador ou organização): nome `BuggyWuggy`, URI de redirecionamento
`https://bugs.example.org/login/oauth2/code/forgejo`, *Cliente confidencial* ativado.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        forgejo:
          display-name: Forgejo
          issuer-uri: https://git.example.org/
          client-id: <client id>
          client-secret: ${FORGEJO_SECRET}
          scopes: [openid, profile, email, groups]
          create-users: true
          link-users-by: username
          groups-claim: groups
          group-mapping:
            - idp-group: acme:owners       # organisation:team
              group: administrators
```

O emissor é `ROOT_URL` do Forgejo, com o sufixo `/`. Com o âmbito `groups`, a
reivindicação `groups` contém nomes de organizações e entradas `organisation:team`. O Forgejo não tem
ponto final de logout.

## Proxy reverso e certificados {#reverse-proxy-and-certificates}

**Trabalhando atrás de um proxy reverso** O BuggyWuggy precisa saber seu esquema público e nome de host, ambos para a
URL de callback que envia ao IdP e a que verifica quando o navegador retorna. Defina, conforme
descrito em [HTTPS com um proxy reverso](installation.md#https-with-a-reverse-proxy):

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Sem `SERVER_FORWARD_HEADERS_STRATEGY=framework`, o BuggyWuggy envia
`http://localhost:8080/login/oauth2/code/<id>` como callback, o que o IdP rejeita (*redirect_uri* inválido).

**O certificado do IdP** deve ser confiável pelo Java. Um certificado de uma CA pública funciona assim como está.
Para uma CA interna, adicione-o a um truststore e aponte o Java para ele, por exemplo, em
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

O BuggyWuggy se conecta ao IdP diretamente (descoberta, token, userinfo e endpoints JWKS): o
IdP deve ser acessível pelo servidor, não apenas pelos navegadores dos usuários, e sob o mesmo
nome de host que em `issuer-uri`.

**Relógio.** Os tokens ID são verificados quanto ao vencimento; mantenha os relógios do BuggyWuggy e do IdP
sincronizados (NTP).

## Administração {#administration}

- **Administração → Usuários → *usuário*** tem uma seção **Sinal único** com os provedores que
  o usuário está vinculado, o endereço de e-mail que o IdP forneceu e a primeira e última
  data de login. **Remover vínculo**
  remove o vínculo e desloga o usuário em todos os lugares; o próximo login com esse provedor será
  novamente um primeiro login (vinculado, criado ou recusado conforme as configurações do provedor).
  Use-o quando uma conta foi vinculada à pessoa errada, ou o IdP foi substituído.
- **Desativar** um usuário encerra suas sessões e bloqueia também os logins de single sign-on.
- Usuários que entram apenas por meio de um IdP não têm senha: o distintivo *SSO apenas*. *Definir senha*
  fornece uma (útil para um administrador do sistema com `password-login: system-admins`).
- O log (`journalctl -u buggywuggy`) mostra cada login SSO, vínculo, criação de conta e mudança de grupo
  no nível INFO, e logins recusados ou falhados com a razão.

A tabela do banco de dados é `user_identity` (veja [Modelo de domínio](../../domain-model.md)):

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Solução de problemas {#troubleshooting}

A página de login mostra uma mensagem; o log do BuggyWuggy tem os detalhes.

| Mensagem na página de login | Causa e remédio |
|---|---|
| *O provedor de identidade não pode ser acessado no momento* | A descoberta em `<issuer-uri>/.well-known/openid-configuration` falhou (URI incorreto, DNS, firewall, certificado). O log tem a exceção. O BuggyWuggy tenta novamente após um minuto. |
| *Este provedor de single sign-on não está configurado* | O id na URL não está na configuração (um marcador antigo, ou o id foi renomeado). |
| *Você ainda não tem uma conta no BuggyWuggy* | `create-users: false` e nenhuma conta existente foi encontrada por `link-users-by`. Crie a conta (apenas SSO) com o mesmo endereço de e-mail ou nome de usuário. |
| *Seu endereço de e-mail não está verificado no provedor de identidade* | Uma conta com esse endereço existe, mas o IdP envia `email_verified: false` ou nada (Entra ID). Verifique o endereço no IdP ou use `link-users-by: username`. |
| *Sua conta no BuggyWuggy foi desativada* | Ative a conta em Administração → Usuários. |
| *Já existe uma conta com seu nome de usuário / endereço de e-mail* | `create-users: true` tentou criar uma conta, mas o nome ou endereço está sendo usado por uma conta que não vinculou. Vincule por esse atributo ou mude uma das contas. |
| *já vinculado a outra identidade nesse provedor* | A conta está vinculada a outra `sub` do mesmo provedor (por exemplo, a conta do IdP foi recriada). **Desvincule** em Administração → Usuários. |
| *Seu nome de usuário no provedor de identidade não pode ser usado* | O `username-claim` está faltando ou não corresponde às regras de nome de usuário do BuggyWuggy. Escolha outro reivindicação (por exemplo, `email`). |
| *O provedor de identidade não forneceu um endereço de e-mail* | Adicione o escopo `email`, e certifique-se de que o usuário tem um endereço no IdP. |
| *O login no provedor de identidade foi cancelado* | O usuário cancelou, ou recusou o consentimento. |
| *O login com single sign-on não funcionou* | Veja o log: por exemplo, `invalid_redirect_uri` / *mismatch de redirect_uri* (cabeçalhos de proxy, veja acima), `invalid_client` (segredo do cliente incorreto, ou expirou), `invalid_id_token` (emissor difere de `issuer-uri`, frequentemente um faltando ou extra trailling `/`; ou relógios fora de sincronia). |

Outros sintomas:

- **O IdP diz *URI de redirecionamento inválido*** antes do formulário de login: o URL de callback que o BuggyWuggy
  enviou não está registrado. Veja o parâmetro `redirect_uri` na barra de endereços do navegador;
  `http://` ou o host incorreto significa que as configurações de proxy acima estão faltando.
- **Após sair, o IdP mostra sua própria página** em vez de retornar: registre
  `https://bugs.example.org/login` como URI de redirecionamento pós-saída.
- **Grupos não estão sincronizados:** decodifique o token de ID ou userinfo (nível de log
  `org.springframework.security=DEBUG`, temporariamente) e verifique o nome da reivindicação e os valores exatos
  dos grupos; verifique se o grupo do BuggyWuggy existe.

## Testes {#testing}

Os testes de integração do BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) fazem login
por meio de um provedor real de OIDC:

- por padrão **Keycloak** em um contêiner (Testcontainers, imagem
  `quay.io/keycloak/keycloak:26.8.1`) com o reino
  `server/src/test/resources/sso/keycloak-realm.json`;
- com `BUGGYWUGGY_TEST_OIDC=mock` um pequeno provedor de OIDC dentro do JVM de teste (fluxo de código, PKCE,
  tokens de ID RS256, userinfo, encerrar sessão), como nos executores de CI.

Para tentar o single sign-on manualmente com o mesmo reino:

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

e configure o provedor com `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. Os usuários são `alice`, `bob`, `carol`
e `dave`, cada um com a senha `<name>-password`; `alice` está no grupo
`buggywuggy-admins`, e o endereço de e-mail de `carol` não foi verificado.
