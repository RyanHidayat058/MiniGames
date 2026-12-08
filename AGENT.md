# AGENT.md - Developer & AI Agent Guidelines

Dokumen ini berisi panduan arsitektur, batasan desain, aturan pengkodean, dan protokol pengujian bagi agen AI (Antigravity/Gemini/Claude/Codex/dsb.) yang bekerja pada repositori **MiniGames**.

---

## 0. Protokol Komunikasi & Konfirmasi Sebelum Eksekusi (WAJIB)

> [!IMPORTANT]
> **DISKUSI DULU, EKSEKUSI HANYA SETELAH PERINTAH EKSPLISIT PENGGUNA**:
> - Setiap kali pengguna mengajukan fitur baru, perubahan game, revisi, atau tambahan detail di tengah diskusi, **JANGAN PERNAH langsung mengeksekusi / mengedit kode / build / install**!
> - Selalu **diskusikan dulu** dan berikan pemahaman atau rancangan perubahan kepada pengguna.
> - **Tunggu konfirmasi eksplisit** dari pengguna (misalnya: *"eksekusi"*, *"oke gas"*, *"silahkan kerjakan"*) sebelum mulai mengubah file kode, membuat aset, menjalankan build, atau menginstal APK.
> - Jika pengguna hanya menambahkan poin/catatan di tengah diskusi tanpa menyuruh eksekusi, perbarui pemahaman dan tanyakan lagi apakah sudah siap dieksekusi.
> - **JANGAN PERNAH `git push` otomatis** setelah setiap update/build! Hanya lakukan `git push` ke GitHub ketika pengguna secara eksplisit memerintahkannya (misalnya: *"push ke github"*).

---

## 1. Aturan Desain Wajib (Non-Negotiable Design Rules)

### A. Palet 3 Warna Wajib (Strict 3-Color Policy)
Seluruh antarmuka aplikasi, komponen XML, custom canvas views, dan aset tema **HANYA** diperbolehkan menggunakan 3 warna:
1. **`#B9E4E8`** — Warna Aksen / Brand / Highlight / Button Primer / Ubin Aktif.
2. **`#FFFFFF`** (Putih) — Surface / Card / Ubin Normal / Background Dialog.
3. **`#000000`** (Hitam) — Seluruh Teks, Border, Stroke Kisi, Ikon, Bayangan Keras.
*(Warna transparan `#00000000` / `@android:color/transparent` diperbolehkan hanya untuk overlay/ripple).*

> [!CAUTION]
> **DILARANG KERAS** menggunakan warna abu-abu (misal: `#E2E8F0`, `#CBD5E1`, `#64748B`, `#94A3B8`, `#374151`, `#F1F5F9`, `#F8FAFC`), kuning, merah, hijau, biru selain `#B9E4E8` pada elemen UI aplikasi!

### B. Mode Terang Eksklusif (No Dark Mode)
- Aplikasi ini **hanya** mendukung mode terang.
- **Jangan pernah membuat folder `res/values-night`** atau menambahkan kembali pemilih tema gelap.
- Pada `MiniGamesApplication.kt`, mode malam dikunci secara permanen:
  ```kotlin
  AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
  ```
- Seluruh tema berinduk pada `Theme.Material3.Light.NoActionBar`.

### C. Gaya Neobrutalisme
- Border tebal: `2.0dp` sampai `3.0dp` garis hitam solid.
- Bayangan keras (*hard shadow*): Offset X `2.5dp` - `4dp`, Offset Y `2.5dp` - `4dp`, warna hitam pekat tanpa blur.
- Tipografi: Gunakan `sans-serif-black` atau `sans-serif-bold` dengan kontras maksimal.

---

## 2. Struktur Arsitektur Kode

```
app/src/main/java/com/ryan/minigames/
├── data/
│   ├── database/        # Room Database & DAOs
│   ├── preferences/     # DataStore preferences (GamePreferences, UserSession)
│   └── repository/      # Repository layer (Auth, Social, Database sync)
├── game/                # Game Logic & Custom Canvas Views
│   ├── blockblast/      # BlockBlastEngine, BlockBlastBoardView, Dock
│   ├── blockpuzzle/     # BlockPuzzleEngine, BlockPuzzleBoardView
│   ├── flowfree/        # FlowFreeEngine, FlowFreeBoardView, Levels
│   ├── hashi/           # HashiEngine, HashiGenerator, HashiBoardView
│   ├── killersudoku/    # KillerSudokuEngine, Solver, BoardView
│   ├── mahjong/         # MahjongEngine, MahjongBoardView, Models
│   ├── minesweeper/     # MinesweeperEngine, MinesweeperBoardView
│   ├── sandsort/        # SandSortEngine, SandSortBottleView
│   ├── sudoku/          # SudokuEngine, SudokuSolver, SudokuBoardView
│   ├── unblockme/       # UnblockMeEngine, UnblockMeBoardView
│   └── wordle/          # WordleEngine, DictionaryManager, Evaluator
├── notification/        # Background Alarms, Receivers, Notification channels
└── ui/                  # Presentation Layer (MVVM)
    ├── auth/            # AuthActivity, Login, Registration
    ├── dashboard/       # DashboardFragment & Game Adapter
    ├── friends/         # ChatActivity, FriendsFragment, StickerModel
    ├── profile/         # ProfileFragment, SettingsFragment, FullStatsFragment
    ├── common/          # Helper dialogs, GameGuideHelper, PdfReportGenerator
    └── <game_ui>/       # Fragment & ViewModel untuk masing-masing game
```

### Prinsip Pemisahan Tugas (Separation of Concerns):
1. **Engine** (`*Engine.kt`): Bertanggung jawab murni atas state permainan, validasi langkah, dan logika kemenangan/kekalahan (pure Kotlin, tanpa dependensi Android View).
2. **Board View** (`*BoardView.kt`): Menangani rendering 2D via Android `Canvas.onDraw()` dan interaksi gestur/sentuhan `onTouchEvent()`.
3. **Fragment & ViewModel**: Mengelola siklus hidup Android, koordinasi suara/haptik, dialog hasil permainan, dan penyimpanan skor ke repository/database.

---

## 3. Protokol Penting Pengujian & Device Safety

> [!IMPORTANT]
> **ATURAN WAJIB PENGUJIAN HP PENGGUNA**:
> Agen AI **DILARANG MENGGUNAKAN** perintah input otomatis atau tangkapan layar pada HP fisik pengguna:
> - **JANGAN PERNAH** menjalankan: `adb shell input tap ...`, `adb shell input swipe ...`, atau `adb shell screencap ...`.
> - Biarkan pengguna yang mengecek dan berinteraksi langsung pada HP fisik mereka.
> - Tindakan ADB yang diizinkan hanya: pengecekan koneksi (`adb devices`) dan instalasi APK (`adb install -r <apk>`).

---

## 4. Kompilasi & Verifikasi Kode

Setiap perubahan kode **wajib** lolos kompilasi dan uji unit sebelum diselesaikan:
```bash
# 1. Jalankan unit test
./gradlew testDebugUnitTest

# 2. Build APK debug
./gradlew assembleDebug
```
Pastikan seluruh test berstatus **PASSED** dan tidak ada error kompilasi.

