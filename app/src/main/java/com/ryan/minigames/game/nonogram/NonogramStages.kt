package com.ryan.minigames.game.nonogram

enum class NonogramDifficulty(val label: String) {
    EASY("Mudah"),
    MEDIUM("Sedang"),
    HARD("Sulit")
}

data class NonogramStageDef(
    val stageNumber: Int,
    val difficulty: NonogramDifficulty,
    val size: Int,
    val title: String,
    val colorGrid: String
) {
    fun toSolutionArray(): IntArray = IntArray(size * size) { i -> if (colorGrid[i] != '.') 1 else 0 }
    fun colorAt(index: Int): Int = NonogramStages.paletteColor(colorGrid.getOrElse(index) { '.' })
}

object NonogramStages {
    const val TOTAL_STAGES = 100

    fun isBossStage(stageNumber: Int): Boolean = stageNumber % 10 == 0

    fun paletteColor(code: Char): Int = when (code) {
        'R' -> 0xFFE63946.toInt()
        'P' -> 0xFFFF7597.toInt()
        'O' -> 0xFFFF8C24.toInt()
        'Y' -> 0xFFFFD43B.toInt()
        'G' -> 0xFF2EB85C.toInt()
        'D' -> 0xFF1B7A43.toInt()
        'T' -> 0xFF22B8CF.toInt()
        'B' -> 0xFF2B6CE0.toInt()
        'N' -> 0xFF1D3557.toInt()
        'V' -> 0xFF8B5CF6.toInt()
        'W' -> 0xFF9C5A28.toInt()
        'K' -> 0xFF2B2D42.toInt()
        'S' -> 0xFFCBD5E1.toInt()
        'C' -> 0xFFFFF3D6.toInt()
        else -> 0xFF3C9494.toInt()
    }

    private val catalog: List<NonogramStageDef> by lazy {
        listOf(
            NonogramStageDef(1, NonogramDifficulty.EASY, 5, "Hati Merah", ".R.R.RPRPRRRRRR.RRR...R.."),
            NonogramStageDef(2, NonogramDifficulty.EASY, 5, "Bintang Emas", "..Y...YYY.YYYYY.YOY.Y...Y"),
            NonogramStageDef(3, NonogramDifficulty.EASY, 5, "Rumah Mini", "..R...RRR.RRRRR.CWC..CWC."),
            NonogramStageDef(4, NonogramDifficulty.MEDIUM, 5, "Jamur Merah", ".RRR.RCRCRRRRRR..C...CCC."),
            NonogramStageDef(5, NonogramDifficulty.MEDIUM, 5, "Senyum Ceria", ".YYY.YKYKYYYYYYYKKKY.YYY."),
            NonogramStageDef(6, NonogramDifficulty.MEDIUM, 5, "Ikan Kecil", "..BB.B.BTBBBBBBB.BBB..BB."),
            NonogramStageDef(7, NonogramDifficulty.MEDIUM, 5, "Pohon Cemara", "..G...GGG.GGDGG.GGG...W.."),
            NonogramStageDef(8, NonogramDifficulty.MEDIUM, 5, "Berlian Biru", "Y.T.Y.TBT.TBBBT.TBT...B.."),
            NonogramStageDef(9, NonogramDifficulty.MEDIUM, 5, "Mahkota Emas", "Y.Y.YYOYOYYYYYYYRRYRYYYYY"),
            NonogramStageDef(10, NonogramDifficulty.HARD, 5, "Kucing Mini", "O...OOO.OOOKOKOOOPOO.OOO."),
            NonogramStageDef(11, NonogramDifficulty.EASY, 6, "Apel Merah", "...G....WW...RRRR.RPRRRRRRRRRR.RRRR."),
            NonogramStageDef(12, NonogramDifficulty.EASY, 6, "Ceri Manis", "...GG...G.G..G..G.RR..RRRPRRPR.R..R."),
            NonogramStageDef(13, NonogramDifficulty.EASY, 6, "Kopi Panas", ".S..S.....S.WWWWW.WCCCWWWCCCW..WWW.."),
            NonogramStageDef(14, NonogramDifficulty.MEDIUM, 6, "Payung Hujan", "..BB...BTTB.BBBBBB...W.....W....WW.."),
            NonogramStageDef(15, NonogramDifficulty.MEDIUM, 6, "Mobil Mini", ".......RRRR.RTTTTRRRRRRRRKRRKR.K..K."),
            NonogramStageDef(16, NonogramDifficulty.MEDIUM, 6, "Roket Kecil", "..RR...RSSS..SBTB.RSSSSR.OYYO...OO.."),
            NonogramStageDef(17, NonogramDifficulty.MEDIUM, 6, "Bunga Tulip", "P.PP.PPRRRRP.PPPP...GG...GGGG...GG.."),
            NonogramStageDef(18, NonogramDifficulty.MEDIUM, 6, "Kura-kura", "..GG...GDDG.GDDDDGGGGGGGD.DD.D......"),
            NonogramStageDef(19, NonogramDifficulty.MEDIUM, 6, "Kunci Emas", ".YYY..Y...Y..YYY....Y.....YYY...YY.."),
            NonogramStageDef(20, NonogramDifficulty.HARD, 6, "Kastil Mini", "S.SS.SSSSSSS.SSSS.SSWWSSSSWWSSSSSSSS"),
            NonogramStageDef(21, NonogramDifficulty.EASY, 7, "Kupu-kupu", "O.....OOO.K.OOOYOKOYO.OOKOO.OYOKOYOOO.K.OOO.....O"),
            NonogramStageDef(22, NonogramDifficulty.EASY, 7, "Penguin", "..KKK...KCKCK..KKOKK.KKCCCKKKKCCCKK.KCCCK..OO.OO."),
            NonogramStageDef(23, NonogramDifficulty.EASY, 7, "Semangka", ".......GGGGGGGGRRRRRG.GRKRG..GRRRG...GRG.....G..."),
            NonogramStageDef(24, NonogramDifficulty.MEDIUM, 7, "Es Krim", "..PPP...PPPPP.PPPPPPP.WWWWW...WWW....WWW.....W..."),
            NonogramStageDef(25, NonogramDifficulty.MEDIUM, 7, "Pedang Ksatria", ".....SS....SSS...SSS..Y.SS....YY....W.Y...W......"),
            NonogramStageDef(26, NonogramDifficulty.MEDIUM, 7, "Bulan Sabit", "..YYYY..YYY...YYY....YYY....YYY.....YYY.....YYYY."),
            NonogramStageDef(27, NonogramDifficulty.MEDIUM, 7, "Kaktus Gurun", "...G...G..G..GG..G..GGGGGGGG...G.....GGG...WWWWW."),
            NonogramStageDef(28, NonogramDifficulty.MEDIUM, 7, "Lonceng Emas", "...Y.....YYY...YYYYY..YYYYY.YYYYYYYYYYYYYY...O..."),
            NonogramStageDef(29, NonogramDifficulty.MEDIUM, 7, "Kapal Layar", "...S......SS....SSS...SSSS..WWWWWWW.WWWWW.BBBBBBB"),
            NonogramStageDef(30, NonogramDifficulty.HARD, 7, "Robot Mini", "...R....SSSSS..STSTS..SSSSS.SSBBBSS.SSSSS..SS.SS."),
            NonogramStageDef(31, NonogramDifficulty.EASY, 8, "Hati Permata", "PRPRRRRRRPRPRRRRPRPRRRRRRPRPRRRRRRRRRRRR..RRRR.....RR......RR..."),
            NonogramStageDef(32, NonogramDifficulty.EASY, 8, "Bintang Jatuh", "...........YY......YY....YYOOYY....OO.....YYYY....Y..Y.........."),
            NonogramStageDef(33, NonogramDifficulty.EASY, 8, "Rumah Pedesaan", "..RRR....RRRRR..RRRRRRR.RRRRRRRR.CCCCCC..CTWWCC..CCWWCC..CCWWCC."),
            NonogramStageDef(34, NonogramDifficulty.MEDIUM, 8, "Jamur Hutan", "..RRRR...RCRRCR..CRRCRR.RRRCRRCRRRCRRCRR..CCCC....CCCC....CCCC.."),
            NonogramStageDef(35, NonogramDifficulty.MEDIUM, 8, "Kucing Oren", ".O....O..OOOOOO..OOOOOO..OYOYOO..OOPOOO..OOOOOO...OOOO.....OO..."),
            NonogramStageDef(36, NonogramDifficulty.MEDIUM, 8, "Gurita Ungu", "...VV.....VVVV...VCVCVV..VVVVVV.V.VVVVV..V.VVV..V.V...V..V.V.V.."),
            NonogramStageDef(37, NonogramDifficulty.MEDIUM, 8, "Pesawat Jet", "...SS......SS......TS......SS...BBBBBBBBSSSSSSSS..BBBB.....OS..."),
            NonogramStageDef(38, NonogramDifficulty.MEDIUM, 8, "Kue Ulang Tahun", "...Y.......O.......R.......R......PPPP....RPRP...WWWWWW..WWWWWW."),
            NonogramStageDef(39, NonogramDifficulty.MEDIUM, 8, "Pohon Apel", "..GGG.....GGG....GGGGG....GGG....GGGGG..GGRGYGGG...WW......WW..."),
            NonogramStageDef(40, NonogramDifficulty.HARD, 8, "Naga Api", "..O.O....RRRROOO.RYROOOO.RRROOOO...RRR.....RRR....RRRR....RRRR.."),
            NonogramStageDef(41, NonogramDifficulty.EASY, 9, "Bunga Matahari", "...YYY.....YYYYY...YYYWYYY.YYYWWWYYYYYWWWWWYYYYYWWWYYY.YYYWYYY...YYGYY.....YGY..."),
            NonogramStageDef(42, NonogramDifficulty.EASY, 9, "Burung Hantu", "...........WWWWW....WYWWY...WKYYYKY..WYYOWYY..WWCCCWW..WWCCCWW...WCCCW.....WWW..."),
            NonogramStageDef(43, NonogramDifficulty.EASY, 9, "Paus Biru", "..T.T.......T.................BB..BB.BCBBBBBB.BBBBBBBB.BBBBBBB...CCCBB..........."),
            NonogramStageDef(44, NonogramDifficulty.MEDIUM, 9, "Kastil Batu", ".R.....R.SSS...SSSSSSS.SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSWWSSSSSSSWWSSSSSSSWWSSSS"),
            NonogramStageDef(45, NonogramDifficulty.MEDIUM, 9, "Roket Merah", "....R.......RRR.....SSSSS....SSTSS....STTTS....SSSSS...RRRRRRR....OOO......OYO..."),
            NonogramStageDef(46, NonogramDifficulty.MEDIUM, 9, "Mahkota Raja", "R...R...RY...Y...YY...Y...YY...Y...YYYYYYYYYYYYRYRYRYYYYYYYYYYYYOOOOOOOY........."),
            NonogramStageDef(47, NonogramDifficulty.MEDIUM, 9, "Nanas Tropis", "..DGGGD.....GGG......GGG......OYO.....OYOYO...OYOYOYO..YOYOYOY...YOYOY.....YOY..."),
            NonogramStageDef(48, NonogramDifficulty.MEDIUM, 9, "Panda Lucu", "..........KKKCKKK..KCCCCCK..CCKCCKC..CKKKKKK..CCKKCKC..CCCCCCC...CCCCC......C...."),
            NonogramStageDef(49, NonogramDifficulty.MEDIUM, 9, "Piala Emas", "...........YYYYY..OOYYYYYOOOOYYYYYOO..YYYYY......Y........Y......WWWWW....WWWWW.."),
            NonogramStageDef(50, NonogramDifficulty.HARD, 9, "Kapal Layar", ".............CC......RCCC.....RCCC....RRCCCC...RRCCCC..WWWWWWW..WWWWWWW.BBBBBBBBB"),
            NonogramStageDef(51, NonogramDifficulty.EASY, 10, "Hati Pink", ".PRPRPPPP.PRPRPPPPPPRPRPRPPPPPPRPRPPPPPPRPRPRPPPPPPPPPPPPPPP..PPPPPP.....PPPP.......PP........PP...."),
            NonogramStageDef(52, NonogramDifficulty.EASY, 10, "Bintang Laut", "..............TT........TT....TTT.BB.TTT.TTBBBBTT.....BB.......TBBT.....TT..TT....T....T............"),
            NonogramStageDef(53, NonogramDifficulty.EASY, 10, "Rumah Biru", "...BBB......BBBBB....BBBBBBB..BBBBBBBBB.BBBBBBBBBB.CCCCCCCC..CTCCCCTC..CCCWWCCC..CCCWWCCC..CCCWWCCC."),
            NonogramStageDef(54, NonogramDifficulty.MEDIUM, 10, "Jamur Ungu", "...VVVV.....CVVCVV...CVVCVVCV..VVCVVCVV.VVCVVCVVCVVCVVCVVCVV...CCCC......CCCC......CCCC......CCCC..."),
            NonogramStageDef(55, NonogramDifficulty.MEDIUM, 10, "Kucing Hitam", ".K......K..KK....KK..KKKKKKKK...KKKKKK...KYKKKYKK..KKKPKKKK..KKKKKKKK...KKKKKK.....KKKK............."),
            NonogramStageDef(56, NonogramDifficulty.MEDIUM, 10, "Gurita Pink", "....PP.......PPPP.....PPPPPP....PCPCPP....PPPPPP...PPPPPPP..P.PPPPP.P..P.P.P.P..P.P...P.P..P.P.P.P.."),
            NonogramStageDef(57, NonogramDifficulty.MEDIUM, 10, "Jet Merah", "....SS........SS........TS........SS........SS....RRRRRRRRRRSSSSSSSSSS....SS......RRRRRR......OS...."),
            NonogramStageDef(58, NonogramDifficulty.MEDIUM, 10, "Kue Krim", "....Y.........O.........R.........R.......CCCCCC....RCRCRC...WWWWWWWW..WWWWWWWW..WWWWWWWW..WWWWWWWW."),
            NonogramStageDef(59, NonogramDifficulty.MEDIUM, 10, "Pohon Sakura", "...PPP.......PPP......PPPPP......PPP......PPPPP...PPPYPCPPP...PPPPP...PPPYPCPPP.....WW........WW...."),
            NonogramStageDef(60, NonogramDifficulty.HARD, 10, "Naga Zamrud", "..O.O......GGGG..YYY.GYGG.YYYY.GGGGYYYYY...GGYYYYY...GGGGG.....GGGGG.....GGGGG....GGGGGG....GG..GG.."),
            NonogramStageDef(61, NonogramDifficulty.EASY, 10, "Stroberi Manis", "............GGGGG....YRRYRRYR..RRYRRYRR..RYRRYRR...YRRYRRY....RYRRY.....YRRYR......RYR.............."),
            NonogramStageDef(62, NonogramDifficulty.EASY, 10, "Rubah Oren", ".O......O..OO....OO..OOOOOOOO....OOOO.....KOOOKO...OOCCCOOO..OOCCCOOO...OCCCOO.....CKCO.......OO...."),
            NonogramStageDef(63, NonogramDifficulty.EASY, 10, "Jangkar Laut", "..............SS........BS......BBBBBB......B.........B.........B......N..B...N...N.B..N.....NNNN..."),
            NonogramStageDef(64, NonogramDifficulty.MEDIUM, 10, "Mercusuar", "....R........YYY.......RRR.......CCC......RRRRR.....CCCCC.....RRRRR.....CCCCC....RRRRRRR..BBBBBBBBBB"),
            NonogramStageDef(65, NonogramDifficulty.MEDIUM, 10, "Lampu Bohlam", ".............YYYY.....YYYYYY....YYCCYY....YCCCCY....YYCCYY.....YYYY......SSS.......SSS.......SSS...."),
            NonogramStageDef(66, NonogramDifficulty.MEDIUM, 10, "Kamera Retro", "............KKK......KKKKKKKK..KKKSSKRK..KKSTTSKK..KKSTTSKK..KKSTTSKK..KKKSSKKK..KKKKKKKK..........."),
            NonogramStageDef(67, NonogramDifficulty.MEDIUM, 10, "Payung Ungu", "............PPPPP....VVVVVVV..PPPPPPPPP.VVVVVVVVVVPPPPPPPPPP....W.........W.........W........WW....."),
            NonogramStageDef(68, NonogramDifficulty.MEDIUM, 10, "Burung Hantu Malam", "............NNNNNN....NNNNNN...NYKYNKYY..NYYONYYY..NNNNNNNN..NNCCCCNN..NNCCCCNN...NCCCCN......NN...."),
            NonogramStageDef(69, NonogramDifficulty.MEDIUM, 10, "Paus Samudra", "..T.T........T............................NNNNNNNN.NCNNNNNNN.NNNNNNNNN.NNNNNNN....CCCCN............."),
            NonogramStageDef(70, NonogramDifficulty.HARD, 10, "Istana Raja", ".R......R.CCC....CCCCCCC.C.CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCWWWCCCCCCCWWWCCCCCCCWWWCCCC"),
            NonogramStageDef(71, NonogramDifficulty.EASY, 11, "Donat Pink", "..............WPPPW.....WTPPRPW...WPPPPPPPW..YPP...PPP..PPP...PYP..PPP...PPP..WPRPPTPPW...WPPPPPW.....WPPPW.............."),
            NonogramStageDef(72, NonogramDifficulty.EASY, 11, "Anak Bebek", "...............YYY.......YKYKY......YOOOY......YOOOY.....YYYYYYY....YYYYYYY....YYYYYYY....YYYYYYY....YYYYYYY.....OOYOO..."),
            NonogramStageDef(73, NonogramDifficulty.EASY, 11, "Pelangi Cerah", "..RRRRRRR..RRRRRRRRRRRRRRROOORRRRROOOOOOOOOROOYYYYYYYOOOYYGGGGGYYOYGGBBBBBGGYYGBBVVVBBGYGBBVV.VVBBGGBVV...VVBG..........."),
            NonogramStageDef(74, NonogramDifficulty.MEDIUM, 11, "Balon Udara", "..............RYYYR.....RRYYYRR....RRYYYRR....RRYYYRR....RRYYYRR....RRYYYRR.....RYYYR.......S.S........WWW........WWW...."),
            NonogramStageDef(75, NonogramDifficulty.MEDIUM, 11, "Roket Biru", ".....B.........BBB.......SSSSS......SSSSS......STTTS......STTTS......SSTSS......SSSSS.....BBBBBBB......OOO........OYO...."),
            NonogramStageDef(76, NonogramDifficulty.MEDIUM, 11, "Mahkota Toska", "T....T....TY....Y....YY....Y....YY....Y....YY....Y....YYYYYYYYYYYYYYTYTYTYTYYYYYYYYYYYYYYYYYYYYYYYYYOOOOOOOOOY..........."),
            NonogramStageDef(77, NonogramDifficulty.MEDIUM, 11, "Hati Ungu", ".VPVPVVVVV.VPVPVVVVVVVPVPVPVVVVVVVPVPVVVVVVVPVPVPVVVVVVVVVVVVVVVVVVVVVVVVVVVV..VVVVVVV.....VVVVV.......VVV.........V....."),
            NonogramStageDef(78, NonogramDifficulty.MEDIUM, 11, "Bintang Galaksi", ".....P..........P..........P......P...P...P..PPPVVVPPP...PPVVVPP......V.V.......PP.PP.....PP...PP....PP...PP............."),
            NonogramStageDef(79, NonogramDifficulty.MEDIUM, 11, "Rumah Senja", "....OOO.......OOOOO.....OOOOOOO...OOOOOOOOO.OOOOOOOOOOO.YYYYYYYYY..YTYYYYYTY..YYYYYYYYY..YYYYWYYYY..YYYYWYYYY..YYYYWYYYY."),
            NonogramStageDef(80, NonogramDifficulty.HARD, 11, "Naga Ungu", "..O.O.......VVVV...YYY.VYVV..YYYY.VVVVVYYYYY...VVVYYYYY...VVVVVV.....VVVVVV.....VVVVVV.....VVVVVV....VVVVVVV....VV...VV.."),
            NonogramStageDef(81, NonogramDifficulty.EASY, 11, "Kepiting Merah", "............RR.....RR..RR.....RR..RR..R..RR....RRRRR.....RRKRKRR....RRRRRRR....RRRRRRR..O.RRRRRRR.OO..RRRRR..O..........."),
            NonogramStageDef(82, NonogramDifficulty.EASY, 11, "Planet Saturnus", "..........................YYY....OOOYYYYY...YYYOOYYYY....YYYOOOY....YYYYYYOOO...YYYYYYYY....YYY.........................."),
            NonogramStageDef(83, NonogramDifficulty.EASY, 11, "Perisai Ksatria", "............BBBBBBBBB..BBBBYBBBB..BBBBYBBBB..BYYYYYYYB..NNNNYNNNN...NNNYNNN.....NNYNN.......NYN........NNN..............."),
            NonogramStageDef(84, NonogramDifficulty.MEDIUM, 11, "Pohon Musim Gugur", "....OOO........OOO.......OOOOO.......OOO.......OOOOO....OOOYOCOOO....OOOOO....OOOYOCOOO.OOOOOOOOOOO.....W..........W....."),
            NonogramStageDef(85, NonogramDifficulty.MEDIUM, 11, "Jet Toska", ".....S..........S..........T..........S..........S.....TTTTTTTTTTTSSSSSSSSSSS.....S..........S.......TTTTTTT.......O....."),
            NonogramStageDef(86, NonogramDifficulty.MEDIUM, 11, "Kue Toska", ".....Y..........O..........R..........R.......TTTTTTT....RTRTRTR...WWWWWWWWW..WWWWWWWWW..WWWWWWWWW..WWWWWWWWW..WWWWWWWWW."),
            NonogramStageDef(87, NonogramDifficulty.MEDIUM, 11, "Kucing Perak", ".S.......S..SS.....SS..SSSSSSSSS...SSSSSSS...SSSSSSSSS..SSYSSYSSS..SSSSPSSSS..SSSSSSSSS...SSSSSSS.....SSSSS.............."),
            NonogramStageDef(88, NonogramDifficulty.MEDIUM, 11, "Jamur Emas", "....OOO......COOCOOC...COOCOOCOO..OOCOOCOOC.OOCOOCOOCOOOCOOCOOCOOO...CCCCC......CCCCC......CCCCC......CCCCC......CCCCC..."),
            NonogramStageDef(89, NonogramDifficulty.MEDIUM, 11, "Gurita Merah", ".....R........RRRRR.....RRRRRRR....RCRRCRR....RRRRRRR....RRRRRRR..R.RRRRRRR.R.R.RRRRR.R.R.R.R...R.R.R.R.R.R.R.R.R.R...R.R"),
            NonogramStageDef(90, NonogramDifficulty.HARD, 11, "Kastil Kayu", ".R.......R.WWW.....WWWWWWW.W.WWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWW"),
            NonogramStageDef(91, NonogramDifficulty.EASY, 12, "Bunga Matahari Besar", "...............YYYYYY.....YYYYYYYY...YYYYWWYYYY..YYYWWWWYYY..YYWWWWWWYY..YYWWWWWWYY..YYYWWWWYYY..YYYYWWYYYY...YYYYYYYY.....YYGYYY........G......"),
            NonogramStageDef(92, NonogramDifficulty.EASY, 12, "Burung Hantu Ungu", "..............V..VV..V.....VVVVVV.....VYYVVVYY...VVKYYVYKYV..VVYYOVYYYV..VVVVVVVVVV..VVVCCCCVVV..VVVCCCCVVV...VVCCCCVV.....VVVVVV..............."),
            NonogramStageDef(93, NonogramDifficulty.EASY, 12, "Paus Toska", "...T.T..........T...................................TTT.......TTTTTTT.TT.TCTTTTTTTTT.TTTTTTTTTTT.TTTTTTTTT....TTTTTTT.....CCCCC................."),
            NonogramStageDef(94, NonogramDifficulty.MEDIUM, 12, "Roket Emas", ".....O..........OOO........SSSSS.......SSSSS.......SSTTS.......STTTT.......SSTTS.......SSSSS.......SSSSS......OOOOOOO.......OOO.........OYO....."),
            NonogramStageDef(95, NonogramDifficulty.MEDIUM, 12, "Mahkota Legenda", "V.....V....VY.....Y....YY.....Y....YY.....Y....YY.....Y....YY.....Y....YYYYYYYYYYYYYYYVYVYVYVYYYYYYYYYYYYYYYYYYYYYYYYYYYYOOOOOOOOOOY............"),
            NonogramStageDef(96, NonogramDifficulty.MEDIUM, 12, "Rumah Ajaib", "....VVV........VVVVV......VVVVVVV....VVVVVVVVV..VVVVVVVVVVV.VVVVVVVVVVVV.CCCCCCCCCC..CTCCCCCCTC..CCCCCCCCCC..CCCCWWCCCC..CCCCWWCCCC..CCCCWWCCCC."),
            NonogramStageDef(97, NonogramDifficulty.MEDIUM, 12, "Kucing Cokelat", ".W........W..WW......WW..WWWWWWWWWW..WWWWWWWWWW...WWWWWWWW...WWYWWWYWWW..WWWWPWWWWW..WWWWWWWWWW...WWWWWWWW....WWWWWWWW......WWWW................"),
            NonogramStageDef(98, NonogramDifficulty.MEDIUM, 12, "Kapal Petualang", ".................CC.........RCCC........RCCC.......RRCCCC......RRCCCC.....RRRCCCCC....RRRCCCCC...RRRRCCCCCC..WWWWWWWWWW..WWWWWWWWWW.BBBBBBBBBBBB"),
            NonogramStageDef(99, NonogramDifficulty.MEDIUM, 12, "Piala Juara", "..............YYYYYYYY..OOYYYYYYYYOOOOYYYYYYYYOO..YYYYYYYY....YYYYYYYY....YYYYYYYY.......Y...........Y...........Y........WWWWWWWW....WWWWWWWW.."),
            NonogramStageDef(100, NonogramDifficulty.HARD, 12, "Kastil Agung", ".R........R.SSS......SSSSSSS.S.S.SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSWWWSSSSSSSSSWWWSSSSSSSSSWWWSSSSS")
        )
    }

    fun getStage(stageNumber: Int): NonogramStageDef {
        val clamped = stageNumber.coerceIn(1, TOTAL_STAGES)
        return catalog[clamped - 1]
    }

    fun allStages(): List<NonogramStageDef> = catalog
}
