<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Authentification unique (OpenID Connect) {#single-sign-on-openid-connect}

Documentation technique pour les administrateurs qui connectent BuggyWuggy à un fournisseur d'identité
(IdP) tel que Keycloak, Microsoft Entra ID ou Authentik. L'authentification unique est optionnelle : sans
fournisseurs dans la configuration, BuggyWuggy n'a que son propre login par mot de passe.

## Contenu {#contents}

1. [Fonctionnement](#how-it-works)
2. [Décisions](#decisions)
3. [Paramètres](#settings)
4. [Comptes : liaison, création, placeholders](#accounts-linking-creating-placeholders)
5. [Synchronisation des groupes](#group-synchronisation)
6. [Connexion par mot de passe et accès d'urgence](#password-login-and-emergency-access)
7. [Déconnexion](#logging-out)
8. [Exemples par fournisseur d'identité](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Proxy inverse et certificats](#reverse-proxy-and-certificates)
10. [Administration](#administration)
11. [Dépannage](#troubleshooting)
12. [Tests](#testing)

## Fonctionnement {#how-it-works}

BuggyWuggy est un *partie fiable* OpenID Connect utilisant le **flux de code d'autorisation avec
PKCE** (S256), en tant que client confidentiel (avec un secret client) ou un client public (sans).

1. La page de connexion affiche un bouton **Se connecter avec *nom*** par fournisseur. Il pointe vers
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy envoie le navigateur à l'IdP avec `state`, `nonce` et un défi PKCE.
3. Après la connexion à l'IdP, le navigateur retourne à
   `<BuggyWuggy>/login/oauth2/code/<id>`. BuggyWuggy échange le code pour des tokens via une
   connexion directe avec l'IdP, vérifie le token ID (signature depuis le JWKS de l'IdP, émetteur,
   public, date d'expiration, nonce) et lit l'endpoint userinfo.
4. La revendication `sub` de l'IdP est recherchée dans le tableau `user_identity`. Si elle n'est pas connue encore,
   BuggyWuggy relie un compte existant, en crée un ou refuse : voir
   [Comptes](#accounts-linking-creating-placeholders).
5. L'utilisateur obtient une session normale BuggyWuggy (Spring Session dans la base de données), avec les
   autorisations de son compte BuggyWuggy, et atterrit sur `next`.

Faites qui valent la peine d'être connus :

- **Découverte.** Seul le `issuer-uri` est configuré ; les endpoints proviennent de
  `<issuer-uri>/.well-known/openid-configuration`. La découverte a lieu à la première connexion, pas à
  l'initialisation : BuggyWuggy démarre également lorsque l'IdP est hors ligne. Lorsque l'IdP ne peut pas être atteint,
  la page de connexion l'indique, et la découverte est réessayée après une minute au plus tôt.
- **Aucun token n'est stocké.** Les tokens d'accès et de rafraîchissement sont jetés après la connexion. Seul
  le token ID reste dans la session de l'utilisateur, comme `id_token_hint` pour se déconnecter de l'IdP.
  BuggyWuggy n'appelle pas les API de l'IdP au nom des utilisateurs.
- **La session appartient à BuggyWuggy.** Sa durée de vie est celle du délai d'expiration de la session de BuggyWuggy, pas la
  durée de vie des tokens de l'IdP. Un utilisateur désactivé à l'IdP garde une session BuggyWuggy déjà ouverte jusqu'à ce qu'elle expire ou qu'ils se déconnectent ; désactivez le compte dans BuggyWuggy pour le terminer immédiatement (voir [Administration](#administration)).
- **Plusieurs fournisseurs** peuvent être configurés en même temps, chacun avec ses propres paramètres.
- **L'URL de rappel** est `<scheme>://<host>/login/oauth2/code/<id>`, prise depuis la requête.
  Derrière un proxy inverse, voir [Proxy inverse](#reverse-proxy-and-certificates).

## Décisions {#decisions}

| Sujet | Décision |
|---|---|
| Protocole | Seulement OpenID Connect. SAML et LDAP ne sont pas pris en charge ; la plupart des IdPs qui parlent SAML parlent également OIDC. |
| Comptes lors de la première connexion | Par fournisseur : `create-users` (par défaut **faux** : un administrateur crée d'abord le compte, pour les environnements à haute sécurité). |
| Comptes existants | Liés lors de la première connexion par adresse e-mail vérifiée (par défaut), par nom d'utilisateur, ou pas du tout. |
| Placeholders importés | Deviennent le compte de l'utilisateur lorsqu'ils sont liés, donc les tickets et commentaires importés leur appartiennent. |
| Groupes | Optionnel : l'appartenance aux groupes BuggyWuggy mappés suit l'IdP. |
| Connexion par mot de passe | `all`, `system-admins` ou `none`. |
| Authentification à deux facteurs | Une connexion de signalisation unique ne demande pas le deuxième facteur propre à BuggyWuggy ; imposez l'authentification multifactorielle (MFA) à l'IdP. |
| Déconnexion | Aussi à l'IdP (déconnexion initiée par le RP), lorsque l'IdP le prend en charge. |
| Journaux | Jamais stockés dans la base de données. |

## Paramètres {#settings}

L'authentification unique est configurée dans le fichier de configuration (voir
[Fichier de configuration](installation.md#configuration-file)), sous `buggywuggy.security.sso`.
Les listes et les cartes ne peuvent pas être données comme variables d'environnement, utilisez donc le fichier pour les fournisseurs ;
le secret client peut toutefois provenir de l'environnement (voir ci-dessous).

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

| Paramètre | Valeur par défaut | Signification |
|---|---|---|
| `password-login` | `all` | Qui peut se connecter avec un mot de passe BuggyWuggy : tout le monde, uniquement les administrateurs du système, ou personne. Variable d'environnement `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Voir [Connection par mot de passe](#password-login-and-emergency-access). |
| `providers.<id>` | — | Une entrée par IdP. L'identifiant fait partie des URLs (`/oauth2/authorization/<id>`, l'URL de rappel) et est stocké avec chaque identité liée : ne le changez pas plus tard, sinon chaque utilisateur est lié à nouveau. |
| `display-name` | l'identifiant | Nom sur le bouton de connexion et dans l'administration. |
| `issuer-uri` | — (obligatoire) | L'émetteur exactement comme l'IdP l'écrit dans son document de découverte, y compris un suffixe `/` s'il en a un. |
| `client-id` | — (obligatoire) | L'identifiant (application) enregistré auprès de l'IdP. |
| `client-secret` | vide | Le secret client. Vide : un client public, authentifié uniquement par PKCE. |
| `scopes` | `openid, profile, email` | Doit contenir `openid`. Ajoutez l'étendue qui donne l'attribut des groupes si l'IdP en a besoin (par exemple `groups`). |
| `username-claim` | `preferred_username` | Attribut contenant le nom d'utilisateur pour les nouveaux comptes et pour `link-users-by: username`. Doit correspondre aux règles de nom d'utilisateur de BuggyWuggy : 2 à 100 lettres, chiffres et `. _ @ + -`. |
| `create-users` | `false` | `true` : quelqu'un que l'IdP connaît mais que BuggyWuggy n'a pas de compte à leur première connexion, dans le groupe `users`. `false` : ils sont refusés jusqu'à ce qu'un administrateur crée le compte. |
| `link-users-by` | `email` | La manière dont une première connexion trouve un compte existant : `email` (uniquement si l'IdP indique que l'adresse est vérifiée, `email_verified`), `username` (l'`username-claim`), ou `none`. |
| `groups-claim` | vide | Attribut contenant les groupes de l'utilisateur à l'IdP (une liste de noms, ou un seul nom). Vide : les groupes ne sont pas synchronisés. |
| `group-mapping` | vide | Liste de `idp-group` → `group` (un groupe BuggyWuggy). Nécessite `groups-claim`. |
| `logout-at-provider` | `true` | Se déconnecter de BuggyWuggy termine également la session à l'IdP. |

Le secret client en tant que variable d'environnement, par exemple dans `/etc/buggywuggy/buggywuggy.env`
(majuscules, `.` et `-` deviennent `_`) :

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

BuggyWuggy refuse de démarrer lorsqu'un fournisseur manque de `issuer-uri` ou `client-id`, lorsqu'il manque `openid` dans les étendues, lorsqu'`group-mapping` est défini sans `groups-claim`, et lorsqu'`password-login` n'est pas `all` sans fournisseur configuré (personne ne peut se connecter).

### Quoi inscrire à l'IdP {#what-to-register-at-the-idp}

| Élément | Valeur |
|---|---|
| Type de client | OpenID Connect, confidentiel (avec secret) — ou public avec PKCE |
| Grant / flux | Code d'autorisation (flux standard). Aucun flux implicite, aucun grant de mot de passe. |
| URI de redirection (callback) | `https://bugs.example.org/login/oauth2/code/<id>` |
| URI de redirection après la déconnexion | `https://bugs.example.org/login` |
| PKCE | S256 (peut être imposé) |
| Portées | `openid profile email` (+ la portée des groupes, si applicable) |

## Comptes : liaison, création, placeholders {#accounts-linking-creating-placeholders}

À chaque connexion, l'`sub` (sujet) de l'IdP identifie l'utilisateur : il est stable à l'IdP, contrairement
à un nom d'utilisateur ou à une adresse e-mail. Un `(provider, sub)` connu mène toujours au même compte, même
si le nom ou l'adresse de l'utilisateur changent à l'IdP.

À la **première** connexion avec un fournisseur (un `sub` inconnu) :

1. **Lier** un compte existant, comme `link-users-by` l'indique :
   - `email` — le compte avec la même adresse e-mail (insensible à la casse). Seulement lorsque l'IdP définit `email_verified: true` ; sinon la connexion est refusée avec *"Votre adresse e-mail n'est pas vérifiée auprès du fournisseur d'identité"*, car quelqu'un d'autre pourrait autrement prétendre un compte en entrant son adresse à un IdP qui ne vérifie pas les adresses.
   - `username` — le compte dont le nom d'utilisateur est égal à `username-claim`. Utilisez uniquement cela
     lorsque les noms d'utilisateur à l'IdP sont attribués par les administrateurs (pas d'inscription autonome), car cela donne le compte BuggyWuggy à quiconque a ce nom à l'IdP.
   - `none` — aucune liaison ; avec `create-users: true` un nouveau compte est créé, sinon la
     connexion est refusée.
2. Sinon, avec `create-users: true`, **créer** un compte : nom d'utilisateur depuis
   `username-claim`, nom d'affichage depuis `name`, adresse e-mail depuis `email`, membre du groupe `users`, sans mot de passe. Refusé lorsque le nom d'utilisateur ou l'adresse e-mail est déjà utilisée
   par un autre compte (lier ce compte, ou demander à l'administrateur).
3. Sinon **refuser** : *"Vous n'avez pas encore de compte BuggyWuggy. Demandez à votre administrateur de
   le créer."*

Un compte peut être lié à une seule identité par fournisseur. Un compte inactif ne peut pas se connecter,
ni même via la signalisation unique.

**Comptes uniquement SSO.** Lorsqu'un fournisseur est configuré, un administrateur peut créer un utilisateur
avec **Signalisation unique uniquement (aucun mot de passe)** (Administration → Utilisateurs → Créer un utilisateur). Un tel utilisateur ne peut se connecter qu'via un IdP ; son profil n'a pas de section mot de passe, et la liste des utilisateurs le montre avec le badge *Signalisation unique uniquement*. Un administrateur peut toutefois lui donner un mot de passe avec **Définir le mot de passe**.

**Placeholders importés.** Les importateurs créent des *placeholders* pour les auteurs qui n'ont
pas de compte BuggyWuggy (inactif, aucun mot de passe, aucune adresse e-mail). Lors de la première connexion qui lie un placeholder, il devient un compte actif normal : les tickets, commentaires et historique importés sous ce nom deviennent alors ceux de l'utilisateur. Comme les placeholders n'ont **aucune adresse e-mail**, ils sont trouvés avec `link-users-by: username` — le nom d'utilisateur du placeholder est le nom de l'auteur dans l'ancien suivi, donc cela ne fonctionne que lorsque cela correspond au nom d'utilisateur à l'IdP. Sinon, un administrateur peut d'abord donner à ce placeholder l'adresse e-mail de l'utilisateur, afin que `link-users-by: email` le trouve.

**Configuration haute sécurité.** Conservez `create-users: false` (la valeur par défaut) et `link-users-by:
email` ou `username` : seuls les comptes créés par un administrateur peuvent se connecter. Faites-les uniquement SSO et définissez `password-login: system-admins` ou `none`.

## Synchronisation des groupes {#group-synchronisation}

Avec `groups-claim` et `group-mapping`, l'appartenance de chaque groupe **mappé** de BuggyWuggy suit l'IdP à chaque connexion : un utilisateur présent dans `idp-group` est ajouté à `group`, un utilisateur absent est supprimé. Les groupes qui ne figurent pas dans la correspondance restent inchangés, ils peuvent donc toujours être gérés manuellement dans BuggyWuggy. Plusieurs groupes IdP peuvent être mappés au même groupe BuggyWuggy ; alors, l'appartenance à l'un d'eux suffit.

- Les groupes BuggyWuggy doivent exister (Administration → Groupes). Une correspondance vers un groupe manquant est ignorée avec un message d'avertissement dans le journal.
- Les changements à l'IdP prennent effet à la prochaine connexion, et non pendant une session ouverte.
- La correspondance vers `administrators` confère à BuggyWuggy l'administration à qui gère ce groupe à l'IdP. Le drapeau *Administrateur du système* n'est jamais défini par le single sign-on.
- Certains IdP envoient des identifiants de groupe ou des chemins complets au lieu des noms (voir les exemples) ; écrivez-les dans `idp-group` exactement tels qu'ils apparaissent dans le jeton.

## Connexion par mot de passe et accès d'urgence {#password-login-and-emergency-access}

| `password-login` | Page de connexion | Connexion par mot de passe |
|---|---|---|
| `all` | Boutons IdP, et le formulaire de mot de passe en dessous | tout le monde possédant un mot de passe |
| `system-admins` | Boutons IdP ; le formulaire de mot de passe derrière le lien *Connexion administrateur avec mot de passe* | uniquement les administrateurs du système |
| `none` | Seulement les boutons IdP | personne (`POST /api/v1/auth/login` répond 403) |

Avec `system-admins`, un utilisateur qui n'est pas un administrateur du système reçoit la même réponse qu'un
mot de passe incorrect, donc le formulaire de connexion ne dit pas quels mots de passe sont corrects.

**Accès d'urgence.** Avec `system-admins`, un administrateur du système avec un mot de passe peut toujours
se connecter, même lorsque l'IdP est hors ligne — recommandé pour la production. Avec `none`, une panne de l'
IdP bloque tout le monde ; pour y entrer, définissez `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (ou
`system-admins`) dans l'environnement et redémarrez BuggyWuggy.

**Authentification à deux facteurs.** L'authentification à deux facteurs propre à BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
s'applique uniquement aux connexions par mot de passe. Une connexion par signalisation unique est considérée comme fiable car elle provient de l'IdP :
configurez l'authentification multifactorielle là-bas (dans Keycloak : *Authentication → Required actions → Configure OTP*, ou
un flux OTP conditionnel ; dans Entra ID : Conditional Access).

## Se déconnecter {#logging-out}

Avec `logout-at-provider: true` (le paramètre par défaut), **Se déconnecter** dans BuggyWuggy termine la
session BuggyWuggy et envoie ensuite le navigateur à la page `end_session_endpoint` de l'IdP avec
`id_token_hint`, `client_id` et `post_logout_redirect_uri=<BuggyWuggy>/login`. L'IdP termine
sa propre session (ainsi la prochaine fois que **Se connecter avec …** demandera à nouveau le mot de passe) et revient à
la page de connexion de BuggyWuggy. Enregistrez cette URL en tant qu'URI de redirection autorisé après la déconnexion à l'IdP ;
sinon, l'IdP affiche sa propre page « déconnecté ».

Lorsque l'IdP n'a pas de `end_session_endpoint` dans son document de découverte (Google, GitLab,
Forgejo), ou avec `logout-at-provider: false`, uniquement la session BuggyWuggy se termine ; l'utilisateur reste
connecté à l'IdP. La déconnexion en arrière-plan (l'IdP terminant les sessions BuggyWuggy) n'est pas
prise en charge.

Pour l'API REST : `POST /api/v1/auth/logout` répond `204` après une connexion par mot de passe et `200`
avec `{"redirectUrl": "..."}` après une connexion par signalisation unique.

## Exemples par fournisseur d'identité {#examples-per-identity-provider}

Dans tous les exemples, BuggyWuggy s'exécute à `https://bugs.example.org`. Remplacez les noms d'hôte, les identifiants et les secrets.

### Keycloak {#keycloak}

Dans le tableau de bord d'administration de Keycloak (version 26) :

1. Choisissez ou créez le realm (ici `example`).
2. **Clients → Créer un client** : tapez *OpenID Connect*, client id `buggywuggy`, nom
   `BuggyWuggy`. Suivant : *Client authentication* **activé**, *Standard flow* activé, *Direct access
   grants* désactivé. Suivant :
   - *Valid redirect URIs* : `https://bugs.example.org/login/oauth2/code/keycloak`
   - *Valid post logout redirect URIs* : `https://bugs.example.org/login`
   - *Web origins* : `+`
3. Onglet **Credentials** : copiez le *Client secret*.
4. Onglet **Advanced → Advanced settings** : *Proof Key for Code Exchange Code Challenge Method*
   `S256` (optionnel, impose le PKCE).
5. Groupes : **Client scopes → buggywuggy-dedicated → Configurer un nouveau mapper → Group
   Membership** : nom `groups`, *Token Claim Name* `groups`, *Full group path* **désactivé**, *Ajouter
   à ID token*, *access token* et *userinfo* activé.
6. Assurez-vous que les utilisateurs ont une adresse e-mail avec *Email verified* activé (ou laissez Keycloak vérifier
   les adresses : *Realm settings → Login → Verify email*).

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

(`${KEYCLOAK_SECRET}` est rempli à partir de la variable d'environnement du même nom.)

Le même client comme **import de realm** (import partiel via *Realm settings → Action → Partial
import*, ou `kc.sh import`), comme utilisé par les propres tests de BuggyWuggy
(`server/src/test/resources/sso/keycloak-realm.json`) :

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

Avec *Full group path* activé, la revendication a `/parent/child` chemins ; écrivez `idp-group` de la même manière.

### Microsoft Entra ID {#microsoft-entra-id}

Dans le centre d'administration Entra : **Inscriptions d'applications → Nouvelle inscription** :

1. Nom `BuggyWuggy`, *Comptes dans ce répertoire organisationnel uniquement*, URI de redirection
   plateforme **Web** : `https://bugs.example.org/login/oauth2/code/entra`.
2. **Authentification → Web → URI de redirection** : ajoutez `https://bugs.example.org/login` également ;
   Entra ID ne retourne qu'à un URI de redirection post-logout qui est enregistré comme URI de redirection.
3. **Certificats et secrets → Nouveau secret client** : copiez la *valeur* (et non l'ID). Notez sa
   date d'expiration : les connexions BuggyWuggy échouent une fois qu'elle expire.
4. **Configuration des jetons → Ajouter une revendication facultative → ID** : `email`, `preferred_username`.
   Pour les groupes : **Ajouter une revendication de groupe → Groupes de sécurité**, revendication de jeton ID *ID de groupe*.
5. Copiez l'*ID du répertoire (locataire)* et l'*ID de l'application (client)* depuis **Aperçu général**.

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

Notes :

- Utilisez l'ID du locataire dans l'émetteur, et non `common` ou `organizations` : l'émetteur dans les
  jetons doit être égal à `issuer-uri`.
- Entra ID n'envoie **pas** `email_verified`, donc `link-users-by: email` refuse de lier
  les comptes existants. Utilisez `username` (les noms d'utilisateurs BuggyWuggy sont égaux au UPN) ou `none`, ou
  laissez les administrateurs créer les comptes avec des noms d'utilisateurs correspondants.
- La revendication de groupe contient les **IDs d'objets** de groupe, pas les noms. Les utilisateurs appartenant à plus de 200 groupes
  ne reçoivent aucune revendication de groupe du tout (*surcharge des groupes*) ; affectez les groupes pertinents à l'
  application (*Applications d'entreprise → BuggyWuggy → Propriétés → Affectation requise*,
  et *Configuration des jetons → Groupes assignés à l'application*) pour rester en dessous de ce seuil.

### Authentik {#authentik}

Dans Authentik : **Applications → Fournisseurs → Créer → Fournisseur OAuth2/OpenID** :

- *Type de client* : Confidentiel ; *URI de redirection* : `https://bugs.example.org/login/oauth2/code/authentik`
  (strict) ; clé de signature : le certificat par défaut.
- *Paramètres avancés du protocole → Portées* : `openid`, `email`, `profile` (la carte
  par défaut `profile` inclut l'attribut `groups` avec les noms de groupe).
- Ensuite **Applications → Créer** avec le slug `buggywuggy` et ce fournisseur.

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

L'émetteur se termine par `/`. Authentik envoie `email_verified: false` sauf si configuré
autrement : pour `link-users-by: email`, créez une carte de portée qui renvoie
`"email_verified": True` pour les adresses que vous faites confiance, ou utilisez `username`.

### Google Workspace {#google-workspace}

Dans le console Google Cloud de l'organisation : **APIs & Services → OAuth consent screen**
avec *Type d'utilisateur* **Interne** (seulement les comptes de l'organisation Workspace), puis
**Credentials → Créer des identifiants → ID client OAuth**, type *Application web*, URI de redirection autorisés
URI `https://bugs.example.org/login/oauth2/code/google`.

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

Google n'envoie pas de groupes et n'a pas de point de terminaison de déconnexion. **Important :** avec un écran de consentement *Externe*
tous les comptes Google du monde peuvent se connecter ; puis gardez `create-users: false`, afin que seules
les comptes créés par un administrateur puissent accéder.

### GitLab {#gitlab}

Dans GitLab : **Zone d'administration → Applications → Nouvelle application** (ou sous un groupe : *Paramètres →
Applications*) : URI de redirection `https://bugs.example.org/login/oauth2/code/gitlab`,
*Confidentiel* activé, portée `openid`, `profile`, `email`.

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

La revendication `groups` de GitLab (provenant de l'endpoint userinfo) contient les chemins complets des groupes. GitLab ne dispose d'aucun endpoint de déconnexion pour les applications.

### Forgejo {#forgejo}

Dans Forgejo : **Administration du site → Intégrations → Applications** (ou *Paramètres →
Applications* d'un utilisateur ou d'une organisation) : nom `BuggyWuggy`, URI de redirection
`https://bugs.example.org/login/oauth2/code/forgejo`, *Client confidentiel* activé.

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

L'émetteur est `ROOT_URL` de Forgejo, avec le suffixe `/`. Avec l'étendue `groups`, la
prétention `groups` contient les noms d'organisation et les entrées `organisation:team`. Forgejo n'a
aucun point de terminaison de déconnexion.

## Proxy inverse et certificats {#reverse-proxy-and-certificates}

**Derrière un proxy inverse** BuggyWuggy doit connaître son schéma public et son nom d'hôte, tous deux pour
l'URL de rappel qu'il envoie à l'IdP et celle qu'il vérifie lors du retour du navigateur. Définissez, comme
décrit dans [HTTPS avec un proxy inverse](installation.md#https-with-a-reverse-proxy):

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Sans `SERVER_FORWARD_HEADERS_STRATEGY=framework`, BuggyWuggy envoie
`http://localhost:8080/login/oauth2/code/<id>` comme rappel, ce que l'IdP refuse (*invalid
redirect_uri*).

**Le certificat de l'IdP** doit être approuvé par Java. Un certificat d'une CA publique fonctionne tel quel.
Pour une CA interne, ajoutez-le à un truststore et pointez Java vers celui-ci, par exemple dans
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

BuggyWuggy se connecte directement à l'IdP (découverte, jeton, userinfo et points de terminaison JWKS) : l'IdP doit être accessible depuis le serveur, et non seulement depuis les navigateurs des utilisateurs, et sous le même
nom d'hôte que dans `issuer-uri`.

**Horloge.** Les jetons ID sont vérifiés pour leur expiration ; veillez à synchroniser les horloges de BuggyWuggy et de l'IdP
(NTP).

## Administration {#administration}

- **Administration → Utilisateurs → *utilisateur*** a une section **Signalisation unique** avec les fournisseurs auxquels
  l'utilisateur est lié, l'adresse e-mail fournie par l'IdP, ainsi que la première et la dernière connexion. **Supprimer le lien**
  supprime le lien et déconnecte l'utilisateur partout ; sa prochaine connexion avec ce fournisseur sera à nouveau une
  première connexion (liée, créée ou refusée selon les paramètres du fournisseur). Utilisez-le lorsque
  le compte a été lié à la personne incorrecte, ou que l'IdP a été remplacé.
- **Désactiver** un utilisateur termine ses sessions et bloque également les connexions via la signalisation unique.
- Les utilisateurs qui se connectent uniquement via un IdP n'ont aucun mot de passe : le badge *SSO uniquement*. *Définir un mot de passe*
  en leur donne un (utile pour un administrateur du système avec `password-login: system-admins`).
- Le journal (`journalctl -u buggywuggy`) affiche chaque connexion SSO, lien, création de compte et changement de groupe
  au niveau INFO, ainsi que les connexions refusées ou échouées avec leur raison.

Le tableau de base de données est `user_identity` (voir [Modèle de domaine](../../domain-model.md)) :

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Dépannage {#troubleshooting}

La page de connexion affiche un message ; le journal de BuggyWuggy contient les détails.

| Message sur la page de connexion | Cause et remède |
|---|---|
| *Le fournisseur d'identité ne peut pas être atteint pour le moment* | La découverte à `<issuer-uri>/.well-known/openid-configuration` a échoué (URI incorrect, DNS, pare-feu, certificat). Le journal contient l'exception. BuggyWuggy tente à nouveau après une minute. |
| *Ce fournisseur de signalisation unique n'est pas configuré* | L'id dans l'URL n'est pas dans la configuration (un signet ancien, ou l'id a été renommé). |
| *Vous n'avez pas encore de compte BuggyWuggy* | `create-users: false` et aucun compte existant n'a été trouvé par `link-users-by`. Créez le compte (uniquement SSO) avec la même adresse e-mail ou le même nom d'utilisateur. |
| *Votre adresse e-mail n'est pas vérifiée auprès du fournisseur d'identité* | Un compte avec cette adresse existe, mais l'IdP envoie `email_verified: false` ou rien (Entra ID). Vérifiez l'adresse auprès de l'IdP ou utilisez `link-users-by: username`. |
| *Votre compte BuggyWuggy a été désactivé* | Activez le compte sous Administration → Utilisateurs. |
| *Un compte avec votre nom d'utilisateur / adresse e-mail existe déjà* | `create-users: true` a tenté de créer un compte, mais le nom ou l'adresse est déjà utilisée par un compte non lié. Liez par cet attribut, ou modifiez l'un des comptes. |
| *déjà lié à une autre identité auprès de ce fournisseur* | Le compte est lié à une autre `sub` du même fournisseur (par exemple, le compte IdP a été recréé). **Unlink** sous Administration → Utilisateurs. |
| *Votre nom d'utilisateur auprès du fournisseur d'identité ne peut pas être utilisé* | L'`username-claim` est manquant ou ne correspond pas aux règles de nom d'utilisateur de BuggyWuggy. Choisissez une autre revendication (par exemple, `email`). |
| *Le fournisseur d'identité n'a pas fourni d'adresse e-mail* | Ajoutez l'étendue `email`, et assurez-vous que l'utilisateur a une adresse auprès de l'IdP. |
| *La connexion auprès du fournisseur d'identité a été annulée* | L'utilisateur a annulé, ou a refusé le consentement. |
| *La connexion via la signalisation unique n'a pas fonctionné* | Consultez le journal : par exemple, `invalid_redirect_uri` / *mismatch de redirect_uri* (en-têtes de proxy, voir ci-dessus), `invalid_client` (secret client incorrect, ou expiré), `invalid_id_token` (l'émetteur diffère de `issuer-uri`, souvent un manquant ou un supplémentaire fin `/` ; ou horloges désynchronisées). |

Autres symptômes :

- **L'IdP affiche *URI de redirection invalide*** avant le formulaire de connexion : l'URL de rappel envoyée par BuggyWuggy
  n'est pas enregistrée. Consultez le paramètre `redirect_uri` dans la barre d'adresse du navigateur ;
  `http://` ou l'hôte incorrect signifie que les paramètres de proxy ci-dessus sont manquants.
- **Après la déconnexion, l'IdP affiche sa propre page** au lieu de revenir : enregistrez
  `https://bugs.example.org/login` comme URI de redirection après la déconnexion.
- **Les groupes ne sont pas synchronisés :** décodez le jeton ID ou l'userinfo (niveau de journalisation
  `org.springframework.security=DEBUG`, temporairement) et vérifiez le nom de la revendication et les valeurs exactes
  des groupes ; vérifiez que le groupe BuggyWuggy existe.

## Tests {#testing}

Les tests d'intégration de BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) se connectent
via un fournisseur OIDC réel :

- par défaut **Keycloak** dans un conteneur (Testcontainers, image
  `quay.io/keycloak/keycloak:26.8.1`) avec le royaume
  `server/src/test/resources/sso/keycloak-realm.json` ;
- avec `BUGGYWUGGY_TEST_OIDC=mock` un petit fournisseur OIDC à l'intérieur du test JVM (flux de code, PKCE,
  jetons ID RS256, userinfo, fin de session), comme sur les exécutants CI.

Pour essayer la signalisation unique manuellement avec le même royaume :

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

et configurer le fournisseur avec `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. Les utilisateurs sont `alice`, `bob`, `carol`
et `dave`, chacun avec le mot de passe `<name>-password` ; `alice` est dans le groupe
`buggywuggy-admins`, et l'adresse e-mail de `carol` n'est pas vérifiée.
