<!-- source: installation.md 52a4bc3a9d4e690f4e0615386253c05054c60816 machine -->
# Guide d'installation de BuggyWuggy {#buggywuggy-installation-guide}

Ce guide explique comment installer, configurer, exécuter, sauvegarder et mettre à niveau un serveur BuggyWuggy.

> **Statut :** BuggyWuggy est en phase de développement précoce. Il est adapté pour des tests et une utilisation interne limitée. Les versions publiées se trouvent sur la
> [page des versions sur GitHub](https://github.com/LibrePlan/BuggyWuggy/releases) ; vous pouvez également
> le compiler à partir de la source. L'administration est partiellement effectuée via l'API REST (voir
> [Administration](#administration)).

## Contenu {#contents}

1. [Aperçu](#overview)
2. [Exigences](#requirements)
3. [Préparation de la base de données](#preparing-the-database)
4. [Obtention de BuggyWuggy](#getting-buggywuggy)
   - [Téléchargement d'une version](#downloading-a-release)
   - [Construction à partir de la source](#building-from-source)
5. [Configuration](#configuration)
   - [Stockage des pièces jointes](#attachment-storage)
     - [Déplacement des pièces jointes manuellement](#moving-attachments-by-hand)
   - [E-mail](#e-mail)
   - [Tickets à partir d'e-mail](#issues-from-e-mail)
   - [Authentification à deux facteurs](#two-factor-login)
   - [Clés pour les secrets](#keys-for-secrets)
   - [Signalisation unique](#single-sign-on)
6. [Exécution de BuggyWuggy](#running-buggywuggy)
7. [Configuration initiale](#first-time-setup)
8. [Exécution en tant que service (systemd)](#running-as-a-service-systemd)
9. [HTTPS avec un proxy inverse](#https-with-a-reverse-proxy)
10. [Exécution dans un conteneur](#running-in-a-container)
    - [Exécution sur Kubernetes](#running-on-kubernetes)
11. [Administration](#administration)
    - [Stockage](#storage)
    - [Langues](#languages)
    - [Importation depuis d'autres traqueurs](#importing-from-other-trackers)
    - [Projets d'exemple](#example-projects)
    - [Dons](#donation)
12. [Sauvegarde et restauration](#backup-and-restore)
13. [Mise à jour](#upgrading)
    - [Déploiement automatique sur un serveur de test](#automatic-deployment-to-a-test-server)
14. [Surveillance](#monitoring)
15. [Dépannage](#troubleshooting)

## Aperçu {#overview}

BuggyWuggy est une seule application Java (un seul fichier `.jar`) qui contient à la fois le serveur et
l'interface web. Elle stocke ses données dans PostgreSQL, et les fichiers joints aux tickets dans un répertoire de données sur le disque. Elle n'a besoin d'aucun autre service : aucun moteur de recherche, aucune file d'attente de messages et aucun cache.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- Le schéma de la base de données est créé et mis à jour automatiquement lors du démarrage de l'application.
- La recherche utilise la recherche plein texte intégrée à PostgreSQL. Il n'existe aucun index séparé à reconstruire.
- Les sessions de connexion sont stockées dans PostgreSQL. Un redémarrage ne déconnecte pas les utilisateurs, et plusieurs instances peuvent partager une seule base de données.

## Exigences {#requirements}

| Composant | Version | Notes |
|---|---|---|
| Java | 25 | Uniquement un environnement Java est nécessaire pour *lancer* BuggyWuggy ; la compilation nécessite également le JDK. |
| PostgreSQL | 16 ou plus récent | L'extension `pg_trgm` doit être disponible (elle fait partie des paquets standard de PostgreSQL). |
| Système d'exploitation | Tout système qui exécute Java 25 | Ces instructions utilisent Linux. |
| Mémoire | 1 GB de RAM pour l'application | Plus pour les installations importantes. |

Pour **compiler** à partir de la source, vous avez également besoin de Git et d'accès à Internet. Maven et Node.js n'ont pas besoin d'être installés : le wrapper Maven inclus (`./mvnw`) télécharge Maven, et la compilation télécharge sa propre copie de Node.js pour l'interface web.

## Préparation de la base de données {#preparing-the-database}

Créez un utilisateur de base de données et une base de données appartenant à cet utilisateur. Choisissez votre propre mot de passe :

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

BuggyWuggy crée toutes les tables lui-même lors du premier démarrage. Il active également l'extension `pg_trgm`.
Si l'utilisateur de la base de données n'est pas autorisé à créer des extensions, activez-la une fois en tant qu'utilisateur superutilisateur :

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Essayez-le avec Docker {#trying-it-out-with-docker}

Pour un test rapide, vous pouvez démarrer PostgreSQL avec Docker. Le dépôt contient un
`compose.yaml` qui démarre PostgreSQL 16 avec un utilisateur, un mot de passe et une base de données tous configurés à
`buggywuggy` :

```sh
docker compose up -d
```

Ne utilisez pas ces identifiants par défaut en production.

## Obtenir BuggyWuggy {#getting-buggywuggy}

BuggyWuggy est un seul fichier, `buggywuggy.jar`. Téléchargez-le à partir d'une version publiée, ou construisez-le vous-même.

### Téléchargement d'une version {#downloading-a-release}

Chaque version est publiée sur la
[page des versions sur GitHub](https://github.com/LibrePlan/BuggyWuggy/releases). Une version contient :

| Fichier | Contenu |
|---|---|
| `buggywuggy-<version>.jar` | BuggyWuggy lui-même : serveur et interface web. |
| `buggywuggy-<version>.jar.sha256` | Le contrôle d'intégrité SHA-256 du jar. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | Les SBOM (CycloneDX) : les bibliothèques du serveur et de l'interface web. |

Téléchargez le jar et son contrôle d'intégrité, vérifiez le jar, puis installez-le sous son nom habituel :

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Chaque version est construite et testée à partir de son balisage de version (`v<version>`) dans le dépôt, donc son
code source est ce balisage.

### Construction à partir de la source {#building-from-source}

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

Le résultat est un seul fichier : `server/target/buggywuggy.jar`. Copiez-le sur le serveur, par exemple vers `/opt/buggywuggy/buggywuggy.jar`.

L'exécution des tests (`./mvnw package` sans `-DskipTests`) nécessite également Docker, car les tests démarrent leur propre conteneur PostgreSQL. Voir le README pour exécuter les tests sans Docker.

## Configuration {#configuration}

BuggyWuggy est configuré avec des variables d'environnement ou un [fichier de configuration](#configuration-file) :

| Variable | Valeur par défaut | Description |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | URL JDBC de la base de données. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Utilisateur de la base de données. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Mot de passe de la base de données. **Toujours définir cette valeur en production.** |
| `BUGGYWUGGY_PORT` | `8080` | Port HTTP sur lequel l'application écoute. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Durée pendant laquelle une connexion inactive reste valide, par exemple `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Définir sur `true` lorsque les utilisateurs accèdent à BuggyWuggy via HTTPS (recommandé). Le cookie de session est alors uniquement envoyé via HTTPS. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(aléatoire, écrit dans le journal)* | Jeton fixe pour la première configuration. Utile pour les installations automatisées. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relatif au répertoire de travail) | Répertoire pour les fichiers joints (sauf s'ils sont [stockés en S3](#attachment-storage)), les sauvegardes téléchargées et, sauf indication contraire, les [clés des secrets](#keys-for-secrets). Il est créé s'il est nécessaire et doit être accessible en écriture par BuggyWuggy. Utilisez un chemin absolu en production, par exemple `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | Emplacement où sont stockés les fichiers joints : `file` (dans le répertoire de données) ou `s3` (dans un stockage d'objets compatible S3) ; voir [Stockage des fichiers joints](#attachment-storage). |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Taille maximale d'un fichier pouvant être joint, par exemple `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Taille maximale totale des fichiers dans un seul téléchargement. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Où les utilisateurs obtiennent le code source, affiché sous **Aide → À propos**. L'AGPL exige de proposer le code source de la version que vous exécutez : pointez vers votre propre dépôt si vous avez modifié BuggyWuggy. |
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Le nombre maximal de tickets qu'une liste de tickets peut avoir en format PDF ou ODT ; voir [Rapports](#reports). |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Le nombre maximal d'entrées de temps qu'un rapport de temps peut avoir. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Avec la signalisation unique : qui peut se connecter avec un mot de passe (`all`, `system-admins`, `none`) ; voir [Signalisation unique](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true` : chaque utilisateur se connecte avec un code provenant d'une application d'authentification en plus du mot de passe ; voir [Authentification à deux facteurs](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | Le nom affiché par les applications d'authentification avec le code, par exemple `BuggyWuggy ACME` lorsque les utilisateurs ont plusieurs installations. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`, `BUGGYWUGGY_STORAGE_KEY` | *(les fichiers dans `<data directory>/secrets/`)* | Les clés des secrets dans la base de données, en Base64 ; voir [Clés des secrets](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Créer une clé manquante des secrets lorsqu'elle ne cause pas de perte de données (une nouvelle installation). Définir sur `false` lorsque le disque n'est pas conservé, par exemple sur [Kubernetes](#running-on-kubernetes) ; BuggyWuggy ne démarre alors pas sans les clés. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Écrire un [modèle de fichier de configuration](#configuration-file) lors du premier démarrage s'il n'existe pas. Définir sur `false` dans les conteneurs. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Télécharger le comic xkcd du texte de don sur la page de connexion une seule fois depuis imgs.xkcd.com (voir [Don](#donation)). `false` : BuggyWuggy ne contacte jamais xkcd.com, et la page de connexion affiche uniquement l'attribution du comic. |
| `BUGGYWUGGY_DONATION_SITE` | `https://donate.buggywuggy.org` | Le site de don : son `/start` transfère le navigateur vers Open Collective, et `/codes/<reference>` contient les codes de don signés (voir [Don](#donation)). |
| `BUGGYWUGGY_DONATION_CODE_FETCH` | `true` | Récupérer le code de don d'un don lancé par un administrateur directement depuis le site de don. `false` : BuggyWuggy ne contacte jamais le site de don ; entrez le code manuellement. |
| `BUGGYWUGGY_SUPPORT_ADDRESS` | `sales@coderial.com` | Où **Aide → Support et formation** envoie les demandes de services payants et de formations (Coderial BV). |

**Valeurs provenant de fichiers (`_FILE`).** Toute variable `BUGGYWUGGY_…` peut également être donnée sous le même nom avec `_FILE` : le chemin d'un fichier contenant la valeur, par exemple un secret monté Kubernetes ou Docker. Par exemple `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Une ligne de saut à la fin du fichier est ignorée. Cela permet de garder les mots de passe hors de l'environnement du processus et hors de `docker inspect`. Lorsque les deux `BUGGYWUGGY_X` et `BUGGYWUGGY_X_FILE` sont définis, `BUGGYWUGGY_X` est utilisé et le journal avertit ; un `_FILE` qui ne peut pas être lu arrête BuggyWuggy au démarrage. (Le propre `spring.config.import=configtree:/run/secrets/` de Spring Boot fonctionne également.)

Puisque BuggyWuggy est une application Spring Boot, toute configuration standard Spring Boot peut également être donnée comme variable d'environnement. Une qui est utile derrière un proxy inverse :

| Variable | Valeur recommandée | Description |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Faites confiance aux en-têtes `X-Forwarded-*` de votre proxy inverse, afin que l'application connaisse le schéma d'origine (HTTPS) et l'hôte. Ne définissez cette valeur que lorsque BuggyWuggy peut **uniquement** être atteint via le proxy. |

La protection de connexion est intégrée : après 5 tentatives de connexion échouées pour le même nom d'utilisateur depuis la même adresse, les tentatives suivantes sont refusées pendant 15 minutes, ainsi que toutes les connexions depuis une adresse avec 50 tentatives échouées pour n'importe quel nom d'utilisateur (paramètres `buggywuggy.security.login-throttle.*`).
Derrière un proxy inverse, cela dépend du proxy qui transmet l'adresse réelle du client ; voir [HTTPS avec un proxy inverse](#https-with-a-reverse-proxy).

### Fichier de configuration {#configuration-file}

Au lieu des variables d'environnement, vous pouvez utiliser un fichier de configuration en YAML. Chaque paramètre a
un nom dans le fichier. BuggyWuggy lit le fichier depuis l'un de ces emplacements :

- un emplacement que vous donnez avec `--spring.config.additional-location=file:<path>` ou la
  variable d'environnement `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, par exemple
  `/etc/buggywuggy/application.yml` ;
- sinon `config/application.yml` ou `application.yml` dans le répertoire de travail (le
  répertoire depuis lequel BuggyWuggy est lancé).

**Modèle.** Lorsque BuggyWuggy démarre et ne trouve aucun fichier de configuration, il en écrit un avec chaque
paramètre, sa valeur par défaut et une explication, tous commentés. Il va à l'emplacement
donné avec `--spring.config.additional-location` s'il y en a un (précédez l'emplacement avec
`optional:`, comme dans `optional:file:/etc/buggywuggy/application.yml`, afin que BuggyWuggy puisse démarrer
alors que le fichier n'existe pas encore), sinon à `config/application.yml` dans le répertoire de travail.
Le journal indique le nom du fichier. Il est lisible uniquement par son propriétaire et son groupe, et un fichier existant n'est jamais écrasé. Lorsque BuggyWuggy ne peut pas écrire là, par exemple sous
systemd (voir ci-dessous), le journal le mentionne et BuggyWuggy démarre normalement. Vous pouvez toujours imprimer le
modèle vous-même, sans lancer BuggyWuggy :

```sh
java -jar buggywuggy.jar config-template > application.yml
```

Pour modifier un paramètre, supprimez le `#` qui précède celui-ci et celui des clés auxquelles il appartient,
gardez l'indentation, et redémarrez BuggyWuggy. Les lignes commençant par `##` sont des explications. Définissez
`BUGGYWUGGY_CONFIG_GENERATE=false` pour empêcher BuggyWuggy d'écrire le modèle.

**Quel fichier est utilisé.** **Administration → Courriel** affiche le fichier de configuration que BuggyWuggy
a réellement lu, sous *Fichier de configuration*.

**Fichier ou variable d'environnement.** Définissez chaque paramètre dans un seul endroit : dans le fichier ou en tant que
variable d'environnement, pas les deux. Lorsqu'un paramètre est présent dans les deux endroits, celui qui est utilisé diffère selon le paramètre.

Exemple :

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

Le fichier contient des mots de passe : faites-en en sorte qu'il soit lisible uniquement par root et le groupe `buggywuggy`
(`chmod 640`, `chown root:buggywuggy`).

**Urgence de TaskWarrior.** Les coefficients du calcul d'urgence sont définis sous
`buggywuggy.taskwarrior.urgency` ; voir [Urgence de TaskWarrior](taskwarrior.md#configuration).

### Stockage des pièces jointes {#attachment-storage}

Par défaut, les fichiers joints sont stockés dans le répertoire de données, sous `attachments/`. Ils peuvent
être stockés dans un bucket d'un objet de stockage compatible S3 à la place : AWS S3, ou un autre service
avec l'API S3, auto-hébergé ou non (les tests s'exécutent contre
[Garage](https://garagehq.deuxfleurs.fr)). Utilisez le stockage d'objets lorsque le serveur n'a pas
de disque persistant propre (une plateforme de conteneurs), ou pour garder de grandes pièces jointes hors du
disque du serveur. La base de données reste en PostgreSQL dans tous les cas.

| Paramètre | Variable d'environnement | Défaut | Description |
|---|---|---|---|
| `buggywuggy.attachment-storage.type` | `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | `file`: dans `<data directory>/attachments/`. `s3`: dans le bucket ci-dessous. |
| `buggywuggy.attachment-storage.s3.bucket` | `BUGGYWUGGY_S3_BUCKET` | *(aucun)* | Le bucket. Il doit exister ; BuggyWuggy ne le crée pas. |
| `buggywuggy.attachment-storage.s3.prefix` | `BUGGYWUGGY_S3_PREFIX` | `attachments/` | Mettez devant chaque nom d'objet, afin que le bucket puisse contenir d'autres choses également. Peut être vide. |
| `buggywuggy.attachment-storage.s3.endpoint` | `BUGGYWUGGY_S3_ENDPOINT` | *(AWS S3)* | L'adresse d'un service compatible S3, par exemple `https://s3.example.org`. |
| `buggywuggy.attachment-storage.s3.region` | `BUGGYWUGGY_S3_REGION` | *(voir ci-dessous)* | La région, par exemple `eu-central-1`. Les services auto-hébergés ont généralement un nom fixe, comme `garage` pour Garage. |
| `buggywuggy.attachment-storage.s3.path-style-access` | `BUGGYWUGGY_S3_PATH_STYLE_ACCESS` | `false` | `true`: adressez le bucket comme `<endpoint>/<bucket>` au lieu de `<bucket>.<endpoint>`. La plupart des services auto-hébergés nécessitent `true`. |
| `buggywuggy.attachment-storage.s3.access-key-id` | `BUGGYWUGGY_S3_ACCESS_KEY_ID` | *(voir ci-dessous)* | La clé d'accès. |
| `buggywuggy.attachment-storage.s3.secret-access-key` | `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` | *(voir ci-dessous)* | Le secret de la clé d'accès. Il est préférable de le fournir sous forme de fichier avec `BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE` (voir [Configuration](#configuration)). |
| `buggywuggy.backup.s3-prefix` | `BUGGYWUGGY_S3_RESTORE_PREFIX` | `restore/` | L'endroit où un sauvegarde téléchargée attend jusqu'à ce qu'elle soit restaurée, dans le même bucket ; voir [À partir de l'interface web](#from-the-web-interface). |

Les paramètres laissés vides retombent sur les valeurs par défaut du SDK AWS, donc les variables d'environnement standard fonctionnent également : `AWS_ACCESS_KEY_ID` et `AWS_SECRET_ACCESS_KEY`,
`AWS_REGION`, et `AWS_ENDPOINT_URL_S3` (ou `AWS_ENDPOINT_URL`) pour l'endpoint. Sans
identifiants dans les paramètres ou l'environnement, le SDK tente également le profil AWS
(`~/.aws/credentials`) et le rôle d'une instance EC2, tâche ECS ou pod EKS. Sans région
nulle part, `us-east-1` est utilisé.

Pour AWS S3, avec les identifiants d'un rôle d'instance :

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: acme-buggywuggy
      region: eu-central-1
```

Pour un service auto-hébergé :

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: buggywuggy
      endpoint: https://s3.example.org
      region: garage
      path-style-access: true
      access-key-id: the-access-key-id
      secret-access-key: the-secret-access-key
```

BuggyWuggy vérifie au démarrage qu'il peut atteindre le bucket avec ces paramètres, et s'arrête avec
un message indiquant ce qui ne va pas lorsqu'il ne peut pas (aucun tel bucket, accès refusé, région incorrecte).

**À partir de l'interface web.** Les paramètres S3 peuvent également être entrés sous
**Administration → Stockage**, et les pièces jointes déplacées là depuis le répertoire de données (et
en arrière) pendant que BuggyWuggy continue de fonctionner ; voir [Stockage](#storage). Un paramètre donné dans le
fichier de configuration ou en tant que variable d'environnement remplace la page, et lorsque
`buggywuggy.attachment-storage.type` (`BUGGYWUGGY_ATTACHMENT_STORAGE`) est défini, la page ne
déplace pas les pièces jointes : dans ce cas, déplacez-les [manuellement](#moving-attachments-by-hand).

**Le bucket.** Gardez-le privé : BuggyWuggy sert chaque fichier lui-même, après avoir vérifié que l'utilisateur peut voir le ticket. La clé d'accès nécessite ces autorisations sur le bucket (en termes d'IAM AWS) : `s3:ListBucket` (pour le test au démarrage ; sans cela, un fichier manquant lit comme "accès refusé" plutôt que "non trouvé"), et `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject` et
`s3:AbortMultipartUpload` sur les objets sous le préfixe. Les fichiers plus grands que 8 Mo sont téléchargés
en parties ; lorsqu'un téléchargement s'interrompt, BuggyWuggy l'abandonne, mais une règle de cycle de vie qui supprime les téléchargements multipart incomplets après un jour ou deux est une bonne protection contre les restes après un
crash.

**Le répertoire de données est toujours nécessaire** avec le stockage d'objets, pour les
[clefs des secrets](#keys-for-secrets) dans `secrets/` sauf si elles sont fournies en tant que variables, et en tant que
cache. Sur une plateforme sans disque persistant, fournissez les clefs en tant que variables (voir
[Exécution sur Kubernetes](#running-on-kubernetes)).

#### Déplacement des pièces jointes manuellement {#moving-attachments-by-hand}

Lorsque le type de stockage est défini dans le fichier de configuration ou l'environnement (comme sur Kubernetes),
ou pour déplacer vers un autre bucket : les objets ont les mêmes noms que les fichiers sous
`<data directory>/attachments/` (`<prefix><xx>/<key>`), donc une copie suffit. Arrêtez
BuggyWuggy, copiez les fichiers, changez le paramètre et redémarrez-le, par exemple :

```sh
sudo systemctl stop buggywuggy
aws s3 sync /var/lib/buggywuggy/attachments/ s3://acme-buggywuggy/attachments/
# set BUGGYWUGGY_ATTACHMENT_STORAGE=s3 and the bucket settings, then:
sudo systemctl start buggywuggy
```

Ajoutez `--endpoint-url https://s3.example.org` pour un service autre qu'AWS S3 (`rclone sync`
fonctionne également). Le déplacement inverse fonctionne de la même manière, dans l'autre sens. Ensuite, exécutez **Vérifier les
pièces jointes** sous **Administration → Stockage** : cela liste toutes les pièces jointes manquantes
dans le nouveau lieu. En alternative, faites une [sauvegarde](#from-the-web-interface) avant de basculer
et restaurez-la par la suite.

### Courriel {#e-mail}

BuggyWuggy envoie des notifications par courriel concernant les tickets (voir le
[Guide de l'utilisateur](user-guide.md#e-mail-notifications)). Sans `buggywuggy.mail.host`, aucun courriel n'est
envoyé. Les paramètres, dans le fichier de configuration ou en tant que variables d'environnement :

| Paramètre | Variable d'environnement | Valeur par défaut | Description |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | L'adresse où les utilisateurs ouvrent BuggyWuggy. Les liens dans les courriels pointent ici. **Définissez ceci lorsque vous utilisez le courriel.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(vide : aucun courriel)* | Serveur SMTP. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | Port SMTP : généralement 587 avec `starttls`, 465 avec `ssl`, 25 pour un relais local. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (obligatoire, non optionnel), `ssl` ou `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(vide : aucun login)* | Login SMTP. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | Mot de passe SMTP. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Expéditeur des courriels. Beaucoup de serveurs de courriel ne acceptent que leurs propres adresses ici. |
| `buggywuggy.mail.quiet-period` | | `60s` | Les changements apportés par une seule personne à un seul ticket sont combinés en un seul courriel une fois que rien ne s'est produit pendant cette durée… |
| `buggywuggy.mail.max-delay` | | `5m` | …mais un courriel n'est jamais retenu plus longtemps que cela. |
| `buggywuggy.mail.max-attempts` | | `8` | Les tentatives d'envoi d'un courriel avant qu'il ne soit considéré comme ayant échoué. Le délai d'attente double après chaque tentative (1, 2, 4 … minutes, au maximum une heure). |
| `buggywuggy.mail.retention` | | `30d` | Les courriels envoyés et ayant échoué sont conservés pendant cette durée, puis supprimés. |
| `buggywuggy.mail.timeout` | | `30s` | Délai d'expiration pour la connexion et la communication avec le serveur de courriel. |
| `buggywuggy.mail.poll-interval` | | `10s` | Fréquence à laquelle les notifications en attente et les courriels sont traités. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | Quand les anciens courriels sont supprimés (cron : seconde, minute, heure, jour, mois, jour de la semaine). |

Les courriels sont d'abord stockés dans la base de données, puis envoyés par un travail en arrière-plan, donc un serveur de courriel
qui est hors ligne ne ralentit pas BuggyWuggy, et aucun courriel n'est perdu lors d'un redémarrage. Plusieurs
instances de BuggyWuggy peuvent partager une seule base de données ; chaque courriel est envoyé une seule fois.

Après avoir modifié les paramètres, redémarrez BuggyWuggy et utilisez **Envoyer un courriel de test** sur la
page **Administration → Courriel**.

### Tickets provenant du courriel {#issues-from-e-mail}

BuggyWuggy peut lire des boîtes de réception via IMAP et créer un **ticket non assigné** pour chaque courriel, dans le projet associé à cette boîte de réception. Il peut y avoir plusieurs boîtes de réception, chacune pour un projet (par exemple `support@` dans SUP et `feedback@` dans FEEDBACK) ; elles sont vérifiées les unes après les autres, et une boîte de réception qui ne peut être atteinte ne bloque pas les autres. Elles sont configurées uniquement dans le fichier de configuration ; **Administration → Courriel** les affiche, avec la dernière vérification, les erreurs et les 50 derniers courriels traités.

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

| Paramètre (par boîte de réception) | Valeur par défaut | Description |
|---|---|---|
| `name` | | Un nom de votre choix, pour le journal et l'aperçu. Doit être unique. |
| `host`, `port` | `993` | Serveur IMAP. |
| `security` | `ssl` | `ssl` (port 993), `starttls` (port 143, requis) ou `none`. |
| `username`, `password` | | Identifiant IMAP. |
| `folder` | `INBOX` | Le dossier à lire. |
| `processed-folder` | `Processed` | Où les courriels traités sont déplacés. Créé s'il n'existe pas. |
| `spam-folder` | `Spam` | Où les courriels refusés sont déplacés. Créé s'il n'existe pas. |
| `project` | | La clé du projet dans lequel les tickets sont créés. |
| `issue-type` | `Task` | Le type de ticket des nouveaux tickets. |
| `accept` | `anyone` | `anyone`, ou `donor-proof` : uniquement les courriels avec une preuve valide d'expéditeur, comme **Aide → Envoyer des commentaires** l'envoie ; les autres courriels sont considérés comme du spam. |
| `address` | le nom d'utilisateur, s'il s'agit d'une adresse e-mail | Où les réponses reviennent : le champ Reply-To des commentaires externes. |
| `max-attachment-size` | `10MB` | Les fichiers plus volumineux sont ignorés (le texte indique lesquels). |
| `timeout` | `30s` | Délai d'attente pour le serveur IMAP. |

`buggywuggy.inbound-mail.poll-interval` (par défaut `2m`) définit la fréquence à laquelle les boîtes de réception sont vérifiées.
Plusieurs instances de BuggyWuggy partageant la même base de données ne créent jamais deux tickets pour un même courriel, mais ne lisent que l'une d'entre elles.

**Ce qui devient d'un courriel.** Le sujet devient le résumé, et le **texte entier** la désignation des marchandises, afin qu'aucune information ne soit perdue : le texte brut est conservé tel qu'il a été écrit (les caractères Markdown sont échappés), un courriel uniquement en HTML est converti en texte, et en dessous figure l'expéditeur et la date. Les fichiers deviennent des pièces jointes. L'expéditeur devient l'auteur du ticket : un compte existant avec cette adresse e-mail, ou un espace réservé inactif portant le nom de l'adresse, afin que vous puissiez voir qui c'était. Les courriels provenant du formulaire de retour obtiennent le type de ticket du retour (*Bug* ou *Feature*) et l'étiquette `feedback`. Les courriels sont **jamais supprimés** : après traitement, ils sont déplacés vers le dossier traité.

**Courriels qui ne sont pas des tickets.** Les courriels automatiques (réponses hors bureau, listes de diffusion, courriels avec `Auto-Submitted`) et les courriels provenant de l'adresse de la boîte de réception elle-même sont ignorés, afin que BuggyWuggy ne puisse pas créer de boucle de courriel. Avec `accept: donor-proof`, les courriels sans preuve valide d'expéditeur non expirée sont considérés comme du spam : ils sont déplacés vers le dossier spam et enregistrés comme `spam from … removed`. Chaque courriel est traité une seule fois (par son Message-ID), même si le déplacement a échoué ; un courriel non traitable reste dans le dossier et est à nouveau tenté lors de la prochaine vérification.

**Répondre par courriel.** Sur un ticket provenant d'un courriel, un commentaire est **interne** par défaut : seuls les utilisateurs de BuggyWuggy peuvent le voir. Choisissez **Répondre à …** au-dessus du champ de commentaire pour le rendre **externe** : il est alors également envoyé à l'expéditeur, en tant que réponse au courriel original, avec le `address` de la boîte de réception comme Reply-To. Les commentaires externes sont marqués *Envoyé par courriel* ; modifier un commentaire ultérieurement ne l'envoie pas à nouveau. L'envoi nécessite le serveur de courriel de la section précédente.

**Réponses.** Lorsque l'expéditeur répond, la réponse devient un commentaire sur le même ticket, affiché indenté juste en dessous du commentaire externe auquel elle répond (marqué *Réponse par courriel*). Une réponse est reconnue par le Message-ID du courriel auquel elle répond (In-Reply-To / References), ou par la clé du ticket dans le sujet (`[SUP-12]`), et uniquement si elle provient de l'expéditeur du ticket ; un courriel provenant de quelqu'un d'autre devient un nouveau ticket. Les réponses n'ont pas besoin de preuve d'expéditeur : elles répondent à un courriel de notre part. Le texte cité dans la réponse (à partir de "Sur … a écrit :" ou similaire, ou `>` lignes à la fin) est conservé séparément, sous **Afficher le texte cité**. Les fichiers deviennent des pièces jointes du ticket. **Une réponse à un ticket fermé le rouvre.**

**Nouveau ticket à partir d'une réponse.** Lorsqu'une réponse soulève quelque chose de nouveau, **Nouveau ticket à partir de cette réponse** dans le menu du commentaire crée un ticket à part, avec un résumé, un projet, un type et une désignation des marchandises à remplir. L'expéditeur devient son auteur du ticket et son contact e-mail, il obtient les fichiers de la réponse, et les deux tickets sont liés (*séparé en* / *séparé de*). En tant que **copie**, la réponse reste, marquée *Séparée en …* ; **déplacée**, la réponse et ses fichiers quittent le ticket original, qui obtient l'autorisation de supprimer tous les commentaires.

Tout cela est enregistré sous `org.buggywuggy.inbound-mail` :

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Authentification à deux facteurs {#two-factor-login}

Avec `BUGGYWUGGY_TWO_FACTOR=true` (ou `buggywuggy.security.two-factor.enabled: true` dans le
fichier de configuration), chaque utilisateur se connecte avec un deuxième facteur : après le mot de passe, un code à 6 chiffres
provenant d'une application d'authentification sur leur téléphone (TOTP, RFC 6238), tel que Aegis, FreeOTP, Google
Authenticator ou Microsoft Authenticator. Cela s'applique à tous les utilisateurs, y compris les administrateurs.

- **Mise en place.** Un utilisateur qui n'a pas encore de deuxième facteur passe par un assistant juste après le
  mot de passe lors de la prochaine connexion : scanner le code QR avec l'application, entrer le code affiché par l'application pour
  vérifier qu'il fonctionne, et sauvegarder les 10 **codes de récupération**. Chaque code de récupération permet une connexion
  à la place d'un code de l'application, lorsque le téléphone n'est pas disponible. Ils ne sont affichés qu'à ce moment-là ; BuggyWuggy conserve uniquement leurs hachages.
- **Activer** cela termine toutes les connexions effectuées sans un deuxième facteur : les utilisateurs se reconnectent, et
  passent à nouveau par l'assistant. Désactiver à nouveau conserve les deuxième facteurs des utilisateurs ; ils sont à nouveau utilisés
  lorsqu'il est réactivé.
- **Téléphone perdu.** Un administrateur ouvre l'utilisateur sous **Administration → Utilisateurs** et
  clique sur **Réinitialiser l'authentification à deux facteurs**. Cela supprime le secret et les codes de récupération et déconnecte
  l'utilisateur partout ; la prochaine connexion relance l'assistant. Seuls les administrateurs du système peuvent le réinitialiser pour un administrateur du système. Lorsque le dernier administrateur du système a perdu à la fois le téléphone et les codes de récupération, supprimez le deuxième facteur dans la base de données :
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (et de même pour `user_recovery_code`).
- **Horloge.** Les codes dépendent de l'heure : assurez-vous que l'horloge du serveur est synchronisée (NTP, par exemple
  `timedatectl set-ntp true`). Les codes des 30 secondes avant ou après sont également acceptés ; chaque
  code ne fonctionne qu'une seule fois.
- **Codes incorrects** comptent comme des connexions échouées (voir la protection de connexion ci-dessus) : après 5, l'utilisateur
  doit attendre 15 minutes et recommencer avec le mot de passe. Une connexion attend au maximum 5 minutes
  pour le code.
- **La clé.** Les secrets sont stockés chiffrés dans la base de données (AES-256-GCM), avec la
  clé d'authentification à deux facteurs ; voir [Clés pour les secrets](#keys-for-secrets). Sauvegardez-la ; sans elle, chaque utilisateur
  doit à nouveau configurer l'authentification à deux facteurs, après que l'administrateur ait réinitialisé la sienne.
- **Scripts et l'API REST** se connectent comme l'interface web (`POST /api/v1/auth/login`, puis
  `POST /api/v1/auth/two-factor` avec `{"code": "123456"}`), donc avec l'authentification à deux facteurs activée,
  les scripts non surveillés ne peuvent pas se connecter.
- **Signalisation unique** ne demande pas ce deuxième facteur ; imposez l'authentification à deux facteurs (MFA) auprès du fournisseur d'identité.

### Clés pour les secrets {#keys-for-secrets}

Certains secrets sont stockés chiffrés dans la base de données (AES-256-GCM), afin qu'une copie de la base de données,
comme une sauvegarde, ne les révèle pas. Chaque type a sa propre clé de 32 octets aléatoires :

| Clé | Chiffre | Variable | Fichier dans `<data directory>/secrets/` |
|---|---|---|---|
| Authentification à deux facteurs | Les secrets de [l'authentification à deux facteurs](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Boucliers Web | Les secrets qui signent les appels de [boucliers Web](#webhooks) | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| Serveur AI | La clé API du serveur AI | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |
| Stockage | L'ensemble de secrets S3 sous [Administration → Stockage](#storage) | `BUGGYWUGGY_STORAGE_KEY` | `storage.key` |
| Import | Le jeton d'une [migration de serveur](#a-whole-server), pendant qu'il est conservé | `BUGGYWUGGY_IMPORT_KEY` | `import.key` |

BuggyWuggy prend chaque clé depuis le premier de ces endroits qui la possède :

1. la variable, avec la clé en Base64 (44 caractères) ;
2. la variable avec `_FILE`, par exemple `BUGGYWUGGY_TWO_FACTOR_KEY_FILE` : le chemin d'un fichier contenant
   la clé, soit les 32 octets eux-mêmes ou du texte Base64 ;
3. le fichier dans `<data directory>/secrets/`.

Une valeur qui est définie mais non utilisable (pas de Base64, pas 32 octets, un fichier illisible) arrête
BuggyWuggy au démarrage ; il ne recule jamais vers l'endroit suivant. **Administration → Sauvegarde**
montre d'où provient chaque clé, jamais la clé elle-même.

**Une nouvelle installation** obtient ses clés dans `<data directory>/secrets/` au premier démarrage,
lisible uniquement pour l'utilisateur BuggyWuggy. Avec `BUGGYWUGGY_SECRETS_GENERATE=false` ce n'est pas le cas :
alors les clés doivent être fournies, et BuggyWuggy ne démarre pas sans elles. Les clés de stockage et
d'import sont l'exception : elles sont venues plus tard, donc sans elles BuggyWuggy démarre quand même (une
installation qui est mise à niveau avec trois clés continue de fonctionner). Sans la clé de stockage, seul le secret S3
ne peut être défini sur la page **Administration → Stockage** ; donnez le secret comme
`BUGGYWUGGY_S3_SECRET_ACCESS_KEY` alors, ou ajoutez la clé. Sans la clé d'import, le jeton d'une
migration de serveur est conservé en mémoire uniquement, donc il est demandé à nouveau après un redémarrage.

**Une clé manquante ou modifiée arrête BuggyWuggy.** BuggyWuggy enregistre une empreinte digitale (SHA-256) de
chaque clé dans la base de données. Lorsqu'une clé est plus tard manquante ou différente, ou lorsque la base de données contient
des secrets mais que la clé qui les a chiffrés est perdue, BuggyWuggy ne démarre pas, et le journal indique
quelle clé et où elle a été recherchée. Il ne génère jamais une nouvelle clé dans ce cas : les secrets chiffrés
avec l'ancienne seraient perdus. Restituez la clé originale (à partir d'une sauvegarde du répertoire `secrets`
ou du Secret Kubernetes). Seulement si elle est vraiment perdue : supprimez les secrets qu'elle a chiffrés et l'empreinte digitale enregistrée, puis redémarrez, par exemple pour la clé d'authentification à deux facteurs :

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(pour la clé de boucliers Web : `update webhook set active = false, secret_encrypted = ''::bytea;` et
attribuez à chaque bouclier Web un nouveau secret ; pour la clé du serveur AI : `delete from application_setting where
key = 'ai-server.api-key';` et saisissez à nouveau la clé API ; pour la clé de stockage : `delete from
application_setting where key = 'storage.s3.secret';` et saisissez à nouveau le secret S3 ; pour la clé d'import : `update import_migration set token_encrypted = null;` et saisissez à nouveau les jetons des
migrations de serveur en cours).

**Génération des clés** sans démarrer BuggyWuggy, par exemple pour Kubernetes :

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

Le premier écrit `two-factor.key`, `webhook.key`, `ai-server.key`, `storage.key` et `import.key` dans `bw-secrets/`
(ne remplaçant jamais un fichier) ; le second imprime `BUGGYWUGGY_TWO_FACTOR_KEY=…` lignes à la place.

**Déplacement d'une installation** vers un autre endroit, comme Kubernetes, sans perdre les connexions d'authentification à deux facteurs, les secrets des boucliers Web et la clé API du serveur AI : sur l'ancien serveur, en tant qu'utilisateur BuggyWuggy
et avec son environnement, imprimez les clés qu'il utilise maintenant :

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Conservez les clés séparément des sauvegardes de la base de données, lisibles uniquement par ceux qui gèrent
BuggyWuggy.

### Signalisation unique {#single-sign-on}

BuggyWuggy peut permettre aux utilisateurs de se connecter via un fournisseur d'identité OpenID Connect, tel que
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab ou Forgejo, en créant éventuellement des comptes et en synchronisant les groupes. Il est configuré dans le fichier de configuration ; voir
[docs/single-sign-on.md](single-sign-on.md) pour toutes les configurations, exemples par fournisseur et
dépannage.

## Exécuter BuggyWuggy {#running-buggywuggy}

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

À la première démarrage, le schéma de la base de données est créé, et un [fichier de configuration](#configuration-file)
modèle est écrit à `config/application.yml` dans le répertoire de travail. Lorsque le journal affiche
`Started BuggyWuggyApplication`, ouvrez `http://<server>:8080` dans un navigateur.

## Première configuration {#first-time-setup}

Une nouvelle installation n'a aucun utilisateur. L'administrateur principal est créé avec un **jeton de configuration unique**, afin que personne d'autre ne puisse revendiquer l'installation avant vous.

1. Trouvez le jeton dans le journal d'application :

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   Si vous avez défini `BUGGYWUGGY_SETUP_TOKEN`, utilisez cette valeur à la place.

2. Ouvrez BuggyWuggy dans le navigateur. Il affiche la page **Bienvenue à BuggyWuggy**.
3. Entrez le jeton de configuration, un nom d'utilisateur, votre nom complet, une adresse e-mail et un mot de passe d'au moins 12 caractères.
4. Laissez **Ajouter des projets d'exemple** activé pour obtenir trois petits projets d'exemple (`EX`, `TEST` et `PROC`) dans la langue de la page : un courriel client, des tests et des processus datant des deux dernières semaines, avec des exemples de personnes qui ne peuvent pas se connecter. Aucun e-mail n'est envoyé pour eux. Vous pouvez les supprimer ou les ajouter ultérieurement sous **Administration → Importation → Projets d'exemple**.
5. Choisissez **Créer un administrateur** et connectez-vous avec le nouveau compte.

Ce premier compte est un *administrateur du système* et fait partie des groupes `administrators` et `users`. Après la configuration, le jeton ne peut plus être utilisé.

## Exécuter en tant que service (systemd) {#running-as-a-service-systemd}

Il existe des modèles pour le service et ses paramètres, avec des instructions en haut de page :

- l'unité : [docs/systemd/buggywuggy.service](../../systemd/buggywuggy.service), installée comme
  `/etc/systemd/system/buggywuggy.service` ;
- les paramètres : [docs/systemd/buggywuggy.env](../../systemd/buggywuggy.env), installée comme
  `/etc/buggywuggy/buggywuggy.env` (accessible uniquement par root : elle contient le mot de passe de la base de
  données).

Installez-les en tant que root, depuis le répertoire contenant le jar et les deux modèles :

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Éditez `/etc/buggywuggy/buggywuggy.env` : au moins le mot de passe de la base de données et
`BUGGYWUGGY_BASE_URL`. Sans un proxy inverse, définissez `BUGGYWUGGY_SECURE_COOKIES=false` et
supprimez `SERVER_FORWARD_HEADERS_STRATEGY`. Pour les paramètres de messagerie, créez également le
[fichier de configuration](#configuration-file) dans le même répertoire, avec toutes les
paramètres commentés :

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

Le service ne peut pas le créer lors de son premier démarrage : tout le système de fichiers est en lecture seule pour
lui, sauf le répertoire de données `/var/lib/buggywuggy`. Le modèle place également BuggyWuggy loin
des répertoires personnels, des appareils et des paramètres du noyau (`systemd-analyze security buggywuggy`
le note 3.0, "OK").

Démarrer et suivre le journal (c'est aussi où apparaît le jeton de configuration) :

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

Si vous placez le jar ou les données ailleurs, modifiez les chemins dans les deux fichiers. `-Xmx1g` dans
`ExecStart` est la quantité maximale de mémoire que Java peut utiliser pour BuggyWuggy lui-même.

## HTTPS avec un proxy inverse {#https-with-a-reverse-proxy}

Exécutez BuggyWuggy derrière un proxy inverse qui gère TLS, et laissez-le écouter uniquement sur localhost ou un réseau interne. Il existe des modèles prêts à l'emploi, avec des instructions en tête de document :

- nginx : [docs/reverse-proxy/nginx.conf](../../reverse-proxy/nginx.conf)
- Apache httpd 2.4 : [docs/reverse-proxy/apache.conf](../../reverse-proxy/apache.conf)

Remplacez `bugs.example.org`, les chemins des certificats et le port de BuggyWuggy (`8080`). Les deux
modèles redirigent HTTP vers HTTPS (sauf pour Let's Encrypt's `/.well-known/acme-challenge/`),
transmettent l'hôte d'origine et le schéma dans les en-têtes `X-Forwarded-*`, permettent des uploads jusqu'au paramètre par défaut
`BUGGYWUGGY_MAX_UPLOAD_SIZE` de 200 Mo (modifiez-les ensemble) et attendent jusqu'à 5 minutes pour
des pièces jointes volumineuses. Strict-Transport-Security est présent dans les modèles mais commenté : activez-le
une fois que HTTPS fonctionne.

Ensuite, définissez dans `/etc/buggywuggy/buggywuggy.env` :

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

N'activez `SERVER_FORWARD_HEADERS_STRATEGY=framework` que si BuggyWuggy ne peut **que** être atteint
par le biais du proxy : cela fait en sorte que BuggyWuggy fasse confiance aux en-têtes `X-Forwarded-*`, et `Forwarded`.

**Le proxy doit définir ces en-têtes lui-même.** BuggyWuggy prend l'adresse du client à partir de la première valeur de `X-Forwarded-For`, et l'utilise pour limiter les connexions échouées. Un proxy qui ajoute uniquement à un en-tête l'adresse envoyée par le client (nginx `$proxy_add_x_forwarded_for`, par défaut sur Apache) permet au client
de choisir son propre adresse, et ainsi d'essayer des mots de passe sans limite. Les deux modèles remplacent donc
`X-Forwarded-For` et suppriment `Forwarded`, `X-Forwarded-Prefix` et `X-Forwarded-Ssl` envoyés par
les clients. Si vous avez rédigé votre propre configuration de proxy, ou utilisé les modèles de BuggyWuggy 2.0.14
ou plus anciens, vérifiez qu'ils font la même chose.

BuggyWuggy doit être servi à la racine d'un nom d'hôte (`https://bugs.example.org/`). Le fait de le servir sous un sous-chemin tel que `https://example.org/bugs/` n'est pas encore pris en charge.

## Exécution dans un conteneur {#running-in-a-container}

Chaque version est publiée sous forme d'image de conteneur pour amd64 et arm64 :

```sh
docker pull ghcr.io/libreplan/buggywuggy:3.11
```

| Tag | Pointe vers |
|---|---|
| `3.11.0` | Exactement cette version. Utilisez celle-ci pour la production, et modifiez-la intentionnellement pour effectuer une mise à niveau. |
| `3.11` | La dernière version de 3.11 : uniquement des correctifs de bugs. |
| `3` | La dernière version de 3. |
| `latest` | La dernière version. |

L'image contient le jar de la version (`/opt/buggywuggy/buggywuggy.jar`) sur Eclipse Temurin
25 (JRE), s'exécute en tant qu'utilisateur non privilégié (uid 10001, groupe 0), écoute sur le port 8080, et conserve ses
données dans `/var/lib/buggywuggy` (`BUGGYWUGGY_DATA_DIR`, un volume). Elle n'écrit aucun modèle de configuration
: configurez-la avec [les variables d'environnement](#configuration), et les mots de passe avec
`_FILE` à partir d'un secret monté. L'heap Java est au maximum de 75 % de la limite de mémoire du conteneur.
Sa source est [`container/Dockerfile`](../../../container/Dockerfile) ; `scripts/build-image.sh`
construit l'image identique à partir d'un jar de votre propre.

Démarrage rapide avec Docker, avec PostgreSQL dans un autre conteneur :

```sh
docker network create buggywuggy
docker run -d --name buggywuggy-db --network buggywuggy \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER=buggywuggy -e POSTGRES_PASSWORD=choose-a-password \
    -v buggywuggy-db:/var/lib/postgresql/data postgres:16
docker run -d --name buggywuggy --network buggywuggy -p 8080:8080 \
    -e BUGGYWUGGY_DB_URL=jdbc:postgresql://buggywuggy-db:5432/buggywuggy \
    -e BUGGYWUGGY_DB_PASSWORD=choose-a-password \
    -v buggywuggy-data:/var/lib/buggywuggy ghcr.io/libreplan/buggywuggy:3.11
docker logs -f buggywuggy
```

Le journal affiche le jeton de configuration pour l'[installation initiale](#first-time-setup) à
`http://localhost:8080`. Le volume `buggywuggy-data` contient les pièces jointes et les
[clefs pour les secrets](#keys-for-secrets) : gardez-le, et faites-en une sauvegarde avec la base de données. Les commandes de
BuggyWuggy s'exécutent également dans l'image, par exemple
`docker run --rm ghcr.io/libreplan/buggywuggy:3.11 secrets generate --format env`.

### Exécution sur Kubernetes {#running-on-kubernetes}

BuggyWuggy s'exécute dans un conteneur comme tout service Java. Sur Kubernetes, et sur d'autres plateformes
où le disque d'un conteneur est perdu lors d'un redémarrage, veillez à ce que son état soit stocké :

| Quoi | Où sur Kubernetes |
|---|---|
| La base de données | Un PostgreSQL en dehors du pod (une base de données gérée ou un opérateur), voir [Requirements](#requirements). |
| Paramètres | Variables d'environnement d'un ConfigMap ; mots de passe d'un Secret avec [`_FILE`](#configuration). |
| [Clés pour les secrets](#keys-for-secrets) | Un Secret, créé une fois avec `secrets generate`. **Pas** créé par BuggyWuggy : `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Pièces jointes, sauvegardes téléchargées à restaurer | Un bucket dans [S3-compatible object storage](#attachment-storage) (recommandé), ou le répertoire de données sur un PersistentVolumeClaim. |
| Fichiers temporaires | `/tmp`, un `emptyDir` ; avec S3, il contient la copie de travail d'une sauvegarde pendant une restauration. |

Le dépôt contient deux exemples, avec ConfigMap, Déploiement, Service et Ingress :

- [`docs/kubernetes/buggywuggy-s3.yaml`](../../kubernetes/buggywuggy-s3.yaml) : pièces jointes dans un
  bucket, **aucun volume** : le pod ne garde rien qui puisse être perdu lors d'un redémarrage ;
- [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml) : pièces jointes sur un
  PersistentVolumeClaim, lorsqu'il n'y a pas de stockage d'objets.

**1. L'image.** Les exemples utilisent `ghcr.io/libreplan/buggywuggy` (voir
[Running in a container](#running-in-a-container)) avec un tag de version tel que `3.11.0` : définissez
la version souhaitée, et modifiez-la pour effectuer une mise à jour. Avec votre propre registre, construisez et publiez l'image
avec `scripts/build-image.sh <jar> registry.example.org/buggywuggy:3.11.0`.

**2. La base de données.** Créez la base de données et son utilisateur comme indiqué dans
[Preparing the database](#preparing-the-database), y compris l'extension `pg_trgm`, et placez
le mot de passe dans un Secret :

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. Les clés.** Générez-les une fois, gardez une copie dans un endroit sûr, et placez-les dans un Secret :

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Pour déplacer une installation existante : utilisez `secrets export --out bw-secrets/` sur l'ancien serveur
au lieu de cela (voir [Keys for secrets](#keys-for-secrets)), et déplacez les données avec une
[sauvegarde et restauration depuis l'interface web](#from-the-web-interface).

**4. Le bucket** (avec `buggywuggy-s3.yaml`). Créez un bucket et une clé d'accès qui peut lire,
écrire, supprimer et lister dans celui-ci, et placez le secret de la clé dans un Secret :

```sh
kubectl create secret generic buggywuggy-s3 --from-literal=secret-access-key='the-secret'
```

Les pièces jointes se trouvent sous `attachments/` et les sauvegardes téléchargées sous `restore/` dans le bucket ; voir
[Attachment storage](#attachment-storage) pour les paramètres, également pour AWS avec un rôle du pod
au lieu d'une clé.

**5. Appliquez** l'exemple après avoir modifié l'image, le nom d'hôte (`bugs.example.org`), l'
adresse de la base de données, et les paramètres S3 ou la taille du volume :

```sh
kubectl apply -f buggywuggy-s3.yaml
kubectl logs deployment/buggywuggy -f
```

Le pod récupère les clés et les mots de passe sous forme de fichiers (`BUGGYWUGGY_…_FILE`), donc ils ne sont pas dans son
environnement. La sonde de démarrage donne le token de configuration pour la [première configuration](#first-time-setup) ;
ou définissez `BUGGYWUGGY_SETUP_TOKEN` (d'un Secret) pour une installation automatisée.

**Derrière l'Ingress.** L'exemple définit `SERVER_FORWARD_HEADERS_STRATEGY=framework` et
`BUGGYWUGGY_SECURE_COOKIES=true` ; l'Ingress termine HTTPS. Ne faites cela que lorsque BuggyWuggy
peut être atteint uniquement via l'Ingress, et vérifiez que le contrôleur d'Ingress remplace
`X-Forwarded-For` au lieu d'ajouter à ce que le client a envoyé (ingress-nginx le fait sauf si
`use-forwarded-headers` est activé) ; voir [HTTPS avec un proxy inverse](#https-with-a-reverse-proxy).
`proxy-body-size` permet de passer de grandes sauvegardes pour une restauration ; `/tmp` nécessite de l'espace pour la plus grande
sauvegarde (`sizeLimit` dans l'exemple).

**Un seul réplica.** Exécutez un seul pod, avec la stratégie `Recreate`. Une restauration met uniquement le pod qui
l'exécute en maintenance : un deuxième pod répondrait et écrirait pendant la restauration.
Avec un volume, `ReadWriteOnce` permet quand même un seul pod. Les sessions, les e-mails, les tâches planifiées et (avec
S3) les pièces jointes et les sauvegardes téléchargées sont en dehors du pod, donc un pod redémarré continue là où le
précédent s'est arrêté.

**Mise à jour** est le changement du tag d'image. Le nouveau pod migre la base de données au démarrage ; faites d'abord une
sauvegarde de la base de données, comme indiqué dans [Upgrading](#upgrading).

**Changement des paramètres.** BuggyWuggy lit le ConfigMap et les Secrets uniquement au démarrage : après
`kubectl apply` d'un ConfigMap ou Secret modifié, démarrez un nouveau pod avec
`kubectl rollout restart deployment/buggywuggy`. (Un changement d'image ou de Déploiement démarre un nouveau pod
par lui-même.)

**Le bucket au démarrage.** Avec S3, BuggyWuggy vérifie le bucket lorsqu'il démarre et ne démarre pas sans lui : le stockage d'objets qui s'exécute dans le même cluster sur un volume d'un seul nœud (comme local-path le fait) fait tomber BuggyWuggy pendant que ce nœud est absent.

**Sauvegardes.** Sauvegardez la base de données avec vos outils PostgreSQL, et le bucket (versioning ou
réplication du stockage d'objets) ou le volume (snapshots) ; ou téléchargez une sauvegarde complète
sous **Administration → Sauvegarde**. Gardez le Secret avec les clés séparé d'eux.

## Administration {#administration}

Les utilisateurs ayant l'autorisation globale *Administer BuggyWuggy* (par défaut le groupe
`administrators`) voient **Administration** dans la barre supérieure. Il comporte les pages suivantes :

- **Utilisateurs** : trouver, créer et modifier des utilisateurs. Sur la page d'un utilisateur, vous pouvez changer le nom et
  l'e-mail, désactiver le compte, définir un nouveau mot de passe et modifier les adhésions aux groupes. Seuls
  les administrateurs du système peuvent créer ou gérer d'autres administrateurs du système.
  - Les nouveaux utilisateurs sont ajoutés au groupe `users`.
  - Les utilisateurs désactivés ne peuvent pas se connecter, mais leur nom reste sur leurs tickets et commentaires.
    BuggyWuggy ne supprime pas les utilisateurs.
  - Définir un mot de passe ou désactiver un utilisateur déconnecte cet utilisateur partout.
  - **Réinitialiser l'authentification à deux facteurs** oblige l'utilisateur à configurer un nouveau second facteur lors de la prochaine connexion ;
    voir [Authentification à deux facteurs](#two-factor-login).
- **Groupes** : créer, renommer et supprimer des groupes et gérer leurs membres. Les groupes intégrés
  `administrators` et `users` ne peuvent pas être renommés ou supprimés.
- **Autorisations mondiales** : les groupes qui peuvent administrer BuggyWuggy, créer des projets et consulter
  les utilisateurs.
- **Régimes d'autorisation** et **Rôles du projet** : ce que chaque rôle peut faire dans les projets ; voir
  *Régimes d'autorisation* dans le [Guide de l'utilisateur](user-guide.md#permission-schemes).
- **Conseil** : le conseil par défaut : les colonnes, les nageurs et le nombre de jours pendant lesquels les tickets résolus restent,
  pour chaque projet qui n'a pas de colonnes propres. Une nouvelle installation a *À faire*,
  *En cours* et *Terminé*, un par catégorie d'état. Les administrateurs de projet peuvent donner à leur
  projet des colonnes propres ; voir *Le conseil* dans le [Guide de l'utilisateur](user-guide.md#the-board).
- **Suivi du temps** : la **devise** des budgets, des taux et des coûts (un code ISO 4217 tel que
  `EUR` ; uniquement pour l'affichage, le changement ne convertit aucun montant) et les **heures par jour**, le nombre d'
  heures `1d` signifie quand les personnes entrent du temps (par défaut 8 ; cela affecte uniquement la manière dont les entrées sont lues, le temps enregistré est stocké en minutes). Les budgets et les taux de coûts sont définis par projet par son directeur budgétaire ; voir *Suivi du temps* dans le [Guide de l'utilisateur](user-guide.md#time-tracking).
- **Rapports** : le nom de l'organisation, le logo et la taille du papier des rapports PDF et ODT ; voir
  [Rapports](#reports).
- **Courriel** : l'état du serveur de courriel avec **Envoyer un courriel de test** et le fichier de configuration utilisé, les modèles de courriel, les langues disponibles pour les courriels et les courriels qui n'ont pas pu être
  envoyés. Une langue peut être activée ou désactivée, définie comme langue par défaut, ajoutée ou supprimée ; la langue par défaut ne peut pas être désactivée ou supprimée. Les courriels échoués peuvent être envoyés à nouveau ou ignorés.
- **Importation** : copier les tickets d'un autre logiciel de suivi de tickets dans BuggyWuggy ; voir
  [Importation depuis d'autres logiciels](#importing-from-other-trackers).
- **Boucliers Web** : envoyer ce qui se passe avec les tickets à un autre programme ; voir [Boucliers Web](#webhooks).
- **Modèles de processus** : la bibliothèque proposée sous *À partir du modèle…* dans chaque projet ; voir
  [Modèles de processus](#process-templates).
- **Stockage** : l'endroit où se trouvent les pièces jointes ; tester la connexion, les paramètres S3, déplacer les
  pièces jointes entre le répertoire de données et S3, et les vérifier ; voir [Stockage](#storage).
- **Sauvegarde** : télécharger une sauvegarde complète ou la restaurer ; voir
  [À partir de l'interface web](#from-the-web-interface).
- **Dons** : soutenir le projet ; voir [Dons](#donation).

### Stockage {#storage}

**Administration → Stockage** indique où se trouvent les pièces jointes (le répertoire de données ou le stockage objet S3), leur nombre et leur taille, ainsi que l'espace libre sur le disque.

**Tester la connexion** écrit un petit fichier, le relit et l'efface, avec les paramètres sauvegardés, et affiche chaque étape avec son temps, ou l'erreur telle que le stockage la fournit (aucun tel bucket, accès refusé, région incorrecte).

**Paramètres S3.** Bucket, préfixe, point de terminaison, région, accès en mode chemin, clé d'accès et son secret, comme indiqué dans [Stockage des pièces jointes](#attachment-storage). L'enregistrement teste d'abord ces paramètres : les paramètres qui ne fonctionnent pas ne sont pas enregistrés. Le secret est stocké chiffré avec la [clé pour les secrets](#keys-for-secrets) du stockage et n'est jamais affiché à nouveau ; sans cette clé, le secret ne peut pas être stocké ici (donnez-la comme `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` ensuite). Un paramètre donné dans le fichier de configuration ou en tant que variable d'environnement est affiché mais ne peut pas être modifié, avec un "?" indiquant d'où il provient. Tant que les pièces jointes, ou les anciennes copies d'entre elles, se trouvent dans S3, le bucket ne peut pas être changé vers un autre qui ne les contient pas.

**Déplacer les pièces jointes** du répertoire de données vers S3, ou inversement :

1. Remplir et enregistrer les paramètres S3 (pour un déplacement vers S3), puis les tester.
2. Cliquez sur **Déplacer vers S3** (ou **Déplacer vers le répertoire de données**). Une tâche en arrière-plan copie chaque pièce jointe et vérifie chaque copie avec son hachage SHA-256 ; BuggyWuggy continue de fonctionner, et les pièces jointes ajoutées ou supprimées en cours de route sont prises en compte. La page affiche la progression ; la tâche peut être annulée, et reprendra après un redémarrage.
3. Lorsque tout a été copié, BuggyWuggy passe à l'autre stockage en une seule étape : les nouvelles pièces jointes y sont stockées, et la lecture revient au stockage ancien pour tout ce qui n'est pas trouvé.
4. Les copies anciennes restent. Exécutez **Vérifier les pièces jointes** puis **Supprimer les anciennes copies**. Jusqu'à ce que vous le fassiez, **Déplacer** ne recopie que ce qui a été ajouté depuis.

Une pièce jointe manquante, ou dont la copie a un autre hachage (le fichier original est endommagé), arrête le déplacement avant le changement ; la page les liste avec leur ticket. Rien n'est changé alors, et vous pouvez les corriger puis relancer le déplacement : ce qui a déjà été copié est ignoré.

Impossible pendant une restauration ou une importation, et une restauration attend un déplacement. Lorsque le type de stockage est défini dans le fichier de configuration ou l'environnement (`BUGGYWUGGY_ATTACHMENT_STORAGE`, comme sur Kubernetes), la page ne déplace pas : voir [Déplacement des pièces jointes manuellement](#moving-attachments-by-hand).

**Vérifier les pièces jointes** compare chaque pièce jointe de la base de données avec le stockage : présente et de la bonne taille, et avec **Comparer également les hachages SHA-256** également le contenu (lit chaque fichier, donc plus lent). Rien n'est modifié ; la page liste ce qui est incorrect.

**Une restauration conserve les paramètres de stockage** de l'installation sur laquelle elle est effectuée, jamais ceux de la sauvegarde : une installation de test restaurée à partir d'une sauvegarde de production ne commence pas à écrire dans le bucket de production. Les pièces jointes de la sauvegarde sont stockées dans le stockage actuel.

### Rapports {#reports}

Les utilisateurs peuvent exporter des scripts de test, des rapports de test, des listes de tickets, des tickets, le temps passé et les notes de version au format
PDF ou ODT ; voir *Exporter et imprimer* dans la
[Guide de l'utilisateur](user-guide.md#exporting-and-printing). **Administration → Rapports** définit ce que
tous les rapports ont en commun :

- **Organisation** : le nom en haut de chaque page, à côté du logo. Une nouvelle installation
  a *BuggyWuggy* ; laissez-le vide pour ne pas afficher de nom.
- **Logo** : en haut à gauche de chaque page. Une nouvelle installation a le logo BuggyWuggy. **Téléverser un logo**
  le remplace par le vôtre : un PNG ou JPEG d'au plus 512 Ko, affiché à hauteur maximale de 10 mm et
  largeur maximale de 60 mm. Utilisez une image avec un fond transparent ou blanc, d'au moins 300 pixels de hauteur
  pour des impressions nettes. **Supprimer le logo** le retire ; **Utiliser le logo BuggyWuggy** le
  restaure (une mise à jour de BuggyWuggy peut apporter une version plus récente).
- **Format du papier** : *Automatique* utilise Letter pour les utilisateurs dont la langue du navigateur est celle des États-Unis ou du Canada (`en-US`, `fr-CA`, …) et A4 pour les autres. Choisissez *A4* ou *Letter* pour
  utiliser une taille pour tout le monde.
- **Exemple** : un PDF ou ODT d'une seule page pour vérifier l'en-tête, le pied de page et le format du papier.

Le pied de page de chaque page indique qui a généré le rapport, quand, le numéro de page, et *Créé avec
BuggyWuggy, logiciel open source*. Bien que l'installation soutienne le projet par un don
(voir [Donation](#donation)), il ajoute *Cette organisation soutient le projet par un don.
Merci !* ; sinon, il ajoute `buggywuggy.org`.

Chaque rapport ne contient que ce que l'utilisateur peut voir à l'écran : les tickets restreints que l'utilisateur
ne peut pas voir sont exclus, et les coûts ne sont affichés qu'aux gestionnaires budgétaires du projet.

Deux limites empêchent les rapports volumineux de ralentir le serveur ; un rapport dépassant une limite est refusé
avec un message indiquant combien il y en a :

| Variable | Défaut | Signification |
|---|---|---|
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Le nombre maximum de tickets dans une liste de tickets. |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Le nombre maximum d'entrées de temps dans un rapport de temps. |

Les rapports sont créés avec les polices Noto, qui couvrent les scripts latins, grecs et cyrillics. **PDF/A**
(PDF/A-2b, pour l'archivage) peut être choisi lors de l'exportation d'un PDF ; il intègre les polices et un profil de couleur et est un peu plus grand.

### Langues {#languages}

BuggyWuggy est disponible en **anglais** et en **néerlandais** : l'interface web, les messages du serveur,
les modèles de courriel et les modèles de processus. Les guides d'aide sont rédigés en anglais ; un
chapitre qui a été traduit est affiché dans la langue de l'utilisateur, avec un commutateur vers le texte en anglais,
et une note lorsque la traduction est plus ancienne que le chapitre en anglais (voir
*Les guides d'aide* dans [Traduire BuggyWuggy](../../translating.md)).

Chaque utilisateur lit BuggyWuggy dans une seule langue, choisie dans cet ordre :

1. la langue de leur [profil](user-guide.md#your-profile), lorsque cette langue est activée ;
2. sinon la première langue activée de leur navigateur (`nl-BE` correspond à `nl`) ;
3. sinon la **langue par défaut** de l'installation.

Avant de se connecter, la page de connexion suit le navigateur et propose un petit menu de langue ; le
choix est conservé dans ce navigateur. Les courriels n'ont pas de navigateur : ils sont en langue du profil, ou
en langue par défaut. Les scripts avec un [jeton API](#automating-with-the-rest-api) reçoivent
des messages en langue de l'utilisateur du jeton.

Sur **Administration → Courriel → Langues** vous activez et désactivez les langues, choisissez la
langue par défaut et ajoutez de nouvelles langues. Le tableau montre par langue ce qui est traduit : l'interface web,
les messages du serveur, et les modèles de courriel (built in, ou rédigés par un
administrateur). Une langue peut être activée avant que l'interface web ne soit traduite en elle,
par exemple pour rédiger des modèles de courriel en elle ; l'interface est alors affichée en anglais, avec les dates
et les chiffres dans cette langue. Les noms que les administrateurs tapent, tels que les types de ticket, les états,
les priorités et les rôles de projet, ne sont pas traduits : ils sont affichés tels qu'ils ont été tapés.

Une nouvelle traduction est ajoutée sous forme de fichiers, sans modifier le code ; voir
[Traduire BuggyWuggy](../../translating.md).

### Modèles de courriel {#mail-templates}

Chaque courriel que BuggyWuggy envoie a un modèle par langue, que les administrateurs peuvent modifier sur
**Administration → Courriel** : ticket créé, mis à jour, assigné, changement d'état, ajout de commentaire,
ajout de pièce jointe, suppression du ticket, le courriel de test, et trois modèles pour les processus : *C'est votre tour*, *Processus escaladé* et *Processus terminé* (avec les mots-clés `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` et `{{process.reason}}`). BuggyWuggy vient avec des modèles en anglais
et en néerlandais. Les utilisateurs reçoivent des courriels dans la langue de leur profil ; lorsque cette langue n'est pas
activée, ou n'a aucun modèle, la langue par défaut est utilisée.

Un modèle a un sujet et un corps en HTML. **Mots-clés** entre doubles crochets, tels que
`{{issue.key}}` ou `{{recipient.name}}`, sont remplacés par des informations sur le ticket et le
destinataire. La boîte à côté de l'éditeur liste les mots-clés du modèle avec une
explication, dans votre propre langue (choisissez-la dans votre profil) ; cliquez-en un pour l'insérer.

- Les valeurs des mots-clés sont insérées en tant que texte : le HTML dans un résumé de ticket est affiché, jamais exécuté.
- Les *mots-clés de bloc*, tels que `{{changes}}` (un tableau de ce qui a changé) et `{{comments}}`, insèrent
  du HTML prédéfini et ne peuvent être utilisés que dans le corps.
- Les mots-clés inconnus et les crochets non fermés sont signalés avec leur numéro de ligne lorsque vous enregistrez.
- Les scripts, les formulaires, les gestionnaires d'événements et les feuilles de style sont supprimés du HTML ; utilisez `style`
  attributs pour le mise en page. La partie texte brut du courriel est générée automatiquement à partir du HTML.
- **Aperçu** affiche le courriel avec des données d'exemple, **Envoyez-moi un test** l'envoie à votre propre
  adresse, et **Réinitialiser par défaut** restaure le modèle intégré.

Plusieurs modifications apportées par une seule personne à un seul ticket dans les environ un minute sont envoyées comme un seul courriel. Son
modèle est choisi par le changement le plus important : un nouveau ticket, puis un commentaire, un changement d'état,
une attribution, et autrement *ticket mis à jour*.

### Modèles de processus {#process-templates}

**Administration → Modèles de processus** gère la bibliothèque que les personnes avec *Créateur de processus*
voient sous **Processus → De modèle...** (voir *Exporter et importer* dans le
[Guide utilisateur](user-guide.md#export-and-import) pour le format de fichier).

- **Les modèles de BuggyWuggy** sont disponibles dans les huit langues de BuggyWuggy et sont lus directement par le programme, donc
  ils sont présents dès la première installation et une nouvelle version apporte de nouveaux exemples.
  Les utilisateurs les voient dans la langue de leur profil, sinon dans la langue par défaut, sinon
  en anglais. Ils ne peuvent pas être modifiés ou supprimés : **Masquer** arrête de les proposer (**Afficher à nouveau** les ramène),
  et **Copier comme modèle propre** en fait une copie modifiable.
- **Les modèles propres** sont rédigés dans une langue choisie lors de l'enregistrement et sont proposés à tout le monde.
  **Nouveau modèle** ouvre un éditeur YAML ; le fichier est vérifié comme lors d'une importation et refusé, avec
  l'indication de la première ligne problématique lorsqu'il n'est pas valide. **Enregistrer comme modèle** dans le menu **⋯** d'une
  définition de processus stocke cette définition, dans votre langue. Un modèle propre peut nommer des utilisateurs,
  des groupes et des cas d'essai ; l'utilisation d'un tel modèle dans un projet les résout comme lors d'une importation.

Les paramètres globaux (détails, composantes, versions et personnes dans des rôles) sont sur la page **Paramètres du projet**
de chaque projet ; voir le [Guide utilisateur](user-guide.md#project-settings). L'archivage,
la suppression et le changement de la clé d'un projet ne peuvent être effectués que par les administrateurs de BuggyWuggy.

Les autorisations globales sont stockées dans la session de connexion. Lorsqu'un groupe gagne ou perd une autorisation globale,
ou que quelqu'un rejoint ou quitte un tel groupe, les utilisateurs concernés sont déconnectés et obtiennent
les nouvelles autorisations lors de leur prochaine connexion. Cela inclut vous lorsque vous modifiez un groupe auquel vous
appartenez. Pour éviter les verrous, vous ne pouvez pas retirer *Administrer BuggyWuggy* à un groupe
qui est votre seule source de cette autorisation ; les administrateurs du système conservent toujours toutes les autorisations.

### Importation depuis d'autres logiciels de suivi {#importing-from-other-trackers}

**Administration → Importation** copie les tickets d'un autre logiciel de suivi vers un projet BuggyWuggy, avec
leurs commentaires, pièces jointes et historique. Bugzilla (5.0 et versions ultérieures), Forgejo (qui couvre également Gitea
et codeberg.org), GitHub (github.com et GitHub Enterprise Server), GitLab (gitlab.com et
géré en interne), Jira (Cloud, ou Serveur / Data Center à votre propre adresse), MantisBT (2.0 et
versions ultérieures), Redmine et Trac sont disponibles.

**Une importation ne lit que.** Elle ne modifie jamais rien dans la source : l'importateur ne peut envoyer
que des requêtes en lecture (GET), donc il ne peut pas écrire, fermer, commenter ou étiqueter quoi que ce soit là-bas. Un jeton avec
des autorisations en lecture seule suffit. L'exception est Trac, dont l'interface XML-RPC ne prend
que des requêtes POST, également pour la lecture : là, l'importateur ne peut appeler qu'une liste fixe de méthodes qui lisent (telles que `ticket.get` et `ticket.changeLog`) ; toute autre méthode est refusée avant que quoi que ce soit
ne soit envoyé.

#### Forgejo {#forgejo}

L'importation lit un dépôt Forgejo via l'API REST Forgejo. Un assistant vous guide à travers
quatre étapes :

1. **Connexion.** Entrez l'adresse du serveur Forgejo (par exemple `https://codeberg.org`) et,
   éventuellement, un jeton d'accès, puis cliquez sur **Test connection**.
   - Sans jeton, seuls les dépôts publics peuvent être lus.
   - Créez un jeton dans Forgejo sous *Settings → Applications*, avec un accès en lecture aux
     dépôts, tickets et utilisateurs.
   - Avec le jeton d'un administrateur Forgejo, BuggyWuggy voit également les adresses e-mail, ce qui permet à plus
     de personnes d'être associées à leur compte BuggyWuggy existant.
2. **Dépôt.** Recherchez le dépôt, ou tapez `owner/repository`, et choisissez le
   projet dans lequel importer : un nouveau projet (la clé et le nom sont remplis à partir du dépôt) ou
   un projet existant.
3. **Correspondance.** BuggyWuggy compte les tickets, commentaires et jalons, et liste les étiquettes et
   les personnes qui ont signalé ou sont assignées à des tickets.
   - **Type de ticket** pour les tickets dont les étiquettes ne définissent pas un type.
   - **Étiquettes** : chaque étiquette est conservée comme une étiquette (les espaces deviennent des tirets), définit le type de ticket ou
     la priorité, ou est omise. Des noms courants tels que `bug`, `kind/bug` ou `priority/high`
     sont suggérés.
   - **Personnes** : choisissez le compte BuggyWuggy pour chaque personne, ou laissez-le sur *Automatique* :
     BuggyWuggy cherche alors un compte avec la même adresse e-mail, puis avec le même
     nom d'utilisateur, et crée sinon un *placeholder* : un compte inactif sans mot de passe ou
     adresse e-mail, portant le nom de l'utilisateur Forgejo. Les commentateurs sont toujours associés automatiquement.
4. **Démarrer.** L'importation s'exécute en arrière-plan ; sa page affiche la progression et un journal, et
   possède un bouton **Annuler l'importation**. Un seul importation s'exécute à la fois.

Ce qui est importé :

| Forgejo | BuggyWuggy |
|---|---|
| Ticket (pas les demandes de tirage) | Ticket avec un **nouveau numéro** dans le projet, dans l'ordre des numéros Forgejo. Le numéro original (par exemple `forgejo/website#12`) avec un lien est affiché comme *Importé depuis* sur le ticket et dans son historique. |
| Titre, description, délai | Résumé, description, date d'échéance |
| Ouvert / fermé | Le premier état du projet, ou *Réouvert* lorsqu'il a été rouvert ; *Fermé* avec la résolution par défaut. |
| Auteur, assignés | Auteur du ticket ; le premier assigné devient l'assigné, tous les assignés deviennent des observateurs. |
| Étiquettes | Étiquettes, type de ticket ou priorité, comme choisi dans l'assistant |
| Jalons | Versions du projet (les jalons fermés sont marqués comme publiés), et la version de correction de leurs tickets |
| Commentaires | Commentaires avec leur auteur original et date ; les commentateurs deviennent des observateurs. |
| Pièces jointes des tickets et commentaires | Pièces jointes. Les fichiers plus grands que `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` ne sont pas copiés ; le texte conserve un lien vers l'original. |
| Dépendances | Liens *Blocks* |
| Demandes de tirage qui ont fait référence au ticket | **Liens externes** sur le ticket, vers la demande de tirage sur Forgejo |
| Chronologie (titre, étiquettes, assignés, jalon, délai, fermer, rouvrir) | Historique, avec l'auteur original et la date |
| `#12`, `owner/repo#12` et liens d'attachements dans les textes | La clé du ticket importé et un lien vers l'attachement copié ; d'autres références deviennent des liens vers Forgejo. Les blocs de code ne sont pas modifiés. |

Ce qui n'est pas importé : les demandes de tirage elles-mêmes, les réactions, le suivi du temps, les tableaux de projet, et
si un ticket a été fixé ou verrouillé. Forgejo affiche les comptes supprimés comme *Ghost* ; ils deviennent un
placeholder nommé `Ghost`.

**Limites de débit.** Les serveurs Forgejo peuvent limiter le nombre de requêtes (codeberg.org autorise 2000 par
10 minutes). BuggyWuggy lit la limite à partir des réponses du serveur et attend lorsqu'elle est presque
atteinte. Une importation génère environ trois requêtes par ticket, plus une par pièce jointe.

#### GitHub {#github}

L'importation depuis GitHub lit un dépôt via l'API REST de GitHub, avec le même assistant en quatre étapes que Forgejo.

1. **Connection.** L'adresse est `https://github.com`, ou l'adresse de votre serveur GitHub Enterprise (BuggyWuggy trouve son API sous `/api/v3`). **Un jeton est requis** :
   sans jeton, GitHub autorise uniquement 60 demandes par heure.
   - Créez un *jeton d'accès personnel finement-granulaire* sous *Paramètres → Paramètres du développeur →
     Jetons d'accès personnel*, pour le dépôt, avec un accès en lecture seule aux **Tickets** et
     **Métadonnées**. Un *jeton classique* a besoin de la portée `repo` pour les dépôts privés et aucune portée
     pour les dépôts publics.
   - Le jeton n'a jamais besoin d'accès en écriture : l'importateur ne lit que.
2. **Dépôt**, 3. **Correspondances** et 4. **Démarrer** fonctionnent comme pour Forgejo. Les *types de tickets* de GitHub
   (Bug, Feature, Task, …) sont listés avec les étiquettes comme `type:Bug`, etc., donc vous pouvez les mapper à
   un type de ticket BuggyWuggy. Les personnes sont associées à l'adresse e-mail publique de leur profil GitHub,
   puis par nom d'utilisateur ; les noms d'affichage proviennent de leur profil.

Ce qui est importé, où il diffère de Forgejo :

| GitHub | BuggyWuggy |
|---|---|
| Fermé comme *terminé* / *non planifié* / *dupliqué* | Résolution : la résolution par défaut / *Ne sera pas corrigé* / *Dupliqué* (la résolution par défaut si celles-ci n'existent pas) |
| Type de ticket | Le type de ticket choisi pour `type:Name` dans l'assistant |
| Sous-tickets | Un sous-ticket d'un ticket standard devient sa **sous-tâche** ; un sous-ticket d'un ticket qui est devenu une épopée en fait le parent. Les niveaux plus profonds, et les sous-tickets dans d'autres dépôts, deviennent des liens *liés à*. |
| *Bloqué par* | Liens *bloque* |
| Images et fichiers dans les textes (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Pièces jointes, et les liens textuels vers la copie. GitHub n'a pas de liste de pièces jointes ; BuggyWuggy les trouve dans les textes. |
| Liens complets vers les tickets du dépôt | La clé du ticket importé |
| Chronologie (commentaires, titre, étiquettes, assignés, jalons, fermer, rouvrir, références depuis les demandes de tirage) | Commentaires et historique avec l'auteur original et la date |

GitHub envoie des fichiers depuis des adresses temporaires ailleurs (un redirige) ; BuggyWuggy les télécharge
**sans** le jeton, qui ne va qu'à l'API. Les fichiers des dépôts privés ne peuvent donc souvent pas être copiés ; le texte garde le lien vers l'original et le journal a une alerte.

**Limites de débit.** Avec un jeton, GitHub autorise 5000 demandes par heure. Un import effectue environ deux
demandes par ticket (plus pour les tickets avec des sous-tickets, des dépendances ou plus de 100 entrées de chronologie),
une par pièce jointe et une par personne. Lorsque la limite est atteinte, l'import attend
jusqu'à ce que GitHub la réinitialise, au maximum une heure ; la ligne d'état indique jusqu'à quand.

#### GitLab {#gitlab}

L'import GitLab lit un projet via l'API REST de GitLab (v4), avec le même assistant en quatre étapes.

1. **Connection.** L'adresse est `https://gitlab.com`, ou l'adresse de votre propre GitLab
   (y compris son chemin, par exemple `https://example.org/gitlab` ; BuggyWuggy trouve l'API sous
   `/api/v4`). Un jeton est optionnel pour les projets publics sur votre propre GitLab, mais
   gitlab.com et la plupart des autres grands serveurs publics (comme gitlab.gnome.org) affichent les étiquettes,
   commentaires et historique uniquement aux utilisateurs connectés : là-bas, tout jeton d'un compte gratuit suffit.
   *Tester la connexion* sans jeton vérifie déjà cela.
   - Créez un jeton d'accès personnel, de projet ou de groupe avec l'étendue **`read_api`** sous
     *Préférences → Jetons d'accès*. Il n'en a jamais besoin de plus : l'importeur ne lit que.
   - Avec le jeton d'un administrateur GitLab, ou pour les personnes qui ont rendu leur adresse e-mail
     publique, BuggyWuggy peut correspondre les personnes aux comptes existants par adresse e-mail.
2. **Référentiel.** Les projets peuvent être dans des sous-groupes : recherchez, ou tapez le chemin complet tel que
   `group/subgroup/project`.
3. **Mapping** et 4. **Démarrer** fonctionnent comme pour Forgejo. Les types de tickets de GitLab autres que *issue*
   (*incident*, *cas d'essai*, *tâche*) sont listés comme `type:Incident`, etc. ; ils sont ignorés sauf si
   vous les mappez à un type de ticket.

Ce qui est importé, où il diffère de Forgejo :

| GitLab | BuggyWuggy |
|---|---|
| Notes | Commentaires. **Les notes internes ne sont pas importées** : BuggyWuggy n'a pas de commentaires internes, donc elles deviendraient visibles à tout le monde qui peut consulter le projet. |
| Notes système et événements de ressources (étiquettes, étape, fermer, rouvrir, titre, assignés, date d'échéance) | Historique avec l'auteur original et la date. Les changements de titre, assigné et date d'échéance sont lus à partir des notes système de GitLab (en anglais). |
| Tickets confidentiels | **Tickets restreints**, avec l'auteur du ticket comme affichage ; l'assigné voit un ticket restreint de toute façon, ainsi que tout le monde ayant *Afficher les tickets restreints* dans le projet. Les imports avant BuggyWuggy 3.6 attribuaient à ces tickets l'étiquette `confidential` à la place, et les laissaient visibles. |
| Tickets liés : *is blocked by* / *relates to* | Liens *Blocks* / *Relates* |
| Demandes de fusion liées au ticket | **Liens externes** vers la demande de fusion |
| Téléchargements dans les textes (`/uploads/…`) | Pièces jointes, et les liens textes vers la copie. BuggyWuggy utilise l'API de téléchargement (GitLab 17.4 et versions ultérieures) et autrement l'adresse web du projet. |
| `#12`, `group/project#12`, liens vers `…/-/issues/12` | La clé du ticket importé ; d'autres références deviennent des liens vers GitLab. `!12` (demandes de fusion) reste tel quel. |

Non importés : épopées, itérations, poids, suivi du temps, emoji de récompense et la hiérarchie des tâches
(les tâches enfants sont importées comme des tickets séparés, sans parent).

**Limites de débit.** gitlab.com autorise environ 2000 demandes d'API par minute avec un jeton. Un import génère
environ sept demandes par ticket, plus une par pièce jointe et une par personne.

#### Jira {#jira}

L'importation Jira lit un projet Jira via l'API REST v2, qui est disponible à la fois pour Jira Cloud et Jira Server / Data Center, avec le même assistant en quatre étapes.

1. **Connection.** L'adresse de votre Jira : `https://your-site.atlassian.net` pour Jira Cloud,
   ou celle de votre propre serveur, y compris son chemin (par exemple `https://example.org/jira`). Un lien vers une
   page de Jira (`…/browse/ABC-1`) fonctionne également.
   - **Jira Cloud :** votre adresse e-mail et un **jeton API** (*Paramètres du compte → Sécurité →
     Créer et gérer les jetons API*). Choisissez un jeton sans autorisation d'écriture si possible.
   - **Jira Server / Data Center :** un **jeton d'accès personnel** (*Profil → Jetons d'accès
     personnel*, Jira 8.14 et versions ultérieures) avec le champ nom d'utilisateur laissé vide, ou votre nom d'utilisateur et
     votre mot de passe.
   - Un Jira public peut être lu sans connexion.
   Le compte n'a besoin que de parcourir le projet ; l'importateur ne modifie jamais rien dans Jira.
2. **Projet.** Recherchez une partie du nom, ou tapez la clé du projet (`ABC`). Pour un nouveau
   projet BuggyWuggy, la clé et le nom de Jira sont suggérés.
3. **Correspondance.** En plus des étiquettes Jira, l'assistant liste les **types de ticket** Jira comme `type:Bug`,
   ses **priorités** comme `priority/Major` et ses **composantes** comme `component/Backend`. Les
   suggestions associent les types de ticket et les priorités avec le même (ou un nom commun), `type:Epic` à
   la type épopée et les composantes aux composantes du projet ; modifiez ce que vous souhaitez.
4. **Démarrer** fonctionne comme pour Forgejo.

Ce qui est importé :

| Jira | BuggyWuggy |
|---|---|
| Résumé, description, auteur du ticket, assigné à, date d'échéance, créé, mis à jour, résolu | Les mêmes champs. Les textes sont convertis depuis le format wiki de Jira vers Markdown. |
| État | Ouvert ou fermé (catégorie d'état *Terminé*) ; la résolution définit *Corrigé/Terminé*, *Ne sera pas corrigé* ou *Doublon*. D'autres états, tels que *En cours*, deviennent ouverts. |
| Type de ticket, priorité, composantes, étiquettes | Comme indiqué dans l'assistant |
| Versions corrigées | Versions du projet ; un ticket reçoit sa **première** version corrigée. Les versions conservent leur date de publication et leur état de publication. |
| Commentaires | Commentaires. **Les commentaires restreints à un rôle ou un groupe, ainsi que les commentaires internes de Jira Service Management, ne sont pas importés** : ils deviendraient visibles à tout le monde pouvant parcourir le projet. |
| Journal des modifications (résumé, étiquettes, type, priorité, composantes, assigné à, version corrigée, date d'échéance, état, résolution) | Historique avec l'auteur original et la date |
| Sous-tâches, et les tickets dans une épopée | Sous-tâches, et tickets dans l'épopée (quand `type:Epic` est associé au type épopée) |
| Liens de ticket | Liens du type de lien avec le même nom (*Bloque*, *Doublon*, *Clonés*, *Relié*), d'autres types de lien comme *Relié*. Les liens vers des tickets non importés sont omis. |
| Liens Web (liens distants) | **Liens externes** ; les liens vers des demandes de tirage ou de fusion sont marqués comme tels |
| Pièces jointes | Pièces jointes ; `!image.png!` et `[^file.pdf]` dans les textes pointent vers la copie. |
| Tickets avec un niveau de sécurité | **Tickets restreints**, avec l'auteur du ticket comme afficheur ; l'assigné voit un ticket restreint de toute façon, ainsi que tout le monde ayant *Afficher les tickets restreints* dans le projet. Les importations avant BuggyWuggy 3.6 attribuaient à ces tickets l'étiquette `restricted` à la place, et les laissaient visibles. |
| `ABC-12` et liens vers `…/browse/ABC-12` | La clé du ticket importé. Les clés des tickets non importés pointent vers Jira s'ils appartiennent au même projet, et restent comme elles sont autrement. |
| `[~user]` mentions | `@Display Name` |

Non importés : sprints, points d'histoire et autres champs personnalisés, journaux de travail et suivi du temps,
votes, suiveurs et versions affectées.

**Limites de débit.** Jira Cloud limite les requêtes par minute et demande aux clients d'attendre lorsqu'ils en font
trop ; l'importation attend alors aussi longtemps que Jira le demande. Jira Server et Data Center ne limitent
les requêtes que si un administrateur a activé cette fonction. Une importation génère environ trois requêtes par ticket
(le journal des modifications du ticket, les commentaires et les liens Web), plus une par pièce jointe.

#### Redmine {#redmine}

L'import Redmine lit un projet Redmine (sans ses sous-projets) via l'API REST de Redmine, avec le même assistant de quatre étapes.

1. **Connexion.** L'adresse de votre Redmine, y compris son chemin (par exemple
   `https://example.org/redmine`); un lien vers une page de Redmine (`…/projects/web/issues`) fonctionne également.
   - Votre **clé API** (*Mon compte → Clé d'accès API*), avec le champ nom d'utilisateur laissé vide.
   - Ou votre nom d'utilisateur et votre mot de passe.
   - Les projets publics peuvent être lus sans connexion.
   Pour se connecter, un administrateur de Redmine doit avoir activé **Activer le service web REST**
   (*Administration → Paramètres → API*).
   Le compte n'a besoin que de visualiser les tickets du projet ; l'importateur ne modifie jamais rien dans
   Redmine. Avec une clé d'administrateur, l'importation voit également les identifiants de connexion et les adresses e-mail, ce qui
   aide à faire correspondre les personnes aux comptes existants ; sans cela, les personnes sont connues uniquement par leur nom.
2. **Projet.** Recherchez une partie du nom, ou tapez l'identifiant du projet (`web`). Pour un nouveau
   projet BuggyWuggy, le nom est suggéré, et une clé est générée à partir de celui-ci.
3. **Correspondance.** Redmine n'a pas d'étiquettes : l'assistant liste ses **trackers** comme `type:Bug`, ses
   **priorités** comme `priority/High` et ses **catégories** comme `component/Backend`, avec
   des suggestions comme pour Jira.
4. **Démarrer** fonctionne comme pour Forgejo.

Ce qui est importé :

| Redmine | BuggyWuggy |
|---|---|
| Sujet, description, auteur, assigné à, date d'échéance, créé, mis à jour, fermé | Les mêmes champs. Le textile est converti en Markdown (voir ci-dessous). |
| État | Ouvert ou fermé (les états marqués *Ticket fermé*); *Rejeté* et les semblables définissent *Ne sera pas corrigé*, un ticket qui duplique un autre *Dupliqué*. |
| Tracker, priorité, catégorie | Comme indiqué dans l'assistant |
| Version cible | La version ; les versions conservent leur date d'échéance, et les versions *fermées* sont publiées. Les versions partagées par d'autres projets sont incluses. |
| Notes | Commentaires. **Les notes privées ne sont pas importées** : elles deviendraient visibles à tout le monde qui peut consulter le projet. |
| Journal (sujet, tracker, priorité, catégorie, assigné à, version cible, date d'échéance, état) | Historique avec l'auteur original et la date |
| Sous-tâches | Sous-tâches, à un niveau profond (les niveaux plus profonds sont des liens *Relates*) |
| Relations | *Bloque* et *précède* deviennent des dépendances ; *est une duplication de* un lien *Dupliqué*, *copié vers* un lien *Cloners*, *lié à* un lien *Relates*. Les relations vers des tickets non importés sont omises ; les tickets d'autres projets sont trouvés lors de l'importation précédente de ce projet. |
| Fichiers | Pièces jointes ; `!image.png!`, `attachment:file.pdf` et les liens Markdown vers un nom de fichier pointent vers la copie. |
| Tickets privés | **Tickets restreints**, avec l'auteur du ticket comme affichage ; l'assigné voit un ticket restreint de toute façon, ainsi que tout le monde avec *Afficher les tickets restreints* dans le projet. Les importations avant BuggyWuggy 3.6 ont donné à ces tickets l'étiquette `restricted` à la place, et les ont laissés visibles. |
| `#12` et liens vers `…/issues/12` | La clé du ticket importé ; les numéros des tickets non importés pointent vers Redmine. |
| `[[Wiki page]]` | Un lien vers la page du wiki de Redmine |

**Formatage du texte.** Redmine formate les textes avec Textile ou Markdown, comme choisi par son administrateur,
et l'API ne précise pas lequel. L'import le devine à partir des descriptions du projet
(`h2.`, `"text":url` et `<pre>` signifient Textile ; `[text](url)` et les barres de code signifient Markdown).
Le Textile est converti en Markdown ; le Markdown est conservé.

Non importé : champs personnalisés, date de début, % terminé, temps estimé et temps passé, personnes suivantes, l'historique de la description, et le wiki, les forums, les nouvelles, les documents et le dépôt du projet.

**Limites de débit.** Redmine n'en a pas. Un import effectue une demande par ticket (avec son journal), une par personne et une par pièce jointe, plus une page de 100 tickets à la fois.

#### Trac {#trac}

L'import Trac lit les tickets d'un environnement Trac via l'interface XML-RPC de
**TracXMLRPC plugin** (`/rpc`, et `/login/rpc` lors de la connexion), avec le même assistant en quatre étapes.
Trac lui-même n'a pas d'autre interface qui donne les textes originaux et l'historique complet des modifications.

1. **Connexion.** L'adresse de l'environnement (par exemple `https://trac.example.org/project`) ; un
   lien vers un ticket fonctionne également. Entrez votre **nom d'utilisateur et mot de passe** Trac, ou laissez les deux champs vides
   pour lire en tant qu'anonyme. L'utilisateur (ou *anonyme*) a besoin des autorisations **XML_RPC** et
   **TICKET_VIEW** (*Admin → Permissions*). La connexion utilise l'authentification de base sur `/login` ; un
   Trac qui ne propose que l'authentification par hachage ou un formulaire de connexion ne peut pas être lu de cette manière pour l'instant.
2. **Projet.** Un environnement est un projet : il est listé avec la dernière partie de son adresse
   comme nom.
3. **Correspondance.** L'assistant liste les **types de ticket** Trac comme `type:defect`, **priorités** comme
   `priority/major`, **composantes** comme `component/core` et **gravités** comme
   `severity/blocker` ; **mots-clés** sont des étiquettes. `defect` est suggéré comme *Bug*, `enhancement`
   comme *Feature*.
4. **Démarrer** fonctionne comme pour Forgejo.

Ce qui est importé :

| Trac | BuggyWuggy |
|---|---|
| Résumé, description, auteur du ticket, propriétaire, créé, modifié | Les mêmes champs. Les textes sont convertis du format WikiFormatting au format Markdown. |
| État | Ouvert, ou fermé (état *fermé*) ; la résolution définit *Corrigé*, *Ne sera pas corrigé* (*wontfix*, *invalid*, *worksforme*) ou *Doublon*. |
| Type, priorité, composante, gravité, mots-clés | Comme indiqué dans l'assistant |
| Milestone | La version ; les milestones conservent leur date d'échéance, et ceux terminés sont publiés. |
| Commentaires | Commentaires |
| Journal des modifications (résumé, type, priorité, composante, gravité, mots-clés, propriétaire, milestone, état) | Historique avec l'auteur original et la date |
| Pièces jointes | Pièces jointes ; `[[Image(file.png)]]` et `attachment:file.txt` pointent vers la copie. |
| `#12`, `ticket:12` et liens vers `…/ticket/12` | La clé du ticket importé |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Liens vers la page dans Trac |
| *blocked by* (plugin MasterTickets) | Dépendances |
| *parents* (plugin Subtickets) | Sous-tâches, un niveau de profondeur |
| *sensitive* (plugin SensitiveTickets) | **Tickets restreints**, avec l'auteur du ticket comme affichage ; le destinataire voit un ticket restreint de toute façon, ainsi que tout le monde ayant *View restricted issues* dans le projet. Les importations avant BuggyWuggy 3.6 ont donné à ces tickets l'étiquette `restricted` à la place, et les ont laissés visibles. |

Les personnes sont connues dans Trac uniquement par leur nom d'utilisateur (ou par leur nom et adresse e-mail, pour les tickets de personnes
qui n'étaient pas connectées) ; l'import ne peut pas lire leurs noms ou adresses e-mail. Associez-les à
des comptes existants dans l'assistant là où nécessaire.

Ce qui n'est pas importé : CC, version, autres champs personnalisés, suivi du temps, modifications des commentaires, l'historique de la description, et le navigateur wiki et le dépôt.

**Limites de débit.** Trac n'en a pas. Un import effectue trois demandes par ticket (le ticket, ses
pièces jointes et son journal des modifications), plus une par pièce jointe.

#### Bugzilla {#bugzilla}

L'import Bugzilla lit les bugs d'un **produit** Bugzilla via l'API REST de Bugzilla
(Bugzilla 5.0 et versions ultérieures), avec le même assistant en quatre étapes.

1. **Connection.** L'adresse de votre Bugzilla, y compris son chemin (par exemple
   `https://bugzilla.example.org`); un lien vers un bug (`…/show_bug.cgi?id=12`) fonctionne également. L'API se trouve sous `/rest` ou, là où le serveur web ne réécrit pas cela, `/rest.cgi`.
   - Votre **clé API** (*Préférences → Clés API*), avec le champ de connexion laissé vide.
   - Ou votre login et mot de passe.
   - Les produits publics peuvent être lus sans connexion.
   Bugzilla utilise ces informations dans ses propres en-têtes (`X-BUGZILLA-API-KEY`, ou `X-BUGZILLA-LOGIN` et
   `X-BUGZILLA-PASSWORD`), que BuggyWuggy envoie uniquement à Bugzilla lui-même. Le compte n'a besoin que de voir les bugs du produit; l'importateur ne modifie jamais rien dans Bugzilla.
2. **Projet.** Recherchez une partie du nom du produit. Pour un nouveau projet BuggyWuggy, le nom est suggéré, ainsi qu'une clé issue d'elle.
3. **Correspondance.** L'assistant liste le **type** de bug comme `type:defect` (avant Bugzilla 5.2, qui n'a pas de types : `type:enhancement` pour les bugs avec la gravité *amélioration*), la **priorité** comme
   `priority/P1`, la **gravité** comme `severity/critical` et la **composante** comme
   `component/Backend`; les **mots-clés** sont des étiquettes. `defect` est suggéré comme *Bug*, `enhancement` comme
   *Feature*, P1 à P5 comme *Highest* à *Lowest*.
4. **Démarrer** fonctionne comme pour Forgejo.

Ce qui est importé :

| Bugzilla | BuggyWuggy |
|---|---|
| Résumé, auteur du ticket, assigné à, date d'échéance, ouvert, modifié | Les mêmes champs |
| Commentaire 0 | La désignation des marchandises |
| État, résolution | Ouvert ou fermé (les états que Bugzilla marque comme ouverts ou non) ; *WONTFIX*, *INVALID*, *WORKSFORME* et les autres définissent *Won't Fix*, un doublon *Duplicate*. La date de fermeture provient de l'activité. |
| Type, priorité, gravité, composante, mots-clés | Comme indiqué dans l'assistant |
| Milestone cible | La version ; les milestones inactifs sont libérés |
| Autres commentaires | Commentaires. **Les commentaires privés ne sont pas importés** : ils deviendraient visibles à tout le monde qui peut consulter le projet. |
| Activité (résumé, type, priorité, gravité, composante, mots-clés, assigné à, milestone cible, date d'échéance, état) | Historique avec l'auteur original et la date |
| Dépend de / bloque | Dépendances. Les bugs d'autres produits sont trouvés lorsque ce produit a été importé précédemment. |
| Dupliqué de | Un lien *Duplicate* |
| Voir aussi (bugs du même Bugzilla) | Un lien *Relates* |
| Pièces jointes | Pièces jointes, sauf les obsolètes et les privées ; "pièce jointe 12" dans un texte pointe vers la copie |
| Bugs dans des groupes | **Tickets restreints**, avec l'auteur du ticket comme affichage ; l'assigné à voit un ticket restreint de toute façon, ainsi que tout le monde avec *View restricted issues* dans le projet. Les importations avant BuggyWuggy 3.6 ont donné à ces tickets l'étiquette `restricted` à la place, et les ont laissés visibles. |
| `bug 12` et liens vers `…/show_bug.cgi?id=12` | La clé du ticket importé |

**Texte.** Les commentaires Bugzilla sont du texte brut (Bugzilla 5.2 peut également utiliser Markdown, qui est conservé).
L'import échappe ce que Markdown lirait comme mise en forme, donc `*`, `_`, `#` et `<b>` restent comme
ils ont été tapés ; les lignes citées (`> …`) restent des citations, et les lignes indentées (traces d'empilement) sont affichées comme
du code.

**Personnes.** Bugzilla connaît les personnes par leur login, généralement leur adresse e-mail. La partie avant le @
devient le login d'un espace réservé, l'adresse son adresse e-mail, donc l'assistant associe les personnes
aux comptes existants par adresse e-mail.

Non importés : CC, URL, tableau blanc, version, plateforme, OS, drapeaux, votes, suivi du temps, champs personnalisés et balises de commentaires.

**Limites de débit.** Bugzilla n'en a pas. Un import effectue trois requêtes par bug (ses commentaires, activités et pièces jointes), une par personne et une par pièce jointe, plus une page de 100 bugs à la fois.

#### MantisBT {#mantisbt}

L'import MantisBT lit les **tickets** d'un projet MantisBT via l'API REST de MantisBT
(MantisBT 2.0 et versions ultérieures ; MantisBT 1.x n'a que SOAP et ne peut pas être lu), avec le même assistant en quatre étapes.

1. **Connexion.** L'adresse de votre MantisBT, y compris son chemin (par exemple
   `https://mantis.example.org`) ; un lien vers un ticket (`…/view.php?id=12`) fonctionne également. L'API se trouve sous `/api/rest` ou, si le serveur web ne réécrit pas ce chemin, sous `/api/rest/index.php`.
   - Un **jeton API** (*Mon compte → Jetons API*). Le compte n'a besoin que de voir les tickets du projet ;
     l'importateur ne modifie jamais rien dans MantisBT.
   - Sans jeton, seules les informations visibles par les utilisateurs anonymes sont lues, si votre MantisBT autorise
     l'accès anonyme.
   Le jeton est envoyé en tant que l'en-tête `Authorization`, uniquement à MantisBT lui-même.
2. **Projet.** Recherchez une partie du nom du projet. Les sous-projets sont listés séparément (*Sous-projet
   du Magasin en ligne*) et importés séparément : les tickets d'un sous-projet ne font pas partie de l'import
   de son projet parent. Pour un nouveau projet BuggyWuggy, le nom est suggéré, ainsi qu'une clé générée à partir de ce nom.
3. **Correspondance.** MantisBT n'a pas de types de tickets : la gravité *feature* est listée comme `type:feature`
   (suggérée comme *Feature*), toutes les autres gravités comme `type:bug` (suggérée comme *Bug*) ainsi que
   `severity/major` et les semblables. La **priorité** est listée comme `priority/high` (*immediate* et
   *urgent* sont suggérés comme *Highest*, *high*, *normal* et *low* comme *High*, *Medium* et *Low*),
   la **catégorie** comme `component/Backend` ; les **étiquettes** sont des étiquettes.
4. **Démarrer** fonctionne comme pour Forgejo.

Ce qui est importé :

| MantisBT | BuggyWuggy |
|---|---|
| Résumé, auteur du ticket, assigné à, date d'échéance, soumis, mis à jour | Les mêmes champs |
| Désignation des marchandises, étapes pour reproduire, informations supplémentaires | La désignation des marchandises, les deux dernières sous des titres propres |
| Champs personnalisés, plateforme, système d'exploitation, version du système d'exploitation, version du produit, build du produit, reproductibilité | Un tableau à la fin de la désignation des marchandises (uniquement les champs remplis) |
| État, résolution | Fermé à partir de *résolu* ; *dupliqué* définit *Dupliqué*, *ne sera pas corrigé*, *impossible de reproduire*, *non corrigible*, *aucun changement nécessaire* et *suspendu* définissent *Ne sera pas corrigé*. Le moment de la fermeture provient de l'historique. |
| Gravité, priorité, catégorie, étiquettes | Comme indiqué dans l'assistant |
| Corrigé dans la version, sinon version cible | La version ; les versions publiées et obsolètes sont publiées |
| Notes | Commentaires, avec le moment de la note (suivi du temps) comme temps passé. **Les notes privées ne sont pas importées** : elles deviendraient visibles à tout le monde qui peut voir le ticket. |
| Tickets privés | **Tickets restreints**, avec l'auteur du ticket comme affichage ; l'assigné voit un ticket restreint de toute façon, ainsi que tout le monde ayant *Voir les tickets restreints* dans le projet |
| Historique (résumé, priorité, gravité, catégorie, assigné à, version, date d'échéance, état) | Historique avec l'auteur original et la date |
| Parent de / enfant de | Une dépendance : le parent est bloqué par l'enfant |
| Dupliqué de / a un duplicat | Un lien *Dupliqué* |
| Relié à | Un lien *Relie* |
| Fichiers du ticket et de ses notes | Pièces jointes du ticket |
| `#12` et liens vers `…/view.php?id=12` | La clé du ticket importé. Les tickets d'autres projets sont trouvés lorsqu'ils ont été importés précédemment. |

**Texte.** Les textes MantisBT sont du texte brut. L'import échappe ce que Markdown lirait comme
formatage, donc `*`, `_`, `#` et `<b>` restent comme ils ont été tapés ; les lignes citées (`> …`) restent des citations,
et les lignes indentées (traces d'erreur) sont affichées comme du code. Une référence à une note (`~45`) reste du texte.

**Personnes.** MantisBT connaît les personnes par leur nom d'utilisateur. Un espace réservé obtient ce nom d'utilisateur et le nom réel ; MantisBT affiche les adresses e-mail uniquement à ceux qui peuvent les voir (généralement les administrateurs), donc avec le jeton d'un administrateur, l'assistant peut correspondre davantage de personnes aux comptes existants par adresse e-mail.

Non importé : les surveillants, les parrainages, le drapeau collé, l'ETA et la projection, et l'historique des étiquettes
et des champs personnalisés.

**Limites de débit.** MantisBT n'en a pas. Un import lit les tickets 50 à la fois, puis
chaque ticket une fois de plus pour ses notes, historique et relations, et chaque pièce jointe.

#### Un serveur entier {#a-whole-server}

Pour déplacer tous les projets d'un serveur, utilisez une **migration de serveur** au lieu de l'assistant par projet :
une page qui liste chaque projet du serveur, les importe un par un, et affiche à tout moment (même après un rechargement, et pour d'autres administrateurs) lesquels sont terminés, échoués, en attente ou non encore commencés. Un échec affecte uniquement ce projet ; réessayez-le lorsque la cause est résolue.

1. **Administration → Import → Migrations de serveur → Nouvelle migration de serveur.** Choisissez le type de serveur (tous les trackers ci-dessus), entrez son adresse et son jeton (comme dans son assistant) et cliquez sur **Test connection**, puis **Créer**. *Créer des projets lors de l'import* est activé par défaut.
2. **La page de la migration** liste tous les projets du serveur, y compris les sous-projets, avec par projet :
   - la **destination** : un nouveau projet, avec une clé et un nom proposés qui ne sont pas encore utilisés (éditez-les dans la ligne), ou un projet existant ;
   - l'**accès** d'un nouveau projet : *Tout le monde* (les rôles par défaut, comme pour tout nouveau projet) ou *Seulement les personnes propres* pour un projet qui était privé dans la source. Ensuite, le projet ne reçoit pas le groupe *utilisateurs* dans le rôle Utilisateurs ; au lieu de cela, après chaque import, les personnes qui apparaissent dans celui-ci (auteur du ticket, assigné à, commentaires) et peuvent se connecter obtiennent le rôle Utilisateurs. Ajoutez d'autres personnes ultérieurement sous les rôles du projet ;
   - l'**état** : non commencé, en attente (avec sa place dans la file d'attente), en cours, terminé, terminé avec des avertissements, échoué ou ignoré, avec les compteurs et le journal de son dernier import.
3. **Importer** un projet, ou cochez plusieurs et **Importer les sélectionnés**. Les importations s'exécutent **une par une** dans l'ordre où vous les avez lancées, même si vous quittez la page ; après un redémarrage de BuggyWuggy, la file d'attente continue, et un import en cours se termine comme un échec : **À nouveau** l'exécute une fois de plus et n'ajoute que ce qui manque. **Ignorer** marque les projets que vous ne souhaitez pas.
4. **Le mappage** (onglet *Mapping*) est partagé par tous les projets de la migration et rempli au fur et à mesure : les étiquettes rencontrées par un import reçoivent la suggestion de l'assistant (`type:bug` → type de ticket Bug, `priority/high` → priorité Élevée, `component/…` → composante), et les personnes de la source sont associées une fois (par adresse e-mail, sinon comme des espaces réservés) et utilisées pour chaque projet suivant, donc personne n'obtient un second espace réservé. Les modifications s'appliquent aux prochains imports ; ce qui a été importé reste comme il était.
5. **Mettre à jour les références.** Une référence à un ticket d'un projet non encore importé devient un lien vers la source, et un lien ou une dépendance à celui-ci attend. **Mettre à jour les références** transforme ces liens en liens vers les tickets importés et fait les liens et dépendances en attente, sans relire la source. Utilisez-le lorsque le dernier projet est terminé (la page indique combien de liens attendent), ou entre-temps.
6. **Terminer la migration** une fois que vous avez terminé : la page reste comme un enregistrement, en lecture seule.

**Le jeton d'une migration** est conservé, chiffré avec la [clé d'import](#keys-for-secrets), afin que les imports puissent s'exécuter pendant votre absence. Il est supprimé après 24 heures sans utilisation et lorsque la migration est terminée ou supprimée ; la page demande alors à nouveau le jeton. Supprimer une migration ne supprime jamais les projets qu'elle a importés.

#### Progrès, ligne d'état et journal {#progress-status-line-and-log}

Pendant qu'une importation se déroule, **toutes les pages d'administration affichent une ligne d'état** indiquant son progrès et
ce qu'elle fait, par exemple *Ticket 12 sur 140 : #456*, ou *En attente de la limite de taux de api.github.com
jusqu'à 14h05*. La page dédiée à l'importation affiche les compteurs, un bouton **Annuler l'importation** et le journal.

Le journal peut être téléchargé sous forme de fichier texte avec **Télécharger le journal** sur la page d'importation
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Chaque ligne du journal est également écrite dans le
journal d'application, sous le logger `org.buggywuggy.import`, donc avec systemd :

```bash
journalctl -u buggywuggy | grep "Import job"
```

Personne ne reçoit d'e-mail concernant les tickets importés. Les dates sont les originales ; l'entrée d'historique
*Importé depuis* indique la date et l'auteur de l'importation.

**Exécution à nouveau.** **Exécution à nouveau** sur la page d'importation la répète avec les mêmes paramètres. Les tickets
importés précédemment ne sont pas réimportés (même s'ils ont changé dans la source) ; seuls leurs nouveaux commentaires sont ajoutés, et les nouveaux tickets sont importés. Lorsqu'un certain nombre de tickets ont échoué, l'importation se termine en *Échec* avec un avertissement par ticket ; l'exécution à nouveau importe uniquement ceux-ci. Les tickets d'un projet supprimé sont considérés comme non importés.

**Le jeton d'accès d'un assistant n'est jamais stocké** : ni dans la base de données ni dans le journal.
BuggyWuggy le garde en mémoire pendant 24 heures, donc **Exécution à nouveau** fonctionne sans avoir à le taper ; après un redémarrage, on vous le demandera à nouveau. Une [migration du serveur](#a-whole-server) le garde chiffré,
pendant au maximum 24 heures sans utilisation.

### Projets d'exemple {#example-projects}

La page de configuration ajoute trois projets d'exemple, sauf si vous désactivez **Ajouter des projets d'exemple** :
*Projet d'exemple* (`EX`), *Exemple avec des tests* (`TEST`) et *Exemple avec des processus* (`PROC`).
Ils racontent une histoire sur les deux dernières semaines : un client envoie un courriel indiquant que la confirmation du formulaire de contact ne parvient pas, un test le reproduit et bloque une livraison, et un processus intègre un nouveau employé. Les textes sont dans la langue de la page de configuration (anglais, néerlandais, allemand, français, espagnol, italien, portugais ou ukrainien ; les autres langues utilisent l'anglais).

Les personnes d'exemple (`ex.robin`, `ex.tess`, … et le client Sam Peters) ne peuvent pas se connecter : elles n'ont pas de mot de passe. Aucun courriel ou webhook n'a été envoyé pour quoi que ce soit dans les exemples.

Sous **Administration → Importation → Projets d'exemple**, vous pouvez les supprimer : les trois projets avec tous leurs tickets, et les personnes d'exemple (une personne qui est encore utilisée ailleurs est désactivée au lieu de cela). Vous pouvez les ajouter à nouveau là-bas, tant qu'aucun autre projet n'utilise les clés `EX`, `TEST` ou `PROC`.

### Dons {#donation}

BuggyWuggy est un logiciel open source, mais son développement et son soutien prennent du temps. Les organisations peuvent le soutenir via un don annuel optionnel via
[Open Collective](https://opencollective.com/buggywuggy), qui tient un registre public de ce qui entre et ce pour quoi il paie, et envoie les reçus. Un don vient avec un *code de don* pour une année. En dessous du formulaire de connexion, **Soutenir le développement continu de BuggyWuggy** indique si cette installation soutient le projet :

- *Pas encore de soutien — Devenez un souteneur de BuggyWuggy !* lorsque aucun code de don n'a jamais été saisi ;
- *Souteneur actif — Merci de soutenir BuggyWuggy !* pendant que le code de don est valide, avec le nom de l'entreprise lorsqu'il a été donné avec le don (uniquement sur la page de connexion de cette installation, jamais dans une liste publique) ;
- *Soutien expiré — Renouvelez votre contribution annuelle pour continuer à soutenir le développement de BuggyWuggy.* lorsque tous les codes de don ont expiré.

*Cliquez ici pour plus d'informations* explique pourquoi les dons sont importants. Le lien mène, après la connexion en tant qu'administrateur, à **Administration → Don** (les pages d'administration montrent la même demande tant qu'il n'y a pas de code de don valide) :

1. Choisissez le pays (tapez pour chercher) et le nombre d'utilisateurs (par défaut le nombre de comptes actifs). La contribution suggérée est de 7 € par utilisateur par mois aux Pays-Bas, et ailleurs en proportion du prix d'un Big Mac là-bas (l'indice Big Mac de The Economist, inclus avec BuggyWuggy, dernière enquête). La page affiche le montant annuel en devise locale et en euros, la devise de la collecte (converti avec les taux de change de l'enquête). L'entreprise, le contact, l'e-mail et le téléphone sont optionnels : un don peut être anonyme.
2. **Faire un don via Open Collective** donne à ce don un nouveau secret *défi* et une *référence* publique dérivée de celui-ci (par exemple `D-4RTA-P0ZC-7K2D-QX9M`), et ouvre le site de don
(`BUGGYWUGGY_DONATION_SITE`, `/start`), qui transmet à Open Collective avec le montant, un intervalle annuel et la référence comme balise. Payez-y, en tant qu'invité ou *incognito* si vous le souhaitez ; une contribution annuelle récurrente se renouvelle d'elle-même.
3. Open Collective envoie le navigateur de retour (via le `/done` du site de don) à cette page.
   Avant cela, il peut afficher *Veuillez faire attention … votre demande est actuellement redirigée vers donate.buggywuggy.org* : Open Collective le demande pour chaque site qui n'est pas sur sa propre liste de sites de confiance ; si c'est le cas, choisissez **Continuer**.
   Une fois le don payé, le bureau des dons du projet signe un code pour la référence et le met sur le site de don (`/codes/<reference>`). BuggyWuggy le récupère lui-même : immédiatement lorsque le navigateur revient, toutes les quelques minutes dans les heures suivantes, puis quotidiennement pendant 30 jours. **Vérifier maintenant** le récupère immédiatement. Le code est valide pendant une année.
4. **Renouvellement** : à partir d'un mois avant la fin du code, BuggyWuggy cherche quotidiennement un nouveau code de la même référence (une contribution récurrente). Lorsque aucun n'est arrivé deux semaines avant la fin, il envoie un e-mail aux administrateurs une fois.

BuggyWuggy contacte le site de don uniquement pour un don initié par un administrateur, et uniquement pendant qu'il attend son code ; il envoie uniquement la référence. Le défi ne quitte jamais l'installation sauf comme preuve dans les e-mails de retour : la référence est publique, mais seule l'installation qui détient le défi peut montrer qu'un code est le sien.

**La route manuelle**, lorsque cette installation ne peut pas atteindre Internet ou
`BUGGYWUGGY_DONATION_CODE_FETCH` est `false` : la page affiche la référence et le lien Open Collective à ouvrir sur un autre ordinateur. Une fois payé, ouvrez
`https://donate.buggywuggy.org/codes/<reference>` là-bas (ou envoyez la référence à
sales@buggywuggy.org), et collez le code sous **Entrez le code de don**. Les codes des demandes de citation avant Open Collective (`BWL1-…`) peuvent être saisis là-bas également.

**Journalisation** : chaque étape d'un don est enregistrée par `org.buggywuggy.license.donation` avec sa référence : l'URL de départ, l'adresse complète avec laquelle le navigateur est revenu (ce que Open Collective a ajouté), et chaque récupération du code avec son URL, son statut et son résultat. Avec ce journalisateur sur
`DEBUG`, le site de don affiche chaque adresse avant qu'il ne parte, pour le test.

Tant que le code de don est valide, chaque utilisateur peut envoyer des commentaires à feedback@buggywuggy.org avec **Aide → Envoyer des commentaires** (voir le guide utilisateur). L'e-mail passe par le serveur de messagerie propre de BuggyWuggy, avec Reply-To défini à l'adresse e-mail de l'utilisateur. Il contient le nom de l'utilisateur, le nom d'utilisateur et l'adresse e-mail, l'entreprise du don (quand elle est donnée), l'adresse et la version de cette installation, ainsi que le défi et le code de don, dans le texte et dans les en-têtes
`X-BuggyWuggy-Donor-Challenge` et `X-BuggyWuggy-Donor-Code`. En-tête `X-BuggyWuggy-Feedback`
est `compliment`, `bug` ou `feature`. Le compte partagé d'une build de démonstration ne peut pas envoyer de commentaires.

**Le support et la formation** ne sont pas liés aux dons : ils sont proposés par Coderial BV, la partie commerciale derrière BuggyWuggy. Tout utilisateur peut les demander avec
**Aide → Support et formation**, envoyé à `BUGGYWUGGY_SUPPORT_ADDRESS`.

L'explication sur la page de connexion inclut le comic xkcd 2347 « Dependency » de Randall Munroe,
licencié sous CC BY-NC 2.5 et affiché avec cette attribution. Il n'est pas inclus dans BuggyWuggy :
après sa première mise en route, BuggyWuggy le télécharge une fois depuis imgs.xkcd.com vers
`<data directory>/cache/xkcd/` et le sert lui-même, donc les visiteurs ne contactent jamais xkcd.com. Lorsque
le téléchargement échoue (pas d'accès à internet), il essaie à nouveau une fois par jour et la page de connexion affiche uniquement
l'attribution pendant ce temps. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` permet de désactiver le téléchargement.

### Automatisation avec l'API REST {#automating-with-the-rest-api}

Tout ce qui peut être fait dans l'interface web peut également l'être via l'API REST, par exemple à partir
de scripts. La documentation interactive de l'API est disponible à `https://<your-server>/api/docs`; lorsque vous êtes
connecté avec le même navigateur, **Try it out** utilise votre session. Les opérations d'administration
se trouvent sous `/api/v1/admin/` (utilisateurs, groupes, autorisations globales) ; la configuration du projet se trouve sous
`/api/v1/projects/{key}/` (composantes, versions, rôles).

Les scripts et autres programmes se connectent avec un **jeton API personnel**. Chaque utilisateur crée le sien
sous **Profil → Jetons API** (voir le guide utilisateur) ; un jeton fonctionne avec les droits de cet utilisateur,
donc pour un programme, donnez-lui un utilisateur à part avec uniquement les adhésions nécessaires. Envoyez-le avec
chaque demande :

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- Un jeton n'a pas besoin de jeton CSRF, ni de session, ni d'authentification à deux facteurs : l'utilisateur l'a créé après une
  connexion complète. Il peut être **en lecture seule** et peut avoir une **dernière date**.
- BuggyWuggy conserve uniquement un hachage SHA-256 d'un jeton, et affiche le jeton une seule fois, lorsqu'il est créé.
- Un jeton cesse de fonctionner lorsqu'il est supprimé, après sa dernière date, et pendant que son utilisateur n'est pas
  actif. Les jetons sont créés et supprimés uniquement après une connexion dans le navigateur, jamais avec un jeton.
- Les administrateurs voient les jetons d'un utilisateur sur la page de l'utilisateur sous **Administration → Utilisateurs**,
  avec la date à laquelle chaque jeton a été utilisé pour la dernière fois, et peuvent les supprimer.
- Un jeton incorrect obtient 401, un jeton en lecture seule qui tente de modifier quelque chose obtient 403.

### Boucliers Web {#webhooks}

Sous **Administration → Boucliers Web**, les administrateurs créent des boucliers Web : BuggyWuggy envoie ce qui se passe avec les tickets sous forme de JSON à un autre programme, par exemple pour maintenir un autre système à jour ou pour permettre à un programme d'agir sur de nouveaux tickets. Un bouclier Web a une URL (http ou https), les événements qu'il souhaite (`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), et tous les projets ou seulement certains.

- **Le post.** `POST` avec un corps JSON (`"format": "buggywuggy-webhook/1"`) : l'événement, quand, qui l'a fait (`actor`), le ticket tel qu'il est après le changement (clé, URL, résumé, désignation des marchandises, type, état, priorité, projet, auteur du ticket, assigné à, `assigneeGroup` (`{id, name}` ou null), les dates, `restricted`), et pour `issue.changed` les champs modifiés (`changes`, comme dans l'historique), pour `issue.commented` le commentaire (avec `external` pour les commentaires envoyés à un expéditeur extérieur, et `timeSpentMinutes`, null lorsque le commentaire n'a pas de date). Un changement de la date d'un commentaire est un `issue.changed` avec le champ `time_spent`. Les taux de coût et les coûts ne sont jamais envoyés. Pour un **ticket restreint**, le ticket n'a que `id`, `key`, `url`, `status`, `project`, `restricted` et ses dates, `changes` uniquement les noms des champs modifiés, et `comment` uniquement son `id`. **Envoyer un test** envoie l'événement `ping`.
- **En-têtes.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (le même pour chaque tentative de post : utilisez-le pour ignorer une répétition) et `X-BuggyWuggy-Signature: sha256=<hex>`, l'HMAC-SHA256 du corps avec le secret du bouclier Web. Le secret est affiché une seule fois, lors de la création du bouclier Web ou avec **Nouveau secret** ; il est stocké chiffré avec `data-dir/secrets/webhook.key` (gardez ce fichier avec les sauvegardes du répertoire de données).
- **Livraison.** Les événements sont mis en file d'attente dans la même transaction que le changement, donc rien n'est perdu lors d'un redémarrage. Les posts d'un bouclier Web se suivent les uns les autres, dans l'ordre. Un post sans réponse 2xx dans les 10 secondes est réessayé après 1, 2, 4, … minutes (au maximum une heure entre les tentatives), 10 fois, puis est considéré comme échoué ; le suivant continue. Un post échoué peut être réessayé depuis la page du bouclier Web, qui affiche les 50 derniers posts avec leur réponse. Les redirections ne sont pas suivies. Les posts envoyés et échoués sont supprimés après 30 jours.
- **Qui.** Seuls les administrateurs gèrent les boucliers Web, car un bouclier Web envoie le contenu des tickets à toute adresse et peut atteindre des serveurs dans votre propre réseau.

Paramètres (fichier de configuration ou environnement) :

| Paramètre | Valeur par défaut | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | durée d'attente pour une connexion et une réponse |
| `buggywuggy.webhooks.max-attempts` | `10` | nombre d'essais avant qu'un post soit considéré comme échoué |
| `buggywuggy.webhooks.poll-interval` | `5s` | fréquence à laquelle les posts en attente sont examinés |

### Groupes par défaut, rôles et autorisations {#default-groups-roles-and-permissions}

| Groupe | Autorisations globales |
|---|---|
| `administrators` | Administrer BuggyWuggy, créer des projets |
| `users` | Consulter les utilisateurs (nécessaire pour sélectionner des utilisateurs dans les filtres de recherche) |

Chaque nouveau projet reçoit sept **rôles de projet**. Par défaut, le groupe `users` est dans le rôle
*Utilisateurs* et le groupe `administrators` est dans le rôle *Administrateurs* :

| Rôle de projet | Ce que peuvent faire les membres |
|---|---|
| Utilisateurs | Voir le projet, créer des tickets, commenter, modifier et supprimer leurs propres commentaires |
| Développeurs | Tout ce que les Utilisateurs peuvent faire, plus modifier, assigner et transiter les tickets, être assigné à des tickets, lier des tickets et gérer les personnes qui suivent |
| Administrateurs | Tout, y compris supprimer des tickets, modifier et supprimer les commentaires de quelqu'un d'autre, configurer le projet, gérer son budget et ses taux de coût (*Directeur budgétaire*), voir et restreindre les tickets restreints (*Voir les tickets restreints*), gérer les cas d'essai (*Créateur de test*) et les définitions de processus (*Créateur de processus*) |
| Directeurs budgétaires | Voir le projet, être assigné à des tickets et les transiter (pour les étapes de processus) ; *Directeur budgétaire* |
| Testeurs | Voir le projet, créer des tickets, commenter, modifier leurs propres commentaires, joindre des fichiers, être assigné à des tickets et les transiter ; *Créateur de test* |
| Auditeurs | Voir le projet ; *Voir les tickets restreints* |
| Propriétaires de processus | Voir le projet, créer des tickets, commenter, modifier leurs propres commentaires, être assigné à des tickets et les transiter ; *Créateur de processus* |

Les quatre derniers rôles commencent vides dans chaque projet : les administrateurs de projet ajoutent des personnes à ces rôles
sous *Paramètres du projet → Utilisateurs et rôles → Plus de rôles*. Les administrateurs de BuggyWuggy modifient ce que
les rôles peuvent faire sous **Administration → Régimes d'autorisation**, et ajoutent, renomment et suppriment des rôles
sous **Administration → Rôles de projet** (voir le Guide utilisateur, *Régimes d'autorisation*). Un
régime d'autorisation appartient aux projets, pas aux personnes : le régime indique quel rôle détient quelle
autorisation, et chaque projet indique qui a quel rôle. Les projets
peuvent utiliser différents régimes : copiez un régime, modifiez la copie, et choisissez-la dans les paramètres des
projets qui en ont besoin. Un régime garde toujours un détenteur de *Gérer le projet*.

L'autorisation de projet *Directeur budgétaire* (`MANAGE_BUDGET`) détermine qui voit et fixe le budget,
les taux de coût et *Temps requis* d'un projet. Elle n'est pas partie de l'administration globale :
un administrateur de BuggyWuggy qui n'est pas dans un tel rôle du projet ne voit pas les coûts. Pour
donner à quelqu'un uniquement cette autorisation, ajoutez-le au rôle *Directeurs budgétaires* du projet.

L'autorisation de projet *Voir les tickets restreints* (`VIEW_RESTRICTED_ISSUES`) permet à quelqu'un de voir chaque
ticket restreint du projet et de restreindre les tickets ; voir le Guide utilisateur, *Tickets restreints*.
Comme *Directeur budgétaire*, elle n'est pas partie de l'administration globale ; donnez-la en ajoutant quelqu'un au
rôle *Auditeurs* (ou *Administrateurs*) du projet.

L'autorisation de projet *Créateur de test* (`MANAGE_TESTS`) permet à quelqu'un de créer, modifier, archiver et
supprimer les cas d'essai du projet ; voir le Guide utilisateur, *Tests*. Exécuter un test n'a besoin que
de l'autorisation de créer des tickets. Elle est également donnée via le rôle *Administrateurs*.

L'autorisation de projet *Créateur de processus* (`MANAGE_PROCESSES`) permet à quelqu'un de créer, modifier,
archiver et supprimer les définitions de processus du projet ; voir le Guide utilisateur, *Processus*.
Démarrer un processus n'a besoin que de l'autorisation de créer des tickets. Elle est donnée via le rôle
*Administrateurs*. Sur **Administration → Résolutions** vous choisissez les résolutions qui comptent comme terminées
pour une étape de processus (par défaut *Terminé* et *Corrigé*) ; toute autre résolution rejette l'étape.
Les étapes en retard sont vérifiées toutes les minutes (paramètre `buggywuggy.processes.deadline-interval`) ; avec
plusieurs instances de BuggyWuggy sur une même base de données, chaque étape s'escalade une fois.

Notez que les utilisateurs ordinaires peuvent voir chaque projet mais ne peuvent pas travailler sur les tickets jusqu'à ce que vous les ajoutiez (ou un groupe) au rôle *Développeurs* d'un projet. Pour cacher un projet de tout le monde
sauf ses membres, retirez le groupe `users` du rôle *Utilisateurs* du projet.

Les modifications des rôles de projet prennent effet immédiatement ; les utilisateurs n'ont pas besoin de se reconnecter.

## Sauvegarde et restauration {#backup-and-restore}

BuggyWuggy stocke ses données dans deux endroits, et une sauvegarde complète contient les deux :

- la **base de données PostgreSQL** : tout sauf le contenu des fichiers joints ;
- le **répertoire de données** (`BUGGYWUGGY_DATA_DIR`) : les fichiers joints, ainsi que les
  [clés pour les secrets](#keys-for-secrets) dans `secrets/` (sauf si vous les fournissez en tant que variables). Son
  répertoire `cache` n'a pas besoin d'être sauvegardé : BuggyWuggy télécharge à nouveau son contenu lorsqu'il
  manque. Avec [les fichiers joints en stockage objet](#attachment-storage), les fichiers joints
  se trouvent dans le bucket à la place.

Les clés protègent les secrets dans la base de données : gardez des sauvegardes du répertoire `secrets` (ou des variables ou Secret qui contiennent les clés) séparées des sauvegardes de la base de données, là où vous pouvez, et uniquement lisibles par root.

### Base de données {#database}

Effectuez une sauvegarde avec `pg_dump`. Cela produit une capture d'écran cohérente tout en ce que BuggyWuggy continue de fonctionner :

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Restaurez dans une base de données vide, avec BuggyWuggy arrêté :

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### Pièces jointes {#attachment-files}

Les fichiers sont stockés sous `<data directory>/attachments/` avec des noms générés ; la base de données
sait quel fichier appartient à quelle pièce jointe. Les fichiers ne sont jamais modifiés, uniquement ajoutés ou supprimés, donc une simple copie est sûre pendant que BuggyWuggy fonctionne. Sauvegardez d'abord la base de données et les
fichiers juste après ; ensuite, chaque pièce jointe dans la sauvegarde de la base de données a son fichier :

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Restaurez les fichiers dans le répertoire de données avant de démarrer BuggyWuggy, possédés par l'utilisateur
`buggywuggy`. Les fichiers présents dans la copie mais plus présents dans la base de données ne causent aucun problème.

Avec les [pièces jointes en stockage d'objets](#attachment-storage), sauvegardez le bucket (ou la partie
sous le préfixe) de la même manière, après la base de données : activez la versioning du bucket, ou
copiez-le dans un autre bucket ou sur le disque. Les objets ne sont jamais modifiés, uniquement ajoutés ou supprimés :

```sh
aws s3 sync s3://acme-buggywuggy/attachments/ /backup/buggywuggy-files/
```

Testez régulièrement votre procédure de restauration.

### Depuis l'interface web {#from-the-web-interface}

**Administration → Sauvegarde** crée et restaure une sauvegarde complète sans accès en ligne de commande : pour déplacer
BuggyWuggy vers un autre serveur, pour créer une copie de test de la production, ou pour revenir après une erreur.
Pour les sauvegardes planifiées, continuez à utiliser `pg_dump` et une copie du répertoire de données comme indiqué ci-dessus.

**Données de sauvegarde** télécharge `buggywuggy-<host>-<date>.zip` pendant que BuggyWuggy continue de fonctionner. Il contient :

- `database/<table>.copy` : chaque table, lue dans une capture d'écran cohérente, au format `COPY` de PostgreSQL ;
  BuggyWuggy n'a pas besoin de `pg_dump` pour cela. Les sessions de connexion sont exclues.
- `attachments/` : chaque fichier joint de cette capture d'écran.
- `manifest.json`, écrit en dernier : la version de BuggyWuggy et de la base de données, si c'est une
  installation de démonstration, qui a effectué la sauvegarde et quand, un contrôle de somme de vérification SHA-256 de chaque autre fichier, et une
  hachage SHA-256 de chaque [clé pour les secrets](#keys-for-secrets) (pas les clés elles-mêmes). Un téléchargement
  interrompu n'a pas de manifeste et ne peut pas être restauré.

En dessous du bouton, *Clés pour les secrets* liste les clés (authentification à deux facteurs, boucliers web, serveur d'IA,
stockage des pièces jointes et importations) et d'où vient chaque clé : *Variable d'environnement*, *Fichier (…_FILE)* ou *Dossier des secrets*,
avec la variable ou le fichier. Les clés elles-mêmes ne sont jamais affichées et ne sont pas dans la sauvegarde : veillez
à les garder en sécurité séparément.

Le fichier zip contient chaque hachage de mot de passe, chaque adresse e-mail et chaque ticket restreint : gardez-le aussi sécurisé que le
serveur.

**Restaurer les données** demande un tel zip et vérifie tout avant toute modification : le format,
chaque somme de vérification, que la sauvegarde n'est pas d'une version plus récente de BuggyWuggy (une sauvegarde d'une version plus ancienne est
mis à niveau par les migrations normales), que la sauvegarde d'une démonstration va vers une installation de démonstration et une normale
vers une installation normale, et qu'il y a assez d'espace disque. La page indique ensuite ce que la
sauvegarde contient et ce qui arrive à l'authentification à deux facteurs et aux boucliers web :

- **Les mêmes clés** (toujours lorsqu'on restaure sur le serveur qui a créé la sauvegarde) : tout le monde
  garde son authentification à deux facteurs, les boucliers web conservent leurs secrets, et le serveur d'IA garde sa clé API.
  Tous sont comme ils étaient au moment de la sauvegarde.
- **Autres clés** (un autre serveur) : l'authentification à deux facteurs est réinitialisée (les utilisateurs la configurent à nouveau lors de leur
  prochaine connexion), les boucliers web sont désactivés sans secret, et la clé API du serveur d'IA est
  supprimée (saisissez-la à nouveau sous **Administration → Serveur d'IA** ; les sauvegardes de BuggyWuggy 3.2.3 et
  plus anciennes ne conservent pas cette clé, et alors la clé API est conservée). Pour éviter cela, donnez les clés du serveur ancien au nouveau
  serveur avant la restauration, avec BuggyWuggy arrêté : copiez le répertoire `secrets`,
  ou utilisez `secrets export` (voir [Clés pour les secrets](#keys-for-secrets)).

Après une restauration, BuggyWuggy vérifie ses propres clés au démarrage, pas celles de la sauvegarde.

Pour confirmer, tapez `RESTORE` et votre mot de passe (et le code de votre deuxième facteur si vous en avez
un ; les administrateurs qui se connectent avec la signalisation unique doivent s'être connectés au maximum 15 minutes
auparavant). Pendant la restauration, chaque page affiche sa progression et l'API répond 503 ; les tâches en arrière-plan
s'interrompent. BuggyWuggy charge d'abord la sauvegarde dans un schéma séparé `bw_restore`, la met à niveau là-bas,
stocke ensuite les pièces jointes de la sauvegarde à côté des actuelles (en ignorant celles qu'il a déjà), puis
remplace toutes les données en une seule transaction. Seulement après cela, il supprime les pièces jointes qui n'étaient que dans les données remplacées. Si quelque chose échoue, les données et les pièces jointes restent comme elles étaient. Les e-mails,
les notifications et les appels de boucliers web qui étaient toujours en attente dans la sauvegarde ne sont pas envoyés. Ensuite, tout le monde est déconnecté, et se connecte avec les comptes de la sauvegarde.

**Vérifier les pièces jointes existantes avec SHA-256.** Une pièce jointe qui est déjà stockée avec la
taille du fichier de la sauvegarde est considérée comme ce fichier : son nom est une clé aléatoire qui n'est jamais utilisée
pour d'autres contenus. Un fichier qui a été endommagé sans changer sa taille (un disque défectueux, un bloc partiellement recouvert) resterait endommagé. Cochez *Vérifier les pièces jointes existantes avec SHA-256*
pour lire chaque tel fichier, le comparer avec le hachage de la sauvegarde et remplacer un fichier endommagé par la copie de la sauvegarde. La restauration prend alors plus de temps : toutes les pièces jointes sont lues une fois, depuis le
seau avec [S3](#attachment-storage). La dernière restauration sur la page indique combien de fichiers ont été
remplacés.

**Où l'upload attend.** Le zip téléchargé est conservé dans `<data directory>/restore/` jusqu'à ce que la
restauration commence ou que vous choisissiez un autre fichier. Avec [pièces jointes en S3](#attachment-storage) il est
stocké dans le seau également, sous `restore/` (`BUGGYWUGGY_S3_RESTORE_PREFIX`), avec une copie de travail dans le répertoire temporaire : sur une plateforme sans disque persistant aucun volume n'est nécessaire
pour cela. Un nouvel upload supprime le précédent.

Exigences :

- l'utilisateur de la base de données peut créer un schéma dans la base de données (il en est le propriétaire, comme indiqué dans [Préparation de la base de données](#preparing-the-database)) ; le contrôle indique cela lorsqu'il ne peut pas le faire ;
- de l'espace disque libre pour le zip téléchargé (dans le répertoire de données, ou avec S3 dans le répertoire temporaire) et, lorsque les pièces jointes sont stockées dans le répertoire de données, pour les pièces jointes de la sauvegarde, qui sont stockées à côté des actuelles ;
- un proxy inverse qui permet le téléchargement du zip : les modèles dans [docs/reverse-proxy](../../reverse-proxy/) autorisent toute taille et une heure pour `/api/v1/admin/restore` uniquement. Mettez à jour votre propre configuration de proxy de la même manière.

Seuls les administrateurs (*Administrer BuggyWuggy*) peuvent créer ou restaurer une sauvegarde. La dernière restauration est affichée sur la page et enregistrée dans le journal du serveur.

## Mise à niveau {#upgrading}

1. Créez une sauvegarde (voir ci-dessus).
2. Construisez ou téléchargez la nouvelle version `buggywuggy.jar`.
3. Arrêtez BuggyWuggy, remplacez le jar et redémarrez-le.

Une nouvelle version peut avoir de nouvelles configurations. Votre fichier de configuration n'est jamais modifié ; pour voir toutes les configurations de la nouvelle version, imprimez le modèle avec
`java -jar buggywuggy.jar config-template` et comparez.

Les modifications de base de données sont appliquées automatiquement au démarrage et sont enregistrées dans la table
`flyway_schema_history`. Ne rétrogradez pas vers un jar plus ancien après une mise à niveau qui a modifié la
base de données ; restaurez plutôt la sauvegarde.

### De 1.x vers 2.0 {#from-1x-to-20}

La version 2.0 ajoute le suivi du temps, les groupes d'assignés, les tickets restreints, les tests et les processus (voir les
[notes de publication](../../release-notes-2.0.md)). L'upgrade est le même qu'à l'habitude : faire une sauvegarde,
remplacer le jar, le démarrer. Une base de données 1.x commence par appliquer les migrations de sa propre version 1.x, puis celles de 2.0 (V100 à V109), qui :

- donnent au rôle *Administrateurs* les nouvelles autorisations de projet *Directeur budgétaire*, *Afficher les tickets restreints*, *Créateur de test* et *Créateur de processus*, dans chaque régime d'autorisation ;
- ajoutent les rôles vides *Directeurs budgétaires*, *Testeurs*, *Auditeurs* et *Propriétaires de processus* avec leurs autorisations dans chaque schéma (un rôle avec un tel nom qui existe déjà est conservé) ; dans le régime d'autorisation par défaut, *Directeurs budgétaires*, *Testeurs* et *Propriétaires de processus* peuvent également être assignés des tickets et les faire passer d'un état à un autre, ce qui leur permet d'effectuer les étapes de processus attribuées à leur rôle ;
- ajoutent les types de ticket *Test* et *Processus* après *Fonctionnalité* ;
- marquent les résolutions *Corrigé* et *Terminé* comme *Compte comme terminé* (voir **Administration → Résolutions**) ;
- laissent chaque ticket existant tel quel : non restreint, dans aucune file de groupe, sans temps.

Rien d'autre n'est nécessaire : il n'y a pas de nouveaux paramètres requis, et l'interface web et les modèles de courriel de 2.0 sont inclus dans le jar. Les modèles de courriel que vous avez modifiés vous-même sont conservés ; les trois nouveaux modèles pour les processus commencent avec le texte du jar. Retournez uniquement à 1.x en restaurent la sauvegarde.

### Déploiement automatique sur un serveur de test {#automatic-deployment-to-a-test-server}

Le workflow CI (`.forgejo/workflows/ci.yml`) peut installer chaque build réussi de `main` sur
un serveur de test : après l'opération `build`, l'opération `deploy-test` copie le jar via SSH et exécute
[`deploy/buggywuggy-deploy`](../../../deploy/buggywuggy-deploy) sur le serveur avec sudo. Ce script :

1. crée une sauvegarde de la base de données avec `pg_dump` dans `/var/backups/buggywuggy/` (accessible uniquement
   par root ; les 10 dernières sont conservées). Si la sauvegarde échoue, il s'arrête : rien n'est installé et la
   version en cours continue de fonctionner ;
2. installe le jar en tant que `/opt/buggywuggy/buggywuggy.jar`, en conservant l'ancien sous forme de
   `buggywuggy.jar.previous` ;
3. redémarre le service et attend jusqu'à trois minutes jusqu'à ce que `/actuator/health` rapporte `UP`.
   Si ce n'est pas le cas, il remet l'ancien jar, redémarre à nouveau, nomme la sauvegarde de l'étape 1
   et l'opération échoue.

Les données sur le serveur de test sont conservées : une nouvelle version applique uniquement ses migrations de base de données, comme
avec tout [upgrade](#upgrading). Ces migrations ne sont pas annulées lorsqu'on remet l'ancien jar.
Si la version précédente ne démarre plus après un déploiement échoué, restaurez la sauvegarde mentionnée dans le journal de l'opération (voir [Base de données](#database), avec la sauvegarde de
`/var/backups/buggywuggy/`).

**Le serveur de test.** Installez BuggyWuggy comme décrit ci-dessus (Java 25, PostgreSQL,
[service systemd](#running-as-a-service-systemd), éventuellement un
[proxy inverse](#https-with-a-reverse-proxy)), `curl` et `pg_dump` (package
`postgresql-client`, au moins la version du serveur de base de données ; elle vient avec le
package `postgresql`). Ensuite, créez un utilisateur pour les déploiements qui ne peut exécuter que le script de déploiement en tant que root :

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

Le script lit le port et les paramètres de la base de données (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) depuis `/etc/buggywuggy/buggywuggy.env` ; il lit
ce fichier, il ne l'exécute pas. Le service, les chemins et le nombre de sauvegardes à conserver sont au
début du script.

**Une clé SSH pour le workflow.** Créez un couple de clés sans mot de passe, uniquement pour cela, et autorisez-la pour l'utilisateur `deploy` sur le serveur de test :

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** Dans les paramètres du dépôt, sous *Actions* :

| Type | Nom | Valeur |
|---|---|---|
| Variable | `DEPLOY_HOST` | Le nom d'hôte du serveur de test. Sans cela, l'opération `deploy-test` est ignorée. |
| Variable | `DEPLOY_USER` | Optionnel ; par défaut `deploy`. |
| Secret | `DEPLOY_SSH_KEY` | Le contenu de `deploy_key` (la clé privée). |
| Secret | `DEPLOY_KNOWN_HOSTS` | Le contenu de `known_hosts` : l'opération ne se connecte qu'à un serveur avec cette clé d'hôte. |

Ensuite, supprimez localement `deploy_key`. Le runner Forgejo doit pouvoir atteindre le serveur de test
sur le port 22. L'opération s'exécute uniquement sur les pushes vers `main` ; les demandes de tirage et autres branches sont construites et testées, mais pas déployées.

## Surveillance {#monitoring}

| URL | Objectif |
|---|---|
| `/actuator/health` | Retourne `{"status":"UP"}` lorsque l'application et sa base de données sont en bonne santé. Utilisez-la pour les balanceurs de charge et la surveillance. |
| `/actuator/health/liveness` | `UP` pendant que l'application elle-même fonctionne, également lorsque la base de données est hors ligne : pour un test de vivacité, afin qu'une panne de base de données ne la redémarre pas. |
| `/actuator/health/readiness` | `UP` lorsque l'application a démarré et que sa base de données répond : pour un test de prêts. |
| `/actuator/info` | Informations de base sur l'application. |
| `/api/docs` | Documentation interactive de l'API. |
| `/api/openapi` | La description OpenAPI de l'API REST, pour générer des clients API. |

L'application enregistre les journaux sur la sortie standard. Avec systemd, consultez-les avec `journalctl -u buggywuggy`.

## Dépannage {#troubleshooting}

**L'application ne démarre pas : "Connection refused" ou "password authentication failed".**
Vérifiez `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` et `BUGGYWUGGY_DB_PASSWORD`, et vérifiez que
PostgreSQL accepte les connexions depuis cet hôte (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Activez l'extension une seule fois en tant qu'utilisateur administrateur (voir [Préparation de la base de données](#preparing-the-database))
et redémarrez.

**"BuggyWuggy ne démarre pas : une clé pour les secrets dans la base de données est manquante ou incorrecte".**
Une clé qui a chiffré les secrets dans la base de données a disparu, ou une autre clé a été donnée (par exemple
après un déplacement vers un nouveau matériel ou vers Kubernetes, ou un répertoire de données perdu). Donnez la clé originale
de nouveau ; le message indique la variable et le fichier qu'il a cherché. Ne laissez pas BuggyWuggy créer
une nouvelle clé : voir [Clés pour les secrets](#keys-for-secrets), également pour ce qu'il faut faire si la clé est vraiment
perdue.

**"Il n'y a pas de clé … BUGGYWUGGY_SECRETS_GENERATE est faux".**
Une nouvelle installation sans clés : générez-les avec `java -jar buggywuggy.jar secrets generate`
et donnez-les comme décrit dans [Clés pour les secrets](#keys-for-secrets).

**Sur Kubernetes : "Invalid value '${BUGGYWUGGY_PORT:8080}' for configuration property 'server.port'".**
Kubernetes donne à chaque pod des variables pour chaque Service dans son espace de noms ; pour un Service nommé
`buggywuggy` l'une d'entre elles est `BUGGYWUGGY_PORT=tcp://…`, que BuggyWuggy lit comme son port. Définissez
`enableServiceLinks: false` dans la spécification du pod, comme le font les [exemples](#running-on-kubernetes).

**Aucun courriel n'arrive.**
Ouvrez **Administration → Courriel**. Si cela indique que l'envoi de courriel n'est pas configuré, définissez
`buggywuggy.mail.host` et redémarrez. Sinon utilisez **Envoyer un courriel de test** : un message d'erreur du
serveur de courriel est affiché immédiatement. Les courriels qui ont échoué plusieurs fois sont listés avec leur erreur et
peuvent être envoyés à nouveau. Vérifiez également que les utilisateurs ont une adresse courriel, n'ont pas désactivé les notifications
dans leur profil, et souvenez-vous que les courriels sont combinés et envoyés après une minute de calme.

**Le journal indique "a template could not be written".**
BuggyWuggy n'a trouvé aucun fichier de configuration et ne peut pas en créer un à l'emplacement indiqué dans le message.
Cela est inoffensif : il démarre avec les paramètres par défaut intégrés et les variables d'environnement. Créez
vous-même le fichier avec `java -jar buggywuggy.jar config-template`, voir
[Fichier de configuration](#configuration-file).

**Mes modifications dans le fichier de configuration n'ont aucun effet.**
Vérifiez sur **Administration → Courriel** quel fichier de configuration est utilisé, que vous avez supprimé le `#`
devant le paramètre *et* devant les clés au-dessus, que l'indentation n'a pas changé,
et que vous avez redémarré BuggyWuggy. Vérifiez également que le paramètre n'est pas défini en tant que variable d'environnement
aussi (pour systemd dans `/etc/buggywuggy/buggywuggy.env`).

**Une importation échoue avec "The server refused the access token" ou "may not read".**
Le jeton est incorrect, expiré, ou manque l'accès en lecture aux dépôts ou aux tickets. Créez-en un nouveau dans
Forgejo sous *Paramètres → Applications*, sur GitHub sous *Paramètres → Paramètres du développeur*, ou dans
GitLab sous *Préférences → Jetons d'accès* (portée `read_api`). Pour Jira Cloud, entrez l'adresse courriel du compte qui possède le jeton API ; pour un jeton d'accès personnel Jira, laissez le nom d'utilisateur vide. Redmine ignore les clés API, et les noms d'utilisateurs et mots de passe, jusqu'à ce qu'un administrateur active
*Enable REST web service* (*Administration → Paramètres → API*). Trac répond "No XML-RPC
interface" lorsque le plugin TracXMLRPC est manquant ou désactivé, et "may not read" lorsque l'utilisateur manque de l'autorisation XML_RPC. Pour un
dépôt privé, l'utilisateur du jeton doit pouvoir voir le dépôt ; pour une organisation GitHub qui le requiert, le
jeton doit être approuvé (ou autorisé via SSO) par l'organisation.

**Une importation semble se bloquer.**
Regardez la ligne d'état : elle attend probablement la limite de taux de la source, et indique jusqu'à
quand. Les importations de GitHub attendent au maximum une heure à la fois. Le journal sur la page d'importation, ou
`journalctl -u buggywuggy`, montre ce qu'elle a fait dernièrement.

**Les pièces jointes d'une importation GitHub n'ont pas été copiées.**
GitHub ne fournit les fichiers des dépôts privés qu'à un navigateur connecté. Les textes conservent les liens vers les originaux ; le journal liste chaque fichier qui n'a pas été copié.

**Une importation est "Interrupted".**
BuggyWuggy a été arrêté pendant que l'importation se déroulait. Utilisez **Courez encore** : ce qui a déjà été importé est
ignoré.

**J'ai perdu le jeton de configuration.**
Redémarrez BuggyWuggy. Tant qu'aucun administrateur n'a été créé, un nouveau jeton est écrit dans le
journal à chaque démarrage. Sinon, définissez `BUGGYWUGGY_SETUP_TOKEN`.

**La connexion fonctionne, mais chaque modification échoue avec "403 Forbidden".**
Le navigateur doit renvoyer le cookie `XSRF-TOKEN` en tant qu'en-tête. Cela échoue lorsque un proxy supprime les cookies ou les en-têtes, ou lorsque BuggyWuggy est atteint via des noms d'hôte différents. Assurez-vous que les utilisateurs utilisent toujours une seule URL, et que le proxy transmet les cookies sans modification.

**Les utilisateurs sont déconnectés immédiatement après HTTPS, ou ne peuvent pas se connecter via HTTP simple.**
`BUGGYWUGGY_SECURE_COOKIES=true` ne fonctionne qu'en HTTPS. Utilisez `false` pour les installations de test en HTTP simple.
