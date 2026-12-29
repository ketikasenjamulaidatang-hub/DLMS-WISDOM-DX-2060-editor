# Wisdom DSP — Android Controller untuk DLMS WISDOM DX-2060

Aplikasi Android (Kotlin + Jetpack Compose) yang dibangun ulang mengikuti tampilan dan alur **WISDOM DX-2060 DSP Processor Editor V1.03** dengan dukungan penuh **2 Input (`InA`, `InB`) × 6 Output (`Out1`–`Out6`)**.

> 📥 **[Download APK Terbaru di GitHub Releases →](../../releases/latest)**  
> *(Versi APK akan otomatis diperbarui di halaman **Releases** setiap kali ada update baru di branch `main`.)*

---

## ✨ Fitur Utama

| Tab / Menu | Fungsi |
| :--- | :--- |
| **Gain** | Grafik respons frekuensi *Input & Output* + fader `-60 dB` s.d. `+12 dB`, LED level meter, tombol **Normal / Invert** (Phase), dan **Mute** untuk `InA`, `InB`, `Out1`–`Out6`. |
| **Gate** | Kurva transfer noise gate interaktif + kontrol **Threshold, Attack, Hold, Release** untuk `InA` & `InB`. |
| **Comp** | Kurva transfer kompresor interaktif + meter `Out1`–`Out6` + kontrol **Threshold, Attack, Ratio, Knee, Release**. |
| **Delay** | Indikator knob putar + fader delay `InA/InB` & `Out1–Out6` dengan konversi satuan **`ms`**, **`m`**, dan **`ft`**. |
| **Matrix** | Diagram alir sinyal interaktif (`GAIN`, `GATE`, `HP/LP`, `XOVER`, `PEQ`, `COMP`, `PHASE`, `DELAY`, `MUTE`) + tombol routing `InA`/`InB` → `Out1`–`Out6`. |
| **InA / InB** | **8-band PEQ** dengan kurva magnitude & phase berbasis *biquad*, titik node yang bisa digeser, **HPF/LPF** (slope BW/LK/BS 12–48 dB/oct), *EQ Bypass*, *EQ Reset*, dan *Overlay*. |
| **Out1 – Out6** | **9-band PEQ** + **HPF/LPF Crossover** + **Gain/Phase/Mute** untuk masing-masing kanal output. |
| **Menu Console** | **Link**, **Copy**, **Lock (PIN)**, **Setting ID/IP & Baud Rate**, **Test Tone**, **Channel Name**, **Bahasa (EN / ID)**, **Preset (`F00` & `U01–U30`)**, **Export JSON**, dan mode **Demo**. |
| **Capture & Send Raw Hex** | Rekam paket **TX / RX / RAW** mentah, tambah **Event Marker** (`+Gain`, `+PEQ`, `+XOVER`, dll.), kirim paket hex bebas (**Send Raw Hex**), tombol cepat 1x tap, dan **Copy / Share `.txt`**. |

---

## 🔌 Koneksi Hardware (WISDOM DX-2060 / Uji DX-2069)

Aplikasi mendukung 2 metode koneksi langsung dari Android:

1. **USB-OTG RS232 Serial** (tanpa driver tambahan)
   - Chip yang didukung: **CH340/CH341, CP210x, FTDI, Prolific PL2303, CDC-ACM**
   - Parameter serial default: **`115200 baud, 8N1`** *(dapat diubah di menu **Setting ID/IP**: `115200 / 57600 / 38400 / 19200 / 9600`)*
2. **LAN / TCP-IP Bridge** (Wi-Fi yang sama)
   - Masukkan **IP Address** (default `192.168.1.101`) & **TCP Port** (otomatis memindai `5000, 4001, 8899, 8080, 23`).

### Protokol RS232 yang Diimplementasikan (`0x41–0x4A`)

Format frame **9 byte**: `7B 7D [ID] [CMD] [D1] [D2] [D3] 7D 7B` (jeda perintah ≥ 25 ms, ID `1–254`).

| CMD | Fungsi | Status |
| :--- | :--- | :--- |
| `0x41` | Gain Control (`+` / `-`) | ✅ Live ke hardware |
| `0x42` | Mute Control (In/Out) | ✅ Live ke hardware |
| `0x43` | Load Preset (`F00` / `U00–U30`) | ✅ Live ke hardware |
| `0x44` | Input Volume absolut (`-60..+12 dB`) | ✅ Live ke hardware |
| `0x45` | Output Volume absolut (`-60..+12 dB`) | ✅ Live ke hardware |
| `0x48` | Query Gain | ✅ Live ke hardware |
| `0x49` | Query Mute | ✅ Live ke hardware |
| `0x4A` | Query Now Preset | ✅ Live ke hardware |

> **Catatan Kompatibilitas:** Parameter **PEQ, Crossover (HPF/LPF), Gate, Comp, Delay, Matrix, Phase, Test Tone, dan Store Preset** saat ini berjalan penuh di editor & tersimpan dalam preset lokal Android (`U01–U30`), karena kode biner khususnya tidak tercantum dalam dokumentasi *RS232 Extend Remote Control Protocol* standar DX-2060. Gunakan fitur **Capture & Send Raw Hex** untuk merekam/menguji respons tambahan langsung dari unit DX-2060 / DX-2069 Anda.

---

## 🛠️ Capture Log Paket Data

1. Sambungkan HP Android ke unit DX-2060 / DX-2069 (**USB-OTG RS232** atau **LAN / TCP-IP**) hingga status menjadi **`Online`**.
2. Buka menu **Capture** di bar atas → tekan **Start Capture** (`● REC`).
3. Uji dengan tombol **Qry Preset / Qry Gain / Qry Mute**, atau kirim perintah hex manual lewat **Send Raw Hex**.
4. Tekan **+Marker** (contoh `+PEQ`, `+XOVER`, `+Delay`) setiap sebelum mengubah parameter.
5. Tekan **Stop Capture** → **Copy Log** atau **Share / Save `.txt`**.

---

## 📦 Build APK Otomatis & Versi (GitHub Actions)

Repositori ini dilengkapi workflow **`.github/workflows/build-apk.yml`** yang otomatis berjalan setiap kali ada `push` ke branch `main`:

1. Menjalankan unit test protokol RS232 (`WisdomProtocolTest`).
2. Membangun file **APK Debug** (`Wisdom-DSP-v<versionName>-b<run_number>.apk`).
3. Memublikasikannya ke **GitHub Releases** sebagai **Latest Release**, sehingga link download APK & nomor versi selalu muncul otomatis di halaman awal repo.

Untuk mengubah nomor versi utama (`1.0.3` → `1.1.0`), cukup ubah `versionName` di `app/build.gradle.kts` dan push ke GitHub.

### Build Lokal (Opsional)

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
File APK hasil build tersedia di `app/build/outputs/apk/debug/app-debug.apk`.
