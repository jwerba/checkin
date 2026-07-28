# Layout general de UI/UX (objetivo)

Este documento define la estructura de pantallas y secciones hacia la que evoluciona
la UI de Checkin, reemplazando el scaffolding sin terminar del template de Android
Studio (nav drawer con ítems muertos, `SettingsActivity` con secciones no conectadas,
FAB sin función, etc. — ver el relevamiento del estado actual en el historial de
diseño de este proyecto).

Como `docs/architecture-vision.md`, este documento es referencia estable para las
specs futuras, no una spec ejecutable en sí misma.

## Identidad visual (paleta y logo) — cerrada

Explorada en paralelo a `specs/002-home-drawer-ui/` y `specs/003-configurable-quota/`
(cuatro paletas y cuatro conceptos de isotipo evaluados lado a lado); esta es la
combinación elegida y cerrada, pendiente de implementación real en el código (paso 6
de la hoja de ruta de `architecture-vision.md`). Referencia visual completa —
mockups de Home/drawer/General/Plugins y el ícono adaptativo en sus 4 máscaras —
en el artifact `https://claude.ai/code/artifact/be3a9858-345b-4fea-a0f7-97b8b6039c08`.

**Paleta — "Slate & Amber"** (azul pizarra + acento ámbar; reemplaza el sage verde
de las iteraciones anteriores de este documento):

| Token | Claro | Oscuro | Uso |
|---|---|---|---|
| `primary` | `#3B4B6B` | `#AAB9DA` | calendario (días de oficina), botones principales, logo |
| `on_primary` | `#FFFFFF` | `#0E1930` | texto/ícono sobre `primary` |
| `primary_container` | `#DCE3F0` | `#2B3550` | header del drawer |
| `on_primary_container` | `#0E1930` | `#DCE3F0` | texto sobre el header del drawer |
| `attention` (días faltantes) | `#B5651D` | `#F0A868` | número de "días faltantes" en Home |
| `on_attention` | `#FFFFFF` | `#3A1F00` | — |
| `surface_variant` | `#E7E9F0` | `#282B35` | tarjetas de stats |
| `outline` | `#C9CDD6` | `#3A3F4C` | separadores, bordes |

No se define un `secondary`/tipo WFA todavía porque WFA no es un tipo del núcleo hoy
(ver inventario de migración en `architecture-vision.md`) — si un futuro plugin lo
reintroduce (paso 10), ese plugin resuelve su propio color, no el tema base.

**Isotipo — "Presence Pin"**: un pin de ubicación con un ícono de oficina/ventanas
adentro ("estoy acá, en la oficina") — conecta directamente con la futura detección
Wi-Fi/geo (paso 10). Reemplaza el logo genérico "C" del header del drawer y el
`@mipmap/ic_launcher` actual (un ícono placeholder del template de Android Studio,
sin relación con la app; nota aparte: `AndroidManifest.xml` hoy además apunta
`android:icon` a `@mipmap/here_icon`, otro leftover del template, no a `ic_launcher`
— a corregir en la implementación).

**Ícono de app**: se implementa como *Adaptive Icon* real (`mipmap-anydpi-v26/
ic_launcher.xml` con capas `background`/`foreground`), no como PNG plano — el pin
vive dentro de la zona segura de 66dp sobre un lienzo de 108dp para no recortarse en
ninguna máscara de launcher (círculo, squircle, cuadrado redondeado, teardrop).

## Sistema de marcas del calendario (extensible para plugins) — cerrado

Explorado para responder si el calendario admite que un plugin agregue su propio
tipo de día sin necesitar un color exclusivo (con solo 5-6 tonos distinguibles en
una paleta, ese enfoque no escala, y depender solo del color excluye a usuarios con
daltonismo). Referencia visual completa, incluyendo una alternativa evaluada y
descartada y una prueba de estrés con 5 tipos de día juntos en un mes real:
`https://claude.ai/code/artifact/7b20f7dd-2996-45a0-b55e-9308785cd86f`.

Cerrado con una marca de día compuesta por 3 capas independientes:

- **Disco**: relleno en `primary` = cuenta como presente (mismo tono para todos los
  tipos que cuentan, incluido `OfficeDay`); solo contorno punteado = no cuenta
  (patrón que ya usa `HolidayDay` hoy). Es la única capa con carga semántica de
  color, y deliberadamente no crece con cada tipo nuevo.
- **Badge**: ícono de 15-18dp en la esquina inferior derecha del disco — la capa
  que un tipo de día (core o de un futuro plugin) declara para diferenciarse. Sin
  límite práctico de cuántos badges distintos puede haber, a diferencia de los
  colores. Tiene precedente directo en el check de "oficina verificada" del
  mockup original de este documento.
- **Anillo**: reservado para estado transitorio (hoy: "es hoy"), no para tipo de
  día — evita que colisione con el badge.

**Íconos de badge de referencia** para los tres tipos evaluados (ejemplos para
cuando existan como plugins — no implica construirlos ahora, ver
`docs/architecture-vision.md` paso 9):

| Tipo de día | Badge elegido | Por qué |
|---|---|---|
| Vacaciones | Sol | Legible incluso a tamaño de badge; no compite con otros conceptos. |
| Viaje de trabajo (paga la empresa) | Avión | Comunica "viaje"; reservado exclusivamente para el viaje pagado por la empresa. |
| Work From Anywhere (viaje no pagado por la empresa) | Laptop | Comunica "trabajo remoto" en vez de "viaje" — deliberadamente distinto del avión para no confundirse con el tipo anterior. |

**Implicación para la spec de puntos de extensión de UI para plugins** (paso 8 de
la hoja de ruta de `architecture-vision.md`): cada `Day` type — core o de un
plugin — declara la tupla `(¿cuenta como presente?, ícono de badge opcional)`; el
renderer del calendario compone esa tupla sobre la plantilla del disco sin
necesitar conocer el plugin concreto que la declaró.

## Pantalla principal (Home)

Dos objetivos: mostrar el calendario del mes con los tipos de día marcados, y mostrar
el resumen de cumplimiento de la cuota mensual.

- **Toolbar**: título de la app + ícono de hamburguesa que abre el drawer. No tiene
  ítems de overflow — el antiguo ítem "Settings" desaparece porque el drawer pasa a
  ser el punto de entrada a configuración.
- **Calendario mensual** (`CalendarView`): un ícono/color por `Day` marcado. Tocar un
  día abre el selector de tipo de día existente. Tras `specs/001-day-model-refactor/`,
  ese selector pasa de 5 a 3 opciones fijas (oficina, feriado, borrar marca —
  `DayTypeActivity`). *Nota para la spec de plugins*: una vez que los plugins puedan
  definir sus propios `Day` types, esa pantalla va a tener que construir la grilla
  dinámicamente en vez de tener los tipos fijos.
- **Tarjeta de stats del mes**: dos números únicamente —
  - Días esperados de presencia (2.1).
  - Días faltantes para completar el número esperado (2.3 = 2.1 − 2.2, donde 2.2 es
    la sumatoria de días marcados con `countsAsPresent = true`). El número intermedio
    (2.2) no se muestra en la UI, aunque sigue siendo parte del cálculo.
- **Se elimina**: el `FloatingActionButton` (nunca tuvo `onClick` conectado) y las
  filas de stats "today" y "currentWifi" del layout actual (dead code, nunca se
  pintan en el flujo real).

## Nav drawer (reemplaza a `SettingsActivity`)

El drawer deja de ser un menú de navegación de contenido (Notes/Courses/Share/Send,
todos placeholders del template sin función) y pasa a ser el único punto de entrada a
configuración de la app.

El drawer tiene dos secciones separadas por un divisor — no hay una pantalla
intermedia de "lista de plugins": los plugins se listan directamente en el drawer.

- **Header**: solo el logo de la app. Se elimina el nombre/email placeholder actual,
  que nunca se conecta a un dato real (el método que lo actualizaría,
  `updateSettingsValuesOnSideNav()`, existe pero nunca se llama).
- **Sección 1 — "General"**: un único ítem con el % target de asistencia mensual
  (default inicial 60%, configurable — ver spec de cuota configurable en la hoja de
  ruta de `architecture-vision.md`). Tocarlo abre esa pantalla/fragmento.
- **Divisor.**
- **Sección 2 — plugins detectados/instalados**, listados directamente como filas del
  drawer (no como una pantalla aparte): cada fila muestra el nombre del plugin y un
  switch que activa/desactiva ESE plugin directamente desde el drawer, sin entrar a su
  configuración — mismo patrón que ya usa la app para preferencias booleanas
  (`SwitchPreference` en `pref_notification.xml`/`pref_data_sync.xml`), preferido por
  sobre un chip porque es el control binario estándar de Android/Material Design y no
  requiere texto para comunicar el estado. Tocar el nombre (no el switch) abre la
  pantalla de configuración específica de ESE plugin — son dos áreas táctiles
  distintas en la misma fila. Ejemplos concretos ya identificados:
  - Plugin de detección Wi-Fi → campo de SSID esperado (hoy vive, mal etiquetado como
    "Email", en la vieja pantalla "General" de `SettingsActivity`; se muda acá).
  - Plugin de detección por geolocalización → lat/lng/radio de la geofence
    considerada "oficina" (hoy hardcodeados en `GeoFencingDetectionStrategy`).
- **Se eliminan del drawer**: los ítems Notes/Courses/Share/Send, y no se recrean las
  secciones "Notifications" ni "Data Sync" de la config actual (ninguna de las dos
  está conectada a funcionalidad real hoy).

## Pantallas/ítems que desaparecen por completo

- `SettingsActivity` tal como existe hoy (headers → fragment con General/
  Notifications/Data Sync).
- El ítem "Settings" del menú de overflow del toolbar de `MainActivity`.

## Dependencia con la hoja de ruta de plugins

La sección de plugins del drawer y la pantalla de configuración por-plugin dependen de
que un plugin pueda declarar su propia sección de configuración (premisa funcional ya
listada en `architecture-vision.md`: *"Agregar secciones de configuración a la
aplicación"*). Este layout asume esa capacidad pero no la diseña — eso es el paso 8
de la hoja de ruta (puntos de extensión de UI para plugins).
