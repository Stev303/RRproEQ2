# TESTING.md — Rencana dan Cara Menguji Rr Pro EQ

## 1. Prasyarat build

- Android Studio (Ladybug atau lebih baru), JDK 17, NDK 26+, CMake 3.22+.
- `./gradlew :app:assembleDebug` sukses; pasang ke perangkat fisik (rekomendasi headphone/USB DAC)
  atau emulator dengan ARM image / API 26–35.
- Izin: saat pertama menjalankan Listen AI, setujui `RECORD_AUDIO`; di Android 13+ setujui
  notifikasi agar service DSP terlihat.

## 2. Kasus uji manual (smoke test alpha)

| # | Modul | Langkah | Ekspektasi |
|---|---|---|---|
| T1 | Engine status | Buka app → Deck | Kartu Session menampilkan sample rate, buffer frames, device; peta efek sistem terisi; LED DSP hijau |
| T2 | Global bypass | Tekan switch Bypass Global | Status bar berubah merah "Global Bypass"; semua modul diam; switch OFF mengembalikan jalur |
| T3 | EQ band count | Tab EQ → pilih 5/10/16/31 band | Jumlah node pada kurva berubah; label EQ memperbarui judul |
| T4 | EQ drag | Seret node ke atas/bawah | Garis gain bergerak; slider Gain menyamai nilai; kurva smooth tersambung antar node |
| T5 | EQ Q | Pilih band, gerakkan slider Q | Nilai Q berubah (0.4–4.0); sinyal uji menyempit/melebar pada frekuensi band |
| T6 | EQ Flat | Tekan Reset/Flat | Semua node kembali 0 dB; slider Q tetap |
| T7 | Compressor | Geser Threshold/Ratio/Attack/Release/Makeup | Nilai teks dB/ms/R:1 akurat; panel GR menampilkan strip aktif saat sinyal ada |
| T8 | Limiter | Putar ceiling dekat 0 dBFF, putar nada uji penuh | LED Clip/red menyala saat over; attenuation strip naik; tidak ada suara pecah |
| T9 | Clarity | Naikkan Presence & Harmonic | Pita presence naik; preview kurva kuning mengembang; bypass mengembalikan warna |
| T10 | Virtualizer | Naikkan Width/Depth | Visual stereo melebar; mode headphone switch aktif |
| T11 | Surround | Pilih Room/Stage/Hall/Plate | Lingkar spatial berubah ukuran; blend/decay tersimpan |
| T12 | Reorder | Tekan panah naik/turun pada kartu modul | Urutan `order` di `PresetConfig` berubah; tata letak chain sesuai |
| T13 | Listen AI izin | Tap "Mulai Listen AI" tanpa izin | Sistem memunculkan dialog RECORD_AUDIO; setelah izin, rekaman mulai |
| T14 | Capture | Proses 5/8/10 dtk | Bilah spektrum bergerak, progress bar penuh, lalu pindah ke Analyzing |
| T15 | Hasil AI | Saat Ready | Karakter, confidence, crest, dynamic range, RMS, daftar resonansi tampil; saran diterapkan ke current |
| T16 | A/B | Setelah Ready, toggle A/B | Side B = snapshot sebelum; parameter berganti; side A = saran; tekan Buang untuk reset |
| T17 | Commit | Tekan "Pakai Saran" | `current` = saran; siap disimpan sebagai preset |
| T18 | Preset bawaan | Tab Presets → muat tiap bawaan | Parameter tiap modul berubah sesuai preset (mis. EDM Boost bass + compressor ratio 5) |
| T19 | Simpan kustom | Isi nama → Simpan | Muncul di daftar sebagai Kustom; ID tersimpan di DataStore aktif |
| T20 | Ekspor/impor | Ekspor JSON, hapus satu preset, impor ulang | Preset kembali; ID duplikat mendapat UUID baru; tidak menimpa bawaan |
| T21 | Fallback | Perangkat/emulator tanpa efek sistem | LED Equalizer/Virtualizer/Loudness menunjukkan UNSUPPORTED; tidak ada crash |
| T22 | Latar belakang | Tekan home saat engine aktif | Notifikasi service mediaProcessing tampil; kembali ke app state tetap utuh |

## 3. Perintah diagnostik `adb`

```bash
# Status audio: sample rate, buffer perangkat, output aktif
adb shell dumpsys audio | grep -iE "sample rate|frames per buffer|output latency|device"

# Detail flinger / efek aktif
adb shell dumpsys media.audio_flinger | head -120

# Log khusus Rr Pro EQ
adb logcat -v time | grep -iE "rrproeq|AudioEngine|DspGraph"

# Pasang ulang cepat
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Cek izin runtime (perangkat terdaftar)
adb shell dumpsys package com.rrpro.eq | grep -A2 "RECORD_AUDIO\|MEDIA_PROCESSING"
```

## 4. Sinyal uji yang disarankan

1. **Sine sweep 20 Hz–20 kHz** (aplikasi tone generator) → memverifikasi bentuk EQ dan
   resonansi yang ditandai Listen AI.
2. **Nada 1 kHz 0 dBFS** → memicu limiter clip indicator.
3. **Sampel nyata**: vokal, akustik, lagu EDM, podcast → mengecek klasifikasi karakter
   (`VOCAL/ACOUSTIC/EDM_BASS/PODCAST/LIVE`) pada T14–T15.
4. (Opsional) aplikasi analisis spektrum seperti Spectroid untuk membandingkan kurva EQ.

## 5. Rencana unit test (fasa berikutnya)

| Test | Target |
|---|---|
| `biquadCoefficientsTest` | Peaking +12 dB pada 1 kHz stabil; shelf tidak melebihi dB target; tidak NaN di 20 Hz/19 kHz |
| `compressorReductionTest` | Sinyal di atas threshold → reduction > 0; di bawah → 0; attack/release mengikuti waktu |
| `limiterCeilingTest` | Output puncak ≤ ceiling + margin true-peak |
| `presetJsonRoundTrip` | `PresetConfig` seri → deseri identik; preset lawas dengan field baru tidak gagal (ignoreUnknownKeys) |
| `recipeDeterminismTest` | Fitur masukan sama → resep identik; resonansi > ambang selalu dipotong |
| `bandMappingTest` | Mapping EQ band ke Equalizer sistem berada dalam `bandLevelRange` |

## 6. Instrument test & performa

- Latensi loopback: pasang kabel audiojack (atau USB loopback), ukur waktu picu–echo;
  target jalur internal < 40 ms di perangkat low-latency.
- Beban CPU: `adb shell top -m 10` saat `renderStereo` jalan pada 48 kHz stereo; graph
  target < 5% satu inti kelas menengah.
- Memori: tidak ada alokasi di `processStereo` (periksa dengan allocator native /
  `malloc` watchdog); JNI hanya memakai array yang dibatasi ukuran buffer.

## 7. Celah yang diketahui pada skeleton ini (lihat README Roadmap)

- `renderStereo` belum terhubung ke callback Oboe/AudioTrack; meter saat ini idle bila
  tidak ada jalur playback internal.
- `DynamicsEffect` sistem belum memetakan parameter Compressor (hanya status dukungan).
- Virtualizer/Surround native (Mid-Side, IR convolusi) masih slot placeholder; UI dan
  state model sudah lengkap.
- Listen AI loopback internal menunggu jalur decode file/player (bukan REMOTE_SUBMIX).
