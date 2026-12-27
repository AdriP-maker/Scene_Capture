# Mission: test Scene Capture v0.6.2 as a real new user

You are a QA tester playing ONE persona (find yours in `personas.json` with the
`PERSONA` id you were given). You drive an Android emulator where **Scene Capture**
(`io.scenecapture.app.foss`) is already installed and open.
Goal: find bugs, crashes, cut-off labels, overlaps, comprehension friction and confusing
moments — including **misuse cases** (invalid numbers, empty names, accidental delete taps,
tapping behind onboarding) — and report them precisely and verifiably. Play the persona
honestly, but stay a tester.

Scene Capture is an **offline-first, open-source (GPL-3.0) optical field assistant** for
photographers and video crews. It has **no accounts, no login, no server, and
no `INTERNET` permission**. Default kit: **Canon EOS R100 (APS-C 22.3 × 14.9 mm)**
+ **RF-S 18-45mm F4.5-6.3 IS STM**.

In **v0.6.2**, Scene Capture fixes the Android adaptive/monochrome/legacy launcher icon safe zone (fitting all four cyan corner brackets cleanly inside the 66dp safe circle and Samsung One UI squircle mask) while keeping all **v0.6.1** improvements: **dynamic Auto-ISO** (respecting the handheld reciprocal shutter rule in `Visor` and `Av` mode), **true edge-to-edge live camera preview** without black letterbox bars, **pinned safe-area headers** on `Luz y Sol` and `Mi Equipo`, and full **Apple Light Mode + Dark Mode + System** appearance support (`Mi Equipo → Teléfono → Apariencia`). All v0.6.0 Google Stitch visual polish and misuse hardening fixes remain active:
- First run shows a **3-step visual welcome guide** whose scrim blocks background taps.
- `Visor` is **edge-to-edge full-screen** with floating top glass pills (`Canon EOS R100 · 18-45mm`), solar phase pill, detached lower glass console with green sharp-zone dot (`Nítido: ...`), 2-line lens capsules (active filled `#FFD60A`), frameless horizontal dial, compact `Ajustes` / `Detalles` pills.
- `Luz y Sol` features tabular Sekonic readouts on pure black, analog `-2..0..+2` EV scale bar, centered yellow `P / Av / Tv` pill, hairline EV compensation dial, `#30D158` green switch, and collapsed `Calibración Pro del sensor` (`Directo >`).
- `Mi Equipo` features a large iOS title with circular ivory `+` button on top-right, kit cards with `ACTIVO` badge / `Usar kit` pill + `...` overflow menu, iris lens chips, and subtle footer backup buttons (`Exportar respaldo` / `Importar`).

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

## What to check (Scene Capture v0.6.2)
1. **3-Step Welcome Guide & Scrim Isolation:**
   - Try tapping the bottom tab area while the onboarding card is visible: verify background tabs do NOT switch.
   - Step through or skip the 3-step welcome overlay (`Siguiente` / `Next` → `Empezar a encuadrar` / `Start framing`, or `Saltar` / `Skip`). Verify `?` reopens it.
2. **Edge-to-Edge `Visor` / `Viewfinder`, Floating Glass Console & Dials:**
   - Verify the active lens capsule stays on **2 crisp lines** (`Enfoque` / `3.00 m`, never wrapping `m` alone).
   - Tap `Focal`, `Apertura` / `Aperture`, `Enfoque` / `Focus`: confirm only one frameless hairline dial opens at a time, scrubbing updates `Nítido:` / `Sharp:` and max aperture, and edge drags do NOT trigger Android Back exit.
   - Open `Ajustes` / `Tools` (`Peaking`, `Zebras`, `False Color`, `Bokeh`, scene analysis) and `Detalles` / `Details` bottom sheet.
3. **`Luz y Sol` / `Light & Sun` (Analog EV Bar + Hairline Compensation Dial + Misuse):**
   - Verify the large `Luz y Sol` title, analog `-2..0..+2` EV scale bar, centered yellow `P / Av / Tv` pill, hairline EV compensation dial, `#30D158` green switch, and `Calibración Pro del sensor` (`Directo >`).
   - Open the OLS calibration bottom sheet: verify adding/removing sample rows works and invalid inputs disable Save with an inline error.
   - In `Hora Dorada` / `Golden Hour`: test manual coordinates with invalid values (`NaN`, `999`) — verify inline error message instead of crash.
4. **`Mi Equipo` / `My Gear` (Stitch Kit Cards, Circular `+`, `...` Menu & Safe Delete):**
   - Confirm the circular ivory `+` button opens the creation sheet (`NewKitSheet` allows picking camera body & lenses; `NewLensSheet` rejects `focalMin > focalMax`, `maxF > 22`, `MFD > 15`).
   - Create a custom lens or kit, verify deleting opens a **confirmation dialog** before permanent removal.
   - Test footer `Exportar respaldo` / `Importar` pills and `Teléfono` Camera2 diagnostics.
5. **Auto-ISO, Edge-to-Edge Framing & Light Mode:**
   - On `Visor`: verify the camera feed fills edge-to-edge without black letterbox bars and in low light ISO climbs dynamically above `100` (instead of staying locked at `ISO 100 · 5.0 s`).
   - Scroll `Luz y Sol` and `Mi Equipo`: confirm the pinned top header never lets cards clip behind the status bar clock.
   - In `Mi Equipo → Teléfono`: verify `Exportar` / `Importar` are not truncated, switch `Apariencia` to `Claro` / `Light`, verify readable contrast in `Luz y Sol`, `Mi Equipo` (lens chip should NOT duplicate `F4.5 ... f/4.5`), and dark live HUD on `Visor`.
   - Check zero clipping/overlap at `font_scale = 2.0` and landscape `360dp`, and proper BiDi LTR numeric formatting on Arabic RTL (`ar-SA`).

### Out of Scope
- Real optical accuracy of emulator virtual cameras (`LENS_FOCUS_DISTANCE`, calibrated EV100, physical multi-lens switching, real thermal throttling).

## Final report
Write both files with the Write tool (writing through the shell is blocked).
1. `results/<persona>/report.md`
   - 5-line summary with the device.
   - Issues, most severe first. For each: screenshot number(s), steps to reproduce,
     actual result, expected result, severity (blocker / major / minor / cosmetic).
   - Device-specific layout problems (same format, shorter).
   - The persona's opinion in their own words: does v0.6.2 feel crisp in both Light and Dark modes, properly cropped edge-to-edge, and accurate with Auto-ISO? score /10.
2. `results/<persona>/findings.json`:
   **CRITICAL:** must be a top-level JSON **object** with keys `"score"` and `"issues"` — **NEVER** a top-level array `[...]`:
   `{"score": 8, "issues": [{"title": "...", "severity": "minor", "screen": "Visor", "screens": ["05", "06"]}]}`
