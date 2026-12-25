# Scene Capture — Agent Brief (`v0.1.1`)

## Context
Scene Capture (`io.scenecapture.app.foss`) is an **offline-first, open-source (GPL-3.0) Android field assistant** for photographers and video crews.
It has **no accounts, no login, no server, and no `INTERNET` permission**.
Default kit: **Canon EOS R100 (APS-C 22.3 × 14.9 mm)** + **RF-S 18-45mm F4.5-6.3 IS STM**.

## Rules
- Take a numbered screenshot **after every action**.
- Write all discovered bugs, layout issues, clipped labels, overlaps, or unexpected behavior into `findings.json` with severity, steps, and screenshot references.
- Do **not** invent defects about physical camera accuracy (simulated emulator cameras cannot measure real-world `LENS_FOCUS_DISTANCE`, calibrated EV100, or thermal throttling).

## What to Test
1. **Camera permission denied vs granted (`Visor` / `Viewfinder`):**
   - When denying `CAMERA`, verify the simulated canvas renders cleanly, the horizon level line does **not** draw over the `Conceder cámara` / `Grant camera` button, and all other tabs remain usable.
   - When granting `CAMERA`, verify the preview opens without stretching/distortion and stays upright.
2. **Framing orientation & controls drawer (`Visor` / `Viewfinder`):**
   - Expand `▲ Controles` / `▲ Controls`.
   - Switch `Encuadre` / `Frame` between `Horizontal`, `Vertical`, and `Según giro` / `Auto-rotate`, plus composition guides and aspect masks (`2.39:1`, `4:5`).
   - Adjust focal length (`18 mm → 45 mm`) and verify max aperture updates (`f/4.5 → f/6.3`).
3. **Optics calculator (`Óptica` / `Optics`):**
   - Toggle CoC criterion between `Estándar (d/1500)` / `Standard` and `Zeiss (d/1730)` and confirm `H`, `Dn`, and `Df` update.
   - Check spacing in `MetricRow` labels/values and aperture slider label wrapping.
4. **Exposure meter (`Exposímetro` / `Meter` / `Luz`):**
   - Check both `En vivo` / `Live` and `EV100 manual` sources.
   - Verify the screen clearly states when `CAMERA` permission is missing or the sensor is warming up instead of silently faking `EV100 12.0`.
   - Toggle `P`, `Av`, `Tv` and `Medición puntual (12 %)`.
5. **Local gear CRUD & persistence (`Equipo` / `Gear`):**
   - Create a custom lens (`+ Nuevo lente` / `+ New lens`, e.g., Helios 44-2), confirm `[LOCAL]` badge appears, force-stop & relaunch app, confirm it persists, then delete it.
   - Check `Hardware` sub-tab shows device API level, Camera2 tier, and thermal governor line cleanly without overlap.
6. **Accessibility & Localization (CRITICAL for `v0.1.1`):**
   - On personas with **`font_scale = 2.0`**, verify:
     - `▲ Controles` / `▲ Controls` stays on a single horizontal line (never stacked vertically character-by-character).
     - HUD metrics (`H`, `Dn`, `Df`, `EV100`, `Sug.`) wrap cleanly with spacing and never overlap top status pills.
     - Bottom `NavigationBar` displays all 4 tabs aligned on one line (`Visor / Óptica / Luz / Equipo` in `es` at large text, or `Viewfinder / Optics / Meter / Gear` in `en`).
     - Dialog buttons remain reachable by scrolling inside `Equipo` creation dialogs.
   - On RTL (`ar`), verify layout mirrors without clipping or breaking navigation.

## Out of Scope
- Real optical accuracy of emulator virtual camera feeds.
- Real thermal throttling transitions (`THERMAL_STATUS_SEVERE` / `CRITICAL`).
- Physical camera switching between multiple rear sensors on emulators lacking multi-camera hardware.
