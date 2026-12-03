<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Один знак (OpenID Connect) {#single-sign-on-openid-connect}

Технічна документація для адміністраторів, які підключають BuggyWuggy до провайдера ідентиті
(IdP), такого як Keycloak, Microsoft Entra ID або Authentik. Один знак є необов'язковим: без
провайдерів у налаштуваннях, BuggyWuggy має лише власний вхід за паролем.

## Зміст {#contents}

1. [Як це працює](#how-it-works)
2. [Рішення](#decisions)
3. [Налаштування](#settings)
4. [Облікові записи: зв’язок, створення, заповнювачі](#accounts-linking-creating-placeholders)
5. [Синхронізація груп](#group-synchronisation)
6. [Увійдіть за допомогою пароля та надання доступу в надзвичайних ситуаціях](#password-login-and-emergency-access)
7. [Вихід](#logging-out)
8. [Приклади за кожним провайдером ідентиті](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Обернений проксі та сертифікати](#reverse-proxy-and-certificates)
10. [Адміністрування](#administration)
11. [Розв’язання проблем](#troubleshooting)
12. [Тестування](#testing)

## Як це працює {#how-it-works}

BuggyWuggy є *надійним учасником* OpenID Connect, який використовує **потік коду авторизації з PKCE** (S256), як конфіденційний клієнт (з таємним ключем клієнта) або публічний клієнт (без нього).

1. Сторінка входу показує кнопку **Увійти через *назву*** для кожного постачальника. Вона посилається на
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy відправляє браузер до IdP з `state`, `nonce` і викликом PKCE.
3. Після входу на IdP, браузер повертається на
   `<BuggyWuggy>/login/oauth2/code/<id>`. BuggyWuggy обмінює код на токени через прямий з'єднання з IdP, перевіряє токен ID (підпис від JWKS IdP, видавця, аудиторію, термін дії, nonce) і читає кінцеву точку userinfo.
4. Заява `sub` IdP шукається в таблиці `user_identity`. Якщо вона ще не відома,
   BuggyWuggy з'єднує існуючий акаунт, створює новий або відмовляється: дивіться
   [Акаунти](#accounts-linking-creating-placeholders).
5. Користувач отримує звичайну сесію BuggyWuggy (Spring Session у базі даних), з дозволами свого акаунта BuggyWuggy, і потрапляє на `next`.

Факти, які варто знати:

- **Виявлення.** Конфігурується лише `issuer-uri`; кінцеві точки отримуються з
  `<issuer-uri>/.well-known/openid-configuration`. Виявлення відбувається при першому вході, а не при
  запуску: BuggyWuggy також запускається, коли IdP недоступний. Коли IdP недоступний,
  сторінка входу про це повідомляє, і виявлення спробується знову через хвилину, як раноше.
- **Токени не зберігаються.** Доступні та оновлювальні токени видаляються після входу. Лише
  токен ID залишається в сесії користувача, як `id_token_hint` для виходу з IdP.
  BuggyWuggy не викликає API IdP від імені користувачів.
- **Сесія належить BuggyWuggy.** Її тривалість визначається часом виходу сесії BuggyWuggy, а не
  тривалістю токенів IdP. Користувач, який вимкнений на IdP, зберігає відкриту сесію BuggyWuggy, доки вона не закінчиться або він не вийде; деактивуйте акаунт в BuggyWuggy, щоб закінчити його одразу (дивіться [Адміністрування](#administration)).
- **Кілька постачальників** можуть бути налаштовані одночасно, кожен зі своїми налаштуваннями.
- **URL-адреса зворотнього виклику** - `<scheme>://<host>/login/oauth2/code/<id>`, взята з запиту.
  За зворотним проксі, дивіться [Зворотній проксі](#reverse-proxy-and-certificates).

## Рішення {#decisions}

| Тема | Рішення |
|---|---|
| Протокол | Тільки OpenID Connect. SAML і LDAP не підтримуються; більшість IdP, які використовують SAML, також підтримують OIDC. |
| Облікові записи при першому вході | За кожним постачальником: `create-users` (за замовчуванням **false**: адміністратор створює обліковий запис спочатку, для середовищ з високим рівнем безпеки). |
| Існуючі облікові записи | Пов'язуються при першому вході за допомогою підтвердженої електронної пошти (за замовчуванням), за ім'ям користувача або взагалі не пов'язуються. |
| Замісники з імпортів | Ставають обліковим записом користувача при пов'язуванні, тому імпортовані завдання і коментарі належать їм. |
| Групи | Опціонально: належність до відображених груп BuggyWuggy відповідає IdP. |
| Вхід за допомогою пароля | `all`, `system-admins` або `none`. |
| Двофакторний вхід | Вхід через одноразовий знак не запитує власного другого фактора BuggyWuggy; обов'язково встановіть MFA на IdP. |
| Вихід | Також на IdP (вихід, ініційований RP), коли IdP підтримує це. |
| Токени | Ніколи не зберігаються в базі даних. |

## Налаштування {#settings}

Однофакторний увійдіть у систему налаштовується в файлі конфігурації (див.
[Файл конфігурації](installation.md#configuration-file)), під `buggywuggy.security.sso`.
Списки та мапи не можуть бути добре задані як змінні середовища, тому використовуйте файл для постачальників;
секрет клієнта все ще може приходити з середовища (див. нижче).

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

| Налаштування | За замовчуванням | Значення |
|---|---|---|
| `password-login` | `all` | Хто може увійти за допомогою пароля BuggyWuggy: усі, лише адміністратори системи, або ніхто. Змінна середовища `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Див. [Увійдіть за допомогою пароля](#password-login-and-emergency-access). |
| `providers.<id>` | — | Одне запис за кожним IdP. Id є частиною URL-адрес (`/oauth2/authorization/<id>`, URL-адреса зворотного виклику) і зберігається разом із кожним пов'язаним ідентифікатором: не змінюйте його пізніше, інакше кожен користувач буде пов'язаний заново. |
| `display-name` | ідентифікатор | Назва на кнопці входу та в адміністрації. |
| `issuer-uri` | — (обов'язково) | Випускач точно так, як IdP пише його в своєму документі відкриття, включаючи кінцевий `/`, якщо він є. |
| `client-id` | — (обов'язково) | Ідентифікатор клієнта (додатка), зареєстрований у IdP. |
| `client-secret` | порожній | Секрет клієнта. Порожній: публічний клієнт, аутентифікований лише PKCE. |
| `scopes` | `openid, profile, email` | Мусить містити `openid`. Додайте область, яка дає претензію на групи, якщо IdP потребує її (наприклад, `groups`). |
| `username-claim` | `preferred_username` | Претензія з ім'ям користувача для нових облікових записів та для `link-users-by: username`. Мусить відповідати правилам імені користувача BuggyWuggy: 2–100 літер, цифри та `. _ @ + -`. |
| `create-users` | `false` | `true`: хтось, кого IdP знає, але BuggyWuggy не отримує обліковий запис при першому вході, у групі `users`. `false`: вони відмовляються, поки адміністратор не створить обліковий запис. |
| `link-users-by` | `email` | Як перший вхід знаходить існуючий обліковий запис: `email` (тільки якщо IdP каже, що адреса перевірена, `email_verified`), `username` (`username-claim`), або `none`. |
| `groups-claim` | порожній | Претензія з групами користувача у IdP (список імен, або одне ім'я). Порожній: групи не синхронізуються. |
| `group-mapping` | порожній | Список `idp-group` → `group` (група BuggyWuggy). Потрібно `groups-claim`. |
| `logout-at-provider` | `true` | Вихід з BuggyWuggy також завершує сесію у IdP. |

Секрет клієнта як змінна середовища, наприклад, у `/etc/buggywuggy/buggywuggy.env`
(великі літери, `.` і `-` стають `_`):

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

BuggyWuggy відмовляється запускатися, коли постачальник не має `issuer-uri` або `client-id`, коли
області не мають `openid`, коли `group-mapping` встановлено без `groups-claim`, і коли
`password-login` не є `all`, коли жоден постачальник не налаштовано (ніхто не може увійти).

### Що зареєструвати на IdP {#what-to-register-at-the-idp}

| Пункт | Значення |
|---|---|
| Тип клієнта | OpenID Connect, confidential (з секретом) — або public з PKCE |
| Grant / flow | Authorization code (стандартний потік). Немає неявного потоку, немає grant пароля. |
| Redirect URI (повернення) | `https://bugs.example.org/login/oauth2/code/<id>` |
| Post-logout redirect URI | `https://bugs.example.org/login` |
| PKCE | S256 (може бути обов'язковим) |
| Scopes | `openid profile email` (+ scope груп, якщо є) |

## Облікові записи: поєднання, створення, заповнювачі {#accounts-linking-creating-placeholders}

Під час кожного входу IdP's `sub` (предмет) ідентифікує користувача: він стабільний на IdP, на відміну
від імені користувача або адреси електронної пошти. Відомий `(provider, sub)` завжди призводить до однакової облікової запису, навіть
якщо ім'я або адреса користувача змінюється на IdP.

Під час **першого** входу через постачальника (невідомий `sub`):

1. **Приєднайте** існуючу облікову запис, як говорить `link-users-by`:
   - `email` — обліковий запис з такою самою адресою електронної пошти (незалежно від регістру). Лише коли
     IdP встановлює `email_verified: true`; інакше входження відхиляється з повідомленням *"Ваша адреса електронної
     пошти не підтверджена на провайдері ідентифікації"*, бо інакше хто завгодно міг би
     претендувати на обліковий запис, ввівши його адресу на IdP, який не перевіряє адреси.
   - `username` — обліковий запис, ім'я користувача якого дорівнює `username-claim`. Використовуйте це
     лише тоді, коли імена користувачів на IdP надаються адміністраторами (без самореєстрації),
     бо це передає обліковий запис BuggyWuggy тій людині, хто має таке ім'я на IdP.
   - `none` — без поєднання; з `create-users: true` створюється нова обліковий запис, інакше
     входження відхиляється.
2. Інакше, з `create-users: true`, **створіть** обліковий запис: ім'я користувача з
   `username-claim`, відображуване ім'я з `name`, адреса електронної пошти з `email`, учасник групи `users`, без пароля. Відхиляється, коли ім'я користувача або адреса електронної пошти вже використовується
   іншою обліковою записом (поєднайте її, або запитайте адміністратора).
3. Інакше **відхиляється**: *"У вас ще немає облікового запису BuggyWuggy. Зверніться до адміністратора, щоб
   створити його."*

Обліковий запис може бути пов'язаний з однією ідентичністю на постачальника. Неактивна обліковий запис не може увійти,
також не через один увійдіть.

**Облікові записи тільки для SSO.** Коли постачальник налаштований, адміністратор може створити користувача
з **Тільки один увійдіть (без пароля)** (Адміністрація → Користувачі → Створити користувача). Такий
користувач може увійти лише через IdP; його профіль не має розділу пароля, а список користувачів показує їх з відзнакою *Тільки один увійдіть*. Адміністратор все ще може надати їм пароль
з **Встановити пароль**.

**Заповнювачі з імпортів.** Імпортери створюють *заповнювачі* облікових записів для авторів, які не мають
облікового запису BuggyWuggy (неактивні, без пароля, без адреси електронної пошти). Коли перший входження поєднує заповнювача, він стає нормальним активним обліковим записом: завдання, коментарі та історія, які були імпортовані під цим ім'ям, тепер належать користувачу. Оскільки заповнювачі не мають **адреси електронної
пошти**, їх знаходять за `link-users-by: username` — ім'я користувача заповнювача є ім'ям автора в старому трекері, тому це працює лише тоді, коли це відповідає імені користувача на IdP. Інакше адміністратор може надати заповнювачу електронну адресу користувача спочатку,
щоб `link-users-by: email` знайшов її.

**Високобезпечна налаштування.** Зберігайте `create-users: false` (за замовчуванням) і `link-users-by:
email` або `username`: лише облікові записи, створені адміністратором, можуть увійти. Зробіть їх SSO-only
і встановіть `password-login: system-admins` або `none`.

## Синхронізація груп {#group-synchronisation}

З `groups-claim` і `group-mapping`, членство кожної **відображеної** групи BuggyWuggy
відслідковується IdP при кожному вході: користувач у `idp-group` додається до `group`, користувач, якого там немає,
видаляється. Групи, які не з'являються у відображенні, залишаються без змін, тому що їх все ще можна
керувати вручну в BuggyWuggy. Кілька груп IdP можуть відображатися на ту саму групу BuggyWuggy; тоді
членство в будь-якій з них достатньо.

- Групи BuggyWuggy повинні існувати (Адміністрація → Групи). Відображення на відсутню групу
  пропускається з попередженням у журналі.
- Зміни на стороні IdP набувають чинності при наступному вході, а не під час відкритої сесії.
- Відображення на `administrators` передає управління BuggyWuggy тим, хто керує цією
  групою на стороні IdP. Прапорець *Системний адміністратор* ніколи не встановлюється через один знак входу.
- Деякі IdP відправляють ідентифікатори груп або повні шляхи замість імен (див. приклади); введіть їх у
  `idp-group` точно так, як вони з'являються у токені.

## Вхід за допомогою пароля та аварійний доступ {#password-login-and-emergency-access}

| `password-login` | Сторінка входу | Вхід за допомогою пароля |
|---|---|---|
| `all` | Кнопки IdP, і форма пароля нижче них | всі, хто має пароль |
| `system-admins` | Кнопки IdP; форма пароля за посиланням *Вхід адміністратора за допомогою пароля* | тільки адміністратори системи |
| `none` | Тільки кнопки IdP | нікому (`POST /api/v1/auth/login` відповідає 403) |

З `system-admins`, користувач, який не є адміністратором системи, отримує таку саму відповідь, як і при
неправильному паролі, тому форма входу не розповідає, які паролі правильні.

**Аварійний доступ.** З `system-admins`, адміністратор системи з паролем завжди
може увійти, навіть коли IdP не працює — рекомендується для виробництва. З `none`, відмова в роботі IdP блокує всіх; щоб увійти, встановіть `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (або
`system-admins`) у середовищі та перезавантажте BuggyWuggy.

**Двофакторний вхід.** Власний двофакторний вхід BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
застосовується тільки до вхідних даних за паролем. Вхід через один вхід вважається надійним, оскільки він приходить з IdP:
налаштуйте MFA там (у Keycloak: *Authentication → Required actions → Configure OTP*, або
умовний потік OTP; у Entra ID: Conditional Access).

## Вихід {#logging-out}

З `logout-at-provider: true` (за замовчуванням), **Вийти** у BuggyWuggy завершує
сесію BuggyWuggy і потім відправляє браузер до `end_session_endpoint` IdP з
`id_token_hint`, `client_id` і `post_logout_redirect_uri=<BuggyWuggy>/login`. IdP завершує
свою сесію (так що наступний **Увійти з …** запитує пароль знову) і повертається до
сторінки входу BuggyWuggy. Зареєструйте цей URL як дозволений URI перенаправлення після виходу на IdP;
інакше IdP показує свій власний "вийшов".

Коли у документі виявлення IdP немає `end_session_endpoint` (Google, GitLab,
Forgejo), або з `logout-at-provider: false`, завершується лише сесія BuggyWuggy; користувач залишається
увійшов на IdP. Вихід через зворотній канал (IdP завершує сесії BuggyWuggy) не підтримується.

Для REST API: `POST /api/v1/auth/logout` відповідає `204` після входу за паролем і `200`
з `{"redirectUrl": "..."}` після входу через один знак.

## Приклади за кожним провайдером ідентиті {#examples-per-identity-provider}

У всіх прикладах BuggyWuggy працює на `https://bugs.example.org`. Замініть імена хостів, ідентифікатори та
секрети.

### Keycloak {#keycloak}

У адміністративному консолі Keycloak (версія 26):

1. Виберіть або створіть реалм (тут `example`).
2. **Клієнти → Створити клієнта**: введіть *OpenID Connect*, ідентифікатор клієнта `buggywuggy`, ім'я
   `BuggyWuggy`. Далі: *Аутентифікація клієнта* **ввімкнено**, *Стандартний потік* ввімкнено, *Прямий доступ
   привілеїв* вимкнено. Далі:
   - *Дійсні URI перенаправлення*: `https://bugs.example.org/login/oauth2/code/keycloak`
   - *Дійсні URI перенаправлення після виходу*: `https://bugs.example.org/login`
   - *Веб-походження*: `+`
3. Вкладка **Підтвердження**: скопіюйте *Таємний код клієнта*.
4. Вкладка **Розширені → Розширені налаштування**: *Ключ довіри для коду обміну коду виклику методу*
   `S256` (необов'язково, зобов'язує PKCE).
5. Групи: **Області клієнта → buggywuggy-dedicated → Налаштувати новий маппер → Членство в групі**:
   назва `groups`, *Ім'я твердження токену* `groups`, *Повний шлях групи* **вимкнено**, *Додати
   до ID-токену*, *доступний токен* і *userinfo* ввімкнено.
6. Переконайтеся, що користувачі мають електронну адресу з *Електронна пошта перевірена* ввімкнено (або дозвольте Keycloak перевіряти
   адреси: *Налаштування реалму → Увійти → Перевірити електронну пошту*).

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

(`${KEYCLOAK_SECRET}` заповнюється зі змінної середовища такого імені.)

Той самий клієнт як **імпорт реалму** (частковий імпорт через *Налаштування реалму → Дія → Частковий
імпорт*, або `kc.sh import`), як використовується власними тестами BuggyWuggy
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

З *Повним шляхом групи* ввімкнено, твердження має `/parent/child` шляхи; записати `idp-group` таким самим способом.

### Microsoft Entra ID {#microsoft-entra-id}

У центрі адміністрування Entra: **Реєстрація додатків → Нова реєстрація**:

1. Ім'я `BuggyWuggy`, *Облікові записи в цьому організаційному каталозі тільки*, URI перенаправлення
   платформа **Web**: `https://bugs.example.org/login/oauth2/code/entra`.
2. **Аутентифікація → Web → URI перенаправлення**: додайте `https://bugs.example.org/login`;
   Entra ID повертається лише до URI перенаправлення після виходу, який зареєстровано як URI перенаправлення.
3. **Сертифікати та секрети → Новий клієнтський секрет**: скопіюйте *значення* (не id). Зверніть увагу на
   дату закінчення дії: входи в BuggyWuggy не вдаються, коли він закінчується.
4. **Налаштування токенів → Додати необов'язковий оголошення → ID**: `email`, `preferred_username`.
   Для груп: **Додати оголошення груп → Безпекові групи**, ID токену *ID групи*.
5. Скопіюйте *ID каталогу (тентанта)* і *ID додатка (клієнта)* з **Огляд**.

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

Примітки:

- Використовуйте ID тентанта в видаленні, а не `common` або `organizations`: видалення в токенах має дорівнювати `issuer-uri`.
- Entra ID **не** відправляє `email_verified`, тому `link-users-by: email` відмовляється з'єднувати
  існуючі облікові записи. Використовуйте `username` (ім'я користувача BuggyWuggy дорівнює UPN) або `none`, або
  дозвольте адміністраторам створювати облікові записи з відповідними іменами користувачів.
- Оголошення груп містить **об'єкт ID** груп, а не назви. Користувачі, які є в більше ніж 200 групах
  отримують ніякого оголошення груп взагалі (*перевищення груп*); призначте відповідні групи додатку (*Enterprise applications → BuggyWuggy → Properties → Assignment required*,
  і *Token configuration → Groups assigned to the application*) щоб залишитися нижче цього.

### Authentik {#authentik}

У Authentik: **Applications → Providers → Create → OAuth2/OpenID Provider**:

- *Тип клієнта* Конфіденційний; *URI перенаправлення*: `https://bugs.example.org/login/oauth2/code/authentik`
  (строгий); ключ підпису: стандартний сертифікат.
- *Розширені налаштування протоколу → Області*: `openid`, `email`, `profile` (стандартна
  `profile` мапінг областей включає претензію `groups` з назвами груп).
- Потім **Applications → Create** з slug `buggywuggy` і цим постачальником.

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

Випускач закінчується на `/`. Authentik відправляє `email_verified: false`, якщо не налаштовано
інакше: для `link-users-by: email`, створіть мапінг області, який повертає
`"email_verified": True` для адрес, які ви довіряєте, або використовуйте `username`.

### Google Workspace {#google-workspace}

У консолі Google Cloud організації: **APIs & Services → OAuth consent screen**
з *User type* **Internal** (тільки облікові записи організації Workspace), потім
**Credentials → Create credentials → OAuth client ID**, тип *Web application*, авторизований
URI перенаправлення `https://bugs.example.org/login/oauth2/code/google`.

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

Google не надає груп і не має точки виходу. **Важливо:** з *External* згодою
екран кожен Google-обліковий запис у світі може увійти; потім зберігайте `create-users: false`, щоб тільки
облікові записи, які створив адміністратор, отримали доступ.

### GitLab {#gitlab}

У GitLab: **Адміністрування → Програми → Нова програма** (або під групою: *Налаштування →
Програми*): URI перенаправлення `https://bugs.example.org/login/oauth2/code/gitlab`,
*Конфіденційно* увімкнено, обсяги `openid`, `profile`, `email`.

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

GitLab's `groups` твердження (з кінцевої точки userinfo) має повні шляхи груп. GitLab не має
кінцевої точки виходу для програм.

### Forgejo {#forgejo}

У Forgejo: **Адміністрування сайту → Інтеграції → Програми** (або *Налаштування → Програми* користувача або організації): назва `BuggyWuggy`, URI перенаправлення `https://bugs.example.org/login/oauth2/code/forgejo`, *Конфіденційний клієнт* увімкнено.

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

Випускач — `ROOT_URL` Forgejo, з кінцевим `/`. Зі скоупом `groups`, у твердженнях `groups` містяться назви організацій та записи `organisation:team`. Forgejo не має точки виходу.

## Обернений проксі та сертифікати {#reverse-proxy-and-certificates}

**Під оберненим проксі** BuggyWuggy має знати свій публічний схема та ім'я хоста, як для
URL-адреси зворотного зв'язку, яку він надсилає IdP, так і для того, яку він перевіряє, коли браузер повертається. Встановіть, як описано в [HTTPS з оберненим проксі](installation.md#https-with-a-reverse-proxy):

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Без `SERVER_FORWARD_HEADERS_STRATEGY=framework`, BuggyWuggy надсилає
`http://localhost:8080/login/oauth2/code/<id>` як зворотній зв'язок, який відкидає IdP (*неправильний
redirect_uri*).

**Сертифікат IdP** має бути довіреним Java. Сертифікат від публічного CA працює без змін.
Для внутрішнього CA додайте його до довірених сертифікатів і вкажіть Java на нього, наприклад, у
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

BuggyWuggy підключається до самого IdP (загальний, токен, userinfo та JWKS кінцеві точки): IdP має бути досяжним з сервера, а не лише з браузерів користувачів, і під тим самим
ім'ям хоста, що в `issuer-uri`.

**Годинник.** ID-токени перевіряються на термін дії; зберігайте годинники BuggyWuggy та IdP
синхронізовані (NTP).

## Адміністрування {#administration}

- **Адміністрування → Користувачі → *користувач*** має розділ **Один знак** з постачальниками, які
  пов'язані з користувачем, адресою електронної пошти, яку надав IdP, і першою та останньою датою входу. **Видалити зв’язок**
  видаляє зв’язок і виходить з усіх сесій; наступний вхід користувача з цим постачальником буде першим входом знову (пов’язаний, створений або відмовлений згідно налаштувань постачальника). Використовуйте його, коли обліковий запис був пов’язаний з неправильною людиною, або IdP був замінений.
- **Вимкнення** користувача завершує їхні сесії і заблокує входи через один знак також.
- Користувачі, які входять тільки через IdP, не мають пароля: значок *Тільки SSO*. *Встановити пароль*
  дає їм один (корисно для адміністратора системи з `password-login: system-admins`).
- Журнал (`journalctl -u buggywuggy`) показує кожен вхід SSO, зв’язок, створення облікового запису та зміну групи
  на рівні INFO, а також відмови або невдалих входів з їхньою причиною.

Таблиця бази даних є `user_identity` (див. [Доменна модель](../../domain-model.md)):

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Вирішення проблем {#troubleshooting}

На сторінці входу відображається повідомлення; журнал BuggyWuggy містить деталі.

| Повідомлення на сторінці входу | Причина та виправлення |
|---|---|
| *Постачальник ідентифікації наразі не може бути досягнутий* | Не вдалося виявити `<issuer-uri>/.well-known/openid-configuration` (неправильний URI, DNS, брандмауер, сертифікат). У журналі вказано виняток. BuggyWuggy спробує знову через хвилину. |
| *Цей постачальник single sign-on не налаштований* | Id у URL не вказаний у налаштуваннях (старий закладка, або id було перейменовано). |
| *У вас ще немає облікового запису BuggyWuggy* | `create-users: false` і не знайдено існуючого облікового запису `link-users-by`. Створіть обліковий запис (тільки SSO) з тим же електронним адресою або ім'ям користувача. |
| *Ваша електронна адреса не підтверджена у постачальнику ідентифікації* | Обліковий запис з цією адресою існує, але IdP відправляє `email_verified: false` або нічого (Entra ID). Підтвердіть адресу у IdP або використовуйте `link-users-by: username`. |
| *Ваш обліковий запис BuggyWuggy було деактивовано* | Активуйте обліковий запис у Адміністрація → Користувачі. |
| *Обліковий запис з вашим ім'ям користувача / електронною адресою вже існує* | `create-users: true` намагався створити обліковий запис, але ім'я або адреса вже зайнята іншим обліковим записом, який не був зв'язаний. Зв'яжіть за цим атрибутом, або змініть один із облікових записів. |
| *вже зв'язаний з іншою ідентичністю у цьому постачальнику* | Обліковий запис зв'язаний з іншою `sub` того самого постачальника (наприклад, обліковий запис IdP був створений заново). **Видалити зв’язок** у Адміністрація → Користувачі. |
| *Ваше ім'я користувача у постачальнику ідентифікації не може бути використано* | `username-claim` відсутній або не відповідає правилам імені користувача BuggyWuggy. Виберіть інший оголошення (наприклад, `email`). |
| *Постачальник ідентифікації не надав електронну адресу* | Додайте область `email`, і переконайтеся, що у користувача є адреса у IdP. |
| *Увійти у постачальника ідентифікації було скасовано* | Користувач скасував, або відмовився від дозволу. |
| *Увійти через single sign-on не вийшло* | Перегляньте журнал: наприклад, `invalid_redirect_uri` / *незбіг redirect_uri* (заголовки проксі, див. вище), `invalid_client` (неправильний секрет клієнта, або він закінчився), `invalid_id_token` (випускник відрізняється від `issuer-uri`, часто відсутній або додатковий кінцевий `/`; або годинники не синхронізовані). |

Інші симптоми:

- **IdP каже *Невірний redirect URI*** перед формою входу: URL-адреса, яку відправив BuggyWuggy, не зареєстрована. Подивіться на параметр `redirect_uri` у адресному рядку браузера;
  `http://` або неправильний хост означає, що відсутні налаштування проксі, описані вище.
- **Після виходу, IdP показує свій власний екран** замість повернення: зареєструйте
  `https://bugs.example.org/login` як URL-адресу перенаправлення після виходу.
- **Групи не синхронізовані:** декодуйте ID-токен або userinfo (рівень журналу
  `org.springframework.security=DEBUG`, тимчасово) і перевірте назву оголошення та точні
  значення групи; перевірте, чи існує група BuggyWuggy.

## Тестування {#testing}

Інтеграційні тести BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) логінуються
через реального провайдера OIDC:

- за замовчуванням **Keycloak** у контейнері (Testcontainers, образ
  `quay.io/keycloak/keycloak:26.8.1`) з реалмом
  `server/src/test/resources/sso/keycloak-realm.json`;
- з `BUGGYWUGGY_TEST_OIDC=mock` малий провайдер OIDC всередині тестового JVM (потік коду, PKCE,
  ID-токени RS256, userinfo, завершення сесії), як на CI-серверах.

Щоб вручну випробувати single sign-on з тим самим реалмом:

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

і налаштувати провайдера з `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. Користувачі `alice`, `bob`, `carol`
і `dave`, кожен з паролем `<name>-password`; `alice` у групі
`buggywuggy-admins`, і електронна адреса `carol` не підтверджена.
