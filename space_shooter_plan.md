# Pemahaman & Rancangan Final: Space Shooter (Full-Screen)

*(Disimpan di folder proyek atas permintaan user — baru akan dieksekusi jika user memberi perintah eksplisit `eksekusi space shooter`.)*

---

## 1. Konsep Layar Full-Screen & Navigasi Menu Garis Tiga (`☰`)

Berbeda dari mini-game lain yang berada di dalam kotak fragment di bawah *navigation bar* dashboard, game ini berjalan sebagai **layar Full-Screen mandiri** (`SpaceShooterActivity`, Portrait 60 FPS) begitu dipilih dari Dashboard (Tab **SOLO**):

```text
┌────────────────────────────────────────────────┐
│ [☰]   STG 14      🪙 1.450      HP ███████░░░ │ ◄── HUD Tipis Transparan di Puncak Layar
│                                                │
│           👾   🛸       ☄️                     │
│               ↘   ↓   ↙                        │
│         [Arena Luar Angkasa Full-Screen]       │ ◄── Latar bintang berlapis (parallax)
│              •   •   •   •                     │     + efek tembakan & ledakan mulus 60 FPS
│                  ▲▲▲                           │
│                 ◄███►  (Pesawat Pemain)        │ ◄── Geser jari bebas di layar + Auto-Fire
│                                                │
└────────────────────────────────────────────────┘
```

- **Tombol Garis Tiga (`☰`) di Pojok Kiri Atas:**
  - **Saat di Layar Utama Game (Hangar / Pilih Stage):** Membuka menu ringkas berisi **`Kembali ke Dashboard Menu`**, **`Cara Main`**, dan **`Pengaturan Suara`**.
  - **Saat di Tengah Pertempuran:** Otomatis **Pause** permainan lalu menampilkan pilihan **`Lanjutkan`**, **`Ulang Stage`**, **`Ke Hangar / Pilih Stage`**, dan **`Kembali ke Dashboard Menu`**.
- **Layar Utama Game (Full-Screen Hub):**
  Begitu masuk dari Dashboard, pemain disambut layar luar angkasa penuh dengan tampilan pesawat aktif di tengah, saldo **Koin (`🪙`)**, dan 2 tab/tombol utama di bawah:
  1. **`PILIH STAGE` (1 – 100)** — Peta/grid 100 stage dengan tanda khusus **Mini-Boss** dan **Boss**.
  2. **`HANGAR & UPGRADE`** — Beli pesawat baru + upgrade **Damage**, **Attack Speed**, dan **Health**.

---

## 2. Variasi Musuh & Struktur 100 Stage

### A. 4 Jenis Musuh Utama
1. **Pesawat Musuh (*Enemy Fighters*):** Masuk berformasi (barisan V, zig-zag, menukik), menembakkan peluru lurus atau miring.
2. **UFO (*Flying Saucers*):** Berhenti/melayang di bagian atas arena dan menembakkan pola plasma menyebar (*spread shot*).
3. **Asteroid (*Space Rocks*):** Berputar jatuh dari atas dalam ukuran kecil, sedang, dan besar; punya HP tebal dan memberi damage besar jika menabrak pesawat.
4. **Monster Luar Angkasa (*Space Aliens / Void Beasts*):** Makhluk luar angkasa bertentakel/bermata menyala—tampil sebagai musuh elit di stage menengah–tinggi serta sebagai **Mini-Boss** & **Boss**!

### B. Struktur 100 Stage & Scaling Bertahap
| Jenis Stage | Nomor Stage | Isi & Tantangan |
| :--- | :--- | :--- |
| **Stage Reguler** | `1–4, 6–9, 11–14, ...` | 3–5 gelombang (*wave*) kombinasi Pesawat Musuh, UFO, Asteroid, & Monster kecil. |
| **Mini-Boss** | **Kelipatan 5 ganjil** (`5, 15, 25, ..., 95`) | Gelombang pembuka ➔ **1 dari 3 Mini-Boss Unik** (*Viper Corvette*, *Solar Saucer*, atau *Void Stalker*) dengan jadwal tetap sama untuk semua pemain + *HP Bar* khusus & bonus koin. |
| **Boss Utama** | **Kelipatan 10** (`10, 20, 30, ..., 100`) | Gelombang pembuka ➔ **1 dari 3 Boss Besar Unik** (*Iron Dreadnought*, *Cosmic Kraken*, atau *Eclipse Overlord*) dengan jadwal tetap sama untuk semua pemain + *HP Bar* besar & multi-fase serangan. |

### C. 3 Mini-Boss & 3 Boss Besar Unik (Jadwal Tetap Sama untuk Semua Pemain)
- **3 Mini-Boss Unik:**
  - **`M1` — Viper Corvette:** Kapal perang berzirah bersayap tajam (tembakan *twin-burst* cepat & gerak menyamping).
  - **`M2` — Solar Saucer:** UFO raksasa berputar bercincin energi (tembakan plasma menyebar kipas).
  - **`M3` — Void Stalker:** Monster alien bertentakel mata merah (semburan peluru acak terarah + memanggil asteroid).
- **3 Boss Besar Unik:**
  - **`B1` — Iron Dreadnought:** Kapal induk raksasa 3 meriam (*barrage* meriam tengah & samping bergantian).
  - **`B2` — Cosmic Kraken:** Monster gurita luar angkasa raksasa bermata tiga (pola peluru spiral & tentakel berdenyut).
  - **`B3` — Eclipse Overlord:** UFO induk berinti reaktor gelap (multi-fase cincin plasma + hujan laser berpola).
- **Tabel Penempatan Tetap (Deterministik — 100% Sama di Semua Player):**
  - **Mini-Boss:** `5=M1`, `15=M2`, `25=M3`, `35=M2`, `45=M1`, `55=M3`, `65=M1`, `75=M3`, `85=M2`, `95=M3`
  - **Boss Utama:** `10=B1`, `20=B2`, `30=B3`, `40=B2`, `50=B1`, `60=B3`, `70=B2`, `80=B1`, `90=B3`, `100=B3 (Final)`
  *(Semakin tinggi nomor stagenya, wujud Boss tetap sesuai tabel di atas namun HP, damage, dan kecepatan polanya meningkat bertahap).*

- **Scaling Halus Setiap Naik Stage & Tier Boss:**
  - Tiap naik stage (terutama saat melewati Boss, misal masuk Stage 11 setelah Boss 10, Stage 21 setelah Boss 20, dst.), **HP musuh** dan **Damage tembakan musuh** meningkat **perlahan & terukur**.

---

## 3. Ekonomi Koin (Ketat / Grinding) & Sistem Upgrade

### A. Perolehan Koin yang Menantang (*Grinding*)
- Musuh yang hancur **otomatis langsung menambahkan koin ke saldo pemain** (disertai efek pop teks `+2 🪙` singkat di posisi ledakan, jadi pemain fokus menghindar & menembak tanpa perlu mengejar koin fisik).
- Nilai koin per musuh & bonus clear stage dibuat **ketat dan tidak mudah melimpah** agar terasa serunya *grinding*.

### B. 3 Jalur Upgrade (Opsi A: Per-Pesawat Terpisah)
Setiap pesawat memiliki level upgrade **Damage**, **Attack Speed**, dan **Health** masing-masing secara terpisah dengan harga menanjak eksponensial:
1. **Upgrade Damage (`ATK`):** Menambah daya serang tiap peluru pesawat secara bertahap.
2. **Upgrade Attack Speed (`ASPD`):** Selalu mulai dari **`1.0×`**, naik **`+0.1×`** setiap kali di-upgrade hingga batas maksimal (*cap*) pesawat tersebut (Starter `2.0×` hingga Pesawat Terkuat `3.0×`).
3. **Upgrade Health (`HP`):** Menambah kapasitas darah/ketahanan pesawat.

---

## 4. Hangar & Daftar Pesawat (Mahal, Beda Stat & Jumlah Peluru)

| Tier | Nama Pesawat | Jumlah Peluru | Max Attack Speed | Base HP / Damage | Kisaran Harga Koin |
| :---: | :--- | :---: | :---: | :---: | :---: |
| **1** | **Starling Mk-I** *(Starter)* | `1 Peluru` | **`2.0×`** | `100%` / `100%` | **Gratis** |
| **2** | **Twin Falcon** | `2 Peluru` (kembar) | **`2.3×`** | `135%` / `120%` | **Mahal** (mis. `2.500 🪙`) |
| **3** | **Nebula Striker** | `2 Peluru` + *Side Shot* (`3` peluru) | **`2.6×`** | `180%` / `145%` | **Sangat Mahal** (mis. `7.500 🪙`) |
| **4** | **Valkyrie Nova** | `3 Peluru` padat | **`2.8×`** | `230%` / `175%` | **Super Mahal** (mis. `18.000 🪙`) |
| **5** | **Apex Sovereign** *(Tertinggi)* | **`4 Peluru`** sejajar | **`3.0×`** | `300%` / `215%` | **Paling Mahal** (mis. `45.000 🪙`) |

---

## 5. Power-Up Langka, Audio, & Statistik
- **Power-Up Langka (Drop Kapsul di Arena):**
  - **🛡️ Shield (~6 detik):** Menahan seluruh tembakan musuh & tabrakan asteroid.
  - **💚 Repair / Heal (+25% HP):** Memulihkan sebagian HP pesawat.
  - **⚡ Overdrive (~5 detik):** Bonus sementara +35% laju tembak & daya tembak ekstra.
- **Arsitektur Modular:** `game/spaceshooter/` dan `ui/spaceshooter/` + `SpaceShooterActivity` (Full-Screen Portrait).
- **Audio, Save, & Cloud Sync:** SFX khusus Space Shooter, penyimpanan DataStore otomatis, sinkronisasi statistik ke Firestore, & Prompt #31 banner.
