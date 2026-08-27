# Visión de arquitectura: plataforma extensible de tipos de día y plugins

Este documento define el horizonte hacia el que evoluciona Checkin: de una app con un
`DayType` enum fijo y un sistema de plugins congelado, a una plataforma donde los tipos
de día son extensibles y la detección automática de presencia (Wi-Fi, geolocalización)
vive como plugins — internos o cargados dinámicamente desde `.jar` externos.

No es una spec ejecutable: es la referencia estable contra la que se van a escribir las
specs individuales listadas en la hoja de ruta al final. Cada spec puede (y debería)
refinar detalles de este documento; si lo hace, este documento se actualiza para
reflejarlo.

## Diagrama de clases (modelo de dominio objetivo)

```mermaid
%%{init: { 'theme': 'default', 'flowchart': { 'curve': 'ortho' }, 'classDiagram': { 'curve': 'ortho' } } }%%

classDiagram
direction TB

    class Day {
        <<abstract>>

        -LocalDate date
        -String name
        #bool countsAsPresent
        -Image icon

        +getDate() LocalDate
        +getName() String
        +getIcon() Image
        +equals(Object) boolean

    }

    class OfficeDay {
        -countsAsPresent = true
    }

    class HolidayDay {
        -countsAsPresent = true
    }

    class DetectionStrategy {
        <<interface>>
        +check() DetectionResult
    }

    class DetectionResult {
        -boolean detected
        -Class~DetectionStrategy~ strategy
        -Map~String, String~ context
        +isDetected() boolean
        +getStrategy() Class~DetectionStrategy~
        +getContext() Map~String, String~
    }

    class DetectionListener {
        <<interface>>
        +onDetected(Class~DetectionStrategy~, Map~String, String~)
    }


    Day <|-- OfficeDay
    Day <|-- HolidayDay


    DetectionStrategy ..> DetectionResult : returns
    DetectionResult ..> DetectionStrategy : tags outcome with
    DetectionListener ..> DetectionStrategy : notified about
```

## Resumen del diseño

`Day.countsAsPresent` reemplaza la lógica actual (hardcodeada por `DayType`) de qué
días cuentan para la cuota mensual. Cuando es `TRUE`, ese día cuenta como un día
presente en oficina a los efectos de la cuota. La idea es que `Day` sea la base que los
desarrolladores (internos o de plugins externos) extiendan para definir sus propios
tipos — por ejemplo un `WFA day` (work from anywhere) que cuenta como presente, o un
`WorkTravelDay`.

> **Actualizado por `specs/001-day-model-refactor/`**: el diagrama original de esta
> sección tenía `RegularDay` como ejemplo de subtipo. La spec 001 determinó que
> "regular"/sin marca nunca se persiste (hoy directamente borra la fila) y por lo
> tanto no necesita ser un `Day` type — se resuelve como una acción de UI ("borrar
> marca"), no como un tipo elegible. El diagrama de arriba ya refleja esto (`OfficeDay`
> en su lugar). Esa misma spec también decidió que WFA no es un tipo del núcleo — queda
> como el ejemplo de extensión que este párrafo ya lo describía, no como una
> implementación básica — y que la extensibilidad en sí (`register()`) se implementa
> recién en la spec de Plugins, no en la 001. Ver el inventario de migración abajo.

## Premisas básicas funcionales

- La detección por geolocalización debe ser un plugin.
- La detección por Wi-Fi debe ser un plugin.
- **Plugins**:
  - Existen dos tipos: **internos**, que viven en el mismo codebase que la
    funcionalidad principal, y **externos**, que son artefactos `.jar` en un
    subdirectorio `plugins/`. La aplicación debe poder escanear ese directorio,
    identificar plugins nuevos que no fueron descomprimidos/instalados todavía,
    instalarlos y cargarlos por reflection.
  - Deben poder agregar lógica de UI para incorporar secciones propias. Esto va a
    requerir diseñar algún patrón de micro-UI o UI compuesta (patrón mobile
    concreto a definir en su propia spec).
  - De cada plugin se tiene que poder inspeccionar si definió nuevos `Day` types,
    para incorporarlos a la lógica común de la app (por ejemplo, para poder
    marcar un día manualmente con un tipo específico de un plugin).
  - Acceso que deben tener los plugins:
    - Agregar ítems al calendario.
    - Agregar secciones de configuración propias (ej.: el plugin de geo-detección
      agrega la sección para configurar la geofence considerada "oficina"; el
      plugin de Wi-Fi agrega la sección para configurar el SSID considerado
      "oficina").
    - Acceso a los eventos significativos del ciclo de vida de la app (init,
      suspensión, carga de días desde la base de datos, etc.).
- El % target de presencialidad mensual debe ser configurable desde una sección de
  configuración de la UI (hoy está hardcodeado en 60%).

## Inventario de migración: funcionalidad existente en riesgo de perderse

Con el `DayType` enum fijo reemplazado por la jerarquía de `Day`, cada valor actual
necesita un destino explícito para no perderse en el refactor. Este inventario existe
porque ninguna herramienta de spec-kit (`speckit-analyze`, `speckit-converge`) compara
automáticamente "qué podía hacer el sistema antes de un refactor" contra "qué puede
hacer después" — eso es cross-spec, no algo que una sola spec valide contra sí misma.

| `DayType` actual | Comportamiento hoy | Destino | Estado |
|---|---|---|---|
| `REGULAR_DAY` | Día sin marcar, no cuenta para la cuota | **No es un `Day` type.** Nunca se persiste hoy (marcarlo borra la fila); se reemplaza por una acción de UI ("borrar marca") en vez de un tipo elegible | Decidido en `specs/001-day-model-refactor/spec.md` — revierte la idea original de `RegularDay` como subtipo |
| `HOLIDAY_DAY` | Feriado; reduce el denominador de días requeridos | Core: `HolidayDay` (`countsAsPresent = true`) | Confirmado — equivalencia matemática con el cálculo actual verificada en `specs/001-day-model-refactor/spec.md` |
| `OFFICE_DAY` | Marcado manual, cuenta para la cuota | Core (único tipo manual que queda; tipo base de la app) | Confirmado en `specs/001-day-model-refactor/spec.md` |
| `WFA_DAY` | Marcado manual, hoy cuenta para la cuota | **No es un tipo del núcleo.** Histórico migra a `OFFICE_DAY`; el usuario puede recrearlo como tipo de día custom (nombre + ícono) vía `specs/005-configurable-day-types/` — no se reintroduce como plugin (decisión revertida al refinar el paso 11) | Decidido en `specs/001-day-model-refactor/spec.md` (la versión original planteaba reintroducirlo como plugin); revertido — `specs/005-configurable-day-types/` ya cubre el caso sin necesitar plugin |
| `VERIFIED_OFFICE_DAY` | Generado automáticamente por una `DetectionStrategy` exitosa | **No es un tipo del núcleo.** Toda la detección automática (no solo el tipo de día) es implementación interna del futuro plugin de detección (paso 10). Mientras ese plugin no exista, la auto-detección queda pausada y los días históricos "verificados" se migran a `OFFICE_DAY` | Decidido por el usuario en `specs/001-day-model-refactor/spec.md` — implica pausar una función que hoy anda de punta a punta, aceptado explícitamente |

**Nota adicional**: la extensibilidad misma (poder registrar un tipo de día nuevo,
`register()`) también quedó fuera de la spec 001 — se suspendió por completo hasta la
spec de Plugins (paso 5), porque sin carga de plugins no hay ningún llamador real que
la ejercite. El núcleo que sale de la spec 001 tiene exactamente 2 tipos marcables:
`OFFICE_DAY` y `HOLIDAY_DAY`.

### Preguntas resueltas en la spec del modelo `Day` (paso 3 de la hoja de ruta)

Ver `specs/001-day-model-refactor/spec.md` (sección Assumptions) para el detalle
completo. Resumen: el núcleo queda con solo `OFFICE_DAY` y `HOLIDAY_DAY`;
`VERIFIED_OFFICE_DAY` y `WFA_DAY` no son core (ambos migran a `OFFICE_DAY`, ambos se
reintroducen como plugins en el paso 10); "regular" no es un `Day` type; la
extensibilidad (`register()`) se difiere íntegramente al paso 5; y la semántica de
`countsAsPresent = true` en `HolidayDay` reproduce exactamente el cálculo actual
(demostrado por equivalencia algebraica, no solo asumido).

## Hoja de ruta de implementación (SDD)

Orden por dependencia; cada ítem es una spec independiente salvo el 0 y el 1
(gobernanza y documentación, no código):

0. **Enmienda a la constitución**: descongelar el subsistema de plugins dado este caso
   de uso concreto (hecho junto con este documento — ver `.specify/memory/constitution.md`).
1. **Este documento** como referencia estable de arquitectura.
2. **Layout general de UI/UX** — definido en `docs/ui-ux-layout.md`: qué secciones y
   vistas principales tiene la app, y qué información muestra cada una. Precede al
   refactor del modelo `Day` y a los puntos de extensión de plugins porque ambos
   necesitan saber contra qué layout se insertan.
3. **Spec: refactor del modelo `Day`** a jerarquía (`Day` abstracto + `OfficeDay`/
   `HolidayDay`, los únicos dos tipos del núcleo), resolviendo las preguntas abiertas
   de la sección anterior. Incluye migración de los datos persistidos hoy como
   `DayType` enum/`DayEntity.type` (int → texto con namespace). El mecanismo de
   registro de tipos nuevos (`register()`) queda deliberadamente fuera — el paso 7
   termina reemplazándolo por completo en vez de construirlo (ver nota ahí).
4. **Spec: implementación de la UI/UX** de `docs/ui-ux-layout.md` (Home con tarjeta de
   2 números, drawer nuevo) sobre lo que ya existe tras el paso 3 — sin esperar a que
   existan cuota configurable ni plugins reales:
   - Ítem "General" del drawer: de solo lectura (muestra el 60% actual, no editable
     todavía — eso es el paso 5).
   - Sección "Plugins": placeholder vacío ("No hay plugins instalados" o similar) —
     sin plugins reales que listar todavía (eso es el paso 7).
   - `SettingsActivity` se elimina por completo, incluyendo su único campo real (el
     SSID de Wi-Fi) — la detección ya está pausada desde el paso 3, y ese campo vuelve
     a existir recién con su propia pantalla en el futuro plugin de Wi-Fi (paso 10).
5. **Spec: cuota mensual configurable** vía UI, con 60% como default inicial — le da
   contenido real al ítem "General" que el paso 4 dejó de solo lectura.
6. **Spec: identidad visual** — implementar en código la paleta "Slate & Amber" y el
   isotipo "Presence Pin" definidos y cerrados en `docs/ui-ux-layout.md` (tema/colores,
   logo del drawer, ícono de app como Adaptive Icon real). Se hace antes de la carga de
   plugins para que el refactor de plugins (pasos 7–10) ya construya sobre la UI/UX
   definitiva, en vez de tener que retocar pantallas nuevas dos veces.
7. **Spec: tipos de día configurables por el usuario** (`specs/005-configurable-day-types/`,
   completa) — reemplaza la jerarquía fija `Day`/`OfficeDay`/`HolidayDay` (paso 3) por
   un modelo dinámico respaldado por una tabla `day_types`: el usuario crea, edita y
   elimina tipos de día propios (nombre + ícono) desde una pantalla nueva, y puede
   cambiar el ícono de Office/Holiday (no su nombre ni eliminarlos). Se hace antes de
   la carga de plugins porque **cambia la filosofía de esa spec**: el contrato
   `register()` que `specs/001-day-model-refactor/contracts/day-type-registration.md`
   había diseñado para que un plugin *definiera* su propio tipo queda superado — un
   plugin va a *elegir* uno de los tipos ya existentes (core o custom) desde su propia
   configuración, no a definir uno nuevo (ver `specs/005-configurable-day-types/contracts/day-type-storage.md`).
8. **Spec: carga de plugins** (`specs/006-plugin-loading/`, completa) — formaliza los
   internos existentes (`BasePlugin`/`PluginManager` tenían id/nombre/versión/estado
   siempre vacíos o falsos) y agrega carga real de plugins externos: el usuario coloca
   un `.apk` en `getFilesDir()/plugins/`, la app lo instala (extrae el `.apk` completo
   a su propia carpeta, lee el `entryClass` de un `<meta-data>` en su manifest, borra
   el original) y lo carga por reflection vía `DexClassLoader`. Elegir `.apk` (en vez
   de un `.jar` armado a mano) deja preparado el terreno para que un plugin traiga
   recursos/UI propia en el paso 10, sin reempaquetar nada ya instalado. Ya no
   implementa ningún `register()` de tipos de día (superado por el paso 7) — un plugin
   que quiera marcar el calendario simplemente lista los `DayType` existentes (vía el
   DAO que el paso 7 dejó listo) y el usuario elige cuál usar desde la configuración
   del propio plugin (paso 10).
9. **Spec: acceso de plugins a eventos de ciclo de vida** (`specs/007-plugin-lifecycle-events/`,
   completa) — un plugin ya registrado se entera de eventos reales de negocio, no solo
   de su propio registro (spec 006): días del mes visible cargados/actualizados, cambio
   de mes visible, alta/edición/borrado de un día, alta/edición/borrado de un tipo de
   día, y segundo/primer plano de la app completa (`ProcessLifecycleOwner`) — algunos
   con variante previa/durante/después (decidido evento por evento en `/speckit-clarify`,
   siempre informativa, sin poder de veto), más 3 consultas bajo demanda (tipos de día,
   cuota configurada, estadísticas del mes). El borrado en cascada de un tipo de día con
   muchos días marcados se comunica una sola vez (vía el evento de tipo eliminado), sin
   inundar de avisos de día individual. Se invirtió respecto al orden originalmente
   listado aquí (este paso iba después de los puntos de extensión de UI) porque no tenía
   una dependencia real hacia adelante: fue verificable en aislado sobre un plugin de
   prueba, sin necesitar ninguna UI nueva. En cambio, los puntos de extensión de UI del
   paso siguiente sí dependen de esto — una sección de configuración que un plugin dibuja
   no puede persistir ni cargar nada real (p. ej. qué `DayType` eligió, la filosofía que
   cerró el paso 7) sin saber cuándo está lista la base de datos o cuándo inicializarse.
   Resolver esto primero evitó construir una UI cosmética en el paso 10 que hubiera que
   reconciliar después con un mecanismo de lifecycle inventado ad-hoc — exactamente el
   tipo de trabajo tirado que el Principio V (No Speculative Complexity) de la
   constitución pide evitar.
10. **Spec: puntos de extensión de UI para plugins** (`specs/008-plugin-ui-extensions/`,
    completa) — le da contenido real a la sección "Plugins" que el paso 4 dejó como
    placeholder, apoyada en los hooks de lifecycle del paso 9. Tres superficies: fila
    de configuración clickeable en el drawer, badge propio superpuesto al marcador de
    calendario de un día, y tarjeta propia en la pantalla principal — las tres
    disponibles para plugins internos y externos por igual, salvo la vía de
    configuración: un plugin interno trae su propia Activity real
    (`PluginManifest.ActivityDeclaration`, scaffolding sin usar desde antes del paso 8);
    un plugin externo no puede (restricción real de Android: una Activity debe estar
    declarada de antemano en un manifest instalado, algo que un `.apk` cargado por
    reflection nunca tiene), así que declara un esquema de campos que una pantalla
    genérica de la app renderiza. Los badges/tarjetas, en cambio, no tienen esa
    restricción (son `View`s/`Drawable`s normales, sin registro en el manifest), así que
    el mismo mecanismo sirve para ambos sin código adicional. Se agregó además
    `PluginData`, una tabla genérica compartida (`plugin_data`, `MIGRATION_4_5`) para que
    un plugin persista sus propios datos estructurados — necesaria en particular para que
    un badge de calendario sobreviva un reinicio de la app (la persistencia queda
    explícitamente como responsabilidad de cada plugin, no del core).
11. **Spec: migrar detección Wi-Fi y geolocalización a plugins**, sobre la
    infraestructura de los pasos 8–10. (Migrar `WFA_DAY` a plugin interno, mencionado en
    versiones anteriores de este paso, se descartó: `specs/005-configurable-day-types/`
    ya le permite al usuario recrearlo como tipo de día custom, sin necesitar lógica de
    plugin — ver fila `WFA_DAY` del inventario de migración arriba.) Las dos estrategias
    hoy están acopladas en un único `DetectionStrategyManager` y comparten un
    `DetectionWorker`/`DetectionRunner` que, desde `specs/001-day-model-refactor/`, ya no
    persiste ningún `Day` (pausado a propósito). Se parte en 3 specs, en este orden:
    - **11a+11c-i** — base común de "plugin de detección" (cómo un plugin programa su
      propio chequeo periódico, en vez de depender del `DetectionWorker` compartido;
      cómo elige qué `DayType` marcar al detectar, vía `PluginContext.getDayTypes()` del
      paso 9; cómo persiste su propio historial de detecciones vía `PluginData` del
      paso 10) + gestión de geofences (UI para crear un geofence por centro+radio con un
      botón "usar ubicación actual", sin mapa en esta versión; guardado como
      `PluginData`; soporta más de un geofence).
    - **11c-ii** — plugin de Geolocalización propiamente dicho, sobre 11a+11c-i: evalúa
      la ubicación contra todos los geofences guardados, con un toggle propio
      (preguntar confirmación antes de marcar vs. marcar directo). Limpia su propia
      parte del código viejo (`GeoFencingDetectionStrategy`, la entrada de geo en
      `DetectionStrategyManager`) — el Wi-Fi que queda ahí adentro sigue funcionando con
      el sistema viejo hasta el próximo paso.
    - **11b** — plugin de Wi-Fi, al final: recupera su propia pantalla de configuración
      de SSID (`PluginManifest.ActivityDeclaration`, paso 10), mismo toggle
      confirmar/automático que 11c-ii, y hace la limpieza final de lo que quede de
      `DetectionStrategyManager`/`DetectionWorker`/`DetectionRunner` — ya nada más los
      necesita.
