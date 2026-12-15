package com.ryan.minigames.ui.common

import com.ryan.minigames.data.preferences.TrackedGame

internal data class ArcadeGuide(val goal: String, val steps: List<String>)

internal fun arcadeGuide(game: TrackedGame): ArcadeGuide = when (game) {
    TrackedGame.SNAKE -> ArcadeGuide(
        goal = "Makan 18 buah untuk menang tanpa menabrak badan ular sendiri.",
        steps = listOf(
            "Pilih Tembus tembok agar ular muncul dari sisi seberang saat melewati batas papan. Pada mode Kena tembok = kalah, tabrakan dengan tembok mengakhiri ronde.",
            "Tekan Play. Ular langsung bergerak. Belok dengan tombol arah atau usap papan ke arah yang diinginkan.",
            "Setiap buah menambah panjang ular. Sisakan ruang untuk belok dan hindari bagian badan yang sudah memenuhi jalurmu."
        )
    )
    TrackedGame.MARBLE_ORBIT -> ArcadeGuide(
        goal = "Ledakkan semua planet yang keluar dari White Hole sebelum satu pun planet terseret masuk ke Black Hole.",
        steps = listOf(
            "Tahan dan arahkan pesawat jet untuk membidik, lalu lepas untuk menembakkan planet (Mars, Bumi, Neptunus, atau Saturnus). Tekan Tukar Planet atau ketuk pesawat untuk mengganti peluru.",
            "Cocokkan minimal 3 planet sejenis untuk meledakkannya dan memicu combo beruntun.",
            "Tersedia 100 Stage: Stage x1–x3 memakai 1 White Hole (Mudah), Stage x4–x9 memakai 2 White Hole (Sedang), dan kelipatan 10 (★) adalah Stage Sulit dengan lintasan spiral ganda."
        )
    )
    TrackedGame.NONOGRAM -> ArcadeGuide(
        goal = "Isi pola yang cocok dengan semua petunjuk di kiri baris dan di atas kolom.",
        steps = listOf(
            "Baca petunjuk baris dari kiri ke kanan dan petunjuk kolom dari atas ke bawah. Petunjuk 2 1 berarti isi dua kotak berurutan, sisakan setidaknya satu kotak kosong, lalu isi satu kotak.",
            "Pilih Isi Kotak untuk mewarnai kotak atau Tanda X untuk mencatat kotak kosong. Ketuk lagi dengan mode yang sama untuk menghapus tanda.",
            "Coba mulai dari baris atau kolom yang petunjuknya memenuhi seluruh garis. X bersifat opsional. Kemenangan diperiksa dari pola kotak yang diwarnai."
        )
    )
    TrackedGame.CIRCUIT_ROTATE -> ArcadeGuide(
        goal = "Hubungkan semua keping dan terminal ke sumber kuning serta tutup semua sambungan yang bocor.",
        steps = listOf(
            "Ketuk satu keping untuk memutarnya 90 derajat searah jarum jam.",
            "Hadapkan ujung kabel ke ujung kabel di keping sebelahnya. Kabel dan terminal menyala saat terhubung ke sumber kuning di tengah.",
            "Titik merah menandai ujung kabel yang terbuka, termasuk kabel yang mengarah keluar papan. Putar keping sampai seluruh jaringan menyala dan titik merah hilang."
        )
    )
    TrackedGame.MEMORY_GRID -> ArcadeGuide(
        goal = "Temukan semua angka sesuai urutan, mulai dari 1, setelah angkanya ditutup.",
        steps = listOf(
            "Tekan Play saat siap menghafal posisi angka. Mode Mudah menampilkan 5 angka selama 2 detik, Sedang 8 angka selama 1,5 detik, dan Sulit 12 angka selama 1 detik.",
            "Saat angka tertutup, ketuk posisi 1, lalu 2, lalu seterusnya. Angka yang benar terlihat kembali.",
            "Ketuk sampai angka terakhir untuk menang. Memilih kotak kosong atau angka yang belum mendapat giliran mengakhiri ronde."
        )
    )
    TrackedGame.CARD_MEMORY -> ArcadeGuide(
        goal = "Temukan semua pasangan kartu. Papan 20 kartu berisi 10 pasangan dan papan 30 kartu berisi 15 pasangan.",
        steps = listOf(
            "Semua kartu mulai tertutup. Ketuk dua kartu untuk membukanya. Semua kartu memakai simbol hati, jadi cocokkan angka atau hurufnya.",
            "Misalnya, 7 berpasangan dengan 7. Untuk joker, JK1 berpasangan dengan JK1 dan JK2 dengan JK2.",
            "Pasangan yang cocok tetap terbuka. Kartu yang berbeda menutup lagi setelah sebentar. Ingat posisinya untuk giliran berikutnya."
        )
    )
    TrackedGame.LIGHTS_OUT -> ArcadeGuide(
        goal = "Padamkan semua 25 lampu. Saat papan 5×5 tidak lagi memiliki lampu kuning, kamu menang.",
        steps = listOf(
            "Ketuk kotak mana saja, baik menyala maupun padam. Lampu di kotak itu dan di sebelah atas, bawah, kiri, dan kanan akan berganti keadaan.",
            "Contohnya, mengetuk lampu di sudut mengubah tiga lampu sekaligus. Lampu diagonal tidak ikut berubah.",
            "Kalau ingin membatalkan ketukan terakhir, ketuk kotak yang sama sekali lagi."
        )
    )
    TrackedGame.QUEENS -> ArcadeGuide(
        goal = "Taruh tepat satu mahkota di tiap baris, kolom, dan wilayah warna. Dua mahkota tidak boleh bersentuhan, termasuk di sudut.",
        steps = listOf(
            "Pilih Mahkota, lalu ketuk kotak yang ingin kamu isi. Ikuti batas wilayah pada papan. Bentuk dan ukuran tiap wilayah warna bisa berbeda.",
            "Pilih Tanda X untuk menandai kotak lain di baris, kolom, dan wilayah warna mahkota. Dalam area 3×3 yang berpusat pada mahkota, tandai juga tetangga diagonal yang langsung menempel.",
            "Diagonal yang lebih jauh boleh diisi jika baris, kolom, dan wilayah warnanya masih bebas. Mahkota merah berarti ada benturan aturan.",
            "Tombol gelap menunjukkan mode aktif. Untuk menghapus tanda, ketuk kotaknya lagi dengan mode yang sama. Tanda X bersifat opsional."
        )
    )
    TrackedGame.SHIKAKU -> ArcadeGuide(
        goal = "Tutup seluruh papan dengan persegi panjang yang tidak bertumpuk. Setiap persegi panjang harus berisi tepat satu angka yang sama dengan jumlah kotaknya.",
        steps = listOf(
            "Buat area dengan mengetuk dua sudut yang berseberangan atau menyeret dari satu sudut ke sudut lainnya.",
            "Contohnya, angka 6 bisa menjadi area 2 × 3 atau 1 × 6 jika muat dan angka 6 itu satu-satunya petunjuk di dalamnya. Untuk angka 1, cukup ketuk kotaknya.",
            "Ketuk area yang sudah dibuat untuk menghapusnya. Coba mulai dari angka yang pilihan bentuknya paling sedikit."
        )
    )
    TrackedGame.SOKOBAN -> ArcadeGuide(
        goal = "Menang dengan menempatkan satu peti di setiap target hijau.",
        steps = listOf(
            "Gunakan tombol arah (D-pad), usap papan, atau ketuk kotak di sebelah pemain. Tahan tombol arah untuk terus berjalan.",
            "Untuk mendorong peti, berdirilah di belakangnya dan maju. Ruang di depan peti harus kosong. Hanya satu peti yang bisa didorong sekaligus dan peti tidak bisa ditarik.",
            "Hindari mendorong peti ke sudut tanpa target karena peti bisa terjebak. Gunakan Ulang untuk kembali ke susunan awal."
        )
    )
    TrackedGame.HANOI -> ArcadeGuide(
        goal = "Pindahkan semua cakram dari tiang A di kiri ke tiang C di kanan. C harus berisi seluruh tumpukan untuk menang.",
        steps = listOf(
            "Ketuk tiang asal lalu tiang tujuan, atau seret dari satu tiang ke tiang lain. Hanya cakram teratas yang bisa dipindahkan.",
            "Taruh cakram di tiang kosong atau di atas cakram yang lebih besar. Tiang B di tengah bisa dipakai untuk menampung cakram sementara.",
            "Bebaskan cakram terbesar dengan memindahkan tumpukan kecil ke B. Pindahkan cakram terbesar ke C, lalu susun tumpukan kecil di atasnya dengan bantuan tiang A."
        )
    )
    TrackedGame.GAME_24 -> ArcadeGuide(
        goal = "Susun 4 kartu angka dan 3 kartu kalibataku (+, −, ×, ÷) agar persamaan menghasilkan tepat 24.",
        steps = listOf(
            "Seret kartu angka (kuning) ke 4 slot angka kuning dan kartu kalibataku (biru) ke 3 slot operator biru.",
            "Gunakan bar KURUNG (◀ / ▶) di bawah papan persamaan untuk mengelompokkan operasi, dan tekan ✕ untuk menghapus kurung. Hasil antara boleh berupa pecahan.",
            "Tersedia 100 Stage unik: Stage x1–x3 Mudah, Stage x4–x9 Menengah, dan kelipatan 10 (★) adalah Stage Sulit."
        )
    )
    TrackedGame.FLAPPY_DODGER -> ArcadeGuide(
        goal = "Kejar rekor sebanyak mungkin celah yang dilewati. Rintangan terus datang sepanjang ronde.",
        steps = listOf(
            "Tekan Play untuk mulai. Ketuk arena untuk menaikkan pesawat kertas. Pesawat turun kembali setelah dorongan habis.",
            "Lewati celah di antara penghalang atas dan bawah untuk mendapat 1 poin. Atur jeda antar ketukan supaya pesawat berada dekat tengah celah.",
            "Ronde berakhir saat pesawat menyentuh penghalang, langit-langit, atau lantai."
        )
    )
    TrackedGame.DINO_RUNNER -> ArcadeGuide(
        goal = "Kejar rekor jarak sejauh mungkin. Ronde terus berjalan sampai Dino menabrak rintangan.",
        steps = listOf(
            "Tekan Play. Dino berlari otomatis dan kecepatannya bertambah seiring jarak.",
            "Tekan Lompat untuk melewati batu di tanah. Tahan Tunduk untuk lewat di bawah rintangan terbang, lalu lepaskan setelah rintangan lewat.",
            "Perhatikan rintangan berikutnya sedini mungkin. Jarak dan jumlah rintangan yang dilewati dicatat di statistik."
        )
    )
    TrackedGame.FRUIT_SLICER -> ArcadeGuide(
        goal = "Kejar skor setinggi mungkin sebelum tiga nyawa habis.",
        steps = listOf(
            "Tekan Play, lalu gesek melintasi buah yang sedang melambung untuk memotongnya. Hindari bom. Setiap bom yang terpotong mengurangi satu nyawa.",
            "Potong buah berturut-turut untuk menaikkan pengali dari ×1 sampai ×5. Setiap potongan memberi 10 poin dikalikan pengali saat itu. Kamu boleh mengangkat jari di antara potongan.",
            "Buah yang jatuh hanya mereset kombo. Ronde baru berakhir saat kamu memotong bom ketiga."
        )
    )
    TrackedGame.BEAD_SORT -> ArcadeGuide(
        goal = "Susun seluruh blok manik pada posisi warna target yang tepat hingga pola mosaik selesai 100%.",
        steps = listOf(
            "Ketuk blok manik yang salah di papan untuk mengangkatnya ke salah satu dari 2 tray penampung.",
            "Ketuk tray berisi manik lalu ketuk petak kosong di papan untuk menempatkannya kembali.",
            "Manik yang ditempatkan di posisi yang benar akan berkilau dan terkunci. Selesaikan semua blok untuk menang!"
        )
    )
    TrackedGame.SAND_BUS -> ArcadeGuide(
        goal = "Sedot habis seluruh lukisan pasir 256×256 beserta tumpukan cadangan di atasnya memakai konvoi bus 3D warna yang sesuai.",
        steps = listOf(
            "Ketuk bus 3D (Kecil, Sedang, atau Besar) di parkiran bawah yang jalurnya bebas untuk mengirimnya ke jalanan lurus (maks 5 bus bersamaan).",
            "Bus melaju dari kiri ke kanan sambil menyedot pasir warna sama dari dasar wadah (tidak menembus warna penghalang) dan memutar kembali dari kiri bila tangkinya belum penuh.",
            "Gunakan +1 SLOT (slot jalan ke-6) atau booster MAGNET (1× per stage) jika terdesak. Mengulang stage tanpa bantuan akan membersihkan tanda bantuan di stage tersebut."
        )
    )
    else -> error("Missing arcade guide for ${game.title}")
}
