<!-- source: installation.md 52a4bc3a9d4e690f4e0615386253c05054c60816 machine -->
# Guia de Instalação do BuggyWuggy {#buggywuggy-installation-guide}

Este guia explica como instalar, configurar, executar, fazer backup e atualizar um servidor BuggyWuggy.

> **Status:** O BuggyWuggy está em fase inicial de desenvolvimento. É adequado para testes e uso interno pequeno.
> As versões lançadas estão na
> [página de lançamentos no GitHub](https://github.com/LibrePlan/BuggyWuggy/releases); você também
> pode compilá-lo a partir da fonte. A administração é parcialmente feita através da API REST (veja
> [Administração](#administration)).

## Conteúdo {#contents}

1. [Visão geral](#overview)
2. [Requisitos](#requirements)
3. [Preparando o banco de dados](#preparing-the-database)
4. [Obtendo o BuggyWuggy](#getting-buggywuggy)
   - [Baixando uma versão](#downloading-a-release)
   - [Construindo a partir da fonte](#building-from-source)
5. [Configuração](#configuration)
   - [Armazenamento de anexos](#attachment-storage)
     - [Movendo anexos manualmente](#moving-attachments-by-hand)
   - [E-mail](#e-mail)
   - [Ocorrências por e-mail](#issues-from-e-mail)
   - [Autenticação de dois fatores](#two-factor-login)
   - [Chaves para segredos](#keys-for-secrets)
   - [Sinal único](#single-sign-on)
6. [Executando o BuggyWuggy](#running-buggywuggy)
7. [Configuração inicial](#first-time-setup)
8. [Executando como um serviço (systemd)](#running-as-a-service-systemd)
9. [HTTPS com um proxy reverso](#https-with-a-reverse-proxy)
10. [Executando em um contêiner](#running-in-a-container)
    - [Executando no Kubernetes](#running-on-kubernetes)
11. [Administração](#administration)
    - [Armazenamento](#storage)
    - [Idiomas](#languages)
    - [Importando de outros rastreadores](#importing-from-other-trackers)
    - [Projetos de exemplo](#example-projects)
    - [Doação](#donation)
12. [Backup e restauração](#backup-and-restore)
13. [Atualização](#upgrading)
    - [Implantação automática em um servidor de teste](#automatic-deployment-to-a-test-server)
14. [Monitoramento](#monitoring)
15. [Solução de problemas](#troubleshooting)

## Visão geral {#overview}

BuggyWuggy é uma única aplicação Java (um único arquivo `.jar`) que contém tanto o servidor quanto
a interface web. Ela armazena seus dados no PostgreSQL e os arquivos anexos às ocorrências em um diretório de dados no disco. Ela não precisa de outros serviços: nenhum motor de busca, nenhuma fila de mensagens e nenhum cache.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- O esquema do banco de dados é criado e atualizado automaticamente quando a aplicação inicia.
- A busca utiliza a busca de texto completo integrada ao PostgreSQL. Não há um índice separado que precise
  ser reconstruído.
- As sessões de login são armazenadas no PostgreSQL. Um reinício não desloga os usuários, e várias
  instâncias podem compartilhar um único banco de dados.

## Requisitos {#requirements}

| Componente | Versão | Notas |
|---|---|---|
| Java | 25 | Apenas um tempo de execução Java é necessário para *executar* o BuggyWuggy; a construção também precisa do JDK. |
| PostgreSQL | 16 ou mais recente | O `pg_trgm` extension deve estar disponível (ele faz parte dos pacotes padrão do PostgreSQL). |
| Sistema operacional | Qualquer um que execute Java 25 | Estas instruções usam Linux. |
| Memória | 1 GB de RAM para a aplicação | Mais para instalações grandes. |

Para **construir** a partir da fonte, você também precisa de Git e acesso à internet. Maven e Node.js não precisam estar instalados: o wrapper do Maven incluído (`./mvnw`) baixa o Maven, e a construção baixa sua própria cópia do Node.js para a interface web.

## Preparando o banco de dados {#preparing-the-database}

Crie um usuário do banco de dados e um banco de dados de propriedade desse usuário. Escolha sua própria senha:

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

O BuggyWuggy cria todas as tabelas por si mesmo na primeira inicialização. Ele também ativa a extensão `pg_trgm`.
Se o usuário do banco de dados não estiver autorizado a criar extensões, ative-a uma vez como superusuário:

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Experimentando com Docker {#trying-it-out-with-docker}

Para um teste rápido, você pode iniciar o PostgreSQL com Docker. O repositório contém um
`compose.yaml` que inicia o PostgreSQL 16 com usuário, senha e banco de dados todos configurados para
`buggywuggy`:

```sh
docker compose up -d
```

Não use essas credenciais padrão em produção.

## Obtenha o BuggyWuggy {#getting-buggywuggy}

O BuggyWuggy é um único arquivo, `buggywuggy.jar`. Faça o download dele a partir de um lançamento ou construa-o você mesmo.

### Baixando uma versão {#downloading-a-release}

Cada versão é publicada na
[página de releases no GitHub](https://github.com/LibrePlan/BuggyWuggy/releases). Uma release tem:

| Arquivo | Conteúdo |
|---|---|
| `buggywuggy-<version>.jar` | O próprio BuggyWuggy: servidor e interface web. |
| `buggywuggy-<version>.jar.sha256` | O checksum SHA-256 do jar. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | Os SBOMs (CycloneDX): as bibliotecas no servidor e na interface web. |

Baixe o jar e seu checksum, verifique o jar e instale-o sob seu nome usual:

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Cada release é construída e testada a partir de sua tag de versão (`v<version>`) no repositório, então seu
código-fonte é essa tag.

### Compilação a partir da fonte {#building-from-source}

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

O resultado é um único arquivo: `server/target/buggywuggy.jar`. Copie-o para o servidor, por
exemplo para `/opt/buggywuggy/buggywuggy.jar`.

Executar os testes (`./mvnw package` sem `-DskipTests`) também precisa de Docker, pois os testes
iniciam seu próprio contêiner PostgreSQL. Veja o README para executar testes sem Docker.

## Configuração {#configuration}

BuggyWuggy é configurada com variáveis de ambiente ou um [arquivo de configuração](#configuration-file):

| Variável | Padrão | Descrição |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | URL JDBC do banco de dados. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Usuário do banco de dados. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Senha do banco de dados. **Sempre defina isso em produção.** |
| `BUGGYWUGGY_PORT` | `8080` | Porta HTTP na qual a aplicação escuta. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Quanto tempo um login ocioso permanece válido, por exemplo `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Defina como `true` quando os usuários acessam BuggyWuggy por meio de HTTPS (recomendado). O cookie da sessão então é enviado apenas por meio de HTTPS. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(aleatório, escrito no log)* | Token fixo para a instalação inicial. Útil para instalações automatizadas. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relativo ao diretório de trabalho) | Diretório para arquivos de anexos (a menos que sejam [armazenados em S3](#attachment-storage)), backups carregados e, a menos que sejam fornecidos de outra forma, [chaves para segredos](#keys-for-secrets). É criado se necessário e deve ser gravável por BuggyWuggy. Use um caminho absoluto em produção, por exemplo `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | Onde os arquivos de anexos são armazenados: `file` (no diretório de dados) ou `s3` (em armazenamento de objetos compatível com S3); veja [Armazenamento de anexos](#attachment-storage). |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Tamanho máximo do arquivo que pode ser anexado, por exemplo `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Tamanho máximo total dos arquivos em um único upload. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Onde os usuários obtêm o código-fonte, mostrado em Ajuda → Sobre. A AGPL exige que se ofereça o código da versão que você executa: aponte para seu próprio repositório se você modificou BuggyWuggy. |
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | O número máximo de ocorrências que uma lista de ocorrências como PDF ou ODT pode ter; veja [Relatórios](#reports). |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | O número máximo de entradas de tempo que um relatório de tempo pode ter. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Com sinal único: quem pode se autenticar com uma senha (`all`, `system-admins`, `none`); veja [Sinal único](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: cada usuário se autentica com um código de um aplicativo autenticador além da senha; veja [Autenticação de dois fatores](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | O nome que os aplicativos autenticadores mostram com o código, por exemplo `BuggyWuggy ACME` quando os usuários têm várias instalações. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`, `BUGGYWUGGY_STORAGE_KEY` | *(os arquivos em `<data directory>/secrets/`)* | As chaves para segredos no banco de dados, em Base64; veja [Chaves para segredos](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Crie uma chave faltante para segredos quando isso não perca nada (uma nova instalação). Defina como `false` onde o disco não é mantido, por exemplo em [Kubernetes](#running-on-kubernetes); BuggyWuggy então não inicia sem as chaves. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Escreva um [modelo de arquivo de configuração](#configuration-file) na primeira inicialização quando não houver nenhum. Defina como `false` em contêineres. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Baixe o quadrinho xkcd do texto de doação na página de login uma vez de imgs.xkcd.com (veja [Doação](#donation)). `false`: BuggyWuggy nunca entra em contato com xkcd.com, e a página de login mostra apenas a atribuição do quadrinho. |
| `BUGGYWUGGY_DONATION_SITE` | `https://donate.buggywuggy.org` | O site de doação: seu `/start` encaminha o navegador para Open Collective, e `/codes/<reference>` armazena os códigos de doação assinados (veja [Doação](#donation)). |
| `BUGGYWUGGY_DONATION_CODE_FETCH` | `true` | Obtenha o código de doação de uma doação iniciada por um administrador diretamente do site de doação. `false`: BuggyWuggy nunca entra em contato com o site de doação; insira o código manualmente. |
| `BUGGYWUGGY_SUPPORT_ADDRESS` | `sales@coderial.com` | Onde **Ajuda → Suporte e formação** envia solicitações para serviços pagos e treinamento (Coderial BV). |

**Valores de arquivos (`_FILE`).** Cada variável `BUGGYWUGGY_…` também pode ser fornecida com o mesmo nome com `_FILE`: o caminho de um arquivo que contém o valor, como um segredo montado Kubernetes ou
Docker. Por exemplo `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Uma quebra de linha
no final do arquivo é ignorada. Isso mantém senhas fora do ambiente do
processo e fora de `docker inspect`. Quando ambos `BUGGYWUGGY_X` e `BUGGYWUGGY_X_FILE` são definidos,
`BUGGYWUGGY_X` é usado e o log avisa; um `_FILE` que não pode ser lido para BuggyWuggy
no início. (A própria `spring.config.import=configtree:/run/secrets/` do Spring Boot também funciona.)

Como BuggyWuggy é uma aplicação Spring Boot, qualquer configuração padrão Spring Boot também pode ser fornecida como uma variável de ambiente. Uma que é útil atrás de um proxy reverso:

| Variável | Valor recomendado | Descrição |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Confie nos cabeçalhos `X-Forwarded-*` do seu proxy reverso, para que a aplicação saiba o esquema original (HTTPS) e o host. Apenas defina isso quando BuggyWuggy **só** pode ser acessado por meio do proxy. |

Proteção de login está integrada: após 5 tentativas de login falhadas para o mesmo nome de usuário a partir do
mesmo endereço, tentativas futuras são recusadas por 15 minutos, assim como todos os logins de um
endereço com 50 tentativas falhadas para qualquer nome de usuário (configurações `buggywuggy.security.login-throttle.*`).
Atrás de um proxy reverso, isso depende do proxy passar o endereço real do cliente; veja
[HTTPS com um proxy reverso](#https-with-a-reverse-proxy).

### Arquivo de configuração {#configuration-file}

Em vez de variáveis de ambiente, você pode usar um arquivo de configuração em YAML. Cada configuração tem
um nome no arquivo. O BuggyWuggy lê o arquivo de um desses lugares:

- um local que você dá com `--spring.config.additional-location=file:<path>` ou a
  variável de ambiente `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, por exemplo
  `/etc/buggywuggy/application.yml`;
- caso contrário `config/application.yml` ou `application.yml` no diretório de trabalho (o
  diretório do qual o BuggyWuggy é iniciado).

**Modelo.** Quando o BuggyWuggy inicia e não encontra um arquivo de configuração, ele escreve um com todas
as configurações, seus valores padrão e uma explicação, tudo comentado. Ele vai para o local
dado com `--spring.config.additional-location` se houver um (prefixe o local com
`optional:`, como em `optional:file:/etc/buggywuggy/application.yml`, para que o BuggyWuggy possa iniciar
enquanto o arquivo ainda não existe), caso contrário para `config/application.yml` no diretório de trabalho.
O log nomeia o arquivo. Ele é legível apenas para seu proprietário e grupo, e um arquivo existente nunca é sobrescrito. Quando o BuggyWuggy não pode escrever lá, por exemplo sob
systemd (veja abaixo), o log diz isso e o BuggyWuggy inicia normalmente. Você sempre pode imprimir o
modelo sozinho, sem iniciar o BuggyWuggy:

```sh
java -jar buggywuggy.jar config-template > application.yml
```

Para alterar uma configuração, remova o `#` em frente a ela e em frente às chaves às quais ela pertence,
mantenha a indentação, e reinicie o BuggyWuggy. Linhas que começam com `##` são explicações. Defina
`BUGGYWUGGY_CONFIG_GENERATE=false` para impedir que o BuggyWuggy escreva o modelo.

**Qual arquivo é usado.** **Administração → E-mail** mostra o arquivo de configuração que o BuggyWuggy
realmente leu, sob *Arquivo de configuração*.

**Arquivo ou variável de ambiente.** Defina cada configuração em um lugar: no arquivo ou como uma
variável de ambiente, não ambos. Quando uma configuração está em ambos os lugares, qual é usada varia
por configuração.

Exemplo:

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

O arquivo contém senhas: faça com que ele seja legível apenas para root e o grupo `buggywuggy`
(`chmod 640`, `chown root:buggywuggy`).

**Urgência do TaskWarrior.** Os coeficientes do cálculo de urgência são definidos sob
`buggywuggy.taskwarrior.urgency`; veja [Urgência do TaskWarrior](taskwarrior.md#configuration).

### Armazenamento de anexos {#attachment-storage}

Por padrão, os arquivos anexados são armazenados no diretório de dados, sob `attachments/`. Eles podem
ser armazenados em um bucket de um armazenamento de objetos compatível com S3 em vez disso: AWS S3, ou outro serviço
com a API S3, auto-hospedado ou não (os testes são executados contra
[Garage](https://garagehq.deuxfleurs.fr)). Use o armazenamento de objetos quando o servidor não tiver
um disco persistente próprio (uma plataforma de contêineres), ou para manter anexos grandes fora do
disco do servidor. O banco de dados permanece em PostgreSQL de qualquer forma.

| Configuração | Variável de ambiente | Padrão | Descrição |
|---|---|---|---|
| `buggywuggy.attachment-storage.type` | `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | `file`: em `<data directory>/attachments/`. `s3`: no bucket abaixo. |
| `buggywuggy.attachment-storage.s3.bucket` | `BUGGYWUGGY_S3_BUCKET` | *(nenhum)* | O bucket. Ele deve existir; BuggyWuggy não o cria. |
| `buggywuggy.attachment-storage.s3.prefix` | `BUGGYWUGGY_S3_PREFIX` | `attachments/` | Coloque na frente de cada nome de objeto, para que o bucket possa conter outras coisas também. Pode estar vazio. |
| `buggywuggy.attachment-storage.s3.endpoint` | `BUGGYWUGGY_S3_ENDPOINT` | *(AWS S3)* | O endereço de um serviço compatível com S3, por exemplo `https://s3.example.org`. |
| `buggywuggy.attachment-storage.s3.region` | `BUGGYWUGGY_S3_REGION` | *(ver abaixo)* | A região, por exemplo `eu-central-1`. Serviços auto-hospedados normalmente têm um nome fixo, como `garage` para Garage. |
| `buggywuggy.attachment-storage.s3.path-style-access` | `BUGGYWUGGY_S3_PATH_STYLE_ACCESS` | `false` | `true`: enderece o bucket como `<endpoint>/<bucket>` em vez de `<bucket>.<endpoint>`. A maioria dos serviços auto-hospedados precisa de `true`. |
| `buggywuggy.attachment-storage.s3.access-key-id` | `BUGGYWUGGY_S3_ACCESS_KEY_ID` | *(ver abaixo)* | A chave de acesso. |
| `buggywuggy.attachment-storage.s3.secret-access-key` | `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` | *(ver abaixo)* | O segredo da chave de acesso. Melhor fornecido como um arquivo com `BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE` (veja [Configuração](#configuration)). |
| `buggywuggy.backup.s3-prefix` | `BUGGYWUGGY_S3_RESTORE_PREFIX` | `restore/` | Onde um backup carregado aguarda até que seja restaurado, no mesmo bucket; veja [Da interface web](#from-the-web-interface). |

As configurações deixadas vazias recorrem aos padrões do AWS SDK, então as variáveis de ambiente padrão do AWS também funcionam: `AWS_ACCESS_KEY_ID` e `AWS_SECRET_ACCESS_KEY`,
`AWS_REGION`, e `AWS_ENDPOINT_URL_S3` (ou `AWS_ENDPOINT_URL`) para o endpoint. Sem
credenciais nas configurações ou no ambiente, o SDK também tenta o perfil AWS
(`~/.aws/credentials`) e a função de uma instância EC2, tarefa ECS ou pod EKS. Sem uma região
em qualquer lugar, `us-east-1` é usado.

Para AWS S3, com as credenciais de uma função de instância:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: acme-buggywuggy
      region: eu-central-1
```

Para um serviço auto-hospedado:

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

BuggyWuggy verifica ao iniciar que pode alcançar o bucket com essas configurações, e para com
uma mensagem que diz o que está errado quando não pode (não existe tal bucket, acesso negado, região incorreta).

**Da interface web.** As configurações S3 também podem ser inseridas sob
**Administração → Armazenamento**, e os anexos movidos para lá do diretório de dados (e
de volta) enquanto BuggyWuggy continua em execução; veja [Armazenamento](#storage). Uma configuração dada no
arquivo de configuração ou como uma variável de ambiente vence a página, e quando
`buggywuggy.attachment-storage.type` (`BUGGYWUGGY_ATTACHMENT_STORAGE`) é definido, a página não
move os anexos: então mova-os [manualmente](#moving-attachments-by-hand).

**O bucket.** Mantenha-o privado: BuggyWuggy serve cada arquivo por si só, após verificar que o
usuário pode ver a ocorrência. A chave de acesso precisa dessas permissões no bucket (em termos de IAM da AWS): `s3:ListBucket` (para a verificação ao iniciar; sem ela, um arquivo ausente lê como "acesso negado" em vez de "não encontrado"), e `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject` e
`s3:AbortMultipartUpload` nos objetos sob o prefixo. Arquivos maiores que 8 MB são carregados
em partes; quando um upload é interrompido, BuggyWuggy o aborta, mas uma regra de ciclo de vida que remove uploads incompletos após um dia ou mais é uma boa proteção contra resíduos após um
crash.

**O diretório de dados ainda é necessário** com o armazenamento de objetos, para as
[chaves para segredos](#keys-for-secrets) em `secrets/` a menos que sejam fornecidas como variáveis, e como
um cache. Em uma plataforma sem disco persistente, forneça as chaves como variáveis (veja
[Executando no Kubernetes](#running-on-kubernetes)).

#### Movendo anexos manualmente {#moving-attachments-by-hand}

Quando o tipo de armazenamento está definido no arquivo de configuração ou no ambiente (como no Kubernetes),
ou para mover para outro bucket: os objetos têm os mesmos nomes dos arquivos sob
`<data directory>/attachments/` (`<prefix><xx>/<key>`), então uma cópia é tudo o que é necessário. Pare
BuggyWuggy, copie os arquivos, altere a configuração e inicie novamente, por exemplo:

```sh
sudo systemctl stop buggywuggy
aws s3 sync /var/lib/buggywuggy/attachments/ s3://acme-buggywuggy/attachments/
# set BUGGYWUGGY_ATTACHMENT_STORAGE=s3 and the bucket settings, then:
sudo systemctl start buggywuggy
```

Adicione `--endpoint-url https://s3.example.org` para um serviço diferente do AWS S3 (`rclone sync`
também funciona). Mover de volta funciona da mesma forma, na direção oposta. Em seguida, execute **Verificar os
anexos** sob **Administração → Armazenamento**: ele lista cada anexo que está faltando no
novo local. Alternativamente, faça um [backup](#from-the-web-interface) antes de alterar e
restaure-o depois.

### E-mail {#e-mail}

BuggyWuggy envia notificações por e-mail sobre ocorrências (veja o
[Guia do Usuário](user-guide.md#e-mail-notifications)). Sem `buggywuggy.mail.host`, nenhum e-mail é
enviado. As configurações, no arquivo de configuração ou como variáveis de ambiente:

| Configuração | Variável de ambiente | Padrão | Descrição |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | O endereço onde os usuários abrem o BuggyWuggy. Os links nos e-mails apontam para cá. **Defina isso quando usar e-mail.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(vazio: nenhum e-mail)* | Servidor SMTP. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | Porta SMTP: geralmente 587 com `starttls`, 465 com `ssl`, 25 para um relay local. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (obrigatório, não opcional), `ssl` ou `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(vazio: nenhum login)* | Login SMTP. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | Senha SMTP. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Remetente dos e-mails. Muitos servidores de e-mail só aceitam endereços próprios aqui. |
| `buggywuggy.mail.quiet-period` | | `60s` | Alterações por uma pessoa em uma ocorrência são combinadas em um único e-mail uma vez que nada aconteceu por esse tempo… |
| `buggywuggy.mail.max-delay` | | `5m` | …mas um e-mail nunca é mantido por mais tempo que esse. |
| `buggywuggy.mail.max-attempts` | | `8` | Tentativas de enviar um e-mail antes de ser considerado falhado. O tempo de espera dobra após cada tentativa (1, 2, 4 … minutos, no máximo uma hora). |
| `buggywuggy.mail.retention` | | `30d` | E-mails enviados e falhados são mantidos por esse tempo, depois são removidos. |
| `buggywuggy.mail.timeout` | | `30s` | Tempo limite para conectar-se e conversar com o servidor de e-mail. |
| `buggywuggy.mail.poll-interval` | | `10s` | Quão frequentemente as notificações pendentes e e-mails são processados. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | Quando e-mails antigos são removidos (cron: segundo, minuto, hora, dia, mês, dia da semana). |

Os e-mails são armazenados primeiro no banco de dados e depois enviados por um trabalho em segundo plano, então um servidor de e-mail que está offline não desacelera o BuggyWuggy, e nenhum e-mail é perdido com uma reinicialização. Várias instâncias do BuggyWuggy podem compartilhar um banco de dados; cada e-mail é enviado uma vez.

Após alterar as configurações, reinicie o BuggyWuggy e use **Enviar mensagem de teste** na página **Administração → E-mail**.

### Ocorrências por e-mail {#issues-from-e-mail}

BuggyWuggy pode ler caixas de correio por meio do IMAP e criar uma **ocorrência não atribuída** para cada e-mail, no projeto daquela caixa de correio. Pode haver várias caixas de correio, cada uma para um projeto (por exemplo, `support@` para SUP e `feedback@` para FEEDBACK); elas são verificadas uma após a outra, e uma caixa de correio que não pode ser acessada não trava as outras. Elas são definidas apenas no arquivo de configuração; **Administração → E-mail** as mostra, com a última verificação, erros e as últimas 50 mensagens que foram processadas.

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

| Configuração (por caixa de correio) | Padrão | Descrição |
|---|---|---|
| `name` | | Um nome próprio, para o log e a visão geral. Deve ser único. |
| `host`, `port` | `993` | Servidor IMAP. |
| `security` | `ssl` | `ssl` (porta 993), `starttls` (porta 143, necessário) ou `none`. |
| `username`, `password` | | Login IMAP. |
| `folder` | `INBOX` | A pasta que é lida. |
| `processed-folder` | `Processed` | Para onde as mensagens processadas são movidas. Criada quando ausente. |
| `spam-folder` | `Spam` | Para onde as mensagens rejeitadas são movidas. Criada quando ausente. |
| `project` | | A chave do projeto para o qual as ocorrências vão. |
| `issue-type` | `Task` | O tipo de ocorrência para novas ocorrências. |
| `accept` | `anyone` | `anyone`, ou `donor-proof`: apenas e-mails com uma prova válida do doador, como **Ajuda → Enviar feedback** envia; outros e-mails são spam. |
| `address` | o nome de usuário, se for um endereço de e-mail | Onde as respostas retornam: o Reply-To de comentários externos. |
| `max-attachment-size` | `10MB` | Arquivos maiores são ignorados (a descrição diz quais). |
| `timeout` | `30s` | Tempo limite para o servidor IMAP. |

`buggywuggy.inbound-mail.poll-interval` (padrão `2m`) define com que frequência as caixas de correio são verificadas.
Várias instâncias de BuggyWuggy que compartilham um banco de dados nunca criam duas ocorrências de um e-mail, mas deixam apenas uma delas ler as caixas de correio.

**O que acontece com um e-mail.** O assunto se torna o resumo, e o **todo o texto** se torna a descrição, para que nada seja perdido: o texto simples é mantido como foi escrito (os caracteres Markdown são escapados), um e-mail apenas em HTML é convertido para texto, e abaixo disso está quem o enviou e quando. Arquivos se tornam anexos. O remetente se torna o autor da ocorrência: uma conta existente com esse endereço de e-mail, ou então um espaço reservado inativo com o nome do endereço, para que você veja quem foi. E-mails do formulário de feedback recebem o tipo de ocorrência do feedback (*Bug* ou *Feature*) e a legenda `feedback`. O e-mail **nunca é excluído**: após o processamento, ele é movido para a pasta processada.

**E-mails que não são ocorrências.** E-mails automáticos (respostas fora do escritório, listas de discussão, e-mails com `Auto-Submitted`) e e-mails do próprio endereço da caixa de correio são ignorados, para que BuggyWuggy não inicie um loop de e-mail. Com `accept: donor-proof`, e-mails sem uma prova válida e não expirada do doador são considerados spam: são movidos para a pasta de spam e registrados como `spam from … removed`. Cada e-mail é processado uma vez (pelo Message-ID), também quando o movimento falhar; um e-mail que não pode ser processado permanece na pasta e é tentado novamente na próxima verificação.

**Resposta por e-mail.** Em uma ocorrência que veio por e-mail, um comentário é **interno** por padrão: apenas as pessoas no BuggyWuggy o veem. Escolha **Responder para …** acima do campo de comentário para torná-lo **externo**: ele também é enviado ao remetente, como uma resposta ao e-mail original, com o `address` da caixa de correio como Reply-To. Comentários externos são marcados *Enviado por e-mail*; editar um posteriormente não o envia novamente. Enviar requer o servidor de e-mail da seção anterior.

**Respostas.** Quando o remetente responde, a resposta se torna um comentário na mesma ocorrência, mostrada indentada imediatamente abaixo do comentário externo que responde (marcado *Resposta por e-mail*). Uma resposta é reconhecida pelo Message-ID do e-mail que responde (In-Reply-To / References), ou então pela chave da ocorrência no assunto (`[SUP-12]`), e apenas quando vem do remetente da ocorrência; e-mails de qualquer outro remetente se tornam uma nova ocorrência. Respostas não precisam de prova do doador: elas respondem a um e-mail nosso. O texto da resposta citado (do "Em … escreveu:" ou algo semelhante, ou `>` linhas no final) é mantido separado, sob **Mostrar o texto citado**. Arquivos se tornam anexos da ocorrência. **Uma resposta a uma ocorrência fechada a reabre.**

**Nova ocorrência a partir de uma resposta.** Quando uma resposta levanta algo novo, **Nova ocorrência a partir desta resposta** no menu do comentário cria uma ocorrência própria, com resumo, projeto, tipo e descrição para preencher. O remetente se torna seu autor e seu contato por e-mail, ela recebe os arquivos da resposta, e as duas ocorrências são vinculadas (*dividido para* / *dividido de*). Como uma **cópia**, a resposta permanece, marcada *Dividida em …*; **movida**, a resposta e seus arquivos saem da ocorrência original, que assume a permissão para excluir todos os comentários.

Tudo isso é registrado sob `org.buggywuggy.inbound-mail`:

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Autenticação de dois fatores {#two-factor-login}

Com `BUGGYWUGGY_TWO_FACTOR=true` (ou `buggywuggy.security.two-factor.enabled: true` no
arquivo de configuração) cada usuário faz login com um segundo fator: após a senha, um código de 6 dígitos
de um aplicativo autenticador no seu telefone (TOTP, RFC 6238), como Aegis, FreeOTP, Google
Authenticator ou Microsoft Authenticator. Aplica-se a todos os usuários, incluindo administradores.

- **Configurando.** Um usuário que ainda não tem um segundo fator passa por um assistente logo após a
  senha no próximo login: escaneie o código QR com o aplicativo, insira o código que o aplicativo mostra para
  verificar que funciona e salve os 10 **códigos de recuperação**. Cada código de recuperação faz login uma vez
  em vez de um código do aplicativo, quando o telefone não estiver à mão. Eles são mostrados apenas
  então; BuggyWuggy armazena apenas seus hashes.
- **Ativar** encerra todos os logins feitos sem um segundo fator: os usuários fazem login novamente e
  passam pelo assistente. Desativar novamente mantém os segundos fatores dos usuários; eles são usados
  novamente quando é ativado novamente.
- **Telefone perdido.** Um administrador abre o usuário sob **Administração → Usuários** e
  clica em **Reiniciar login de dois fatores**. Isso remove o segredo e os códigos de recuperação e faz
  o usuário sair em todos os lugares; o próximo login reinicia o assistente novamente. Apenas administradores do sistema
  podem redefinir isso para um administrador do sistema. Quando o último administrador do sistema
  perdeu ambos o telefone e os códigos de recuperação, remova o segundo fator no banco de dados:
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (e o mesmo para `user_recovery_code`).
- **Relógio.** Os códigos dependem do tempo: mantenha o relógio do servidor sincronizado (NTP, por exemplo.
  `timedatectl set-ntp true`). Códigos de 30 segundos antes ou depois também são aceitos; cada
  código funciona apenas uma vez.
- **Códigos incorretos** contam como tentativas de login falhadas (veja a proteção de login acima): após 5, o usuário
  tem que esperar 15 minutos e começar novamente com a senha. Um login espera no máximo 5 minutos
  pelo código.
- **A chave.** Os segredos são armazenados criptografados no banco de dados (AES-256-GCM), com a
  chave de autenticação de dois fatores; veja [Chaves para segredos](#keys-for-secrets). Faça backup; sem ela, cada usuário
  tem que configurar novamente o login de dois fatores, após um administrador redefinir os seus.
- **Scripts e a API REST** fazem login como a interface web (`POST /api/v1/auth/login`, depois
  `POST /api/v1/auth/two-factor` com `{"code": "123456"}`), então com o login de dois fatores ativado,
  scripts não atendidos não podem fazer login.
- **Login de sinal único** não pede por este segundo fator; force MFA no provedor de identidade
  em vez disso.

### Chaves para segredos {#keys-for-secrets}

Alguns segredos são armazenados criptografados no banco de dados (AES-256-GCM), de forma que uma cópia do banco de dados,
como um backup, não os revela. Cada tipo tem sua própria chave de 32 bytes aleatórios:

| Chave | Criptografa | Variável | Arquivo em `<data directory>/secrets/` |
|---|---|---|---|
| Autenticação de dois fatores | Os segredos de [autenticação de dois fatores](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | Os segredos que assinam as chamadas [webhook](#webhooks) | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| Servidor AI | A chave da API do servidor AI | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |
| Armazenamento | O conjunto de segredos S3 sob [Administração → Armazenamento](#storage) | `BUGGYWUGGY_STORAGE_KEY` | `storage.key` |
| Importação | O token de uma [migração do servidor](#a-whole-server), enquanto for mantido | `BUGGYWUGGY_IMPORT_KEY` | `import.key` |

BuggyWuggy obtém cada chave da primeira dessas localizações que a possui:

1. a variável, com a chave em Base64 (44 caracteres);
2. a variável com `_FILE`, por exemplo `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: o caminho de um arquivo com
   a chave, seja os 32 bytes em si ou texto em Base64;
3. o arquivo em `<data directory>/secrets/`.

Um valor que está definido, mas inutilizável (sem Base64, não 32 bytes, um arquivo ilegível) para BuggyWuggy no início do funcionamento; ele nunca recorre à próxima localização. **Administração → Backup**
mostra de onde cada chave vem, nunca a chave em si.

**Uma nova instalação** obtém suas chaves em `<data directory>/secrets/` na primeira inicialização,
legíveis apenas para o usuário BuggyWuggy. Com `BUGGYWUGGY_SECRETS_GENERATE=false` não é assim:
então as chaves devem ser fornecidas, e BuggyWuggy não inicia sem elas. As chaves de armazenamento e
importação são a exceção: vieram depois, então sem elas BuggyWuggy inicia de qualquer forma (uma
instalação que é atualizada com três chaves continua funcionando). Sem a chave de armazenamento apenas o segredo S3
não pode ser definido na página **Administração → Armazenamento**; forneça o segredo como
`BUGGYWUGGY_S3_SECRET_ACCESS_KEY` então, ou adicione a chave. Sem a chave de importação o token de uma
migração do servidor é mantido apenas em memória, então é solicitado novamente após um reinício.

**Uma chave perdida ou alterada para BuggyWuggy.** BuggyWuggy registra uma impressão digital (SHA-256) de
cada chave no banco de dados. Quando uma chave depois está perdida ou diferente, ou quando o banco de dados contém
segredos, mas a chave que os criptografou está perdida, BuggyWuggy não inicia, e o log diz
qual chave e onde procurou. Ele nunca cria uma nova chave nesse caso: os segredos criptografados
com a antiga seriam perdidos. Forneça a chave original (de um backup do diretório `secrets`
ou do Kubernetes Secret). Apenas quando ela estiver realmente perdida: remova os segredos que ela criptografou e a impressão digital registrada, e inicie novamente, por exemplo para a chave de autenticação de dois fatores:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(para a chave webhook: `update webhook set active = false, secret_encrypted = ''::bytea;` e
forneça cada webhook com um novo segredo; para a chave do servidor AI: `delete from application_setting where
key = 'ai-server.api-key';` e insira a chave da API novamente; para a chave de armazenamento: `delete from
application_setting where key = 'storage.s3.secret';` e insira o segredo S3 novamente; para a
chave de importação: `update import_migration set token_encrypted = null;` e insira os tokens de
migrações de servidor em execução novamente).

**Gerando as chaves** sem iniciar BuggyWuggy, por exemplo para Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

O primeiro escreve `two-factor.key`, `webhook.key`, `ai-server.key`, `storage.key` e `import.key` em `bw-secrets/`
(nunca sobrescrevendo um arquivo); o segundo imprime `BUGGYWUGGY_TWO_FACTOR_KEY=…` linhas em vez disso.

**Mover uma instalação** para outro local, como Kubernetes, sem perder logins de autenticação de dois fatores,
segredos webhook e a chave da API do servidor AI: no servidor antigo, como o usuário BuggyWuggy
e com seu ambiente, imprima as chaves que ele usa agora:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Mantenha as chaves separadas dos backups do banco de dados, legíveis apenas para aqueles que gerenciam
BuggyWuggy.

### Autenticação única {#single-sign-on}

O BuggyWuggy pode permitir que os usuários façam login por meio de um provedor de identidade OpenID Connect, como
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab ou Forgejo, criando opcionalmente
contas e sincronizando grupos. É configurado no arquivo de configuração; veja
[docs/single-sign-on.md](single-sign-on.md) para todas as configurações, exemplos por provedor e
solução de problemas.

## Executando o BuggyWuggy {#running-buggywuggy}

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

Na primeira inicialização, o esquema do banco de dados é criado, e um [arquivo de configuração](#configuration-file)
modelo é escrito para `config/application.yml` no diretório de trabalho. Quando o log mostra
`Started BuggyWuggyApplication`, abra `http://<server>:8080` em um navegador.

## Configuração inicial {#first-time-setup}

Uma nova instalação não tem usuários. O primeiro administrador é criado com um **token de configuração** de uso único, para que ninguém mais possa reivindicar a instalação antes de você.

1. Encontre o token no log da aplicação:

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   Se você definiu `BUGGYWUGGY_SETUP_TOKEN`, use esse valor em vez disso.

2. Abra BuggyWuggy no navegador. Ele mostra a página **Bem-vindo a BuggyWuggy**.
3. Insira o token de configuração, um nome de usuário, seu nome completo, um endereço de e-mail e uma senha com pelo
   menos 12 caracteres.
4. Deixe **Adicionar projetos de exemplo** ativado para obter três pequenos projetos de exemplo (`EX`, `TEST` e
   `PROC`) no idioma da página: um e-mail do cliente, testes e processos, datados ao longo das últimas duas semanas, com exemplos de pessoas que não podem fazer login. Nenhum e-mail é enviado para eles. Você
   pode removê-los ou adicioná-los mais tarde, em **Administração → Importar → Projetos de exemplo**.
5. Escolha **Criar administrador** e faça login com a nova conta.

Essa primeira conta é um *administrador do sistema* e membro dos grupos `administrators` e
`users`. Após a configuração, o token não pode mais ser usado.

## Executando como um serviço (systemd) {#running-as-a-service-systemd}

Há modelos para o serviço e suas configurações, com instruções no topo:

- a unidade: [docs/systemd/buggywuggy.service](../../systemd/buggywuggy.service), instalada como
  `/etc/systemd/system/buggywuggy.service`;
- as configurações: [docs/systemd/buggywuggy.env](../../systemd/buggywuggy.env), instalada como
  `/etc/buggywuggy/buggywuggy.env` (só legível para root: contém a senha do banco de dados).

Instale-as como root, a partir do diretório com o jar e ambos os modelos:

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Edite `/etc/buggywuggy/buggywuggy.env`: no mínimo a senha do banco de dados e
`BUGGYWUGGY_BASE_URL`. Sem um proxy reverso, defina `BUGGYWUGGY_SECURE_COOKIES=false` e
remova `SERVER_FORWARD_HEADERS_STRATEGY`. Para configurações de e-mail, crie também o
[arquivo de configuração](#configuration-file) no mesmo diretório, com todas as configurações comentadas:

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

O serviço não pode criá-lo na primeira inicialização: todo o sistema de arquivos é somente leitura para
ele, exceto o diretório de dados `/var/lib/buggywuggy`. O modelo também mantém BuggyWuggy longe
de diretórios de casa, dispositivos e configurações do kernel (`systemd-analyze security buggywuggy`
avalia como 3.0, "OK").

Inicie-o e acompanhe o log (esse também é onde aparece o token de configuração):

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

Se você colocar o jar ou os dados em outro lugar, altere os caminhos em ambos os arquivos. `-Xmx1g` em
`ExecStart` é a quantidade máxima de memória que o Java pode usar para BuggyWuggy em si.

## HTTPS com um proxy reverso {#https-with-a-reverse-proxy}

Execute o BuggyWuggy atrás de um proxy reverso que lida com TLS, e deixe-o ouvir apenas no localhost ou
em uma rede interna. Há modelos prontos para uso, com instruções no topo:

- nginx: [docs/reverse-proxy/nginx.conf](../../reverse-proxy/nginx.conf)
- Apache httpd 2.4: [docs/reverse-proxy/apache.conf](../../reverse-proxy/apache.conf)

Substitua `bugs.example.org`, os caminhos dos certificados e a porta do BuggyWuggy (`8080`). Ambos
os modelos redirecionam HTTP para HTTPS (exceto para o caso do Let's Encrypt `/.well-known/acme-challenge/`),
passam o host original e o esquema em cabeçalhos `X-Forwarded-*`, permitem uploads até o limite
padrão de `BUGGYWUGGY_MAX_UPLOAD_SIZE` de 200 MB (mude ambos juntos) e esperam até 5 minutos para
anexos grandes. Strict-Transport-Security está nos modelos, mas comentado: ative-o
uma vez que o HTTPS funcione.

Em seguida, defina em `/etc/buggywuggy/buggywuggy.env`:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Apenas defina `SERVER_FORWARD_HEADERS_STRATEGY=framework` quando o BuggyWuggy **só** pode ser acessado
por meio do proxy: isso faz o BuggyWuggy confiar nos cabeçalhos `X-Forwarded-*`, e `Forwarded`.

**O proxy deve definir esses cabeçalhos por si mesmo.** O BuggyWuggy pega o endereço do cliente do
primeiro valor de `X-Forwarded-For`, e usa-o para limitar logins falhados. Um proxy que apenas adiciona ao
cabeçalho o endereço enviado pelo cliente (nginx `$proxy_add_x_forwarded_for`, padrão do Apache) permite que um cliente
escolha seu próprio endereço, e assim tente senhas sem limites. Ambos os modelos, portanto, substituem
`X-Forwarded-For` e removem `Forwarded`, `X-Forwarded-Prefix` e `X-Forwarded-Ssl` enviados por
clientes. Se você escreveu sua própria configuração de proxy ou usou os modelos do BuggyWuggy 2.0.14
ou mais antigos, verifique se ele faz o mesmo.

O BuggyWuggy deve ser servido na raiz de um nome de host (`https://bugs.example.org/`). Servir
ele sob um subcaminho, como `https://example.org/bugs/`, ainda não é suportado.

## Executando em um contêiner {#running-in-a-container}

Cada lançamento é publicado como uma imagem de contêiner para amd64 e arm64:

```sh
docker pull ghcr.io/libreplan/buggywuggy:3.11
```

| Tag | Aponta para |
|---|---|
| `3.11.0` | Exatamente esse lançamento. Use isso para produção, e altere-o intencionalmente para atualizar. |
| `3.11` | O último lançamento da versão 3.11: apenas correções de bugs. |
| `3` | O último lançamento da versão 3. |
| `latest` | O último lançamento. |

A imagem contém o jar do lançamento (`/opt/buggywuggy/buggywuggy.jar`) no Eclipse Temurin
25 (JRE), roda como um usuário não privilegiado (uid 10001, grupo 0), escuta na porta 8080 e mantém seus
dados em `/var/lib/buggywuggy` (`BUGGYWUGGY_DATA_DIR`, um volume). Ela não escreve nenhum modelo de configuração:
configure-a com [variáveis de ambiente](#configuration), e senhas com
`_FILE` de um segredo montado. O heap Java é no máximo 75% do limite de memória do contêiner.
Seu código fonte é [`container/Dockerfile`](../../../container/Dockerfile); `scripts/build-image.sh`
constrói a mesma imagem a partir de um jar próprio.

Um início rápido com Docker, com PostgreSQL em outro contêiner:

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

O log mostra o token de configuração para a [configuração inicial](#first-time-setup) em
`http://localhost:8080`. O volume `buggywuggy-data` armazena os anexos e as
[chaves para segredos](#keys-for-secrets): mantenha-o e faça backup com o banco de dados. Comandos de
BuggyWuggy também são executados na imagem, por exemplo
`docker run --rm ghcr.io/libreplan/buggywuggy:3.11 secrets generate --format env`.

### Executando no Kubernetes {#running-on-kubernetes}

BuggyWuggy executa em um contêiner, assim como qualquer serviço Java. No Kubernetes, e em outras plataformas
onde o disco de um contêiner é perdido em uma reinicialização, tenha cuidado com onde seu estado está:

| O que | Onde no Kubernetes |
|---|---|
| O banco de dados | Um PostgreSQL fora do pod (um banco de dados gerenciado ou um operador), veja [Requisitos](#requirements). |
| Configurações | Variáveis de ambiente de um ConfigMap; senhas de um Secret com [`_FILE`](#configuration). |
| [Chaves para segredos](#keys-for-secrets) | Um Secret, criado uma vez com `secrets generate`. **Não** criado por BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Anexos, backups carregados para restaurar | Um bucket em [armazenamento de objetos compatível com S3](#attachment-storage) (recomendado), ou o diretório de dados em um PersistentVolumeClaim. |
| Arquivos temporários | `/tmp`, um `emptyDir`; com S3 ele armazena a cópia de trabalho de um backup durante uma restauração. |

O repositório tem dois exemplos, com ConfigMap, Deployment, Service e Ingress:

- [`docs/kubernetes/buggywuggy-s3.yaml`](../../kubernetes/buggywuggy-s3.yaml): anexos em um
  bucket, **sem volume**: o pod não mantém nada que possa ser perdido em uma reinicialização;
- [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml): anexos em um
  PersistentVolumeClaim, quando não há armazenamento de objetos.

**1. A imagem.** Os exemplos usam `ghcr.io/libreplan/buggywuggy` (veja
[Executando em um contêiner](#running-in-a-container)) com uma tag de lançamento como `3.11.0`: defina o
lançamento que deseja, e mude-o para atualizar. Com seu próprio registro, construa e envie a imagem
com `scripts/build-image.sh <jar> registry.example.org/buggywuggy:3.11.0`.

**2. O banco de dados.** Crie o banco de dados e seu usuário conforme em
[Preparando o banco de dados](#preparing-the-database), incluindo a extensão `pg_trgm`, e coloque
a senha em um Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. As chaves.** Gere-as uma vez, mantenha uma cópia em um local seguro e coloque-as em um Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Mover uma instalação existente: use `secrets export --out bw-secrets/` no servidor antigo
em vez disso (veja [Chaves para segredos](#keys-for-secrets)), e mova os dados com uma
[backup e restauração a partir da interface web](#from-the-web-interface).

**4. O bucket** (com `buggywuggy-s3.yaml`). Crie um bucket e uma chave de acesso que possa ler,
escrever, excluir e listar nele, e coloque o segredo da chave em um Secret:

```sh
kubectl create secret generic buggywuggy-s3 --from-literal=secret-access-key='the-secret'
```

Anexos vão para `attachments/` e backups carregados para `restore/` no bucket; veja
[Armazenamento de anexos](#attachment-storage) para as configurações, também para AWS com um papel do pod
em vez de uma chave.

**5. Aplicar** o exemplo após alterar a imagem, o nome do host (`bugs.example.org`), o
endereço do banco de dados e as configurações do S3 ou o tamanho do volume:

```sh
kubectl apply -f buggywuggy-s3.yaml
kubectl logs deployment/buggywuggy -f
```

O pod obtém as chaves e as senhas como arquivos (`BUGGYWUGGY_…_FILE`), então elas não estão no seu
ambiente. A verificação de início fornece as migrações do banco de dados de uma atualização até
dez minutos. O log mostra o token de configuração para a [configuração inicial](#first-time-setup);
ou defina `BUGGYWUGGY_SETUP_TOKEN` (de um Secret) para uma instalação automatizada.

**Atrás do Ingress.** O exemplo define `SERVER_FORWARD_HEADERS_STRATEGY=framework` e
`BUGGYWUGGY_SECURE_COOKIES=true`; o Ingress termina o HTTPS. Apenas faça isso quando BuggyWuggy
pode ser acessado apenas pelo Ingress, e verifique que o controlador do Ingress substitui
`X-Forwarded-For` em vez de adicionar ao que o cliente enviou (ingress-nginx faz isso a menos que
`use-forwarded-headers` esteja ligado); veja [HTTPS com um proxy reverso](#https-with-a-reverse-proxy).
`proxy-body-size` permite grandes backups para uma restauração; `/tmp` precisa de espaço para o maior
backup (`sizeLimit` no exemplo).

**Uma réplica.** Execute um pod, com a estratégia `Recreate`. Uma restauração coloca apenas o pod que
executa-o em manutenção: um segundo pod continuaria respondendo e escrevendo durante a restauração.
Com um volume, `ReadWriteOnce` permite um pod de qualquer forma. Sessões, e-mails, trabalhos programados e (com
S3) anexos e backups carregados estão fora do pod, então um pod reiniciado continua onde o
anterior parou.

**Atualizações** são alterar a tag da imagem. O novo pod migra o banco de dados ao iniciar; faça um
backup do banco de dados primeiro, conforme em [Atualizando](#upgrading).

**Alterando configurações.** BuggyWuggy lê o ConfigMap e os Secrets apenas ao iniciar: após
`kubectl apply` de um ConfigMap ou Secret alterado, inicie um novo pod com
`kubectl rollout restart deployment/buggywuggy`. (Uma imagem ou Deployment alterada inicia um novo pod
por si só.)

**O bucket ao iniciar.** Com S3, BuggyWuggy verifica o bucket ao iniciar e não
inicia sem ele: armazenamento de objetos que executa no mesmo cluster em um volume de um nó (como
local-path faz) mantém BuggyWuggy desligado enquanto esse nó estiver fora.

**Backups.** Faça backup do banco de dados com suas ferramentas de PostgreSQL, e do bucket (versionamento ou
replicação do armazenamento de objetos) ou do volume (snapshots); ou faça o download de um backup completo
sob **Administração → Backup**. Mantenha o Secret com as chaves separado delas.

## Administração {#administration}

Usuários com a permissão global *Administrar o BuggyWuggy* (por padrão o grupo
`administrators`) veem **Administração** na barra superior. Ele tem estas páginas:

- **Usuários**: encontrar, criar e editar usuários. Na página de um usuário, você pode alterar o nome e
  e-mail, desativar a conta, definir uma nova senha e alterar as associações de grupo. Apenas
  administradores do sistema podem criar ou gerenciar outros administradores do sistema.
  - Novos usuários são adicionados ao grupo `users`.
  - Usuários desativados não podem fazer login, mas seu nome permanece em suas ocorrências e comentários.
    O BuggyWuggy não exclui usuários.
  - Definir uma senha ou desativar um usuário faz o logout desse usuário em todos os lugares.
  - **Reiniciar login de dois fatores** faz com que o usuário configure um novo segundo fator no próximo login;
    veja [Autenticação de dois fatores](#two-factor-login).
- **Grupos**: criar, renomear e excluir grupos e gerenciar seus membros. Os grupos integrados
  `administrators` e `users` não podem ser renomeados ou excluídos.
- **Permissões globais**: quais grupos podem administrar o BuggyWuggy, criar projetos e navegar
  por usuários.
- **Esquemas de permissão** e **Funções do projeto**: o que cada função pode fazer nos projetos; veja
  *Esquemas de permissão* no [Guia do Usuário](user-guide.md#permission-schemes).
- **Placa**: a placa padrão: as colunas, natações e número de dias que as ocorrências resolvidas ficam,
  para cada projeto que não tem colunas próprias. Uma instalação nova tem *Para fazer*,
  *Em andamento* e *Feito*, um por categoria de estado. Administradores de projeto podem dar
  colunas próprias ao seu projeto; veja *A placa* no [Guia do Usuário](user-guide.md#the-board).
- **Rastreio de tempo**: a **moeda** dos orçamentos, taxas e custos (um código ISO 4217 como
  `EUR`; apenas para exibição, alterar não converte nenhuma quantidade) e a **horas por dia**, quantas
  horas `1d` significam quando as pessoas inserem tempo (padrão 8; afeta apenas como a entrada é lida, o tempo
  registrado é armazenado em minutos). Orçamentos e taxas de custo são definidos por projeto pelo seu gestor orçamental;
  veja *Rastreio de tempo* no [Guia do Usuário](user-guide.md#time-tracking).
- **Relatórios**: o nome da organização, logotipo e tamanho do papel dos relatórios em PDF e ODT; veja
  [Relatórios](#reports).
- **E-mail**: o status do servidor de e-mail com **Enviar e-mail de teste** e o arquivo de configuração em uso, os modelos de e-mail, os idiomas disponíveis para e-mails e e-mails que não puderam ser enviados. Um idioma pode ser ativado ou desativado, definido como padrão, adicionado e excluído; o idioma padrão não pode ser desativado ou excluído. E-mails falhados podem ser enviados novamente ou descartados.
- **Importar**: copiar as ocorrências de outro rastreador de ocorrências para o BuggyWuggy; veja
  [Importando de outros rastreadores](#importing-from-other-trackers).
- **Anzóis Web**: postar o que acontece com as ocorrências para outro programa; veja [Anzóis Web](#webhooks).
- **Modelos de processo**: a biblioteca oferecida sob *Do modelo…* em cada projeto; veja
  [Modelos de processo](#process-templates).
- **Armazenamento**: onde os anexos estão; testar a conexão, as configurações S3, mover os
  anexos entre o diretório de dados e S3, e verificar; veja [Armazenamento](#storage).
- **Backup**: baixar um backup completo ou restaurar um; veja
  [Da interface web](#from-the-web-interface).
- **Doação**: apoiar o projeto; veja [Doação](#donation).

### Armazenamento {#storage}

**Administração → Armazenamento** mostra onde os anexos estão (no diretório de dados ou no armazenamento de objetos S3), quantos são e seu tamanho, e o espaço livre no disco.

**Testar a ligação** escreve um pequeno arquivo, lê-o de volta e o apaga, com as configurações salvas, e mostra cada etapa com seu tempo, ou o erro conforme o armazenamento o deu (não existe tal bucket, acesso negado, região incorreta).

**Configurações S3.** Bucket, prefixo, endpoint, região, acesso estilo caminho, chave de acesso e seu segredo, conforme em [Armazenamento de anexos](#attachment-storage). Ao salvar, testa-as primeiro: configurações que não funcionam não são salvas. O segredo é armazenado criptografado com a [chave para segredos](#keys-for-secrets) do armazenamento e nunca é mostrado novamente; sem essa chave, o segredo não pode ser armazenado aqui (forneça-a como `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` então). Uma configuração dada no arquivo de configuração ou como variável de ambiente é mostrada, mas não pode ser alterada, com um "?", que indica de onde ela vem. Enquanto os anexos, ou cópias antigas deles, estão no S3, o bucket não pode ser alterado para um que não os tenha.

**Mover os anexos** do diretório de dados para o S3, ou vice-versa:

1. Preencha e salve as configurações S3 (para mover para o S3), e teste-as.
2. Clique em **Mover para S3** (ou **Mover para o diretório de dados**). Um trabalho em segundo plano copia cada anexo e verifica cada cópia com seu checksum SHA-256; o BuggyWuggy continua em execução, e os anexos adicionados ou excluídos durante esse tempo são incluídos. A página mostra o progresso; o trabalho pode ser cancelado e continua sozinho após uma reinicialização.
3. Quando tudo estiver copiado, o BuggyWuggy muda para o outro armazenamento em um único passo: novos anexos vão para lá, e a leitura recua para o armazenamento antigo para qualquer coisa não encontrada.
4. As cópias antigas permanecem. Execute **Verificar os anexos** e depois **Remover as cópias antigas**. Até que você faça isso, **Mover** volta apenas as cópias adicionadas desde então.

Um anexo que está faltando, ou cuja cópia tem outro checksum (o original está danificado), para a movimentação antes da troca; a página lista-os com sua ocorrência. Nada é trocado então, e você pode corrigi-los e mover novamente: o que já foi copiado é ignorado.

Não é possível durante uma restauração ou importação, e uma restauração aguarda uma movimentação. Quando o tipo de armazenamento está definido no arquivo de configuração ou no ambiente (`BUGGYWUGGY_ATTACHMENT_STORAGE`, como no Kubernetes), a página não move: veja [Mover anexos manualmente](#moving-attachments-by-hand).

**Verificar os anexos** compara cada anexo do banco de dados com o armazenamento: presente e do tamanho certo, e com **Também comparar os checksums SHA-256** também o conteúdo (lê cada arquivo, então mais lento). Não altera nada; a página lista o que está errado.

**Uma restauração mantém as configurações de armazenamento** da instalação em que ela restaura, nunca as da cópia de segurança: uma instalação de teste restaurada de uma cópia de segurança de produção não começa a escrever no bucket de produção. Os anexos da cópia de segurança são armazenados no armazenamento atual.

### Relatórios {#reports}

Os usuários podem exportar scripts de teste, relatórios de teste, listas de ocorrências, ocorrências, tempo e notas de liberação como
PDF ou ODT; veja *Exportando e imprimindo* no
[Guia do Usuário](user-guide.md#exporting-and-printing). **Administração → Relatórios** define o que
cada relatório tem em comum:

- **Organização**: o nome no topo de cada página, ao lado do logótipo. Uma nova instalação
  tem *BuggyWuggy*; deixe-o vazio para não mostrar nenhum nome.
- **Logótipo**: no canto superior esquerdo de cada página. Uma nova instalação tem o logótipo do BuggyWuggy. **Carregar logótipo**
  substitui-o pelo seu próprio: um PNG ou JPEG de no máximo 512 KB, mostrado com no máximo 10 mm de altura e
  60 mm de largura. Use uma imagem com fundo transparente ou branco, com pelo menos 300 pixels de altura
  para impressões nítidas. **Remover logótipo** retira o logótipo; **Usar o logótipo do BuggyWuggy** traz
  de volta o padrão (uma atualização do BuggyWuggy pode trazer uma versão mais recente dele).
- **Tamanho do papel**: *Automático* usa Letter para usuários cuja linguagem do navegador é da União
  dos Estados ou do Canadá (`en-US`, `fr-CA`, …) e A4 para todos os outros. Escolha *A4* ou *Letter* para
  usar um tamanho para todos.
- **Exemplo**: um PDF ou ODT de uma página para verificar o cabeçalho, rodapé e tamanho do papel.

O rodapé de cada página diz quem criou o relatório quando, o número da página e *Feito com
BuggyWuggy, software de código aberto*. Enquanto a instalação apoia o projeto com uma doação
(veja [Doação](#donation)), ele adiciona *Esta organização apoia o projeto com uma doação.
Obrigado!*; caso contrário, ele adiciona `buggywuggy.org`.

Cada relatório contém apenas o que o usuário pode ver nas telas: ocorrências restritas que o usuário
não pode ver são omitidas, e custos são mostrados apenas aos gestores orçamentários do projeto.

Dois limites impedem relatórios grandes de desacelerar o servidor; um relatório que excede um limite é recusado
com uma mensagem que diz quantos há:

| Variável | Padrão | Significado |
|---|---|---|
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | O número máximo de ocorrências em uma lista de ocorrências. |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | O número máximo de entradas de tempo em um relatório de tempo. |

Relatórios são feitos com as fontes Noto, que cobrem scripts latinos, gregos e cirílicos. **PDF/A**
(PDF/A-2b, para arquivamento) pode ser escolhido ao exportar um PDF; ele embute as fontes e um perfil de cor e é um pouco maior.

### Línguas {#languages}

BuggyWuggy está disponível em **Inglês** e **Holandês**: a interface web, as mensagens do servidor,
os modelos de e-mail e os modelos de processo. Os guias de ajuda estão escritos em inglês; um
capítulo que foi traduzido é mostrado na língua do usuário, com um botão para alternar para o texto em inglês,
e uma nota quando a tradução for mais antiga que o capítulo em inglês (veja
*Os guias de ajuda* em [Traduzindo o BuggyWuggy](../../translating.md)).

Cada usuário lê o BuggyWuggy em uma língua, escolhida nesta ordem:

1. a língua em seu [perfil](user-guide.md#your-profile), quando essa língua estiver ativada;
2. caso contrário, a primeira língua ativada do seu navegador (`nl-BE` corresponde a `nl`);
3. caso contrário, a **língua padrão** da instalação.

Antes de fazer o login, a página de login segue o navegador e possui um pequeno menu de língua; a
escolha é mantida nesse navegador. E-mails não têm navegador: estão na língua do perfil ou
na língua padrão. Scripts com um [token da API](#automating-with-the-rest-api) recebem
mensagens na língua do usuário do token.

Em **Administração → E-mail → Línguas** você ativa e desativa línguas, escolhe a
padrão e adiciona novas. A tabela mostra, por língua, o que foi traduzido: a interface web,
as mensagens do servidor e os modelos de e-mail (integrados ou escritos por um
administrador). Uma língua pode ser ativada antes que a interface web seja traduzida para ela,
por exemplo, para escrever modelos de e-mail nela; a interface é então mostrada em inglês, com datas
e números naquela língua. Nomes que os administradores digitam, como tipos de ocorrência, estados,
prioridades e funções do projeto, não são traduzidos: são mostrados como foram digitados.

Uma nova tradução é adicionada como arquivos, sem alterar o código; veja
[Traduzindo o BuggyWuggy](../../translating.md).

### Modelos de e-mail {#mail-templates}

Todo e-mail que o BuggyWuggy envia tem um modelo por idioma, que os administradores podem alterar em
**Administração → E-mail**: ocorrência criada, atualizada, atribuída, estado alterado, comentário adicionado,
anexo adicionado, ocorrência excluída, o e-mail de teste, e três para processos: *É a sua vez*, *Processo
escalado* e *Processo concluído* (com as palavras-chave `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` e `{{process.reason}}`). O BuggyWuggy vem com modelos em inglês
e holandês. Os usuários recebem e-mails no idioma do seu perfil; quando esse idioma não está
habilitado, ou não tem modelo, o idioma padrão é usado.

Um modelo tem um assunto e um corpo em HTML. **Palavras-chave** entre duplos colchetes, tais como
`{{issue.key}}` ou `{{recipient.name}}`, são substituídas por informações sobre a ocorrência e o
destinatário. A caixa ao lado do editor lista as palavras-chave do modelo com uma
explicação, no seu próprio idioma (escolha-o no seu perfil); clique uma para inseri-la.

- Os valores das palavras-chave são inseridos como texto: HTML em um resumo de ocorrência é mostrado, nunca executado.
- *Palavras-chave de bloco*, tais como `{{changes}}` (uma tabela do que mudou) e `{{comments}}`, inserem
  HTML prontos e podem ser usados apenas no corpo.
- Palavras-chave desconhecidas e colchetes não fechados são relatados com seus números de linha quando você salva.
- Scripts, formulários, manipuladores de eventos e folhas de estilo são removidos do HTML; use `style`
  atributos para layout. A parte de texto simples do e-mail é feita automaticamente do HTML.
- **Antevisão** mostra o e-mail com dados de amostra, **Envia-me um teste** envia-o para o seu próprio
  endereço, e **Reiniciar como padrão** traz de volta o modelo integrado.

Várias alterações feitas por uma pessoa a uma ocorrência dentro de cerca de um minuto são enviadas como um único e-mail. Seu
modelo é escolhido pela alteração mais importante: uma nova ocorrência, depois um comentário, uma mudança de estado, uma atribuição, e de outra forma *ocorrência atualizada*.

### Modelos de processo {#process-templates}

**Administração → Modelos de processo** gerencia a biblioteca que pessoas com *Criador de processo*
veem sob **Processos → A partir do modelo...** (veja *Exportar e importar* no
[Guia do Usuário](user-guide.md#export-and-import) para o formato do arquivo).

- **Modelos de BuggyWuggy** estão disponíveis em todos os oito idiomas de BuggyWuggy e são lidos diretamente pelo programa, então
  eles estão disponíveis logo após a primeira instalação e uma nova versão traz novos exemplos.
  Os usuários os veem no idioma do seu perfil, caso contrário no idioma padrão, caso contrário
  em inglês. Eles não podem ser alterados ou excluídos: **Ocultar** para de oferecer um modelo (**Mostrar novamente** o traz
  de volta), e **Copiar como modelo próprio** cria uma cópia que pode ser alterada.
- **Modelos próprios** são escritos em um idioma, escolhido ao salvar, e são oferecidos a todos.
  **Novo modelo** abre um editor YAML; o arquivo é verificado como uma importação e recusado, com
  a linha do primeiro problema, quando não é válido. **Salvar como modelo** no menu **⋯** de
  uma definição de processo armazena essa definição, no seu idioma. Um modelo próprio pode nomear usuários,
  grupos e casos de teste; usá-lo em um projeto resolve-os como uma importação faz.

As configurações do projeto (detalhes, componentes, versões e pessoas em papéis) estão na página **Configuração do projeto**
de cada projeto; veja o [Guia do Usuário](user-guide.md#project-settings). Arquivar,
excluir e alterar a chave de um projeto só pode ser feito por administradores de BuggyWuggy.

Permissões globais são armazenadas na sessão de login. Quando um grupo ganha ou perde uma permissão global,
ou alguém entra ou sai desse grupo, os usuários afetados são desconectados e recebem as novas permissões quando
fazem login novamente. Isso inclui você quando você altera um grupo do qual é membro.
Para evitar bloqueios, você não pode tirar *Administrar BuggyWuggy* de um grupo que é sua única fonte dele;
administradores do sistema sempre mantêm todas as permissões.

### Importando de outros rastreadores {#importing-from-other-trackers}

**Administração → Importar** copia ocorrências de outro rastreador para um projeto BuggyWuggy, com
seus comentários, anexos e histórico. Bugzilla (5.0 e versões mais recentes), Forgejo (também cobre Gitea
e codeberg.org), GitHub (github.com e GitHub Enterprise Server), GitLab (gitlab.com e
autoadministrado), Jira (Cloud, ou Server / Data Center no seu próprio endereço), MantisBT (2.0 e
versões mais recentes), Redmine e Trac estão disponíveis.

**Uma importação só lê.** Ela nunca altera nada na fonte: o importador só pode enviar
pedidos de leitura (GET), então não pode escrever, fechar, comentar ou etiquetar nada lá. Um token com
permissões somente leitura é suficiente. A única exceção é o Trac, cuja interface XML-RPC só aceita
pedidos POST, também para leitura: lá o importador só pode chamar uma lista fixa de métodos que
leem (como `ticket.get` e `ticket.changeLog`); qualquer outro método é recusado antes de qualquer coisa
ser enviada.

#### Forgejo {#forgejo}

A importação lê um repositório Forgejo através da API REST do Forgejo. Um assistente guia você por
quatro etapas:

1. **Conexão.** Insira o endereço do servidor Forgejo (por exemplo, `https://codeberg.org`) e,
   opcionalmente, um token de acesso, e clique em **Testar conexão**.
   - Sem um token apenas repositórios públicos podem ser lidos.
   - Crie um token no Forgejo em *Configurações → Aplicações*, com acesso de leitura a
     repositórios, ocorrências e usuários.
   - Com o token de um administrador Forgejo, o BuggyWuggy também vê endereços de e-mail, então mais
     pessoas são associadas à sua conta existente no BuggyWuggy.
2. **Repositório.** Procure o repositório, ou digite `owner/repository`, e escolha o
   projeto para importar: um novo projeto (a chave e o nome são preenchidos a partir do repositório) ou
   um existente.
3. **Mapeamento.** O BuggyWuggy conta as ocorrências, comentários e marcos, e lista as legendas e
   as pessoas que relataram ou estão atribuídas a ocorrências.
   - **Tipo de ocorrência** para ocorrências cujas legendas não definem um.
   - **Legendas**: cada legenda é mantida como uma legenda (espaços se tornam hifens), define o tipo de ocorrência ou
     a prioridade, ou é omitida. Nomes comuns como `bug`, `kind/bug` ou `priority/high`
     são sugeridos.
   - **Pessoas**: escolha a conta BuggyWuggy para cada pessoa, ou deixe-a em *Automático*:
     o BuggyWuggy então procura uma conta com o mesmo endereço de e-mail, depois com o mesmo
     nome de usuário, e, caso contrário, cria um *placeholder*: uma conta inativa sem senha ou
     endereço de e-mail, nomeada após o usuário Forgejo. Comentadores sempre são associados automaticamente.
4. **Iniciar.** A importação é executada em segundo plano; sua página mostra o progresso e um log, e
   tem um botão **Cancelar importação**. Apenas uma importação é executada de cada vez.

O que é importado:

| Forgejo | BuggyWuggy |
|---|---|
| Ocorrência (não solicitações de pull) | Ocorrência com um **novo número** no projeto, na ordem dos números Forgejo. O original (por exemplo, `forgejo/website#12`) com um link é mostrado como *Importado de* na ocorrência e em seu histórico. |
| Título, descrição, prazo | Resumo, descrição, data de vencimento |
| Aberta / fechada | O primeiro estado do projeto, ou *Reaberta* quando foi reaberta; *Fechada* com a resolução padrão. |
| Autor, atribuídos | Autor da ocorrência; o primeiro atribuído se torna o atribuído, todos os atribuídos se tornam visualizadores. |
| Legendas | Legendas, tipo de ocorrência ou prioridade, conforme escolhido no assistente |
| Marcos | Versões do projeto (marcos fechados como liberados), e a versão de correção das suas ocorrências |
| Comentários | Comentários com seu autor original e data; comentadores se tornam visualizadores. |
| Anexos de ocorrências e comentários | Anexos. Arquivos maiores que `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` não são copiados; o texto mantém um link para o original. |
| Dependências | Ligações *Bloqueia* |
| Solicitações de pull que referenciaram a ocorrência | **Ligações externas** na ocorrência, para a solicitação de pull no Forgejo |
| Cronologia (título, legendas, atribuídos, marco, prazo, fechar, reabrir) | Histórico, com o autor original e data |
| `#12`, `owner/repo#12` e links de anexos em textos | A chave da ocorrência importada e um link para o anexo copiado; outras referências se tornam links para o Forgejo. Blocos de código não são alterados. |

Não importado: solicitações de pull em si, reações, rastreamento de tempo, placas de projeto e
se uma ocorrência foi fixada ou bloqueada. O Forgejo mostra contas excluídas como *Fantasma*; elas se tornam um
placeholder nomeado `Ghost`.

**Limites de taxa.** Servidores Forgejo podem limitar o número de solicitações (codeberg.org permite 2000 por
10 minutos). O BuggyWuggy lê o limite a partir das respostas do servidor e espera quando estiver quase
esgotado. Uma importação faz cerca de três solicitações por ocorrência, mais uma por anexo.

#### GitHub {#github}

A importação do GitHub lê um repositório através da API REST do GitHub, com o mesmo assistente de quatro etapas do Forgejo.

1. **Conexão.** O endereço é `https://github.com`, ou o endereço do seu GitHub
   Enterprise Server (BuggyWuggy encontra sua API sob `/api/v3`). **Um token é necessário**:
   sem um token o GitHub permite apenas 60 solicitações por hora.
   - Crie um *token de acesso pessoal refinado* sob *Configurações → Configurações do desenvolvedor →
     Tokens de acesso pessoal*, para o repositório, com acesso somente leitura a **Ocorrências** e
     **Metadados**. Um token *clássico* precisa do escopo `repo` para repositórios privados e nenhum escopo
     para os públicos.
   - O token nunca precisa de acesso de escrita: o importador apenas lê.
2. **Repositório**, 3. **Mapeamento** e 4. **Iniciar** funcionam como no Forgejo. Os *tipos de ocorrência* do GitHub
   (Bug, Feature, Task, …) são listados com as legendas como `type:Bug` etc., então você pode mapeá-los para
   um tipo de ocorrência do BuggyWuggy. Pessoas são correspondidas pelo endereço de e-mail público do seu perfil do GitHub,
   depois pelo nome de usuário; os nomes de exibição vêm do seu perfil.

O que é importado, onde difere do Forgejo:

| GitHub | BuggyWuggy |
|---|---|
| Fechado como *concluído* / *não planejado* / *duplicado* | Resolução: a padrão / *Não será corrigido* / *Duplicado* (a padrão se esses não existirem) |
| Tipo de ocorrência | O tipo de ocorrência escolhido para `type:Name` no assistente |
| Sub-ocorrências | Uma sub-ocorrência de uma ocorrência padrão torna-se sua **subtarefa**; uma sub-ocorrência de uma ocorrência que se tornou um épico obtém-a como principal. Níveis mais profundos e sub-ocorrências em outros repositórios tornam-se *relaciona-se com* links. |
| *Bloqueado por* | Links *Bloqueia* |
| Imagens e arquivos em textos (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Anexos, e os links de texto para a cópia. O GitHub não tem uma lista de anexos; o BuggyWuggy os encontra nos textos. |
| Links completos para ocorrências do repositório | A chave da ocorrência importada |
| Cronologia (comentários, título, legendas, atribuídos, marco, fechar, reabrir, referências de solicitações de pull) | Comentários e histórico com o autor original e a data |

O GitHub envia arquivos de endereços temporários para outro lugar (um redirecionamento); o BuggyWuggy os baixa
**sem** o token, que vai apenas para a API. Arquivos de repositórios privados, portanto, muitas vezes não podem ser copiados; o texto mantém o link para o original e o log tem um aviso.

**Limites de taxa.** Com um token o GitHub permite 5000 solicitações por hora. Uma importação faz cerca de duas
solicitações por ocorrência (mais para ocorrências com sub-ocorrências, dependências ou mais de 100 entradas na cronologia),
uma por anexo e uma por pessoa. Quando o limite é atingido, a importação espera até que o GitHub o redefina, no máximo uma hora; a linha de status mostra até quando.

#### GitLab {#gitlab}

A importação do GitLab lê um projeto através da API REST do GitLab (v4), com o mesmo assistente de quatro etapas.

1. **Conexão.** O endereço é `https://gitlab.com`, ou o endereço do seu próprio GitLab
   (incluindo seu caminho, por exemplo, `https://example.org/gitlab`; o BuggyWuggy encontra a API sob
   `/api/v4`). Um token é opcional para projetos públicos em um GitLab próprio, mas
   gitlab.com e a maioria dos outros grandes servidores públicos (como gitlab.gnome.org) mostram rótulos,
   comentários e histórico apenas para usuários conectados: lá, qualquer token de conta gratuita é suficiente.
   *Testar conexão* sem um token já verifica isso.
   - Crie um token pessoal, de projeto ou de grupo com o escopo **`read_api`** em
     *Preferências → Tokens de acesso*. Ele nunca precisa de mais: o importador só lê.
   - Com o token de um administrador do GitLab, ou para pessoas que tornaram seu endereço de e-mail
     público, o BuggyWuggy pode corresponder pessoas a contas existentes por meio do endereço de e-mail.
2. **Repositório.** Projetos podem estar em subgrupos: procure, ou digite o caminho completo, como
   `group/subgroup/project`.
3. **Mapping** e 4. **Start** funcionam como no Forgejo. Os tipos de ocorrência do GitLab diferentes de *issue*
   (*incident*, *test case*, *task*) são listados como `type:Incident` etc.; eles são ignorados a menos
   que você os mapeie para um tipo de ocorrência.

O que é importado, onde difere do Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Comentários. **Notas internas não são importadas**: o BuggyWuggy não tem comentários internos, então elas ficariam visíveis para todos que puderem navegar no projeto. |
| System notes and resource events (labels, milestone, close, reopen, title, assignees, due date) | Histórico com o autor original e a data. Alterações no título, atribuição e data de vencimento são lidas das notas do sistema do GitLab (em inglês). |
| Confidential issues | **Ocorrências com acesso restrito**, com o autor da ocorrência como visualizador; o atribuído vê uma ocorrência restrita de qualquer forma, assim como todos com *Ver ocorrências restritas* no projeto. Importações antes do BuggyWuggy 3.6 davam a essas ocorrências a legenda `confidential` em vez disso, deixando-as visíveis. |
| Linked issues: *is blocked by* / *relates to* | *Blocks* / *Relates* links |
| Merge requests related to the issue | **Ligações externas** para a solicitação de mesclagem |
| Uploads in texts (`/uploads/…`) | Anexos, e os links de texto para a cópia. O BuggyWuggy usa a API de uploads (GitLab 17.4 e posterior) e, caso contrário, o endereço web do projeto. |
| `#12`, `group/project#12`, links to `…/-/issues/12` | A chave da ocorrência importada; outras referências tornam-se links para o GitLab. `!12` (solicitações de mesclagem) permanece como está. |

Não importado: épicos, iterações, peso, rastreamento de tempo, emoji de recompensa e a hierarquia de tarefas
(tarefas filhas são importadas como ocorrências separadas, sem um principal).

**Limites de taxa.** O gitlab.com permite cerca de 2000 solicitações de API por minuto com um token. Uma importação faz
cerca de sete solicitações por ocorrência, mais uma por anexo e uma por pessoa.

#### Jira {#jira}

A importação do Jira lê um projeto do Jira através da API REST v2, que tanto o Jira Cloud quanto o Jira Server /
Data Center possuem, com o mesmo assistente de quatro etapas.

1. **Conexão.** O endereço do seu Jira: `https://your-site.atlassian.net` para o Jira Cloud,
   ou o endereço do seu próprio servidor, incluindo seu caminho (por exemplo, `https://example.org/jira`). Um link para uma
   página do Jira (`…/browse/ABC-1`) também funciona.
   - **Jira Cloud:** seu endereço de e-mail e um **token de API** (*Configurações da conta → Segurança →
     Criar e gerenciar tokens de API*). Escolha um token sem permissões de escrita se possível.
   - **Jira Server / Data Center:** um **token de acesso pessoal** (*Perfil → Tokens de Acesso Pessoal*,
     Jira 8.14 e posterior) com o campo de nome de usuário deixado vazio, ou seu nome de usuário e
     senha.
   - Um Jira público pode ser lido sem fazer login.
   A conta só precisa navegar no projeto; o importador nunca altera nada no Jira.
2. **Projeto.** Procure por parte do nome, ou digite a chave do projeto (`ABC`). Para um novo
   projeto do BuggyWuggy, a chave e o nome do Jira são sugeridos.
3. **Mapeamento.** Além das legendas do Jira, o assistente lista os **tipos de ocorrência** do Jira como `type:Bug`,
   suas **prioridades** como `priority/Major` e seus **componentes** como `component/Backend`. As
   sugestões mapeiam tipos de ocorrência e prioridades com o mesmo (ou um nome comum), `type:Epic` para
   o tipo de épico e componentes para componentes do projeto; mude o que quiser.
4. **Iniciar** funciona como no Forgejo.

O que é importado:

| Jira | BuggyWuggy |
|---|---|
| Resumo, descrição, autor da ocorrência, atribuída a, data de vencimento, criado, atualizado, resolvida | Os mesmos campos. Textos são convertidos da marcação wiki do Jira para Markdown. |
| Estado | Aberta ou fechada (categoria de estado *Feito*); a resolução define *Corrigido*/*Feito*, *Não será corrigido* ou *Duplicado*. Outros estados, como *Em andamento*, tornam-se abertos. |
| Tipo de ocorrência, prioridade, componentes, legendas | Como mapeado no assistente |
| Versões de correção | Versões do projeto; uma ocorrência recebe sua **primeira** versão de correção. As versões mantêm sua data de lançamento e estado de lançamento. |
| Comentários | Comentários. **Comentários restritos a uma função ou grupo, e comentários internos do Jira Service Management, não são importados**: eles ficariam visíveis para todos que podem navegar no projeto. |
| Histórico de alterações (resumo, legendas, tipo, prioridade, componentes, atribuída a, versão de correção, data de vencimento, estado, resolução) | Histórico com o autor original e data |
| Subtarefas, e as ocorrências em um épico | Subtarefas, e ocorrências no épico (quando `type:Epic` é mapeado para o tipo de épico) |
| Ligações de ocorrência | Ligações do tipo de ligação com o mesmo nome (*Bloqueia*, *Duplica*, *Clonadores*, *Relaciona*), outros tipos de ligação como *Relaciona*. Ligações para ocorrências que não foram importadas são omitidas. |
| Ligações web (ligações remotas) | **Ligações externas**; ligações para solicitações de pull ou merge são marcadas como tais |
| Anexos | Anexos; `!image.png!` e `[^file.pdf]` em textos apontam para a cópia. |
| Ocorrências com um nível de segurança | **Ocorrências restritas**, com o autor da ocorrência como visualizador; o atribuído vê uma ocorrência restrita de qualquer forma, assim como todos com *Visualizar ocorrências restritas* no projeto. Importações antes do BuggyWuggy 3.6 davam a essas ocorrências a legenda `restricted` em vez disso, e deixavam-as visíveis. |
| `ABC-12` e ligações para `…/browse/ABC-12` | A chave da ocorrência importada. Chaves de ocorrências que não foram importadas apontam para o Jira quando são do mesmo projeto, e permanecem como são de outra forma. |
| `[~user]` mencionado | `@Display Name` |

Não importado: sprints, pontos de história e outros campos personalizados, registros de trabalho e rastreamento de tempo,
votos, acompanhadores e versões afetadas.

**Limites de taxa.** O Jira Cloud limita as solicitações por minuto e pede aos clientes que esperem quando fazem
muitas; a importação então espera tanto quanto o Jira disser. O Jira Server e Data Center só limitam
solicitações quando um administrador ativou isso. Uma importação faz cerca de três solicitações por ocorrência
(o histórico de alterações da ocorrência, comentários e ligações web), mais uma por anexo.

#### Redmine {#redmine}

A importação do Redmine lê um projeto do Redmine (sem seus subprojetos) através da API REST do Redmine, com o mesmo assistente de quatro etapas.

1. **Conexão.** O endereço do seu Redmine, incluindo seu caminho (por exemplo,
   `https://example.org/redmine`); um link para uma página do Redmine (`…/projects/web/issues`) também funciona.
   - Sua **chave da API** (*Minha conta → Chave de acesso da API*), com o campo de nome de usuário deixado vazio.
   - Ou seu nome de usuário e senha.
   - Projetos públicos podem ser lidos sem fazer login.
   Para fazer login, um administrador do Redmine deve ter ativado **Habilitar serviço web REST**
   (*Administração → Configurações → API*).
   A conta só precisa visualizar as ocorrências do projeto; o importador nunca altera nada no
   Redmine. Com uma chave de administrador, a importação também vê logins e endereços de e-mail, o que
   ajuda a corresponder pessoas a contas existentes; sem ela, as pessoas são conhecidas apenas pelo nome.
2. **Projeto.** Procure por parte do nome, ou digite o identificador do projeto (`web`). Para um novo
   projeto do BuggyWuggy, o nome é sugerido, e uma chave é feita a partir dele.
3. **Mapeamento.** O Redmine não tem legendas: o assistente lista seus **rastreadores** como `type:Bug`, seus
   **prioridades** como `priority/High` e seus **categorias** como `component/Backend`, com
   sugestões como no Jira.
4. **Iniciar** funciona como no Forgejo.

O que é importado:

| Redmine | BuggyWuggy |
|---|---|
| Assunto, descrição, autor, atribuída a, data de vencimento, criado, atualizado, fechado | Os mesmos campos. Textile é convertido para Markdown (veja abaixo). |
| Estado | Aberta ou fechada (estados marcados *Ocorrência fechada*); *Rejeitado* e os similares definem *Não será corrigido*, uma ocorrência que duplica outra *Duplicada*. |
| Rastreador, prioridade, categoria | Como mapeado no assistente |
| Versão alvo | A versão; as versões mantêm sua data de vencimento, e versões *fechadas* são liberadas. Versões compartilhadas por outros projetos são incluídas. |
| Notas | Comentários. **Notas privadas não são importadas**: elas tornariam visíveis para todos que podem navegar no projeto. |
| Jornal (assunto, rastreador, prioridade, categoria, atribuída a, versão alvo, data de vencimento, estado) | Histórico com o autor original e a data |
| Subtarefas | Subtarefas, um nível profundo (níveis mais profundos como links *Relaciona* |
| Relações | *Bloqueia* e *precede* tornam-se dependências; *é duplicado de* um link *Duplicado*, *copiado para* um link *Clonadores*, *relacionado a* um link *Relaciona*. Relações com ocorrências que não foram importadas são omitidas; ocorrências de outros projetos são encontradas quando esse projeto foi importado anteriormente. |
| Arquivos | Anexos; `!image.png!`, `attachment:file.pdf` e links Markdown para um nome de arquivo apontam para a cópia. |
| Ocorrências privadas | **Ocorrências restritas**, com o autor da ocorrência como visualizador; o atribuído vê uma ocorrência restrita de qualquer forma, assim como todos com *Visualizar ocorrências restritas* no projeto. Importações antes do BuggyWuggy 3.6 davam a essas ocorrências a legenda `restricted` em vez disso, e deixavam-as visíveis. |
| `#12` e links para `…/issues/12` | A chave da ocorrência importada; números de ocorrências que não foram importadas apontam para o Redmine. |
| `[[Wiki page]]` | Um link para a página no wiki do Redmine |

**Formatação de texto.** O Redmine formata textos com Textile ou Markdown, conforme escolhido pelo administrador,
e a API não diz qual. A importação adivinha a partir das descrições do projeto
(`h2.`, `"text":url` e `<pre>` significam Textile; `[text](url)` e fences de código significam Markdown).
Textile é convertido para Markdown; Markdown é mantido.

Não importado: campos personalizados, data de início, % concluído, tempo estimado e gasto, acompanhantes, histórico da descrição, e o wiki, fóruns, notícias, documentos e repositórios do projeto.

**Limites de taxa.** O Redmine não tem nenhum próprio. Uma importação faz uma solicitação por ocorrência (com seu
jornal), uma por pessoa e uma por anexo, mais uma página de 100 ocorrências de cada vez.

#### Trac {#trac}

A importação do Trac lê os tickets de um ambiente do Trac através da interface XML-RPC do
**plugin TracXMLRPC** (`/rpc`, e `/login/rpc` ao fazer login), com o mesmo assistente de quatro etapas.
O próprio Trac não possui outra interface que forneça os textos originais e o histórico completo das alterações.

1. **Conexão.** O endereço do ambiente (por exemplo, `https://trac.example.org/project`); um
   link para um ticket também funciona. Insira seu **nome de usuário e senha** do Trac, ou deixe ambos vazios
   para ler como anônimo. O usuário (ou *anônimo*) precisa das permissões **XML_RPC** e
   **TICKET_VIEW** (*Admin → Permissões*). Fazer login usa autenticação básica em `/login`; um
   Trac que oferece apenas autenticação digestiva ou um formulário de login não pode ser lido dessa forma ainda.
2. **Projeto.** Um ambiente é um projeto: ele é listado com a última parte de seu endereço
   como nome.
3. **Mapeamento.** O assistente lista os **tipos de ticket** do Trac como `type:defect`, **prioridades** como
   `priority/major`, **componentes** como `component/core` e **gravidades** como
   `severity/blocker`; **palavras-chave** são rótulos. `defect` é sugerido como *Bug*, `enhancement`
   como *Feature*.
4. **Iniciar** funciona como no Forgejo.

O que é importado:

| Trac | BuggyWuggy |
|---|---|
| Resumo, descrição, autor da ocorrência, responsável, criado, alterado | Os mesmos campos. Os textos são convertidos do WikiFormatting para Markdown. |
| Estado | Aberta, ou fechada (estado *fechado*); a resolução define *Corrigida*, *Não será corrigida* (*wontfix*, *inválido*, *worksforme*) ou *Duplicada*. |
| Tipo, prioridade, componente, gravidade, palavras-chave | Como mapeado no assistente |
| Marca-milha | A versão; as marcas-milhas mantêm sua data de vencimento, e as concluídas são liberadas. |
| Comentários | Comentários |
| Registro de alterações (resumo, tipo, prioridade, componente, gravidade, palavras-chave, responsável, marca-milha, estado) | Histórico com o autor original e a data |
| Anexos | Anexos; `[[Image(file.png)]]` e `attachment:file.txt` apontam para a cópia. |
| `#12`, `ticket:12` e links para `…/ticket/12` | A chave do ticket importado |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Links para a página no Trac |
| *blocked by* (plugin MasterTickets) | Dependências |
| *parents* (plugin Subtickets) | Subtarefas, um nível profundo |
| *sensitive* (plugin SensitiveTickets) | **Ocorrências com acesso restrito**, com o autor da ocorrência como visualizador; o responsável vê uma ocorrência restrita de qualquer forma, assim como todos com *Visualizar ocorrências restritas* no projeto. Importações antes do BuggyWuggy 3.6 davam a essas ocorrências a legenda `restricted` em vez disso, e deixavam-as visíveis. |

As pessoas são conhecidas no Trac apenas pelo nome de usuário (ou pelo nome e endereço de e-mail, para tickets de pessoas
que não estavam logadas); a importação não pode ler seus nomes ou endereços de e-mail. Corresponda-as a
contas existentes no assistente quando necessário.

Não importado: CC, versão, outros campos personalizados, rastreamento de tempo, edições de comentários, o
histórico da descrição, e o wiki e navegador do repositório.

**Limites de taxa.** O Trac não tem nenhum. Uma importação faz três solicitações por ticket (o ticket, seus
anexos e seu registro de alterações), mais uma por anexo.

#### Bugzilla {#bugzilla}

A importação do Bugzilla lê os bugs de um **produto** do Bugzilla através da API REST do Bugzilla
(Bugzilla 5.0 e versões posteriores), com o mesmo assistente de quatro etapas.

1. **Conexão.** O endereço do seu Bugzilla, incluindo seu caminho (por exemplo,
   `https://bugzilla.example.org`); um link para um bug (`…/show_bug.cgi?id=12`) também funciona. A API está
   localizada em `/rest` ou, onde o servidor web não reescreve esse endereço, em `/rest.cgi`.
   - Sua **chave de API** (*Preferências → Chaves da API*), com o campo de login deixado vazio.
   - Ou seu login e senha.
   - Produtos públicos podem ser lidos sem fazer login.
   O Bugzilla aceita essas informações nos cabeçalhos próprios dele (`X-BUGZILLA-API-KEY`, ou `X-BUGZILLA-LOGIN` e
   `X-BUGZILLA-PASSWORD`), que o BuggyWuggy envia apenas ao próprio Bugzilla. A conta só
   precisa ver os bugs do produto; o importador nunca altera nada no Bugzilla.
2. **Projeto.** Procure por parte do nome do produto. Para um novo projeto do BuggyWuggy, o nome é
   sugerido, e uma chave é criada com base nele.
3. **Mapeamento.** O assistente lista o **tipo** de bug como `type:defect` (antes do Bugzilla 5.2, que não tem tipos: `type:enhancement` para bugs com severidade *enhancement*), a **prioridade** como
   `priority/P1`, a **severidade** como `severity/critical` e o **componente** como
   `component/Backend`; **palavras-chave** são rótulos. `defect` é sugerido como *Bug*, `enhancement` como
   *Feature*, P1 a P5 como *Highest* a *Lowest*.
4. **Iniciar** funciona da mesma forma que no Forgejo.

O que é importado:

| Bugzilla | BuggyWuggy |
|---|---|
| Resumo, autor da ocorrência, atribuída a, prazo, aberta, alterada | Os mesmos campos |
| Comentário 0 | A descrição |
| Status, resolução | Aberta ou fechada (os status que o Bugzilla marca como abertos ou não); *WONTFIX*, *INVALID*, *WORKSFORME* e similares definem *Won't Fix*, um duplicado *Duplicate*. O tempo em que foi fechada vem da atividade. |
| Tipo, prioridade, severidade, componente, palavras-chave | Como mapeado no assistente |
| Milestone alvo | A versão; milestones inativos são liberados |
| Outros comentários | Comentários. **Comentários privados não são importados**: eles ficariam visíveis para todos que podem navegar no projeto. |
| Atividade (resumo, tipo, prioridade, severidade, componente, palavras-chave, atribuída a, milestone alvo, prazo, status) | Histórico com o autor original e data |
| Dependências / bloqueia | Dependências. Bugs de outros produtos são encontrados quando esse produto foi importado anteriormente. |
| Duplicado de | Um link *Duplicate* |
| Veja também (bugs do mesmo Bugzilla) | Um link *Relates* |
| Anexos | Anexos, exceto os obsoletos e privados; "anexo 12" em um texto aponta para a cópia |
| Bugs em grupos | **Ocorrências com acesso restrito**, com o autor da ocorrência como visualizador; o atribuído a vê uma ocorrência com acesso restrito de qualquer forma, assim como todos com *Ver ocorrências com acesso restrito* no projeto. Importações antes do BuggyWuggy 3.6 davam a essas ocorrências a legenda `restricted`, deixando-as visíveis. |
| `bug 12` e links para `…/show_bug.cgi?id=12` | A chave da ocorrência importada |

**Texto.** Os comentários do Bugzilla são texto simples (o Bugzilla 5.2 também pode usar Markdown, que é mantido).
A importação escapa o que o Markdown interpretaria como formatação, então `*`, `_`, `#` e `<b>` permanecem como
foram digitados; linhas citadas (`> …`) permanecem como citações, e linhas indentadas (trilhas de pilha) são mostradas como
código.

**Pessoas.** O Bugzilla conhece pessoas pelo login, normalmente seu endereço de e-mail. A parte antes do @
vira o login de um placeholder, o endereço seu endereço de e-mail, então o assistente associa pessoas
a contas existentes pelo endereço de e-mail.

Não importado: CC, URL, quadro branco, versão, plataforma, sistema operacional, bandeiras, votos, rastreamento de tempo, campos personalizados e tags de comentários.

**Limites de taxa.** O Bugzilla não tem limites próprios. Uma importação faz três solicitações por bug (seus comentários, atividade e anexos), uma por pessoa e uma por anexo, mais uma página de 100 bugs por vez.

#### MantisBT {#mantisbt}

A importação do MantisBT lê as **ocorrências** de um projeto do MantisBT através da API REST do MantisBT
(MantisBT 2.0 e versões posteriores; o MantisBT 1.x só tem SOAP e não pode ser lido), com o mesmo assistente de quatro etapas.

1. **Conexão.** O endereço do seu MantisBT, incluindo seu caminho (por exemplo,
   `https://mantis.example.org`); um link para uma ocorrência (`…/view.php?id=12`) também funciona. A API está
   localizada em `/api/rest` ou, onde o servidor web não reescreve esse endereço, em `/api/rest/index.php`.
   - Um **token de API** (*Minha Conta → Tokens de API*). A conta só precisa ver as ocorrências do projeto;
     o importador nunca altera nada no MantisBT.
   - Sem um token, apenas o que usuários anônimos podem ver é lido, se o seu MantisBT permitir
     acesso anônimo.
   O token é enviado como o cabeçalho `Authorization`, apenas para o próprio MantisBT.
2. **Projeto.** Procure por parte do nome do projeto. Subprojetos são listados separadamente (*Subprojeto
   da Loja Web*) e importados individualmente: as ocorrências de um subprojeto não fazem parte da importação
   do seu projeto principal. Para um novo projeto do BuggyWuggy, o nome é sugerido, e uma chave é criada com base nele.
3. **Mapeamento.** O MantisBT não tem tipos de ocorrência: a severidade *feature* é listada como `type:feature`
   (sugerida como *Feature*), todas as outras severidades como `type:bug` (sugerida como *Bug*) mais
   `severity/major` e similares. A **prioridade** é listada como `priority/high` (*imediato* e
   *urgente* são sugeridos como *Highest*, *high*, *normal* e *low* como *High*, *Medium* e *Low*),
   a **categoria** como `component/Backend`; **tags** são legendas.
4. **Iniciar** funciona como no Forgejo.

O que é importado:

| MantisBT | BuggyWuggy |
|---|---|
| Resumo, autor da ocorrência, atribuída a, data de vencimento, submetido, atualizado | Os mesmos campos |
| Descrição, passos para reproduzir, informações adicionais | A descrição, os dois últimos sob seus próprios títulos |
| Campos personalizados, plataforma, sistema operacional, versão do sistema operacional, versão do produto, versão de construção do produto, reproduzibilidade | Uma tabela no final da descrição (apenas os campos preenchidos) |
| Estado, resolução | Fechado a partir de *resolvida*; *duplicado* define *Duplicate*, *não será corrigido*, *não é possível reproduzir*, *não corrigível*, *não há alteração necessária* e *suspenso* define *Won't Fix*. O tempo em que foi fechado vem da história. |
| Severidade, prioridade, categoria, tags | Como mapeado no assistente |
| Corrigido na versão, caso contrário versão alvo | A versão; versões liberadas e obsoletas são liberadas |
| Notas | Comentários, com o tempo da nota (rastreamento de tempo) como seu tempo despendido. **As notas privadas não são importadas**: elas ficariam visíveis para todos que puderem ver a ocorrência. |
| Ocorrências privadas | **Ocorrências com acesso restrito**, com o autor da ocorrência como visualizador; o responsável vê uma ocorrência com acesso restrito de qualquer forma, assim como todos com *Ver ocorrências com acesso restrito* no projeto |
| Histórico (resumo, prioridade, severidade, categoria, atribuída a, versão, data de vencimento, estado) | Histórico com o autor original e a data |
| Pai de / filho de | Uma dependência: o pai é bloqueado pelo filho |
| Duplicado de / tem duplicado | Um link *Duplicate* |
| Relacionado a | Um link *Relates* |
| Arquivos da ocorrência e de suas notas | Anexos da ocorrência |
| `#12` e links para `…/view.php?id=12` | A chave da ocorrência importada. Ocorrências de outros projetos são encontradas quando esse projeto foi importado anteriormente. |

**Texto.** Textos do MantisBT são texto simples. A importação escapa o que o Markdown interpretaria como
formatação, então `*`, `_`, `#` e `<b>` permanecem como foram digitados; linhas citadas (`> …`) permanecem como citações,
e linhas indentadas (trilhas de pilha) são mostradas como código. Uma referência a uma nota (`~45`) permanece como texto.

**Pessoas.** O MantisBT conhece as pessoas pelo nome de usuário. Um espaço reservado obtém esse nome de usuário e o nome real; o MantisBT mostra endereços de e-mail apenas para aqueles que podem vê-los (normalmente administradores),
então, com o token de um administrador, o assistente pode corresponder mais pessoas a contas existentes por
endereço de e-mail.

Não importado: monitores, patrocínios, a bandeira de fixo, ETA e projeção, e a história de tags
e campos personalizados.

**Limites de taxa.** O MantisBT não tem nenhum próprio. Uma importação lê as ocorrências 50 de cada vez, depois
cada ocorrência uma vez mais para suas notas, histórico e relações, e cada anexo.

#### Um servidor inteiro {#a-whole-server}

Para mover todos os projetos de um servidor, use uma **migração de servidor** em vez do assistente por projeto:
uma página que lista todos os projetos do servidor, importa-os um por um e mostra, a qualquer momento
(também após um recarregamento e para outros administradores), quais projetos estão concluídos, falhados,
aguardando ou ainda não iniciados. Uma falha interrompe apenas aquele projeto; tente novamente quando a causa for
resolvida.

1. **Administração → Importar → Migrações de servidor → Nova migração de servidor.** Escolha o tipo de
   servidor (cada rastreador acima), insira seu endereço e token (como no assistente dele) e clique
   **Testar conexão**, depois **Criar**. *Criar projetos durante a importação* está ativado por padrão.
2. **A página da migração** lista todos os projetos do servidor, incluindo subprojetos, com
   por projeto:
   - o **destino**: um novo projeto, com uma chave e nome propostos que ainda não estão em uso (edite-os na
     linha), ou um projeto existente;
   - **acesso** de um novo projeto: *Todo mundo* (os papéis padrão, como para qualquer novo projeto) ou
     *Apenas as pessoas do próprio projeto* para um projeto que era privado na fonte. Nesse caso, o projeto não
     recebe o grupo *usuários* no papel Usuários; em vez disso, após cada importação, as pessoas que aparecem
     nele (autor da ocorrência, atribuída a, comentários) e podem fazer login recebem o papel Usuários. Adicione outros
     depois, sob os papéis do projeto;
   - o **status**: não iniciado, aguardando (com sua posição na fila), em execução, concluído, concluído com
     avisos, falhado ou ignorado, com os contadores e o log da última importação.
3. **Importar** um projeto, ou marcar vários e **Importar selecionados**. As importações executam **uma por vez**
   na ordem em que você as iniciou, também quando você sair da página; após um reinício do BuggyWuggy
   a fila continua, e uma importação que estava em execução termina como falhada: **De novo** executa uma vez mais
   e adiciona apenas o que falta. **Ignorar** marca projetos que você não quer.
4. **A mapeamento** (aba *Mapeamento*) é compartilhada por todos os projetos da migração e preenchida conforme você
   avança: as legendas que uma importação encontra recebem a sugestão do assistente (`type:bug` → tipo de ocorrência Bug,
   `priority/high` → prioridade Alta, `component/…` → componente), e as pessoas da fonte
   são correspondidas uma vez (pelo endereço de e-mail, caso contrário como espaços reservados) e depois usadas para cada próximo
   projeto, então ninguém recebe um segundo espaço reservado. As alterações se aplicam às próximas importações; o que foi
   importado permanece como estava.
5. **Atualizar referências.** Uma referência a uma ocorrência de um projeto que ainda não foi importado
   se torna um link para a fonte, e um link ou dependência para ele aguarda. **Atualizar referências**
   transforma esses links em links para as ocorrências importadas e faz os links e dependências aguardando,
   sem ler a fonte novamente. Use-o quando o último projeto estiver concluído (a página mostra quantos links aguardam),
   ou entre eles.
6. **Concluir a migração** quando você estiver pronto: a página permanece como um registro, somente leitura.

**O token de uma migração** é mantido, criptografado com a [chave de importação](#keys-for-secrets), para
que as importações possam ser executadas enquanto você está ausente. Ele é removido após 24 horas sem uso e quando a
migração é concluída ou excluída; a página então pede-o novamente. Excluir uma migração nunca
exclui os projetos que ela importou.

#### Progresso, linha de estado e log {#progress-status-line-and-log}

Enquanto uma importação está em execução, **cada página de administração mostra uma linha de estado** com seu progresso e
o que está sendo feito, por exemplo, *Ocorrência 12 de 140: #456*, ou *Aguardando o limite de taxa de api.github.com
até 14:05*. A própria página da importação tem os contadores, um botão **Cancelar importação** e o log.

O log pode ser baixado como um arquivo de texto com **Baixar log** na página da importação
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Cada linha do log também é escrita no
log da aplicação, sob o registrador `org.buggywuggy.import`, então com systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Ninguém recebe e-mail sobre ocorrências importadas. As datas são as originais; a entrada de histórico
*Importado de* tem a data e o autor da importação.

**Executando novamente.** **Executar novamente** na página de importação repete-a com as mesmas configurações. Ocorrências
que foram importadas antes não são importadas novamente (também não quando elas mudaram na fonte); apenas
seus novos comentários são adicionados, e novas ocorrências são importadas. Quando algumas ocorrências falharam, a importação
termina como *Falhou* com um aviso por ocorrência; executá-la novamente importa apenas essas. Ocorrências de um
projeto excluído contam como não importadas.

**O token de acesso de um mágico nunca é armazenado**: nem no banco de dados e nem no log.
BuggyWuggy mantém-o na memória por 24 horas, então **Executar novamente** funciona sem digitá-lo; após um
reinício você é perguntado por ele novamente. Uma [migração do servidor](#a-whole-server) mantém seu token
criptografado, por no máximo 24 horas sem uso.

### Projetos de exemplo {#example-projects}

A página de configuração adiciona três projetos de exemplo, a menos que você desative **Adicionar projetos de exemplo**:
*Projeto de exemplo* (`EX`), *Exemplo com testes* (`TEST`) e *Exemplo com processos* (`PROC`).
Eles contam uma história sobre as últimas duas semanas: um cliente envia uma mensagem dizendo que a confirmação do formulário de contato não chega, um teste reproduz o problema e atrasa um lançamento, e um processo onboarding um novo funcionário. Os textos estão na língua da página de configuração (inglês, holandês, alemão, francês, espanhol, italiano, português ou ucraniano; outras línguas usam inglês).

As pessoas de exemplo (`ex.robin`, `ex.tess`, … e o cliente Sam Peters) não podem fazer login: elas não têm senha. Nenhuma e-mail ou webhook foi enviado para nada nos exemplos.

Em **Administração → Importar → Projetos de exemplo** você os remove: os três projetos com todas as suas ocorrências, e as pessoas de exemplo (uma pessoa que ainda é usada em outro lugar é desativada em vez disso). Você pode adicioná-los novamente lá, desde que nenhum outro projeto use as chaves `EX`, `TEST` ou `PROC`.

### Doação {#donation}

BuggyWuggy é um software de código aberto, mas desenvolver e apoiar ele leva tempo. Organizações podem apoiá-lo com uma doação anual opcional através de
[Open Collective](https://opencollective.com/buggywuggy), que mantém um registro público do que entra e para o que é gasto, e envia os recibos. Uma doação vem com um *código de doação* por um ano. Abaixo do formulário de login, **Apoio ao desenvolvimento contínuo do BuggyWuggy** mostra se esta instalação apoia o projeto:

- *Ainda não está apoiando — torne-se um apoiador do BuggyWuggy!* quando nenhum código de doação foi inserido antes;
- *Apoiador ativo — obrigado por apoiar o BuggyWuggy!* enquanto o código de doação estiver válido, com o nome da empresa quando foi fornecido com a doação (apenas na página de login desta instalação, nunca em uma lista pública);
- *Apoio expirado — renove sua contribuição anual para continuar apoiando o desenvolvimento do BuggyWuggy.* quando todos os códigos de doação expiraram.

*Clique aqui para mais informações* explica por que as doações importam. O link leva, após o login como administrador, a **Administração → Doação** (as páginas de administração mostram a mesma solicitação enquanto não houver um código de doação válido):

1. Escolha o país (digite para pesquisar) e o número de usuários (por padrão o número de contas ativas). A contribuição sugerida é de 7 € por usuário por mês na Holanda, e em outros lugares proporcional ao preço de um Big Mac lá (índice Big Mac da The Economist, incluído com o BuggyWuggy, pesquisa mais recente). A página mostra o valor anual na moeda local e em euros, a moeda da coletiva (convertido com as taxas de câmbio da pesquisa). Empresa, contato, e-mail e telefone são opcionais: uma doação pode ser anônima.
2. **Doar através do Open Collective** dá a esta doação um novo segredo *desafio* e uma *referência* pública derivada dele (como `D-4RTA-P0ZC-7K2D-QX9M`), e abre o site da doação
(`BUGGYWUGGY_DONATION_SITE`, `/start`), que passa para o Open Collective com o valor, um intervalo anual e a referência como uma etiqueta. Pague lá, como convidado ou *incógnito* se quiser; uma contribuição recorrente anual renova por si mesma.
3. O Open Collective envia o navegador de volta (através do `/done` do site da doação) para esta página.
Antes disso, pode mostrar *Por favor, tenha cuidado ... sua solicitação está sendo redirecionada para donate.buggywuggy.org*: o Open Collective pede isso para cada site que não está em sua própria lista de sites confiáveis; se isso acontecer, escolha **Continuar**.
Uma vez que a doação foi paga, o balcão de doação do projeto assina um código para a referência e coloca-o no site da doação (`/codes/<reference>`). O BuggyWuggy o busca por si mesmo: imediatamente quando o navegador voltar, a cada alguns minutos nas horas seguintes, depois diariamente por 30 dias. **Verificar agora** busca imediatamente. O código é válido por um ano.
4. **Renovação**: a partir de um mês antes do término do código, o BuggyWuggy busca diariamente um novo código da mesma referência (uma contribuição recorrente). Quando nenhum código foi recebido duas semanas antes do término, ele envia um e-mail aos administradores uma vez.

O BuggyWuggy entra em contato com o site da doação apenas para uma doação iniciada por um administrador, e apenas enquanto espera pelo seu código; ele envia apenas a referência. O desafio nunca sai da instalação, exceto como prova em e-mails de feedback: a referência é pública, mas apenas a instalação que possui o desafio pode mostrar que um código é seu próprio.

**A rota manual**, quando esta instalação não pode acessar a internet ou
`BUGGYWUGGY_DONATION_CODE_FETCH` é `false`: a página mostra a referência e o link do Open Collective para abrir em outro computador. Uma vez paga, abra
`https://donate.buggywuggy.org/codes/<reference>` lá (ou envie a referência para
sales@buggywuggy.org), e cole o código sob **Digite o código de doação**. Códigos de solicitações de cotação antes do Open Collective (`BWL1-…`) também podem ser inseridos lá.

**Registros**: cada etapa de uma doação é registrada por `org.buggywuggy.license.donation` com sua
referência: o URL de início, o endereço completo com o qual o navegador voltou (o que o Open Collective anexou), e cada busca do código com seu URL, status e resultado. Com esse registrador em
`DEBUG`, o site da doação mostra cada endereço antes de prosseguir, para testes.

Enquanto um código de doação estiver válido, cada usuário pode enviar feedback para feedback@buggywuggy.org com **Ajuda → Enviar feedback** (veja o guia do usuário). O e-mail passa pelo próprio servidor de e-mail do BuggyWuggy, com Reply-To definido para o endereço de e-mail do usuário. Ele contém o nome do usuário, o nome de usuário e o endereço de e-mail, a empresa da doação (quando fornecida), o endereço e a versão desta instalação, e o desafio e o código de doação, no texto e nos cabeçalhos
`X-BuggyWuggy-Donor-Challenge` e `X-BuggyWuggy-Donor-Code`. Cabeçalho `X-BuggyWuggy-Feedback`
é `compliment`, `bug` ou `feature`. A conta compartilhada de uma instalação de demonstração não pode enviar feedback.

**Suporte e formação** não estão ligados a doações: são oferecidos pela Coderial BV, a parte comercial por trás do BuggyWuggy. Cada usuário pode solicitar com
**Ajuda → Suporte e formação**, enviados para `BUGGYWUGGY_SUPPORT_ADDRESS`.

A explicação na página de login inclui o quadrinho xkcd 2347 "Dependency" de Randall Munroe,
licenciado sob CC BY-NC 2.5 e mostrado com essa atribuição. Ele não faz parte do BuggyWuggy:
após seu primeiro início, o BuggyWuggy o baixa uma vez de imgs.xkcd.com para
`<data directory>/cache/xkcd/` e o serve por si mesmo, então os visitantes nunca entram em contato com xkcd.com. Quando
o download falha (sem acesso à internet), ele tenta novamente uma vez por dia e a página de login mostra apenas
a atribuição durante esse tempo. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` desativa o download.

### Automatizando com a API REST {#automating-with-the-rest-api}

Tudo no interface web também pode ser feito através da API REST, por exemplo a partir de
scripts. A documentação interativa da API está em `https://<your-server>/api/docs`; quando você está
logado no mesmo navegador, **Experimente** usa sua sessão. As operações de administração
estão em `/api/v1/admin/` (usuários, grupos, permissões globais); a configuração do projeto está em
`/api/v1/projects/{key}/` (componentes, versões, funções).

Scripts e outros programas logam com um **token de API pessoal**. Cada usuário cria o seu próprio
em **Perfil → Tokens de API** (veja o guia do usuário); um token funciona com os direitos desse usuário,
então, para um programa, dê-lhe um usuário próprio com apenas as associações que ele precisa. Envie-o com
cada solicitação:

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- Um token não precisa de token CSRF e nenhuma sessão, nem de segundo fator: o usuário o criou após um
  login completo. Pode ser **apenas leitura** e pode ter um **último dia**.
- O BuggyWuggy mantém apenas um hash SHA-256 de um token, e mostra o token uma vez, quando é criado.
- Um token deixa de funcionar quando é removido, após seu último dia, e enquanto seu usuário não está
  ativo. Tokens são criados e removidos apenas após um login no navegador, nunca com um token.
- Administradores veem os tokens de um usuário na página do usuário sob **Administração → Usuários**,
  com quando cada um foi usado pela última vez, e podem removê-los.
- Um token errado obtém 401, um token apenas de leitura que tenta mudar algo 403.

### Anzóis Web {#webhooks}

Sob **Administração → Anzóis Web** os administradores criam anzóis Web: o BuggyWuggy envia o que
acontece com as ocorrências como JSON para outro programa, por exemplo, para manter outro sistema atualizado ou para
permitir que um programa atue sobre novas ocorrências. Um anzol Web tem uma URL (http ou https), os eventos que deseja
(`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), e todos os projetos ou
apenas alguns.

- **A postagem.** `POST` com um corpo JSON (`"format": "buggywuggy-webhook/1"`): o evento, quando,
  quem o fez (`actor`), a ocorrência como ela está após a alteração (chave, URL, resumo, descrição,
  tipo, estado, prioridade, projeto, autor da ocorrência, atribuída a, `assigneeGroup` (`{id, name}` ou nulo),
  datas, `restricted`), e para `issue.changed` os
  campos alterados (`changes`, como na história), para `issue.commented` o comentário (com
  `external` para comentários que foram enviados por e-mail a um remetente externo, e `timeSpentMinutes`, nulo
  quando o comentário não tem hora). Uma alteração da hora de um comentário é um `issue.changed` com
  o campo `time_spent`. Taxas de custo e custos nunca são enviados. Para uma **ocorrência com acesso restrito** a
  ocorrência tem apenas `id`, `key`, `url`, `status`, `project`, `restricted` e suas datas, `changes`
  apenas os nomes dos campos alterados, e `comment` apenas seu `id`. **Enviar um teste** envia o evento
  `ping`.
- **Cabeçalhos.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (o mesmo para cada tentativa de uma
  postagem: use-o para pular uma repetição) e `X-BuggyWuggy-Signature: sha256=<hex>`, o HMAC-SHA256
  do corpo com o segredo do anzol Web. O segredo é mostrado uma vez, quando o anzol Web é criado ou
  com **Novo segredo**; ele é armazenado criptografado com `data-dir/secrets/webhook.key` (mantenha esse
  arquivo com os backups do diretório de dados).
- **Entrega.** Eventos são enfileirados na mesma transação que a alteração, então nada é perdido em
  um reinício. As postagens de um anzol Web vão uma após a outra, na ordem. Uma postagem sem uma resposta 2xx
  dentro de 10 segundos é tentada novamente após 1, 2, 4, … minutos (no máximo uma hora entre
  tentativas), 10 vezes, e depois conta como falhada; a próxima vai em frente. Uma postagem falhada pode ser
  tentada novamente a partir da página do anzol Web, que mostra as últimas 50 postagens com suas respostas.
  Redirecionamentos não são seguidos. Postagens enviadas e falhadas são removidas após 30 dias.
- **Quem.** Apenas administradores gerenciam anzóis Web, porque um anzol Web envia o conteúdo das ocorrências
  para qualquer endereço e pode atingir servidores em sua própria rede.

Configurações (arquivo de configuração ou ambiente):

| Configuração | Padrão | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | quanto tempo esperar para uma conexão e uma resposta |
| `buggywuggy.webhooks.max-attempts` | `10` | tentativas antes que uma postagem seja considerada falhada |
| `buggywuggy.webhooks.poll-interval` | `5s` | quão frequentemente as postagens pendentes são verificadas |

### Grupos, papéis e permissões padrão {#default-groups-roles-and-permissions}

| Grupo | Permissões globais |
|---|---|
| `administrators` | Administrar BuggyWuggy, criar projetos |
| `users` | Navegar por usuários (necessário para escolher usuários em filtros de pesquisa) |

Cada novo projeto recebe sete **papéis de projeto**. Por padrão, o grupo `users` está no papel
*Usuários* e o grupo `administrators` está no papel *Administradores*:

| Papel de projeto | O que seus membros podem fazer |
|---|---|
| Usuários | Ver o projeto, criar ocorrências, comentar, editar e excluir seus próprios comentários |
| Desenvolvedores | Tudo o que os Usuários podem fazer, mais editar, atribuir e transitar ocorrências, ser atribuído a ocorrências, ligar ocorrências e gerenciar acompanhantes |
| Administradores | Tudo, incluindo excluir ocorrências, editar e excluir comentários de qualquer pessoa, configurar o projeto, gerenciar seu orçamento e taxas de custo (*Gestor orçamental*), ver e restringir ocorrências com acesso restrito (*Ver ocorrências com acesso restrito*), gerenciar casos de teste (*Criador de testes*) e definições de processo (*Criador de processo*) |
| Gestores orçamentais | Ver o projeto, ser atribuído a ocorrências e transitá-las (para passos de processo); *Gestor orçamental* |
| Testadores | Ver o projeto, criar ocorrências, comentar, editar seus próprios comentários, anexar arquivos, ser atribuído a ocorrências e transitá-las; *Criador de testes* |
| Auditores | Ver o projeto; *Ver ocorrências com acesso restrito* |
| Proprietários de processo | Ver o projeto, criar ocorrências, comentar, editar seus próprios comentários, ser atribuído a ocorrências e transitá-las; *Criador de processo* |

Os últimos quatro papéis começam vazios em cada projeto: os administradores do projeto adicionam pessoas a eles
sob *Configurações do projeto → Pessoas e papéis → Mais papéis*. Os administradores do BuggyWuggy alteram o que
os papéis podem fazer sob **Administração → Esquemas de permissão**, e adicionam, renomeiam e excluem papéis
sob **Administração → Papéis do projeto** (veja o Guia do Usuário, *Esquemas de permissão*). Um
esquema de permissão pertence aos projetos, não às pessoas: o esquema diz qual papel detém qual
permissão, e cada projeto diz quem tem qual papel. Projetos
podem usar esquemas diferentes: copie um esquema, altere a cópia e escolha-o nas configurações dos
projetos que precisam dele. Um esquema sempre mantém um detentor de *Administrar projeto*.

A permissão de projeto *Gestor orçamental* (`MANAGE_BUDGET`) decide quem vê e define o orçamento,
as taxas de custo e *Tempo necessário* de um projeto. Não é parte da administração global:
um administrador do BuggyWuggy que não está nesse papel do projeto não vê custos. Para
d dar a alguém apenas essa permissão, adicione-os ao papel *Gestores orçamentais* do projeto.

A permissão de projeto *Ver ocorrências com acesso restrito* (`VIEW_RESTRICTED_ISSUES`) permite que alguém veja cada
ocorrência com acesso restrito do projeto e restringir ocorrências; veja o Guia do Usuário, *Ocorrências com acesso restrito*.
Como *Gestor orçamental*, não é parte da administração global; dê-a adicionando alguém ao
papel *Auditores* (ou *Administradores*) do projeto.

A permissão de projeto *Criador de testes* (`MANAGE_TESTS`) permite que alguém crie, altere, arquive e
exclua os casos de teste do projeto; veja o Guia do Usuário, *Testes*. Executar um teste só precisa
permissão para criar ocorrências. Também é concedida através do papel *Administradores*.

A permissão de projeto *Criador de processo* (`MANAGE_PROCESSES`) permite que alguém crie, altere,
arquive e exclua as definições de processo do projeto; veja o Guia do Usuário, *Processos*.
Iniciar um processo só precisa permissão para criar ocorrências. É concedida através do papel
*Administradores*. Em **Administração → Resoluções** você escolhe quais resoluções contam como concluídas
para um passo de processo (por padrão *Concluído* e *Corrigido*); qualquer outra resolução rejeita o passo.
Passos atrasados são verificados a cada minuto (configuração `buggywuggy.processes.deadline-interval`); com
vários instâncias do BuggyWuggy em um banco de dados, cada passo escala uma vez.

Note que usuários comuns podem ver cada projeto, mas não podem trabalhar em ocorrências até que você os adicione
(ou um grupo) ao papel *Desenvolvedores* de um projeto. Para ocultar um projeto de todos
exceto seus membros, remova o grupo `users` do papel *Usuários* do projeto.

Alterações nos papéis de projeto têm efeito imediato; os usuários não precisam se logar novamente.

## Backup and restore {#backup-and-restore}

BuggyWuggy keeps its data in two places, and a complete backup contains both:

- the **PostgreSQL database**: everything except the contents of attached files;
- the **data directory** (`BUGGYWUGGY_DATA_DIR`): the attached files, and the
  [keys for secrets](#keys-for-secrets) in `secrets/` (unless you give them as variables). Its
  `cache` directory need not be backed up: BuggyWuggy downloads its contents again when they
  are missing. With [attachments in object storage](#attachment-storage), the attached files
  are in the bucket instead.

The keys protect the secrets in the database: keep backups of the `secrets` directory (or of
the variables or Secret that hold the keys) apart from the database backups where you can,
and only readable for root.

### Banco de dados {#database}

Faça backup com `pg_dump`. Ele produz um instantâneo consistente enquanto o BuggyWuggy continua em execução:

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Restaure em um banco de dados vazio, com o BuggyWuggy desligado:

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### Arquivos anexos {#attachment-files}

Os arquivos são armazenados sob `<data directory>/attachments/` com nomes gerados; o banco de dados
sabe qual arquivo pertence a qual anexo. Os arquivos são adicionados ou excluídos, nunca
alterados, então uma cópia simples é segura enquanto o BuggyWuggy está em execução. Faça um backup do banco de dados **primeiro** e os
arquivos em seguida; então cada anexo no backup do banco de dados tem seu arquivo:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Restaure os arquivos para o diretório de dados antes de iniciar o BuggyWuggy, pertencentes ao
usuário `buggywuggy`. Arquivos que estão na cópia, mas não estão mais no banco de dados não causam danos.

Com [anexos em armazenamento de objetos](#attachment-storage), faça o backup do bucket (ou da parte
sob o prefixo) da mesma forma, após o banco de dados: ative a versão do bucket, ou
copie-o para outro bucket ou para o disco. Objetos também são adicionados ou excluídos:

```sh
aws s3 sync s3://acme-buggywuggy/attachments/ /backup/buggywuggy-files/
```

Teste regularmente seu procedimento de restauração.

### Do interface web {#from-the-web-interface}

**Administração → Backup** cria e restaura um backup completo sem acesso ao shell: para mover
BuggyWuggy para outro servidor, para fazer uma cópia de teste da produção ou para voltar após um erro.
Para backups programados, continue usando `pg_dump` e uma cópia do diretório de dados acima mencionado.

**Backup de dados** baixa `buggywuggy-<host>-<date>.zip` enquanto BuggyWuggy continua em execução. Ele contém:

- `database/<table>.copy`: cada tabela, lida em um único snapshot consistente, no formato `COPY`
  da PostgreSQL; BuggyWuggy não precisa de `pg_dump` para isso. Sessões de login são omitidas.
- `attachments/`: cada arquivo anexado desse snapshot.
- `manifest.json`, escrito por último: a versão de BuggyWuggy e do banco de dados, se é uma
  instalação de demonstração, quem fez o backup e quando, um checksum SHA-256 de cada outro arquivo, e um
  hash SHA-256 de cada [chave para segredos](#keys-for-secrets) (não as chaves em si). Um download
  que foi interrompido não tem manifesto e não pode ser restaurado.

Abaixo do botão, *Chaves para segredos* lista as chaves (autenticação de dois fatores, webhooks, servidor de IA,
armazenamento de anexos e importações) e de onde cada uma vem: *Variável de ambiente*, *Arquivo (…_FILE)* ou *Pasta de segredos*,
com a variável ou arquivo. As chaves em si nunca são mostradas e não estão no backup: mantenha-as
seguras separadamente.

O zip contém cada hash de senha, endereço de e-mail e ocorrência com acesso restrito: mantenha-o tão seguro quanto o
servidor.

**Restaurar dados** pede tal zip e verifica tudo antes de qualquer mudança: o formato,
cada checksum, que o backup não é de uma versão mais nova de BuggyWuggy (um backup de uma versão mais antiga é
atualizado pelas migrações normais), que um backup de demonstração vai para uma instalação de demonstração e um normal
para uma instalação normal, e que há espaço em disco suficiente. A página então diz o que o
backup contém e o que acontece com a autenticação de dois fatores e webhooks:

- **As mesmas chaves** (sempre quando você restaura no servidor que fez o backup): todos
  mantêm sua autenticação de dois fatores, os webhooks mantêm seus segredos, e o servidor de IA mantém sua chave de API.
  Todos são como estavam no momento do backup.
- **Outras chaves** (outro servidor): a autenticação de dois fatores é redefinida (os usuários a configuram novamente na próxima
  login), os webhooks são desativados sem um segredo, e a chave de API do servidor de IA é
  removida (insira-a novamente sob **Administração → Servidor de IA**; backups de BuggyWuggy 3.2.3 e
  versões mais antigas não registram essa chave, e então a chave de API é mantida). Para evitar isso, dê ao novo
  servidor as chaves do antigo antes de restaurar, com BuggyWuggy parado: copie o diretório `secrets`
  ou use `secrets export` (veja [Chaves para segredos](#keys-for-secrets)).

Após uma restauração, BuggyWuggy continua verificando suas próprias chaves no início, não as do backup.

Para confirmar, digite `RESTORE` e sua senha (e o código do seu segundo fator, se tiver
um; administradores que se logam com sinal único só precisam ter se logado no máximo 15 minutos
antes). Durante a restauração, cada página mostra seu progresso e a API responde 503; trabalhos em segundo plano
pausam. BuggyWuggy carrega o backup em um esquema separado `bw_restore` primeiro, atualiza-o lá,
armazena os anexos do backup ao lado dos atuais (ignorando aqueles que já possui), e
depois substitui todos os dados em uma transação. Apenas depois disso ele deleta os anexos que
só o dado substituído tinha. Se algo falhar, os dados e os anexos ficam como estavam. E-mails,
notificações e chamadas de webhook que ainda estavam pendentes no backup não são enviadas. Depois disso
todo mundo é deslogado, e loga com as contas do backup.

**Verificar anexos existentes com SHA-256.** Um anexo que já está armazenado com o
tamanho do arquivo do backup conta como esse arquivo: seu nome é uma chave aleatória que nunca é usada
para outros conteúdos. Um arquivo que foi danificado sem mudar seu tamanho (um disco falhando, um
bloco meio sobrescrito) permaneceria danificado. Marque *Verificar anexos existentes com SHA-256*
para ler cada um desses arquivos, compará-lo com o checksum no backup e substituir um danificado
com a cópia do backup. A restauração então leva mais tempo: todos os anexos são lidos uma vez, do
bucket com [S3](#attachment-storage). A última restauração na página diz quantos arquivos foram
substituídos.

**Onde o upload aguarda.** O zip carregado é mantido em `<data directory>/restore/` até que a
restauração comece ou você escolha outro arquivo. Com [anexos em S3](#attachment-storage) ele também é
armazenado no bucket, sob `restore/` (`BUGGYWUGGY_S3_RESTORE_PREFIX`), com uma cópia de trabalho no diretório temporário: em uma plataforma sem um disco persistente nenhum volume é necessário
para ele. Um novo upload remove o anterior.

Requisitos:

- o usuário do banco de dados pode criar um esquema no banco de dados (ele é o proprietário, como em
  [Preparando o banco de dados](#preparing-the-database)); a verificação diz isso quando não pode;
- espaço livre no disco para o zip carregado (no diretório de dados, ou com S3 no diretório temporário)
  e, quando os anexos são armazenados no diretório de dados, para os anexos do backup, que são armazenados ao lado dos atuais;
- um proxy reverso que permite o upload do zip: os modelos em
  [docs/reverse-proxy](../../reverse-proxy/) permitem qualquer tamanho e uma hora para `/api/v1/admin/restore`
  apenas. Atualize sua própria configuração do proxy da mesma forma.

Apenas administradores (*Administrar o BuggyWuggy*) podem fazer ou restaurar um backup. A última restauração é
mostrada na página e gravada no log do servidor.

## Atualização {#upgrading}

1. Faça um backup (veja acima).
2. Construa ou baixe a nova `buggywuggy.jar`.
3. Pare o BuggyWuggy, substitua o jar e inicie-o novamente.

Uma nova versão pode ter novas configurações. Seu arquivo de configuração nunca é alterado; para ver todas as configurações da nova versão, imprima o modelo com
`java -jar buggywuggy.jar config-template` e compare.

As alterações no banco de dados são aplicadas automaticamente no início e são registradas na tabela
`flyway_schema_history`. Não desfaça a atualização para um jar mais antigo após uma atualização ter alterado o
banco de dados; em vez disso, restaure o backup.

### Do 1.x para 2.0 {#from-1x-to-20}

O lançamento 2.0 adiciona rastreamento de tempo, grupos de atribuídos, ocorrências com acesso restrito, testes e processos (veja as
[notas de lançamento](../../release-notes-2.0.md)). O upgrade é o mesmo que qualquer outro: faça um backup,
substitua o jar, inicie-o. Um banco de dados 1.x primeiro recebe as migrações da sua própria versão 1.x, e
depois as de 2.0 (V100 a V109), que:

- dão à função *Administradores* as novas permissões de projeto *Gestor orçamental*, *Visualizar ocorrências restritas*, *Criador de testes* e *Criador de processos*, em cada esquema de permissão;
- adicionam as funções vazias *Gestores orçamentais*, *Testadores*, *Auditores* e *Donos de processos* com suas permissões em cada esquema (uma função com um nome assim que já existe é mantida); no esquema de permissão padrão *Gestores orçamentais*, *Testadores* e *Donos de processos* também podem ser atribuídos ocorrências e transições, então eles podem executar os passos de processo atribuídos à sua função;
- adicionam os tipos de ocorrência *Teste* e *Processo* após *Funcionalidade*;
- marcam as resoluções *Corrigido* e *Concluído* como *conta como concluído* (veja **Administração → Resoluções**);
- deixam cada ocorrência existente como estava: não restrita, em nenhuma fila de grupo, sem tempo.

Nada mais é necessário: não há novas configurações necessárias, e a interface web e os modelos de e-mail de 2.0 vêm com o jar. Modelos de e-mail que você alterou são mantidos; os três novos para processos começam com o texto do jar. Volte para 1.x apenas restaurando o backup.

### Implantação automática em um servidor de teste {#automatic-deployment-to-a-test-server}

O fluxo de CI (`.forgejo/workflows/ci.yml`) pode instalar cada build bem-sucedido de `main` em
um servidor de teste: após o trabalho `build`, o trabalho `deploy-test` copia o jar via SSH e executa
[`deploy/buggywuggy-deploy`](../../../deploy/buggywuggy-deploy) no servidor com sudo. Esse script:

1. faz um backup do banco de dados com `pg_dump` em `/var/backups/buggywuggy/` (apenas legível
   para root; os últimos 10 são mantidos). Se o backup falhar, ele para: nada é instalado e a
   versão em execução continua rodando;
2. instala o jar como `/opt/buggywuggy/buggywuggy.jar`, mantendo o antigo como
   `buggywuggy.jar.previous`;
3. reinicia o serviço e espera até três minutos até `/actuator/health` relatar `UP`.
   Se não fizer isso, ele coloca o jar anterior de volta, reinicia novamente, nomeia o backup da etapa 1
   e o trabalho falha.

Os dados no servidor de teste são mantidos: uma nova versão apenas aplica suas migrações de banco de dados, como
com qualquer [atualização](#upgrading). Essas migrações não são desfeitas quando o jar anterior é colocado
de volta. Se a versão anterior não iniciar mais após uma implantação falhada, restaure o
backup que o log do trabalho nomeia (veja [Banco de dados](#database), com o dump de
`/var/backups/buggywuggy/`).

**O servidor de teste.** Instale o BuggyWuggy conforme descrito acima (Java 25, PostgreSQL,
[serviço systemd](#running-as-a-service-systemd), opcionalmente um
[proxy reverso](#https-with-a-reverse-proxy)), `curl` e `pg_dump` (pacote
`postgresql-client`, pelo menos a versão do servidor de banco de dados; vem com o
pacote `postgresql`). Em seguida, crie um usuário para as implantações que só possa executar o script de implantação como root:

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

O script lê a porta e as configurações do banco de dados (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) de `/etc/buggywuggy/buggywuggy.env`; ele lê
esse arquivo, mas não o executa. O serviço, caminhos e o número de backups a serem mantidos estão no
topo do script.

**Uma chave SSH para o fluxo de trabalho.** Crie um par de chaves sem senha, apenas para isso, e permita
que ele seja usado pelo usuário `deploy` no servidor de teste:

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** Nas configurações do repositório, sob *Actions*:

| Tipo | Nome | Valor |
|---|---|---|
| Variável | `DEPLOY_HOST` | O nome do host do servidor de teste. Sem ele, o trabalho `deploy-test` é ignorado. |
| Variável | `DEPLOY_USER` | Opcional; padrão `deploy`. |
| Segredo | `DEPLOY_SSH_KEY` | O conteúdo de `deploy_key` (a chave privada). |
| Segredo | `DEPLOY_KNOWN_HOSTS` | O conteúdo de `known_hosts`: o trabalho só se conecta a um servidor com essa chave de host. |

Em seguida, exclua o local `deploy_key`. O executor do Forgejo deve ser capaz de acessar o servidor de teste
na porta 22. O trabalho é executado apenas em pushes para `main`; solicitações de pull e outras branches são construídas e testadas, mas não implantadas.

## Monitoramento {#monitoring}

| URL | Propósito |
|---|---|
| `/actuator/health` | Retorna `{"status":"UP"}` quando a aplicação e seu banco de dados estão saudáveis. Use-o para balanceadores de carga e monitoramento. |
| `/actuator/health/liveness` | `UP` enquanto a aplicação em si está em execução, também quando o banco de dados estiver offline: para uma verificação de vitalidade, de forma que uma interrupção no banco de dados não reinicie a aplicação. |
| `/actuator/health/readiness` | `UP` quando a aplicação foi iniciada e seu banco de dados responde: para uma verificação de prontidão. |
| `/actuator/info` | Informações básicas da aplicação. |
| `/api/docs` | Documentação interativa da API. |
| `/api/openapi` | A descrição OpenAPI da API REST, para geração de clientes de API. |

A aplicação grava logs na saída padrão. Com o systemd, visualize-os com `journalctl -u buggywuggy`.

## Solução de Problemas {#troubleshooting}

**O aplicativo não inicia: "Connection refused" ou "password authentication failed".**
Verifique `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` e `BUGGYWUGGY_DB_PASSWORD`, e verifique que
PostgreSQL aceita conexões deste host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Ative a extensão uma vez como superusuário (veja [Preparing the database](#preparing-the-database))
e inicie novamente.

**"BuggyWuggy did not start: a key for secrets in the database is missing or wrong".**
Uma chave que criptografou segredos no banco de dados foi perdida, ou outra chave foi fornecida (por exemplo
após uma mudança para novo hardware ou para Kubernetes, ou um diretório de dados perdido). Forneça a chave original
de volta; a mensagem nomeia a variável e o arquivo que procurou. Não deixe BuggyWuggy criar uma
nova: veja [Keys for secrets](#keys-for-secrets), também para o que fazer quando a chave realmente
for perdida.

**"There is no key … BUGGYWUGGY_SECRETS_GENERATE is false".**
Uma nova instalação sem chaves: gere-as com `java -jar buggywuggy.jar secrets generate`
e forneça-as conforme descrito em [Keys for secrets](#keys-for-secrets).

**No Kubernetes: "Invalid value '${BUGGYWUGGY_PORT:8080}' for configuration property 'server.port'".**
Kubernetes fornece a cada pod variáveis para cada Service em seu namespace; para um Service nomeado
`buggywuggy` uma delas é `BUGGYWUGGY_PORT=tcp://…`, que BuggyWuggy lê como sua porta. Defina
`enableServiceLinks: false` na especificação do pod, conforme os [exemplos](#running-on-kubernetes) fazem.

**Nenhuma e-mail chega.**
Abra **Administração → E-mail**. Se ele diz que o envio de e-mails não está configurado, defina
`buggywuggy.mail.host` e reinicie. Caso contrário, use **Enviar e-mail de teste**: uma mensagem de erro do
servidor de e-mail é mostrada imediatamente. E-mails que falharam repetidamente são listados com seu erro e
podem ser enviados novamente. Também verifique que os usuários têm um endereço de e-mail, não desativaram notificações
em seu perfil e lembre-se de que os e-mails são combinados e enviados após um minuto de silêncio.

**O log diz "a template could not be written".**
BuggyWuggy não encontrou um arquivo de configuração e pode não criar um no local mencionado na mensagem.
Isso é inofensivo: ele inicia com os valores padrão embutidos e as variáveis de ambiente. Crie o arquivo você mesmo com `java -jar buggywuggy.jar config-template`, veja
[Arquivo de configuração](#configuration-file).

**Minhas alterações no arquivo de configuração não têm efeito.**
Verifique em **Administração → E-mail** qual arquivo de configuração é usado, que você removeu o `#`
na frente da configuração *e* na frente das chaves acima dela, que a indentação permaneceu inalterada,
e que reiniciou BuggyWuggy. Também verifique se a configuração não está definida como uma variável de ambiente também (para systemd em `/etc/buggywuggy/buggywuggy.env`).

**Uma importação falha com "The server refused the access token" ou "may not read".**
O token está errado, expirado ou falta acesso de leitura aos repositórios ou ocorrências. Crie um novo em
Forgejo sob *Configurações → Aplicações*, em GitHub sob *Configurações → Configurações do desenvolvedor*, ou em
GitLab sob *Preferências → Tokens de acesso* (escopo `read_api`). Para Jira Cloud, insira o
endereço de e-mail da conta que possui o token de API; para um token de acesso pessoal do Jira, deixe o nome de usuário vazio. Redmine ignora chaves de API, e nomes de usuários e senhas, até que um administrador ative
*Enable REST web service* (*Administração → Configurações → API*). Trac responde "No XML-RPC
interface" quando o plugin TracXMLRPC está faltando ou desativado, e "may not read" quando o
usuário não tem a permissão XML_RPC. Para um
repositório privado o
usuário do token deve ser capaz de ver o repositório; para uma organização do GitHub que exige isso, o
token também deve ser aprovado (ou autorizado com SSO) pela organização.

**Uma importação parece estar parada.**
Veja a linha de status: provavelmente está esperando o limite de taxa da fonte, e diz até
quando. Importações do GitHub esperam no máximo uma hora por vez. O log na página da importação, ou
`journalctl -u buggywuggy`, mostra o que ela fez por último.

**Anexos de uma importação do GitHub não foram copiados.**
GitHub só fornece os arquivos de repositórios privados para um navegador conectado. Os textos mantêm
os links para os originais; o log lista cada arquivo que não foi copiado.

**Uma importação está "Interrupted".**
BuggyWuggy foi interrompido enquanto a importação estava em execução. Use **Run again**: o que já foi importado é
ignorado.

**Perdi o token de configuração.**
Reinicie BuggyWuggy. Enquanto nenhum administrador foi criado, um novo token é escrito no
log a cada início. Alternativamente, defina `BUGGYWUGGY_SETUP_TOKEN`.

**O login funciona, mas toda alteração falha com "403 Forbidden".**
O navegador deve enviar de volta o cookie `XSRF-TOKEN` como um cabeçalho. Isso falha quando um proxy remove
cookies ou cabeçalhos, ou quando BuggyWuggy é acessado por diferentes nomes de host. Certifique-se
que os usuários sempre usem um URL, e que o proxy passe cookies inalterados.

**Os usuários são desconectados imediatamente após HTTPS, ou não podem se logar por HTTP simples.**
`BUGGYWUGGY_SECURE_COOKIES=true` só funciona por meio de HTTPS. Use `false` para instalações de teste
por HTTP simples.
