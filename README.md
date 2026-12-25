![Scene Capture — Open Field Optics](branding/logo-horizontal-banner.png)

# Scene Capture

Asistente de campo en tiempo real para fotógrafos y equipos de producción en Android, de código abierto (**GPL-3.0-or-later**), mantenido por **Phoenix Software Solutions** (`sphoenixsoftware@gmail.com`).

Simula el campo de visión (FOV) y la profundidad de campo (DoF) de cuerpos y lentes reales sobre la cámara del teléfono, bloqueando el lente físico apropiado mediante Camera2 API y operando **100 % offline** (sin permiso `INTERNET` ni telemetría en Fase 0 / Fase 1 MVP).

> **Estado actual:** **Fase 1 — MVP implementado.** Incluye gobernanza e identidad visual completa, catálogo abierto v1 (incluyendo **Canon EOS R100 + RF-S 18-45mm F4.5-6.3 IS STM**), gobernador térmico/batería (`:core:thermal`), persistencia local SQLite + DataStore + `.scbundle.json` (`:core:data`), sesión Camera2 en vivo con bloqueo físico en cascada y nivel electrónico (`:camera:hal`), y app Compose bilingüe (`es`/`en`) con 4 pestañas (**Visor**, **Óptica & DoF**, **Exposímetro**, **Equipo**).

## Módulos

| Módulo | Tipo | Responsabilidad |
|---|---|---|
| `:app` | Android App (Compose, flavors `foss`/`full`) | Calculadora óptica & kit + Sondeo de hardware Camera2 |
| `:camera:hal` | Android Library (Camera2) | Sondeo de lentes físicos, clasificación `HardwareSupportTier`, estrategia de bloqueo en cascada |
| `:core:optics` | Kotlin/JVM puro | FOV (rectilíneo/fisheye/anamórfico), crop factor, CoC, hiperfocal, DoF, desenfoque de fondo, difracción, `FrameMapping` |
| `:core:exposure` | Kotlin/JVM puro | EV100 (con `POST_RAW_SENSITIVITY_BOOST`), solver cuantizado A/S/P y calibración lineal OLS con R² |
| `:core:catalog` | Kotlin/JVM puro | Modelos `@Serializable` v1, interpolación logarítmica de apertura variable, JSON Merge Patch (RFC 7396), compatibilidad con adaptadores |
| `catalog/` | Datos abiertos + JSON Schema 2020-12 | Base comunitaria de monturas, cámaras, lentes, adaptadores y calibraciones con validador `ajv` |

## Compatibilidad de hardware (Camera2)

Las constantes de nivel de hardware de Android **no son ordinales** (`LIMITED=0`, `FULL=1`, `LEGACY=2`, `LEVEL_3=3`). Scene Capture las evalúa explícitamente:

- **`LEVEL_3` / `FULL`:** soporte completo (objetivo: bloqueo de lente físico, lectura de exposición por sensor físico y métricas ópticas exactas).
- **`LIMITED` (modo básico):** cálculos FOV/DoF y exposímetro aproximado; no se garantiza el bloqueo de lente físico ni el control manual completo del sensor.
- **`LEGACY` / `EXTERNAL`:** no soportado para asistencia en vivo (la calculadora y el catálogo siguen funcionando sin cámara).

## Requisitos de desarrollo

- **Android Studio / JBR** con JDK 21 o 25 (en Windows: `C:/Program Files/Android/Android Studio/jbr`). El bytecode de salida apunta a **Java 17**.
- **Android SDK:** `compileSdk 36`, `targetSdk 36`, `minSdk 29` (Android 10).
- **Gradle:** Wrapper **9.6.0** + AGP **9.4.1** (Kotlin `2.2.10` integrado en AGP 9).
- **Node.js:** 20+ (para validar `catalog/` con `ajv`).

## Comandos rápidos

### 1. Validar el catálogo abierto

```bash
cd catalog/tools
npm install
npm test
npm run validate
```

### 2. Ejecutar tests unitarios (núcleos JVM + catálogo real)

```bash
./gradlew :core:optics:test :core:exposure:test :core:catalog:test
```

En Windows con JBR de Android Studio:

```powershell
.\gradlew.bat :core:optics:test :core:exposure:test :core:catalog:test -Dorg.gradle.java.home="C:/Program Files/Android/Android Studio/jbr"
```

### 3. Compilar APKs (`foss` y `full`) y Lint

```bash
./gradlew :app:assembleFossDebug :app:assembleFullDebug :app:lintFossDebug
```

El flavor **`foss`** no incluye dependencias propietarias (apto para F-Droid). El flavor **`full`** queda reservado para integraciones opcionales futuras (p. ej. ARCore Depth en v2.0).

## Licenciamiento y modelo B2B

| Componente | Licencia | Contribución |
|---|---|---|
| App Android y módulos de código | [GPL-3.0-or-later](LICENSE) | CLA ligero (`legal/ICLA.md`, `legal/CCLA.md`) |
| Servicios de servidor (v2.0, si se añaden) | AGPL-3.0-or-later | CLA ligero |
| Esquemas JSON y validador (`catalog/schema`, `catalog/tools`) | [Apache-2.0](catalog/LICENSE-SCHEMA) | DCO (`Signed-off-by`) |
| Datos del catálogo (`catalog/data`) | [CC BY-SA 4.0](catalog/LICENSE-DATA) | DCO (`Signed-off-by`) |
| Nombre y logotipo | Marca registrada ([TRADEMARKS.md](TRADEMARKS.md)) | — |

Para servicios comerciales B2B (soporte con SLA, calibración certificada de flotas, paquetes de catálogo privado, MDM, integraciones y licencia dual), consulta [docs/BUSINESS_B2B.md](docs/BUSINESS_B2B.md).

## Documentación

- [Arquitectura técnica](docs/ARCHITECTURE.md)
- [Matemáticas ópticas](docs/OPTICS_MATH.md)
- [Esquema del catálogo v1](docs/CATALOG_SCHEMA.md)
- [Presupuesto térmico y de batería](docs/THERMAL_BUDGET.md)
- [Roadmap por fases](docs/ROADMAP.md)
- [Modelo de negocio B2B](docs/BUSINESS_B2B.md)
- [ADRs](docs/adr/)
- [Gobernanza](GOVERNANCE.md) · [Contribuir](CONTRIBUTING.md) · [Seguridad](SECURITY.md)
