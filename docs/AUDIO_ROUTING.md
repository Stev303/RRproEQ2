# AUDIO_ROUTING.md — Android Audio Routing, Batasan, dan Keputusan Desain

Dokumen ini menjelaskan fakta teknis yang membentuk arsitektur Rr Pro EQ, agar tim
tidak mengasumsikan kemampuan yang sebenarnya tidak ada di platform.

## 1. Model routing audio Android

```
[App A: ExoPlayer/AudioTrack] ─┐
[App B: Spotify] ───────────────┼─► AudioFlinger mixer ─► HAL ─► DAC/codec ─► speaker/BT/USB
[Efek session 0 (output mix)] ─┘        ▲
                                          │ efek per-session menempel sebelum mixer
[Rr Pro EQ player internal: Oboe/AudioTrack] ─► graph DSP internal ─► mixer
[Rr Pro EQ effects sistem: Equalizer/Virtualizer/...] ─► sesi target
```

- **Per-session effect**: `Equalizer(0, sessionId)`, `Virtualizer(0, sessionId)`,
  `LoudnessEnhancer(sessionId)`, `DynamicsEffect(sessionId, preset)` menempel ke satu
  sesi pemutar. Sesuai untuk player milik aplikasi sendiri.
- **Session `0` (output mix)**: beberapa efek menerima `sessionId = 0` dan berjalan di
  jalur campuran keluar. Dukungan **vendor-dependent**: banyak ROM membatalkan attach
  atau mengabaikan parameter; hasil tidak bisa dijamin. Rr Pro EQ tetap mencoba `0`
  saat start dan melaporkan status sebenarnya ke UI.
- **Bluetooth A2DP/BLE headset**: pemrosesan terjadi di ponsel sebelum encoder; DSP
  di headset tetap milik perangkat dan tidak dapat dikendalikan aplikasi. Efek aplikasi
  tetap terdengar, tapi latensi dan karakter terbatas codec.
- **USB DAC**: stream PCM dikirim ke DAC; DSP internal aplikasi paling terukur dan rendah
  latensi pada jalur ini.

## 2. API efek sistem yang dipakai `SystemEffectsController`

| Efek | API | Yang bisa diatur | Keterbatasan |
|---|---|---|---|
| `Equalizer` | 9 | Level band (mB); jumlah band & frekuensi pusat ditentukan vendor | Graphic, bukan parametric; Q tidak terbuka; sering tidak tersedia di session 0 |
| `Virtualizer` | 9 | Strength 0–1000 | Efek stereo enhancement dasar; `hasEffect()` bisa false; lebih cocok headphone |
| `LoudnessEnhancer` | 19 | Target gain (mB) | Satu penguatan global; tidak ada karakter tonal |
| `DynamicsEffect` | 28 | Preset (generic/movie/game/spoken…) | Tidak ada Threshold/Ratio/Attack publik; hanya fallback, bukan pengganti Compressor |
| `Visualizer` (tidak dipakai di skeleton) | 9 | Capturuk spektrum read-only | Hanya visual, tidak memproses; pada sebagian perangkat butuh izin |

Konsekuensi desain: parameter studio (Q, attack/release numerik, lookahead, exciter,
mid-side, IR reverb) **wajib** di graph native; efek sistem hanya pelengkap/indikator.

## 3. Mengapa butuh graph DSP internal (C++/Oboe)

Android tidak menyediakan API untuk: parametric EQ per band dengan Q, feedforward
compressor dengan attack/release eksplisit, lookahead limiter, harmonic exciter,
mid-width processing, dan convolution reverb. Solusi Rr Pro EQ:

1. Pemutaran internal (fasa berikutnya) lewat **Oboe `AudioStreamCallback`** atau
   `AudioTrack` low-latency; buffer dikirim ke `NativeDspBridge.renderStereo()`.
2. Graph C++ bebas alokasi di audio thread; parameter di-set dari main thread dengan
   sinkronisasi ringan (atomic flag / double).
3. Meter dihitung native, dik throttle ke UI (~5–10 Hz).

Catatan jujur: tanpa player internal, aplikasi **tidak dapat** memproses keluaran
aplikasi musik lain secara global. Equalizer session-0 adalah upaya terbaik pada level
sistem dan bersifat opsional/fallback. Aplikasi EQ global yang mengklaim memproses
semua output umumnya memakai akses khusus (root/mod) atau hanya efek session 0.

## 4. Sumber latensi dan cara menekannya

| Titik | Khas | Mitigasi Rr Pro EQ |
|---|---|---|
| Buffer app (`AudioTrack` frames) | 20–100 ms | Oboe `PerformanceMode.LOW_LATENCY`, buffer kecil di callback |
| Mixer HAL / resample | beberapa–puluhan ms | Pakai sample rate native perangkat (`PROPERTY_OUTPUT_SAMPLE_RATE`) |
| Codec A2DP | 80–250 ms | Tidak bisa dikurangi app; tandai routing `bluetooth-a2dp` di UI |
| USB DAC | ~5–20 ms | Jalur paling ideal untuk DSP waktu nyata |
| Speaker + EQ DSP vendor | bervariasi | Ditampilkan sebagai info, bukan diklaim nol-latensi |

`AudioEngine` menampilkan sample rate, frames/buffer, dan latensi estimasi
`AudioManager.getOutputLatency(MODE_MUSIC)` agar pengguna melihat kondisi nyata.

## 5. Capture untuk Listen AI

- **Mikrofon (`MediaRecorder.AudioSource.MIC`)**: dipakai pada skeleton. Cocok untuk
  vokal langsung/akustik, tetapi menyerap noise ruangan.
- **Loopback internal (`MediaRecorder.AudioSource.REMOTE_SUBMIX`)**: butuh izin
  `android.permission.CAPTURE_AUDIO_OUTPUT` yang merupakan signature/system permission;
  tidak tersedia untuk aplikasi biasa di Play Store. Jangan diandalkan.
- **Alternatif sah**:
  1. File/stream yang diputar sendiri: dekode PCM (ExoPlayer `AudioProcessor` atau
     `MediaExtractor`+`AudioTrack`) dan analisis buffer pra-DAC.
  2. Pilihan berkas audio lewat `OpenDocument`, decode ke PCM 16-bit, lalu pipeline FFT.
- `RECORD_AUDIO` diminta runtime saat tombol Listen AI pertama ditekan.

## 6. Izin dan foreground service (targetSdk 35)

| Izin | Alasan |
|---|---|
| `MODIFY_AUDIO_SETTINGS` | Membuat/mengaktifkan efek audio sistem |
| `RECORD_AUDIO` | Capture sampel Listen AI |
| `FOREGROUND_SERVICE` | Service DSP latar belakang |
| `FOREGROUND_SERVICE_MEDIA_PROCESSING` | Wajib Android 14+ untuk service pemrosesan media |
| `POST_NOTIFICATIONS` | Notifikasi status service (Android 13+ request runtime) |
| `WAKE_LOCK` | Opsional, mencegah CPU tidur saat DSP jalan (fasa lanjut) |

Service memakai `startForeground(id, notification, FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)`;
notifikasi harus tetap ada selama engine aktif.

## 7. Matriks keputusan routing

| Skenario | Jalur yang dipakai |
|---|---|
| Player internal app (file/stream sendiri) | Oboe/AudioTrack → graph native → output; efek sistem opsional pada session player |
| Headphone kabel / USB DAC | Graph native prioritas; Virtualizer sistem sebagai indikator pendamping |
| Bluetooth A2DP/BLE | Parameter native tetap diproses; tampilkan peringatan latensi codec |
| Perangkat tanpa efek sistem | Semua modul di graph native; LED sistem menunjukkan `UNSUPPORTED`, UI tidak crash |
| Listen AI dari suara langsung | Mikrofon 44.1 kHz mono → FFT → resep |
| Listen AI dari lagu di perangkat | Fasa berikut: decode file → analisis buffer (tanpa loopback SUBMIX) |
