# Arquitectura Técnica — Scene Capture

## 1. Visión general

Scene Capture es una aplicación Android **offline-first** que combina cálculos ópticos deterministas, control físico de cámara vía **Camera2 API**, visión computacional local (v1.0) y renderizado acelerado por GPU (v1.0/v2.0) bajo un presupuesto estricto de batería y temperatura.

## 2. Diagrama de módulos Gradle

```mermaid
graph TD
  app[":app — Compose UI, sabores foss/full, AppContainer"]
  camHal[":camera:hal — Camera2, LensProber, cascada de bloqueo físico"]
  optics[":core:optics — FOV, DoF, CoC, equivalencias (JVM puro)"]
  exposure[":core:exposure — EV100, solver A/S/P, calibración OLS (JVM puro)"]
  catalog[":core:catalog — modelos v1, RFC 7396, compatibilidad (JVM puro)"]
  data[":core:data — Room + DataStore (Fase 1 MVP)"]
  thermal[":core:thermal — gobernador térmico/batería (Fase 1 MVP)"]
  astro[":core:astro — posición solar NOAA (v1.0)"]
  vision[":vision — MediaPipe Tasks / LiteRT GPU delegate (v1.0)"]
  render[":render:gl — OpenGL ES 3.x peaking/zebras/bokeh (v1.0/v2.0)"]

  app --> camHal & optics & exposure & catalog
  app -.MVP.-> data & thermal
  app -.v1.0+.-> vision & render & astro
```

Los núcleos de cálculo (`:core:optics`, `:core:exposure`, `:core:catalog`, futuro `:core:astro`) son **Kotlin/JVM puro**, sin dependencias de Android: se prueban en milisegundos con JUnit y permiten reutilización futura (CLI, escritorio o KMP).

## 3. Pipeline en tiempo de ejecución (MVP → v2.0)

- **Fase 0 (actual):** sondeo Camera2 (`LensProber`), catálogo real compilado desde `catalog/data/` hacia `assets/catalog-bundle.json`, calculadora óptica/DoF/exposición en Compose y comparación teórica contra los lentes físicos del dispositivo.
- **Fase 1 (MVP):** `SurfaceView` directo (compuesto por hardware, consumo mínimo) + overlays en Compose Canvas. Un `HandlerThread` dedicado para Camera2 y `TotalCaptureResult.getPhysicalCameraResults()` alimentando FOV/DoF y exposímetro en vivo.
- **v1.0:** `ImageReader` YUV 640×480 a ≤ 10 fps (`acquireLatestImage`) hacia **MediaPipe Tasks / LiteRT** (Apache-2.0, GPU delegate; NNAPI está deprecado desde Android 15) + pipeline **OpenGL ES 3.x** (`SurfaceTexture` OES) para focus peaking, zebras y false color.
- **v2.0:** bokeh en vivo a media resolución (`≤ 8 ms` GPU) priorizando: `DEPTH16`/ToF → profundidad monocular LiteRT → ARCore Depth (solo flavor `full`, modo experimental). Vulkan solo se evalúa si el profiling lo justifica.

## 4. Camera2: sondeo y bloqueo físico en cascada

1. **Sondeo sin tablas fijas por modelo:** `LensProber` lee `REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA`, `physicalCameraIds`, `SENSOR_INFO_PHYSICAL_SIZE` escalado por `SENSOR_INFO_ACTIVE_ARRAY_SIZE / SENSOR_INFO_PIXEL_ARRAY_SIZE`, `LENS_INFO_AVAILABLE_FOCAL_LENGTHS`, `LENS_INFO_AVAILABLE_APERTURES`, `LENS_INFO_MINIMUM_FOCUS_DISTANCE`, `LENS_INFO_FOCUS_DISTANCE_CALIBRATION` y rangos ISO/exposición.
2. **Clasificación explícita del nivel de hardware:** `LIMITED=0`, `FULL=1`, `LEGACY=2`, `LEVEL_3=3` **no son ordinales**. Se evalúan por valor exacto.
3. **Estrategia de bloqueo en cascada (MVP):**
   - `PHYSICAL_STREAM_ON_LOGICAL`: `OutputConfiguration.setPhysicalCameraId(id)` validado con `isSessionConfigurationSupported`.
   - `DIRECT_PHYSICAL_CAMERA_ID`: abrir el ID físico directamente si el OEM lo expone en `cameraIdList`.
   - `ZOOM_RATIO_WATCHDOG_FALLBACK`: cámara lógica con `CONTROL_ZOOM_RATIO` fijo vigilando `LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID`; si el SO cambia de lente, la UI avisa **"lente no bloqueado, cálculos pausados"**.

## 5. Almacenamiento

- **Catálogo comunitario:** bundle JSON de solo lectura en `assets/catalog-bundle.json`, generado automáticamente por la tarea Gradle `:app:generateCatalogAsset` desde `catalog/data/**/*.json`.
- **Perfiles locales (MVP):** Room con columna JSON + columnas indexadas (`id`, `brand`, `model`, `kind`, `schemaVersion`), combinados mediante `JsonMergePatch` (RFC 7396) cuando un perfil `user.*` declara `basedOn`.
- **Export/Import:** archivos `.scbundle.json` validados contra `user-bundle.schema.json`.
