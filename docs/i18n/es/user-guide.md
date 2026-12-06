<!-- source: user-guide.md 3df722c5cee389322e46abd3e2fc6c5418106c0c machine -->
# Guía del usuario de BuggyWuggy {#buggywuggy-user-guide}

BuggyWuggy es un sistema de seguimiento de incidencias: un lugar donde un equipo registra, discute y sigue el avance de errores,
tareas y otros trabajos. Si ha utilizado Jira, la mayoría de las funciones le resultarán familiares.

> BuggyWuggy está en fase temprana de desarrollo. Esta guía describe lo que funciona hoy en día. Las características que
> aún no están disponibles se listan al final.

## Contenido {#contents}

1. [Conceptos](#concepts)
2. [Iniciar sesión y cerrar sesión](#logging-in-and-out)
3. [Navegación](#finding-your-way-around)
4. [Proyectos](#projects)
5. [Crear una incidencia](#creating-an-issue)
6. [Página de la incidencia](#the-issue-page)
7. [Trabajar en una incidencia](#working-on-an-issue)
8. [Subtareas y épicas](#sub-tasks-and-epics)
9. [Comentarios](#comments)
10. [Seguimiento del tiempo](#time-tracking)
11. [Formato de texto con Markdown](#formatting-text-with-markdown)
12. [Adjuntos](#attachments)
13. [Vincular incidencias](#linking-issues)
14. [Seguir incidencias](#watching-issues)
15. [Incidencias restringidas](#restricted-issues)
16. [Pruebas](#tests)
17. [Procesos](#processes)
18. [Buscar incidencias](#searching-for-issues)
19. [La junta](#the-board)
20. [Filtros guardados](#saved-filters)
21. [Exportar e imprimir](#exporting-and-printing)
22. [Su perfil](#your-profile)
23. [Notificaciones por correo electrónico](#e-mail-notifications)
24. [Configuración del proyecto](#project-settings)
25. [Permisos: ¿por qué no puedo…?](#permissions-why-cant-i)
26. [Enviar comentarios a los desarrolladores](#sending-feedback-to-the-developers)
27. [No disponible aún](#not-available-yet)

## Conceptos {#concepts}

| Término | Significado |
|---|---|
| **Proyecto** | Una colección de incidencias, por ejemplo un producto o equipo. Cada proyecto tiene una **clave** corta, como `BUG`. |
| **Incidencia** | Una pieza de trabajo: un error, una tarea, una historia… Cada incidencia tiene una **clave** compuesta por la clave del proyecto y un número, por ejemplo `BUG-12`. |
| **Tipo de incidencia** | El tipo de incidencia: **Épica**, **Historia**, **Función** (una nueva capacidad o mejora), **Tarea**, **Error** o **Subtarea**. |
| **Situación** | Dónde está la incidencia en su vida: **Abierta**, **En progreso**, **Reabierta**, **Resuelta** o **Cerrada**. |
| **Resolución** | *Por qué* una incidencia está hecha: **Corregida**, **No se corregirá**, **Duplicada**, **No se puede reproducir** o **Hecha**. Una incidencia sin resolución está *no resuelta*. |
| **Prioridad** | Cuán importante es la incidencia: **Máxima**, **Alta**, **Media** (la predeterminada), **Baja**, **Mínima**. |
| **Persona asignada** | La persona que trabaja en la incidencia. |
| **Persona que informa** | La persona que informó de la incidencia (normalmente quien la creó). |
| **Seguidor** | Alguien que sigue una incidencia. |
| **Función del proyecto** | Una función como *Desarrolladores* o *Administradores de presupuestos*. Las funciones son las mismas en cada proyecto, pero quién tiene una función se establece por proyecto. |
| **Plan de permisos** | Dice por permiso cuáles roles (o grupos, usuarios…) lo tienen. Un plan pertenece a un **proyecto**, no a una persona: cada proyecto usa un plan, y varios proyectos pueden compartirlo. |
| **Etiquetas, componentes, versiones** | Formas opcionales para agrupar incidencias. Las etiquetas son palabras libres; los componentes (partes del producto) y las versiones se definen por proyecto por sus administradores. |

## Inicio de sesión y cierre de sesión {#logging-in-and-out}

Abra BuggyWuggy en su navegador e inicie sesión con el nombre de usuario y contraseña que le proporcionó su administrador.
Si intenta abrir una página sin estar conectado, se le redirigirá a esa página inmediatamente después de iniciar sesión.

Para cerrar sesión, haga clic en su nombre en la esquina superior derecha y elija **Cerrar sesión**. Una sesión de inicio de sesión permanece válida durante un número de horas de inactividad (8 por defecto); después de eso, se le pedirá que inicie sesión nuevamente.

Después de varios intentos fallidos de inicio de sesión, el inicio de sesión se bloquea durante un tiempo. Espere 15 minutos o pídale a su administrador que restablezca su contraseña.

### Autenticación de dos factores {#two-factor-login}

Su administrador puede hacer que BuggyWuggy solicite un segundo factor: después de su contraseña, un código de 6 dígitos de una aplicación autenticadora en su teléfono, como Aegis, FreeOTP, Google Authenticator o Microsoft Authenticator.

La primera vez, BuggyWuggy muestra un asistente:

1. **Escáneos**: escanee el código QR con la aplicación. Si no puede, escriba la clave que está debajo en la aplicación.
2. **Verificar**: ingrese el código que la aplicación muestra ahora para BuggyWuggy.
3. **Códigos de recuperación**: guarde los 10 códigos de recuperación (**Copiado** o **Descargar**) en un lugar seguro, no en su teléfono. Cada uno le permite iniciar sesión una vez cuando no tenga su teléfono. Se muestran solo una vez.

Después de eso, cada inicio de sesión solicita el código actual de la aplicación. En su lugar, puede ingresar un código de recuperación; BuggyWuggy le informa cuántos le quedan. Perdió su teléfono o agotó sus códigos de recuperación? Pregúntele a su administrador para restablecer su autenticación de dos factores: luego, al iniciar sesión nuevamente, volverá a pasar por el asistente.

## Encontrar su camino {#finding-your-way-around}

La barra en la parte superior de cada página contiene:

- **BuggyWuggy** (el logotipo): volver a la página principal.
- **Proyectos**: todos los proyectos que puede ver.
- **Incidencias**: la página de búsqueda, abierta con las incidencias asignadas a usted que aún no están resueltas.
- **La caja de búsqueda**: escriba una clave de incidencia como `BUG-12` y presione Enter para abrir esa incidencia
  de inmediato. Escriba cualquier otra cosa para buscarla.
- **Administración**: solo para administradores de BuggyWuggy; consulte la
  [Guía de instalación](installation.md#administration).
- **Ayuda**: esta guía del usuario, la guía del administrador (para administradores), la licencia de
  BuggyWuggy (GNU AGPL) y **Sobre BuggyWuggy**: la versión, dónde obtener el código fuente,
  y si esta instalación admite el proyecto, y
  [**Enviar comentarios**](#sending-feedback-to-the-developers) y
  [**Soporte y formación**](#support-and-training). Cada uno se abre en una nueva pestaña. El
  campo de búsqueda en la parte superior (presione **/** para ir a él) enumera las secciones que
  contienen todas las palabras que escribe y marca cada ocurrencia en el texto; **Enter**
  y **Shift+Enter** van al siguiente y anterior.
- **Su nombre**: el menú con **Perfil** y **Cerrar sesión**.

Cada incidencia y cada búsqueda tiene su propia dirección (URL). Puede marcarla como favorita o enviarla a
un compañero.

## Proyectos {#projects}

**Proyectos** muestra los proyectos a los que tiene acceso. Use el campo de búsqueda para encontrar un proyecto por
nombre o clave, y haga clic en un proyecto para abrirla. **Junta**, a la derecha de cada proyecto, abre su
[Junta](#the-board).

Una página de proyecto muestra el nombre, clave, responsable y descripción del proyecto, y sus incidencias con las
más recientemente actualizadas primero. Desde aquí puede:

- **Crear incidencia**: crear una nueva incidencia en este proyecto.
- **Junta**: abrir la [Junta](#the-board) del proyecto.
- **Buscar incidencias**: abrir la página de búsqueda para este proyecto, mostrando sus incidencias no resueltas.
- **Ajustes de los proyectos**: solo para administradores de proyectos; consulte [Ajustes de los proyectos](#project-settings).

### Crear un proyecto {#creating-a-project}

Si se le permite crear proyectos (por defecto solo los administradores), la página **Proyectos**
tiene un botón **Crear proyecto**. Ingrese:

- **Nombre**: por ejemplo *Portal del cliente*.
- **Clave**: 2–10 caracteres; una letra primero, luego letras, dígitos o `_`. BuggyWuggy sugiere una
  clave a partir del nombre (*Portal del cliente* → `CP`), que puede cambiar. La clave se convierte en parte
  de cada clave de incidencia, así que manténgala corta.
- **Descripción** (opcional).

Usted se convierte en el responsable del proyecto.

## Crear una incidencia {#creating-an-issue}

Elija **Crear incidencia** en la página del proyecto. Rellene:

| Campo | |
|---|---|
| **Tipo** | Obligatorio. Tarea está preseleccionada. |
| **Épica** | Para una historia, característica, tarea o error: la épica a la que pertenece. Opcional; también se puede establecer más tarde ([Cambiar el tipo o el principal](#changing-the-type-or-parent)). |
| **Resumen** | Obligatorio. Una línea que indica de qué trata la incidencia. |
| **Descripción** | Detalles: pasos para reproducir, comportamiento esperado y real, contexto. |
| **Prioridad** | Media, a menos que elija lo contrario. |
| **Persona asignada** | Solo se muestra si puede asignar incidencias. Dejar vacío para dejar la incidencia sin asignar. |
| **Etiquetas** | Palabras libres sin espacios. Presione Enter, espacio o coma después de cada etiqueta. |
| **Componentes**, **Versiones fijas** | Solo se muestran cuando el proyecto las tiene. |
| **Fecha prevista** | Opcional. |

Elija **Crear**. La nueva incidencia se abre con el estado **Abierta**. Usted y la persona que informa la siguen automáticamente.

## La página de la incidencia {#the-issue-page}

Una página de incidencia muestra:

- **Breadcrumbs** en la parte superior: proyecto, la incidencia principal (para subtareas e incidencias en una épica),
  y la clave de la incidencia.
- El **resumen** como título.
- **Botones de acción**: Editar, pasos del flujo de trabajo como *Iniciar progreso*, Seguir, Mover, entre otros.
  La mayoría de los botones solo se muestran cuando usted puede usarlos. **Mover** siempre se muestra; cuando no
  se puede usar, aparece en gris, y el **?** junto a él explica por qué.
- **Descripción**.
- **Subtareas** o **Incidencias en esta épica**, si existen.
- **Adjuntos**.
- **Incidencias vinculadas**.
- **Enlaces externos**, como las solicitudes de extracción que se referían a una incidencia importada.
- **Comentarios** y **Historia** como pestañas.
- A la derecha, los **detalles**: situación y resolución, tipo, prioridad, persona asignada, persona que informa,
  etiquetas, componentes, versiones, fecha prevista, la *urgencia* de TaskWarrior (haga clic para ver cómo se
  calcula, vea [urgencia de TaskWarrior](taskwarrior.md)), y cuándo se creó la incidencia, se actualizó por última vez y
  se resolvió. Para una incidencia que se importó desde otro seguimiento, *Importado desde* muestra de dónde
  vino, como `forgejo/website#12`, con un enlace al original.

La pestaña **Historia** enumera cada cambio hecho a la incidencia: quién cambió qué campo, cuándo,
de qué a qué (valor antiguo → nuevo valor). Esto incluye cambios de situación, enlaces y adjuntos.
Para etiquetas, componentes y versiones muestra los valores añadidos (**+**, verde) y eliminados
(**−**, rojo). Las incidencias vinculadas, la principal y los enlaces a otros seguimientos pueden hacerse clic; textos largos
como descripciones se cortan después de algunas líneas, con **Mostrar más** para leer todo.
La historia no puede editarse.

Las claves de incidencia siguen funcionando cuando se cambia la clave de un proyecto: `OLD-12` luego lo lleva a `NEW-12`.

Las **incidencias importadas** conservan sus autores originales y fechas, y su historia del otro
seguimiento. Reciben un nuevo número en el proyecto; el número original se muestra como *Importado desde*
y en la historia. Las personas que no tienen una cuenta en BuggyWuggy se muestran por nombre, desde una
cuenta *placeholder* que no puede iniciar sesión. Las subincidencias de GitHub se convierten en subtareas (un nivel
profundo) o en enlaces *relacionado con*.

## Trabajar en una incidencia {#working-on-an-issue}

### Edición {#editing}

Elija **Editar** para cambiar el resumen, la descripción, la prioridad, las etiquetas, los componentes, las versiones afectadas, las versiones de corrección y la fecha prevista. Elija **Guardar**. Solo se guardan y registran en el historial los campos que realmente cambie.

Si alguien más cambió la incidencia mientras usted estaba editando, su cambio no se guardará. Verá el mensaje *Modificado por otra persona*, y la página mostrará la versión más reciente. Realice su cambio nuevamente. De esta manera, nadie sobrescribirá accidentalmente el trabajo de otra persona.

### Asignación {#assigning}

Si usted puede asignar incidencias, el campo **Persona asignada** a la derecha es un desplegable. Escriba parte de un
nombre para buscar, y elija a una persona o **Sin asignar**. El cambio se guarda inmediatamente. Solo
personas que pueden trabajar en incidencias del proyecto (por defecto los *Desarrolladores* y *Administradores*
del proyecto) pueden ser asignadas.

### Asignar a un grupo {#assigning-to-a-group}

Una incidencia también puede asignarse a un **grupo**, como *Soporte* o *Segunda línea*, cuando aún no importa quién la tome. La incidencia entonces espera en la **cola** del grupo hasta que uno de sus miembros la tome. Elija el grupo en el campo **Grupo asignado** a la derecha, o cuando cree la incidencia. Solo se pueden elegir grupos con al menos un miembro que pueda asignarse incidencias en el proyecto, y necesita el mismo permiso que para asignar.

Una incidencia con un grupo puede estar en uno de tres estados:

| Asignado a | Grupo asignado | Significado |
|---|---|---|
| una persona | — | Una incidencia asignada normalmente. |
| — | un grupo | En la cola: cada miembro del grupo la ve bajo **Esperando en mis grupos** y recibe correos sobre ella. |
| una persona | un grupo | Tomada: ese miembro trabaja en ella; el grupo permanece, por lo que puede volver a la cola. |

- **Take** (debajo de los campos a la derecha) le hace el asignado. Puede tomar una incidencia cuando sea miembro del grupo *y* pueda asignarse incidencias en el proyecto. De lo contrario, el botón está deshabilitado, con un **?** que explica por qué.
- **Back to *group*** (Release) elimina al asignado, por lo que la incidencia vuelve a esperar en la cola. El asignado puede hacer esto, y cualquier persona que pueda asignar incidencias.
- Take y Release aparecen en la **Historia** de la incidencia, al igual que cualquier cambio de asignado.
- **Mis incidencias** (el enlace **Incidencias** en la parte superior) muestra las incidencias *Esperando en mis grupos* debajo de sus propias incidencias. **Filtro** tiene la misma búsqueda como atajo.
- Cuando un grupo se elimina, sus incidencias salen de la cola (con una entrada en la historia); una incidencia que un miembro ya había tomado permanece con ese miembro. Un miembro que abandona el grupo conserva las incidencias que tomó.
- Cuando una incidencia se mueve a otro proyecto donde nadie en el grupo puede asignarse incidencias, sale de la cola del grupo; el diálogo de movimiento le advierte con anterioridad.

### Navegación por el flujo de trabajo {#moving-through-the-workflow}

Los botones del flujo de trabajo mueven la incidencia a otra situación:

| Botón | Desde | A |
|---|---|---|
| **Iniciar Progreso** | Abierta, Reabierta | En Progreso |
| **Detener Progreso** | En Progreso | Abierta |
| **Resolver Incidencia** | Abierta, En Progreso, Reabierta | Resuelta |
| **Cerrar Incidencia** | Abierta, En Progreso, Reabierta, Resuelta | Cerrada |
| **Reabrir Incidencia** | Resuelta, Cerrada | Reabierta |

Cuando resuelve o cierra una incidencia, BuggyWuggy le pide la **resolución** (hecho está preseleccionado). Cuando una incidencia se reabre, su resolución se borra, por lo que vuelve a considerarse no resuelta. Las incidencias resueltas se muestran con su clave tachada en las listas de incidencias.

### Mover una incidencia a otro proyecto {#moving-an-issue-to-another-project}

Elija **Move** para trasladar una incidencia a otro proyecto, por ejemplo cuando fue informada en el lugar equivocado. Elija el proyecto; el diálogo muestra qué cambios ocurren durante el proceso, y **Move** traslada la incidencia.

- La incidencia recibe una **nueva clave** en el otro proyecto (`BUG-12` se convierte, por ejemplo, en `SUP-48`). Mantiene
  sus comentarios, adjunciones, historia, enlaces, personas que siguen, persona que informa y prioridad. Las situaciones compartidas
  permanecen iguales. Un [estado personalizado](#custom-statuses) pertenece al proyecto de origen, por lo tanto la incidencia
  adopta el estado inicial del flujo de trabajo del destino (normalmente *Abierta*). El diálogo de traslado previene
  el cambio, y la historia de la incidencia lo registra.
- En su lugar antiguo permanece una **incidencia cerrada con la clave antigua**, el mismo resumen y resolución
  *Movida*. Tiene un comentario *Movida a SUP-48.*, un enlace *movida a*, y una notificación en la parte superior, por lo tanto
  los enlaces y marcadores antiguos aún llevan a la incidencia. Esta incidencia está cerrada para siempre: no puede ser
  reabierta ni trasladada ella misma. *Movida* no se ofrece como resolución cuando usted resuelve una incidencia
  por sí mismo.
- **Componentes y versiones** se mantienen cuando el otro proyecto tiene uno con el mismo nombre;
  de lo contrario se eliminan. El **persona asignada** se mantiene cuando pueden asignársele incidencias en el
  otro proyecto; de lo contrario la incidencia se vuelve sin asignar. Una incidencia en una **épica** abandona la épica.
- Las personas que siguen la incidencia reciben una notificación del traslado.
- Para una incidencia que llegó **por correo electrónico**, las respuestas por correo electrónico ahora pasan por la bandeja de entrada del nuevo proyecto; cuando ese proyecto no tiene bandeja de entrada, siguen pasando por la antigua. Las respuestas a correos antiguos, con la clave antigua en su asunto, aún llegan a la incidencia. El diálogo indica qué bandeja de entrada se usa.

No toda incidencia puede ser trasladada. El botón **Move** está entonces en gris; señale el **?** junto a
él para ver por qué, o haga clic en él para venir aquí:

- Una incidencia que ya fue **trasladada** (la incidencia cerrada con la clave antigua) no puede ser trasladada.
- **Épicas** no pueden ser trasladadas, ni **subtareas**, ni incidencias que **tienen subtareas**: un padre y
  sus hijos siempre están en el mismo proyecto.
- Necesita el derecho para **eliminar incidencias** en el proyecto donde se encuentra la incidencia (por defecto
  *Administradores* del proyecto), y para **crear incidencias** en el proyecto al que va. Solo
  tales proyectos se ofrecen.
- Las incidencias en un **proyecto archivado** no pueden ser trasladadas, y los proyectos archivados no se ofrecen.

### Eliminando {#deleting}

Si puede eliminar incidencias, el menú **⋯** junto a los botones de acción tiene **Eliminar**. Eliminar
no se puede deshacer:

- Eliminar una incidencia también elimina sus subtareas.
- Eliminar una épica mantiene las incidencias en ella; simplemente ya no pertenecen a una épica.

## Subtareas y épicas {#sub-tasks-and-epics}

Las incidencias pueden organizarse en tres niveles:

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- En una **incidencia estándar**, elija **Crear una subtarea** para dividir el trabajo en pasos.
- En una **épica**, elija **Añadir una incidencia a la épica** para crear una historia, característica, tarea o error en ella.

Los elementos secundarios se muestran en la página del elemento principal con su situación, y el elemento principal se muestra en
los elementos de navegación de cada elemento secundario.

Cuando crea una historia, característica, tarea o error con **Crear incidencia**, puede elegir su
**Épica** de inmediato.

### Cambiando el tipo o el padre {#changing-the-type-or-parent}

Una incidencia que debería haber sido una subtarea, o debería haber estado en una épica, puede corregirse después. Elija **Tipo o padre** en la incidencia (o el lápiz junto a su tipo, o el icono pequeño de árbol en su tarjeta en la junta). El diálogo tiene el **Tipo**, y debajo el campo que se ajusta al tipo:

- **Épica** para una historia, característica, tarea o error: la épica a la que pertenece, o vacío para ninguna;
- **Incidencia principal** para una subtarea: la historia, característica, tarea o error de la cual es un paso;
- nada para una épica, que no tiene padre.

Ambos campos sugieren solo incidencias del mismo proyecto que se ajustan. Una tarea se convierte en una subtarea eligiendo *Subtarea* y su padre de inmediato; una subtarea se convierte en una tarea eligiendo *Tarea* (y una épica, si lo desea). Debajo de los campos, el diálogo dice qué cambiará. Ambios cambios aparecen en el historial de la incidencia.

Algunos tipos no pueden elegirse; se muestran en gris con la razón:

- una incidencia con subtareas (o una épica con incidencias) mantiene su nivel mientras las tenga;
- una ejecución de prueba permanece una ejecución de prueba, un proceso permanece un proceso, y ninguna otra incidencia se convierte en una; un paso de un proceso permanece una subtarea de su proceso;
- un tipo cuyo flujo de trabajo no tiene el estado actual de la incidencia.

En una épica, **Añadir una incidencia existente** coloca una historia, característica, tarea o error del proyecto en la épica; si está en otra épica, el diálogo lo dice antes de moverla. Cambiar el tipo o el padre requiere el permiso *Editar incidencias*.

## Comentarios {#comments}

La pestaña **Comentarios** muestra la discusión sobre una incidencia, comenzando por las más antiguas.

- **Agregar un comentario**: escriba en el cuadro de abajo y elija **Agregar comentario**, o presione
  **Ctrl+Enter** (**⌘+Enter** en una Mac). Luego, usted automáticamente sigue la incidencia.
- **Editar o eliminar** su propio comentario con el menú **⋯** en el comentario. Los comentarios editados se
  marcan *editados*. Los administradores del proyecto pueden editar y eliminar los comentarios de cualquier persona.

Los comentarios, al igual que las descripciones, pueden formatearse con Markdown: vea la siguiente sección.

Agregar un comentario actualiza la hora *Actualizado* de la incidencia, pero nunca interfiere con alguien que está
editando la incidencia en el mismo momento.

## Seguimiento del tiempo {#time-tracking}

Debajo de cada editor de comentarios hay un campo **Tiempo empleado**: cuánto tiempo tomó el trabajo. Escríbalo como días,
horas y minutos, en cualquier orden, con o sin espacios:

| Usted escribe | Significa |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | horas y minutos |
| `1.5h`, `0,5d` | decimales para días y horas |
| `4d` | 4 días de 8 horas (la duración del día se establece por el administrador de BuggyWuggy) |
| `2` | un número solo es horas |
| `0` | sin tiempo, intencionalmente |

El campo muestra lo que leyó mientras escribe (*= 32h*), o lo que está mal con ello. Los tiempos se almacenan
en minutos, como máximo 999 horas por comentario, y siempre se muestran en horas y minutos: un reloj con
*1h 30m* junto a la fecha del comentario. Cualquiera que pueda ver el comentario ve su tiempo.

- **Cambiar el tiempo**: edite el comentario con el menú **⋯**. También puede agregar un tiempo a un
  comentario más antiguo. Cada cambio de tiempo se encuentra en el historial de la incidencia.
- **Tiempo obligatorio**: un proyecto puede requerir un tiempo con cada comentario. El campo entonces tiene un
  asterisco rojo, y **Agregar comentario** permanece deshabilitado hasta que se complete (`0` es aceptable). Un tiempo
  que es obligatorio se puede establecer en `0`, pero no eliminar.
- **No hay tasa de costo aún**: en un proyecto que requiere tiempo, solo puede comentar una vez que un administrador de presupuesto haya establecido su tasa de costo. Hasta entonces, el editor está deshabilitado, y el **?** junto a él nombra a los administradores de presupuesto del proyecto.

Las respuestas por correo electrónico y los comentarios importados nunca necesitan un tiempo.

### Presupuestos y tasas de costos {#budgets-and-cost-rates}

Los administradores de presupuestos (por defecto, el rol *Administradores* del proyecto, con el permiso *Administrador de presupuestos*) ven los costos del tiempo. Nadie más ve tasas, costos o presupuestos: no en la página de la incidencia, en correos, a través de la API o en webhooks.

- **Ajustes del proyecto → Presupuesto**: el presupuesto del proyecto (vacío para no tener presupuesto), si se requiere tiempo y la **tasa de costo** (una cantidad por hora) de cada persona que puede comentar en el proyecto. Las personas sin una tasa aparecen primero.
- **¿Quién es un administrador de presupuesto**: los miembros del rol *Administradores* del proyecto. Para darle a alguien este derecho, agréguelo a ese rol bajo **Personas y funciones**; para quitarlo, elimínelo. Darle este derecho sin administración del proyecto aún no es posible en la interfaz web.
- **Las tasas se congelan al momento de la asignación**: un tiempo mantiene la tasa del momento en que fue ingresado, por lo tanto, una nueva tasa se aplica solo al tiempo asignado desde entonces. El tiempo asignado sin una tasa no tiene costo y se muestra como *horas sin una tasa de costo*. Una vez que esas personas tienen una tasa, **Aplicar tasas actuales donde sea necesario** (al lado de esa línea en *Vista general*) le da a ese tiempo su tasa actual y su costo, después de una confirmación. El tiempo que ya tenía una tasa la mantiene.
- **Tiempo y presupuesto** en la columna derecha de una incidencia: el tiempo y costo de la incidencia (con sus subtareas, si las tiene) y el presupuesto del proyecto: utilizado y restante, con una barra que se vuelve naranja desde el 90 % y roja si se excede el presupuesto.
- **Mover una incidencia** a otro proyecto deja su tiempo y costo en el presupuesto del proyecto donde se realizó el trabajo; el panel lo muestra como *gastado en el proyecto ABC*.

## Formateo de texto con Markdown {#formatting-text-with-markdown}

Las descripciones y comentarios se escriben en **Markdown**, el formato que usan GitHub y GitLab. El texto
sin ningún formato simplemente se mantiene como lo escribió: cada salto de línea se conserva.

Mientras escribe, una **vista previa** junto al texto muestra el resultado; cuando hay poco espacio,
cambie entre **Escribir** y **Vista previa** encima del texto. La barra de herramientas encima del texto agrega el
formato por usted, alrededor del texto seleccionado o en el cursor: negrita, itálica, tachado,
código, enlace, listas, una lista de tareas, una cita y un bloque de código. **Ctrl+B**, **Ctrl+I** y **Ctrl+K**
(**⌘** en una Mac) hacen que la selección sea negrita, itálica o un enlace; **Ctrl+Z** lo deshace.

| Escribe | Obtiene |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **negrita**, *cursiva*, tachado |
| `` `code` `` | `code`, para nombres, comandos y pequeños fragmentos de código |
| Una línea con tres comillas invertidas, el código, y nuevamente tres comillas invertidas | Un bloque de código |
| `# Heading`, `## Smaller heading` | Encabezados |
| `- item` o `1. item` al inicio de las líneas | Una lista con viñetas o numerada |
| `- [ ] to do` y `- [x] done` | Una lista de tareas con casillas de verificación |
| `> text` | Una cita |
| `[text](https://example.org)` | Un enlace; una dirección `https://…` sin formato se convierte en un enlace por sí misma |
| `BUG-12` | Un enlace a la incidencia BUG-12, cuando existe el proyecto BUG |
| `![screenshot](attachment:screen.png)` | La imagen `screen.png` de los archivos adjuntos de la incidencia |
| Una tabla con `\|` entre las columnas y una línea `\|---\|---\|` debajo del encabezado | Una tabla |

**Imágenes** se muestran solo desde los propios archivos adjuntos de la incidencia: adjunte la imagen primero, luego
elija el botón de imagen en la barra de herramientas y elija la imagen, o escriba `![description](attachment:file
name)`. Escriba un nombre de archivo con espacios como `<attachment:my screen.png>`. Una imagen de otro
sitio web se muestra como un enlace, por lo que leer una incidencia nunca le dice a otro servidor quién
usted es. `[the log](attachment:server.log)` enlaza a un archivo adjunto que no es una imagen.

El HTML en el texto se muestra como texto, no como HTML. Las notificaciones por correo electrónico muestran el mismo formato;
las imágenes aparecen allí como enlaces.

## Adjunciones {#attachments}

Adjunte archivos, como capturas de pantalla, registros o documentos, en la sección *Adjunciones* de una incidencia:

- Elija **Adjuntar archivos** y seleccione uno o más archivos, o
- arrastre archivos desde su computadora y los suelte en la sección *Adjunciones*.

Las imágenes (PNG, JPEG, GIF y WebP) se muestran como miniaturas; haga clic en una para verla más grande. Otros
archivos se listan con su tamaño, quién los agregó y cuándo; haga clic en un nombre para descargarlo.
Por seguridad, archivos como páginas HTML o dibujos SVG siempre se descargan, nunca se abren en
BuggyWuggy en sí mismo.

Hay un tamaño máximo por archivo (50 MB a menos que su administrador lo cambie); la sección
muestra el límite mientras está vacía.

Para eliminar una adjunción, elija el icono de la papelera junto a ella, o en la vista previa de una imagen.
Agregar y eliminar adjunciones se registra en el historial de la incidencia. Las adjunciones no pueden ser
agregadas a incidencias de proyectos archivados.

## Vincular incidencias {#linking-issues}

Los enlaces muestran cómo las incidencias se relacionan entre sí, también entre proyectos. Las relaciones disponibles son:

| Relación | Vista desde la otra incidencia |
|---|---|
| blocks | es bloqueada por |
| relates to | se relaciona con |
| duplicates | es duplicada por |
| clones | es clonada por |

Para agregar un enlace, elija **Link issue** en la sección *Linked issues*:

1. Elija la relación, tal como se ve desde esta incidencia. Por ejemplo: *esta incidencia* **blocks** …
2. En **Issue**, escriba la clave de la otra incidencia o algunas palabras de su resumen, y elija la sugerencia.
3. Elija **Link**.

El enlace aparece en ambas incidencias, formulado desde cada lado (*blocks BUG-2* en una, *es bloqueada por BUG-1* en la otra), y se registra en el historial de ambas. Para eliminar un enlace, use el **✕** junto a él.

Solo ve los enlaces a incidencias a las que tiene acceso.

## Seguir incidencias {#watching-issues}

Elija **Seguir** en una incidencia para seguirla, y **Dejar de seguir** para dejar de hacerlo. El número junto al botón indica cuántas personas siguen la incidencia. Si puede gestionar los seguidores, al pasar el ratón por encima del botón se mostrarán sus nombres.

Automáticamente sigue las incidencias que crea, las que son informadas por usted y las que comenta.

Los seguidores reciben [notificaciones por correo electrónico](#e-mail-notifications) sobre los cambios.

## Incidencias con acceso restringido {#restricted-issues}

La mayoría de las incidencias pueden verse por todos los que puedan ver el proyecto. Una incidencia **restringida**, por ejemplo un problema de seguridad o un asunto relacionado con una sola persona, solo puede verse por:

- su **persona asignada** y los miembros de su **grupo asignado** (ver
  [Asignar a un grupo](#assigning-to-a-group));
- sus **visores**: personas y grupos elegidos para esta incidencia;
- personas con el permiso del proyecto *Ver incidencias restringidas* (por defecto los *Administradores* del proyecto).

Para todos los demás, la incidencia no existe: no aparece en búsquedas, filtros, conteos, la junta, *Mis incidencias* o los enlaces y subtareas de otras incidencias, y un enlace directo responde *No encontrado*. Sus comentarios, adjunciones y historia están ocultos de la misma manera. Los correos sobre ella solo van a personas que puedan verla, y los webhooks envían solo su clave y situación.

La columna derecha de la página de la incidencia muestra **Visibilidad**: *Todo el mundo en el proyecto* o **Restringida** con los visores. **Cambiar** abre un diálogo con un interruptor **Restringida** y los visores, donde puede añadir personas y grupos o eliminarlos. Solo los poseedores de *Ver incidencias restringidas* pueden cambiar esto; para los demás, el botón está deshabilitado con un **?**. Cada cambio aparece en la historia de la incidencia.

Cosas que debe saber:

- **La persona que informa no es un visor por sí misma.** Añádala cuando deba seguir siguiendo la incidencia.
- Una incidencia restringida en una lista muestra un **bloqueo** antes de su resumen.
- Cuando una incidencia **principal** está restringida y no puede verla, la incidencia muestra
  *una incidencia restringida* en su lugar. Una épica o incidencia indica cuántas de sus subtareas restringidas
  deja fuera.
- El tiempo empleado en una incidencia restringida aún se cuenta en el presupuesto del proyecto y en *incluyendo
  subtareas* de su principal, sin decirle a los administradores del presupuesto cuál es la incidencia.
- Cuando una incidencia restringida se mueve a otro proyecto, la incidencia cerrada con la antigua clave que queda
  atrás está restringida para las mismas personas.

## Pruebas {#tests}

Un **caso de prueba** es una prueba reutilizable: un nombre, una **descripción** y una lista de **pasos**. Cada paso tiene una **acción** (qué hacer) y, opcionalmente, un **resultado esperado**. Una **ejecución de prueba** es una incidencia de tipo **Prueba** que ejecuta un caso de prueba: obtiene su propia copia de los pasos, y cada paso obtiene un resultado.

### Escribir casos de prueba {#writing-test-cases}

Abra un proyecto y elija la pestaña **Pruebas**. Muestra los casos de prueba con el número de pasos
y ejecuciones, y el resultado y fecha de la última ejecución completa. Haga clic en un nombre para leer sus pasos.

Las personas con el permiso del proyecto *Creador de pruebas* (por defecto los *Administradores* del proyecto)
usan **Nuevo caso de prueba**, y el menú **⋯** de un caso de prueba para **Editar**, **Copiar**, **Archivar** y
**Eliminar**. Para otros, estos están deshabilitados con un **?**. **Copiar** pide el **proyecto** de la
copia: este proyecto u otro en el que usted es creador de pruebas. En otro proyecto, la copia
mantiene su nombre; en el mismo proyecto comienza como *Copia de …*. En el editor:

- el nombre debe ser único en el proyecto; la descripción, acciones y resultados esperados son
  Markdown;
- **Añadir un paso** agrega uno al final; las flechas mueven un paso hacia arriba o abajo;
- *Resolver la ejecución automáticamente cuando pasa*: ver más abajo.

Cambiar un caso de prueba nunca cambia ejecuciones que ya existen: una ejecución finalizada siempre muestra lo que realmente se probó. Un caso de prueba que tiene ejecuciones no puede eliminarse; **árchivelo** en su lugar. Un caso de prueba archivado ya no puede seleccionarse para una nueva ejecución (active *Mostrar casos de prueba archivados* para verlo y restaurarlo).

### Ejecutar una prueba {#running-a-test}

Cualquier persona que pueda crear incidencias en el proyecto puede ejecutar una prueba: **Crear incidencia**, tipo **Prueba**, y
elegir el **Caso de prueba**. El resumen se convierte en *Prueba: <name>*, lo cual puede cambiar. Cuando el
proyecto no tiene aún casos de prueba, el tipo *Prueba* está en gris en la lista.

La página de la incidencia luego muestra el panel **Pasos de prueba**: el caso de prueba, una barra de progreso
(*5 / 7 ejecutado, 1 fallido*) y por paso la acción, el resultado esperado y los botones
**Pasado**, **Fallido** y **Sin ejecutar**. Cuando un paso falla, se abre un campo **Nota** para indicar qué salió
mal. Cada paso muestra quién estableció su resultado y cuándo. Los pasos pueden hacerse en cualquier orden.

Los resultados pueden establecerse por la **persona asignada** de la ejecución, su **persona que informa** y personas que pueden **editar** la
incidencia. Para otros, los botones están en gris con un **?**.

Cuando ya no hay ningún paso *sin ejecutar*, la ejecución es **completa**: *Pasado* cuando todos los pasos pasaron,
de lo contrario *Fallido*. Establecer un paso de nuevo a *sin ejecutar* lo vuelve a hacer incompleto. Completar una ejecución
no cambia su situación: resuélvala como cualquier otra incidencia. Excepto cuando el caso de prueba tiene
**Resolver la ejecución automáticamente cuando pase**: una ejecución que pasa se resuelve como *Hecho*,
siempre que la persona que estableció el último resultado pueda realizar la transición de la incidencia. Una ejecución que falla nunca se resuelve automáticamente.

Cada resultado y la finalización aparecen en el historial de la incidencia, y los observadores los reciben en un solo
correo *incidencia actualizada*. El tipo de una ejecución no puede cambiarse, y ninguna otra incidencia puede convertirse en una ejecución.
Al moverse a otro proyecto, una ejecución mantiene sus pasos y resultados.

### Buscar ejecuciones {#finding-runs}

Las listas de incidencias y la junta muestran el progreso de una ejecución como **5/7**: en rojo cuando un paso falló, con una marca de verificación o una cruz cuando se completa. En la búsqueda, **Más** tiene los filtros **Caso de prueba** (elija un proyecto primero) y **Resultado de los ensayos** (*No completado*, *Aprobado*, *Fallido*). El número de ejecuciones en la pestaña Pruebas enlaza a las ejecuciones de ese caso de prueba.

## Procesos {#processes}

Un **proceso** es un trabajo que varias personas realizan en un orden fijo, como el de incorporar a un nuevo compañero: IT crea la cuenta, luego Finanzas ordena una laptop mientras RR.HH. realiza una verificación de antecedentes, y cuando ambos están terminados, el jefe tiene una reunión de bienvenida. Una **definición de proceso** describe los pasos una vez; cada vez que usted **inicia** uno, BuggyWuggy crea una incidencia del tipo **Proceso** con una **subtarea por paso**. Un paso se convierte en el trabajo de alguien solo cuando los pasos que **espera para** están terminados.

### Describir un proceso {#describing-a-process}

Abra un proyecto y elija la pestaña **Procesos**. Muestra las definiciones con el número de
pasos, los procesos aún en ejecución y todas las ejecuciones. Haga clic en un nombre para ver su flujo.

Las personas con el permiso del proyecto *Creador de procesos* (por defecto, los *Administradores* del proyecto) usan **Nuevo proceso**, y el menú **⋯** para **Editar**, **Copiar**, **Archivar** y **Eliminar**. Para otros, estos están deshabilitados con un **?**. En el editor, por paso:

- **Resumen** y **Descripción** (Markdown): se convierten en la subtarea del paso;
- **Quién lo hace:** *un usuario*, *un grupo* (el paso espera en la
  [cola](#assigning-to-a-group) del grupo), *una función del proyecto*, *quienquiera que inicie el proceso*, o *elegido al inicio* (la persona que inicia elige un usuario o grupo). Una **función del proyecto** (como *Prueba*) hace que una definición funcione en cada proyecto: cuando el proceso comienza, el paso va al miembro de la función en ese proyecto. Un miembro es un usuario, o un grupo completo (su cola); solo los miembros que pueden ser asignados a incidencias cuentan. Cuando nadie cuenta, el diálogo de inicio dice si la función está vacía en el proyecto, o tiene miembros que no pueden ser asignados a incidencias (entonces, dé a la función *Usuario asignable* en su plan de permisos, o elija a alguien usted mismo);
- **Espera por:** los pasos que deben hacerse primero. Un nuevo paso espera por el anterior, por lo que
  una lista simple se mantiene simple; elija varios pasos para juntar pasos paralelos, o ninguno para
  un paso que comienza inmediatamente;
- **Duración** (opcional), en días o horas de tiempo calendario: el plazo del paso, contado desde
  cuando le toca a alguien;
- **Caso de prueba** (opcional): el paso es una [ejecución de prueba](#tests) de este caso de prueba;
- **Oculto:** solo la persona que inició el proceso, quienquiera que haga el paso y las personas con
  *Ver incidencias restringidas* pueden verlo (ver [Incidencias restringidas](#restricted-issues)).

El **Flujo** junto a los pasos muestra el resultado como un árbol: cada paso indentado por cuántos pasos
vienen antes de él, con una flecha para los pasos que espera. BuggyWuggy rechaza una definición
sin un paso que comience inmediatamente, y un **bucle** (un paso que espera por sí mismo, también a través
de otros pasos). *Resolver el proceso automáticamente cuando finalice* resuelve la incidencia del proceso como
*Finalizado* cuando el último paso se complete.

Cambiar una definición nunca cambia procesos que ya están en ejecución. Una definición que ha
sido iniciada no se puede eliminar; **árchivela** en su lugar.

### Iniciar un proceso {#starting-a-process}

**Crear incidencia**, tipo **Proceso**, y elija el **Proceso**. Cuando los pasos se *eligen al
inicio*, el diálogo pregunta quién hace cada uno de ellos. Para un paso dado a un **rol del proyecto**, el
diálogo muestra al único miembro del rol, o le permite elegir uno de sus miembros cuando hay
varios; cuando nadie en el proyecto tiene el rol, elija a cualquier persona, con una nota para llenar el rol
en *Configuración del proyecto → Personas y roles*. Cuando el proyecto no tiene procesos, el tipo *Proceso*
está en gris. Usted es el **iniciador** del proceso.

Quién hace un paso se establece al inicio: alguien que se une a un rol más tarde no toma el control de un
paso en ejecución. El flujo muestra el rol, como en *Prueba: Piet Jansen*, hasta que el paso se
reasigna.

Los pasos que no esperan nada comienzan de inmediato; los demás están **esperando**. Un paso en espera tiene
nadie asignado aún (el panel muestra quién está *planificado*), se omite de las listas de incidencias, *Mis incidencias*,
colas de grupo y la junta, y no puede moverse a través del flujo de trabajo: sus botones están en gris con un **?** que nombra los pasos para los que está esperando. Puede comentar sobre él. En la búsqueda, **Más → Estado del paso del proceso** encuentra pasos por estado, también los que están esperando.

Cuando es el turno de un paso, su usuario o grupo se asigna *por el proceso* y reciben el correo
*Es su turno*. La página del paso dice *Parte del proceso … — ver el flujo*.

### Finalizado, rechazado, escalado {#done-rejected-escalated}

Un paso se considera **finalizado** cuando su incidencia se resuelve con una resolución que **cuenta como finalizado** (por defecto *Done* y *Fixed*; los administradores cambian esto en **Administración → Resoluciones**). Los pasos que esperan a este entonces comienzan. Cualquier otra resolución, como *Won't Fix*, **rechaza** el paso. Un paso con un caso de prueba se considera finalizado cuando su prueba pasa; su subtarea se resuelve como *Done*.

Un paso rechazado, una prueba fallida o una fecha prevista superada **escala** el proceso a su iniciador: el proceso y el paso muestran un banner rojo, el paso se muestra en rojo en el flujo, y el iniciador recibe el correo *Proceso escalado*. Un paso atrasado permanece con su persona asignada, quien puede continuar.

El panel **Proceso** en la incidencia del proceso muestra el flujo con el estado de cada paso, quién lo realiza, su fecha prevista y escalado. Los pasos ocultos que usted no puede ver aparecen como *Paso 3: no hay derechos de acceso*.

### Cambiando un proceso en ejecución {#changing-a-running-process}

Solo el **iniciador** puede cambiar un proceso en ejecución, desde el menú **⋯** de un paso o los botones
debajo del flujo (para otros están deshabilitados con un **?**):

- **Reabrir** un paso escalado: se reabre la incidencia de un paso rechazado;
- **Reasignar** un paso a otro usuario o grupo, también mientras espera;
- **Omitir** un paso, con una razón: los pasos que esperan por él continúan como si hubiera sido completado, y su
  incidencia se cierra;
- **Cambiar la fecha límite**, o eliminarla; una fecha límite posterior termina una escalación por vencimiento;
- **Añadir paso**, esperando pasos del proceso, para un usuario, un grupo, una función del proyecto (resuelto
  inmediatamente, como al inicio) o el iniciador;
- **Parar el proceso**: los pasos abiertos y la incidencia del proceso se cierran con *No se corregirá*.

Cuando el iniciador se desactiva, los administradores del proyecto toman el control de estas acciones y los
correos de escalación. Cuando todos los pasos se completan o se omiten, el proceso se **completa** y el
iniciador recibe el correo *Proceso completado*. Los pasos y el proceso no pueden moverse a otro
proyecto, cambiar su tipo, ni salir del proceso.

### Exportar e importar {#export-and-import}

Una definición de proceso puede escribirse en un archivo y leerse de nuevo, para cambiarla en un editor de texto, mantenerla en control de versiones, o usarla en otro proyecto o instalación. El archivo es YAML y no contiene identificadores de registros: los pasos se refieren entre sí por su **clave**, las personas y grupos por nombre de usuario y nombre de grupo, y los casos de prueba por nombre.

Cada paso tiene una **clave**, mostrada junto al resumen en el editor: letras minúsculas, dígitos y `-`, como máximo 50 caracteres, únicos dentro de la definición. Deje que esté vacía y BuggyWuggy la genera desde el resumen (*Preparar la laptop* se convierte en `prepare-the-laptop`; un segundo uno `prepare-the-laptop-2`). La clave permanece cuando el resumen cambia, por lo que una importación sabe que un paso fue modificado en lugar de reemplazado.

En el menú **⋯** de una definición:

- **Exportar como YAML** descarga `<name>.process.yaml` (personas con *Creador de proceso* en el
  proyecto, también en un proyecto archivado);
- **Importar sobre esto...** reemplaza los pasos, descripción y auto-resolución de esta definición con
  un archivo; su nombre permanece;
- **Guardar como plantilla** agrega la definición a la [biblioteca](#process-templates) (solo administradores).

**Importar...** junto a **Nuevo proceso** crea una nueva definición desde un archivo. En el diálogo de importación,
elija un archivo o pegue el YAML y haga clic en **Comprobar**. Nada cambia aún: el diálogo enumera cada
problema con su línea en el archivo, o qué haría la importación: pasos añadidos, eliminados y modificados
(con los campos que cambian) y cuántos procesos en ejecución hay; estos mantienen sus propios
pasos. **Importar** (o **Reemplazar**) solo se vuelve disponible después de una verificación exitosa.

Un archivo de otra instalación suele nombrar a personas, grupos, roles o casos de prueba que no
existen aquí, y entonces la importación se rechaza. Marque **Preguntar por usuarios, grupos y roles faltantes al inicio** para
convertir esos pasos en *elegidos al inicio* en su lugar; un caso de prueba faltante se omite de su
paso. La verificación enumera qué pasos afecta esto.

El archivo:

```yaml
format: buggywuggy-process
version: 1
name: New employee
description: |
  Everything that must be arranged before the first working day.
autoResolve: true
steps:
  - key: account
    summary: Create the accounts
    assignee: { group: Support }
    duration: 8h
  - key: laptop
    summary: Prepare the laptop
    assignee: { user: piet }
    duration: 2d
  - key: intro
    summary: Introduction meeting
    assignee: chosen-at-start
    after: [account, laptop]
  - key: check
    summary: Check the access
    description: Log in with the new account and open every system on the list.
    assignee: initiator
    test: Login of a new employee
    hidden: true
    after: [intro]
```

| Campo | |
|---|---|
| `format`, `version` | Siempre `buggywuggy-process` y `1`. |
| `name`, `description`, `autoResolve` | Como en el editor. `name` solo se usa para una nueva definición y no debe estar en uso aún en el proyecto. |
| `steps` | 1 a 100 pasos, en el orden del editor. |
| `key` | Opcional; se genera desde el resumen cuando se omite. |
| `summary`, `description` | Obligatorios y opcionales, en formato Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` o `chosen-at-start`. |
| `after` | Las claves de los pasos para los que espera; `[]` o omitida: comienza de inmediato. |
| `duration` | Opcional: `<n>h` o `<n>d`; un día es 24 horas de tiempo calendario. |
| `test` | Opcional: el nombre de un caso de prueba del proyecto. |
| `hidden` | `true` para un paso oculto; valor predeterminado `false`. |

Un campo desconocido (un error de escritura como `afer`) es un problema, no se ignora. Por seguridad BuggyWuggy rechaza
archivos mayores de 1 MB, más de un documento, anclajes y alias YAML, y etiquetas como
`!!java…`.

### Plantillas de proceso {#process-templates}

**De la plantilla...** junto a **Nuevo proceso** abre la **biblioteca**: ejemplos que vienen con
BuggyWuggy (*Nuevo empleado*, *Empleado que se va*, *Lanzamiento*, *Solicitud de cambio*, *Solicitud de compra*)
en el idioma de su perfil, y las plantillas que los administradores han añadido. Elegir una abre
el diálogo de importación con la plantilla, así que puede revisarla y cambiarla antes de importarla. Los
ejemplos dan pasos a *quien inicia el proceso*, a una función del proyecto (*Lanzamiento* y *Solicitud de cambio*: *Desarrolladores*, *Prueba*, *Propietarios del proceso*; *Solicitud de compra*: *Administradores de presupuesto*) o
dejarlos *elegidos al inicio*, así que funcionan en cada proyecto desde el principio: un rol que nadie
tiene aún se le pregunta al inicio. *Nuevo empleado* y *Empleado que se va* preguntan al inicio, ya que ese
trabajo no encaja en ningún rol estándar. Los roles se encuentran por nombre: cuando su instalación renombró uno, la
verificación lo reporta. Después de la importación, la definición se mantiene por sí misma: cambiar la plantilla
más tarde no la cambia.

Los administradores gestionan la biblioteca en **Administración → Plantillas de proceso**; consulte la
[Guía de instalación](installation.md#process-templates).

## Búsqueda de incidencias {#searching-for-issues}

Abra **Incidencias** en la barra superior. La página muestra una lista de incidencias y, encima de ella, las condiciones de búsqueda. Cada incidencia muestra su *urgencia* de TaskWarrior (ver [urgencia de TaskWarrior](taskwarrior.md)). Cada cambio se aplica inmediatamente.

| Condición | |
|---|---|
| **Texto** | Palabras para buscar en el resumen, descripción y comentarios. Cada palabra debe aparecer; las palabras también coinciden como el comienzo de una palabra más larga (`migr` encuentra *migration*). Una clave de incidencia como `BUG-12` encuentra esa incidencia. |
| **Proyecto, Tipo, Situación, Prioridad** | Elija uno o más valores. El filtro de situación incluye situaciones personalizadas de los proyectos seleccionados, o de todos los proyectos que puede navegar si ninguno está seleccionado. Una situación personalizada se etiqueta con su clave de proyecto. |
| **Persona asignada** | **Usuario actual** (quienquiera que realice la búsqueda), **Sin asignar**, o personas con nombre. |
| **Resolución** | **No resuelta** (trabajo aún abierto), **Resuelta**, o cualquier. |
| **Etiquetas** | Una o más etiquetas; las incidencias con cualquiera de ellas coinciden. |
| **Más** | **Persona que informa**, **Grupo asignado** (**En mis grupos**, **No grupo** o uno de sus grupos), y rangos de fechas para **Creado** y **Actualizado**. |

Dentro de una condición, los valores son alternativas (situación *Abierta* **o** *Reabierta*). Diferentes condiciones deben coincidir todas (situación … **y** persona asignada …).

**Ordenar por** elige el orden: relevancia (al buscar texto), actualizado, creado, clave, prioridad, situación, fecha prevista o urgencia. El botón junto a él cambia entre ascendente y descendente.
**Condiciones claras** elimina todas las condiciones.

Las condiciones de búsqueda forman parte de la dirección de la página, por lo que puede guardar una búsqueda o enviar su enlace a un compañero. Verán la misma búsqueda, limitada a los proyectos a los que tengan acceso.

Solo encontrará incidencias en proyectos que pueda ver, y de las [incidencias restringidas](#restricted-issues)
solo aquellas que pueda ver.

## La junta {#the-board}

Cada proyecto tiene una **junta** de kanban: ábrala con **Junta** en la lista de proyectos o en la página del proyecto. La junta muestra las incidencias no resueltas del proyecto, y las incidencias resueltas en los últimos 14 días (el administrador puede cambiar ese número), en **columnas**. Cada columna muestra las incidencias con una o más situaciones, por ejemplo *Por hacer* (Abierta, Reabierta), *En progreso* y *Hecha* (Resuelta, Cerrada). El número junto al nombre de una columna indica cuántas incidencias contiene; pase el cursor sobre el nombre para ver sus situaciones.

Una tarjeta muestra el tipo de incidencia, la clave, el resumen, la prioridad, la persona asignada, la épsica y
[la urgencia de TaskWarrior](taskwarrior.md). Haga clic en una tarjeta para abrir la incidencia.

Las **lanas de natación** dividen la junta en carriles horizontales: **Ninguno**, o un carril por **Persona asignada**, **Épsica** o **Prioridad**. El administrador establece cuál es la opción con la que comienza la junta; la elección que hace usted arriba de la junta se recuerda en su navegador, por proyecto. Las subtareas están en el carril de la épsica principal de su incidencia principal, y una épsica está en su propio carril. Con los carriles de **Persona asignada**, cada cola de grupo con incidencias pendientes tiene su propio carril (*Soporte de cola*); una incidencia tomada está en el carril del miembro que la tomó.

**Arrastre una tarjeta** para cambiarla:

- **A otra columna**: la incidencia pasa por la transición del flujo de trabajo a una situación de esa columna, como con los botones de transición en la página de la incidencia. Cuando varias transiciones llevan a la columna, o la columna significa *hecha*, BuggyWuggy le pregunta qué transición y qué resolución usar. Cuando ninguna transición lleva allí desde la situación de la incidencia, la tarjeta vuelve a su lugar.
- **A otro carril**: el campo del carril cambia: la persona asignada (a *Sin asignar* la elimina y el grupo asignado; a una cola de grupo pone la incidencia en esa cola, sin asignar), la épsica (a *Sin épsica* la elimina), o la prioridad. Solo las incidencias estándar pueden moverse a otra épsica; una subtarea sigue a su incidencia principal.
- **Arriba o abajo**: el orden de las incidencias en la junta. El orden es el mismo en cada carril y columna: una incidencia que mueve a la parte superior de *Por hacer* permanece encima de las demás cuando se mueve.

Una sola operación de arrastre puede hacer las tres cosas a la vez. Cada cambio aparece en la **Historia** de la incidencia, como el mismo cambio hecho en la página de la incidencia; un nuevo lugar en el orden se muestra como *Clasificación: Clasificada más alta* o *Clasificada más baja*. Nadie es notificado por correo electrónico de un nuevo orden.

También puede mover una tarjeta con el teclado: use Tab para seleccionarla, presione Espacio, mueva la tarjeta con las teclas de flecha y presione Espacio nuevamente (Escape cancela la operación).

Necesita los mismos permisos que para el mismo cambio en la página de la incidencia: *transición* para otra columna, *asignar* para otra persona asignada, y *editar* para otra épsica, prioridad o lugar. Sin ninguno de ellos, la junta es de solo lectura. Las incidencias con una situación que no está en ninguna columna no se muestran; en ese caso, la junta indica cuáles son esas situaciones.

Los administradores de proyectos establecen las columnas de la junta bajo
[Configuración del proyecto → Junta](#project-settings).

### Estados personalizados {#custom-statuses}

Bajo **Ajustes de los proyectos → Junta**, elija **Añadir estado** para definir una etapa como *En revisión*
o *Listo para pruebas*. Elija en el campo **Situación** de una columna y guárdelo. Puede colocarlo en
su propia columna o compartir una columna con otros estados.

El primer estado personalizado le da al proyecto su propia copia del esquema de flujo de trabajo compartido. Los estados personalizados son incompletos y pertenecen solo a este proyecto. Aparecen en los ajustes de la junta, las transiciones de incidencias y el [filtro de búsqueda de incidencias](#searching-for-issues). Desde un estado *Finalizado*, reabra la incidencia antes de moverla a un estado personalizado.

Eliminar una columna deja sus estados en el flujo de trabajo. Si elimina un estado personalizado que
todavía usan incidencias, elija un estado incompleto restante asignado a una columna; esas incidencias se
reasignan y el cambio se registra en su historial. Para restaurar la junta predeterminada, primero
elimine los estados personalizados y guárdelos. El proyecto mantiene su propio esquema de flujo de trabajo.

Cuando una incidencia en un estado personalizado [se mueve a otro proyecto](#moving-an-issue-to-another-project),
lleva el estado de inicio del flujo de trabajo del destino.

## Filtros guardados {#saved-filters}

Un **filtro** es una búsqueda guardada.

- **Guardar una búsqueda**: configure las condiciones, elija **Guardar filtro**, escriba un nombre, elija
  quién puede usarlo y elija **Guardar**:
  - **Sólo yo**
  - **Todos los usuarios conectados**
  - **Miembros de un proyecto**: todos los que pueden ver el proyecto elegido.
- **Usar un filtro**: abra el menú **Filtro**. Muestra *Mis filtros* y los filtros que otros
  compartieron con usted.
- **Cambiar un filtro**: ábralo y cambie las condiciones. El título muestra *Modificado*.
  - **Guardar cambios** almacena las nuevas condiciones en su filtro.
  - **Descartar cambios** restaura las condiciones guardadas.
  - **Guardar como…** almacena las condiciones como un nuevo filtro. Esto también funciona para filtros que alguien
    más compartió con usted.
- **Renombrar, compartir o eliminar** su propio filtro con el menú **⋯** junto a su título.

Un filtro con **Persona asignada: Usuario actual** muestra a cada persona sus propias incidencias. Un filtro compartido como *Mis incidencias abiertas* por lo tanto funciona para todos.

## Exportar e imprimir {#exporting-and-printing}

BuggyWuggy genera informes en formato **PDF** o **ODT**. Un PDF es para imprimir y enviar; un ODT se abre en LibreOffice, Word y otros procesadores de texto, por lo que puede modificarlo antes de imprimirlo.

| Informe | Dónde | Qué contiene |
|---|---|---|
| **Guion de prueba** | Pestaña *Pruebas* de un proyecto → **⋯** junto a un caso de prueba → **Imprimir guion de prueba** | Los pasos con casillas vacías para marcar *Aprobado* o *Fallido*, espacio para notas, y campos para el probador, fecha, entorno y firma. Para rellenar en papel. |
| **Informe de prueba** | Una ejecución de prueba → **Exportar** | Los pasos de la ejecución con sus resultados, notas y quién los estableció y cuándo. |
| **Resumen de pruebas** | Un proyecto → **Informes** → **Resumen de pruebas** | Todas las ejecuciones de prueba, opcionalmente de una versión de corrección o un proceso: totales, el último resultado por caso de prueba y cada ejecución. |
| **Lista de incidencias** | **Incidencias** → **Exportar** | Las incidencias de la búsqueda actual, con las columnas que elija. |
| **Incidencia** | Una incidencia → **Exportar** | Sus campos, descripción, subtareas, enlaces y comentarios, y si lo desea su historial. |
| **Informe de tiempo** | Un proyecto → **Informes** → **Informe de tiempo** | Horas registradas en un período, por persona, por incidencia y por día o semana. |
| **Notas de la versión** | Un proyecto → **Informes** → **Notas de la versión** | Las incidencias de una versión de corrección, agrupadas por tipo. |

Cada exportación abre un diálogo con las opciones del informe y:

- **Formato**: PDF o ODT.
- **PDF/A para archivo**: un PDF que seguirá mostrándose igual en muchos años; solo disponible
  para PDF.

Un informe solo contiene lo que puede ver en BuggyWuggy:

- Las incidencias restringidas que no puede ver se omiten en todos los informes.
- **Costos** en el informe de tiempo solo están disponibles para los administradores de presupuestos del proyecto; para todos los demás, la opción está deshabilitada. Las horas son visibles para todos.
- **Notas de la versión** omiten por defecto las incidencias restringidas (*Solo las incidencias que todos pueden ver*), por lo que puede compartirlas con clientes.

Cada página tiene el logotipo y el nombre de la organización en la parte superior, y en la parte inferior quién realizó el informe y cuándo, el número de página y que fue creado con BuggyWuggy.

Las imágenes en descripciones y comentarios se incluyen cuando son adjuntos de la incidencia.
Listas de incidencias y informes de tiempo muy grandes se rechazan; estreche la búsqueda o el período. El administrador establece el nombre de la organización, el logotipo y el tamaño del papel; consulte *Informes* en la
[Guía de instalación](installation.md#reports).

## Su perfil {#your-profile}

Elija **Perfil** en el menú bajo su nombre para cambiar:

- su **nombre completo** y **dirección de correo electrónico**;
- su **idioma**: el idioma de la interfaz web y de los correos electrónicos que recibe. Deje
  vacío para seguir el idioma de su navegador (los correos electrónicos entonces usan el idioma
  predeterminado de la instalación). La interfaz cambia inmediatamente después de guardar;
- su **zona horaria** (almacenada para uso posterior; la interfaz web muestra las horas en la zona
  horaria de su navegador);
- sus **notificaciones por correo electrónico**: véase a continuación;
- su **contraseña**: ingrese la actual y la nueva (al menos 12 caracteres) dos veces.
  Permanecerá conectado en este navegador; sus otras sesiones se cerrarán.

Su nombre de usuario no puede cambiarse.

### Tokens API {#api-tokens}

Scripts y otros programas pueden usar BuggyWuggy a través de su API con un **token API personal**.
En su perfil, bajo **tokens API**, elija **Nuevo token API** y asígnele:

- un **nombre** que indique para qué sirve, por ejemplo, "Script de respaldo";
- **Solo lectura**: el token puede consultar información pero no puede realizar cambios (activado por defecto);
- opcionalmente un **último día**; sin él, el token funciona hasta que lo retire.

El token (comienza con `bw_`) se muestra **una vez**: cópielo inmediatamente. BuggyWuggy guarda solo una
huella digital de él, por lo que no puede mostrarlo nuevamente; si lo pierde, retírelo y cree uno nuevo. El
programa lo envía con cada solicitud como `Authorization: Bearer <token>`.

Un token funciona con sus **propios derechos** y no necesita contraseña ni segundo factor, así que guárdelo
tan seguro como una contraseña. **Retire** un token que ya no use o que pueda haberse filtrado: deja de
funcionar inmediatamente. La lista muestra cuándo se usó cada token por última vez. La cuenta de demostración compartida
no puede crear tokens.

## Notificaciones por correo electrónico {#e-mail-notifications}

BuggyWuggy le envía un correo electrónico cuando ocurre algo con una incidencia que **sigue**, **informó** o le fue **asignada**: cuando se crea, cambia, se le asigna, se mueve a otro estado, recibe un comentario o una adjunción, o se elimina. Cuando una incidencia se le asigna a alguien más, la persona asignada anteriormente también recibe un correo electrónico. Mientras una incidencia espera en la cola de un [grupo](#assigning-to-a-group), todos los miembros del grupo reciben sus correos; una vez que alguien la toma, solo el asignado lo recibe. Los [procesos](#processes) envían sus propios correos: *Es su turno* cuando un paso se convierte en suyo, y *Proceso escalado* y *Proceso completado* al iniciador. Se envían de inmediato.

- **Un correo electrónico por cada grupo de cambios.** Cuando alguien hace varios cambios en una incidencia en un corto período de tiempo, por ejemplo, la edita y luego comenta, recibirá un solo correo electrónico con todos ellos, aproximadamente un minuto después del último cambio.
- **No sobre sus propios cambios**, a menos que active *También sobre mis propios cambios* en su perfil.
- **Solo lo que puede ver.** Si pierde el acceso a un proyecto, ya no recibirá correos sobre sus incidencias.
- **Deshabilitar correos:** en su [perfil](#your-profile), desactive *Envíame correos sobre incidencias*.
  Cada correo tiene un enlace a su perfil. Para dejar de recibir correos sobre una sola incidencia, elija **Dejar de seguir** en esa incidencia.

Los correos están en el idioma de su perfil. Los administradores pueden cambiar el texto de los correos;
consulte la [Guía de instalación](installation.md#mail-templates).

## Configuración del proyecto {#project-settings}

Los administradores del proyecto (por defecto, el rol *Administradores* del proyecto) ven un botón **Configuración del proyecto** en la página del proyecto. La configuración tiene seis pestañas; la pestaña **Presupuesto** se describe en [Presupuestos y tasas de gastos](#budgets-and-cost-rates).

**Detalles**: nombre, descripción, responsable del proyecto y **persona asignada por defecto** (a quién se le asignan las nuevas incidencias cuando el informante elige nadie: nadie, o el responsable del proyecto). Los administradores de BuggyWuggy también pueden cambiar aquí la **clave del proyecto** (las claves de incidencias antiguas siguen funcionando), y **archivar**, **restaurar** o **eliminar** el proyecto:

- Un proyecto archivado se oculta de la lista de proyectos (los administradores pueden mostrarlo con *Mostrar proyectos archivados*) y es de solo lectura: sus incidencias pueden verse, pero no modificarse ni comentarse.
- Eliminar un proyecto elimina todas sus incidencias, comentarios, adjunciones y historia. Para confirmar, debe escribir la clave del proyecto.

**Componentes**: partes del producto, como *Backend* o *Documentación*. Un componente puede tener un responsable y su propia persona asignada por defecto: el valor por defecto del proyecto, el responsable del componente, el responsable del proyecto, o nadie. Eliminar un componente lo quita de todas las incidencias.

**Versiones**: lanzamientos del producto. Use las flechas para cambiar su orden; ese orden se usa siempre que se ofrezcan versiones. Con el menú **⋯** puede editar una versión, marcarla como lanzada, archivarla o eliminarla (lo que la elimina de todas las incidencias).

**Personas y funciones**: quién tiene qué función en este proyecto. Agregue grupos (por ejemplo `users`) o personas individuales a una función, como *Usuarios*, *Desarrolladores*, *Administradores* o *Administradores de presupuestos*. Cada tarjeta dice qué puede hacer la función en este proyecto. Las funciones que nadie tiene en el proyecto aún están plegadas bajo **Más funciones**. Los cambios se aplican inmediatamente.

Para hacer que alguien sea administrador de presupuestos sin darle el resto de las configuraciones: abra **Más funciones**, y en la tarjeta *Administradores de presupuestos* elija a esa persona bajo *Añadir usuario…*. *Prueba*, *Auditoría* y *Propietarios del proceso* funcionan de la misma manera para casos de prueba, incidencias restringidas y procesos.

**Verificar a una persona**, en la parte inferior de la pestaña, responde *¿por qué no puede ella…?*: elija a una persona y vea cada permiso que tiene en el proyecto y de dónde proviene (*rol Desarrolladores, como miembro del grupo soporte*), o qué funciones le darían un permiso que carece.

Los administradores de BuggyWuggy también eligen aquí el **plan de permisos** del proyecto; vea [Plan de permisos](#permission-schemes).

**Junta**: las columnas de la [junta](#the-board) del proyecto. Un proyecto comienza con la junta predeterminada del administrador de BuggyWuggy. Dê a cada columna un nombre y las situaciones que muestra, y use las flechas para cambiar su orden; una situación puede estar en solo una columna, y las situaciones que no están en ninguna columna se listan debajo de las columnas, ya que sus incidencias no se muestran. También elija las carriles de la junta con los que comienza y cuántos días permanecen en ella las incidencias resueltas (0: salen de la junta inmediatamente). **Guardar** le da al proyecto estas columnas como propias: los cambios en la junta predeterminada ya no se aplican a ella. **Use la junta predeterminada** revierte eso.

## Permisos: ¿por qué no puedo…? {#permissions-why-cant-i}

Lo que puede hacer depende de su rol en cada proyecto. La mayoría de los botones para cosas que no puede hacer no se muestran; algunos, como **Move**, se muestran en gris con un **?** que explica por qué. Con la configuración predeterminada:

| Quiere… | Quién puede |
|---|---|
| Ver un proyecto y sus incidencias, crear incidencias, comentar, adjuntar archivos, eliminar sus propios archivos adjuntos | Todos en el rol *Usuarios* del proyecto (por defecto todos los usuarios) |
| Editar, asignar, cambiar de situación y enlazar incidencias; ser asignado a incidencias; gestionar seguidores | *Desarrolladores* y *Administradores* del proyecto |
| Tomar una incidencia de la cola de un grupo | Miembros de ese grupo que puedan ser asignados a incidencias en el proyecto |
| Ver cada incidencia restringida; restringir incidencias y elegir sus visores | *Administradores* y *Auditorías* del proyecto (permiso *Ver incidencias restringidas*) |
| Crear, cambiar, archivar y eliminar casos de prueba | *Administradores* y *Prueba* del proyecto (permiso *Creador de prueba*) |
| Ejecutar una prueba | Todos los que puedan crear incidencias en el proyecto |
| Registrar resultados de prueba | El asignado y el informante de la ejecución, y quienes puedan editar incidencias |
| Crear, cambiar, archivar y eliminar definiciones de proceso | *Administradores* y *Propietarios de proceso* del proyecto (permiso *Creador de proceso*) |
| Iniciar un proceso | Todos los que puedan crear incidencias en el proyecto |
| Reabrir, reasignar, omitir o añadir pasos, cambiar plazos, detener un proceso | Su iniciador (los administradores del proyecto cuando el iniciador está desactivado) |
| Eliminar incidencias; mover incidencias a otro proyecto (donde pueda crear incidencias); editar o eliminar comentarios y archivos adjuntos de otras personas; cambiar la configuración del proyecto | *Administradores* del proyecto |
| Ver y establecer presupuestos, tasas de costos y *Tiempo requerido*; corregir el tiempo de cualquier comentario | *Administradores* y *Administradores de presupuesto* del proyecto (permiso *Administrador de presupuesto*) |
| Crear proyectos; archivar, eliminar o redefinir proyectos; gestionar usuarios, grupos, funciones del proyecto y esquemas de permisos | Administradores de BuggyWuggy |

Si necesita hacer más en un proyecto, pida a un administrador del proyecto que lo agregue al rol que lo permita; el **?** junto a un botón en gris nombra esos roles. Un administrador del proyecto puede ver exactamente lo que puede hacer con **Check a person** bajo *Configuración del proyecto → Personas y roles*.

Un proyecto o incidencia a la que no tiene acceso se ve exactamente como una que no existe (*No encontrado*). Esto es intencional: no revela qué existe.

### Planes de permisos {#permission-schemes}

La tabla anterior describe las configuraciones predeterminadas. Lo que puede hacer en un proyecto se decide en tres pasos:

1. **El proyecto utiliza un plan de permisos.** Cada proyecto tiene exactamente uno; los nuevos proyectos obtienen el plan predeterminado. Un administrador de BuggyWuggy lo elige.
2. **El plan le da a cada permiso a los titulares**, normalmente roles: *Administrador de presupuestos* va al rol *Administradores de presupuestos*. El plan es el mismo para cada proyecto que lo utilice.
3. **El proyecto coloca a las personas en roles.** Un administrador de proyecto añade personas o grupos a los roles de su proyecto bajo *Configuración del proyecto → Personas y roles*.

Así que un plan está vinculado a proyectos, nunca a una persona o grupo directamente: alguien que es un administrador de presupuestos en un proyecto no lo es en otro, a menos que también tenga ese rol allí. Un plan puede dar un permiso directamente a un grupo o a un usuario, pero eso se aplica en **todos** los proyectos con ese plan; los roles son la forma habitual.

Las **autorizaciones mundiales** son independientes: *Administrar BuggyWuggy*, *Crear proyectos* y *Ver usuarios* van a grupos bajo **Administración → Autorizaciones mundiales**, y se aplican para todo BuggyWuggy, no por proyecto.

Los administradores de BuggyWuggy gestionan los planes y los roles:

- **Administración → Planes de permisos** muestra los planes y los proyectos que los utilizan. Abra uno para ver una tabla de todos los permisos del proyecto contra los roles; marque una casilla para conceder un permiso, desmarque para quitarlo. El cambio se aplica inmediatamente a cada proyecto que utilice el plan. Además de los roles, un permiso puede ir al *responsable del proyecto*, a *cualquier persona conectada*, o (con **Mostrar columna**) a un grupo o a un solo usuario.
- **Nuevo plan** comienza vacío; **Copiar** comienza desde uno existente, para proyectos que necesiten otras reglas. Elija el plan del proyecto bajo su *Configuración del proyecto → Personas y roles*. **Hacer predeterminado** le da ese plan a nuevos proyectos. Un plan no puede eliminarse mientras sea el predeterminado o proyectos lo utilicen.
- Al menos un titular de *Administrar proyecto* debe permanecer en cada plan; BuggyWuggy rechaza un cambio que bloqueara a todos. Los administradores de BuggyWuggy pueden siempre cambiar la configuración de cada proyecto.
- **Administración → Funciones del proyecto** muestra los roles, que existen en cada proyecto: crear, renombrar, describir y eliminarlos. Eliminar un rol elimina a sus miembros en cada proyecto y sus permisos en cada plan. *Administradores* no pueden renombrarse ni eliminarse, porque nuevos proyectos se los dan a su responsable. Un rol que definiciones de proceso le dan pasos no puede eliminarse; el mensaje nombra esas definiciones.
- Cada plan y rol muestra quién lo cambió por última vez y cuándo.

## Enviar comentarios a los desarrolladores {#sending-feedback-to-the-developers}

**Ayuda → Enviar comentarios** envía un cumplido, un informe de error o una solicitud de característica directamente a los
desarrolladores de BuggyWuggy (feedback@buggywuggy.org). Esto es un agradecimiento a las organizaciones que
apoyan a BuggyWuggy con una donación anual: mientras su instalación tiene un código de donación válido,
cada usuario puede enviar comentarios. Sin uno, el formulario se muestra pero deshabilitado, con la razón.
Los errores y deseos siempre pueden ser reportados públicamente en el repositorio de código fuente (ver
**Ayuda → Sobre BuggyWuggy**).

Elija el tipo de comentario, escriba un asunto y un mensaje (con
[Markdown](#formatting-text-with-markdown)), y elija **Enviar comentarios**. El correo contiene
su nombre, nombre de usuario y dirección de correo electrónico, para que los desarrolladores puedan responderle directamente, la
dirección y versión de esta BuggyWuggy, y la donación de su organización.

Los desarrolladores no pueden garantizar actuar dentro de un día, pero los comentarios de los donantes van a la parte superior de
su lista de tareas pendientes. Cuando esta BuggyWuggy aún no puede enviar correo electrónico, la página muestra el correo, para enviarlo
con su propio programa de correo.

## Soporte y formación {#support-and-training}

**Ayuda → Soporte y formación** solicita a Coderial BV, la parte comercial detrás de BuggyWuggy, servicios pagos (instalación, actualización, migración, configuración de BuggyWuggy) o formación (para usuarios o administradores, en línea o en el lugar). Está disponible para cada usuario, independientemente de si su organización dona o no: las donaciones y los servicios pagos son independientes.

Elija *Solicitud de servicio* o *Solicitud de formación*, escriba un asunto y un mensaje (con [Markdown](#formatting-text-with-markdown)); la organización y el teléfono son opcionales. El correo se envía a sales@coderial.com con su nombre, nombre de usuario y dirección de correo electrónico, para que Coderial pueda responderle directamente, junto con la dirección y la versión de este BuggyWuggy. Cuando este BuggyWuggy aún no puede enviar correo electrónico, la página muestra el correo, para que lo envíe con su propio programa de correo.

## No disponible aún {#not-available-yet}

Estas características están planeadas pero no están disponibles en la versión actual:

- Tableros Scrum con sprints y un historial de tareas, tableros de control y reportes
- Un lenguaje de consulta de texto como el JQL de Jira
