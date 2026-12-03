<!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 machine -->
# Urgencia de TaskWarrior {#taskwarrior-urgency}

BuggyWuggy puede clasificar las incidencias de la misma manera en que [TaskWarrior](https://taskwarrior.org) clasifica las tareas: cada
incidencia abierta obtiene una **urgencia**, un número que indica cuánta atención requiere, y la
lista de incidencias puede mostrar primero las más urgentes. La urgencia se calcula como lo hace TaskWarrior
([TaskWarrior: urgency](https://taskwarrior.org/docs/urgency/)), con las cualidades de una incidencia
en BuggyWuggy en lugar de las de una tarea.

## Contenido {#contents}

1. [Donde se muestra la urgencia](#where-the-urgency-is-shown)
2. [Cómo se calcula la urgencia](#how-the-urgency-is-calculated)
3. [Los términos](#the-terms)
4. [Configuración](#configuration)
5. [API](#api)
6. [Diferencias con TaskWarrior](#differences-from-taskwarrior)

## Dónde se muestra la urgencia {#where-the-urgency-is-shown}

La lista de incidencias (**Incidencias** en la barra superior) tiene una columna **Urgencia**. Para mostrar primero las incidencias más urgentes, elija **Urgencia** bajo **Ordenar por** (en orden descendente). Al igual que toda condición de búsqueda, el ordenamiento forma parte de la dirección de la página y de un filtro guardado, por lo que un filtro como *mis incidencias no resueltas, por urgencia* puede guardarse y compartirse.

En la **página de la incidencia**, los detalles muestran la **Urgencia** de la incidencia. Haga clic en el valor para ver cómo se calculó, línea por línea, como lo muestra TaskWarrior's `task info`:

```
Urgency       2.9

    tags    0.9 *    1 =    0.9
    age       1 *    2 =      2
                         ------
                            2.9
```

Cada línea representa un término: el valor de la incidencia para ese término (su *factor*), multiplicado por el *coeficiente* del término, es la contribución del término. Solo se listan los términos que aportan algo. La urgencia es la suma de las contribuciones.

**Las incidencias resueltas no tienen urgencia** (se muestran como `–`): el informe de TaskWarrior's `next` solo lista tareas pendientes. Al ordenar por urgencia, aparecen al final.

## Cómo se calcula la urgencia {#how-the-urgency-is-calculated}

La urgencia es la suma de términos:

    urgency = Σ factor(term) × coefficient(term)

La mayoría de los factores son 0 o 1 (la incidencia tiene la calidad o no); los factores para etiquetas, anotaciones, fecha prevista y edad varían entre 0 y 1. Los coeficientes provienen del archivo de configuración, con los valores predeterminados de TaskWarrior. Un coeficiente positivo hace que las incidencias con esa calidad sean más urgentes, uno negativo las menos urgentes.

La urgencia se calcula cuando se muestra, por lo tanto cambia por sí misma con el paso del tiempo (edad, fecha prevista) y en cuanto una incidencia cambia.

## Los términos {#the-terms}

| Término | Factor en BuggyWuggy | Coeficiente por defecto |
|---|---|---|
| `project` | 1 cuando la incidencia tiene al menos un componente | 1.0 |
| `active` | 1 cuando su situación está en la categoría *En progreso* | 4.0 |
| `scheduled` | 1 cuando tiene la etiqueta `scheduled` | 5.0 |
| `waiting` | 1 cuando tiene la etiqueta `waiting` | −3.0 |
| `blocked` | 1 cuando una incidencia no resuelta *bloquea* a esta | −5.0 |
| `annotations` | sus comentarios: 0.8 para uno, 0.9 para dos, 1.0 para tres o más | 1.0 |
| `tags` | sus etiquetas: 0.8 para una, 0.9 para dos, 1.0 para tres o más | 1.0 |
| `due` | su fecha prevista (ver más abajo) | 12.0 |
| `age` | su edad en días dividida por `age-max` (365), como máximo 1.0 | 2.0 |
| `blocking` | 1 cuando *bloquea* una incidencia no resuelta | 8.0 |
| `priority <name>` | 1, para la prioridad de la incidencia | Máxima 8.0, Alta 6.0, Media 3.9, Baja 1.8, Mínima 0.9 |
| `project <KEY>` | 1, para el proyecto de la incidencia, cuando ese proyecto tiene un coeficiente | ninguno |
| `tag <label>` | 1, para cada etiqueta que tiene un coeficiente | `next` 15.0 |

**Fecha prevista.** Como TaskWarrior, un rango de 21 días se mapea a 0.2–1.0. Con *días atrasados* =
ahora − la fecha prevista (contado desde el inicio de ese día, negativo antes de ella):

| Días atrasados | Factor |
|---|---|
| 7 o más (una semana o más atrasada) | 1.0 |
| desde −14 hasta 7 | (días atrasados + 14) × 0.8 / 21 + 0.2 |
| menos de −14 (más de dos semanas antes) | 0.2 |
| sin fecha prevista | 0 |

Así, una incidencia con fecha prevista hoy cuenta para 0.73 × 12 = 8.8, una con fecha prevista en dos semanas o más tarde para
0.2 × 12 = 2.4.

**Bloquea.** *Bloqueado* y *bloqueando* usan enlaces del tipo **Bloquea** (ver *Vinculando incidencias*
en la [Guía del usuario](user-guide.md#linking-issues)) a incidencias que no están resueltas. Una vez que
la otra incidencia se resuelve, el enlace ya no cuenta.

**La etiqueta `next`.** Como en TaskWarrior, la etiqueta `next` añade 15.0: una incidencia con ella está
prácticamente siempre en la parte superior. Su etiqueta también cuenta para `tags`.

**Ejemplos.**

- Una incidencia de un año con dos etiquetas: etiquetas 0.9 × 1 + edad 1 × 2 = **2.9**.
- Una incidencia con prioridad *Alta*, la etiqueta `next`, que bloquea otra y fue creada hace 73 días:
  etiquetas 0.8 + edad 0.4 + bloqueando 8 + prioridad Alta 6 + etiqueta siguiente 15 = **30.2**.
- Una incidencia bloqueada por una no resuelta, sin prioridad, creada hoy: bloqueada −5 = **−5**.

## Configuración {#configuration}

Los coeficientes se establecen en el archivo de configuración, bajo `buggywuggy.taskwarrior.urgency`
(consulte *Archivo de configuración* en la [Guía de instalación](installation.md#configuration-file)).
La plantilla que escribe BuggyWuggy contiene todos ellos, comentados, con sus valores predeterminados. Un archivo
que existía antes de esta versión aún no los tiene; copie la sección de la plantilla
(`java -jar buggywuggy.jar config-template`). Reinicie BuggyWuggy después de realizar un cambio.

```yaml
buggywuggy:
  taskwarrior:
    urgency:
      due-coefficient: 12.0          # urgency.due.coefficient
      blocking-coefficient: 8.0      # urgency.blocking.coefficient
      scheduled-coefficient: 5.0     # urgency.scheduled.coefficient
      active-coefficient: 4.0        # urgency.active.coefficient
      age-coefficient: 2.0           # urgency.age.coefficient
      age-max: 365                   # urgency.age.max (days; 0 means the age always counts fully)
      annotations-coefficient: 1.0   # urgency.annotations.coefficient
      tags-coefficient: 1.0          # urgency.tags.coefficient
      project-coefficient: 1.0       # urgency.project.coefficient
      waiting-coefficient: -3.0      # urgency.waiting.coefficient
      blocked-coefficient: -5.0      # urgency.blocked.coefficient
      priority:                      # urgency.uda.priority.<name>.coefficient
        Highest: 8.0
        High: 6.0
        Medium: 3.9
        Low: 1.8
        Lowest: 0.9
      tags:                          # urgency.user.tag.<label>.coefficient
        next: 15.0
      projects: {}                   # urgency.user.project.<KEY>.coefficient, e.g. {SHOP: 5.0}
```

- **Los mapas** `priority`, `tags` y `projects` añaden a sus valores predeterminados: las entradas que establezca
  reemplazan el valor predeterminado para esa clave, los demás mantienen los suyos. Por lo tanto, `priority: {High: 7.0}` cambia
  solo *Alto*. Establezca un valor a 0 para desactivarlo. Los nombres se coinciden sin importar mayúsculas o minúsculas.
- **Prioridades** que no se enumeran (por ejemplo, una que un administrador agregó) cuentan 0.
- **Variables de entorno** también funcionan, por ejemplo
  `BUGGYWUGGY_TASKWARRIOR_URGENCY_DUE_COEFFICIENT=10.0`. Para los mapas, el archivo es más fácil.

El consejo de TaskWarrior también se aplica aquí: use la urgencia durante un tiempo antes de cambiar algo,
cambie los coeficientes en pasos pequeños (±1.0), y mantenga cualquier término individual de no dominar a los demás.
Establecer los coeficientes de prioridad a 1.0 y todos los demás a 0 ordena por prioridad sola.

## API {#api}

- `POST /api/v1/issues/search` devuelve `urgency` con cada incidencia (nulo para las incidencias resueltas),
  y las ordena según este criterio con `"sort": "URGENCY"` (`"direction": "DESC"`, el valor predeterminado, coloca las más
  urgentes primero; las incidencias resueltas siempre van al final). El ordenamiento por urgencia considera como máximo las
  10.000 incidencias más recientemente creadas que coinciden.
- `GET /api/v1/issues/{key}/urgency` devuelve la urgencia con sus términos:

```json
{
  "key": "SHOP-12",
  "urgency": 2.9,
  "resolved": false,
  "terms": [
    { "name": "tags", "factor": 0.9, "coefficient": 1.0, "urgency": 0.9 },
    { "name": "age", "factor": 1.0, "coefficient": 2.0, "urgency": 2.0 }
  ]
}
```

Ambos solo muestran incidencias de proyectos que pueda navegar.

## Diferencias con TaskWarrior {#differences-from-taskwarrior}

BuggyWuggy no tiene campos para algunas de las cualidades de TaskWarrior; en su lugar se utilizan estos:

| TaskWarrior | BuggyWuggy |
|---|---|
| tags | etiquetas |
| anotaciones | comentarios |
| proyecto (el tarea tiene uno) | la incidencia tiene un componente; cada incidencia está en un proyecto |
| `urgency.user.project.<name>` | por clave del proyecto |
| prioridad H, M, L | las prioridades por nombre, con Highest y Lowest añadidas |
| iniciado (activo) | categoría de situación *En progreso* |
| programado (una fecha programada en el pasado) | la etiqueta `scheduled` |
| esperando (una fecha de espera en el futuro) | la etiqueta `waiting` |
| depende | enlaces del tipo *Bloquea* a incidencias no resueltas |
| tareas completadas y eliminadas | incidencias resueltas, sin urgencia |

No soportado: `urgency.inherit`, `urgency.user.keyword.*` y coeficientes para otros
atributos definidos por el usuario.
