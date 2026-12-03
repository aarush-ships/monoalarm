<p align="center">
  <img src="assets/banner.png" alt="MonoAlarm Banner" width="100%" />
</p>

<h1 align="center">MonoAlarm</h1>

<p align="center">
  <strong>Monochrome Android alarm clock engineered to actually wake you up — featuring 6 psychoacoustic Aggressive Wake ringtones, 10 classic minimalist tones, Loop-Back intervals, and Talking Snooze (TTS).</strong><br/>
  Zero ads &middot; Zero tracking &middot; Offline-first &middot; Built with Kotlin &amp; Jetpack Compose
</p>

<p align="center">
  <a href="https://github.com/aarush-ships/monoalarm/actions/workflows/android-build.yml"><img src="https://github.com/aarush-ships/monoalarm/workflows/Android%20CI%20Build/badge.svg" alt="Android CI Build"></a>
  <a href="https://github.com/aarush-ships/monoalarm/releases/latest"><img src="https://img.shields.io/github/v/release/aarush-ships/monoalarm?style=flat&color=000000&logo=github&label=Release" alt="Latest Release"></a>
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-000000?style=flat&logo=android&logoColor=white" alt="Platform">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-000000?style=flat" alt="License"></a>
</p>
<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.0-000000?style=flat&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-000000?style=flat&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Privacy-100%25%20Offline-000000?style=flat" alt="100% Offline">
  <img src="https://img.shields.io/badge/Tracking-Zero-000000?style=flat" alt="Zero Tracking">
</p>

<p align="center">
  <a href="https://github.com/aarush-ships/monoalarm/releases"><strong>Download Latest APK &rarr;</strong></a>
</p>

---

## Screenshots

| Home (OLED Dark) | Home (Light) | Editor & Aggressive Sounds | Grouped Sound Library | Lockscreen Ringing | Developer Tab |
| :---: | :---: | :---: | :---: | :---: | :---: |
| <img src="assets/screenshots/home_dark.png" alt="MonoAlarm Home OLED Dark" width="150" /> | <img src="assets/screenshots/home_light.png" alt="MonoAlarm Home Light" width="150" /> | <img src="assets/screenshots/editor_loop_tts.png" alt="MonoAlarm Editor" width="150" /> | <img src="assets/screenshots/sounds_grouped.png" alt="MonoAlarm Aggressive & Classic Sounds" width="150" /> | <img src="assets/screenshots/ringing_dark.png" alt="MonoAlarm Lockscreen Ringing" width="150" /> | <img src="assets/screenshots/developer_tab.png" alt="MonoAlarm Developer Tab" width="150" /> |

---

## Psychoacoustic Sound System (16 Bundled Studio Tones)

MonoAlarm places **Aggressive Wake** tones at the top of both the Sound Library and Alarm Editor, keeping the softer classic tones neatly below them:

- **Aggressive Wake (Top Priority — 6 New Tones):**
  - **Klaxon Surge** — Dual tritone industrial klaxon (`520–2600 Hz`) with accelerating 3-burst cadence
  - **Radar Burst** — High-urgency `2.85–3.4 kHz` ear-canal resonance staccato with anti-habituation pitch steps
  - **Siren Sweep** — Logarithmic FM sweep (`680–3550 Hz`) with syncopated micro-gaps
  - **Twin Bell** — Metallic `14 Hz` double-hammer mechanical bell synthesis
  - **Staccato Drive** — Driving `142 BPM` anti-inertia rhythmic pulse with rising pitch escalation
  - **Sonar Breach** — Piercing dissonant dual-ping (`2–4 kHz`) with urgent double-tap echo
- **Classic Studio (Below — 10 Existing Tones):** Deep/Urgent (`Carbon`, `Resonance`, `Signal`), Crisp Minimal (`Monolith`, `Marimba Pulse`, `Argon`), and Gentle Wake (`Stillness`, `Morning Mist`, `Celesta Drift`, `Zen Pulse`).
- **System & Local Audio:** Native Android alarm ringtones plus local MP3/OGG/WAV import cached into Direct Boot storage.

---

## Key Features

- **Monochrome Apple HIG UI:** True `#000000` OLED dark and `#F2F2F7` light modes, hairline borders, floating capsule navigation bar, rotary time wheel, and adaptive monochrome icon.
- **Granular Loop-Back Engine:** Configurable loop count (`1x` to infinite), ring duration, loop-back wait gap, logarithmic `-40 dB → 0 dB` volume crescendo, and 4 haptic patterns (`Pulse`, `Heartbeat`, `Escalating`, `Steady`).
- **Talking Snooze (TTS):** Speaks the time, alarm name, and remaining snoozes on ring and/or snooze while automatically ducking alarm volume.
- **Android 14–16 Reliability:** Uses `AlarmManager.setAlarmClock()`, `FOREGROUND_SERVICE_SYSTEM_EXEMPTED`, `USE_FULL_SCREEN_INTENT`, Direct Boot Room database, and `BootReceiver`.

---

## Build the APK

### Option 1: GitHub Actions
Push to `main` or trigger **[Android CI Build](https://github.com/aarush-ships/monoalarm/actions/workflows/android-build.yml)** in the [**Actions**](https://github.com/aarush-ships/monoalarm/actions) tab. The workflow runs unit tests, compiles debug & release APKs, and publishes them under [**Releases**](https://github.com/aarush-ships/monoalarm/releases).

### Option 2: Build Locally
Requirements: JDK 17 and Android SDK Platform 35.

```bash
git clone https://github.com/aarush-ships/monoalarm.git
cd monoalarm
./gradlew testDebugUnitTest assembleDebug
```

---

## Developer & License

Developed by **Aarush** (`com.aarush.monoalarm`).  
Released under the [MIT License](LICENSE).
