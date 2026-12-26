# Ejecutar `mobile-agent-testers` con Scene Capture

Este repositorio (`AdriP-maker/Scene_Capture`) es **público (GPL-3.0)**, así que los runners de GitHub Actions son gratuitos y no se requiere token privado para clonar la app.

> **Importante:** Para proteger tus llaves de cifrado y tu sesión de Claude, **nunca** pegues tokens ni llaves privadas en el chat. Ejecuta `configure-testers.ps1` / `setup.ps1` directamente en tu terminal PowerShell.

## Configuración automática en 1 comando (PowerShell)

Desde la carpeta de `Scene_Capture`, ejecuta:

```powershell
powershell -ExecutionPolicy Bypass -File .\docs\testing\mobile-agent-testers\configure-testers.ps1 -Ref v0.1.2
```

*(Usa `-Ref v0.2.0` para probar la versión con exposímetro calibrado OLS y calculadora solar offline.)*

El script realiza automáticamente:
1. Crea tu repositorio público `scene-capture-agent-testers` desde `pierridotite/mobile-agent-testers` (si aún no existe).
2. Ejecuta `.\setup.ps1` de forma interactiva en tu terminal (genera tu par de llaves local y guarda tu sesión/token de Claude como secret en GitHub).
3. Copia [`AGENT_BRIEF.md`](AGENT_BRIEF.md) (respetando el contrato de herramientas y reportes `report.md` / `findings.json` del runner).
4. Fusiona las 6 personas Android de [`personas-android.json`](personas-android.json) en `personas.json` (esquema exacto upstream: `platform`, `geo`, `device`, `locale`).
5. Actualiza los defaults de `.github/workflows/agent-testers.yml` (`ios_personas=none`, `io.scenecapture.app.foss`, `./gradlew :app:assembleFossDebug`), hace commit y push.

## Lanzar la ejecución y recoger resultados

```powershell
cd ..\scene-capture-agent-testers
gh workflow run agent-testers.yml -f ref=v0.1.2
# Cuando termine:
bash scripts/collect.sh <RUN_ID>
```

Los hallazgos consolidados y capturas quedan descifrados localmente en `runs/<RUN_ID>/SUMMARY.md`.

---

Para pruebas deterministas en cada PR/push/tag **sin gastar cuota de Claude**, usa el workflow nativo de este repositorio: [`.github/workflows/android-ui-tests.yml`](../../../.github/workflows/android-ui-tests.yml).
