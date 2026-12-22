<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" height="96" alt="Chart Replay Trainer Logo" />

# Chart Replay Trainer

**Aplikasi Android latihan trading historis bar-by-bar tanpa risiko, tanpa API key, dan dengan grading deterministik berbasis aturan.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![API Key](https://img.shields.io/badge/API%20Key-Opsional%20(Gratis)-2EBD85)](#sumber-data-historis--api-key-opsional)
[![Package](https://img.shields.io/badge/Package-com.chartreplay.madixau-FFB000)](#)
[![Author](https://img.shields.io/badge/Author-M4DI~UciH4-171A22?logo=github&logoColor=white)](https://github.com/RizkyEvory)

*Dibangun oleh **M4DI~UciH4** · [github.com/RizkyEvory](https://github.com/RizkyEvory)*

</div>

---

> **Pemberitahuan Kejujuran**
> - Alat latihan. Bukan sinyal, bukan nasihat keuangan.
> - Data historis mungkin tertunda — ini latihan, bukan live trading.
> - Skor adalah checklist berbasis aturan. Bukan probabilitas menang.
> - Hasil latihan tidak menjamin hasil trading nyata.
> - *Risk of loss*: trading forex/CFD/kripto dapat menyebabkan hilangnya seluruh modal.

---

## Ringkasan

**Chart Replay Trainer** adalah terminal latihan trading historis native Android dengan tema **Amber Terminal** (`#06070A` / `#FFB000`). Seluruh grafik candlestick dirender secara murni menggunakan **Jetpack Compose Canvas** — tanpa WebView dan tanpa library chart pihak ketiga.

Berbeda dari simulator biasa yang mudah memicu bias hindsight, setiap sesi memaksa disiplin proses: candle yang belum dibuka disembunyikan sebagai kotak abu-abu bertanda **`?`**, rencana trade dikunci permanen begitu ditekan **Commit Decision**, dan evaluasi disajikan dalam bentuk **checklist numerik 6 komponen** yang terpisah sepenuhnya dari hasil menang/kalah.

Aplikasi langsung siap digunakan **tanpa perlu registrasi akun maupun API key**.

---

## Fitur Utama

- **Pure Compose Canvas Chart** — Candlestick + volume opsional, *pinch-to-zoom*, *drag-scroll* terbatas pada bar yang sudah terbuka, *double-tap* reset viewport, crosshair OHLC, garis horizontal Entry/SL/TP, zona risiko/reward semi-transparan, serta sumbu waktu **WIB**.
- **Ghost Candles** — Candle yang belum dibuka tampil sebagai kotak abu-abu bertanda `?` tanpa membocorkan harga masa depan.
- **Anti-Lookahead & Anti-Hindsight State Machine** — Alur `IDLE → RUNNING → DECIDED (locked) → PLAYING → FINISHED`. Tidak ada tombol Edit/Undo setelah commit.
- **Validasi Harga Nyata (`RealPriceValidator`)** — Entry harus berada di rentang harga yang sudah terbuka, posisi sisi LONG/SHORT divalidasi ketat, serta jarak Stop Loss dibatasi `0.5 – 5.0 × ATR(14)`.
- **7 Mesin Strategi Deterministik** — Toggle overlay langsung di chart:
  - Smart Money Concepts (**SMC** — bobot 6)
  - Wyckoff Method (**WYK** — bobot 5)
  - Supply / Demand (**S&D** — bobot 5)
  - Volume Profile (**VP** — bobot 4)
  - Momentum Divergence (**DIV** — bobot 4)
  - Volatility Contraction Pattern (**VCP** — bobot 3)
  - Fibonacci Retracement (**FIB** — bobot 3)
- **Grading Deterministik (0–100)** — Checklist 6 komponen:
  1. Setup Quality (`0–30`)
  2. Entry Quality (`0–20`)
  3. SL Quality (`0–20`)
  4. TP Quality (`0–15`)
  5. Risk Sizing (`0–10`)
  6. Bias Alignment (`0–5`)
- **Aturan Outcome Konservatif (SL-First)** — Jika SL dan TP tersentuh pada candle yang sama, outcome otomatis tercatat **`LOSS (-1.0R)`**. Outcome dicatat terpisah dan tidak pernah mengubah skor proses.
- **Statistik Deterministik & Riwayat Lokal** — Distribusi grade (`A/B/C/D`), rata-rata R:R rencana, rata-rata risiko %, serta breakdown per strategi, simbol, dan arah — seluruhnya disimpan lokal via **Room**.
- **Ekspor & Impor Terbuka** — Ekspor sesi lengkap ke **JSON** (untuk reproduksi ulang lintas perangkat), ekspor statistik ke **CSV** deterministik, serta impor **CSV custom** melalui Android Storage Access Framework (tanpa izin penyimpanan luas).
- **Privasi & Keamanan Bawaan** — `allowBackup=false`, `cleartextTrafficPermitted=false` (HTTPS-only), tanpa analitik, iklan, atau pelacak.

---

## Hukum Integritas (Accuracy Axioms)

| Kode | Prinsip | Penegakan di Kode |
| :--- | :--- | :--- |
| **A1** | **No Lookahead** | `ReplayEngine.visibleCandles()` hanya meneruskan slice `0..commitIndex` inklusif ke `Grader`. |
| **A2** | **No Hindsight Bias** | Setelah commit, `Decision` bersifat immutable dan semua input dikunci. |
| **A3** | **Deterministic Grading** | Input sama selalu menghasilkan skor dan checklist identik (0 randomness). |
| **A4** | **Real Prices Only** | Entry/SL/TP divalidasi terhadap range candle dan batas `ATR(14)`. |
| **A5** | **No Fake Feedback** | Setiap poin dijelaskan sebagai checklist numerik eksplisit. |
| **A6** | **Reproducible** | Ekspor JSON memuat seluruh candle, keputusan, skor, dan outcome. |
| **A7** | **No Promises** | Tidak ada klaim hasil profit atau probabilitas menang. |
| **A8** | **Rule-Based Only** | Seluruh engine murni aturan matematis tanpa model adaptif. |

---

## Sumber Data Historis & API Key (Opsional)

Kripto, saham IDX, arsip latihan offline, dan CSV custom berjalan langsung **tanpa API key**. Kunci API **Twelve Data (gratis)** hanya **opsional** jika Anda ingin menarik data historis tambahan untuk Forex & Logam (`XAUUSD`, `XAGUSD`, `EURUSD`, `GBPUSD`, `USDJPY`).

| Kelas Aset | Sumber Data | API Key | Keterangan |
| :--- | :--- | :--- | :--- |
| **Kripto** (`BTCUSDT`, `ETHUSDT`, `BNBUSDT`, `SOLUSDT`) | Binance Public REST `/api/v3/klines` (fallback `data-api.binance.vision`) | **Tidak perlu** | Gratis, publik, langsung aktif lewat HTTPS. |
| **Saham IDX / LQ45** (`BBCA.JK`, `BBRI.JK`, `BMRI.JK`, `TLKM.JK`, dll.) | Yahoo Finance Chart Endpoint + Arsip Offline Bawaan | **Tidak perlu** | Tetap dapat dipakai 100% offline. |
| **Forex & Logam** (`XAUUSD`, `XAGUSD`, `EURUSD`, `GBPUSD`, `USDJPY`) | [Twelve Data](https://twelvedata.com/) REST `/time_series` + Arsip Offline | **Opsional (Gratis)** | Bisa pakai arsip offline atau kunci Basic gratis Twelve Data. |
| **Simbol Custom** | Import file **CSV** lokal | **Tidak perlu** | Format header: `t,o,h,l,c,v` (minimal 20 baris). |

### Cara Mendapatkan API Key Twelve Data (Gratis & Opsional)

1. Buka [https://twelvedata.com/](https://twelvedata.com/) lalu klik **Sign Up** / **Get free API key**.
2. Daftar menggunakan email Anda dan verifikasi akun bila diminta.
3. Masuk ke **Dashboard Twelve Data** → buka menu **API Keys**.
4. Salin **API Key** pada paket **Basic (Free)** Anda.
5. Di aplikasi **Chart Replay Trainer**, buka tab **Setelan** → bagian **Twelve Data Key (Forex/XAU)**.
6. Tempelkan API key lalu tekan **Simpan ke Keystore**.
   - Kunci dienkripsi secara lokal menggunakan **Android Keystore (AES-256/GCM)** dan hanya dikirim ke endpoint HTTPS resmi `api.twelvedata.com`.
7. Kembali ke tab **Replay**, pilih `XAUUSD` / `EURUSD` / pair lainnya, lalu tekan tombol refresh.

> **Catatan Keamanan:** Jangan pernah menyimpan API key pribadi di source code atau mem-push ke repository publik.

### Format CSV Custom

Siapkan file `.csv` dengan header berikut untuk berlatih menggunakan dataset Anda sendiri secara offline:

```csv
t,o,h,l,c,v
1735783200000,2650.10,2658.40,2648.00,2655.30,1240
1735786800000,2655.30,2662.00,2652.50,2659.80,1580
```

- Kolom `t` menerima epoch milidetik, epoch detik, atau tanggal ISO (`yyyy-MM-dd`, `yyyy-MM-dd HH:mm:ss`).
- Kolom `v` (volume) bersifat opsional.
- Minimal **20 baris** candle agar perhitungan `ATR(14)` dan replay berjalan valid.
- Impor melalui menu **Setelan → Import CSV Historis Custom → Pilih File CSV**.

---

## Arsitektur & Struktur Proyek

Arsitektur: **Single-Module MVVM** + **StateFlow** + **Manual DI** (`AppModule`).

```text
app/src/main/java/com/maditrade/replay/
├── MainActivity.kt
├── ReplayApp.kt
├── di/
│   └── AppModule.kt
├── domain/
│   └── Models.kt                    # Candle, Decision, GradeResult, SymbolCatalog
├── data/
│   ├── db/                          # Room Entities, ReplayDao, ReplayDatabase
│   ├── keys/                        # KeyVault (Android Keystore AES/GCM)
│   ├── prefs/                       # UserPreferences (DataStore)
│   ├── provider/                    # Binance, Yahoo, TwelveData, CsvImport, Lq45Asset
│   └── repo/                        # ReplayRepository
├── engine/
│   ├── strategies/                  # 7 mesin strategi deterministik (StrategyEngine)
│   ├── grading/                     # Grader & RealPriceValidator
│   ├── replay/                      # ReplayEngine & OutcomeTracker (SL-first)
│   ├── stats/                       # StatisticsCalculator & ekspor CSV
│   └── export/                      # SessionJsonCodec (JSON replayable)
├── ui/
│   ├── theme/                       # Amber Terminal Color, Type (Inter + JetBrains Mono), Theme
│   ├── chart/                       # Pure Compose Canvas Candlestick Chart + Ghost Bars
│   ├── components/                  # GradeBadge, LockBadge, ReplayBar, ChecklistFeedbackCard
│   ├── screens/                     # Home, Replay, History, Stats, Settings & About
│   ├── nav/                         # ReplayNavHost
│   └── ReplayViewModel.kt
└── util/
    ├── Atr.kt                       # ATR(14), EMA, RSI, Volume rata-rata
    ├── SwingDetector.kt             # Deteksi swing kausal tanpa lookahead
    └── TimeUtils.kt                 # Format waktu WIB & utilitas numerik
```

---

## Stack Teknologi

| Komponen | Library / Versi |
| :--- | :--- |
| **Bahasa** | Kotlin `2.4.21` |
| **UI** | Jetpack Compose BOM `2026.06.01` + Material 3 |
| **Navigasi** | Navigation Compose `2.8.9` |
| **Database Lokal** | Room `2.7.0` (KSP `2.3.14`) |
| **Preferensi** | DataStore Preferences `1.1.7` |
| **Networking** | OkHttp `4.10.0` (HTTPS-only) |
| **JSON** | Moshi `1.15.2` & Android `org.json` |
| **Async** | Kotlin Coroutines `1.10.2` |
| **Tipografi** | `Inter` & `JetBrains Mono` (bundled lokal di `res/font/`) |
| **Testing** | JUnit `4.13.2`, Robolectric `4.16.1`, Coroutines Test |
| **Build Tool** | Android Gradle Plugin `9.1.1` |

---

## Cara Build & Menjalankan Unit Test

### Prasyarat
- Android Studio terbaru (kompatibel AGP 9.x & JDK 17+)
- Android SDK terpasang (`ANDROID_SDK_ROOT` dikonfigurasi)

### Clone Repository

```bash
git clone https://github.com/RizkyEvory/Chart-Replay-Trainer.git
cd Chart-Replay-Trainer
```

### Build APK Debug

```bash
./gradlew :app:assembleDebug
```

Hasil APK:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Jalankan Seluruh Unit Test Akurasi

```bash
./gradlew :app:testDebugUnitTest
```

Suite pengujian mencakup:
- `GraderTest` — Determinisme 100 panggilan identik, tier risiko, skor TP R:R.
- `RealPriceValidatorTest` — Penolakan SL `< 0.5 × ATR`, SL `> 5.0 × ATR`, sisi terbalik, dan harga di luar range.
- `ReplayEngineTest` — Bukti *no-lookahead* (perubahan ekstrem pada candle masa depan tidak mengubah skor), *anti-hindsight* (locked), dan skor tetap pasca-outcome.
- `OutcomeTrackerTest` — Aturan konservatif *SL-first* pada candle yang menyentuh SL & TP bersamaan.
- `StrategyFixturesTest` — Trigger dan determinisme 7 mesin strategi.
- `StatisticsTest` — Ekspor CSV identik byte-per-byte dan pemisahan kualitas proses dari outcome.

### Build Release & Signing

Konfigurasi signing release di `app/build.gradle.kts` membaca kredensial dari environment variables (tidak di-hardcode di repository):

```bash
export KEYSTORE_PATH=/path/ke/upload-key.jks
export STORE_PASSWORD=password_keystore_anda
export KEY_PASSWORD=password_alias_anda

./gradlew :app:assembleRelease
```

---

## Lisensi & Atribusi

Didesain dan dikembangkan oleh **M4DI~UciH4** — [https://github.com/RizkyEvory](https://github.com/RizkyEvory).

*Gunakan proyek ini semata-mata sebagai sarana edukasi dan latihan disiplin proses trading. Segala keputusan finansial di pasar nyata sepenuhnya menjadi tanggung jawab pengguna.*
