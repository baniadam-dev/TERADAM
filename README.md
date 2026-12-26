<div align="center">
  <img src="app/src/main/res/drawable/ic_teradam_logo.png" alt="Logo TERADAM" width="120" />
  <h1>TERADAM</h1>
  <p><strong>Klien SSH Modern untuk Android dengan Terminal Multi-Tab, SFTP, Keychain, Snippets & Port Forwarding</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-06B6D4?style=flat-square&logo=android&logoColor=white" alt="Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Storage-100%25%20Lokal%20%26%20Terenkripsi-10B981?style=flat-square" alt="Local Encrypted" />
  </p>
</div>

---

## Tentang Aplikasi

**TERADAM** adalah aplikasi klien SSH Android bergaya Termius yang dirancang untuk administrator sistem, pengembang, dan pengguna VPS/Linux Server. Seluruh data host, kredensial, SSH key, known hosts, dan konfigurasi disimpan **100% secara lokal** di perangkat dan diamankan menggunakan **Android Keystore (AES-GCM)** tanpa layanan cloud pihak ketiga.

---

## Fitur Utama

- **Hosts Vault & Quick Connect** — Kelola daftar server SSH lengkap dengan tag/grup, pencarian cepat, duplikasi host, serta koneksi instan via format `user@host:port`.
- **Terminal SSH Multi-Tab (ANSI/VT100)** — Emulasi terminal ANSI/VT100 dengan dukungan warna 16/256/truecolor, alternate screen buffer, extra keys (`CTRL`, `ALT`, `TAB`, `ESC`, panah, dll.), penyesuaian ukuran font, dan getaran haptic BEL.
- **SFTP File Browser & Editor** — Jelajahi direktori server secara remote, buat folder/file baru, ubah nama, hapus, unggah/unduh file menggunakan Android Storage Access Framework (SAF), serta edit file teks langsung dari aplikasi.
- **Keychain & Known Hosts (TOFU)** — Generator pasangan kunci **Ed25519**, **ECDSA-256**, **RSA-2048**, dan **RSA-4096**, impor kunci OpenSSH/PEM, serta verifikasi fingerprint host berbasis **TOFU SHA-256**.
- **Snippets Perintah** — Simpan skrip perintah per kategori dan jalankan sekali ketuk langsung ke sesi terminal aktif.
- **Port Forwarding** — Dukungan SSH tunnel **Local (`-L`)** dan **Remote (`-R`)** secara langsung dari aplikasi.
- **Tema & Palet Warna Kustom** — Pilihan mode tema **Sistem**, **Gelap**, dan **Terang**, **6 palet warna aplikasi** (`Obsidian Emerald`, `TERADAM Cyan`, `Cobalt Electric`, `Amethyst Dev`, `Amber Ops`, `Crimson Alert`), opsi **Warna Dinamis (Material You)** Android 12+, **Hitam Pekat AMOLED**, serta **6 tema warna terminal** (`Termius Obsidian`, `Tokyo Night`, `Nord`, `Dracula`, `Solarized Dark`, `Monokai Pro`).
- **Cadangkan & Pulihkan JSON** — Ekspor dan impor konfigurasi host & snippet secara lokal (password dan private key dikecualikan demi keamanan).
- **Halaman Tentang** — Informasi versi aplikasi dinamis, hak cipta tahun otomatis, kredit pengembang, dan tautan langsung ke GitHub.

---

## Teknologi & Arsitektur

TERADAM dibangun dengan pendekatan **Modern Android Development** menggunakan arsitektur **MVVM** dan *Manual Dependency Injection* (`AppContainer`).

| Kategori | Teknologi | Versi |
| --- | --- | --- |
| Bahasa Pemrograman | Kotlin | `2.2.10` |
| UI Framework | Jetpack Compose (BOM) & Material Design 3 | `2024.09.00` |
| Navigasi | Navigation Compose (Type-Safe Routes) | `2.8.9` |
| Arsitektur & State | ViewModel, Lifecycle Compose, Kotlin Coroutines & Flow | `2.8.7` / `1.10.2` |
| Engine SSH & SFTP | JSch (`com.github.mwiede:jsch`) | `2.28.8` |
| Kriptografi Kunci SSH | BouncyCastle (`bcprov-jdk18on`) | `1.78` |
| Database Lokal | Room + KSP | `2.7.0` / `2.3.5` |
| Preferensi Aplikasi | DataStore Preferences | `1.1.7` |
| Serialisasi Data | `kotlinx-serialization-json` | `1.8.0` |
| Keamanan Kredensial | Android Keystore (`AES/GCM/NoPadding`) | Native API |
| Tipografi Lokal | Plus Jakarta Sans & JetBrains Mono | Bundled `.ttf` |
| Pengujian | JUnit 4, Robolectric, Coroutines Test | `4.13.2` / `4.16.1` / `1.10.2` |
| Build System | Gradle & Android Gradle Plugin (AGP) | `9.3.1` / `9.1.1` |
| Target Platform | Android `minSdk 24` / `targetSdk 36` / `compileSdk 36.1` | JDK 21 (bytecode Java 11) |

---

## Struktur Proyek

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Entry point, Navigasi adaptif (BottomBar / NavRail) & header TERADAM
├── ShellVaultApplication.kt     # Inisialisasi AppContainer & dependensi lokal
├── data/
│   ├── SettingsStore.kt         # Preferensi tema, palet, font & terminal (DataStore)
│   ├── VaultRepository.kt       # Repositori host, key, snippet, port forward & known hosts
│   └── local/                   # Entity, DAO & Room Database lokal
├── security/                    # Enkripsi kredensial berbasis Android Keystore
├── ssh/
│   ├── AnsiTerminalBuffer.kt    # Parser & buffer layar ANSI/VT100
│   ├── SshKeyGenerator.kt       # Generator kunci Ed25519 (BouncyCastle), ECDSA & RSA
│   └── SshSessionManager.kt     # Manajemen sesi SSH, SFTP & Port Forwarding (JSch)
└── ui/
    ├── components/              # Komponen reusable (termasuk ThemeAppearanceCard)
    ├── screens/                 # Hosts, Terminal, SFTP, Keychain/Tunnels, Setelan & Tentang
    └── theme/                   # Material 3 Theme, 6 App Color Palettes & 6 Terminal Palettes
```

---

## Unduh APK & GitHub Actions Workflow

Proyek ini dilengkapi workflow otomatis di **`.github/workflows/build-apk.yml`** yang dijalankan setiap kali ada:
- `push` ke branch `main`, `master`, atau tag `v*`
- `pull_request` ke branch `main` atau `master`
- pemicu manual (`workflow_dispatch`)

Alur workflow:
1. Menyiapkan **JDK 21 (Eclipse Temurin)** dan **Android SDK** beserta lisensinya.
2. Memulihkan `debug.keystore` dari `debug.keystore.base64` (dengan fallback `keytool` otomatis).
3. Menjalankan seluruh unit test (`./gradlew :app:testDebugUnitTest`).
4. Mem-build APK (`./gradlew :app:assembleDebug`).
5. Mengunggah file **`TERADAM-v<versi>-debug.apk`** sebagai **Artifact** di halaman *Actions* (tersimpan 90 hari) sekaligus memublikasikannya ke halaman **Releases** repository ini.

---

## Build Lokal

Pastikan Anda memiliki **JDK 21** dan **Android SDK (API 36.1)**.

```bash
# 1. Clone repository
git clone https://github.com/baniadam-dev/<nama-repo>.git
cd <nama-repo>

# 2. Pastikan debug.keystore tersedia (opsional jika menggunakan Android Studio)
tr -d ' \n\r\t' < debug.keystore.base64 | base64 -d > debug.keystore

# 3. Jalankan unit test
./gradlew :app:testDebugUnitTest

# 4. Build Debug APK
./gradlew :app:assembleDebug
```

Hasil build APK tersedia di: `app/build/outputs/apk/debug/app-debug.apk`.

---

## Pengembang & Hak Cipta

Dikembangkan bersama oleh:
- **BANI ADAM** — Pemilik & Pengembang Utama ([GitHub](https://github.com/baniadam-dev))
- **Asisten AI Gemini** — Mitra Rekayasa & Pengembangan Aplikasi

© 2026 **TERADAM** — BANI ADAM & Asisten AI Gemini. Seluruh hak cipta dilindungi.
