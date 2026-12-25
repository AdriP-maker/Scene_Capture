# Scene Capture Preset — `mobile-agent-testers`

Valores exactos del repositorio **Scene Capture** para configurar `agent-testers.yml` y `AGENT_BRIEF.md`:

| Input | Valor |
|---|---|
| `source_repo` | `AdriP-maker/Scene_Capture` *(repositorio **público** GPL-3.0: no requiere deploy key ni token privado)* |
| `ref` | `main` (o tag `v0.1.1` / SHA de commit) |
| `app_dir` | `.` |
| `app_id` | `io.scenecapture.app.foss` *(o `io.scenecapture.app` para `full`)* |
| `framework` | Android nativo Kotlin / Jetpack Compose (`minSdk 29`, `targetSdk 36`) |
| `android_build` | `./gradlew :app:assembleFossDebug` |
| `apk_path` | `app/build/outputs/apk/foss/debug/app-foss-debug.apk` |
| `ios_personas` | `none` *(app exclusiva de Android; evita consumir minutos macOS 10x)* |
| `block_hosts` | *(ninguno necesario: la app no solicita permiso `INTERNET`)* |

## Pack listo para copiar

En el repositorio encontrarás archivos listos para tu clon de `mobile-agent-testers`:
- `docs/testing/mobile-agent-testers/README.md` (comandos PowerShell paso a paso)
- `docs/testing/mobile-agent-testers/AGENT_BRIEF.md` (brief adaptado a `v0.1.1`)
- `docs/testing/mobile-agent-testers/personas-android.json` (lote controlado de 6 personas Android)
