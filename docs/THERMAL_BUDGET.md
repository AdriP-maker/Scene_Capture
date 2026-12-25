# Presupuesto Térmico y de Batería — Scene Capture

Una aplicación de fotografía de campo pierde utilidad si sobrecalienta el teléfono o agota la batería antes de terminar la sesión. Desde la Fase 1 (MVP), el módulo `:core:thermal` gobernará dinámicamente el coste de cada subsistema.

## 1. Máquina de estados (histéresis de 30 s al recuperar)

| Estado térmico (`PowerManager` API 29+) | Acción del gobernador |
|---|---|
| `Nominal` | Preview 30 fps (1080p), visión 10 fps (v1.0), bokeh half-res (v2.0) |
| `Light` (o `thermalHeadroom > 0.7`) | Reduce visión a 5 fps |
| `Moderate` | Apaga bokeh, baja preview a 24 fps (`AE_TARGET_FPS_RANGE`) |
| `Severe` | Apaga visión y shaders pesados; mantiene métricas DoF/EV y marco FOV |
| `Critical` | Pausa la sesión de cámara con aviso visible hasta enfriar |

## 2. Presupuestos objetivo (25 °C ambiente, brillo 50 %)

| Fase | Batería / 30 min | Estado térmico a los 20 min | Latencia overlay |
|---|---|---|---|
| **MVP (Fase 1)** | ≤ 10 % | ≤ `LIGHT` | ≤ 1 frame |
| **v1.0 (visión on)** | ≤ 14 % | ≤ `LIGHT` | ≤ 2 frames |
| **v2.0 (bokeh on)** | ≤ 20 % | ≤ `MODERATE` (con degradación automática) | ≤ 3 frames |

## 3. Reglas invariantes de eficiencia

- Preview limitada a ≤ 1080p; `SurfaceView` directo en el MVP (sin GL innecesario).
- Stream de análisis YUV limitado a 640×480 con `acquireLatestImage` (descarta frames atrasados).
- Pausar cámara y sensores inmediatamente en `onPause`.
- Sin AF continuo cuando el usuario fija distancia manual.
- Verificación obligatoria con **Perfetto**, `dumpsys thermalservice` y Android Macrobenchmark antes de cada release mayor.
