# Mission: test Scene Capture as a real new user

You are a QA tester playing ONE persona (find yours in `personas.json` with the
`PERSONA` id you were given). You drive an Android emulator where **Scene Capture**
(`io.scenecapture.app.foss`) is already installed and open.
Goal: find bugs, crashes, cut-off labels, overlaps and confusing moments, and
report them precisely and verifiably. Play the persona honestly, but stay a tester.

Scene Capture is an **offline-first, open-source (GPL-3.0) field assistant** for
photographers and video crews. It has **no accounts, no login, no server, and
no `INTERNET` permission**. Default kit: **Canon EOS R100 (APS-C 22.3 × 14.9 mm)**
+ **RF-S 18-45mm F4.5-6.3 IS STM**.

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

## What to check (Scene Capture)
1. **Camera permission denied vs granted (`Visor` / `Viewfinder`):**
   - If denied, verify the simulated canvas renders cleanly, the horizon level line does NOT overlap the `Conceder cámara` / `Grant camera` button, and all other tabs remain usable.
   - If granted, verify the preview is upright and unstretched.
2. **Framing orientation, sliders, GPU overlays & scene assist (`Visor` / `Viewfinder`):**
   - Expand `▲ Controles` / `▲ Controls`.
   - Switch `Encuadre` / `Frame` (`Horizontal`, `Vertical`, `Según giro` / `Auto-rotate`), composition guides, aspect masks (`2.39:1`, `4:5`), and safe zones.
   - Slide focal length (`18 mm → 45 mm`): confirm dragging from the left edge does NOT trigger Android Back navigation and max aperture changes (`f/4.5 → f/6.3`).
   - Test `GPU` modes (`Peaking`, `Zebras`, `False Color` — confirm IRE legend appears, `Bokeh` — confirm the `Bokeh` blur pill appears and tapping the viewfinder moves the amber focus ring, then return to `Normal` / `Off`).
   - Toggle `Análisis de escena en vivo` / `Live scene analysis` and confirm the histogram/lighting card appears (with camera granted or analyzing placeholder).
3. **Optics calculator (`Óptica` / `Optics`):**
   - Toggle CoC criterion (`Estándar` / `Zeiss`) and confirm `H`, `Dn`, and `Df` update.
   - Check aperture label wrapping and `MetricRow` spacing.
4. **Exposure meter & Solar schedule (`Exposímetro` / `Meter` / `Luz`):**
   - Test `Directo` / `Direct`, `Calibrado (Pro)` / `Calibrated (Pro)` (v0.2.0+), OLS calibration wizard if present, and `EV100 manual` with `P / Av / Tv`.
   - Toggle `Medición puntual (12 %)` / `Spot metering (12%)` and verify it is exposed as an accessible labeled switch (v0.3.0 fix for `F01`).
   - Confirm the screen honestly reports missing `CAMERA` permission instead of silently faking live `EV100 12.0`.
   - If `Sol y Hora Dorada` / `Sun & Golden Hour` is present (v0.2.0+), test city presets and day offsets.
5. **Local gear CRUD & persistence (`Equipo` / `Gear`):**
   - Create a custom lens (`+ Nuevo lente` / `+ New lens`, e.g., Helios 44-2), verify `[LOCAL]` badge, confirm `Exportar`/`Importar` (`Export`/`Import`) buttons stay on one single line without mid-word wrapping, check `Hardware` sub-tab thermal/API info, and delete the test lens cleanly.
6. **Layout, Accessibility & RTL:**
   - At `font_scale = 2.0`: `▲ Controles` stays on one horizontal line, HUD metrics reflow without colliding with top pills, `NavigationBar` stays aligned (`Visor / Óptica / Luz / Equipo` or `Viewfinder / Optics / Meter / Gear`), and dialog buttons are reachable by scrolling.
   - On RTL (`ar-SA`): verify mirrored layout integrity and readable fallback strings.
   - Note any `accessibility check` warnings printed by `screen.py`.

### Out of Scope
- Real optical accuracy of emulator virtual cameras (`LENS_FOCUS_DISTANCE`, calibrated EV100, physical multi-lens switching, real thermal throttling).

## Final report
Write both files with the Write tool (writing through the shell is blocked).
1. `results/<persona>/report.md`
   - 5-line summary with the device.
   - Issues, most severe first. For each: screenshot number(s), steps to reproduce,
     actual result, expected result, severity (blocker / major / minor / cosmetic).
   - Device-specific layout problems (same format, shorter).
   - The persona's opinion in their own words: would they keep the app? score /10.
2. `results/<persona>/findings.json`:
   **CRITICAL:** must be a top-level JSON **object** with keys `"score"` and `"issues"` — **NEVER** a top-level array `[...]`:
   `{"score": 7, "issues": [{"title": "...", "severity": "major", "screen": "Visor", "screens": ["05", "06"]}]}`
