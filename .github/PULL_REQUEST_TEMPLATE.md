## Resumen

Describe brevemente qué cambia y por qué.

## Tipo de cambio

- [ ] Código de app / librería (GPL-3.0-or-later → requiere **CLA**)
- [ ] Esquema o validador del catálogo (`catalog/schema`, `catalog/tools` → Apache-2.0, **DCO**)
- [ ] Datos del catálogo (`catalog/data` → CC BY-SA 4.0, **DCO**)
- [ ] Documentación / ADR

## Checklist

- [ ] Si es código: he firmado el ICLA/CCLA.
- [ ] Si es `catalog/**`: los commits llevan `Signed-off-by:` (DCO) y cada archivo nuevo incluye al menos una URL `https://` oficial en `meta.sources`.
- [ ] Si es catálogo: `cd catalog/tools && npm test && npm run validate` pasa sin errores.
- [ ] Si es código Android/JVM: `./gradlew :core:optics:test :core:exposure:test :core:catalog:test` pasa.
- [ ] No se añadió el permiso `INTERNET` ni dependencias propietarias al flavor `foss`.
