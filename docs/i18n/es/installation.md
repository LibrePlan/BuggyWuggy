<!-- source: installation.md d702e7814cd5b20346e5a5b3d25e477034523790 machine -->
# Guía de instalación de BuggyWuggy {#buggywuggy-installation-guide}

Esta guía explica cómo instalar, configurar, ejecutar, hacer copias de seguridad y actualizar un servidor de BuggyWuggy.

> **Estado:** BuggyWuggy está en fase temprana de desarrollo. Es adecuado para probar y para uso interno pequeño.
> Las versiones publicadas se encuentran en la
> [página de lanzamientos en GitHub](https://github.com/LibrePlan/BuggyWuggy/releases); también
> puede compilarlo desde el código fuente. La administración se realiza parcialmente a través de la API REST (ver
> [Administración](#administration)).

## Contenido {#contents}

1. [Visión general](#overview)
2. [Requisitos](#requirements)
3. [Preparando la base de datos](#preparing-the-database)
4. [Obteniendo BuggyWuggy](#getting-buggywuggy)
   - [Descargando una versión](#downloading-a-release)
   - [Compilando desde el código fuente](#building-from-source)
5. [Configuración](#configuration)
   - [Correo electrónico](#e-mail)
   - [Incidencias desde correo electrónico](#issues-from-e-mail)
   - [Autenticación de dos factores](#two-factor-login)
   - [Claves para secretos](#keys-for-secrets)
   - [Sign-on único](#single-sign-on)
6. [Ejecutando BuggyWuggy](#running-buggywuggy)
7. [Configuración inicial](#first-time-setup)
8. [Ejecutando como servicio (systemd)](#running-as-a-service-systemd)
9. [HTTPS con un proxy inverso](#https-with-a-reverse-proxy)
10. [Ejecutando en Kubernetes](#running-on-kubernetes)
11. [Administración](#administration)
    - [Idiomas](#languages)
    - [Importando desde otros seguimientos](#importing-from-other-trackers)
    - [Proyectos de ejemplo](#example-projects)
    - [Donación](#donation)
12. [Copia de seguridad y restauración](#backup-and-restore)
13. [Actualización](#upgrading)
    - [Implementación automática en un servidor de prueba](#automatic-deployment-to-a-test-server)
14. [Monitoreo](#monitoring)
15. [Solución de problemas](#troubleshooting)

## Visión general {#overview}

BuggyWuggy es una sola aplicación Java (un solo `.jar` archivo) que contiene tanto el servidor como
la interfaz web. Almacena sus datos en PostgreSQL, y los archivos adjuntos a las incidencias en un directorio de datos en el disco. No necesita otros servicios: ningún motor de búsqueda, ninguna cola de mensajes ni caché.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- El esquema de la base de datos se crea y actualiza automáticamente cuando la aplicación inicia.
- La búsqueda utiliza la búsqueda de texto completo integrada en PostgreSQL. No hay un índice separado que necesite
  reconstruirse.
- Las sesiones de inicio de sesión se almacenan en PostgreSQL. Un reinicio no cierra la sesión de los usuarios, y varias
  instancias pueden compartir una sola base de datos.

## Requisitos {#requirements}

| Componente | Versión | Notas |
|---|---|---|
| Java | 25 | Solo se necesita un entorno de ejecución de Java para *ejecutar* BuggyWuggy; para compilar también se necesita el JDK. |
| PostgreSQL | 16 o más reciente | La extensión `pg_trgm` debe estar disponible (es parte de los paquetes estándar de PostgreSQL). |
| Sistema operativo | Cualquiera que ejecute Java 25 | Estas instrucciones utilizan Linux. |
| Memoria | 1 GB de RAM para la aplicación | Más para instalaciones grandes. |

Para **compilar** desde la fuente también se necesita Git y acceso a internet. Maven y Node.js no necesitan estar instalados: el envoltorio de Maven incluido (`./mvnw`) descarga Maven, y la compilación descarga su propia copia de Node.js para la interfaz web.

## Preparación de la base de datos {#preparing-the-database}

Cree un usuario de base de datos y una base de datos propiedad de ese usuario. Elija su propia contraseña:

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

BuggyWuggy crea todas las tablas por sí mismo en el primer inicio. También habilita la extensión `pg_trgm`.
Si el usuario de la base de datos no está permitido para crear extensiones, habilítela una vez como superusuario:

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Probarlo con Docker {#trying-it-out-with-docker}

Para una prueba rápida puede iniciar PostgreSQL con Docker. El repositorio contiene un
`compose.yaml` que inicia PostgreSQL 16 con usuario, contraseña y base de datos todas establecidas a
`buggywuggy`:

```sh
docker compose up -d
```

No utilice estas credenciales predeterminadas en producción.

## Obteniendo BuggyWuggy {#getting-buggywuggy}

BuggyWuggy es un solo archivo, `buggywuggy.jar`. Descárguelo desde una versión de lanzamiento, o constrúyalo usted mismo.

### Descargando una versión {#downloading-a-release}

Cada versión se publica en la
[página de versiones en GitHub](https://github.com/LibrePlan/BuggyWuggy/releases). Una versión tiene:

| Archivo | Contenido |
|---|---|
| `buggywuggy-<version>.jar` | BuggyWuggy en sí misma: servidor e interfaz web. |
| `buggywuggy-<version>.jar.sha256` | La suma de verificación SHA-256 del jar. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | Los SBOMs (CycloneDX): las bibliotecas en el servidor e interfaz web. |

Descargue el jar y su suma de verificación, verifique el jar y instálelo bajo su nombre habitual:

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Cada versión se construye y prueba desde su etiqueta de versión (`v<version>`) en el repositorio, por lo tanto, su
código fuente es esa etiqueta.

### Compilación desde la fuente {#building-from-source}

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

El resultado es un solo archivo: `server/target/buggywuggy.jar`. Cópielo al servidor, por ejemplo a `/opt/buggywuggy/buggywuggy.jar`.

Ejecutar las pruebas (`./mvnw package` sin `-DskipTests`) también necesita Docker, ya que las pruebas
inician su propio contenedor PostgreSQL. Consulte el README para ejecutar pruebas sin Docker.

## Configuración {#configuration}

BuggyWuggy se configura con variables de entorno o un [archivo de configuración](#configuration-file):

| Variable | Valor por defecto | Descripción |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | URL JDBC de la base de datos. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Usuario de la base de datos. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Contraseña de la base de datos. **Siempre establezca esto en producción.** |
| `BUGGYWUGGY_PORT` | `8080` | Puerto HTTP en el que la aplicación escucha. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Cuánto tiempo permanece válido un inicio de sesión inactivo, por ejemplo `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Establezca esto en `true` cuando los usuarios accedan a BuggyWuggy a través de HTTPS (recomendado). Entonces, la cookie de sesión solo se enviará a través de HTTPS. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(aleatorio, escrito en el registro)* | Token fijo para la primera configuración. Útil para instalaciones automatizadas. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relativo al directorio de trabajo) | Directorio para archivos adjuntos y, a menos que se indique lo contrario, las [claves para secretos](#keys-for-secrets). Se crea si es necesario y debe ser escribible por BuggyWuggy. Use una ruta absoluta en producción, por ejemplo `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Tamaño máximo de un archivo que se puede adjuntar, por ejemplo `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Tamaño máximo total de los archivos en una subida. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Dónde los usuarios obtienen el código fuente, mostrado bajo Ayuda → Acerca de. La AGPL requiere ofrecer el código de la versión que ejecuta: apunte a su propio repositorio si modificó BuggyWuggy. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Con sign-on único: quién puede iniciar sesión con una contraseña (`all`, `system-admins`, `none`); vea [Sign-on único](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: cada usuario inicia sesión con un código de una aplicación autenticadora además de la contraseña; vea [Autenticación de dos factores](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | El nombre que muestran las aplicaciones autenticadoras con el código, por ejemplo `BuggyWuggy ACME` cuando los usuarios tienen varias instalaciones. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY` | *(los archivos en `<data directory>/secrets/`)* | Las claves para secretos en la base de datos, en Base64; vea [Claves para secretos](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Cree una clave faltante para secretos cuando no se pierda nada (una nueva instalación). Establezca esto en `false` donde el disco no se mantiene, por ejemplo en [Kubernetes](#running-on-kubernetes); BuggyWuggy entonces no inicia sin las claves. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Escriba una [plantilla de archivo de configuración](#configuration-file) en el primer inicio si no hay ninguna. Establezca esto en `false` en contenedores. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Descargue el cómic xkcd del texto de donación en la página de inicio una vez desde imgs.xkcd.com (vea [Donación](#donation)). `false`: BuggyWuggy nunca contacta a xkcd.com, y la página de inicio muestra solo la atribución del cómic. |

**Valores de archivos (`_FILE`).** Cada variable `BUGGYWUGGY_…` también puede darse como el mismo nombre con `_FILE`: la ruta de un archivo que contiene el valor, como un secreto montado de Kubernetes o
Docker. Por ejemplo `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Se ignora una línea de salto al final del archivo. Esto mantiene las contraseñas fuera del entorno del proceso y fuera de `docker inspect`. Cuando ambos `BUGGYWUGGY_X` y `BUGGYWUGGY_X_FILE` se establecen,
`BUGGYWUGGY_X` se usa y el registro advierte; un `_FILE` que no se puede leer detiene a BuggyWuggy en
el inicio. (También funciona la propia `spring.config.import=configtree:/run/secrets/` de Spring Boot.)

Dado que BuggyWuggy es una aplicación Spring Boot, cualquier configuración estándar de Spring Boot también puede darse como variable de entorno. Una que es útil detrás de un proxy inverso:

| Variable | Valor recomendado | Descripción |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Confíe en los encabezados `X-Forwarded-*` de su proxy inverso, para que la aplicación conozca el esquema original (HTTPS) y el host. Solo establezca esto cuando BuggyWuggy **solo** se pueda alcanzar a través del proxy. |

La protección de inicio de sesión está integrada: después de 5 intentos fallidos de inicio de sesión para el mismo nombre de usuario desde la misma dirección, los intentos posteriores se rechazan durante 15 minutos, y lo mismo ocurre con todos los inicios de sesión desde una dirección con 50 intentos fallidos para cualquier nombre de usuario (configuración `buggywuggy.security.login-throttle.*`).
Detrás de un proxy inverso, esto depende del proxy de pasar la dirección real del cliente; vea
[HTTPS con un proxy inverso](#https-with-a-reverse-proxy).

### Archivo de configuración {#configuration-file}

En lugar de variables de entorno, puede usar un archivo de configuración en YAML. Cada configuración tiene
un nombre en el archivo. BuggyWuggy lee el archivo desde uno de estos lugares:

- una ubicación que usted da con `--spring.config.additional-location=file:<path>` o la
  variable de entorno `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, por ejemplo
  `/etc/buggywuggy/application.yml`;
- de lo contrario `config/application.yml` o `application.yml` en el directorio de trabajo (el
  directorio desde el que se inicia BuggyWuggy).

**Plantilla.** Cuando BuggyWuggy inicia y no encuentra un archivo de configuración, escribe uno con cada
configuración, su valor predeterminado y una explicación, todo comentado. Va a la ubicación
dada con `--spring.config.additional-location` si hay una (prefije la ubicación con
`optional:`, como en `optional:file:/etc/buggywuggy/application.yml`, para que BuggyWuggy pueda iniciar
mientras el archivo aún no existe), de lo contrario a `config/application.yml` en el directorio de trabajo.
El registro nombra el archivo. Es legible solo para su propietario y grupo, y un archivo existente nunca se sobrescribe. Cuando BuggyWuggy no puede escribir allí, por ejemplo bajo
systemd (ver a continuación), el registro lo indica y BuggyWuggy inicia normalmente. Siempre puede imprimir la
plantilla usted mismo, sin iniciar BuggyWuggy:

```sh
java -jar buggywuggy.jar config-template > application.yml
```

Para cambiar una configuración, quite el `#` que está delante de ella y delante de las claves a las que pertenece,
mantenga la indentación, y reinicie BuggyWuggy. Las líneas que comienzan con `##` son explicaciones. Establezca
`BUGGYWUGGY_CONFIG_GENERATE=false` para evitar que BuggyWuggy escriba la plantilla.

**¿Cuál archivo se usa.** **Administración → E-mail** muestra el archivo de configuración que BuggyWuggy
realmente leyó, bajo *Archivo de configuración*.

**Archivo o variable de entorno.** Establezca cada configuración en un lugar: en el archivo o como
una variable de entorno, no ambos. Cuando una configuración está en ambos lugares, cuál se usa varía
por configuración.

Ejemplo:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/buggywuggy
    username: buggywuggy
    password: choose-a-strong-password
buggywuggy:
  data-dir: /var/lib/buggywuggy
  base-url: https://bugs.example.org
  mail:
    host: smtp.example.org
    port: 587
    username: bugs@example.org
    password: the-mail-password
    security: starttls
    from: "BuggyWuggy <bugs@example.org>"
```

El archivo contiene contraseñas: hágalo legible solo para root y el grupo `buggywuggy`
(`chmod 640`, `chown root:buggywuggy`).

**Urgencia de TaskWarrior.** Los coeficientes del cálculo de urgencia se establecen bajo
`buggywuggy.taskwarrior.urgency`; vea [Urgencia de TaskWarrior](taskwarrior.md#configuration).

### E-mail {#e-mail}

BuggyWuggy envía notificaciones por e-mail sobre incidencias (ver la
[Guía del usuario](user-guide.md#e-mail-notifications)). Sin `buggywuggy.mail.host`, no se
envía correo. Las configuraciones, en el archivo de configuración o como variables de entorno:

| Configuración | Variable de entorno | Valor predeterminado | Descripción |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | La dirección a la que los usuarios abren BuggyWuggy. Los enlaces en los correos apuntan aquí. **Establezca esto cuando use correo.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(vacio: no correo)* | Servidor SMTP. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | Puerto SMTP: generalmente 587 con `starttls`, 465 con `ssl`, 25 para un relay local. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (requerido, no opcional), `ssl` o `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(vacio: no inicio de sesión)* | Inicio de sesión SMTP. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | Contraseña SMTP. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Remitente de los correos. Muchos servidores de correo solo aceptan sus propias direcciones aquí. |
| `buggywuggy.mail.quiet-period` | | `60s` | Los cambios realizados por una sola persona en una sola incidencia se combinan en un solo correo una vez que no ha ocurrido nada durante este tiempo… |
| `buggywuggy.mail.max-delay` | | `5m` | …pero un correo nunca se retrasa más de este tiempo. |
| `buggywuggy.mail.max-attempts` | | `8` | Intentos de enviar un correo antes de que se considere como fallido. El tiempo de espera se duplica después de cada intento (1, 2, 4 … minutos, máximo una hora). |
| `buggywuggy.mail.retention` | | `30d` | Los correos enviados y fallidos se conservan durante este tiempo, luego se eliminan. |
| `buggywuggy.mail.timeout` | | `30s` | Tiempo de espera para conectar y comunicarse con el servidor de correo. |
| `buggywuggy.mail.poll-interval` | | `10s` | Cómo seguido se procesan las notificaciones de espera y correos. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | Cuando se eliminan los correos antiguos (cron: segundo, minuto, hora, día, mes, día de la semana). |

Los correos se almacenan primero en la base de datos y luego se envían mediante un trabajo en segundo plano, por lo tanto, un servidor de correo que esté caído no ralentiza a BuggyWuggy, y no se pierde ningún correo al reiniciar. Varios
instancias de BuggyWuggy pueden compartir una sola base de datos; cada correo se envía una sola vez.

Después de cambiar la configuración, reinicie BuggyWuggy y use **Enviar correo de prueba** en la
**Administración → E-mail** página.

### Incidencias desde e-mail {#issues-from-e-mail}

BuggyWuggy puede leer carpetas de correo mediante IMAP y crear una **incidencia no asignada** para cada correo, en el
proyecto de esa carpeta de correo. Pueden haber varias carpetas de correo, cada una para un proyecto (por ejemplo
`support@` en SUP y `feedback@` en FEEDBACK); se revisan una tras otra, y una
carpeta de correo que no se puede alcanzar no retrasa las demás. Se establecen solo en el archivo de configuración;
**Administración → E-mail** las muestra, con la última revisión, errores y los últimos 50
correos que se han procesado.

```yaml
buggywuggy:
  inbound-mail:
    poll-interval: 2m
    mailboxes:
      - name: support
        host: imap.example.org
        username: support@example.org
        password: the-imap-password
        project: SUP
      - name: feedback
        host: imap.example.org
        username: feedback@example.org
        password: the-other-password
        project: FEEDBACK
        accept: donor-proof
```

| Configuración (por carpeta de correo) | Valor por defecto | Descripción |
|---|---|---|
| `name` | | Un nombre propio, para el registro y la vista general. Debe ser único. |
| `host`, `port` | `993` | Servidor IMAP. |
| `security` | `ssl` | `ssl` (puerto 993), `starttls` (puerto 143, obligatorio) o `none`. |
| `username`, `password` | | Inicio de sesión IMAP. |
| `folder` | `INBOX` | La carpeta que se lee. |
| `processed-folder` | `Processed` | A donde se mueve el correo procesado. Se crea si no existe. |
| `spam-folder` | `Spam` | A donde se mueve el correo rechazado. Se crea si no existe. |
| `project` | | La clave del proyecto al que van las incidencias. |
| `issue-type` | `Task` | El tipo de incidencia de nuevas incidencias. |
| `accept` | `anyone` | `anyone`, o `donor-proof`: solo correo con una prueba válida del donante, como **Ayuda → Enviar comentarios** lo envía; otro correo es spam. |
| `address` | el nombre de usuario, si es una dirección de e-mail | A donde van las respuestas: el Reply-To de comentarios externos. |
| `max-attachment-size` | `10MB` | Los archivos más grandes se omiten (la descripción indica cuáles). |
| `timeout` | `30s` | Tiempo de espera para el servidor IMAP. |

`buggywuggy.inbound-mail.poll-interval` (por defecto `2m`) establece con qué frecuencia se revisan las carpetas de correo.
Varias instancias de BuggyWuggy que comparten una base de datos nunca crean dos incidencias de un mismo correo, pero solo
una de ellas lee las carpetas de correo.

**¿Qué le ocurre a un correo.** El asunto se convierte en el resumen, y el **todo el texto** la
descripción, para que nada se pierda: el texto plano se mantiene como estaba escrito (los caracteres de Markdown
se escapan), un correo solo en HTML se convierte en texto, y debajo se indica quién lo envió y cuándo.
Los archivos se convierten en adjuntos. El remitente se convierte en el informante: una cuenta existente con esa dirección de e-mail
o, de lo contrario, un marcador inactivo con el nombre de la dirección, para que vea quién fue.
Los correos del formulario de retroalimentación obtienen el tipo de incidencia de la retroalimentación (*Bug* o *Feature*) y la etiqueta
`feedback`. El correo **nunca se elimina**: después de procesarlo se mueve a la carpeta procesada.

**Correo que no es una incidencia.** Correo automático (respuestas fuera de la oficina, listas de correo, correo con
`Auto-Submitted`) y correo desde la propia dirección de la carpeta de correo se ignoran, para que BuggyWuggy no
inicie un bucle de correo. Con `accept: donor-proof`, el correo sin una prueba válida del donante y no expirada es
spam: se mueve a la carpeta de spam y se registra como `spam from … removed`. Cada correo se procesa
una vez (por su Message-ID), incluso si moverlo falló; un correo que no se puede procesar permanece en la
carpeta y se vuelve a intentar en la próxima revisión.

**Responder por e-mail.** En una incidencia que llegó por correo, un comentario es **interno** por defecto:
solo las personas en BuggyWuggy lo ven. Elija **Respuesta a …** encima del campo de comentario para hacerlo
**externo**: también se le enviará al remitente, como respuesta al correo original, con el
`address` de la carpeta de correo como Reply-To. Los comentarios externos se marcan *Enviado por e-mail*; editar uno
más tarde no lo envía de nuevo. Enviar requiere el servidor de correo de la sección anterior.

**Respuestas.** Cuando el remitente responde, la respuesta se convierte en un comentario en la misma incidencia, mostrado
indentado justo debajo del comentario externo que responde (marcado *Respuesta por e-mail*). Una respuesta se reconoce por el Message-ID del correo que responde (In-Reply-To / References), o por la
clave de la incidencia en el asunto (`[SUP-12]`), y solo cuando viene del remitente de la incidencia; el correo de
cualquier otra persona se convierte en una nueva incidencia. Las respuestas no necesitan prueba del donante: responden a un correo nuestro. El
texto citado en la respuesta (desde "En … escribió:" o algo similar, o `>` líneas al final) se mantiene aparte,
bajo **Mostrar texto citado**. Los archivos se convierten en adjuntos de la incidencia. **Una respuesta a una incidencia cerrada la reabre.**

**Nueva incidencia desde una respuesta.** Cuando una respuesta plantea algo nuevo, **Nueva incidencia desde esta
respuesta** en el menú del comentario crea una incidencia propia, con un resumen, proyecto, tipo y
descripción para rellenar. El remitente se convierte en su informante y su contacto por e-mail, obtiene los archivos de la respuesta, y las dos incidencias se vinculan (*dividido a* / *dividido desde*). Como una **copia**, la respuesta permanece, marcada *Dividida en …*; **movida**, la respuesta y sus archivos dejan la incidencia original, que toma el permiso para eliminar todos los comentarios.

Todo esto se registra bajo `org.buggywuggy.inbound-mail`:

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Autenticación de dos factores {#two-factor-login}

Con `BUGGYWUGGY_TWO_FACTOR=true` (o `buggywuggy.security.two-factor.enabled: true` en el
archivo de configuración) cada usuario inicia sesión con un segundo factor: después de la contraseña, un código de 6 dígitos
de una aplicación autenticadora en su teléfono (TOTP, RFC 6238), como Aegis, FreeOTP, Google
Authenticator o Microsoft Authenticator. Se aplica a todos los usuarios, incluidos los administradores.

- **Configurarlo.** Un usuario que aún no tiene un segundo factor pasa por un asistente justo después de la
  contraseña en la próxima sesión: escanee el código QR con la aplicación, ingrese el código que muestra la aplicación para
  verificar que funcione, y guarde los 10 **códigos de recuperación**. Cada código de recuperación inicia sesión una vez
  en lugar de un código de la aplicación, cuando el teléfono no esté disponible. Solo se muestran en ese momento; BuggyWuggy guarda solo sus hashes.
- **Activarlo** finaliza cada inicio de sesión realizado sin un segundo factor: los usuarios inician sesión nuevamente y
  pasan por el asistente. Desactivarlo nuevamente conserva los segundos factores de los usuarios; se usan
  nuevamente cuando se vuelve a activar.
- **Teléfono perdido.** Un administrador abre al usuario bajo **Administración → Usuarios** y
  hace clic en **Reiniciar autenticación de dos factores**. Esto elimina el secreto y los códigos de recuperación y cierra
  la sesión del usuario en todas partes; el próximo inicio de sesión reinicia el asistente. Solo los administradores del sistema
  pueden reiniciarla para un administrador del sistema. Cuando el último administrador del sistema
  ha perdido tanto el teléfono como los códigos de recuperación, elimine el segundo factor en la base de datos:
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (y lo mismo para `user_recovery_code`).
- **Reloj.** Los códigos dependen del tiempo: mantenga el reloj del servidor sincronizado (NTP, por ejemplo
  `timedatectl set-ntp true`). Se aceptan también códigos de 30 segundos antes o después; cada
  código solo funciona una vez.
- **Códigos incorrectos** cuentan como intentos fallidos de inicio de sesión (ver la protección de inicio de sesión anterior): después de 5, el usuario
  debe esperar 15 minutos y comenzar nuevamente con la contraseña. Un inicio de sesión espera como máximo 5 minutos
  para el código.
- **La clave.** Los secretos se almacenan encriptados en la base de datos (AES-256-GCM), con la
  clave de autenticación de dos factores; consulte [Claves para secretos](#keys-for-secrets). Hágalo una copia de seguridad; sin ella, cada usuario
  debe configurar nuevamente la autenticación de dos factores, después de que un administrador restablezca la suya.
- **Scripts y la API REST** inician sesión como la interfaz web (`POST /api/v1/auth/login`, luego
  `POST /api/v1/auth/two-factor` con `{"code": "123456"}`), por lo tanto, con la autenticación de dos factores activada,
  los scripts no atendidos no pueden iniciar sesión.
- **Inicio de sesión único** no solicita este segundo factor; impóngase MFA en el proveedor de identidad en su lugar.

### Claves para secretos {#keys-for-secrets}

Algunos secretos se almacenan encriptados en la base de datos (AES-256-GCM), de manera que una copia de la base de datos,
como una copia de seguridad, no los revela. Cada tipo tiene su propia clave de 32 bytes aleatorios:

| Clave | Encripta | Variable | Archivo en `<data directory>/secrets/` |
|---|---|---|---|
| Autenticación de dos factores | Los secretos de [autenticación de dos factores](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | Los secretos que firman las llamadas de [webhook](#webhooks) | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| Servidor de IA | La clave de API del servidor de IA | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |

BuggyWuggy toma cada clave de la primera de estas ubicaciones que la tiene:

1. la variable, con la clave en Base64 (44 caracteres);
2. la variable con `_FILE`, por ejemplo `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: la ruta de un archivo con
   la clave, ya sea los 32 bytes mismos o texto en Base64;
3. el archivo en `<data directory>/secrets/`.

Un valor que se establece pero que no es utilizable (no Base64, no 32 bytes, un archivo no legible) detiene
a BuggyWuggy al iniciar; nunca recurre a la siguiente ubicación. **Administración → Copia de seguridad**
muestra de dónde proviene cada clave, nunca la clave en sí misma.

**Una instalación nueva** obtiene sus claves en `<data directory>/secrets/` en el primer inicio,
legibles solo para el usuario BuggyWuggy. Con `BUGGYWUGGY_SECRETS_GENERATE=false` no lo hace:
entonces las claves deben proporcionarse, y BuggyWuggy no inicia sin ellas.

**Una clave perdida o cambiada detiene a BuggyWuggy.** BuggyWuggy registra una huella digital (SHA-256) de
cada clave en la base de datos. Cuando una clave está posteriormente perdida o diferente, o cuando la base de datos contiene
secretos pero la clave que los encriptó está ausente, BuggyWuggy no inicia, y el registro indica
cuál clave y dónde buscó. Nunca genera una nueva clave en ese caso: los secretos encriptados
con la antigua se perderían. Devuelva la clave original (de una copia de seguridad del directorio `secrets`
o del Kubernetes Secret). Solo cuando esté verdaderamente perdida: elimine los secretos que encriptó y la huella digital registrada, y vuelva a comenzar, por ejemplo, para la clave de autenticación de dos factores:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(para la clave de webhook: `update webhook set active = false, secret_encrypted = ''::bytea;` y
asigne a cada webhook un nuevo secreto; para la clave del servidor de IA: `delete from application_setting where
key = 'ai-server.api-key';` y vuelva a introducir la clave de API).

**Generar las claves** sin iniciar BuggyWuggy, por ejemplo, para Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

La primera escribe `two-factor.key`, `webhook.key` y `ai-server.key` en `bw-secrets/`
(nunca sobrescribiendo un archivo); la segunda imprime `BUGGYWUGGY_TWO_FACTOR_KEY=…` líneas en su lugar.

**Mover una instalación** a otro lugar, como Kubernetes, sin perder las autenticaciones de dos factores,
los secretos de webhook y la clave de API del servidor de IA: en el servidor antiguo, como usuario BuggyWuggy
y con su entorno, imprima las claves que usa ahora:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Mantenga las claves aparte de las copias de seguridad de la base de datos, legibles solo para quienes gestionan
BuggyWuggy.

### Sign-on único {#single-sign-on}

BuggyWuggy puede permitir que los usuarios iniquen a través de un proveedor de identidad OpenID Connect, como
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab o Forgejo, opcionalmente
creando cuentas y sincronizando grupos. Se configura en el archivo de configuración; vea
[docs/single-sign-on.md](single-sign-on.md) para todos los ajustes, ejemplos por proveedor y
solución de problemas.

## Ejecutando BuggyWuggy {#running-buggywuggy}

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

Al iniciar por primera vez se crea el esquema de la base de datos, y se escribe una [plantilla de archivo de configuración](#configuration-file)
en `config/application.yml` en el directorio de trabajo. Cuando el registro muestra
`Started BuggyWuggyApplication`, abra `http://<server>:8080` en un navegador.

## Configuración inicial {#first-time-setup}

Una instalación nueva no tiene usuarios. El primer administrador se crea con un **token de configuración** de uso único, para que nadie más pueda reclamar la instalación antes que usted.

1. Encuentre el token en el registro de la aplicación:

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   Si estableció `BUGGYWUGGY_SETUP_TOKEN`, use ese valor en su lugar.

2. Abra BuggyWuggy en el navegador. Muestra la página **Bienvenidos a BuggyWuggy**.
3. Ingrese el token de configuración, un nombre de usuario, su nombre completo, una dirección de correo electrónico y una contraseña de al menos 12 caracteres.
4. Deje activado **Añadir proyectos de ejemplo** para obtener tres pequeños proyectos de ejemplo (`EX`, `TEST` y `PROC`) en el idioma de la página: un correo electrónico de un cliente, pruebas y procesos, con fechas de los últimos dos semanas, con personas de ejemplo que no pueden iniciar sesión. No se envía ningún correo electrónico para ellos. Puede eliminarlos o agregarlos más tarde, bajo **Administración → Importación → Proyectos de ejemplo**.
5. Elija **Crear administrador** e inicie sesión con la nueva cuenta.

Esta primera cuenta es un *administrador de sistemas* y miembro de los grupos `administrators` y `users`. Después de la configuración, el token ya no puede usarse.

## Ejecutar como servicio (systemd) {#running-as-a-service-systemd}

Hay plantillas para el servicio y sus ajustes, con instrucciones en la parte superior:

- la unidad: [docs/systemd/buggywuggy.service](../../systemd/buggywuggy.service), instalada como
  `/etc/systemd/system/buggywuggy.service`;
- los ajustes: [docs/systemd/buggywuggy.env](../../systemd/buggywuggy.env), instalada como
  `/etc/buggywuggy/buggywuggy.env` (solo legible para root: contiene la contraseña de la base de
  datos).

Instálelas como root, desde el directorio con el jar y ambas plantillas:

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Edite `/etc/buggywuggy/buggywuggy.env`: al menos la contraseña de la base de datos y
`BUGGYWUGGY_BASE_URL`. Sin un proxy inverso, establezca `BUGGYWUGGY_SECURE_COOKIES=false` y
elimine `SERVER_FORWARD_HEADERS_STRATEGY`. Para los ajustes de correo, también cree el
[archivo de configuración](#configuration-file) en el mismo directorio, con todos los ajustes comentados
fuera:

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

El servicio no puede crearlo en su primer inicio: todo el sistema de archivos es de solo lectura para
él, excepto el directorio de datos `/var/lib/buggywuggy`. La plantilla también mantiene a BuggyWuggy alejado
de los directorios de inicio, dispositivos y ajustes del kernel (`systemd-analyze security buggywuggy`
lo califica 3.0, "OK").

Inícielo y siga el registro (también es donde aparece el token de configuración):

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

Si coloca el jar o los datos en otro lugar, cambie los caminos en ambos archivos. `-Xmx1g` en
`ExecStart` es la cantidad máxima de memoria que Java puede usar para BuggyWuggy en sí mismo.

## HTTPS con un proxy inverso {#https-with-a-reverse-proxy}

Ejecute BuggyWuggy detrás de un proxy inverso que maneje TLS, y déjelo escuchar solo en localhost o
una red interna. Hay plantillas listas para usar, con instrucciones en la parte superior:

- nginx: [docs/reverse-proxy/nginx.conf](../../reverse-proxy/nginx.conf)
- Apache httpd 2.4: [docs/reverse-proxy/apache.conf](../../reverse-proxy/apache.conf)

Reemplace `bugs.example.org`, las rutas del certificado y el puerto de BuggyWuggy (`8080`). Ambos
plantillas redirigen HTTP a HTTPS (excepto para Let's Encrypt's `/.well-known/acme-challenge/`),
pasan el host original y el esquema en los encabezados `X-Forwarded-*`, permiten subidas hasta el valor
por defecto de `BUGGYWUGGY_MAX_UPLOAD_SIZE` de 200 MB (cambie ambos juntos) y esperan hasta 5 minutos para
adjuntos grandes. Strict-Transport-Security está en las plantillas pero comentado: habilítelo
una vez que HTTPS funcione.

Luego establezca en `/etc/buggywuggy/buggywuggy.env`:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Solo establezca `SERVER_FORWARD_HEADERS_STRATEGY=framework` cuando BuggyWuggy **solo** pueda ser alcanzado
a través del proxy: hace que BuggyWuggy confíe en los encabezados `X-Forwarded-*`, y `Forwarded`.

**El proxy debe establecer estos encabezados por sí mismo.** BuggyWuggy toma la dirección del cliente desde el
primer valor de `X-Forwarded-For`, y lo usa para limitar los intentos fallidos de inicio de sesión. Un proxy que solo agrega a
un encabezado la dirección que el cliente envió (nginx `$proxy_add_x_forwarded_for`, el valor por defecto de Apache) permite que un cliente
elija su propia dirección, y así intente contraseñas sin límite. Ambas plantillas por lo tanto reemplazan
`X-Forwarded-For` y eliminan `Forwarded`, `X-Forwarded-Prefix` y `X-Forwarded-Ssl` enviados por
los clientes. Si escribió su propia configuración de proxy, o usó las plantillas de BuggyWuggy 2.0.14
o más antiguo, verifique que haga lo mismo.

BuggyWuggy debe ser servido en la raíz de un nombre de host (`https://bugs.example.org/`). Servirlo
bajo un subcamino como `https://example.org/bugs/` aún no está soportado.

## Ejecutar en Kubernetes {#running-on-kubernetes}

BuggyWuggy se ejecuta en un contenedor, igual que cualquier servicio Java. En Kubernetes, y en otras plataformas donde el disco de un contenedor se pierde al reiniciar, tenga en cuenta dónde se almacena su estado:

| Qué | Dónde en Kubernetes |
|---|---|
| La base de datos | Una PostgreSQL fuera del pod (una base de datos gestionada o un operador), vea [Requisitos](#requirements). |
| Configuraciones | Variables de entorno de un ConfigMap; contraseñas de un Secret con [`_FILE`](#configuration). |
| [Claves para secretos](#keys-for-secrets) | Un Secret, creado una vez con `secrets generate`. **No** creado por BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Adjuntos, copias de seguridad subidas para restaurar | El directorio de datos, en un PersistentVolumeClaim. |
| Archivos temporales | `/tmp`, un `emptyDir`. |

El repositorio tiene un ejemplo: [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml)
(ConfigMap, PersistentVolumeClaim, Deployment, Service y Ingress), y
[`docs/kubernetes/Dockerfile`](../../kubernetes/Dockerfile) para la imagen.

**1. La imagen.** No hay una imagen publicada aún. Construya una desde una versión: coloque
`buggywuggy.jar` junto a `Dockerfile` y ejecute

```sh
docker build -t registry.example.org/buggywuggy:3.2.3 .
docker push registry.example.org/buggywuggy:3.2.3
```

La imagen se ejecuta como un usuario no privilegiado (uid 10001) con el directorio de datos
`/var/lib/buggywuggy`, y no escribe ninguna plantilla de configuración.

**2. La base de datos.** Cree la base de datos y su usuario como en
[Preparar la base de datos](#preparing-the-database), incluyendo la extensión `pg_trgm`, y coloque
la contraseña en un Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. Las claves.** Genere las claves una vez, conserve una copia en un lugar seguro, y colóquelas en un Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Mover una instalación existente: use `secrets export --out bw-secrets/` en el antiguo servidor
en su lugar (vea [Claves para secretos](#keys-for-secrets)), y mueva los datos con una
[copia de seguridad y restauración desde la interfaz web](#from-the-web-interface).

**4. Aplicar** el ejemplo después de cambiar la imagen, el nombre de host (`bugs.example.org`), la
dirección de la base de datos y el tamaño del volumen:

```sh
kubectl apply -f buggywuggy.yaml
kubectl logs deployment/buggywuggy -f
```

El pod obtiene las claves y la contraseña de la base de datos como archivos (`BUGGYWUGGY_…_FILE`), por lo tanto
no están en su entorno. La prueba de inicio proporciona el token de configuración para la [configuración inicial](#first-time-setup);
o establezca `BUGGYWUGGY_SETUP_TOKEN` (desde un Secret) para una instalación automatizada.

**Detrás del Ingress.** El ejemplo establece `SERVER_FORWARD_HEADERS_STRATEGY=framework` y
`BUGGYWUGGY_SECURE_COOKIES=true`; el Ingress termina HTTPS. Solo hágalo cuando BuggyWuggy
pueda alcanzarse a través del Ingress solo, y verifique que el controlador de Ingress reemplace
`X-Forwarded-For` en lugar de agregar a lo que el cliente envió (ingress-nginx lo hace así a menos que
`use-forwarded-headers` esté encendido); vea [HTTPS con un proxy inverso](#https-with-a-reverse-proxy).
`proxy-body-size` permite grandes copias de seguridad para una restauración.

**Una réplica.** Ejecute un pod, con la estrategia `Recreate`: el volumen es `ReadWriteOnce`, y
una restauración (su subida y su progreso) se maneja por el pod que la recibió. Sesiones,
correos y trabajos programados están en la base de datos, por lo tanto, un pod reiniciado continúa donde el anterior
se detuvo.

**Actualizar** es cambiar la etiqueta de la imagen. El nuevo pod migra la base de datos al iniciar; haga una
copia de seguridad de la base de datos primero, como en [Actualizar](#upgrading).

**Copias de seguridad.** Haga una copia de seguridad de la base de datos con sus herramientas de PostgreSQL y el volumen con sus
snapshots de volumen, o descargue una copia de seguridad completa bajo **Administración → Copia de seguridad**. Mantenga el
Secret con las claves aparte de ellas.

## Administración {#administration}

Los usuarios con el permiso global *Administrar BuggyWuggy* (por defecto el grupo
`administrators`) ven **Administración** en la barra superior. Tiene estas páginas:

- **Usuarios**: encontrar, crear y editar usuarios. En la página de un usuario puede cambiar el nombre y
  el correo electrónico, desactivar la cuenta, establecer una nueva contraseña y cambiar las pertenencias de grupo. Solo
  los administradores del sistema pueden crear o gestionar otros administradores del sistema.
  - Los nuevos usuarios se añaden al grupo `users`.
  - Los usuarios desactivados no pueden iniciar sesión, pero su nombre permanece en sus incidencias y comentarios.
    BuggyWuggy no elimina usuarios.
  - Establecer una contraseña o desactivar un usuario cierra la sesión de ese usuario en todas partes.
  - **Reiniciar sesión de dos factores** hace que el usuario configure un nuevo factor secundario en el próximo inicio de sesión;
    vea [Autenticación de dos factores](#two-factor-login).
- **Grupos**: crear, renombrar y eliminar grupos y gestionar sus miembros. Los grupos integrados
  `administrators` y `users` no pueden renombrarse ni eliminarse.
- **Permisos globales**: qué grupos pueden administrar BuggyWuggy, crear proyectos y navegar
  por usuarios.
- **Planes de permisos** y **Funciones del proyecto**: qué puede hacer cada rol en los proyectos; vea
  *Planes de permisos* en la [Guía del usuario](user-guide.md#permission-schemes).
- **Junta**: la junta por defecto: las columnas, las carriles de natación y el número de días que las incidencias resueltas permanecen,
  para cada proyecto que no tenga sus propias columnas. Una instalación nueva tiene *Por hacer*,
  *En progreso* y *Hecho*, uno por categoría de situación. Los administradores del proyecto pueden dar a su
  proyecto columnas propias; vea *La junta* en la [Guía del usuario](user-guide.md#the-board).
- **Seguimiento del tiempo**: la **moneda** de los presupuestos, tasas y costos (un código ISO 4217 como
  `EUR`; solo para visualización, cambiarlo no convierte ninguna cantidad) y las **horas por día**, cuántas
  horas `1d` significan cuando las personas ingresan tiempo (por defecto 8; solo afecta cómo se leen las entradas, el tiempo registrado se almacena en minutos). Los presupuestos y las tasas de costo se establecen por proyecto por su administrador de presupuesto; vea *Seguimiento del tiempo* en la [Guía del usuario](user-guide.md#time-tracking).
- **Correo electrónico**: el estado del servidor de correo con **Enviar correo de prueba** y el archivo de configuración en uso, las plantillas de correo, los idiomas disponibles para los correos y los correos que no pudieron enviarse. Un idioma puede habilitarse o deshabilitarse, establecerse como predeterminado, agregarse y eliminarse; el idioma predeterminado no puede deshabilitarse ni eliminarse. Los correos fallidos pueden enviarse nuevamente o descartarse.
- **Importación**: copiar las incidencias de otro seguimiento de incidencias en BuggyWuggy; vea
  [Importación desde otros seguimientos](#importing-from-other-trackers).
- **Webhooks**: publicar lo que ocurre con las incidencias en otro programa; vea [Webhooks](#webhooks).
- **Plantillas de proceso**: la biblioteca ofrecida bajo *Desde plantilla…* en cada proyecto; vea
  [Plantillas de proceso](#process-templates).
- **Copia de seguridad**: descargar una copia de seguridad completa o restaurar una; vea
  [Desde la interfaz web](#from-the-web-interface).
- **Donación**: apoyar el proyecto; vea [Donación](#donation).

### Idiomas {#languages}

BuggyWuggy está disponible en **inglés** y **holandés**: la interfaz web, los mensajes del servidor,
las plantillas de correo electrónico y las plantillas de proceso. Las guías de ayuda se escriben en inglés; un
capítulo que ha sido traducido se muestra en el idioma del usuario, con un interruptor para el texto en inglés,
y una nota cuando la traducción es más antigua que el capítulo en inglés (ver
*Las guías de ayuda* en [Traduciendo BuggyWuggy](../../translating.md)).

Cada usuario lee BuggyWuggy en un solo idioma, elegido en este orden:

1. el idioma en su [perfil](user-guide.md#your-profile), cuando ese idioma está habilitado;
2. de lo contrario, el primer idioma habilitado de su navegador (`nl-BE` coincide con `nl`);
3. de lo contrario, el **idioma por defecto** de la instalación.

Antes de iniciar sesión, la página de inicio de sesión sigue al navegador y tiene un pequeño menú de idiomas; la
elección se guarda en ese navegador. Los correos electrónicos no tienen navegador: están en el idioma del perfil, o
en el idioma por defecto. Los scripts con un [token de API](#automating-with-the-rest-api) reciben
mensajes en el idioma del usuario del token.

En **Administración → Correo electrónico → Idiomas** usted habilita y deshabilita idiomas, elige el
idioma por defecto y agrega nuevos. La tabla muestra por idioma qué está traducido: la interfaz web,
los mensajes del servidor y las plantillas de correo electrónico (incorporadas, o escritas por un
administrador). Un idioma puede habilitarse antes de que la interfaz web se traduzca en él,
por ejemplo para escribir plantillas de correo electrónico en él; la interfaz se muestra en inglés, con fechas
y números en ese idioma. Los nombres que los administradores escriben, como tipos de incidencias, situaciones,
prioridades y funciones del proyecto, no se traducen: se muestran como se escribieron.

Una nueva traducción se agrega como archivos, sin cambiar el código; ver
[Traduciendo BuggyWuggy](../../translating.md).

### Plantillas de correo {#mail-templates}

Cada correo que envía BuggyWuggy tiene una plantilla por idioma, que los administradores pueden cambiar en
**Administración → Correo electrónico**: incidencia creada, actualizada, asignada, situación cambiada, comentarios añadidos,
adjunción añadida, incidencia eliminada, el correo de prueba, y tres para procesos: *Es su turno*, *Proceso
escalado* y *Proceso completado* (con las palabras clave `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` y `{{process.reason}}`). BuggyWuggy viene con plantillas en inglés
y en neerlandés. Los usuarios reciben correos en el idioma de su perfil; cuando ese idioma no está
habilitado, o no tiene plantilla, se usa el idioma por defecto.

Una plantilla tiene un asunto y un cuerpo en HTML. **Palabras clave** entre dobles llaves, como
`{{issue.key}}` o `{{recipient.name}}`, se reemplazan por información sobre la incidencia y el
destinatario. La caja junto al editor enumera las palabras clave de la plantilla con una
explicación, en su propio idioma (elija en su perfil); haga clic en una para insertarla.

- Los valores de las palabras clave se insertan como texto: el HTML en un resumen de incidencia se muestra, nunca se ejecuta.
- *Palabras clave de bloque*, como `{{changes}}` (una tabla de lo que cambió) y `{{comments}}`, insertan
  HTML ya preparado y solo pueden usarse en el cuerpo.
- Las palabras clave desconocidas y los corchetes no cerrados se reportan con su número de línea cuando guarda.
- Los scripts, formularios, controladores de eventos y hojas de estilo se eliminan del HTML; use `style`
  atributos para el diseño. La parte de texto plano del correo se genera automáticamente del HTML.
- **Vista previa** muestra el correo con datos de ejemplo, **Hazme una prueba** lo envía a su propia
  dirección, y **Reiniciar por defecto** restaura la plantilla integrada.

Varias modificaciones hechas por una persona a una incidencia dentro de aproximadamente un minuto se envían como un solo correo. Su
plantilla se elige por el cambio más importante: una nueva incidencia, luego un comentario, un cambio de situación, una asignación, y de otro modo *incidencia actualizada*.

### Plantillas de proceso {#process-templates}

**Administración → Plantillas de proceso** gestiona la biblioteca que ven las personas con *Creador de procesos*
bajo **Procesos → De la plantilla...** (ver *Exportar e importar* en el
[Guía del usuario](user-guide.md#export-and-import) para el formato de archivo).

- **Plantillas de BuggyWuggy** vienen en inglés y en neerlandés y se leen desde el propio programa, por lo
  tanto, están presentes desde la primera instalación y una nueva versión trae sus nuevos ejemplos.
  Los usuarios las ven en el idioma de su perfil, de lo contrario en el idioma por defecto, de lo contrario
  en inglés. No se pueden cambiar ni eliminar: **Ocultar** deja de ofrecer una (**Mostrar de nuevo** la
  devuelve), y **Copiar como plantilla propia** hace una copia que se puede cambiar.
- **Plantillas propias** se escriben en un solo idioma, elegido al guardar, y se ofrecen a todos.
  **Nueva plantilla** abre un editor de YAML; el archivo se comprueba como una importación y se rechaza,
  con la línea del primer problema, cuando no es válido. **Guardar como plantilla** en el menú **⋯** de
  una definición de proceso almacena esa definición, en su idioma. Una plantilla propia puede nombrar usuarios,
  grupos y casos de prueba; usarla en un proyecto los resuelve como una importación lo hace.

Los ajustes del proyecto (detalles, componentes, versiones y personas en roles) están en la página
**Ajustes del proyecto** de cada proyecto; ver el [Guía del usuario](user-guide.md#project-settings). El archivado,
eliminación y cambio de la clave de un proyecto solo puede hacerse por administradores de BuggyWuggy.

Los permisos globales se almacenan en la sesión de inicio de sesión. Cuando un grupo gana o pierde un permiso global,
o alguien se une o abandona tal grupo, los usuarios afectados se desloguean y obtienen los nuevos permisos
cuando inician sesión nuevamente. Esto incluye a usted cuando cambia un grupo del cual es miembro.
Para evitar bloqueos, no puede quitar *Administrar BuggyWuggy* de un grupo que es su única fuente de él;
los administradores de sistemas siempre conservan cada permiso.

### Importación desde otros seguimientos {#importing-from-other-trackers}

**Administración → Importación** copia incidencias desde otro seguimiento a un proyecto de BuggyWuggy, con
sus comentarios, adjunciones y historia. Bugzilla (5.0 y versiones posteriores), Forgejo (también cubre Gitea
y codeberg.org), GitHub (github.com y GitHub Enterprise Server), GitLab (gitlab.com y
autogestionado), Jira (Cloud, o Server / Data Center en su propia dirección), Redmine y Trac son
disponibles.

**Una importación solo lee.** Nunca cambia nada en la fuente: el importador solo puede enviar
solicitudes de lectura (GET), por lo tanto no puede escribir, cerrar, comentar o etiquetar nada allí. Un token con
permisos de solo lectura es suficiente. La única excepción es Trac, cuya interfaz XML-RPC solo acepta
solicitudes POST, también para leer: allí el importador solo puede llamar a una lista fija de métodos que
leen (como `ticket.get` y `ticket.changeLog`); cualquier otro método es rechazado antes de que
algo se envíe.

#### Forgejo {#forgejo}

La importación lee un repositorio de Forgejo a través de la API REST de Forgejo. Un asistente le guía a través de
cuatro pasos:

1. **Conexión.** Ingrese la dirección del servidor de Forgejo (por ejemplo, `https://codeberg.org`) y,
   opcionalmente, un token de acceso, y haga clic en **Test connection**.
   - Sin un token solo se pueden leer repositorios públicos.
   - Cree un token en Forgejo bajo *Settings → Applications*, con acceso de lectura a
     repositorios, incidencias y usuarios.
   - Con el token de un administrador de Forgejo BuggyWuggy también ve direcciones de correo electrónico, por lo tanto más
     personas se coinciden con su cuenta existente de BuggyWuggy.
2. **Repositorio.** Busque el repositorio, o escriba `owner/repository`, y elija el
   proyecto en el que importar: un nuevo proyecto (clave y nombre se llenan desde el repositorio) o
   uno existente.
3. **Asignación.** BuggyWuggy cuenta las incidencias, comentarios y hitos, y enumera las etiquetas y
   las personas que informaron o están asignadas a incidencias.
   - **Tipo de incidencia** para incidencias cuyas etiquetas no establecen uno.
   - **Etiquetas**: cada etiqueta se mantiene como una etiqueta (los espacios se convierten en guiones), establece el tipo de incidencia o
     la prioridad, o se omite. Nombres comunes como `bug`, `kind/bug` o `priority/high`
     se sugieren.
   - **Personas**: elija la cuenta de BuggyWuggy para cada persona, o déjelo en *Automático*:
     BuggyWuggy luego busca una cuenta con la misma dirección de correo electrónico, luego con el mismo
     nombre de usuario, y de lo contrario crea un *placeholder*: una cuenta inactiva sin contraseña o
     dirección de correo electrónico, nombrada según el usuario de Forgejo. Los comentaristas siempre se coinciden automáticamente.
4. **Iniciar.** La importación se ejecuta en segundo plano; su página muestra el progreso y un registro, y
   tiene un botón **Cancel import**. Solo se ejecuta una importación a la vez.

¿Qué se importa:

| Forgejo | BuggyWuggy |
|---|---|
| Incidencia (no solicitudes de extracción) | Incidencia con un **número nuevo** en el proyecto, en el orden de los números de Forgejo. El original (por ejemplo, `forgejo/website#12`) con un enlace se muestra como *Importado desde* en la incidencia y en su historia. |
| Título, descripción, plazo | Resumen, descripción, fecha prevista |
| Abierto / cerrado | La primera situación del proyecto, o *Reabierta* cuando se reabrió; *Cerrada* con la resolución predeterminada. |
| Autor, asignados | Persona que informa; el primer asignado se convierte en el asignado, todos los asignados se convierten en observadores. |
| Etiquetas | Etiquetas, tipo de incidencia o prioridad, según se eligió en el asistente |
| Hitos | Versiones del proyecto (hitos cerrados como liberados), y la versión de corrección de sus incidencias |
| Comentarios | Comentarios con su autor original y fecha; los comentaristas se convierten en observadores. |
| Adjuntos de incidencias y comentarios | Adjuntos. Los archivos más grandes que `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` no se copian; el texto mantiene un enlace al original. |
| Dependencias | Enlaces *Bloquea* |
| Solicitudes de extracción que referencian la incidencia | **Enlaces externos** en la incidencia, a la solicitud de extracción en Forgejo |
| Cronología (título, etiquetas, asignados, hito, plazo, cerrar, reabrir) | Historia, con el autor original y la fecha |
| `#12`, `owner/repo#12` y enlaces de adjuntos en textos | La clave de la incidencia importada y un enlace al adjunto copiado; otras referencias se convierten en enlaces a Forgejo. Los bloques de código no se modifican. |

No se importa: las solicitudes de extracción en sí, reacciones, seguimiento de tiempo, tableros de proyectos, y
si una incidencia fue fijada o bloqueada. Forgejo muestra cuentas eliminadas como *Fantasma*; se convierten en un
placeholder llamado `Ghost`.

**Límites de velocidad.** Los servidores de Forgejo pueden limitar el número de solicitudes (codeberg.org permite 2000 por
10 minutos). BuggyWuggy lee el límite desde las respuestas del servidor y espera cuando está casi
agotado. Una importación hace aproximadamente tres solicitudes por incidencia, más una por adjunto.

#### GitHub {#github}

La importación de GitHub lee un repositorio a través de la API REST de GitHub, con el mismo asistente de cuatro pasos que Forgejo.

1. **Conexión.** La dirección es `https://github.com`, o la dirección de su servidor GitHub Enterprise (BuggyWuggy encuentra su API bajo `/api/v3`). **Se requiere un token**:
   sin uno, GitHub permite solo 60 solicitudes por hora.
   - Cree un *token de acceso personal de granularidad fina* bajo *Configuración → Configuración del desarrollador →
     Tokens de acceso personal*, para el repositorio, con acceso de solo lectura a **Incidencias** y
     **Metadatos**. Un token *clásico* necesita el alcance `repo` para repositorios privados y ningún alcance
     para los públicos.
   - El token nunca necesita acceso de escritura: el importador solo lee.
2. **Repositorio**, 3. **Correspondencias** y 4. **Inicio** funcionan igual que en Forgejo. Los *tipos de incidencia* de GitHub
   (Bugs, Funcionalidades, Tareas, ...) se listan con las etiquetas como `type:Bug`, etc., por lo que puede mapearlos a
   un tipo de incidencia de BuggyWuggy. Las personas se coinciden por la dirección de correo electrónico pública de su perfil de GitHub,
   luego por nombre de usuario; los nombres de visualización provienen de su perfil.

Lo que se importa, donde difiere de Forgejo:

| GitHub | BuggyWuggy |
|---|---|
| Cerrado como *completado* / *no planeado* / *duplicado* | Resolución: la predeterminada / *No se corregirá* / *Duplicado* (la predeterminada si no existen esas opciones) |
| Tipo de incidencia | El tipo de incidencia elegido para `type:Name` en el asistente |
| Sub-incidencias | Una sub-incidencia de una incidencia estándar se convierte en su **subtarea**; una sub-incidencia de una incidencia que se convirtió en una epica se convierte en su principal. Niveles más profundos, y sub-incidencias en otros repositorios, se convierten en enlaces *relacionados con*. |
| *Bloqueado por* | Enlaces *Bloquea* |
| Imágenes y archivos en textos (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Adjunciones, y los enlaces de texto a la copia. GitHub no tiene una lista de adjunciones; BuggyWuggy las encuentra en los textos. |
| Enlaces completos a incidencias del repositorio | La clave de la incidencia importada |
| Línea de tiempo (comentarios, título, etiquetas, personas asignadas, hito, cerrar, reabrir, referencias desde solicitudes de extracción) | Comentarios y historia con el autor original y la fecha |

GitHub envía archivos desde direcciones temporales a otro lugar (una redirección); BuggyWuggy los descarga
**sin** el token, que solo va a la API. Por lo tanto, a menudo no se pueden copiar archivos de repositorios privados; el texto mantiene el enlace al original y el registro tiene una advertencia.

**Límites de tasa.** Con un token, GitHub permite 5000 solicitudes por hora. Una importación hace aproximadamente dos
solicitudes por incidencia (más para incidencias con subtareas, dependencias o más de 100 entradas en la línea de tiempo),
una por adjunción y una por persona. Cuando se agota el límite, la importación espera hasta que GitHub lo restablezca, como máximo una hora; la línea de estado muestra hasta cuándo.

#### GitLab {#gitlab}

La importación de GitLab lee un proyecto a través de la API REST de GitLab (v4), con el mismo asistente de cuatro pasos.

1. **Conexión.** La dirección es `https://gitlab.com`, o la dirección de su propio GitLab
   (incluyendo su ruta, por ejemplo `https://example.org/gitlab`; BuggyWuggy encuentra la API bajo
   `/api/v4`). Un token es opcional para proyectos públicos en un GitLab propio, pero
   gitlab.com y la mayoría de otros grandes servidores públicos (como gitlab.gnome.org) muestran etiquetas,
   comentarios y historia solo a usuarios conectados: allí, cualquier token de una cuenta gratuita es suficiente.
   *Probar conexión* sin un token ya verifica esto.
   - Cree un token personal, de proyecto o de grupo con el alcance **`read_api`** bajo
     *Preferencias → Tokens de acceso*. Nunca necesita más: el importador solo lee.
   - Con el token de un administrador de GitLab, o para personas que hicieron pública su dirección de correo electrónico,
     BuggyWuggy puede coincidir a las personas con cuentas existentes mediante la dirección de correo electrónico.
2. **Repositorio.** Los proyectos pueden estar en subgrupos: busque, o escriba la ruta completa como
   `group/subgroup/project`.
3. **Mapping** y 4. **Start** funcionan como en Forgejo. Los tipos de incidencia de GitLab distintos de *issue*
   (*incidente*, *caso de prueba*, *tarea*) se listan como `type:Incident`, etc.; se omiten a menos
   que los asocie a un tipo de incidencia.

Lo que se importa, donde difiere de Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notas | Comentarios. **Las notas internas no se importan**: BuggyWuggy no tiene comentarios internos, por lo que se volverían visibles para todos los que puedan navegar en el proyecto. |
| Notas del sistema y eventos de recursos (etiquetas, hito, cerrar, reabrir, título, asignados, fecha prevista) | Historia con el autor original y la fecha. Los cambios en el título, asignado y fecha prevista se leen desde las notas del sistema de GitLab (en inglés). |
| Incidencias confidenciales | Incidencias con la etiqueta `confidential`. BuggyWuggy no tiene incidencias confidenciales: restrinja quién puede navegar en el proyecto si es necesario. |
| Incidencias vinculadas: *bloqueado por* / *relacionado con* | Enlaces *Bloquea* / *Relaciona* |
| Solicitud de fusión relacionada con la incidencia | **Enlaces externos** a la solicitud de fusión |
| Subidas en textos (`/uploads/…`) | Adjuntos, y los enlaces de texto al copiar. BuggyWuggy usa la API de subidas (GitLab 17.4 y posterior) y de lo contrario la dirección web del proyecto. |
| `#12`, `group/project#12`, enlaces a `…/-/issues/12` | La clave de la incidencia importada; otras referencias se convierten en enlaces a GitLab. `!12` (solicitudes de fusión) se deja como está. |

No se importa: épicas, iteraciones, peso, seguimiento del tiempo, emoji de premio y la jerarquía de tareas
(las tareas hijas se importan como incidencias separadas, sin un padre).

**Límites de velocidad.** gitlab.com permite aproximadamente 2000 solicitudes de API por minuto con un token. Una importación hace
aproximadamente siete solicitudes por incidencia, más una por adjunto y una por persona.

#### Jira {#jira}

La importación de Jira lee un proyecto de Jira mediante REST API v2, que tanto Jira Cloud como Jira Server /
Data Center lo tienen, con el mismo asistente de cuatro pasos.

1. **Conexión.** La dirección de su Jira: `https://your-site.atlassian.net` para Jira Cloud,
   o la de su propio servidor, incluyendo su ruta (por ejemplo, `https://example.org/jira`). También funciona un enlace a
   una página de Jira (`…/browse/ABC-1`).
   - **Jira Cloud:** su dirección de correo electrónico y un **token de API** (*Configuración de la cuenta → Seguridad →
     Crear y gestionar tokens de API*). Elija un token sin permisos de escritura si es posible.
   - **Jira Server / Data Center:** un **token de acceso personal** (*Perfil → Tokens de acceso personal*,
     Jira 8.14 y posterior) con el campo de nombre de usuario dejado vacío, o su nombre de usuario y
     contraseña.
   - Un Jira público se puede leer sin iniciar sesión.
   La cuenta solo necesita navegar por el proyecto; el importador nunca cambia nada en Jira.
2. **Proyecto.** Busque parte del nombre, o escriba la clave del proyecto (`ABC`). Para un nuevo
   proyecto de BuggyWuggy se sugiere la clave y el nombre de Jira.
3. **Asignación.** Además de las etiquetas de Jira, el asistente enumera los **tipos de incidencia** de Jira como `type:Bug`,
   sus **prioridades** como `priority/Major` y sus **componentes** como `component/Backend`. Las
   sugerencias asignan tipos de incidencia y prioridades con el mismo (o un nombre común), `type:Epic` a
   tipo de epica y componentes a componentes del proyecto; cambie lo que le guste.
4. **Start** funciona como para Forgejo.

Lo que se importa:

| Jira | BuggyWuggy |
|---|---|
| Resumen, descripción, persona que informa, persona asignada, fecha prevista, creado, actualizado, resuelto | Los mismos campos. Los textos se convierten desde el formato wiki de Jira a Markdown. |
| Situación | Abierta o cerrada (categoría de situación *Hecha*); la resolución establece *Corregido/Hecho*, *No se va a corregir* o *Duplicado*. Otras situaciones, como *En progreso*, se convierten en abiertas. |
| Tipo de incidencia, prioridad, componentes, etiquetas | Como se asignó en el asistente |
| Versiones de corrección | Versiones del proyecto; una incidencia obtiene su **primera** versión de corrección. Las versiones conservan su fecha de lanzamiento y estado de lanzamiento. |
| Comentarios | Comentarios. **Los comentarios restringidos a un rol o grupo, y los comentarios internos de Jira Service Management, no se importan**: se harían visibles para todos los que puedan navegar por el proyecto. |
| Registro de cambios (resumen, etiquetas, tipo, prioridad, componentes, persona asignada, versión de corrección, fecha prevista, situación, resolución) | Historial con el autor original y la fecha |
| Subtareas, y las incidencias en una epica | Subtareas, y las incidencias en la epica (cuando `type:Epic` se asigna al tipo de epica) |
| Enlaces de incidencias | Enlaces del tipo de enlace con el mismo nombre (*Bloquea*, *Duplica*, *Clonadores*, *Relaciona*), otros tipos de enlace como *Relaciona*. Los enlaces a incidencias que no se importaron se omiten. |
| Enlaces web (enlaces remotos) | **Enlaces externos**; los enlaces a solicitudes de extracción o fusión se marcan así |
| Adjunciones | Adjunciones; `!image.png!` y `[^file.pdf]` en textos apuntan a la copia. |
| Incidencias con un nivel de seguridad | Incidencias con la etiqueta `restricted`. BuggyWuggy no tiene seguridad de incidencias: restrinja quién puede navegar por el proyecto si es necesario. |
| `ABC-12` y enlaces a `…/browse/ABC-12` | La clave de la incidencia importada. Las claves de las incidencias que no se importaron enlazan a Jira cuando son del mismo proyecto, y permanecen iguales de lo contrario. |
| `[~user]` menciones | `@Display Name` |

No se importa: sprints, puntos de historia y otros campos personalizados, registros de trabajo y seguimiento del tiempo,
votos, observadores y versiones afectadas.

**Límites de velocidad.** Jira Cloud limita las solicitudes por minuto y pide a los clientes que esperen cuando realizan
demasiadas; la importación entonces espera tanto como diga Jira. Jira Server y Data Center solo limitan
las solicitudes cuando un administrador activó esa opción. Una importación hace aproximadamente tres solicitudes por incidencia
(el registro de cambios de la incidencia, comentarios y enlaces web), más una por adjunción.

#### Redmine {#redmine}

La importación de Redmine lee un proyecto de Redmine (sin sus subproyectos) a través de la API REST de Redmine, con el mismo asistente de cuatro pasos.

1. **Conexión.** La dirección de su Redmine, incluyendo su ruta (por ejemplo
   `https://example.org/redmine`); también funciona un enlace a una página de Redmine (`…/projects/web/issues`).
   - Su **clave de API** (*Mi cuenta → Clave de acceso a la API*), con el campo de nombre de usuario dejado vacío.
   - O su nombre de usuario y contraseña.
   - Los proyectos públicos pueden leerse sin iniciar sesión.
   Para iniciar sesión, un administrador de Redmine debe haber activado **Habilitar servicio web REST**
   (*Administración → Configuración → API*).
   La cuenta solo necesita ver las incidencias del proyecto; el importador nunca cambia nada en
   Redmine. Con una clave de administrador, la importación también ve los logins y direcciones de correo electrónico, lo cual
   ayuda a coincidir a las personas con cuentas existentes; sin ella, las personas solo se conocen por su nombre.
2. **Proyecto.** Busque parte del nombre, o escriba el identificador del proyecto (`web`). Para un nuevo
   proyecto de BuggyWuggy se sugiere el nombre, y una clave se hace a partir de él.
3. **Asignación.** Redmine no tiene etiquetas: el asistente lista sus **rastreadores** como `type:Bug`, sus
   **prioridades** como `priority/High` y sus **categorías** como `component/Backend`, con
   sugerencias como en Jira.
4. **Inicio** funciona como en Forgejo.

Lo que se importa:

| Redmine | BuggyWuggy |
|---|---|
| Asunto, descripción, autor, persona asignada, fecha prevista, creado, actualizado, cerrado | Los mismos campos. Textile se convierte en Markdown (ver a continuación). |
| Situación | Abierta o cerrada (situaciones marcadas *Incidencia cerrada*); *Rechazada* y lo similar establecen *No se corregirá*, una incidencia que duplica otra *Duplicado*. |
| Rastreador, prioridad, categoría | Como se asignó en el asistente |
| Versión objetivo | La versión; las versiones conservan su fecha prevista, y las versiones *cerradas* se liberan. Las versiones compartidas por otros proyectos se incluyen. |
| Notas | Comentarios. **Las notas privadas no se importan**: se volverían visibles para todos los que puedan navegar el proyecto. |
| Diario (asunto, rastreador, prioridad, categoría, persona asignada, versión objetivo, fecha prevista, situación) | Historia con el autor original y la fecha |
| Subtareas | Subtareas, un nivel profundo (niveles más profundos como enlaces *Relacionado*). |
| Relaciones | *Bloquea* y *precede* se convierten en dependencias; *es duplicado de* un enlace *Duplicado*, *copiado a* un enlace *Clonadores*, *relacionado a* un enlace *Relacionado*. Las relaciones a incidencias que no se importaron se omiten; las incidencias de otros proyectos se encuentran cuando ese proyecto se importó antes. |
| Archivos | Adjunciones; `!image.png!`, `attachment:file.pdf` y enlaces de Markdown a un nombre de archivo apuntan a la copia. |
| Incidencias privadas | Incidencias con la etiqueta `restricted`. BuggyWuggy no tiene incidencias privadas: restrinja quién puede navegar el proyecto si es necesario. |
| `#12` y enlaces a `…/issues/12` | La clave de la incidencia importada; números de incidencias que no se importaron apuntan a Redmine. |
| `[[Wiki page]]` | Un enlace a la página en la wiki de Redmine |

**Formato de texto.** Redmine formatea textos con Textile o Markdown, según eligió el administrador,
y la API no dice cuál. La importación lo adivina a partir de las descripciones del proyecto
(`h2.`, `"text":url` y `<pre>` significan Textile; `[text](url)` y marcos de código significan Markdown).
Textile se convierte en Markdown; Markdown se mantiene.

No se importa: campos personalizados, fecha de inicio, % completado, tiempo estimado y empleado, observadores, el historial de la descripción, y la wiki, foros, noticias, documentos y repositorio del proyecto.

**Límites de velocidad.** Redmine no tiene ninguno propio. Una importación hace una solicitud por incidencia (con su diario), una por persona y una por adjunto, más una página de 100 incidencias a la vez.

#### Trac {#trac}

La importación de Trac lee las entradas de un entorno de Trac a través de la interfaz XML-RPC de
**TracXMLRPC plugin** (`/rpc`, y `/login/rpc` al iniciar sesión), con el mismo asistente de cuatro pasos.
Trac en sí mismo no tiene otra interfaz que proporcione los textos originales y el historial completo de cambios.

1. **Conexión.** La dirección del entorno (por ejemplo, `https://trac.example.org/project`); un
   enlace a una entrada también funciona. Ingrese su nombre de usuario de Trac y contraseña, o deje ambos vacíos
   para leer como anónimo. El usuario (o *anónimo*) necesita los permisos **XML_RPC** y
   **TICKET_VIEW** (*Admin → Permisos*). Iniciar sesión utiliza la autenticación básica en `/login`; un
   Trac que solo ofrece autenticación digestiva o un formulario de inicio de sesión aún no puede leerse de esta manera.
2. **Proyecto.** Un entorno es un proyecto: se lista con la última parte de su dirección
   como nombre.
3. **Asignación.** El asistente lista los **tipos de entrada** de Trac como `type:defect`, **prioridades** como
   `priority/major`, **componentes** como `component/core` y **gravedades** como
   `severity/blocker`; **palabras clave** son etiquetas. `defect` se sugiere como *Bug*, `enhancement`
   como *Feature*.
4. **Inicio** funciona como en Forgejo.

Lo que se importa:

| Trac | BuggyWuggy |
|---|---|
| Resumen, descripción, persona que informa, propietario, creado, modificado | Los mismos campos. Los textos se convierten desde WikiFormatting a Markdown. |
| Situación | Abierta, o cerrada (situación *cerrada*); la resolución establece *Corregida*, *No se corregirá* (*wontfix*, *inválida*, *worksforme*) o *Duplicada*. |
| Tipo, prioridad, componente, gravedad, palabras clave | Como se asignó en el asistente |
| Hitos | La versión; los hitos conservan su fecha prevista, y los completados se liberan. |
| Comentarios | Comentarios |
| Registro de cambios (resumen, tipo, prioridad, componente, gravedad, palabras clave, propietario, hito, situación) | Historial con el autor original y la fecha |
| Adjunciones | Adjunciones; `[[Image(file.png)]]` y `attachment:file.txt` apuntan a la copia. |
| `#12`, `ticket:12` y enlaces a `…/ticket/12` | La clave de la entrada importada |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Enlaces a la página en Trac |
| *bloqueado por* (plugin MasterTickets) | Dependencias |
| *padres* (plugin Subtickets) | Subtareas, un nivel profundo |
| *sensible* (plugin SensitiveTickets) | Incidencias con la etiqueta `restricted` |

Las personas en Trac se conocen solo por su nombre de usuario (o por nombre y dirección de correo electrónico, para entradas de personas
que no iniciaron sesión); la importación no puede leer sus nombres o direcciones de correo electrónico. Asígnelos a
cuentas existentes en el asistente cuando sea necesario.

No se importa: CC, versión, otros campos personalizados, seguimiento del tiempo, ediciones de comentarios, el
historial de la descripción, y el wiki y el navegador del repositorio.

**Límites de velocidad.** Trac no tiene ninguno. Una importación hace tres solicitudes por entrada (la entrada, sus
adjunciones y su registro de cambios), más una por adjunción.

#### Bugzilla {#bugzilla}

La importación de Bugzilla lee los errores de un producto de Bugzilla **producto** a través de la API REST de Bugzilla
(Bugzilla 5.0 y versiones posteriores), con el mismo asistente de cuatro pasos.

1. **Conexión.** La dirección de su Bugzilla, incluyendo su ruta (por ejemplo,
   `https://bugzilla.example.org`); un enlace a un error (`…/show_bug.cgi?id=12`) también funciona. La API se
   encuentra bajo `/rest` o, donde el servidor web no reescribe eso, `/rest.cgi`.
   - Su **clave de API** (*Preferencias → Claves de API*), con el campo de inicio de sesión dejado vacío.
   - O su inicio de sesión y contraseña.
   - Los productos públicos pueden leerse sin iniciar sesión.
   Bugzilla toma estos en los encabezados propios (`X-BUGZILLA-API-KEY`, o `X-BUGZILLA-LOGIN` y
   `X-BUGZILLA-PASSWORD`), que BuggyWuggy solo envía a Bugzilla mismo. La cuenta solo
   necesita ver los errores del producto; el importador nunca cambia nada en Bugzilla.
2. **Proyecto.** Busque parte del nombre del producto. Para un nuevo proyecto de BuggyWuggy, se sugiere el nombre, y una clave se hace a partir de él.
3. **Asignación.** El asistente enumera el **tipo** de error como `type:defect` (antes de Bugzilla 5.2, que no tiene tipos: `type:enhancement` para errores con gravedad *mejora*), la **prioridad** como
   `priority/P1`, la **gravedad** como `severity/critical` y el **componente** como
   `component/Backend`; las **palabras clave** son etiquetas. `defect` se sugiere como *Error*, `enhancement` como
   *Función*, P1 a P5 como *Más alta* a *Más baja*.
4. **Inicio** funciona como para Forgejo.

¿Qué se importa:

| Bugzilla | BuggyWuggy |
|---|---|
| Resumen, informante, persona asignada, plazo, abierto, modificado | Los mismos campos |
| Comentario 0 | La descripción |
| Estado, resolución | Abierto o cerrado (los estados que Bugzilla marca como abiertos o no); *WONTFIX*, *INVALID*, *WORKSFORME* y los similares establecen *No se corregirá*, un duplicado *Duplicado*. El tiempo en que se cerró proviene de la actividad. |
| Tipo, prioridad, gravedad, componente, palabras clave | Como se asigna en el asistente |
| Milestone objetivo | La versión; los hitos inactivos se liberan |
| Otros comentarios | Comentarios. **Los comentarios privados no se importan**: se volverían visibles para todos los que puedan navegar en el proyecto. |
| Actividad (resumen, tipo, prioridad, gravedad, componente, palabras clave, persona asignada, milestone objetivo, plazo, estado) | Historia con el autor original y la fecha |
| Dependiente de / bloquea | Dependencias. Los errores de otros productos se encuentran cuando ese producto se importó antes. |
| Duplicado de | Un enlace *Duplicado* |
| Ver también (errores del mismo Bugzilla) | Un enlace *Relacionado* |
| Adjuntos | Adjuntos, excepto los obsoletos y privados; "adjunto 12" en un texto apunta a la copia |
| Errores en grupos | Incidencias con la etiqueta `restricted`. BuggyWuggy no tiene incidencias privadas: restringe quién puede navegar en el proyecto si es necesario. |
| `bug 12` y enlaces a `…/show_bug.cgi?id=12` | La clave de la incidencia importada |

**Texto.** Los comentarios de Bugzilla son texto plano (Bugzilla 5.2 también puede usar Markdown, que se mantiene).
La importación escapa lo que Markdown leería como formato, por lo que `*`, `_`, `#` y `<b>` permanecen como
se escribieron; líneas citadas (`> …`) permanecen como citas, y líneas con sangría (trazas de pila) se muestran como
código.

**Personas.** Bugzilla conoce a las personas por su inicio de sesión, generalmente su dirección de correo electrónico. La parte antes del @
se convierte en el inicio de sesión de un marcador de posición, la dirección su dirección de correo electrónico, por lo que el asistente coincide a las personas
con cuentas existentes por dirección de correo electrónico.

No se importa: CC, URL, tablero blanco, versión, plataforma, sistema operativo, banderas, votos, seguimiento de tiempo, campos personalizados
y etiquetas de comentarios.

**Límites de velocidad.** Bugzilla no tiene ninguno propio. Una importación hace tres solicitudes por error (sus
comentarios, actividad y adjuntos), una por persona y una por adjunto, más una página de 100
errores a la vez.

#### Progreso, línea de estado y log {#progress-status-line-and-log}

Mientras se ejecuta una importación, **cada página de administración muestra una línea de estado** con su progreso y
lo que está haciendo, por ejemplo *Incidencia 12 de 140: #456*, o *Esperando el límite de velocidad de api.github.com
hasta las 14:05*. La propia página de importación tiene los contadores, un **botón Cancelar importación** y el log.

El log puede descargarse como un archivo de texto con **Descargar log** en la página de importación
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Cada línea del log también se escribe en el
log de la aplicación, bajo el registrador `org.buggywuggy.import`, así que con systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Nadie recibe e-mail sobre incidencias importadas. Las fechas son las originales; el registro de historia
*Importado desde* tiene la fecha y el autor de la importación.

**Ejecutar de nuevo.** **Correr otra vez** en la página de importación la repite con las mismas configuraciones. Las
incidencias importadas antes no se importan de nuevo (tampoco si cambian en la fuente); solo se añaden sus nuevos comentarios, e importan nuevas incidencias. Cuando algunas incidencias fallaron, la importación
termina como *Fallida* con una advertencia por incidencia; ejecutarla de nuevo importa solo esas. Las incidencias de un
proyecto eliminado se cuentan como no importadas.

**El token de acceso nunca se almacena**: no en la base de datos y no en el log. BuggyWuggy lo mantiene en memoria durante 24 horas, así que **Correr otra vez** funciona sin tener que escribirlo; después de un reinicio se le pide de nuevo.

### Proyectos de ejemplo {#example-projects}

La página de configuración añade tres proyectos de ejemplo, a menos que desactive **Añadir proyectos de ejemplo**:
*Proyecto de ejemplo* (`EX`), *Ejemplo con pruebas* (`TEST`) y *Ejemplo con procesos* (`PROC`).
Ellos cuentan una historia durante las últimas dos semanas: un cliente envía un mensaje indicando que la confirmación del formulario de contacto no llega, una prueba la reproduce y retrasa una liberación, y un proceso incorpora a un nuevo empleado. Los textos están en el idioma de la página de configuración (inglés, holandés, alemán, francés, español, italiano, portugués o ucraniano; otros idiomas usan inglés).

Las personas de ejemplo (`ex.robin`, `ex.tess`, … y el cliente Sam Peters) no pueden iniciar sesión: no tienen contraseña. No se envió ningún correo electrónico ni webhook para nada en los ejemplos.

Bajo **Administración → Importación → Proyectos de ejemplo** los puede eliminar: los tres proyectos con
todas sus incidencias, y las personas de ejemplo (una persona que aún se usa en otro lugar se desactiva
en su lugar). Puede añadirlas nuevamente allí, siempre que ningún otro proyecto use las claves `EX`, `TEST`
o `PROC`.

### Donación {#donation}

BuggyWuggy es software libre, pero desarrollar y soportarlo lleva tiempo. Las organizaciones pueden
soportarlo con una contribución anual opcional: una donación, facturada por año, que viene con un
*código de donación* válido para ese año. Debajo del formulario de inicio de sesión, **Apoya el desarrollo continuo de BuggyWuggy**
muestra si esta instalación apoya al proyecto:

- *Aún no apoyando — Conviértase en un apoyador de BuggyWuggy!* cuando nunca se haya introducido un código de donación;
- *Apoyador activo — ¡Gracias por apoyar a BuggyWuggy!* mientras el código de donación sea válido;
- *Soporte expirado — Renueve su contribución anual para continuar apoyando el desarrollo de BuggyWuggy.*
  cuando todos los códigos de donación hayan expirado.

*Haga clic aquí para obtener más información* explica por qué las donaciones importan: el software libre se trata de
libertad, no de precio; personas reales trabajan en BuggyWuggy; y las donaciones mantienen el proyecto en marcha y pagan
por nuevas funciones. El enlace *Solicite una cotización* lleva, después de iniciar sesión como administrador,
a **Administración → Donación** (las páginas de administración muestran la misma solicitud mientras no haya
un código de donación válido):

- **Solicite una cotización**: elija el país (escriba para buscar) y el número de usuarios (por
  defecto el número de cuentas activas). La contribución sugerida es de 7 € por usuario por mes en los
  Países Bajos, y en otros lugares en proporción al precio de un Big Mac allí (el índice de Big Mac de The Economist, incluido con BuggyWuggy, última encuesta): 7 € × Big Mac en el país / Big Mac en los
  Países Bajos, en la moneda local. Los países de la zona del euro sin un precio propio usan el
  de la zona del euro; los países sin ningún precio pagan 7 €. La página muestra el total anual en la moneda
  local. Rellene la empresa, nombre de contacto, dirección de correo electrónico y número de teléfono (comienza con
  el código de marcado del país elegido) y elija **Enviar solicitud de cotización por correo electrónico**.
  BuggyWuggy envía la solicitud, con un único *desafío*, a sales@buggywuggy.org a través de su propio
  servidor de correo. Cuando el correo aún no está configurado, la solicitud espera hasta que lo esté, y la página
  ofrece el texto para enviarlo usted mismo.
- **Introduzca el código de donación**: el código que recibe con la factura responde al desafío de
  su solicitud. Una vez introducido, la página de inicio de sesión muestra esta instalación como una instalación activa
  hasta que el código expire, normalmente después de un año. Un mes antes de eso, BuggyWuggy
  envía un correo electrónico a sales@buggywuggy.org una vez, para discutir una renovación. BuggyWuggy conserva el código: prueba
  en correos de retroalimentación que provienen de una instalación de apoyo. Un código introducido antes
  de que BuggyWuggy tuviera el formulario de retroalimentación no se conservó; **introduzca el mismo código nuevamente** para hacer
  **Ayuda → Enviar retroalimentación** funcionar.

Mientras que un código de donación sea válido, cada usuario puede enviar retroalimentación a feedback@buggywuggy.org con
**Ayuda → Enviar retroalimentación** (ver la guía del usuario). El correo pasa por el propio servidor de correo
de BuggyWuggy, con Reply-To establecido en la dirección de correo electrónico del usuario. Contiene el nombre del usuario, nombre de usuario
y dirección de correo electrónico, la empresa de la donación, la dirección y versión de esta instalación,
y el desafío y código de donación, en el texto y en los encabezados `X-BuggyWuggy-Donor-Challenge`
y `X-BuggyWuggy-Donor-Code`. El encabezado `X-BuggyWuggy-Feedback` es `compliment`, `bug` o
`feature`. La cuenta compartida de una construcción de demostración no puede enviar retroalimentación.

El correo de solicitud contiene los detalles que introdujo, el precio, y la dirección de esta
instalación (`buggywuggy.base-url`).

La explicación en la página de inicio de sesión incluye el cómic xkcd 2347 "Dependency" por Randall Munroe,
licenciado bajo CC BY-NC 2.5 y mostrado con esa atribución. No es parte de BuggyWuggy:
después de su primer inicio, BuggyWuggy lo descarga una vez desde imgs.xkcd.com en
`<data directory>/cache/xkcd/` y lo sirve por sí mismo, por lo que los visitantes nunca contactan con xkcd.com. Cuando
el descarga falla (sin acceso a internet), intenta nuevamente una vez al día y la página de inicio de sesión muestra solo
la atribución durante ese tiempo. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` desactiva la descarga.

### Automatización con la API REST {#automating-with-the-rest-api}

Todo lo que se puede hacer en la interfaz web también se puede hacer a través de la API REST, por ejemplo desde
scripts. La documentación interactiva de la API está en `https://<your-server>/api/docs`; cuando usted está
logueado en el mismo navegador, **Try it out** usa su sesión. Las operaciones de administración
están bajo `/api/v1/admin/` (usuarios, grupos, permisos globales); la configuración del proyecto está bajo
`/api/v1/projects/{key}/` (componentes, versiones, roles).

Los scripts y otros programas se loguean con un **token API personal**. Cada usuario crea el suyo propio
bajo **Perfil → Tokens API** (ver la guía del usuario); un token funciona con los derechos de ese usuario,
así que para un programa, dale un usuario propio con solo las membresías que necesita. Envíelo con
cada solicitud:

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- Un token no necesita un token CSRF ni una sesión, ni un segundo factor: el usuario lo creó después de
  un inicio de sesión completo. Puede ser **solo lectura** y puede tener un **último día**.
- BuggyWuggy guarda solo un hash SHA-256 de un token, y lo muestra una vez, cuando se crea.
- Un token deja de funcionar cuando se elimina, después de su último día, y mientras su usuario no esté
  activo. Los tokens se crean y eliminan solo después de un inicio de sesión en el navegador, nunca con un token.
- Los administradores ven los tokens de un usuario en la página del usuario bajo **Administración → Usuarios**,
  con cuándo se usó cada uno por última vez, y pueden eliminarlos.
- Un token incorrecto obtiene 401, un token solo de lectura que intenta cambiar algo 403.

### Webhooks {#webhooks}

Bajo **Administración → Webhooks** los administradores crean webhooks: BuggyWuggy envía lo que ocurre con las incidencias como JSON a otro programa, por ejemplo, para mantener otro sistema actualizado o para que un programa actúe sobre nuevas incidencias. Un webhook tiene una URL (http o https), los eventos que quiere (`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), y todos los proyectos o solo algunos.

- **La publicación.** `POST` con un cuerpo JSON (`"format": "buggywuggy-webhook/1"`): el evento, cuándo,
  quién lo hizo (`actor`), la incidencia como es después del cambio (clave, URL, resumen, descripción,
  tipo, situación, prioridad, proyecto, persona que informa, persona asignada, `assigneeGroup` (`{id, name}` o nulo),
  fechas, `restricted`), y para `issue.changed` los
  campos cambiados (`changes`, como en la historia), para `issue.commented` el comentario (con
  `external` para comentarios que se enviaron a un remitente externo, y `timeSpentMinutes`, nulo
  cuando el comentario no tiene hora). Un cambio en la hora de un comentario es un `issue.changed` con
  el campo `time_spent`. Las tasas de gastos y los costos nunca se envían. Para una **incidencia restringida** la
  incidencia solo tiene `id`, `key`, `url`, `status`, `project`, `restricted` y sus fechas, `changes`
  solo los nombres de los campos cambiados, y `comment` solo su `id`. **Enviar una prueba** publica el evento
  `ping`.
- **Encabezados.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (lo mismo para cada intento de una
  publicación: úselo para omitir una repetición) y `X-BuggyWuggy-Signature: sha256=<hex>`, el HMAC-SHA256
  del cuerpo con el secreto del webhook. El secreto se muestra una vez, cuando se crea el webhook o
  con **Nuevo secreto**; se almacena encriptado con `data-dir/secrets/webhook.key` (mantenga ese
  archivo con las copias de seguridad del directorio de datos).
- **Entrega.** Los eventos se colocan en cola en la misma transacción que el cambio, por lo tanto, nada se pierde al
  reiniciar. Las publicaciones de un webhook se envían una tras otra, en orden. Una publicación sin una respuesta 2xx
  dentro de 10 segundos se intenta nuevamente después de 1, 2, 4, … minutos (como máximo una hora entre
  intentos), 10 veces, y luego se considera fallida; la siguiente se sigue. Una publicación fallida puede ser
  intentada nuevamente desde la página del webhook, que muestra las últimas 50 publicaciones con su respuesta.
  No se siguen los redirecciones. Las publicaciones enviadas y fallidas se eliminan después de 30 días.
- **Quién.** Solo los administradores gestionan webhooks, porque un webhook envía el contenido de las incidencias
  a cualquier dirección y puede alcanzar servidores en su propia red.

Configuración (archivo de configuración o entorno):

| Configuración | Valor predeterminado | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | cuánto tiempo esperar para una conexión y una respuesta |
| `buggywuggy.webhooks.max-attempts` | `10` | intentos antes de que una publicación se considere fallida |
| `buggywuggy.webhooks.poll-interval` | `5s` | con qué frecuencia se revisan las publicaciones pendientes |

### Grupos, roles y permisos por defecto {#default-groups-roles-and-permissions}

| Grupo | Permisos globales |
|---|---|
| `administrators` | Administrar BuggyWuggy, crear proyectos |
| `users` | Ver usuarios (necesario para elegir usuarios en filtros de búsqueda) |

Cada nuevo proyecto recibe siete **funciones del proyecto**. Por defecto, el grupo `users` está en la función
*Usuarios* y el grupo `administrators` está en la función *Administradores*:

| Función del proyecto | Qué pueden hacer sus miembros |
|---|---|
| Usuarios | Ver el proyecto, crear incidencias, comentar, editar y eliminar sus propios comentarios |
| Desarrolladores | Todo lo que pueden hacer los Usuarios, más editar, asignar y cambiar la transición de incidencias, ser asignados a incidencias, vincular incidencias y gestionar seguidores |
| Administradores | Todo, incluyendo eliminar incidencias, editar y eliminar comentarios de cualquier persona, configurar el proyecto, gestionar su presupuesto y tasas de gastos (*Administrador de presupuestos*), ver y restringir incidencias restringidas (*Ver incidencias restringidas*), gestionar casos de prueba (*Creador de pruebas*) y definiciones de procesos (*Creador de procesos*) |
| Administradores de presupuesto | Ver el proyecto, ser asignados a incidencias y cambiar su transición (para pasos de proceso); *Administrador de presupuestos* |
| Pruebas | Ver el proyecto, crear incidencias, comentar, editar sus propios comentarios, adjuntar archivos, ser asignados a incidencias y cambiar su transición; *Creador de pruebas* |
| Auditores | Ver el proyecto; *Ver incidencias restringidas* |
| Propietarios de procesos | Ver el proyecto, crear incidencias, comentar, editar sus propios comentarios, ser asignados a incidencias y cambiar su transición; *Creador de procesos* |

Los últimos cuatro roles comienzan vacíos en cada proyecto: los administradores del proyecto añaden personas a ellos
bajo *Configuración del proyecto → Personas y roles → Más roles*. Los administradores de BuggyWuggy cambian qué
pueden hacer los roles bajo **Administración → Planes de permisos**, y añaden, renombran y eliminan roles
bajo **Administración → Funciones del proyecto** (ver la Guía del usuario, *Planes de permisos*). Un
plan de permisos pertenece a proyectos, no a personas: el plan dice qué función tiene qué
permiso, y cada proyecto dice quién tiene qué función. Los proyectos
pueden usar diferentes planes: copie un plan, cámbielo y elija en la configuración de los
proyectos que lo necesiten. Un plan siempre mantiene un portador de *Administrar proyecto*.

El permiso del proyecto *Administrador de presupuestos* (`MANAGE_BUDGET`) decide quién ve y establece el presupuesto,
las tasas de gastos y *Tiempo requerido* de un proyecto. No forma parte de la administración global:
un administrador de BuggyWuggy que no esté en tal rol del proyecto no ve costos. Para
darle a alguien solo este permiso, agréguelo al rol *Administradores de presupuesto* del proyecto.

El permiso del proyecto *Ver incidencias restringidas* (`VIEW_RESTRICTED_ISSUES`) permite a alguien ver cada
incidencia restringida del proyecto y restringir incidencias; ver la Guía del usuario, *Incidencias restringidas*.
Al igual que *Administrador de presupuestos*, no forma parte de la administración global; dáselo añadiendo a alguien al
rol *Auditores* (o *Administradores*) del proyecto.

El permiso del proyecto *Creador de pruebas* (`MANAGE_TESTS`) permite a alguien crear, cambiar, archivar y
eliminar los casos de prueba del proyecto; ver la Guía del usuario, *Pruebas*. Ejecutar una prueba solo necesita
permiso para crear incidencias. También se le da a través del rol *Administradores*.

El permiso del proyecto *Creador de procesos* (`MANAGE_PROCESSES`) permite a alguien crear, cambiar,
archivar y eliminar las definiciones de procesos del proyecto; ver la Guía del usuario, *Procesos*.
Iniciar un proceso solo necesita permiso para crear incidencias. Se le da a través del rol
*Administradores*. En **Administración → Resoluciones** elige qué resoluciones cuentan como hechas
para un paso de proceso (por defecto *Hecho* y *Corregido*); cualquier otra resolución rechaza el paso.
Los pasos atrasados se verifican cada minuto (configuración `buggywuggy.processes.deadline-interval`); con
varios instancias de BuggyWuggy en una base de datos, cada paso se escala una vez.

Tenga en cuenta que los usuarios normales pueden ver cada proyecto pero no pueden trabajar en incidencias hasta que los agregue
(o un grupo) al rol *Desarrolladores* de un proyecto. Para ocultar un proyecto de todos
excepto sus miembros, quite el grupo `users` del rol *Usuarios* del proyecto.

Los cambios en las funciones del proyecto tienen efecto inmediatamente; los usuarios no necesitan volver a iniciar sesión.

## Copia de seguridad y restauración {#backup-and-restore}

BuggyWuggy guarda sus datos en dos lugares, y una copia de seguridad completa contiene ambos:

- la **base de datos PostgreSQL**: todo excepto el contenido de los archivos adjuntos;
- el **directorio de datos** (`BUGGYWUGGY_DATA_DIR`): los archivos adjuntos, y las
  [claves para secretos](#keys-for-secrets) en `secrets/` (a menos que las proporcione como variables). Su
  `cache` directorio no necesita copiarse: BuggyWuggy descarga su contenido nuevamente cuando
  se pierda.

Las claves protegen los secretos en la base de datos: mantenga copias de seguridad del directorio `secrets` (o de
las variables o Secret que contienen las claves) separadas de las copias de seguridad de la base de datos donde pueda,
y solo legibles para root.

### Base de datos {#database}

Haga una copia de seguridad con `pg_dump`. Genera un instantáneo coherente mientras BuggyWuggy sigue en ejecución:

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Restaurar en una base de datos vacía, con BuggyWuggy detenido:

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### Archivos adjuntos {#attachment-files}

Los archivos se almacenan bajo `<data directory>/attachments/` con nombres generados; la base de datos
sabe cuál archivo pertenece a cuál adjunto. Los archivos solo se añaden o eliminan, nunca
se cambian, por lo que una copia simple es segura mientras BuggyWuggy funciona. Haga una copia de seguridad de la base de datos **primero** y los
archivos inmediatamente después; luego cada adjunto en la copia de seguridad de la base de datos tiene su archivo:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Restaure los archivos en el directorio de datos antes de iniciar BuggyWuggy, propiedad del
usuario `buggywuggy`. Los archivos que están en la copia pero ya no están en la base de datos no causan daño.

Pruebe regularmente su procedimiento de restauración.

### Desde la interfaz web {#from-the-web-interface}

**Administración → Copia de seguridad** crea y restaura una copia de seguridad completa sin acceso al shell: para mover
BuggyWuggy a otro servidor, para hacer una copia de prueba de producción o para retroceder después de un error.
Para copias de seguridad programadas, siga usando `pg_dump` y una copia del directorio de datos como se describe anteriormente.

**Datos de copia de seguridad** descarga `buggywuggy-<host>-<date>.zip` mientras BuggyWuggy sigue funcionando. Contiene:

- `database/<table>.copy`: cada tabla, leída en una captura de pantalla coherente, en el formato `COPY` de PostgreSQL;
  BuggyWuggy no necesita `pg_dump` para ello. Se omiten las sesiones de inicio de sesión.
- `attachments/`: cada archivo adjunto de esa captura.
- `manifest.json`, escrito por último: la versión de BuggyWuggy y de la base de datos, si es una
  instalación de demostración, quién realizó la copia de seguridad y cuándo, un checksum SHA-256 de cada otro archivo, y un
  hash SHA-256 de cada [clave para secretos](#keys-for-secrets) (no las claves en sí mismas). Una descarga
  interrumpida no tiene manifestación y no puede restaurarse.

Debajo del botón, *Claves para secretos* lista las tres claves (inicio de sesión de segundo factor, webhooks, servidor de IA)
y de dónde proviene cada una: *Variable de entorno*, *Archivo (…_FILE)* o *Carpeta de secretos*,
con la variable o archivo. Las claves en sí mismas nunca se muestran y no están en la copia de seguridad: manténgalas seguras por separado.

El archivo zip contiene cada hash de contraseña, dirección de correo electrónico y incidencia restringida: guárdelo tan seguro como el
servidor.

**Recuperar datos** solicita tal zip y verifica todo antes de que cambie algo: el formato,
cada checksum, que la copia de seguridad no sea de una versión más reciente de BuggyWuggy (una copia de seguridad de una versión más antigua se actualiza mediante las migraciones normales), que una copia de seguridad de demostración vaya a una instalación de demostración y una normal a una instalación normal, y que haya suficiente espacio en disco. La página luego dice qué contiene la copia de seguridad y qué ocurre con el inicio de sesión de segundo factor y los webhooks:

- **Las mismas claves** (siempre que restaure en el servidor que realizó la copia de seguridad): todos
  conservan su inicio de sesión de segundo factor, los webhooks conservan sus secretos, y el servidor de IA conserva su clave API.
  Todo es como estaba en el momento de la copia de seguridad.
- **Otras claves** (otro servidor): el inicio de sesión de segundo factor se restablece (los usuarios lo configuran nuevamente en su
  próximo inicio de sesión), los webhooks se desactivan sin un secreto, y la clave API del servidor de IA se
  elimina (introduzca nuevamente bajo **Administración → Servidor de IA**; las copias de seguridad de BuggyWuggy 3.2.3 y
  versiones anteriores no registran esta clave, y entonces la clave API se mantiene). Para evitar esto, proporcione al nuevo
  servidor las claves del antiguo antes de restaurar, con BuggyWuggy detenido: copie el directorio `secrets`,
  o use `secrets export` (ver [Claves para secretos](#keys-for-secrets)).

Después de una restauración, BuggyWuggy sigue verificando sus propias claves al iniciar, no las de la copia de seguridad.

Para confirmar, escriba `RESTORE` y su contraseña (y el código de su segundo factor si tiene
uno; los administradores que inician sesión con sign-on único solo deben haber iniciado sesión hace como máximo 15 minutos).
Durante la restauración, cada página muestra su progreso y la API responde 503; los trabajos en segundo plano se pausan. BuggyWuggy carga la copia de seguridad en un esquema separado `bw_restore` primero, la actualiza allí,
desempaqueta los archivos adjuntos junto a los actuales, y luego reemplaza todos los datos en una transacción.
Si algo falla, los datos permanecen como estaban. Los correos, notificaciones y llamadas de webhook que aún estaban pendientes en la copia de seguridad no se envían. Después, todos los usuarios se desloguean y se inician sesión con las cuentas de la copia de seguridad.

Requisitos:

- el usuario de la base de datos puede crear un esquema en la base de datos (es el propietario, como en
  [Preparar la base de datos](#preparing-the-database)); la verificación lo dice cuando no puede;
- espacio libre en el directorio de datos para el zip subido y los archivos adjuntos, que se desempacan junto a los actuales;
- un proxy inverso que permita el subida del zip: las plantillas en
  [docs/reverse-proxy](../../reverse-proxy/) permiten cualquier tamaño y una hora para `/api/v1/admin/restore`
  solo. Actualice su propia configuración del proxy de la misma manera.

Solo los administradores (*Administrar BuggyWuggy*) pueden crear o restaurar una copia de seguridad. La última restauración se muestra en la página y se escribe en el registro del servidor.

## Actualización {#upgrading}

1. Haga una copia de seguridad (ver más arriba).
2. Construya o descargue la nueva `buggywuggy.jar`.
3. Detenga BuggyWuggy, reemplace el jar y vuelva a iniciarlo.

Una nueva versión puede tener nuevas configuraciones. Su archivo de configuración nunca se modifica; para ver todas las configuraciones de la nueva versión, imprima la plantilla con
`java -jar buggywuggy.jar config-template` y compárelas.

Los cambios en la base de datos se aplican automáticamente al iniciar y se registran en la tabla
`flyway_schema_history`. No desinstale la versión anterior del jar después de una actualización que haya modificado la
base de datos; en su lugar, restablezca la copia de seguridad.

### De 1.x a 2.0 {#from-1x-to-20}

La versión 2.0 agrega el seguimiento del tiempo, grupos de personas asignadas, incidencias restringidas, pruebas y procesos (ver las
[notas de lanzamiento](../../release-notes-2.0.md)). La actualización es la misma que cualquier otra: hacer una copia de seguridad,
reemplazar el jar, iniciarla. Una base de datos 1.x primero obtiene las migraciones de su propia versión 1.x, y
luego las de 2.0 (V100 a V109), que:

- dan al rol *Administradores* las nuevas funciones del proyecto *Administrador de presupuestos*, *Ver incidencias restringidas*, *Creador de pruebas* y *Creador de procesos*, en cada plan de permisos;
- añaden los roles vacíos *Administradores de presupuestos*, *Prueba*, *Auditor* y *Propietarios de procesos* con sus permisos en cada esquema (un rol con un nombre así que ya existe se mantiene); en el
  esquema de permisos predeterminado *Administradores de presupuestos*, *Prueba* y *Propietarios de procesos* también pueden
  asignarse incidencias y transitarlas, por lo que pueden realizar los pasos del proceso asignados a su rol;
- añaden los tipos de incidencia *Prueba* y *Proceso* después de *Función*;
- marcan las resoluciones *Corregido* y *Finalizado* como *se cuentan como finalizados* (ver **Administración →
  Resoluciones**);
- dejan cada incidencia existente como estaba: no restringida, en ninguna cola de grupo, sin tiempo.

No se necesita nada más: no hay ajustes nuevos obligatorios, y la interfaz web y las plantillas de correo de 2.0 vienen con el jar. Las plantillas de correo que usted modificó se mantienen; las tres nuevas para procesos comienzan con el texto del jar. Vuelva a 1.x solo restaurando la copia de seguridad.

### Despliegue automático en un servidor de prueba {#automatic-deployment-to-a-test-server}

El flujo de CI (`.forgejo/workflows/ci.yml`) puede instalar cada compilación exitosa de `main` en
un servidor de prueba: después del trabajo `build`, el trabajo `deploy-test` copia el jar mediante SSH y ejecuta
[`deploy/buggywuggy-deploy`](../../../deploy/buggywuggy-deploy) en el servidor con sudo. Ese script:

1. hace una copia de seguridad de la base de datos con `pg_dump` en `/var/backups/buggywuggy/` (solo legible
   para root; se conservan las últimas 10). Si la copia de seguridad falla, se detiene: nada se instala y la
   versión en ejecución sigue funcionando;
2. instala el jar como `/opt/buggywuggy/buggywuggy.jar`, manteniendo el antiguo como
   `buggywuggy.jar.previous`;
3. reinicia el servicio y espera hasta tres minutos hasta que `/actuator/health` reporte `UP`.
   Si no lo hace, vuelve a colocar el jar anterior, reinicia de nuevo, nombra la copia de seguridad del paso 1
   y el trabajo falla.

Los datos en el servidor de prueba se conservan: una nueva versión solo aplica sus migraciones de base de datos, como
en cualquier [actualización](#upgrading). Esas migraciones no se revierten cuando se vuelve a colocar el jar anterior. Si la versión anterior no inicia después de un despliegue fallido, restablezca la copia de seguridad que el registro del trabajo nombra (ver [Base de datos](#database), con el volcado de
`/var/backups/buggywuggy/`).

**El servidor de prueba.** Instale BuggyWuggy como se describe anteriormente (Java 25, PostgreSQL,
[servicio systemd](#running-as-a-service-systemd), opcionalmente un
[proxy inverso](#https-with-a-reverse-proxy)), `curl` y `pg_dump` (paquete
`postgresql-client`, al menos la versión del servidor de base de datos; viene con el
paquete `postgresql`). Luego cree un usuario para los despliegues que solo pueda ejecutar el script de despliegue como root:

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

El script lee el puerto y la configuración de la base de datos (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) desde `/etc/buggywuggy/buggywuggy.env`; lee
ese archivo, pero no lo ejecuta. El servicio, rutas y el número de copias de seguridad a conservar están
al comienzo del script.

**Una clave SSH para el flujo de trabajo.** Cree un par de claves sin contraseña, solo para esto, y permítala para el usuario `deploy` en el servidor de prueba:

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** En la configuración del repositorio, bajo *Actions*:

| Tipo | Nombre | Valor |
|---|---|---|
| Variable | `DEPLOY_HOST` | El nombre del host del servidor de prueba. Sin él, el trabajo `deploy-test` se omite. |
| Variable | `DEPLOY_USER` | Opcional; valor predeterminado `deploy`. |
| Secreto | `DEPLOY_SSH_KEY` | El contenido de `deploy_key` (la clave privada). |
| Secreto | `DEPLOY_KNOWN_HOSTS` | El contenido de `known_hosts`: el trabajo solo se conecta a un servidor con esta clave de host. |

Luego elimine el local `deploy_key`. El runner de Forgejo debe poder alcanzar el servidor de prueba
en el puerto 22. El trabajo se ejecuta solo en los empujes a `main`; las solicitudes de extracción y otras ramas se construyen y prueban, pero no se despliegan.

## Monitoreo {#monitoring}

| URL | Propósito |
|---|---|
| `/actuator/health` | Devuelve `{"status":"UP"}` cuando la aplicación y su base de datos están en buen estado. Úselo para balanceadores de carga y monitoreo. |
| `/actuator/info` | Información básica de la aplicación. |
| `/api/docs` | Documentación interactiva de la API. |
| `/api/openapi` | La descripción OpenAPI de la API REST, para generar clientes de API. |

La aplicación registra en la salida estándar. Con systemd, véalo con `journalctl -u buggywuggy`.

## Solución de problemas {#troubleshooting}

**La aplicación no inicia: "Connection refused" o "password authentication failed".**
Verifique `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` y `BUGGYWUGGY_DB_PASSWORD`, y verifique que
PostgreSQL acepte conexiones desde este host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Habilite la extensión una vez como superusuario (ver [Preparing the database](#preparing-the-database))
y reinicie.

**"BuggyWuggy no inició: falta o está incorrecta una clave para secretos en la base de datos".**
Una clave que encriptó secretos en la base de datos se perdió, o se le dio otra clave (por ejemplo
después de moverse a nuevo hardware o a Kubernetes, o una carpeta de datos perdida). Devuelva la clave original
; el mensaje nombra la variable y el archivo que buscó. No deje que BuggyWuggy cree una
nueva: ver [Keys for secrets](#keys-for-secrets), también para lo que hacer cuando la clave está verdaderamente
perdida.

**"No hay clave … BUGGYWUGGY_SECRETS_GENERATE es falso".**
Una instalación nueva sin claves: génerelas con `java -jar buggywuggy.jar secrets generate`
y dáselas como se describe en [Keys for secrets](#keys-for-secrets).

**No llegan correos.**
Abra **Administración → Correo**. Si dice que enviar correo no está configurado, establezca
`buggywuggy.mail.host` y reinicie. De lo contrario use **Enviar correo de prueba**: un mensaje de error del
servidor de correo se muestra inmediatamente. Los correos que fallaron repetidamente se listan con su error y
pueden enviarse nuevamente. También verifique que los usuarios tengan una dirección de correo, no hayan desactivado las notificaciones
en su perfil, y recuerde que los correos se combinan y se envían después de un minuto de inactividad.

**El registro dice "a template could not be written".**
BuggyWuggy no encontró un archivo de configuración y puede que no lo cree en la ubicación mencionada en el mensaje.
Esto no es peligroso: inicia con los valores predeterminados y las variables de entorno. Cree el archivo usted mismo con `java -jar buggywuggy.jar config-template`, ver
[Configuration file](#configuration-file).

**Mis cambios en el archivo de configuración no tienen efecto.**
Verifique en **Administración → Correo** qué archivo de configuración se usa, que eliminó el `#`
delante de la configuración *y* delante de las claves por encima, que la indentación no cambió,
y que reinició BuggyWuggy. También verifique que la configuración no esté establecida como una variable de entorno
también (para systemd en `/etc/buggywuggy/buggywuggy.env`).

**Una importación falla con "The server refused the access token" o "may not read".**
El token está incorrecto, expirado o carece de acceso de lectura a repositorios o incidencias. Crea uno nuevo en
Forgejo bajo *Configuración → Aplicaciones*, en GitHub bajo *Configuración → Configuración del desarrollador*, o en
GitLab bajo *Preferencias → Tokens de acceso* (alcance `read_api`). Para Jira Cloud, ingrese la
dirección de correo del cuenta que posee el token de API; para un token de acceso personal de Jira, deje
el nombre de usuario vacío. Redmine ignora las claves de API, y los nombres de usuario y contraseñas, hasta que un administrador active
*Habilitar servicio web REST* (*Administración → Configuración → API*). Trac responde "No XML-RPC
interfaz" cuando el plugin TracXMLRPC está faltando o apagado, y "may not read" cuando el
usuario carece del permiso XML_RPC. Para un
repositorio privado el
usuario del token debe poder ver el repositorio; para una organización de GitHub que lo requiere, el
token también debe ser aprobado (o autorizado con SSO por) la organización.

**Una importación parece estar detenida.**
Mire la línea de estado: probablemente está esperando el límite de tasa del origen, y dice hasta
cuándo. Las importaciones de GitHub esperan como máximo una hora a la vez. El registro en la página de importación, o
`journalctl -u buggywuggy`, muestra lo que hizo últimamente.

**Los archivos adjuntos de una importación de GitHub no se copiaron.**
GitHub solo entrega los archivos de repositorios privados a un navegador conectado. Los textos mantienen
los enlaces a los originales; el registro lista cada archivo que no se copió.

**Una importación está "Interrumpida".**
BuggyWuggy se detuvo mientras se ejecutaba la importación. Use **Corre otra vez**: lo ya importado se
omite.

**Perdí el token de configuración.**
Reinicie BuggyWuggy. Mientras no se haya creado un administrador, un nuevo token se escribe en el
registro en cada inicio. Alternativamente establezca `BUGGYWUGGY_SETUP_TOKEN`.

**Iniciar sesión funciona, pero cada cambio falla con "403 Forbidden".**
El navegador debe devolver la cookie `XSRF-TOKEN` como un encabezado. Esto falla cuando un proxy elimina
cookies o encabezados, o cuando BuggyWuggy se alcanza a través de diferentes nombres de host. Asegúrese
que los usuarios siempre usen una URL, y que el proxy pase las cookies sin cambios.

**Los usuarios se desloguean inmediatamente detrás de HTTPS, o no pueden iniciar sesión sobre HTTP plano.**
`BUGGYWUGGY_SECURE_COOKIES=true` solo funciona sobre HTTPS. Use `false` para instalaciones de prueba
sobre HTTP plano.

**"Too many failed login attempts".**
Espere 15 minutos, o que un administrador restablezca la contraseña.
