# Roadmap por Fases — Scene Capture

Estimación referencial con 2 desarrolladores Android, 1 especialista CV/gráficos a media jornada y 1 maintainer comunitario a tiempo parcial.

| Fase | Duración est. | Alcance principal | Criterio de salida |
|---|---|---|---|
| **Fase 0 — Fundaciones** | ~4 semanas | Gobernanza, licencias, CLA/DCO, esquema JSON v1, validador `ajv`, catálogo semilla (**incl. Canon EOS R100 + RF-S 18-45mm**), `:core:optics`, `:core:exposure`, `:core:catalog`, `LensProber`, app Compose `foss`/`full` | CI en verde, vectores ópticos ±0,1 %, `catalog/data` 0 errores, APKs `foss` y `full` compilando sin `INTERNET` |
| **Fase 1 — MVP** | ~12 semanas | Bloqueo de lente físico en cascada, marco FOV sobre `SurfaceView`, aviso `HardwareFovExceeded`, métricas DoF en vivo, exposímetro directo, nivel y guías, CRUD local + Room + kits, `:core:thermal` | Batería ≤ 10 %/30 min, térmico ≤ `LIGHT` a 20 min, error FOV ≤ 2 % contra tablero, prueba cerrada Play + F-Droid |
| **v1.0** | ~16 semanas | Visión local (MediaPipe/LiteRT GPU delegate), guía de posición y plano, dirección/calidad de luz + sol (`:core:astro`), exposímetro calibrado con asistente OLS, GL ES (peaking, zebras, false color), `.scbundle.json`, actualizaciones firmadas ed25519 opcionales, accesibilidad | Batería ≤ 14 %/30 min con visión, error calibrado ≤ 1/3 EV en 95 % de muestras, crash-free ≥ 99,5 % |
| **v2.0** | ~20 semanas | Previsualización de bokeh GPU (DEPTH16 → monocular → ARCore experimental en `full`), palas y anamórfico, evaluación de Vulkan, MDM (managed configurations), paquetes firmados para flotas, servidor de sincronización opcional (AGPLv3) | Bokeh ≤ 8 ms GPU half-res, degradación térmica automática verificada |

## Matriz de dispositivos objetivo

Se valida el nivel Camera2 real ejecutando la pestaña **Sondeo Camera2** (sin asumir por marca):

- 1 Google Pixel Pro reciente (`LEVEL_3` esperado)
- 1 Samsung Galaxy S Ultra (`FULL` / `LEVEL_3` esperado)
- 1 Samsung Galaxy A gama media-alta (caso **Modo Básico `LIMITED`**)
- 1 Xiaomi / OnePlus gama media-alta
- 1 Motorola gama media-alta
