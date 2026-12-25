# Política de Seguridad — Scene Capture

## Versiones soportadas

| Versión | Estado |
|---|---|
| `0.x` (Fase 0 / MVP) | Soporte en rama `main` |

## Reportar una vulnerabilidad

**No abras un issue público** para vulnerabilidades de seguridad (por ejemplo, inyección/DoS en el parser de bundles `.scbundle.json`, exposición inesperada de metadatos o errores de firma en actualizaciones de catálogo en v1.0+).

Usa uno de estos canales privados:

1. **GitHub Security Advisories** (preferido cuando el repositorio esté publicado en GitHub).
2. Correo privado de seguridad de **Phoenix Software Solutions**: `sphoenixsoftware@gmail.com`.

## Qué incluir en el reporte

- Versión de la app y flavor (`foss` o `full`).
- Modelo de teléfono y versión de Android (si afecta Camera2/HAL).
- Pasos para reproducir y prueba de concepto mínima.

## Compromiso de respuesta

- Acuse de recibo en ≤ 72 horas hábiles.
- Evaluación inicial y clasificación de severidad en ≤ 7 días.
- Publicación de parche y aviso coordinado tras la corrección.

## Postura de privacidad y superficie de ataque

- En Fase 0 y MVP la aplicación **no solicita el permiso `INTERNET`** y no recopila telemetría.
- Toda validación de perfiles importados debe ejecutarse contra los esquemas oficiales sin ejecutar código dinámico.
