# Catálogo Abierto — Scene Capture

Este directorio es autocontenido para poder separarse en un repositorio independiente (`scene-capture-catalog`) mediante `git subtree split --prefix=catalog`.

## Licencias

- **Esquemas y validador** (`schema/`, `tools/`): [Apache-2.0](LICENSE-SCHEMA)
- **Datos** (`data/`): [CC BY-SA 4.0](LICENSE-DATA)

## Estructura

```text
catalog/
  schema/v1/        # JSON Schema Draft 2020-12
  data/             # 1 entidad por archivo: <categoria>/<marca>/<slug>.json
    mounts/
    cameras/
    lenses/
    adapters/
    calibration/phones/
  tools/            # Validador ajv + reglas semánticas + tests
```

## Validación local

```bash
cd catalog/tools
npm install
npm test
npm run validate
```

Las contribuciones al catálogo usan **DCO** (`git commit -s`), no CLA. Cada archivo debe incluir al menos una URL oficial `https://` en `meta.sources`.
