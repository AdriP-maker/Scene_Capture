# ADR 0001 — Camera2 directo sobre CameraX

- **Estado:** Aceptado
- **Fecha:** 2026-12-25

## Contexto

Scene Capture necesita bloquear un sensor físico concreto dentro de una cámara lógica (`REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA`), leer metadatos reales por cámara física (`TotalCaptureResult.getPhysicalCameraResults()`), controlar manualmente exposición/enfoque y consultar `LENS_INFO_FOCUS_DISTANCE_CALIBRATION` sin depender de las heurísticas automáticas del sistema.

## Decisión

Usar **Camera2 API** directamente en el módulo `:camera:hal`, con estrategia de bloqueo físico en cascada (`PHYSICAL_STREAM_ON_LOGICAL` → `DIRECT_PHYSICAL_CAMERA_ID` → `ZOOM_RATIO_WATCHDOG_FALLBACK`).

## Consecuencias

- **Positivas:** control determinista de lente físico, acceso íntegro a `CameraCharacteristics` y `CaptureResult` por sensor.
- **Negativas:** mayor complejidad de implementación y pruebas frente a CameraX (mitigado aislando la HAL en `:camera:hal` y manteniendo la UI desacoplada vía `StateFlow`).
