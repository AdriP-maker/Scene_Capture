# Esquema del Catálogo Abierto v1 — Scene Capture

Los esquemas oficiales están en `catalog/schema/v1/` (JSON Schema **Draft 2020-12**) bajo licencia **Apache-2.0**. Los datos de ejemplo y la base comunitaria viven en `catalog/data/` bajo **CC BY-SA 4.0**.

## 1. Archivos y convenciones

- **Una entidad por archivo.**
- **Identificador y ruta acoplados:** `catalog/data/<categoria>/<marca>/<slug>.json` corresponde exactamente a `id = "<marca>.<slug>"` en minúsculas.
- **Unidades explícitas en los nombres:** `Mm`, `M`, `S`, `Deg`, `Ev`, `Px`.
- **`schemaVersion: 1`** obligatorio en todos los archivos.
- **`meta.sources`** obligatorio con al menos una URL `https://` y fecha `YYYY-MM-DD`.

| Esquema | `kind` | Descripción |
|---|---|---|
| `common.schema.json` | — | Tipos compartidos (`id`, `userId`, `positiveMm`, `sensorFormat`, `source`, `meta`) |
| `mount.schema.json` | `mount` | Montura física (`flangeDistanceMm`, `throatDiameterMm`) |
| `camera.schema.json` | `camera` | Cuerpo, sensor, `cropModes`, rangos ISO/obturación, paso EV, IBIS |
| `lens.schema.json` | `lens` | Monturas compatibles, cobertura, proyección, focal, `maxAperture` fija o variable, palas |
| `adapter.schema.json` | `adapter` | Adaptador mecánico, electrónico, reductor focal o teleconversor (`opticalFactor`) |
| `phone-calibration.schema.json` | `phone-calibration` | Firma de lente físico + regresión EV + calibración opcional FOV/enfoque |
| `camera-exposure-profile.schema.json` | `camera-exposure-profile` | Offsets de ISO real por cuerpo |
| `user-bundle.schema.json` | `user-bundle` | Export/import `.scbundle.json` con entidades `user.*` (`basedOn` + `overrides`) y kits |

## 2. Validación semántica (`catalog/tools/validate.mjs`)

Además del JSON Schema 2020-12 (`ajv`), el validador garantiza:

1. `id` único globalmente y coherente con la ruta del archivo.
2. Integridad referencial: `camera.mount`, `lens.mounts[]`, `adapter.lensMount` y `adapter.bodyMount` existen en `catalog/data/mounts/`.
3. `focalLengthMm.min <= focalLengthMm.max`; `prime` implica `min === max`, `zoom` implica `min < max`.
4. En `maxAperture` variable (array de `{ focalMm, fNumber }`): ordenado ascendente por `focalMm`, empezando en `focalLengthMm.min` y terminando en `focalLengthMm.max`.
5. Coherencia entre `sensor.format` y la diagonal del sensor en mm (`aps-c` ∈ `[26.0, 29.5]`, `full-frame` ∈ `[42.5, 44.0]`, etc.).
6. Al menos una fuente `https://` en `meta.sources` para datos comunitarios.

## 3. Interpolación logarítmica de apertura variable

En zooms de apertura variable (como `canon.rf-s-18-45mm-f4.5-6.3-is-stm`), el módulo `:core:catalog` interpola el número f en escala logarítmica ($\log_2 N$) respecto a $\log_2 f$ para reflejar mejor el comportamiento en pasos EV entre extremos focales.

## 4. Versionado

- **Esquema:** SemVer (`v1`, `v2`). Un cambio *major* exige RFC y soporte retrocompatible `N` / `N-1` en la app.
- **Datos:** CalVer (`YYYY.MM`).

## 5. Perfiles locales y JSON Merge Patch (RFC 7396)

Las personalizaciones locales usan el prefijo reservado `user.`. Si una entidad define `basedOn` (por ejemplo, `"canon.eos-r100"`), el campo `overrides` aplica un **RFC 7396 JSON Merge Patch** sobre el registro base del catálogo sin duplicar ni alterar los datos comunitarios.
