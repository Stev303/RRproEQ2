# ARCHITECTURE.md — Rr Pro EQ

## 1. Lapisan

| Lapisan | Komponen | Tanggung jawab |
|---|---|---|
| Presentation | `RackScaffold`, `DeckScreen`, `EqScreen`, … `components/` | Render state, gesture (drag node EQ, knob), SAF launchers |
| State holder | `RackViewModel` (AndroidViewModel) | Satu sumber `RackUiState`; mutasi → engine + repo; A/B snapshots |
| Domain model | `domain/model/*.kt` | Struktur data serializable, tidak sadar Android |
| Audio orchestration | `audio/AudioEngine.kt` | Menghubungkan efek sistem dan graph native; menyiarkan `AudioSessionInfo` & `LiveMeters` |
| Effects system | `audio/SystemEffectsController.kt` | Wrap `Equalizer`, `Virtualizer`, `LoudnessEnhancer`, `DynamicsEffect`; fallback per-perangkat |
| Real-time DSP | `cpp/*` + `audio/NativeDspBridge.kt` | Graph C++ bebas-alokasi di audio thread; JNI hanya set parameter dan meter |
| Feature AI | `audio/ListenAiAnalyzer.kt`, `audio/ListenAiRecipe.kt` | Rekam PCM → FFT/fitur → resep preset |
| Persistence | `data/PresetRepository.kt` | JSON library di `filesDir`, DataStore untuk ID aktif |
| Service | `service/AudioForegroundService.kt` | Menjaga proses saat background (mediaProcessing) |

## 2. Alur data saat perubahan parameter

```
Slider/Knob/EQ drag
      │ (main thread)
      ▼
RackViewModel.mutateCurrent { copy(...) }
      │
      ├─ _ui.update { ... }                → Compose recomposition
      └─ engine.apply(preset)
            ├─ SystemEffectsController.apply(preset)   (session effects, thread aman)
            └─ NativeDspBridge:
                 clearEq → configureEqBand(...)
                 applyCompressor / applyLimiter / applyClarity
                 setBypass(module, bypass)
```

Prinsip: UI state adalah sumber kebenaran; DSP menerima salinan parameter, bukan sebaliknya.
Perubahan parameter di native bersifat **lock-free**: nilai di-set pada variabel atomik/double;
callback proses hanya membaca.

## 3. Threading

| Thread | Pekerjaan |
|---|---|
| Main/UI | Compose, gesture, ViewModel state, SAF, dialog preset |
| ViewModelScope (Main.immediate / IO) | Repo JSON/DataStore, siklus hidup engine, polling meter 200 ms (sementara; produksi: dari callback audio) |
| Audio thread (Oboe/AudioTrack callback, fasa berikut) | `processStereo()` C++ — tanpa alokasi heap, tanpa JNI balik kecuali meter throttled |
| Rekam Listen AI | `AudioRecord.read` di coroutine `Dispatchers.IO`, FFT blok per-chunk |

Polling meter 200 ms pada skeleton hanya untuk demo layar; pada implementasi Oboe, meter
dihitung di callback dan dikirim ke UI lewat channel/throttle (mis. 10 Hz) agar tidak membebani
audio thread.

## 4. Graph DSP native

Urutan tetap di `dsp_graph.cpp::processStereo`:

```
input ──> EQ biquad cascade (0..31 band)
       ──> Clarity exciter (tanh harmonic pada presence)
       ──> Compressor (envelope feedforward per channel)
       ──> Limiter (lookahead ring buffer, brickwall)
       ──> output
```

- Bypass per modul memakai array `std::atomic<bool>` (0 EQ, 1 Comp, 2 Limit, 3 Clarity, 4 Virtual, 5 Spatial).
- `readMeters()` mengembalikan `[compReductionDb, limiterReductionDb, peakDbL, peakDbR]`.
- JNI surface: `nativeCreate/nativeRelease/nativeSetBypass/nativeConfigureEqBand/nativeClearEq/
  nativeConfigureCompressor/nativeConfigureLimiter/nativeConfigureClarity/nativeRenderStereo/
  nativeReadMeters`.

`Virtualizer` dan `Surround` pada skeleton terhubung ke efek sistem dan visual UI; implementasi
native Mid-Side serta konvolusi IR adalah fasa berikutnya (titik integrasi sudah disediakan di
`DspGraph` dengan slot modul 4–5 dan flag bypass-nya).

## 5. Status engine & fallback

`AudioEngine.start(sessionId)` mengumpulkan:

- `AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE`, `PROPERTY_OUTPUT_FRAMES_PER_BUFFER`
- `AudioManager.getOutputLatency(MODE_MUSIC)`
- Device output aktif (speaker / A2DP / BLE / USB)
- Peta dukungan efek dari `SystemEffectsController.supportMap()`

Bila sebuah efek sistem gagal dibuat (mis. `DynamicsEffect` di bawah API 28 atau tidak ada vendor
implementasi), `AudioSessionInfo.systemEffects` menandai `UNSUPPORTED`/`ERROR` dan UI menampilkan
LED redup; parameter tetap dikerjakan graph native bila jalur playback internal aktif.

## 6. Preset

- Built-in deterministik (id `builtin.*`): Flat Reference, Vocal Warm, EDM/Bass Pump,
  Podcast Broadcast, Live Stage, Akustik Ruang.
- Kustom: `filesDir/presets/library.json` (`LibraryFile(presets: List<PresetConfig>)`).
- DataStore `rrproeq_prefs` → `active_preset_id`.
- Ekspor: SAF `CreateDocument("application/json")`; impor: `OpenDocument()`; ID duplikat
  diganti UUID agar tidak menimpa preset lama.

## 7. Struktur state A/B Listen AI

1. `startListenAnalysis()` merekam; hasil `Ready` → `suggested` disimpan, `ab.beforeSnapshot = current`.
2. Side A = saran terbaru; side B = snapshot sebelum analisis.
3. `setAbSide('A'|'B')` menerapkan preset terpilih ke engine.
4. `commitSuggestion()` menyalin saran menjadi `current`; `discardSuggestion()` kembali ke snapshot.
