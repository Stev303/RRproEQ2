# Rr Pro EQ — Spesifikasi & Implementasi Awal

![Android CI](https://github.com/Stev303/RRproEQ2/actions/workflows/android-ci.yml/badge.svg)

Aplikasi Android native (**Kotlin + Jetpack Compose + DSP C++/CMake**) berupa studio rack EQ/effects
dengan estetika hardware modern: **dark aluminum / matte charcoal**, meteran real-time bersegmen,
knop presisi, dan latensi rendah. Nama internal paket: `com.rrpro.eq`.

> Status repo ini: **kerangka implementasi awal (alpha 0.1)** — semua lapisan terstruktur dan
> jalan; jalur playback Oboe serta beberapa visual fasa lanjutan ditandai di bagian *Roadmap*.

---

## 1. Ringkasan fungsi

| Modul | Parameter utama | Implementasi |
|---|---|---|
| Multi-Band EQ | 5 / 10 / 16 / 31 band, gain, Q, kurva interaktif, Reset/Flat | Native biquad cascade (C++) + Equalizer sistem sebagai pendamping |
| Compressor | Threshold, Ratio, Attack, Release, Makeup, soft knee, GR meter | Native feedforward compressor; `DynamicsEffect` sistem sebagai fallback opsional |
| Limiter | Ceiling, Release, Lookahead, true-peak, clip indicator | Native lookahead brickwall dengan ring buffer |
| Clarity | Presence, Harmonic Amount, Tilt | Native harmonic exciter (tanh waveshaper di pita presence) |
| Virtualizer | Stereo Width, Depth, headphone mode | `Virtualizer` sistem + Mid-Side pada graph internal |
| Surround | Room / Stage / Hall / Plate, Blend, Early Reflections, Decay | Konvolusi/algoritma spatial pada graph internal (fasa 2) |
| Listen AI | Capture 5–10 dtk, fitur spektral/dinamika/karakter, auto preset, A/B | `ListenAiAnalyzer` (FFT ringan) + `ListenAiRecipe` |
| Preset | Bawaan, lokal (JSON + DataStore), ekspor/impor JSON | `PresetRepository` |
| Engine status | Session ID, sample rate, buffer, latensi, device, efek tersedia, bypass global | `AudioEngine` + `SystemEffectsController` |

---

## 2. Struktur proyek

```
rrpro-eq/
├── settings.gradle.kts
├── build.gradle.kts                 # AGP 8.5.2 · Kotlin 2.0.20 · serialization plugin
├── gradle.properties
├── app/
│   ├── build.gradle.kts              # Compose BOM, DataStore, kotlinx.serialization, CMake
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml       # izin audio, foreground service mediaProcessing
│       ├── cpp/
│       │   ├── CMakeLists.txt        # librrproeqdsp.so (arm64-v8a, armeabi-v7a)
│       │   ├── dsp_graph.h/.cpp     # graph stereo: EQ -> Clarity -> Comp -> Limiter + JNI
│       │   ├── biquad.h/.cpp         # RBJ cookbook: peaking/shelf/notch/LPF/HPF
│       │   ├── compressor.h/.cpp    # envelope follower feedforward compressor
│       │   └── limiter.h/.cpp       # lookahead brickwall limiter + meter
│       ├── res/values/              # strings, theme dasar
│       └── java/com/rrpro/eq/
│           ├── RrProEqApp.kt         # Application + AppContainer (DI manual)
│           ├── MainActivity.kt       # permission RECORD_AUDIO, start engine/service
│           ├── domain/model/         # data model serializable (lihat §3)
│           │   ├── EqModels.kt              # EqBand, EqConfig, EqBandCount, BandType
│           │   ├── DynamicsModels.kt        # Compressor/Limiter/Clarity/Virtualizer/Spatial
│           │   ├── PresetConfig.kt          # PresetConfig, PresetSummary
│           │   ├── ListenAiResult.kt        # ListenAiResult, AudioCharacter, Resonance
│           │   └── RuntimeState.kt          # AudioSessionInfo, LiveMeters, ListenAiPhase, AbCompareState
│           ├── audio/
│           │   ├── AudioEngine.kt           # orkestrasi sistem + native, state flows
│           │   ├── SystemEffectsController.kt# Equalizer/Virtualizer/Loudness/Dynamics + fallback
│           │   ├── NativeDspBridge.kt       # external fun JNI ke librrproeqdsp.so
│           │   ├── Fft.kt                   # FFT radix-2 untuk analisis
│           │   ├── ListenAiAnalyzer.kt      # rekam PCM, ekstraksi fitur
│           │   └── ListenAiRecipe.kt        # fitur -> PresetConfig otomatis
│           ├── data/
│           │   └── PresetRepository.kt      # library.json + DataStore ID aktif, ekspor/impor
│           ├── service/
│           │   └── AudioForegroundService.kt# FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
│           └── ui/
│               ├── RackUiState.kt           # RackUiState + RackTab
│               ├── RackViewModel.kt         # state holder + aksi + A/B + Listen AI flow
│               ├── theme/                   # palet matte charcoal, monospace dB
│               ├── components/              # StudioKnob, meters, ModuleRackCard, sliders/chips
│               ├── nav/RackScaffold.kt     # Scaffold + bottom rack navigation
│               ├── deck/                    # DeckScreen (status, meter, Listen AI, A/B) + spektrum
│               ├── eq/                     # EqScreen + EqCurveCanvas (drag gain, Q)
│               ├── comp/ CompressorScreen.kt
│               ├── limiter/ LimiterScreen.kt
│               ├── clarity/ ClarityScreen.kt
│               ├── virtualizer/ VirtualizerScreen.kt
│               ├── surround/ SurroundScreen.kt
│               └── preset/ PresetScreen.kt # muat, simpan, ekspor/impor SAF
└── docs/
    ├── ARCHITECTURE.md
    ├── AUDIO_ROUTING.md
    └── TESTING.md
```

### Cara build (lokal)

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- SDK: `compileSdk 35`, `minSdk 26`, `targetSdk 35`.
- NDK `26.1.10909125`, CMake `3.22.1`; ABI: `arm64-v8a`, `armeabi-v7a` (x86_64 bisa ditambah untuk emulator).
- Wrapper Gradle 8.9 sudah disertakan (`gradlew`, `gradle/wrapper/*`), jadi tidak perlu instal Gradle lokal.

### Push ke GitHub & build otomatis (GitHub Actions)

Repo ini sudah berisi `.github/workflows/android-ci.yml` yang menjalankan `:app:assembleDebug`
(SDK 35 + NDK + CMake) pada setiap push ke `main`/`master` dan mengunggah APK debug sebagai artifact.

```bash
cd rrpro-eq
git init
git add .
git commit -m "Initial Rr Pro EQ: Compose rack UI, native DSP skeleton, Listen AI flow"
git branch -M main
git remote add origin https://github.com/Stev303/RRproEQ2.git
git push -u origin main
```

### Pilihan lain: `push-all-in-one.ps1` (paling tahan banting)

Cari zip terbaru di Downloads (lokal maupun OneDrive), validasi Git/zip/token, cek akses
repo sebelum push, dan menampilkan pesan gagal spesifik. Jalankan klik kanan → *Run with
PowerShell*. Token wajib scope **`repo` + `workflow`**.

### Pilihan lain: `push-from-downloads.ps1` (otomatis ekstrak zip)

Bila zip ada di folder Downloads, script ini yang mencari zip terbaru (`rrpro-eq*.zip`),
ekstrak otomatis, init git, dan push `--force`. Jalankan klik kanan → *Run with PowerShell*,
lalu tempel token saat diminta. Token **wajib scope `repo` + `workflow`** karena repo
berisi `.github/workflows/android-ci.yml` (push workflow tanpa scope `workflow` ditolak 403).

### Push cepat dari Windows (PowerShell)

1. Buat Personal Access Token di GitHub: **Settings → Developer settings → Personal access tokens**
   (classic: scope `repo`; fine-grained: permission **Contents** = Read and write).
2. Jalankan dari folder `rrpro-eq` (repo default sudah diisi `Stev303/RRproEQ2`):

```powershell
powershell -ExecutionPolicy Bypass -File .\push-to-github.ps1 -Token "ghp_xxxxxxxx"
```

Ganti repo bila perlu:

```powershell
powershell -ExecutionPolicy Bypass -File .\push-to-github.ps1 `
  -RepoUrl "https://github.com/Stev303/RRproEQ2.git" `
  -Token "ghp_xxxxxxxx"
```

Opsional: `-GitUser "nama" -GitEmail "email@domain.com" -Branch main -CommitMessage "pesan" -Force`.
Script otomatis: init git, set identitas lokal, `add` + commit, push ke `main`, lalu mengembalikan
remote ke URL bersih agar token tidak tertulis di `.git/config`.

> Buat repo di GitHub dalam keadaan **kosong** (jangan centang "Add README/.gitignore/license").
> Bila repo sudah berisi file awal, tambahkan `-Force` pada perintah di atas.

**Cara menjalankan yang benar:** ekstrak zip, buka folder `rrpro-eq`, klik kanan
`push-to-github.ps1` → *Run with PowerShell*, atau jalankan perintah dari PowerShell
yang berada di folder tersebut. Jangan dijalankan dari lokasi file lain.

**Troubleshooting singkat:**

| Gejala | Penyebab / solusi |
|---|---|
| `Cannot bind argument to parameter 'Path' because it is null` | Versi script lama saat menentukan folder; pakai zip terbaru dan jalankan dari dalam folder `rrpro-eq` |
| `Git tidak ditemukan` | Install Git for Windows: https://git-scm.com/download/win lalu buka ulang PowerShell |
| `403` / `Authentication failed` | PAT salah atau scope kurang (classic: `repo`); bersimpan kredensial lama: `git credential-manager erase https://github.com` |
| `! [rejected] main -> main (non-fast-forward)` | Repo sudah berisi commit; jalankan dengan `-Force` atau buat ulang repo kosong |
| Push berhasil tapi Actions gagal NDK/CMake | Pastikan semua file ter-push (termasuk `gradle/wrapper/` dan `app/src/main/cpp/`) |

Catatan saat push:

- `local.properties` (isi `sdk.dir`) dan `*.keystore/*.jks` sudah masuk `.gitignore` — jangan di-commit.
- APK rilis (signing) belum dikonfigurasi; tambahkan `signingConfigs.release` + Secrets bila diperlukan.
- Setelah workflow pertama selesai, unduh APK dari tab **Actions → Artifacts (rrproeq-debug-apk)**.
- Build unit test dijalankan dengan `continue-on-error` pada tahap awal; aktifkan penuh setelah test ditambahkan (lihat `docs/TESTING.md` §5).

---

## 3. Desain data model

Semua model domain `@Serializable (kotlinx.serialization)` sehingga satu kelas JSON yang sama
dipakai untuk penyimpanan lokal, ekspor/impor, dan transmisi ke DSP.

### 3.1 Rantai modul

```kotlin
enum class ModuleId { EQ, COMPRESSOR, LIMITER, CLARITY, VIRTUALIZER, SURROUND }

@Serializable data class EqBand(index, frequencyHz, gainDb, q, type: BandType)
@Serializable data class EqConfig(enabled, bypass, bandCount: EqBandCount, bands: List<EqBand>)

@Serializable data class CompressorConfig(enabled, bypass, thresholdDb, ratio, attackMs, releaseMs, kneeDb, makeupGainDb)
@Serializable data class LimiterConfig(enabled, bypass, ceilingDb, releaseMs, lookaheadMs, truePeak)
@Serializable data class ClarityConfig(enabled, bypass, presenceDb, harmonicAmount, tiltDb, targetKhz)
@Serializable data class VirtualizerConfig(enabled, bypass, width, depth, headphoneMode)
@Serializable data class SpatialConfig(enabled, bypass, mode: SurroundMode, blend, earlyLevel, decaySec)

@Serializable data class PresetConfig(
    id, name, author?, builtin, createdAtMs, globalBypass,
    order: List<ModuleId>,                 // urutan chain bisa di-reorder dari UI
    eq, compressor, limiter, clarity, virtualizer, spatial, note?
)
```

Aturan desain:

- **Satu `enabled` global modul + satu `bypass`**: `enabled` memutuskan blok DSP dilewati total,
  `bypass` memasukkan jalur dry (LED merah). UI rack memakai `bypass`; `enabled` untuk future gate.
- **Urutan chain** di `order`; graph native memproses dengan urutan tetap `EQ → Clarity → Comp → Limiter`
  (urutan fisik standar studio), sedangkan `order` dipakai untuk layout rack dan versi routing fasa lanjut.
- Satuan konservatif: dBFS untuk level, ms untuk waktu, rasio `S:1`, lebar stereo 0..1.

### 3.2 Listen AI

```kotlin
enum class AudioCharacter { VOCAL, ACOUSTIC, EDM_BASS, PODCAST, LIVE, UNKNOWN }

@Serializable data class SpectralPoint(bandIndex, hz, energyDb)
@Serializable data class Resonance(hz, gainExcessDb, q, kind: ResonanceKind)

@Serializable data class ListenAiResult(
    sampleMs, sampleRate, channels,
    character, confidence,
    bandEnergies: List<SpectralPoint>,
    crestFactorDb, dynamicRangeDb, rmsDbfs,
    resonances: List<Resonance>,
    bandRatios: Map<String, Float>,        // low / mid / high
    transientsPerSec,
    suggested: PresetConfig,
    appliedAtMs?
)
```

Fase UI (non-serializable, di `RuntimeState.kt`):

```kotlin
sealed interface ListenAiPhase {
    object Idle
    data class Capturing(progress, elapsedSec, targetSec, liveSpectrum: List<Float>)
    data class Analyzing(stage: String)
    data class Ready(result: ListenAiResult)
    data class Failed(reason: String)
}
data class AbCompareState(enabled, side: Char /*A=saran, B=sebelum*/, beforeSnapshot: PresetConfig?)
```

### 3.3 Runtime audio

```kotlin
data class AudioSessionInfo(
    sessionId, sampleRateHz, framesPerBuffer, outputLatencyMs,
    outputDevice, routingPath, globalBypass,
    systemEffects: Map<String, EffectSupport>, internalDspActive
)
data class LiveMeters(outputDbfsL, outputDbfsR, compReductionDb, limiterReductionDb,
                      limiterClipping, limiterActive)
```

---

## 4. Arsitektur singkat

```
┌────────────────────────── UI (Compose, main thread) ──────────────────────────┐
│ RackScaffold → Deck / EQ / Comp / Limiter / Clarity / Virtual / Space / Preset│
│        │ StateFlow<RackUiState>            │ aksi (slider, drag node, Listen)│
└────────┼────────────────────────────────────┼─────────────────────────────────┘
         ▼                                    ▼
┌─────────────────── RackViewModel (ViewModelScope, Dispatchers.Main.immediate) ─┐
│ mutateCurrent() → engine.apply(config) · repo.presets · analyzer.analyze()     │
└───────┬───────────────────────────────────────────────┬────────────────────────┘
        ▼                                               ▼
 AudioEngine                                    PresetRepository
  ├─ SystemEffectsController                    ├─ filesDir/presets/library.json
  │   Equalizer / Virtualizer /                 └─ DataStore: active_preset_id
  │   LoudnessEnhancer / DynamicsEffect
  └─ NativeDspBridge (JNI)                          ListenAiAnalyzer
        │                                            ├─ AudioRecord 44.1 kHz mono
        ▼                                            ├─ FFT 1024 + band energies
 librrproeqdsp.so  (real-time thread, no-heap)        ├─ crest / DR / transients
   Biquad[] EQ → exciter → Comp → Limiter            └─ ListenAiRecipe → PresetConfig
```

Detail lengkap: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

---

## 5. Catatan penting (baca sebelum lanjut pengembangan)

1. **Efek sistem Android tidak setara parametric EQ penuh** dan dukungannya vendor-dependent.
   Session `0` (output mix) sering tidak valid di banyak perangkat; pengamanan & pelaporan
   `EffectSupport.UNSUPPORTED/ERROR` sudah ada. Rincian: [`docs/AUDIO_ROUTING.md`](docs/AUDIO_ROUTING.md).
2. **Latensi nyata hanya muncul pada jalur playback internal** (Oboe/AudioTrack/ExoPlayer).
   Skeleton ini sudah menyediakan graph native + meter; pemasukan `AudioStreamCallback` Oboe
   ada di roadmap dan adalah syarat sebelum menyebut "low-latency DSP".
3. **Loopback audio yang diputar aplikasi** di Android umumnya butuh izin sistem `REMOTE_SUBMIX`;
   versi awal memakai mikrofon untuk Listen AI.
4. **Foreground service** wajib `FOREGROUND_SERVICE_MEDIA_PROCESSING` (Android 14+) dan
   notifikasi tidak boleh disembunyikan saat DSP aktif.

Panduan uji manual, perintah `adb`, dan kasus uji tiap modul: [`docs/TESTING.md`](docs/TESTING.md).

---

## 6. Roadmap fasa berikutnya

- [ ] Oboe `AudioStreamCallback` → `NativeDspBridge.renderStereo`, meter periodik dari callback.
- [ ] Mid-Side processing penuh untuk Virtualizer; konvolusi IR untuk Surround (Room/Stage/Hall).
- [ ] Snapshot A/B yang menampilkan delta parameter (diff) antar kedua sisi.
- [ ] Unit test `ListenAiRecipe` dan koefisien biquad; instrument test latensi dengan JetBenchmark.
- [ ] Persistensi pilihan urutan modul; tema warna per modul; haptic pada knob.
