# Guía de Contribución — Scene Capture

¡Gracias por contribuir a Scene Capture! Hay dos rutas de contribución según el directorio que modifiques:

## 1. Datos y esquemas del catálogo (`catalog/**`) — DCO

Para no frenar las contribuciones comunitarias de cámaras, lentes, adaptadores y perfiles de calibración, **`catalog/` NO requiere CLA**. En su lugar usamos **Developer Certificate of Origin (DCO)**:

- Añade `Signed-off-by: Tu Nombre <tu@correo.com>` en cada commit (`git commit -s`).
- Los **esquemas y herramientas** (`catalog/schema/`, `catalog/tools/`) se publican bajo **Apache-2.0**.
- Los **datos** (`catalog/data/`) se publican bajo **CC BY-SA 4.0**.

### Requisitos obligatorios para añadir o editar cámaras/lentes

1. **Una entidad por archivo**, en `catalog/data/<categoria>/<marca>/<slug>.json`.
2. El campo `id` debe coincidir con la ruta (`<marca>.<slug>` en minúsculas).
3. Incluye al menos **una fuente oficial `https://`** verificable en `meta.sources` con la fecha de consulta (`YYYY-MM-DD`).
4. Usa `verification: "community"` en Pull Requests iniciales. Los maintainers lo promueven a `verified` o `manufacturer` tras comprobarlo.
5. No inventes datos que el fabricante no publique (por ejemplo, si un objetivo usa obturador central sin conteo de palas declarado, deja `apertureBlades: null`).
6. Ejecuta localmente antes de abrir PR:

```bash
cd catalog/tools
npm install
npm test
npm run validate
```

## 2. Código de la aplicación y librerías (fuera de `catalog/**`) — CLA

Toda contribución de código bajo `:app`, `:camera`, `:core`, etc. se distribuye bajo **GPL-3.0-or-later** y requiere firmar el **CLA ligero** antes de hacer merge:

- Personas físicas: [legal/ICLA.md](legal/ICLA.md)
- Empresas / empleadores: [legal/CCLA.md](legal/CCLA.md)

El CLA es una **concesión de licencia, no una cesión de copyright**, e incluye una promesa pública de que tu contribución seguirá siempre disponible bajo una licencia OSI copyleft.

### Checks antes de enviar un PR de código

```bash
./gradlew :core:optics:test :core:exposure:test :core:catalog:test
./gradlew :app:assembleFossDebug :app:assembleFullDebug :app:lintFossDebug
```

## Convenciones de estilo

- Respeta `.editorconfig` (UTF-8, LF, 4 espacios en Kotlin/XML, 2 espacios en JSON/YAML/JS/MD).
- No introduzcas dependencias propietarias en el flavor `foss`.
- No añadas permiso `INTERNET` ni telemetría sin un RFC aprobado.
- Commits claros en formato Conventional Commits (`feat(optics): ...`, `fix(hal): ...`, `data(catalog): ...`).

## Cambios mayores

Los cambios incompatibles del esquema del catálogo, nuevos módulos arquitectónicos o ajustes de licencia requieren un documento RFC en `rfcs/` antes de la implementación.
