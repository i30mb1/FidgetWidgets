# Trial widgets (src/lab) — contract for whoever builds a part

The owner wants to TRY new widget concepts on the phone. They live only in the `-Plab` debug build.
Since 30.11.2026 it is the same app as the release (package `n7.fidgetwidgets`, «Fidget Widgets», debug builds signed
with the upload key, so they install over a release build): no separate «Fidget Lab» copy any more.
Release and plain debug builds never see this code.

## Read first
- `CLAUDE.md` (project rules; talk Russian to the owner, but code comments in English like the rest of the code).
- `docs/remote-compose-state.md` — memory between frames, every pitfall, and «Проверки 29.11.2026»
  (persistent bitmap canvas, graphicsLayer 3D, impulse+particles WORK on the home screen; DOC_DATA_UPDATE does NOT).
- `docs/widget-haptics.md` — the document cannot vibrate on the home screen; taps reach the app (HostAction) and the app clicks.
- Engine: `app/src/main/java/n7/fidgetwidgets/ink/` (Ink.kt, InkDoc.kt, InkDef.kt, InkWidgets.kt, Fx.kt), examples
  `mines/Mines.kt`, `tower/`, `route/`, `timer/`; raw-writer example `app/src/debug/java/n7/fidgetwidgets/lab/LabScene.kt`
  (createBitmap/drawOnBitmap, GraphicsLayerModifier, impulse+particles — all verified on the phone).
- `Catalog.kt` for how a `CatalogEntry` looks (picture, document, settings, hint).
- The live browser mock-ups the owner saw: `docs/mockups/live/w/NN.js` — port their look and behaviour
  (palette «Точки», dot digits, eggs). Concept numbers: 01 Перекат, 02 Капля на обоях, 03 Тук-тук,
  04 Плёнка на двоих, 05 Одуванчик, 06 Металлоискатель, 07 Градусник телефона, 08 МКС над тобой, 09 Сияние,
  10 Пульс Земли, 11 Запотевшее стекло, 12 Дзен-сад, 13 Одна линия.

## Your part
- Write ONLY inside `app/src/lab/<part>/` (java under package `n7.fidgetwidgets.lab.<part>`, optional res).
  Do not edit main code, other parts, `src/lab/core`, the lab manifest or the widget-info xmls.
  If you truly need something there, say so in your report (exact change) and work around it meanwhile.
- Already fixed for you: manifest receivers `n7.fidgetwidgets.lab.<part>.<Name>Widget`, widget infos
  `@xml/lab_<key>_info` (sizes 2×2 or 4×2), services `lab.c.LabSensorService` (microphone|specialUse) and
  `lab.a.DropWallpaper`, permissions RECORD_AUDIO, FOREGROUND_SERVICE_MICROPHONE, ACCESS_COARSE_LOCATION, INTERNET.
- Provide `object Part<X> : n7.fidgetwidgets.lab.core.LabPart` (e.g. `PartA`) returning your catalog entries
  (group = "Новые", Russian name and hint: what the finger does and a hint that something happens) and your InkDefs
  (home-screen taps reach `InkDef.tap` through InkRegistry by key — keys must be unique, prefix them `lab_`).
- requestBase / touchAction numbers: use your own range to avoid clashes: a 9100–9199, b 9200–9299, c 9300–9399,
  d 9400–9499, e 9500–9599.
- Each widget: Remote Compose document for Android 16+ (the phone is Android 17, Nothing launcher) + a classic
  picture fallback (can be simpler), a click on taps (`InkWidgets.click`), an easter egg as in the mock-up (3–5 s,
  glossy 2.5D, drawn by formulas, one click at the climax, then back to normal), and a way to see the egg from the
  widget's page in the app is welcome (a button in settings).
- Keep the platform honest: taps and vertical swipes only; no horizontal swipes; long press belongs to the launcher.
  A new document resets the document's memory and bitmaps — don't resend on every tap if the state lives in the doc.

## Build
`./gradlew.bat :app:assembleDebug -Plab -PlabParts=core,<part> -q` (other people compile other parts at the same time;
if Gradle waits for a lock, just wait). Do NOT install on the phone and do not touch the phone: the integrator does
that after all parts are in. Report: what works, what is simplified compared with the mock-up, what needs a phone check.
