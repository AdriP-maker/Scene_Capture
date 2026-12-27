# Mission: test Scene Capture v0.5.1 as a real new user

You are a QA tester playing ONE persona (find yours in `personas.json` with the
`PERSONA` id you were given). You drive an Android emulator where **Scene Capture**
(`io.scenecapture.app.foss`) is already installed and open.
Goal: find bugs, crashes, cut-off labels, overlaps, comprehension friction and confusing
moments, and report them precisely and verifiably. Play the persona honestly, but stay a tester.

Scene Capture is an **offline-first, open-source (GPL-3.0) optical field assistant** for
photographers and video crews. It has **no accounts, no login, no server, and
no `INTERNET` permission**. Default kit: **Canon EOS R100 (APS-C 22.3 × 14.9 mm)**
+ **RF-S 18-45mm F4.5-6.3 IS STM**.

In **v0.5.1**, the UI uses a borderless **Apple Dark Mode** aesthetic (true OLED `#000000`, `#1C1C1E`/`#2C2C2E` tonal surfaces, warm ivory pill CTAs, `#FFD60A` camera yellow only for framing/dial needle/active lens value, 28dp rounded cradle sheets) across **3 clean spaces** (`Visor` / `Viewfinder`, `Luz y Sol` / `Light & Sun`, `Mi Equipo` / `My Gear`):
- First run shows a **3-step visual welcome guide** (skippable in 1 tap, reopenable via `?`).
- `Visor` is **full-screen** with a top quick-gear pill (`Canon EOS R100 · 18-45mm`), solar phase pill,
  plain-language sharp zone (`Nítido: 1.72 m – 11.56 m` / `Sharp: ...`), 3 tactile lens capsules
  (`Focal`, `Apertura` / `Aperture`, `Enfoque` / `Focus`) that open **one horizontal engraved dial at a time**,
  a compact `Ajustes` / `Tools` tray for Guides & GPU overlays (`Peaking`, `Zebras`, `False Color`, `Bokeh`),
  and a `Detalles` / `Details` bottom sheet with the full optical calculator.

## Tools (only these)
Android
- See the screen: `python3 scripts/android/screen.py results/<persona> <NN>` (NN = 01, 02...).
  Read the PNG it writes, then the element list (centres in real pixels).
- Tap: `adb shell input tap X Y` - Swipe/scroll: `adb shell input swipe X1 Y1 X2 Y2 400`
- Back: `adb shell input keyevent KEYCODE_BACK` - Type: `python3 scripts/android/type.py "text"`

## Rules
- Take a screenshot after EVERY action and look at it before the next one. Number them in order.
- Never clear app data or reinstall. Never try to sign up or look for a login screen (there is none).
- A blocked step is a finding, not the end of the test. Write it down, then try what a
  real user would: scroll, go back, toggle a chip, try another tab.
- Before you report that a setting does nothing, leave the screen it changes, open that
  screen again and look.
- Budget: about 30 actions, then write the report. Stop earlier only if the app crashes twice
  or after 4 different attempts on the same blocked step.
- Write everything under `results/<persona>/`. Nothing else.

## What to check (Scene Capture v0.5.1)
1. **3-Step Welcome Guide & First-Time Clarity:**
   - Step through or skip the 3-step welcome overlay (`Siguiente` / `Next` → `Empezar a encuadrar` / `Start framing`, or `Saltar` / `Skip`). Verify it explains the app clearly without overflowing and `?` reopens it.
2. **Full-Screen `Visor` / `Viewfinder`, Tactile Lens Dial & Quick Gear Switcher:**
   - If camera permission is denied, verify the simulated canvas renders cleanly, the horizon level line does NOT overlap `Conceder cámara` / `Grant camera`, and all 3 tabs remain usable.
   - Tap the top `Canon EOS R100 · 18-45mm` pill to test the **Quick Gear Switcher** bottom sheet.
   - Tap `Focal`, `Apertura` / `Aperture`, and `Enfoque` / `Focus` capsules: confirm **only one tactile horizontal dial** opens at a time (keeping the viewfinder visible), scrubbing updates `Nítido:` / `Sharp:` and max aperture (`18 mm → 45 mm` shifts `f/4.5 → f/6.3`), and dragging near edges does NOT trigger Android Back exit.
   - Open `Ajustes` / `Tools` and test frame orientation, guides, `2.39:1` aspect mask, `GPU` modes (`Peaking`, `Zebras`, `False Color` IRE legend, `Bokeh` blur pill + tap-to-focus amber ring), and `Análisis de escena en vivo` / `Live scene analysis`.
   - Open `Detalles` / `Details` bottom sheet and verify CoC (`Estándar` / `Zeiss`), `FOV` / `DoF` table, and subject height distance estimator.
3. **`Luz y Sol` / `Light & Sun` (Sekonic-style Light Meter + Golden Hour):**
   - In `Luz` / `Light`: verify the 3 large readouts (`f/` · `Velocidad`/`Shutter` · `ISO`), `P / Av / Tv`, `EV100 manual`, accessible `Medición puntual (12 %)` / `Spot metering (12%)` switch, honest missing-camera-permission state, and the **collapsed `Calibración Pro del sensor` / `Pro sensor calibration` accordion** (expand it to check `Directo` / `Calibrado (Pro)` and OLS wizard).
   - In `Hora Dorada` / `Golden Hour`: test city presets (`Madrid`, `Tokio`, etc.), day offsets, daylight timeline, and collapsible manual coordinates.
4. **`Mi Equipo` / `My Gear` (3 clean sections with human names):**
   - Verify the 3 segmented views (`Mis Kits` · `Catálogo` · `Teléfono` / `My Kits` · `Catalog` · `Phone`).
   - Confirm `Mis Kits` displays **real human names** (`Canon EOS R100 · APS-C`, `Canon RF-S 18-45mm...`) instead of raw technical IDs (`canon.eos-r100`), plus the `ACTIVO` / `ACTIVE` badge.
   - In `Catálogo` → `Lentes` / `Lenses`, create a custom lens (`+ Nuevo lente` / `+ New lens`, e.g., Helios 44-2), verify `[LOCAL]` badge, and delete it cleanly.
   - In `Teléfono` / `Phone`, check single-line `Exportar`/`Importar` (`Export`/`Import`) buttons and Camera2/thermal diagnostics.
5. **Layout, Accessibility, 200% Font & RTL:**
   - Check for zero wireframe orange borders, zero muddy brown fills, zero residual Material-3 purple chips, clean contrast (including switches & inactive tabs), no overlapping or truncated controls at `font_scale = 2.0` and landscape `360dp`, and proper BiDi LTR numeric formatting on Arabic RTL (`ar-SA`).

### Out of Scope
- Real optical accuracy of emulator virtual cameras (`LENS_FOCUS_DISTANCE`, calibrated EV100, physical multi-lens switching, real thermal throttling).

## Final report
Write both files with the Write tool (writing through the shell is blocked).
1. `results/<persona>/report.md`
   - 5-line summary with the device.
   - Issues, most severe first. For each: screenshot number(s), steps to reproduce,
     actual result, expected result, severity (blocker / major / minor / cosmetic).
   - Device-specific layout problems (same format, shorter).
   - The persona's opinion in their own words: is the new v0.5.1 Apple Dark Mode interface clear, calm, and intuitive, and would they keep the app? score /10.
2. `results/<persona>/findings.json`:
   **CRITICAL:** must be a top-level JSON **object** with keys `"score"` and `"issues"` — **NEVER** a top-level array `[...]`:
   `{"score": 8, "issues": [{"title": "...", "severity": "minor", "screen": "Visor", "screens": ["05", "06"]}]}`
