# 🎮 MiniGames Android

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84.svg?style=flat&logo=android)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF.svg?style=flat&logo=kotlin)](https://kotlinlang.org)
[![Gradle](https://img.shields.io/badge/Build-Gradle-02303A.svg?style=flat&logo=gradle)](https://gradle.org)
[![Theme](https://img.shields.io/badge/Style-Neobrutalism-B9E4E8.svg?style=flat)](#-design-system--philosophy)

**MiniGames** adalah aplikasi kumpulan game puzzle, logika, dan arkade klasik dalam satu wadah (*all-in-one*) untuk Android. Dibangun menggunakan arsitektur modern Android Jetpack dan mengusung filosofi desain **Strict Neobrutalism** dengan palet 3 warna berkarakter tinggi.

---

## 🎨 Design System & Philosophy

Aplikasi ini menggunakan gaya **Strict Neobrutalism** dengan aturan visual khusus:
- **Warna Wajib Hanya 3**:
  - `Palette Accent`: **`#B9E4E8`** (Pastel Sky Cyan)
  - `Surface / Background`: **`#FFFFFF`** (Pure White)
  - `Borders, Text & Shadows`: **`#000000`** (Deep Black)
- **Zero Gray Policy**: Tidak ada warna abu-abu pada teks, border, background, maupun elemen UI sistem.
- **Pure Light Mode**: Aplikasi didesain fokus penuh pada mode terang dengan kontras tajam.
- **Hard Shadows & Thick Strokes**: Stroke garis tegas hitam (2dp – 3dp) dengan bayangan sudut padat tanpa blur (*zero-blur offset shadow*).

---

## 🕹️ Daftar Permainan

| Permainan | Deskripsi & Fitur Utama |
|---|---|
| **Wordle (Tebak Kata)** | Penebakan kata berbasis KBBI (Bahasa Indonesia) & Bahasa Inggris. Pilihan panjang kata 4, 5, atau 6 huruf dengan keyboard visual responsif. |
| **Sudoku** | Sudoku 9x9 klasik dengan generator papan acak, sistem catatan pensil (*pencil notes*), highlight angka otomatis, dan validasi kesalahan. |
| **Killer Sudoku** | Varian lanjutan Sudoku dengan kandang hitung (*cages*), penjumlahan matematika, dan pemecah puzzle otomatis. |
| **Minesweeper** | Papan ranjau klasik dengan mode bendera (*flagging*), sekop (*digging*), dan 3 tingkat kesulitan (Mudah, Sedang, Sulit). |
| **Block Puzzle** | Susun blok balok geometris di papan kisi untuk menghancurkan baris dan kolom secara bersamaan. |
| **Block Blast** | Drag-and-drop balok dari dermaga (*dock*), bonus kombo berantai, dan kalkulasi skor dinamis. |
| **Sand Sort** | Puzzle pemilahan warna pasir ke dalam tabung reaksi dengan animasi cairan fluid. |
| **Flow Free** | Hubungkan pasangan titik berwarna sama dengan jalur pipa tanpa ada jalur yang saling bersilangan. |
| **Hashi (Bridges)** | Puzzle pulau dan jembatan. Hubungkan semua pulau dengan 1 atau 2 jembatan sesuai jumlah derajat tanpa perpotongan jalur. Dilengkapi generator papan prosedural. |
| **Unblock Me** | Puzzle geser balok kayu minimalis untuk membebaskan balok target menuju pintu keluar. |
| **Mahjong Solitaire** | Pencocokan pasangan ubin tradisional bertingkat 3D yang bebas (tidak terhimpit). |
| **Tic-Tac-Toe** | Mode bermain melawan Bot Pintar (Minimax AI) atau Room Multiplayer realtime. |

---

## ✨ Fitur Sosial & Profil

- 👤 **Autentikasi & Akun**: Login, register, atau bermain sebagai Guest dengan sinkronisasi Firebase.
- 💬 **Sistem Teman & Chat Realtime**: Kirim pesan langsung antar pemain, tambah teman lewat ID unik, dan kirim stiker kustom.
- 🎨 **Sticker Maker**: Bikin stiker chat sendiri langsung dari dalam aplikasi dan tandai stiker favorit.
- 📊 **Statistik Lengkap & Export PDF**: Lacak win rate, best time, streak harian, serta unduh rapor performa dalam format PDF neobrutalis.
- 🔥 **Daily Streak & Notifikasi**: Pengingat streak harian dan notifikasi pesan masuk melalui background receiver.

---

## 🛠️ Tech Stack & Arsitektur

- **Language**: Kotlin 1.9+ (100%)
- **Architecture**: Single Activity with Fragment Navigation, MVVM pattern
- **UI & Graphics**: Custom 2D Canvas rendering (`onDraw`) untuk papan permainan, Material Components 3, ViewBinding
- **Local Persistence**: Room Database, Jetpack DataStore Preferences
- **Cloud & Backend**: Firebase Firestore (Realtime DB), Firebase Authentication
- **Documents**: iText / Android PDF rendering engine

---

## 🚀 Cara Menjalankan & Build

### Prasyarat
1. Android Studio Ladybug / Koala atau JDK 17+.
2. Android SDK dengan Platform API 34 (Android 14) / Min SDK 26 (Android 8.0).

### Langkah Build
```bash
# Clone repositori
git clone https://github.com/RyanHidayat058/MiniGames.git
cd MiniGames

# Jalankan Unit Test
./gradlew testDebugUnitTest

# Build APK Debug
./gradlew assembleDebug
```
File APK output akan berada di: `app/build/outputs/apk/debug/app-debug.apk`.

---

## 📄 Lisensi & Kontributor
Dibuat oleh **Ryan Hidayat** ([@RyanHidayat058](https://github.com/RyanHidayat058)).
Didistribusikan untuk keperluan pembelajaran dan pengembangan aplikasi Android.

