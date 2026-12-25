# Gobernanza — Scene Capture

## Principios

1. **Transparencia técnica:** las decisiones de arquitectura se documentan como ADRs en `docs/adr/` y los cambios mayores pasan por RFC.
2. **Datos verificables:** ningún parámetro óptico entra en `catalog/data/` sin fuente pública (`meta.sources`).
3. **Respeto a los usuarios de campo:** operación offline-first, sin telemetría encubierta y con soporte de primera clase para compilaciones FOSS.

## Modelo de decisión por fases

### Fase 0 a v1.0 — BDFL + Maintainers

- El fundador del proyecto actúa como líder técnico final (*BDFL*) apoyado por maintainers asignados en `MAINTAINERS.md` y `.github/CODEOWNERS`.
- Los PRs ordinarios requieren revisión del owner del área (`optics`, `camera`, `catalog` por marca) y CI en verde.
- Las discrepancias técnicas se resuelven por consenso; en caso de empate, el BDFL documenta la decisión y su motivo.

### v2.0+ — Comité Técnico Directivo (TSC)

Al alcanzar estabilidad v2.0 y tracción B2B, el proyecto transicionará hacia un **Technical Steering Committee (TSC)** compuesto por:

- Asientos electos por contribuidores activos de la comunidad.
- Asientos designados para representantes de patrocinadores/clientes B2B (con tope minoritario para evitar captura corporativa).
- Decisiones por **consenso perezoso**; si se solicita votación formal, se aprueba por mayoría simple (o 2/3 para cambios de licencia o gobernanza).

## Proceso RFC

Se requiere RFC para:

- Cambios incompatibles (*major*) del esquema JSON del catálogo (`catalog/schema/v1` → `v2`).
- Nuevos permisos Android sensibles (especialmente `INTERNET`, ubicación o almacenamiento).
- Inclusión de modelos de ML o dependencias nativas con impacto en licencia o tamaño del APK.
- Cambios en licencias o en la política de marcas.

## Versionado y lanzamientos

- **App Android:** Semantic Versioning (`MAJOR.MINOR.PATCH`).
- **Esquemas JSON:** Semantic Versioning (`v1`, `v2`). La app debe soportar la versión `N` y `N-1`.
- **Datos del catálogo:** Calendar Versioning (`YYYY.MM`), con paquetes firmados ed25519 en v1.0+.
- **Objetivo F-Droid:** builds reproducibles y artefactos firmados para el flavor `foss`.
