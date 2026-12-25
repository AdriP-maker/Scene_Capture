# ADR 0005 — Monorepo inicial con `catalog/` autocontenido y separable

- **Estado:** Aceptado
- **Fecha:** 2026-12-25

## Contexto

Separar el catálogo en un segundo repositorio desde el día 0 ralentiza el desarrollo inicial, pero mantenerlo acoplado complica futuras contribuciones comunitarias solo de datos y el uso externo del estándar JSON.

## Decisión

Iniciar como **monorepo** manteniendo `catalog/` totalmente autocontenido (`LICENSE-DATA`, `LICENSE-SCHEMA`, `schema/v1/`, `data/`, `tools/`), de modo que pueda extraerse limpiamente con `git subtree split --prefix=catalog` en un repositorio `scene-capture-catalog` antes del lanzamiento público.

## Consecuencias

- Iteración atómica esquema + validador + tests Kotlin en Fase 0.
- Migración sin fricción a repositorio independiente cuando crezca la comunidad.
