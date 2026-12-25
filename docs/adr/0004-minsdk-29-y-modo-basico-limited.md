# ADR 0004 — `minSdk 29` y modo básico para dispositivos `LIMITED`

- **Estado:** Aceptado
- **Fecha:** 2026-12-25

## Contexto

APIs esenciales como `PowerManager.addThermalStatusListener`, `CameraDevice.isSessionConfigurationSupported` y `LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID` aparecen en Android 10 (API 29). Además, varios teléfonos de gama media-alta reportan nivel Camera2 `LIMITED` (valor `0`), no `FULL` (`1`) ni `LEVEL_3` (`3`).

## Decisión

- Fijar **`minSdk = 29`**, `compileSdk = 36`, `targetSdk = 36`.
- Soportar completamente dispositivos **`FULL` y `LEVEL_3`**.
- Ofrecer un **Modo Básico** transparente para dispositivos **`LIMITED`**: cálculo de FOV/DoF y exposímetro aproximado, indicando claramente que no se garantiza bloqueo físico ni control manual completo.

## Consecuencias

- Cobertura práctica de dispositivos modernos y degradación honesta en lugar de bloqueos innecesarios.
