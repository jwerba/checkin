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

## Sistema de marcas del calendario — cerrado (specs/005-configurable-day-types/)

Reemplaza la primera versión de esta sección (disco + badge + anillo, ver
historial de git), cerrada antes de que `specs/005-configurable-day-types/`
resolviera que ningún tipo de día tiene sentido con `countsAsPresent() ==
false` — esa spec eliminó el concepto por completo, así que la distinción
"disco relleno vs. contorno punteado" que codificaba esa semántica ya no
aplica a nada real.

Marca unificada, sin excepciones por tipo: **círculo relleno en `primary` +
el ícono del tipo de día centrado adentro, tintado `on_primary`** (o, si el
ícono es una imagen subida por el usuario, la imagen recortada en círculo tal
cual, a color). Office, Holiday y cualquier tipo custom se ven con el mismo
lenguaje visual — no hay ninguna capa ni tratamiento reservado para un tipo
en particular. Mockup de referencia (aprobado, incluye la pantalla "Tipos de
día" y el picker de marcado dinámico):
`https://claude.ai/code/artifact/50e5d9ca-8abb-4c05-8036-0672b967fc79`.

**Presets de ícono** ya implementados (`res/drawable/ic_day_type_preset_*.xml`,
traducción 1:1 de los símbolos del mockup): Office (edificio con ventanas),
Holiday (bandera), Viaje (avión inclinado con estela), Vacaciones (sombrilla
de playa apaisada), Trabajo remoto/WFA (laptop). El usuario puede además subir
su propia imagen como ícono de un tipo custom (ver `specs/005-configurable-day-types/data-model.md`,
esquema `iconRef`).

**Implicación para la spec de plugins** (hoja de ruta de
`architecture-vision.md`): ya no hay "badge que un plugin declara" — un
plugin va a *elegir* uno de los `DayType` ya existentes (core o custom) desde
su propia configuración, no a definir un ícono ni un tipo nuevo. El contrato
`specs/001-day-model-refactor/contracts/day-type-registration.md` que
diseñaba un `register()` para que un plugin definiera su tipo queda superado
por este cambio de filosofía (ver nota al inicio de ese archivo).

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
