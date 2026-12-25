# ADR 0003 — Flavors `foss` y `full` sin Google Play Services en el núcleo

- **Estado:** Aceptado
- **Fecha:** 2026-12-25

## Contexto

La distribución en F-Droid exige builds 100 % libres sin binarios propietarios (Google Play Services, ML Kit, ARCore). Sin embargo, en v2.0 algunos usuarios podrían querer experimentar con ARCore Depth.

## Decisión

- Definir dos flavors en la dimensión `distribution`:
  - **`foss`** (`applicationIdSuffix = ".foss"`): distribución por defecto, cero dependencias propietarias, `ALLOW_PROPRIETARY_DEPTH = false`.
  - **`full`**: reserva la integración opcional experimental de ARCore Depth en v2.0 (`ALLOW_PROPRIETARY_DEPTH = true`).
- Usar **MediaPipe Tasks / LiteRT (Apache-2.0)** y `LocationManager` estándar del sistema en lugar de ML Kit o Fused Location.

## Consecuencias

- Elegibilidad limpia para F-Droid y builds reproducibles.
- Independencia de Google Play Services en dispositivos Android sin GMS.
