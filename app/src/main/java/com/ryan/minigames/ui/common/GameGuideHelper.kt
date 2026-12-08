package com.ryan.minigames.ui.common

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.R

object GameGuideHelper {

    enum class GameType {
        WORDLE,
        SUDOKU,
        BLOCK_PUZZLE,
        BLOCK_BLAST,
        SAND_SORT,
        TIC_TAC_TOE,
        MINESWEEPER,
        UNBLOCK_ME,
        FLOW_FREE,
        HASHI,
        MAHJONG,
        KILLER_SUDOKU,
        BEAD_SORT,
        CIRCUIT_ROTATE
    }

    fun showGuideDialog(context: Context, gameType: GameType) {
        val dialog = createGuideDialog(context)

        val tvTitle = dialog.findViewById<TextView>(R.id.tv_guide_title)
        val tvGameName = dialog.findViewById<TextView>(R.id.tv_guide_game_name)
        val tvContent = dialog.findViewById<TextView>(R.id.tv_guide_content)

        when (gameType) {
            GameType.WORDLE -> {
                tvTitle.text = "Panduan Wordle"
                tvGameName.text = "Tebak Kata Rahasia"
                tvContent.text = """
Tujuan Permainan:
Tebak kata rahasia yang tersembunyi dalam maksimal 6 kali percobaan tebakan.

Arti Warna Huruf:
• Hijau: Huruf benar dan berada di posisi yang tepat.
• Kuning: Huruf ada pada kata rahasia, namun posisinya salah.
• Abu-abu: Huruf tidak ada sama sekali di dalam kata rahasia.

Aturan Permainan:
• Setiap tebakan yang dikirimkan harus berupa kata baku yang valid sesuai kamus bahasa yang dipilih (Indonesia atau Inggris).
• Jumlah huruf tebakan harus tepat sesuai panjang kata yang dimainkan (4, 5, atau 6 huruf).
• Huruf yang sudah bertanda abu-abu pada keyboard sebaiknya dihindari pada tebakan berikutnya.

Tips & Strategi:
• Gunakan kata pembuka yang memiliki kombinasi vokal banyak (A, I, U, E, O) dan konsonan umum (S, R, T, N).
• Perhatikan huruf kuning dan pindahkan ke posisi kotak lain pada giliran berikutnya.
                """.trimIndent()
            }
            GameType.SUDOKU -> {
                tvTitle.text = "Panduan Sudoku"
                tvGameName.text = "Teka-Teki Angka Logika"
                tvContent.text = """
Tujuan Permainan:
Mengisi seluruh kotak kosong pada papan 9x9 dengan angka 1 sampai 9 secara benar.

Tiga Aturan Utama:
1. Setiap baris mendatar (horizontal) harus berisi angka 1 sampai 9 tanpa ada angka yang berulang.
2. Setiap kolom menurun (vertikal) harus berisi angka 1 sampai 9 tanpa ada angka yang berulang.
3. Setiap wilayah kotak 3x3 (total ada 9 wilayah kotak) harus berisi angka 1 sampai 9 tanpa ada angka yang berulang.

Fitur Bantuan:
• Mode Catatan (Pensil): Aktifkan untuk menulis coretan angka kandidat pada kotak yang belum pasti.
• Petunjuk (Hint): Membantu membuka jawaban yang valid jika kamu mengalami kebuntuan.
• Penghapus: Menghapus angka atau catatan pada kotak yang dipilih.

Aturan Kesalahan:
• Kamu memiliki batas toleransi maksimal 3 kali kesalahan input. Permainan akan berakhir jika kesalahan mencapai 3 kali.
                """.trimIndent()
            }
            GameType.BLOCK_PUZZLE -> {
                tvTitle.text = "Panduan Block Puzzle"
                tvGameName.text = "Arcade Balok Bertahan"
                tvContent.text = """
Tujuan Permainan:
Menyusun balok-balok tetromino yang jatuh untuk menghapus baris penuh dan bertahan dari baris batu yang terus naik.

Fungsi Tombol Kontrol:
• Tombol Panah Kiri / Kanan: Menggeser posisi balok ke samping.
• Tombol Putar: Memutar orientasi arah balok.
• Tombol Turun (Soft Drop): Mempercepat balok meluncur ke bawah.
• Tombol Jatuh Cepat (Hard Drop): Seketika menjatuhkan balok langsung ke dasar papan.

Aturan Tambahan:
• Setiap 14 detik, baris batu abu-abu baru akan muncul dari bagian bawah papan dan mendorong seluruh balok ke atas.
• Susun balok secara rapat hingga membentuk garis horizontal penuh untuk menghancurkannya dan meraih skor.
• Permainan berakhir jika tumpukan balok menyentuh batas paling atas papan permainan.
                """.trimIndent()
            }
            GameType.BLOCK_BLAST -> {
                tvTitle.text = "Panduan Block Blast"
                tvGameName.text = "Teka-Teki Balok 8x8"
                tvContent.text = """
Tujuan Permainan:
Menempatkan bentuk-bentuk balok dari dock ke papan 8x8 dan menghancurkannya untuk mencetak rekor skor tertinggi.

Cara Bermain:
• Pilih salah satu balok dari 3 pilihan di dock bawah. Seret atau ketuk kotak tujuan pada papan untuk menaruhnya.
• Hancurkan balok dengan mengisi baris horizontal (8 kotak) atau kolom vertikal (8 kotak) sampai penuh.

Pembersihan Simultan & Combo:
• Jika beberapa baris dan kolom terisi penuh dalam satu langkah yang sama, seluruhnya akan hancur serentak dan memberikan poin ekstra.
• Lakukan pembersihan baris secara berturut-turut pada setiap penempatan balok untuk memicu Combo Streak (Combo x2, x3, dst.) yang melipatgandakan skor.

Kondisi Game Over:
• Setelah ketiga balok di dock digunakan, 3 balok baru akan otomatis muncul.
• Permainan berakhir apabila tidak ada satupun balok tersisa di dock yang muat ditaruh di papan.
                """.trimIndent()
            }
            GameType.SAND_SORT -> {
                tvTitle.text = "Panduan Sand Sorting"
                tvGameName.text = "Pemisahan Warna Pasir"
                tvContent.text = """
Tujuan Permainan:
Memisahkan pasir aneka warna yang bercampur di dalam tabung hingga setiap tabung hanya berisi satu warna tunggal yang seragam.

Aturan Penuangan:
1. Ketuk tabung asal untuk memilih tabung yang ingin dituangkan (tabung akan terangkat ke atas).
2. Ketuk tabung tujuan untuk menuangkan pasir.
3. Pasir hanya dapat dituangkan jika:
   • Tabung tujuan belum penuh (kapasitas maksimal 4 lapisan).
   • Warna pasir teratas di tabung tujuan SAMA dengan warna pasir yang dituangkan, ATAU tabung tujuan masih dalam keadaan kosong.
4. Seluruh lapisan pasir dengan warna yang sama dan bersambung akan langsung tertuang sekaligus selama ruang tabung tujuan mencukupi.

Fitur Pendukung:
• Batal (Undo): Mengembalikan penuangan terakhir jika terjadi kekeliruan langkah.
• Ulang (Restart): Mengulang susunan awal dari level saat ini.
• Pilihan Jumlah Tabung: Mainkan tingkat kesulitan 5, 7, atau 9 botol sesuai seleramu.
                """.trimIndent()
            }
            GameType.TIC_TAC_TOE -> {
                tvTitle.text = "Panduan Tic-Tac-Toe"
                tvGameName.text = "Duel Klasik 3x3"
                tvContent.text = """
Tujuan Permainan:
Menjadi pemain pertama yang berhasil menyusun 3 simbol berurutan secara horizontal, vertikal, atau diagonal di papan 3x3.

Aturan Main:
• Pemain pertama memegang simbol X, sedangkan pemain kedua memegang simbol O.
• Pemain bergantian memilih salah satu kotak kosong pada papan 3x3.
• Jika seorang pemain berhasil menghubungkan 3 simbolnya dalam satu garis lurus, pemain tersebut langsung dinyatakan menang.
• Apabila seluruh 9 kotak telah terisi tanpa ada pemain yang membentuk 3 simbol berurutan, pertandingan dinyatakan seri.

Mode Permainan:
• Lawan Bot: Bertanding secara instan melawan kecerdasan buatan komputer.
• Duel Teman (Online): Kirimkan undangan ke obrolan temanmu. Temanmu akan menerima kartu undangan interaktif di chat, masuk ke lobby, dan menekan tombol Siap sebelum Host menekan Mulai.
                """.trimIndent()
            }
            GameType.MINESWEEPER -> {
                tvTitle.text = "Panduan Minesweeper"
                tvGameName.text = "Pembersih Ranjau Logika"
                tvContent.text = """
Tujuan Permainan:
Buka semua kotak yang aman tanpa menginjak ranjau yang tersembunyi!

Cara Bermain:
• Ketukan Pertama Aman: Kotak pertama yang kamu buka dan kotak-kotak di sekelilingnya dijamin 100% aman dan bukan ranjau.
• Arti Angka: Angka pada kotak yang terbuka menunjukkan berapa banyak ranjau yang ada di 8 kotak di sekeliling kotak tersebut (1 sampai 8).
• Kotak Kosong: Jika kamu membuka kotak yang tidak memiliki ranjau di sekitarnya (angka 0), semua kotak tetangganya yang aman akan otomatis terbuka sekaligus!

Mode & Kontrol:
• Mode Gali (Dig): Ketuk kotak untuk membukanya.
• Mode Bendera (Flag): Ketuk kotak untuk menandai tempat yang kamu curigai sebagai ranjau.
• Quick Flag: Kamu juga bisa menekan dan menahan (long-press) kotak kapan saja untuk memasang bendera tanpa perlu mengganti mode.

Tingkat Kesulitan:
• Mudah: Papan 8 x 8 dengan 10 ranjau.
• Sedang: Papan 12 x 9 dengan 20 ranjau.
• Sulit: Papan 16 x 10 dengan 35 ranjau.
                """.trimIndent()
            }
            GameType.UNBLOCK_ME -> {
                tvTitle.text = "Panduan Unblock Me"
                tvGameName.text = "Sliding Block Puzzle"
                tvContent.text = """
Tujuan Permainan:
Bebaskan balok merah target agar bisa meluncur keluar lewat pintu keluar di dinding kanan!

Aturan Geser:
• Balok Horizontal hanya bisa digeser ke kiri dan kanan.
• Balok Vertikal hanya bisa digeser ke atas dan ke bawah.
• Balok tidak bisa saling menabrak, menembus, atau keluar dari batas dinding papan.

Tips & Trik:
• Amati balok-balok yang menghalangi jalur lurus balok merah menuju pintu keluar.
• Rencanakan urutan geser: seringkali kamu harus memindahkan beberapa balok lain terlebih dahulu untuk memberi ruang bagi balok vertikal agar bisa turun atau naik.
• Jika buntu, kamu dapat menggunakan tombol Urungkan (Undo) atau tombol Ulang.
                """.trimIndent()
            }
            GameType.FLOW_FREE -> {
                tvTitle.text = "Panduan Flow Free"
                tvGameName.text = "Color Connect Pipes"
                tvContent.text = """
Tujuan Permainan:
Hubungkan semua pasangan titik yang memiliki warna sama menggunakan pipa garis tanpa saling bersilangan!

Aturan Permainan:
• Tarik garis dari satu titik warna ke titik pasangannya.
• Garis tidak boleh memotong atau bertumpukan dengan garis warna lain.
• Sempurna (100% Flow): Setiap petak kosong di papan harus terisi oleh jalur pipa.

Tips & Trik:
• Mulailah menghubungkan titik-titik yang berada di pinggir atau sudut papan terlebih dahulu.
• Sisakan ruang terbuka di bagian tengah untuk warna-warna yang jalurnya lebih panjang.
                """.trimIndent()
            }
            GameType.HASHI -> {
                tvTitle.text = "Panduan Hashi (Bridges)"
                tvGameName.text = "Jembatan Antar Pulau"
                tvContent.text = """
Tujuan Permainan:
Hubungkan semua pulau lingkaran menggunakan jembatan horizontal dan vertikal sesuai angka masing-masing pulau!

Aturan Jembatan:
1. Angka pada pulau menunjukkan jumlah total jembatan yang terhubung ke pulau tersebut (1 sampai 8).
2. Maksimal hanya boleh ada 2 jembatan (jembatan ganda) di antara dua pulau yang sama.
3. Jembatan hanya boleh membentang lurus horizontal atau vertikal dan tidak boleh menyilang jembatan lain maupun melompati pulau lain.
4. Seluruh pulau harus saling terhubung dalam satu kesatuan jaringan utuh (tidak boleh ada pulau terisolasi).

Cara Kontrol:
• Ketuk atau geser di antara dua pulau untuk menambah jembatan: 1 jembatan -> 2 jembatan -> hapus jembatan.
• Pulau yang sudah memenuhi kuotanya akan berubah warna menjadi hijau!
                """.trimIndent()
            }
            GameType.MAHJONG -> {
                tvTitle.text = "Panduan Mahjong Solitaire"
                tvGameName.text = "Shanghai Tile Matching"
                tvContent.text = """
Tujuan Permainan:
Bersihkan seluruh susunan batu Mahjong dari atas meja dengan mencocokkan pasangan batu yang bergambar kembar!

Syarat Batu Terbuka (Open Tile):
Batu hanya dapat dipilih jika:
1. Tidak tertutup oleh batu lain di atasnya (lapisan Z lebih tinggi).
2. Sisi kiri ATAU sisi kanannya bebas (tidak terjepit oleh batu lain di lapisan yang sama).

Tips & Trik:
• Dahulukan mencocokkan batu dari tumpukan yang paling tinggi agar batu di lapisan bawah terbuka.
• Buka batu-batu di baris panjang mendatar untuk memperluas pilihan batu yang bisa diambil.
• Gunakan tombol Petunjuk (Hint) atau Acak Ulang (Shuffle) jika kamu mengalami kebuntuan.
                """.trimIndent()
            }
            GameType.KILLER_SUDOKU -> {
                tvTitle.text = "Panduan Killer Sudoku"
                tvGameName.text = "Sudoku Jumlah Kandang"
                tvContent.text = """
Aturan Dasar Killer Sudoku:
1. Aturan Sudoku Standar:
   Setiap baris mendatar, kolom tegak, dan kotak 3x3 harus memuat angka 1 sampai 9 tanpa ada angka kembar.
2. Aturan Kandang (Cage):
   • Garis putus-putus mengelompokkan beberapa petak menjadi satu "kandang".
   • Angka kecil di sudut kiri-atas kandang adalah TARGET JUMLAH seluruh angka di dalam kandang tersebut.
   • TIDAK BOLEH ADA ANGKA KEMBAR di dalam satu kandang yang sama!
3. Ronde berakhir setelah tiga kesalahan. Catatan pensil tidak dihitung sebagai jawaban.

Tips Bermain:
• Manfaatkan kombinasi jumlah unik (misalnya: 3 dari 2 sel pasti 1+2; 4 dari 2 sel pasti 1+3; 17 dari 2 sel pasti 8+9).
• Gunakan Mode Catatan Pensil untuk menandai angka kemungkinan sebelum memutuskan jawaban pasti.
• Garis kandang akan berkedip hijau saat jumlah angka di dalamnya tepat dan valid!
                """.trimIndent()
            }
            GameType.BEAD_SORT -> {
                tvTitle.text = "Panduan Bead Sort"
                tvGameName.text = "Susun Manik Pixel Art"
                tvContent.text = """
Aturan Bermain:
1. Setiap stage menampilkan gambar pixel art yang tersusun dari manik-manik warna.
2. Di awal permainan, bola-bola manik berada di posisi warna yang salah (warna dasar kotak di bawahnya adalah warna target yang seharusnya).
3. Tersedia 2 wadah sementara berukuran 3x3 di bagian bawah layar (masing-masing menampung hingga 9 bola dengan warna yang sama).
4. Ketuk kelompok manik yang salah posisi di papan untuk mengangkat semua manik berwarna sama yang saling terhubung dalam area 3x3 (termasuk arah diagonal).
5. Saat manik sudah terangkat, ketuk salah satu wadah sementara 3x3 untuk menaruhnya di wadah, atau langsung ketuk lubang kosong berwarna sama di papan untuk memindahkannya secara manual.
6. Untuk memindahkan manik dari wadah ke papan, ketuk wadah lalu ketuk lubang kosong berwarna sama di papan.
7. Saat manik masuk ke posisi target yang benar, manik akan berkilau dan terkunci menjadi gambar pixel art yang utuh!

Tips Strategi:
• Jangan penuhi kedua wadah dengan warna yang lubang targetnya masih tertutup.
• Pilih kelompok warna yang membuka banyak lubang kosong untuk warna yang sedang ada di wadahmu.
                """.trimIndent()
            }
            GameType.CIRCUIT_ROTATE -> {
                tvTitle.text = "Panduan Circuit Rotate"
                tvGameName.text = "Sambung Jaringan Listrik"
                tvContent.text = """
Aturan Bermain:
1. Ketuk keping sirkuit untuk memutarnya 90 derajat searah jarum jam.
2. Sambungkan aliran listrik dari sumber kuning di tengah ke seluruh terminal hingga semua menyala.
3. Pastikan tidak ada ujung kabel yang bocor (titik merah) agar rangkaian sempurna.
4. Tersedia 100 stage unik: tiap blok 1-9 meningkat dari Mudah ke Menengah, dan kelipatan 10 (10, 20, ..., 100) adalah stage Sulit!
5. Stage yang sudah selesai dapat dilihat kembali wujud sempurnanya dan dimainkan ulang kapan saja lewat tombol COBA LAGI.
                """.trimIndent()
            }
        }

        presentGuide(dialog)
    }

    internal fun showArcadeGuide(context: Context, title: String, guide: ArcadeGuide): Dialog {
        val dialog = createGuideDialog(context)
        dialog.findViewById<TextView>(R.id.tv_guide_title).text = "Panduan Bermain"
        dialog.findViewById<TextView>(R.id.tv_guide_game_name).text = title
        dialog.findViewById<TextView>(R.id.tv_guide_content).text = buildSpannedString {
            bold { append("Tujuan") }
            append("\n").append(guide.goal).append("\n\n")
            bold { append("Cara main") }
            guide.steps.forEachIndexed { index, step -> append("\n\n${index + 1}. $step") }
        }
        presentGuide(dialog)
        return dialog
    }

    private fun createGuideDialog(context: Context) = Dialog(context).apply {
        setContentView(R.layout.dialog_game_guide)
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setCancelable(true)
        findViewById<MaterialButton>(R.id.btn_guide_close).setOnClickListener { dismiss() }
    }

    private fun presentGuide(dialog: Dialog) {
        dialog.show()
        val displayMetrics = dialog.context.resources.displayMetrics
        val dialogWidth = (displayMetrics.widthPixels * 0.90).toInt().coerceIn(
            (310 * displayMetrics.density).toInt(),
            (440 * displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}

