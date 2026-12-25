# ADR 0002 — SurfaceView en MVP y OpenGL ES 3.x por fases

- **Estado:** Aceptado
- **Fecha:** 2026-12-25

## Contexto

El consumo energético y térmico en exteriores es crítico. Introducir un pipeline GPU completo (y especialmente Vulkan) desde el MVP encarece el desarrollo, aumenta la latencia y eleva el consumo de batería incluso cuando solo se necesitan el marco FOV y métricas DoF.

## Decisión

- **Fase 1 (MVP):** `SurfaceView` directo (compuesto por hardware) con overlays en Compose Canvas.
- **v1.0:** pipeline OpenGL ES 3.x para focus peaking, zebras y false color.
- **v2.0:** shader bokeh half-res (`≤ 8 ms` GPU). Vulkan solo se evaluará si el profiling demuestra un cuello de botella real en GL ES.

## Consecuencias

- Menor consumo térmico/batería y menor tiempo hasta el MVP.
- Separación limpia entre el cálculo óptico (`:core:optics`) y la capa de renderizado (`:render:gl`).
