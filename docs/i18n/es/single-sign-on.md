<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Single Sign-On (OpenID Connect) {#single-sign-on-openid-connect}

Documentación técnica para administradores que conectan BuggyWuggy a un proveedor de identidad
(IdP) como Keycloak, Microsoft Entra ID o Authentik. El single sign-on es opcional: sin
proveedores en la configuración, BuggyWuggy solo tiene su propio inicio de sesión con contraseña.

## Contenido {#contents}

1. [Cómo funciona](#how-it-works)
2. [Decisiones](#decisions)
3. [Configuración](#settings)
4. [Cuentas: vinculación, creación, marcadores de posición](#accounts-linking-creating-placeholders)
5. [Sincronización de grupos](#group-synchronisation)
6. [Inicio de sesión con contraseña y acceso de emergencia](#password-login-and-emergency-access)
7. [Cerrar sesión](#logging-out)
8. [Ejemplos por proveedor de identidad](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Proxy inverso y certificados](#reverse-proxy-and-certificates)
10. [Administración](#administration)
11. [Solución de problemas](#troubleshooting)
12. [Pruebas](#testing)

## Cómo funciona {#how-it-works}

BuggyWuggy es un *relying party* de OpenID Connect que utiliza el **flujo de código de autorización con
PKCE** (S256), como cliente confidencial (con un secreto de cliente) o un cliente público (sin).

1. La página de inicio de sesión muestra un botón **Iniciar sesión con *nombre*** por proveedor. Se enlaza a
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy envía el navegador al IdP con `state`, `nonce` y un desafío PKCE.
3. Después del inicio de sesión en el IdP, el navegador regresa a
   `<BuggyWuggy>/login/oauth2/code/<id>`. BuggyWuggy intercambia el código por tokens mediante una
   conexión directa al IdP, verifica el token ID (firma del JWKS del IdP, emisor,
   audiencia, caducidad, noce) y lee el punto final de usuario.
4. La reclamación `sub` del IdP se busca en la tabla `user_identity`. Si no se conoce aún,
   BuggyWuggy vincula una cuenta existente, crea una o se niega: ver
   [Cuentas](#accounts-linking-creating-placeholders).
5. El usuario obtiene una sesión normal de BuggyWuggy (Spring Session en la base de datos), con los
   permisos de su cuenta de BuggyWuggy, y llega a `next`.

Hechos importantes:

- **Descubrimiento.** Solo se configura el `issuer-uri`; los puntos finales provienen de
  `<issuer-uri>/.well-known/openid-configuration`. El descubrimiento ocurre en el primer inicio de sesión, no en
  el inicio: BuggyWuggy también inicia cuando el IdP está caído. Cuando no se puede alcanzar al IdP,
  la página de inicio de sesión lo indica, y se intenta el descubrimiento nuevamente después de un minuto como mínimo.
- **No se almacenan tokens.** Los tokens de acceso y actualización se descartan después del inicio de sesión. Solo
  el token ID permanece en la sesión del usuario, como `id_token_hint` para cerrar sesión en el IdP.
  BuggyWuggy no llama a APIs del IdP en nombre de los usuarios.
- **La sesión es de BuggyWuggy.** Su vida útil es el tiempo de expiración de la sesión de BuggyWuggy, no la
  vida útil de los tokens del IdP. Un usuario deshabilitado en el IdP mantiene una sesión de BuggyWuggy que
  ya está abierta hasta que expire o se cierre sesión; desactive la cuenta en BuggyWuggy para
  finalizarla de inmediato (ver [Administración](#administration)).
- **Varios proveedores** pueden configurarse al mismo tiempo, cada uno con sus propias configuraciones.
- **La URL de devolución de llamada** es `<scheme>://<host>/login/oauth2/code/<id>`, tomada de la solicitud.
  Detrás de un proxy inverso, ver [Proxy inverso](#reverse-proxy-and-certificates).

## Decisiones {#decisions}

| Tema | Decisión |
|---|---|
| Protocolo | Solo OpenID Connect. No se admite SAML ni LDAP; la mayoría de los proveedores de identidad que hablan SAML también hablan OIDC. |
| Cuentas en la primera conexión | Por proveedor: `create-users` (por defecto **falso**: un administrador crea la cuenta primero, para entornos de alta seguridad). |
| Cuentas existentes | Vinculadas en la primera conexión mediante una dirección de correo electrónico verificada (por defecto), mediante nombre de usuario, o no en absoluto. |
| Marcadores de posición de importaciones | Se convierten en la cuenta del usuario cuando se vinculan, por lo que las incidencias e comentarios importados son suyos. |
| Grupos | Opcional: la membresía de los grupos mapeados de BuggyWuggy sigue al proveedor de identidad. |
| Conexión con contraseña | `all`, `system-admins` o `none`. |
| Autenticación de dos factores | Una conexión de sign-on único no pide el segundo factor propio de BuggyWuggy; impone MFA en el proveedor de identidad. |
| Cerrar sesión | También en el proveedor de identidad (cierre de sesión iniciado por el RP), cuando el proveedor de identidad lo admita. |
| Tokens | Nunca almacenados en la base de datos. |

## Configuración {#settings}

El sign-on único se configura en el archivo de configuración (ver
[Archivo de configuración](installation.md#configuration-file)), bajo `buggywuggy.security.sso`.
Las listas y los mapas no pueden darse bien como variables de entorno, así que use el archivo para los proveedores;
el secreto del cliente aún puede venir del entorno (ver a continuación).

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

| Configuración | Valor predeterminado | Significado |
|---|---|---|
| `password-login` | `all` | Quién puede iniciar sesión con una contraseña de BuggyWuggy: todos, solo administradores de sistemas, o nadie. Variable de entorno `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Ver [Inicio de sesión con contraseña](#password-login-and-emergency-access). |
| `providers.<id>` | — | Una entrada por IdP. El id es parte de las URLs (`/oauth2/authorization/<id>`, la URL de devolución de llamada) y se almacena con cada identidad vinculada: no lo cambie después, o cada usuario se vinculará de nuevo. |
| `display-name` | el id | Nombre en el botón de inicio de sesión y en la administración. |
| `issuer-uri` | — (requerido) | El emisor exactamente como lo escribe el IdP en su documento de descubrimiento, incluyendo un final `/` si tiene uno. |
| `client-id` | — (requerido) | El id del cliente (aplicación) registrado en el IdP. |
| `client-secret` | vacío | El secreto del cliente. Vacío: un cliente público, autenticado solo por PKCE. |
| `scopes` | `openid, profile, email` | Debe contener `openid`. Agregue el ámbito que da la reclamación de grupos si el IdP lo necesita (por ejemplo, `groups`). |
| `username-claim` | `preferred_username` | Reclamación con el nombre de usuario para nuevas cuentas y para `link-users-by: username`. Debe coincidir con las reglas de nombre de usuario de BuggyWuggy: 2–100 letras, dígitos y `. _ @ + -`. |
| `create-users` | `false` | `true`: alguien que el IdP conoce pero BuggyWuggy no tiene una cuenta en su primer inicio de sesión, en el grupo `users`. `false`: se les rechaza hasta que un administrador cree la cuenta. |
| `link-users-by` | `email` | Cómo un primer inicio de sesión encuentra una cuenta existente: `email` (solo si el IdP dice que la dirección está verificada, `email_verified`), `username` (el `username-claim`), o `none`. |
| `groups-claim` | vacío | Reclamación con los grupos del usuario en el IdP (una lista de nombres, o un solo nombre). Vacío: los grupos no se sincronizan. |
| `group-mapping` | vacío | Lista de `idp-group` → `group` (un grupo de BuggyWuggy). Requiere `groups-claim`. |
| `logout-at-provider` | `true` | Cerrar sesión de BuggyWuggy también termina la sesión en el IdP. |

El secreto del cliente como variable de entorno, por ejemplo, en `/etc/buggywuggy/buggywuggy.env`
(mayúsculas, `.` y `-` se convierten en `_`):

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

BuggyWuggy se niega a iniciar cuando un proveedor carece de `issuer-uri` o `client-id`, cuando los ámbitos carecen de `openid`, cuando `group-mapping` se establece sin `groups-claim`, y cuando
`password-login` no es `all` mientras no se configure ningún proveedor (nadie podría iniciar sesión).

### Qué registrar en el IdP {#what-to-register-at-the-idp}

| Elemento | Valor |
|---|---|
| Tipo de cliente | OpenID Connect, confidencial (con secreto) — o público con PKCE |
| Concesión / flujo | Código de autorización (flujo estándar). Sin flujo implícito, sin concesión de contraseña. |
| URI de redirección (callback) | `https://bugs.example.org/login/oauth2/code/<id>` |
| URI de redirección después del cierre de sesión | `https://bugs.example.org/login` |
| PKCE | S256 (puede ser obligatorio) |
| Ámbitos | `openid profile email` (+ el ámbito de grupos, si aplica) |

## Cuentas: vinculación, creación, marcadores {#accounts-linking-creating-placeholders}

En cada inicio de sesión, el `sub` (sujeto) del proveedor de identidad identifica al usuario: es estable en el proveedor de identidad, a diferencia de un nombre de usuario o dirección de correo electrónico. Un `(provider, sub)` conocido siempre lleva al mismo cuenta, incluso si el nombre o la dirección del usuario cambia en el proveedor de identidad.

En el **primer** inicio de sesión con un proveedor (un `sub` desconocido):

1. **Vincular** una cuenta existente, como dice `link-users-by`:
   - `email` — la cuenta con la misma dirección de correo electrónico (insensible a mayúsculas y minúsculas). Solo cuando el proveedor de identidad establece `email_verified: true`; de lo contrario, el inicio de sesión se rechazará con *"Su dirección de correo electrónico no está verificada en el proveedor de identidad"*, porque de lo contrario cualquiera podría reclamar una cuenta introduciendo su dirección en un proveedor de identidad que no verifica direcciones.
   - `username` — la cuenta cuyo nombre de usuario es igual al `username-claim`. Solo use esto cuando los nombres de usuario en el proveedor de identidad se asignan por administradores (sin registro autónomo), porque entrega la cuenta de BuggyWuggy a quien tenga ese nombre en el proveedor de identidad.
   - `none` — sin vinculación; con `create-users: true` se crea una nueva cuenta, de lo contrario el inicio de sesión se rechazará.
2. De lo contrario, con `create-users: true`, **crear** una cuenta: nombre de usuario desde `username-claim`, nombre de visualización desde `name`, dirección de correo electrónico desde `email`, miembro del grupo `users`, sin contraseña. Rechazado cuando el nombre de usuario o la dirección de correo electrónico ya están tomados por otra cuenta (vincule esa, o pida al administrador).
3. De lo contrario **rechazar**: *"Aún no tiene una cuenta de BuggyWuggy. Pregúntele a su administrador para que la cree."*

Una cuenta puede estar vinculada a una identidad por proveedor. Una cuenta inactiva no puede iniciar sesión, tampoco a través de sign-on único.

**Cuentas solo con SSO.** Cuando un proveedor está configurado, un administrador puede crear un usuario con **Solo sign-on único (sin contraseña)** (Administración → Usuarios → Crear usuario). Tal usuario solo puede iniciar sesión a través de un proveedor de identidad; su perfil no tiene una sección de contraseña, y la lista de usuarios lo muestra con el distintivo *Solo SSO*. Un administrador aún puede darle una contraseña con **Establecer contraseña**.

**Marcadores de importaciones.** Los importadores crean *marcadores* de cuenta para autores que no tienen una cuenta de BuggyWuggy (inactiva, sin contraseña, sin dirección de correo electrónico). Cuando un primer inicio de sesión vincula un marcador, se convierte en una cuenta activa normal: las incidencias, comentarios e historia importados bajo ese nombre se convierten en propiedad del usuario. Debido a que los marcadores no tienen **dirección de correo electrónico**, se encuentran con `link-users-by: username` — el nombre de usuario del marcador es el nombre del autor en el antiguo seguimiento, por lo tanto esto solo funciona cuando coincide con el nombre de usuario en el proveedor de identidad. De lo contrario, un administrador puede darle al marcador la dirección de correo electrónico del usuario primero, para que `link-users-by: email` lo encuentre.

**Configuración de alta seguridad.** Mantenga `create-users: false` (el valor predeterminado) y `link-users-by:
email` o `username`: solo las cuentas creadas por un administrador pueden iniciar sesión. Hágalas solo con SSO y establezca `password-login: system-admins` o `none`.

## Sincronización de grupos {#group-synchronisation}

Con `groups-claim` y `group-mapping`, la membresía de cada grupo **mapeado** de BuggyWuggy
sigue al IdP en cada inicio de sesión: un usuario en `idp-group` se agrega a `group`, un usuario que no está en él
se elimina. Los grupos que no aparecen en el mapeo se dejan como están, por lo que aún pueden ser
administrados manualmente en BuggyWuggy. Varios grupos de IdP pueden mapearse al mismo grupo de BuggyWuggy; entonces
la membresía de cualquiera de ellos es suficiente.

- Los grupos de BuggyWuggy deben existir (Administración → Grupos). Un mapeo a un grupo que falta
  se omite con una advertencia en el registro.
- Los cambios en el IdP tienen efecto en el próximo inicio de sesión, no durante una sesión abierta.
- El mapeo a `administrators` le da a BuggyWuggy la administración a quien gestiona ese
  grupo en el IdP. La bandera *Administrador del sistema* nunca se establece mediante sign-on único.
- Algunos IdP envían identificadores de grupo o rutas completas en lugar de nombres (ver los ejemplos); escríbalos en
  `idp-group` exactamente como aparecen en el token.

## Inicio de sesión con contraseña y acceso de emergencia {#password-login-and-emergency-access}

| `password-login` | Página de inicio de sesión | Inicio de sesión con contraseña |
|---|---|---|
| `all` | Botones de IdP, y el formulario de contraseña que hay debajo de ellos | todos los usuarios con contraseña |
| `system-admins` | Botones de IdP; el formulario de contraseña detrás del enlace *Inicio de sesión del administrador con contraseña* | solo administradores de sistemas |
| `none` | Solo botones de IdP | nadie (`POST /api/v1/auth/login` responde 403) |

Con `system-admins`, un usuario que no es administrador de sistemas recibe la misma respuesta que una
contraseña incorrecta, por lo que el formulario de inicio de sesión no indica cuáles contraseñas son correctas.

**Acceso de emergencia.** Con `system-admins`, un administrador de sistemas con contraseña siempre
puede iniciar sesión, incluso cuando el IdP esté caído — recomendado para producción. Con `none`, una interrupción del
IdP bloquea a todos; para acceder, establezca `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (o
`system-admins`) en el entorno y reinicie BuggyWuggy.

**Autenticación de dos factores.** La autenticación de dos factores propia de BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
se aplica solo a los inicios de sesión con contraseña. Un inicio de sesión de sign-on único se considera confiable ya que proviene del IdP:
configure MFA allí (en Keycloak: *Autenticación → Acciones requeridas → Configurar OTP*, o
un flujo de OTP condicional; en Entra ID: Acceso condicional).

## Cerrar sesión {#logging-out}

Con `logout-at-provider: true` (el valor predeterminado), **Cerrar sesión** en BuggyWuggy finaliza la
sesión de BuggyWuggy y luego envía el navegador a la `end_session_endpoint` del IdP con
`id_token_hint`, `client_id` y `post_logout_redirect_uri=<BuggyWuggy>/login`. El IdP finaliza
su propia sesión (así que la próxima vez que aparezca **Iniciar sesión con …** se pedirá la contraseña nuevamente) y vuelve a
la página de inicio de sesión de BuggyWuggy. Registre esa URL como URI de redirección permitido después del cierre de sesión en el IdP;
de lo contrario, el IdP mostrará su propia página "cerrada de sesión".

Cuando el IdP no tiene `end_session_endpoint` en su documento de descubrimiento (Google, GitLab,
Forgejo), o con `logout-at-provider: false`, solo finaliza la sesión de BuggyWuggy; el usuario permanece
logueado en el IdP. El cierre de sesión en el canal de retroceso (el IdP finalizando sesiones de BuggyWuggy) no está
soportado.

Para la API REST: `POST /api/v1/auth/logout` responde `204` después de un inicio de sesión con contraseña y `200`
con `{"redirectUrl": "..."}` después de un inicio de sesión con sign-on único.

## Ejemplos por proveedor de identidad {#examples-per-identity-provider}

En todos los ejemplos, BuggyWuggy se ejecuta en `https://bugs.example.org`. Reemplace los nombres de host, ids y secretos.

### Keycloak {#keycloak}

En la consola de administración de Keycloak (versión 26):

1. Elija o cree el reino (aquí `example`).
2. **Clientes → Crear cliente**: escriba *OpenID Connect*, identificador del cliente `buggywuggy`, nombre
   `BuggyWuggy`. Siguiente: *Autenticación del cliente* **activado**, *Flujo estándar* activado, *Acceso directo
   a concesiones* desactivado. Siguiente:
   - *URI de redirección válidos*: `https://bugs.example.org/login/oauth2/code/keycloak`
   - *URI de redirección válidos después del cierre de sesión*: `https://bugs.example.org/login`
   - *Orígenes web*: `+`
3. Pestaña **Credenciales**: copie el *Secreto del cliente*.
4. Pestaña **Avanzado → Configuración avanzada**: *Clave de prueba para el intercambio de código de desafío* 
   `S256` (opcional, impone PKCE).
5. Grupos: **Ámbitos del cliente → buggywuggy-dedicated → Configurar un nuevo mapeador → Pertencia de grupo**:
   nombre `groups`, *Nombre de la reclamación del token* `groups`, *Ruta completa del grupo* **desactivado**, *Añadir
   al token de identidad*, *token de acceso* y *userinfo* activado.
6. Asegúrese de que los usuarios tengan una dirección de e-mail con *Correo electrónico verificado* activado (o permita que Keycloak verifique
   las direcciones: *Configuración del reino → Inicio de sesión → Verificar correo electrónico*).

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

(`${KEYCLOAK_SECRET}` se rellena desde la variable de entorno con ese nombre.)

El mismo cliente como una **importación de reino** (importación parcial mediante *Configuración del reino → Acción → Importación parcial*,
o `kc.sh import`), como se usa en las propias pruebas de BuggyWuggy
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

Con *Ruta completa del grupo* activado, la reclamación tiene `/parent/child` rutas; escriba `idp-group` de la misma manera.

### Microsoft Entra ID {#microsoft-entra-id}

En el centro de administración de Entra: **Registros de aplicaciones → Nueva inscripción**:

1. Nombre `BuggyWuggy`, *Cuentas en este directorio organizativo solo*, URI de redirección
   plataforma **Web**: `https://bugs.example.org/login/oauth2/code/entra`.
2. **Autenticación → Web → URIs de redirección**: agregue `https://bugs.example.org/login` también;
   Entra ID solo devuelve a un URI de redirección post-cierre de sesión que esté registrado como URI de redirección.
3. **Certificados y secretos → Nuevo secreto de cliente**: copie el *valor* (no el id). Tenga en cuenta su
   fecha de vencimiento: los inicios de sesión en BuggyWuggy fallan una vez que expire.
4. **Configuración del token → Añadir reclamo opcional → ID**: `email`, `preferred_username`.
   Para grupos: **Añadir reclamo de grupos → Grupos de seguridad**, reclamo de token de identidad *ID de grupo*.
5. Copie el *ID del directorio (inquilino)* y *ID de la aplicación (cliente)* de **Sinopsis**.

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

- Use el ID del inquilino en el emisor, no `common` o `organizations`: el emisor en los
  tokens debe ser igual a `issuer-uri`.
- Entra ID **no** envía `email_verified`, por lo tanto `link-users-by: email` se niega a vincular
  cuentas existentes. Use `username` (los nombres de usuario de BuggyWuggy son iguales al UPN) o `none`, o
  permita que los administradores creen las cuentas con nombres de usuario coincidentes.
- El reclamo de grupos contiene el **ID de objeto** del grupo, no los nombres. Los usuarios en más de 200 grupos
  no reciben ningún reclamo de grupos en absoluto (*sobrecarga de grupos*); asigne los grupos relevantes a la
  aplicación (*Aplicaciones empresariales → BuggyWuggy → Propiedades → Asignación requerida*,
  y *Configuración del token → Grupos asignados a la aplicación*) para mantenerse por debajo de ese límite.

### Authentik {#authentik}

En Authentik: **Aplicaciones → Proveedores → Crear → Proveedor OAuth2/OpenID**:

- *Tipo de cliente* Confidencial; *URI de redirección*: `https://bugs.example.org/login/oauth2/code/authentik`
  (estricto); clave de firma: el certificado predeterminado.
- *Configuraciones avanzadas del protocolo → Ámbitos*: `openid`, `email`, `profile` (el mapeo de ámbito predeterminado `profile` incluye la reclamación `groups` con los nombres de grupo).
- Luego **Aplicaciones → Crear** con slug `buggywuggy` y este proveedor.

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

El emisor termina con `/`. Authentik envía `email_verified: false` a menos que se configure de otro modo: para `link-users-by: email`, cree un mapeo de ámbito que devuelva
`"email_verified": True` para las direcciones que confíe, o use `username`.

### Google Workspace {#google-workspace}

En la consola de Google Cloud de la organización: **APIs & Services → Pantalla de consentimiento de OAuth**
con *Tipo de usuario* **Interno** (solo cuentas de la organización Workspace), luego
**Credenciales → Crear credenciales → ID del cliente OAuth**, tipo *Aplicación web*, URI de redirección autorizado
`https://bugs.example.org/login/oauth2/code/google`.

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

Google no envía grupos y no tiene punto final de cierre de sesión. **Importante:** con una pantalla de consentimiento *Externa*
cualquier cuenta de Google del mundo puede iniciar sesión; luego mantenga `create-users: false`, para que solo
las cuentas creadas por un administrador puedan acceder.

### GitLab {#gitlab}

En GitLab: **Área de administración → Aplicaciones → Nueva aplicación** (o bajo un grupo: *Configuración →
Aplicaciones*): URI de redirección `https://bugs.example.org/login/oauth2/code/gitlab`,
*Confidencial* activado, alcances `openid`, `profile`, `email`.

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

La reclamación `groups` de GitLab (desde el punto final userinfo) tiene rutas completas de grupo. GitLab no tiene
punto final de cierre de sesión para aplicaciones.

### Forgejo {#forgejo}

En Forgejo: **Administración del sitio → Integraciones → Aplicaciones** (o *Configuración →
Aplicaciones* de un usuario o organización): nombre `BuggyWuggy`, URI de redirección
`https://bugs.example.org/login/oauth2/code/forgejo`, *Cliente confidencial* activado.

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

El emisor es `ROOT_URL` de Forgejo, con el sufijo `/`. Con el alcance `groups`, la
reclamación `groups` contiene nombres de organización y entradas `organisation:team`. Forgejo no tiene
punto final de cierre de sesión.

## Proxy inverso y certificados {#reverse-proxy-and-certificates}

**Detrás de un proxy inverso** BuggyWuggy debe conocer su esquema público y nombre de host, ambos para
la URL de devolución de llamada que envía al IdP y la que verifica cuando el navegador regresa. Establezca, como
se describe en [HTTPS con un proxy inverso](installation.md#https-with-a-reverse-proxy):

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Sin `SERVER_FORWARD_HEADERS_STRATEGY=framework`, BuggyWuggy envía
`http://localhost:8080/login/oauth2/code/<id>` como devolución de llamada, lo cual el IdP rechaza (*redirect_uri* inválido).

**El certificado del IdP** debe ser confiable para Java. Un certificado de un CA público funciona tal cual.
Para un CA interno, agréguelo a un almacén de confianza y señale Java a él, por ejemplo en
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

BuggyWuggy se conecta directamente al IdP (descubrimiento, token, userinfo y puntos finales JWKS): el
IdP debe ser alcanzable desde el servidor, no solo desde los navegadores de los usuarios, y bajo el mismo
nombre de host que en `issuer-uri`.

**Reloj.** Los tokens ID se verifican para su caducidad; mantenga los relojes de BuggyWuggy y el IdP
sincronizados (NTP).

## Administración {#administration}

- **Administración → Usuarios → *usuario*** tiene una sección **Sign-on único** con los proveedores al
  que el
  usuario está vinculado, la dirección de correo electrónico que le dio el IdP, y la primera y última
  conexión. **Quitar vínculo**
  elimina el vínculo y cierra la sesión del usuario en todas partes; su próxima conexión con ese
  proveedor será una conexión inicial nuevamente (vinculada, creada o rechazada según la configuración
  del proveedor). Úselo cuando una cuenta esté vinculada a la persona equivocada, o el IdP haya sido
  reemplazado.
- **Deshabilitar** un usuario termina sus sesiones y bloquea también las conexiones de sign-on único.
- Los usuarios que se conectan solo a través de un IdP no tienen contraseña: el distintivo *Solo SSO*.
  *Establecer contraseña*
  les da una (útil para un administrador de sistemas con `password-login: system-admins`).
- El registro (`journalctl -u buggywuggy`) muestra cada conexión SSO, vínculo, creación de cuenta y cambio de grupo
  en el nivel INFO, y conexiones rechazadas o fallidas con su razón.

La tabla de base de datos es `user_identity` (ver [Modelo de dominio](../../domain-model.md)):

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Solución de problemas {#troubleshooting}

La página de inicio de sesión muestra un mensaje; el registro de BuggyWuggy tiene los detalles.

| Mensaje en la página de inicio de sesión | Causa y remedio |
|---|---|
| *El proveedor de identidad no puede ser alcanzado en este momento* | La descubrimiento en `<issuer-uri>/.well-known/openid-configuration` falló (URI incorrecto, DNS, firewall, certificado). El registro tiene la excepción. BuggyWuggy intenta de nuevo después de un minuto. |
| *Este proveedor de sign-on único no está configurado* | El id en la URL no está en la configuración (un marcador antiguo, o el id fue renombrado). |
| *Usted no tiene aún una cuenta de BuggyWuggy* | `create-users: false` y no se encontró una cuenta existente por `link-users-by`. Cree la cuenta (solo SSO) con la misma dirección de correo electrónico o nombre de usuario. |
| *Su dirección de correo electrónico no está verificada en el proveedor de identidad* | Una cuenta con esa dirección existe, pero el IdP envía `email_verified: false` o nada (Entra ID). Verifique la dirección en el IdP o use `link-users-by: username`. |
| *Su cuenta de BuggyWuggy ha sido desactivada* | Active la cuenta bajo Administración → Usuarios. |
| *Ya existe una cuenta con su nombre de usuario / dirección de correo electrónico* | `create-users: true` intentó crear una cuenta, pero el nombre o la dirección está tomada por una cuenta que no vinculó. Vincule por ese atributo, o cambie una de las cuentas. |
| *ya vinculado a otra identidad en este proveedor* | La cuenta está vinculada a otro `sub` del mismo proveedor (por ejemplo, la cuenta del IdP fue recreada). **Unlink** bajo Administración → Usuarios. |
| *Su nombre de usuario en el proveedor de identidad no puede ser usado* | El `username-claim` está faltando o no coincide con las reglas de nombre de usuario de BuggyWuggy. Elija otro reclamo (por ejemplo, `email`). |
| *El proveedor de identidad no dio una dirección de correo electrónico* | Añada el alcance `email`, y asegúrese de que el usuario tenga una dirección en el IdP. |
| *El inicio de sesión en el proveedor de identidad fue cancelado* | El usuario canceló, o rechazó el consentimiento. |
| *El inicio de sesión con sign-on único no funcionó* | Vea el registro: por ejemplo, `invalid_redirect_uri` / *mismatch de redirect_uri* (encabezados de proxy, vea arriba), `invalid_client` (clave de cliente incorrecta, o expiró), `invalid_id_token` (emisor difiere de `issuer-uri`, a menudo un faltante o un exceso de `/` final; o relojes desincronizados). |

Otros síntomas:

- **El IdP dice *URI de redirección inválida*** antes del formulario de inicio de sesión: la URL de devolución de llamada que envió BuggyWuggy
  no está registrada. Mire el parámetro `redirect_uri` en la barra de direcciones del navegador;
  `http://` o el host incorrecto significa que las configuraciones de proxy anteriores están faltando.
- **Después de cerrar sesión, el IdP muestra su propia página** en lugar de devolver: registre
  `https://bugs.example.org/login` como URI de redirección después del cierre de sesión.
- **Los grupos no están sincronizados:** decodifique el token de identificación o userinfo (nivel de registro
  `org.springframework.security=DEBUG`, temporalmente) y revise el nombre del reclamo y los valores exactos
  de grupo; revise que el grupo de BuggyWuggy exista.

## Pruebas {#testing}

Las pruebas de integración de BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) inician sesión
a través de un proveedor real de OIDC:

- por defecto **Keycloak** en un contenedor (Testcontainers, imagen
  `quay.io/keycloak/keycloak:26.8.1`) con el reino
  `server/src/test/resources/sso/keycloak-realm.json`;
- con `BUGGYWUGGY_TEST_OIDC=mock` un pequeño proveedor de OIDC dentro del entorno de prueba del JVM (flujo de código, PKCE,
  tokens ID RS256, usuario info, finalizar sesión), como en los ejecutores de CI.

Para probar el sign-on único manualmente con el mismo reino:

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

y configure el proveedor con `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. Los usuarios son `alice`, `bob`, `carol`
y `dave`, cada uno con la contraseña `<name>-password`; `alice` está en el grupo
`buggywuggy-admins`, y la dirección de correo electrónico de `carol` no está verificada.
