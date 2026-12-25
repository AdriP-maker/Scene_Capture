# Scene Capture Preset — `mobile-agent-testers`

Valores exactos del repositorio **Scene Capture** para configurar `agent-testers.yml` y `AGENT_BRIEF.md`:

| Input | Valor |
|---|---|
| `source_repo` | `AdriP-maker/Scene_Capture` *(actualmente privado: requiere clave de lectura para ese repo; ver sección 1–3 de `SKILL.md`)* |
| `ref` | `main` (o SHA de commit) |
| `app_dir` | `.` |
| `app_id` | `io.scenecapture.app.foss` *(o `io.scenecapture.app` para `full`)* |
| `framework` | Android nativo Kotlin / Jetpack Compose (`minSdk 29`, `targetSdk 36`) |
| `android_build` | `./gradlew :app:assembleFossDebug` |
| `apk_path` | `app/build/outputs/apk/foss/debug/app-foss-debug.apk` |
| `ios_personas` | `none` *(app exclusiva de Android; evita consumir minutos macOS 10x)* |
| `block_hosts` | *(ninguno necesario: la app no solicita permiso `INTERNET`)* |

## Foco recomendado para `AGENT_BRIEF.md`

1. **Permiso `CAMERA` denegado vs concedido:** comprobar que al denegar cámara el **Visor** muestra el lienzo simulado limpio sin crashes y permite usar **Óptica**, **Exposímetro** (modo EV100 manual) y **Equipo**.
2. **Navegación por las 4 pestañas:** `Visor` (`Viewfinder`), `Óptica` (`Optics`), `Exposímetro` (`Meter`), `Equipo` (`Gear`).
3. **Equipo por defecto:** verificar que `Canon EOS R100` + `RF-S 18-45mm F4.5-6.3 IS STM` están preseleccionados y que el slider de focal ajusta la apertura máxima disponible (`f/4.5` → `f/6.3`).
4. **Localización y accesibilidad:** probar `es` y `en` con escala de texto al **200 %** y modo oscuro, verificando que no haya textos cortados en los HUDs ni en `NavigationBar`.
5. **Perfiles locales (`user.*`):** crear un override de cámara o lente personalizado y un kit nuevo en **Equipo**, confirmar que persisten al reiniciar la app y probar el flujo de exportación/importación `.scbundle.json`.
6. **Fuera de alcance en emulador:** precisión física real de `LENS_FOCUS_DISTANCE`, EV100 calibrado y comportamiento térmico de hardware real (requieren teléfono físico `FULL`/`LEVEL_3`).
