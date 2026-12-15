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

## 1. Aturan Desain Wajib (Warm Tactile Editorial Design System)

### A. Palet Warna Resmi (Pengganti Neobrutalism)
Seluruh antarmuka aplikasi, komponen XML, dialog, lobby, dan custom canvas views menggunakan gaya **Warm Tactile Editorial / Modern Indie Tabletop**:
1. **`#EFE7D8`** (`bg_main` / Warm Parchment) — Latar utama aplikasi.
2. **`#F9F4EA`** (`surface` / Soft Ivory Paper) — Permukaan kartu, dialog, bottom bar, input.
3. **`#E3D9C6`** (`surface_muted` / Oat Sand) — Latar chip, tab non-aktif, slot kosong.
4. **`#231E1A`** (`text_primary` / Espresso Ink) — Teks utama, ikon, border tajam (`1.5dp`), hard offset shadow (`0dp 3dp 0dp #231E1A`).
5. **`#5B5147`** (`text_secondary` / Roasted Umber) — Subjudul, caption, label pendukung.
6. **Aksen Studio Curated (Earthy & High-Contrast):**
   - Terracotta Clay `#C45A3D` (CTA utama, Multiplayer, Boss, error)
   - Deep Sage Forest `#3A6E53` (sukses, selesai, aktif)
   - Warm Ochre `#C98C32` (streak, peringatan, highlight)
   - Vintage Slate `#395575` (aksen sekunder, info)
   - Muted Plum `#734966` (variasi aksen)

### B. NEGATIVE CONSTRAINTS (STRICTLY AVOID — 0 PELANGGARAN)
> [!CAUTION]
> - **DO NOT** use pure black (`#000000`) or pure white (`#FFFFFF`) anywhere in the UI chrome or app screens.
> - **DO NOT** use neon colors, electric cyan, hot magenta, neon purple, lime green, or oversaturated RGB primaries on UI chrome, backgrounds, buttons, headers, or cards.
> - **DO NOT** use bloom, outer glow, neon borders, glassmorphism, frosted blur, or multi-color rainbow gradients.
> - **DO NOT** use soft/blurry drop shadows — always use crisp solid hard offset shadows (e.g., `0dp 3dp 0dp #231E1A`).
> - **DO NOT** use glossy 3D plastic textures, metallic chrome reflections, or flashy casino-style particle explosions.
> - **DO NOT** clutter the portrait screen with oversized HUD bars or low-contrast pastel-on-pastel text.
> - **PENGECUALIAN WARNA REALISTIS IN-GAME:** Elemen permainan inti yang secara alami membutuhkan warna realistis/cerah agar mudah dibedakan saat bermain (seperti manik pixel-art di **Bead Sort**, warna pasir di **Sand Sorting**, warna pipa **Flow Free**, warna gambar **Nonogram**, atau warna planet di **Marble Orbit**) **diperbolehkan** memakai warna aslinya. Namun seluruh chrome/bingkai/HUD/background/tombol/dialog di sekitarnya tetap wajib mengikuti Warm Tactile Editorial.

### C. Mode Terang Eksklusif (No Dark Mode)
- Aplikasi ini **hanya** mendukung mode terang hangat (*Warm Parchment*).
- **Jangan pernah membuat folder `res/values-night`**.
- Pada `MiniGamesApplication.kt`, mode malam dikunci permanen (`AppCompatDelegate.MODE_NIGHT_NO`).

### D. Standar Dashboard, Responsive & Orientasi (Opsi 1 — Hybrid)
- **Dashboard 2.0:** 2 Tab Segmented Switcher (**`SOLO`** | **`MULTIPLAYER`**), grid **2 kolom kartu Banner WebP 16:10** + judul game kontras tinggi (tanpa chip filter kategori).
- **Responsive Semua Ukuran HP & Tablet Android:** Semua tombol minimal touch target `48dp`, tidak ada tombol melenceng/terpotong di berbagai rasio layar, dan pada Tablet (`sw600dp+`) konten tetap terpusat rapi dengan batas lebar adaptif (`maxWidth`) agar tidak melar gepeng.
- **Orientasi Hybrid (Opsi 1):**
  - Dashboard & game-game portrait (D-Pad/Numpad/Keyboard) dikunci **Portrait** di HP agar papan & kontrol selalu optimal.
  - Game papan luas di masa depan (seperti **Monopoli Online**) boleh memakai **`sensorLandscape`** khusus di Activity-nya (papan kiri, panel pemain/dadu kanan).
  - Di Tablet (`sw600dp+`), tampilan tetap adaptif dan proporsional.
- **ADB Install Preference:** Cukup install APK (`adb install -r -t <apk>`) tanpa otomatis membuka/launch aplikasi kecuali pengguna meminta.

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
3. **Fragment/Activity & ViewModel/Repository**: Mengelola siklus hidup Android, koordinasi suara/haptik, dialog hasil permainan, sinkronisasi online, dan penyimpanan skor ke repository/database.
4. **Modularisasi File per Game (Wajib Rapi, Tidak Berantakan):** Setiap game baru **wajib** memiliki folder & file tersendiri yang rapi (`game/<nama_game>/`, `ui/<nama_game>/`, serta repository khusus di `data/repository/` bila online). Hindari menumpuk logika game baru di file milik game lain atau membuat file berserakan yang tidak terstruktur (kecuali aset terpisah yang memang wajib oleh Android seperti file `res/raw/sfx_*.wav` atau `res/drawable-nodpi/banner_*.webp`).

---

## 3. Protokol Penting Pengujian & Device Safety

> [!IMPORTANT]
> **ATURAN WAJIB PENGUJIAN HP PENGGUNA**:
> Agen AI **DILARANG MENGGUNAKAN** perintah input otomatis atau tangkapan layar pada HP fisik pengguna:
> - **JANGAN PERNAH** menjalankan: `adb shell input tap ...`, `adb shell input swipe ...`, atau `adb shell screencap ...`.
> - Biarkan pengguna yang mengecek dan berinteraksi langsung pada HP fisik mereka.
> - Tindakan ADB yang diizinkan hanya: pengecekan koneksi (`adb devices`) dan instalasi APK (`adb install -r <apk>`).

---

## 4. Aturan Wajib Lobby Multiplayer Online

Untuk **setiap game multiplayer online** (Monopoli maupun game multiplayer baru di masa depan), **WAJIB** menerapkan aturan berikut:
1. **Sistem Wajib `SIAP / READY` bagi Tamu:**
   - Setiap tamu manusia masuk lobby dengan status `isReady = false` (Host & AI Bot otomatis siap).
   - Di layar Lobby Tamu wajib ada tombol toggle **`SIAP (READY)` / `BATAL SIAP`**, dan status `SIAP ✓` / `BELUM SIAP` wajib tampil jelas di daftar pemain.
   - Tombol **`MULAI PERMAINAN`** di Host **hanya boleh aktif** jika jumlah pemain mencukupi **DAN seluruh tamu manusia sudah menekan `SIAP ✓`** (tervalidasi di UI maupun transaksi Firestore `startGame`).
2. **Anti-False-Close Cache Snapshot Firestore:**
   - Listener `observeLobby` **wajib mengabaikan snapshot cache kosong** (`if (!snap.exists() && snap.metadata.isFromCache) return@addSnapshotListener`) agar tamu yang baru saja join tidak terlempar keluar dengan pesan palsu *"Host menutup room"*.
3. **Sinkronisasi Keluar Lobby yang Andal:**
   - Saat tamu keluar dari Lobby (`WAITING`), tunggu transaksi hapus slot dari Firestore (dengan timeout singkat ~1,5 detik) sebelum menutup layar, plus pengaman pembersihan slot di `onDestroy()` agar slot tamu tidak pernah nyangkut di layar Host.

---

## 5. Kompilasi & Verifikasi Kode

Setiap perubahan kode **wajib** lolos kompilasi dan uji unit sebelum diselesaikan:
```bash
# 1. Jalankan unit test
./gradlew testDebugUnitTest

# 2. Build APK debug
./gradlew assembleDebug
```
Pastikan seluruh test berstatus **PASSED** dan tidak ada error kompilasi.

