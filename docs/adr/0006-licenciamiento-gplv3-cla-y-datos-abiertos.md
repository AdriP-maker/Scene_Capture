# ADR 0006 — Licenciamiento GPLv3 + CLA ligero y datos abiertos bajo DCO

- **Estado:** Aceptado (pendiente revisión legal antes del lanzamiento)
- **Fecha:** 2026-12-25

## Contexto

El proyecto busca un modelo sostenible Open Source B2B (estilo Red Hat) que obligue a devolver mejoras distribuidas de la app, permita ofrecer licenciamiento dual/servicios corporativos y, a la vez, no frene las contribuciones de especificaciones de cámaras y lentes.

## Decisión

- **Código de la app y librerías:** `GPL-3.0-or-later` (`AGPL-3.0-or-later` para eventuales servicios de servidor) con **CLA ligero** (concesión de licencia, no cesión de copyright, con promesa pública de reciprocidad copyleft).
- **Esquemas JSON y validador:** `Apache-2.0` con DCO.
- **Datos del catálogo:** `CC BY-SA 4.0` con DCO.
- **Nombre y logo:** política de marca (`TRADEMARKS.md`) exigiendo *rebranding* en forks redistribuidos.

## Consecuencias

- Maximiza la adopción del formato abierto y las PRs de datos (sin fricción de CLA).
- Protege la sostenibilidad comercial B2B y la integridad de la marca.
