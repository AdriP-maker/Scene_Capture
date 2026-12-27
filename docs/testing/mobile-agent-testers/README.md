# Ejecutar `mobile-agent-testers` con Scene Capture

Este repositorio (`AdriP-maker/Scene_Capture`) es **público (GPL-3.0)**, así que los runners de GitHub Actions son gratuitos y no se requiere token privado para clonar la app.

> **Importante:** Para proteger tus llaves de cifrado y tus claves de API, **nunca** pegues tokens, API keys ni llaves privadas en el chat. Ejecuta `configure-testers.ps1` / `gh secret set` directamente en tu terminal PowerShell.

## Configuración automática en 1 comando (PowerShell)

Por defecto usa **Gemini CLI + Google AI Studio (`GEMINI_API_KEY`)** sin requerir cuenta ni clave de Claude (`-Model gemini:gemini-3.5-flash-lite`). Desde la carpeta de `Scene_Capture`, ejecuta:

```powershell
powershell -ExecutionPolicy Bypass -File .\docs\testing\mobile-agent-testers\configure-testers.ps1 -Ref v0.4.0
```

- Usa `-Model gemini:gemini-helium` (mayor calidad si dispones de cuota ampliada) o `-Model gemini:gemini-4-neon`. En Free Tier, `gemini:gemini-3.5-flash-lite` tiene un cupo diario más alto que `gemini-helium` (20 RPD). Evita dejar `gemini` a secas (`auto`), ya que puede enrutar a modelos saturados con `503 UNAVAILABLE`.
- Claude sigue disponible de forma opcional pasando `-Model sonnet`.

El script realiza automáticamente:
1. Crea tu repositorio público `scene-capture-agent-testers` desde `pierridotite/mobile-agent-testers` (si aún no existe).
2. Genera tu par de llaves RSA local y el secreto `ARTIFACT_PASSPHRASE` (si faltan), y con `-Model gemini*` te pide de forma oculta tu API key de Google AI Studio (`GEMINI_API_KEY`) sin pasar por `setup.ps1` (que solo ofrece Claude). Si eliges `-Model sonnet`, delega en `.\setup.ps1`.
3. Copia [`AGENT_BRIEF.md`](AGENT_BRIEF.md) (respetando el contrato de herramientas y reportes `report.md` / `findings.json` del runner).
4. Fusiona las 6 personas Android de [`personas-android.json`](personas-android.json) en `personas.json` (esquema exacto upstream: `platform`, `geo`, `device`, `locale`).
5. Actualiza los defaults de `.github/workflows/agent-testers.yml` (`model=gemini:gemini-helium`, `ios_personas=none`, `io.scenecapture.app.foss`, `./gradlew :app:assembleFossDebug`), hace commit (incluyendo `results_public.pem`) y push.

## Lanzar la ejecución y recoger resultados

Primero prueba **1 persona** (`mateo_es_r100`) para validar cuota y límites de tasa (*rate limits*) en Google AI Studio antes de lanzar las 6 en paralelo:

```powershell
cd ..\scene-capture-agent-testers
gh workflow run agent-testers.yml -f ref=v0.4.0 -f model=gemini:gemini-3.5-flash-lite -f android_personas=mateo_es_r100
# Cuando valides que la cuota funciona, lanza las 6 personas (en serie, max-parallel: 1 para Free Tier 15 RPM):
gh workflow run agent-testers.yml -f ref=v0.4.0 -f model=gemini:gemini-3.5-flash-lite
# Cuando termine (en PowerShell usa Git Bash para que encuentre `gh` y tu llave local):
& "$env:ProgramFiles\Git\bin\bash.exe" scripts/collect.sh <RUN_ID>
```

> En Windows, ejecutar `bash` a secas puede abrir WSL (donde `gh` no está instalado o falta tu sesión); invocar `Git\bin\bash.exe` evita ese problema.

Los hallazgos consolidados y capturas quedan descifrados localmente en `runs/<RUN_ID>/SUMMARY.md`.

---

Para pruebas deterministas en cada PR/push/tag **sin gastar cuota de API**, usa el workflow nativo de este repositorio: [`.github/workflows/android-ui-tests.yml`](../../../.github/workflows/android-ui-tests.yml).
