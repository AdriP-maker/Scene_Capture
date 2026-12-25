# Ejecutar `mobile-agent-testers` con Scene Capture

Este repositorio (`AdriP-maker/Scene_Capture`) es **público (GPL-3.0)**, así que los runners de GitHub Actions son gratuitos y no se requiere token privado para clonar la app.

> **Importante:** Para proteger tus llaves de cifrado y tu sesión de Claude, **nunca** pegues tokens ni llaves privadas en el chat. Ejecuta `setup.ps1` directamente en tu terminal PowerShell.

## 1. Crear tu repositorio de testers (una sola vez)

```powershell
gh repo create scene-capture-agent-testers --public --template pierridotite/mobile-agent-testers --clone
cd scene-capture-agent-testers
.\setup.ps1
```

`setup.ps1` genera tu par de llaves de cifrado localmente (la privada queda solo en tu equipo), sube la llave pública y te pide tu sesión de Claude en esa terminal.

## 2. Copiar el brief y el lote de 6 personas Android

Se recomiendan lotes de **6 personas Android** (y `ios_personas=none`, ya que Scene Capture es solo Android) para cuidar tu cuota de Claude y evitar minutos macOS `10×`:

```powershell
Copy-Item ..\Scene_Capture\docs\testing\mobile-agent-testers\AGENT_BRIEF.md .\AGENT_BRIEF.md -Force
Copy-Item ..\Scene_Capture\docs\testing\mobile-agent-testers\personas-android.json .\personas-scene-capture.json -Force
git add AGENT_BRIEF.md personas-scene-capture.json
git commit -m "chore: add Scene Capture v0.1.1 brief and 6 Android personas"
git push
```

## 3. Lanzar la ejecución contra `v0.1.1`

```powershell
gh workflow run agent-testers.yml `
  -f source_repo=AdriP-maker/Scene_Capture `
  -f ref=v0.1.1 `
  -f app_dir=. `
  -f app_id=io.scenecapture.app.foss `
  -f android_build="./gradlew :app:assembleFossDebug" `
  -f apk_path="app/build/outputs/apk/foss/debug/app-foss-debug.apk" `
  -f android_personas=mateo_es_r100,elena_es_200pct,marcus_en_noperm,sofia_es_vintage,kenji_en_landscape,amina_ar_rtl `
  -f ios_personas=none
```

*(Si el template usa `personas.json` por defecto en lugar del archivo extra, fusiona las entradas de `personas-android.json` en `personas.json` o usa los nombres de personas existentes del template.)*

## 4. Descargar y descifrar reportes

```powershell
bash scripts/collect.sh <RUN_ID>
```

Los hallazgos consolidados y capturas quedan descifrados localmente en `runs/<RUN_ID>/SUMMARY.md`.

---

Para pruebas deterministas en cada PR/tag **sin gastar cuota de Claude**, usa el workflow nativo de este repositorio: [`.github/workflows/android-ui-tests.yml`](../../../.github/workflows/android-ui-tests.yml).
