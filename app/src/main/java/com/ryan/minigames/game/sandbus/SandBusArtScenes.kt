package com.ryan.minigames.game.sandbus

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-detail 256x256 full-block illustrated Sand Art Scene Composer + ARGB Image-to-Sand Quantizer.
 * Every single cell in the rectangle is 100% filled with sand (zero empty air gaps at t = 0),
 * so the illustration stands crisp and motionless until buses carve sand from the bottom lip.
 */
object SandBusArtScenes {

    val SCENE_TITLES = listOf(
        "Rumah Pedesaan",      // 0
        "Kapal Layar",         // 1
        "Kucing Manis",        // 2
        "Kastil Kerajaan",     // 3
        "Kereta Uap",          // 4
        "Roket Antariksa",     // 5
        "Mobil Kota",          // 6
        "Kue Ulang Tahun",     // 7
        "Mercusuar Pantai",    // 8
        "Gunung & Cemara",     // 9
        "Ikan Tropis",         // 10
        "Burger Spesial",      // 11
        "Mahkota Raja",        // 12
        "Bunga Matahari",      // 13
        "Rumah Jamur"          // 14
    )

    /**
     * Converts any arbitrary ARGB pixel array (from Bitmap.getPixels) into a 100% full quantized
     * sand block using Euclidean RGB matching against [palette]. Transparent pixels use palette[0].
     */
    fun quantizeArgbToSandLayer(
        argbPixels: IntArray,
        srcW: Int,
        srcH: Int,
        destGrid: ByteArray,
        gridW: Int,
        yOffset: Int,
        layerH: Int,
        palette: List<Byte>
    ) {
        val palColors = palette.map { id -> SandBusColor.fromId(id) ?: SandBusColor.RED }
        val bgId = palette.first()
        for (y in 0 until layerH) {
            val sy = (y * srcH / layerH).coerceIn(0, srcH - 1)
            val dstRow = (yOffset + y) * gridW
            val srcRow = sy * srcW
            for (x in 0 until gridW) {
                val sx = (x * srcW / gridW).coerceIn(0, srcW - 1)
                val px = argbPixels[srcRow + sx]
                val alpha = (px ushr 24) and 0xFF
                if (alpha < 128) {
                    destGrid[dstRow + x] = bgId
                } else {
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    var bestId = bgId
                    var bestDist = Int.MAX_VALUE
                    for (i in palColors.indices) {
                        val pc = palColors[i].baseHex
                        val dr = r - ((pc ushr 16) and 0xFF)
                        val dg = g - ((pc ushr 8) and 0xFF)
                        val db = b - (pc and 0xFF)
                        val dist = dr * dr * 3 + dg * dg * 4 + db * db * 2
                        if (dist < bestDist) {
                            bestDist = dist
                            bestId = palColors[i].id
                        }
                    }
                    destGrid[dstRow + x] = bestId
                }
            }
        }
    }

    /**
     * Paints a complete, recognizable 256x256 illustrated scene into [grid] at vertical offset [yOffset].
     * Guaranteed 100% solid (every cell > 0).
     */
    fun paintMainScene(
        grid: ByteArray,
        w: Int,
        yOffset: Int,
        h: Int,
        sceneIndex: Int,
        palette: List<Byte>
    ) {
        val cv = SandCanvas(grid, w, yOffset, h)
        // Guarantee distinct slots when palette has >= 4 colors
        fun c(idx: Int): Byte = palette[idx.mod(palette.size)]
        val c0 = c(0) // Sky / Main backdrop
        val c1 = c(1) // Ground / Water / Secondary backdrop
        val c2 = c(2) // Primary subject body
        val c3 = c(3) // Accent / Roof / Highlight
        val c4 = if (palette.size >= 5) c(4) else c1
        val c5 = if (palette.size >= 6) c(5) else c3

        when (sceneIndex.mod(SCENE_TITLES.size)) {
            0 -> drawCountryHouse(cv, c0, c1, c2, c3, c4, c5)
            1 -> drawSailboatOcean(cv, c0, c1, c2, c3, c4, c5)
            2 -> drawCuteCatFace(cv, c0, c1, c2, c3, c4, c5)
            3 -> drawRoyalCastle(cv, c0, c1, c2, c3, c4, c5)
            4 -> drawSteamLocomotive(cv, c0, c1, c2, c3, c4, c5)
            5 -> drawSpaceRocket(cv, c0, c1, c2, c3, c4, c5)
            6 -> drawCityCar(cv, c0, c1, c2, c3, c4, c5)
            7 -> drawBirthdayCake(cv, c0, c1, c2, c3, c4, c5)
            8 -> drawCoastalLighthouse(cv, c0, c1, c2, c3, c4, c5)
            9 -> drawMountainPine(cv, c0, c1, c2, c3, c4, c5)
            10 -> drawTropicalFish(cv, c0, c1, c2, c3, c4, c5)
            11 -> drawGourmetBurger(cv, c0, c1, c2, c3, c4, c5)
            12 -> drawRoyalCrown(cv, c0, c1, c2, c3, c4, c5)
            13 -> drawSunflowerGarden(cv, c0, c1, c2, c3, c4, c5)
            else -> drawMushroomCottage(cv, c0, c1, c2, c3, c4, c5)
        }
    }

    /**
     * Paints an upper buffer layer (above the visible aquarium) 100% solid with rich layered waves,
     * chevrons, mosaic blocks, or secondary scenes so cascading sand looks vibrant and exciting!
     */
    fun paintUpperBufferLayer(
        grid: ByteArray,
        w: Int,
        yOffset: Int,
        h: Int,
        layerIndex: Int,
        stageNumber: Int,
        palette: List<Byte>
    ) {
        // Alternate between a secondary full-scene illustration and wavy multi-band strata!
        if (layerIndex % 2 == 1) {
            val altScene = (stageNumber + layerIndex * 4 + 2) % SCENE_TITLES.size
            val rotatedPalette = List(palette.size) { palette[(it + layerIndex) % palette.size] }
            paintMainScene(grid, w, yOffset, h, altScene, rotatedPalette)
            return
        }

        val pSize = palette.size
        val bands = (pSize + 2).coerceAtLeast(5)
        val freq = 2.0 * PI / w * (1.5 + (stageNumber % 3) * 0.5)
        val amp = h * 0.055
        for (y in 0 until h) {
            val rowOff = (yOffset + y) * w
            for (x in 0 until w) {
                val wave = sin(x * freq + layerIndex * 1.3) * amp + cos(x * freq * 0.5) * (amp * 0.5)
                val band = (((y + wave) / h) * bands).toInt().mod(pSize)
                grid[rowOff + x] = palette[band]
            }
        }
    }

    // =========================================================================
    // 15 RECOGNIZABLE FULL-FRAME SCENES (normalized 0f..1f coordinates -> 256x256)
    // =========================================================================

    private fun drawCountryHouse(cv: SandCanvas, sky: Byte, grass: Byte, wall: Byte, roof: Byte, wood: Byte, sun: Byte) {
        cv.fillAll(sky)
        // Sun & fluffy clouds
        cv.fillCircle(0.17f, 0.16f, 0.085f, sun)
        drawCloud(cv, 0.68f, 0.15f, 0.16f, wall)
        drawCloud(cv, 0.38f, 0.11f, 0.11f, wall)
        // Rolling hills + lawn
        cv.fillEllipse(0.25f, 0.78f, 0.45f, 0.16f, wood)
        cv.fillEllipse(0.82f, 0.78f, 0.40f, 0.15f, wood)
        cv.fillRect(0f, 0.74f, 1f, 1f, grass)
        // Winding stone footpath from door
        cv.fillQuad(0.45f, 0.75f, 0.55f, 0.75f, 0.62f, 1f, 0.36f, 1f, sun)
        // Chimney + smoke puffs
        cv.fillRect(0.61f, 0.25f, 0.68f, 0.45f, wood)
        cv.fillCircle(0.66f, 0.19f, 0.028f, wall)
        cv.fillCircle(0.70f, 0.14f, 0.022f, wall)
        // House main walls
        cv.fillRect(0.24f, 0.46f, 0.76f, 0.76f, wall)
        // Foundation trim
        cv.fillRect(0.22f, 0.73f, 0.78f, 0.76f, wood)
        // Pitched tiled roof + overhang + attic window
        cv.fillTriangle(0.17f, 0.48f, 0.50f, 0.21f, 0.83f, 0.48f, roof)
        cv.drawLine(0.17f, 0.48f, 0.50f, 0.21f, 0.022f, wood)
        cv.drawLine(0.83f, 0.48f, 0.50f, 0.21f, 0.022f, wood)
        cv.fillCircle(0.50f, 0.37f, 0.045f, sun)
        cv.drawRing(0.50f, 0.37f, 0.045f, 0.012f, wood)
        // Arched wooden front door + knob
        cv.fillRect(0.44f, 0.58f, 0.56f, 0.75f, roof)
        cv.fillCircle(0.50f, 0.58f, 0.06f, roof)
        cv.fillCircle(0.535f, 0.66f, 0.011f, sun)
        // Left & Right framed windows with cross panes
        for (wx in floatArrayOf(0.29f, 0.61f)) {
            cv.fillRect(wx, 0.54f, wx + 0.10f, 0.65f, sun)
            cv.strokeRect(wx, 0.54f, wx + 0.10f, 0.65f, 0.013f, wood)
            cv.drawLine(wx + 0.05f, 0.54f, wx + 0.05f, 0.65f, 0.01f, wood)
            cv.drawLine(wx, 0.595f, wx + 0.10f, 0.595f, 0.01f, wood)
        }
        // Lush side tree on left
        cv.fillRect(0.09f, 0.61f, 0.13f, 0.76f, roof)
        cv.fillCircle(0.11f, 0.55f, 0.075f, grass)
        cv.fillCircle(0.07f, 0.59f, 0.055f, grass)
        cv.fillCircle(0.15f, 0.59f, 0.055f, grass)
        // Garden bush & flowers on right
        cv.fillEllipse(0.86f, 0.73f, 0.09f, 0.05f, roof)
        cv.fillCircle(0.84f, 0.71f, 0.016f, sun)
        cv.fillCircle(0.89f, 0.72f, 0.016f, sun)
    }

    private fun drawSailboatOcean(cv: SandCanvas, sky: Byte, sea: Byte, sail: Byte, hull: Byte, sun: Byte, wave: Byte) {
        cv.fillAll(sky)
        // Sunset bands & large setting sun
        cv.fillRect(0f, 0.45f, 1f, 0.68f, sun)
        cv.fillCircle(0.75f, 0.54f, 0.15f, hull)
        drawCloud(cv, 0.24f, 0.16f, 0.15f, sail)
        // Ocean with wavy bands
        cv.fillWave(0.66f, 0.022f, 3.0f, 0f, sea)
        cv.fillWave(0.78f, 0.024f, 4.0f, 1.4f, wave)
        cv.fillWave(0.90f, 0.020f, 3.5f, 2.5f, sea)
        // Mast
        cv.fillRect(0.465f, 0.16f, 0.49f, 0.66f, hull)
        // Main billowing triangle sail + front jib sail
        cv.fillTriangle(0.495f, 0.19f, 0.495f, 0.60f, 0.77f, 0.58f, sail)
        cv.fillTriangle(0.455f, 0.24f, 0.455f, 0.60f, 0.22f, 0.59f, sail)
        // Stripe across main sail
        cv.fillQuad(0.495f, 0.42f, 0.66f, 0.42f, 0.70f, 0.48f, 0.495f, 0.48f, hull)
        // Top pennant flag
        cv.fillTriangle(0.49f, 0.15f, 0.49f, 0.20f, 0.59f, 0.175f, hull)
        // Boat wooden hull + portholes
        cv.fillQuad(0.18f, 0.62f, 0.80f, 0.62f, 0.69f, 0.74f, 0.28f, 0.74f, hull)
        cv.fillRect(0.20f, 0.61f, 0.78f, 0.635f, sun)
        for (px in floatArrayOf(0.36f, 0.49f, 0.62f)) {
            cv.fillCircle(px, 0.675f, 0.018f, sun)
        }
    }

    private fun drawCuteCatFace(cv: SandCanvas, bg: Byte, frame: Byte, fur: Byte, inner: Byte, eye: Byte, collar: Byte) {
        cv.fillAll(bg)
        // Decorative warm corner frame & polka dots
        cv.strokeRect(0.05f, 0.05f, 0.95f, 0.95f, 0.035f, frame)
        for (dx in floatArrayOf(0.14f, 0.86f)) {
            for (dy in floatArrayOf(0.16f, 0.84f)) cv.fillCircle(dx, dy, 0.03f, collar)
        }
        // Cat shoulders / body at bottom
        cv.fillEllipse(0.50f, 0.94f, 0.32f, 0.22f, fur)
        // Pointed cat ears (left & right) + inner pink/accent triangles
        cv.fillTriangle(0.20f, 0.46f, 0.25f, 0.16f, 0.44f, 0.34f, fur)
        cv.fillTriangle(0.80f, 0.46f, 0.75f, 0.16f, 0.56f, 0.34f, fur)
        cv.fillTriangle(0.24f, 0.43f, 0.27f, 0.23f, 0.40f, 0.35f, inner)
        cv.fillTriangle(0.76f, 0.43f, 0.73f, 0.23f, 0.60f, 0.35f, inner)
        // Round cat head + forehead tabby stripes
        cv.fillEllipse(0.50f, 0.54f, 0.31f, 0.26f, fur)
        cv.fillRect(0.485f, 0.30f, 0.515f, 0.39f, inner)
        cv.fillRect(0.43f, 0.31f, 0.455f, 0.37f, inner)
        cv.fillRect(0.545f, 0.31f, 0.57f, 0.37f, inner)
        // Big expressive eyes + pupils + sparkle
        for (ex in floatArrayOf(0.37f, 0.63f)) {
            cv.fillCircle(ex, 0.50f, 0.062f, bg)
            cv.fillEllipse(ex, 0.50f, 0.032f, 0.052f, eye)
            cv.fillCircle(ex - 0.015f, 0.48f, 0.015f, bg)
        }
        // Cute nose & 'w' smile
        cv.fillTriangle(0.465f, 0.58f, 0.535f, 0.58f, 0.50f, 0.62f, inner)
        cv.drawLine(0.50f, 0.62f, 0.44f, 0.66f, 0.015f, eye)
        cv.drawLine(0.44f, 0.66f, 0.39f, 0.63f, 0.015f, eye)
        cv.drawLine(0.50f, 0.62f, 0.56f, 0.66f, 0.015f, eye)
        cv.drawLine(0.56f, 0.66f, 0.61f, 0.63f, 0.015f, eye)
        // 6 Whiskers
        for (wy in floatArrayOf(-0.03f, 0.01f, 0.05f)) {
            cv.drawLine(0.13f, 0.58f + wy * 1.3f, 0.28f, 0.59f + wy * 0.6f, 0.012f, eye)
            cv.drawLine(0.87f, 0.58f + wy * 1.3f, 0.72f, 0.59f + wy * 0.6f, 0.012f, eye)
        }
        // Collar & golden bell
        cv.fillRect(0.32f, 0.77f, 0.68f, 0.82f, inner)
        cv.fillCircle(0.50f, 0.83f, 0.042f, collar)
        cv.fillCircle(0.50f, 0.84f, 0.012f, eye)
    }

    private fun drawRoyalCastle(cv: SandCanvas, sky: Byte, ground: Byte, stone: Byte, roof: Byte, gate: Byte, accent: Byte) {
        cv.fillAll(sky)
        cv.fillCircle(0.82f, 0.16f, 0.075f, accent)
        drawCloud(cv, 0.25f, 0.15f, 0.14f, stone)
        // Hills + grass + moat water
        cv.fillRect(0f, 0.76f, 1f, 1f, ground)
        cv.fillRect(0f, 0.84f, 1f, 0.93f, gate)
        // Drawbridge path
        cv.fillQuad(0.42f, 0.76f, 0.58f, 0.76f, 0.64f, 1f, 0.36f, 1f, accent)
        // Left & Right tall towers
        cv.fillRect(0.16f, 0.34f, 0.32f, 0.77f, stone)
        cv.fillRect(0.68f, 0.34f, 0.84f, 0.77f, stone)
        // Central high keep + curtain wall
        cv.fillRect(0.38f, 0.28f, 0.62f, 0.55f, stone)
        cv.fillRect(0.30f, 0.46f, 0.70f, 0.77f, stone)
        // Battlements (crenellations) along curtain wall
        for (i in 0 until 5) {
            val bx = 0.31f + i * 0.082f
            cv.fillRect(bx, 0.41f, bx + 0.05f, 0.46f, stone)
        }
        // Conical tower roofs + flying flags
        cv.fillTriangle(0.13f, 0.35f, 0.24f, 0.15f, 0.35f, 0.35f, roof)
        cv.fillTriangle(0.65f, 0.35f, 0.76f, 0.15f, 0.87f, 0.35f, roof)
        cv.fillTriangle(0.35f, 0.29f, 0.50f, 0.10f, 0.65f, 0.29f, roof)
        for (fx in floatArrayOf(0.24f, 0.50f, 0.76f)) {
            val fy = if (fx == 0.50f) 0.10f else 0.15f
            cv.drawLine(fx, fy - 0.07f, fx, fy, 0.01f, gate)
            cv.fillTriangle(fx, fy - 0.07f, fx, fy - 0.02f, fx + 0.08f, fy - 0.045f, accent)
        }
        // Grand arched castle gate + portcullis bars
        cv.fillRect(0.42f, 0.60f, 0.58f, 0.77f, roof)
        cv.fillCircle(0.50f, 0.60f, 0.08f, roof)
        cv.fillRect(0.44f, 0.62f, 0.56f, 0.77f, gate)
        cv.fillCircle(0.50f, 0.62f, 0.06f, gate)
        // Tower windows
        for (wx in floatArrayOf(0.24f, 0.76f)) {
            cv.fillRect(wx - 0.022f, 0.45f, wx + 0.022f, 0.54f, accent)
            cv.fillCircle(wx, 0.45f, 0.022f, accent)
        }
        cv.fillCircle(0.50f, 0.36f, 0.032f, accent)
    }

    private fun drawSteamLocomotive(cv: SandCanvas, sky: Byte, ground: Byte, body: Byte, accent: Byte, wheel: Byte, smoke: Byte) {
        cv.fillAll(sky)
        // Puffing steam trail
        cv.fillCircle(0.27f, 0.26f, 0.045f, smoke)
        cv.fillCircle(0.35f, 0.20f, 0.060f, smoke)
        cv.fillCircle(0.47f, 0.16f, 0.072f, smoke)
        cv.fillCircle(0.62f, 0.14f, 0.065f, smoke)
        // Ground + railway sleepers + steel rail
        cv.fillRect(0f, 0.78f, 1f, 1f, ground)
        for (i in 0 until 12) {
            val sx = 0.03f + i * 0.082f
            cv.fillRect(sx, 0.80f, sx + 0.045f, 0.85f, wheel)
        }
        cv.fillRect(0f, 0.78f, 1f, 0.805f, accent)
        // Train cab (right) + roof
        cv.fillRect(0.58f, 0.36f, 0.86f, 0.68f, body)
        cv.fillRect(0.55f, 0.32f, 0.89f, 0.37f, accent)
        cv.fillRect(0.64f, 0.41f, 0.80f, 0.53f, sky)
        // Cylindrical boiler + brass bands + smokestack + dome
        cv.fillRect(0.20f, 0.46f, 0.60f, 0.68f, body)
        cv.fillRect(0.36f, 0.46f, 0.39f, 0.68f, accent)
        cv.fillRect(0.50f, 0.46f, 0.53f, 0.68f, accent)
        cv.fillRect(0.23f, 0.32f, 0.31f, 0.47f, wheel)
        cv.fillQuad(0.20f, 0.29f, 0.34f, 0.29f, 0.31f, 0.34f, 0.23f, 0.34f, accent)
        cv.fillCircle(0.44f, 0.45f, 0.045f, accent)
        // Front headlamp & cowcatcher
        cv.fillRect(0.16f, 0.49f, 0.20f, 0.56f, accent)
        cv.fillTriangle(0.08f, 0.74f, 0.21f, 0.65f, 0.21f, 0.74f, accent)
        // Chassis bar
        cv.fillRect(0.18f, 0.66f, 0.88f, 0.71f, wheel)
        // 3 Large locomotive wheels + hubs + connecting rod
        for (wx in floatArrayOf(0.29f, 0.50f, 0.73f)) {
            cv.fillCircle(wx, 0.72f, 0.075f, wheel)
            cv.fillCircle(wx, 0.72f, 0.042f, accent)
            cv.fillCircle(wx, 0.72f, 0.016f, wheel)
        }
        cv.drawLine(0.29f, 0.72f, 0.73f, 0.72f, 0.016f, smoke)
    }

    private fun drawSpaceRocket(cv: SandCanvas, space: Byte, planet: Byte, body: Byte, red: Byte, flame: Byte, star: Byte) {
        cv.fillAll(space)
        // Stars scattered in space
        val starCoords = floatArrayOf(0.12f, 0.14f, 0.84f, 0.12f, 0.18f, 0.48f, 0.86f, 0.58f, 0.14f, 0.80f, 0.82f, 0.84f, 0.32f, 0.22f)
        for (i in starCoords.indices step 2) {
            cv.fillStar(starCoords[i], starCoords[i + 1], 0.028f, star)
        }
        // Ringed Saturn-like planet top-left + crescent moon bottom-right
        cv.drawLine(0.08f, 0.33f, 0.32f, 0.23f, 0.026f, flame)
        cv.fillCircle(0.20f, 0.28f, 0.072f, planet)
        cv.drawLine(0.11f, 0.315f, 0.29f, 0.245f, 0.018f, flame)
        cv.fillCircle(0.83f, 0.36f, 0.055f, planet)
        // Exhaust flame plume
        cv.fillTriangle(0.38f, 0.72f, 0.62f, 0.72f, 0.50f, 0.96f, red)
        cv.fillTriangle(0.43f, 0.72f, 0.57f, 0.72f, 0.50f, 0.89f, flame)
        // Left & Right swept fins + center fin
        cv.fillTriangle(0.36f, 0.52f, 0.36f, 0.74f, 0.20f, 0.78f, red)
        cv.fillTriangle(0.64f, 0.52f, 0.64f, 0.74f, 0.80f, 0.78f, red)
        // Main rocket fuselage + nose cone
        cv.fillEllipse(0.50f, 0.48f, 0.15f, 0.28f, body)
        cv.fillRect(0.37f, 0.45f, 0.63f, 0.70f, body)
        cv.fillTriangle(0.365f, 0.32f, 0.635f, 0.32f, 0.50f, 0.10f, red)
        cv.fillRect(0.37f, 0.67f, 0.63f, 0.72f, planet)
        // Round porthole window
        cv.fillCircle(0.50f, 0.44f, 0.068f, red)
        cv.fillCircle(0.50f, 0.44f, 0.048f, flame)
        cv.fillCircle(0.485f, 0.425f, 0.015f, body)
    }

    private fun drawCityCar(cv: SandCanvas, sky: Byte, road: Byte, car: Byte, trim: Byte, wheel: Byte, sun: Byte) {
        cv.fillAll(sky)
        cv.fillCircle(0.16f, 0.16f, 0.075f, sun)
        drawCloud(cv, 0.68f, 0.15f, 0.15f, trim)
        // City skyline silhouette in background
        cv.fillRect(0.06f, 0.36f, 0.22f, 0.70f, wheel)
        cv.fillRect(0.25f, 0.28f, 0.42f, 0.70f, trim)
        cv.fillRect(0.62f, 0.32f, 0.79f, 0.70f, wheel)
        cv.fillRect(0.81f, 0.40f, 0.95f, 0.70f, trim)
        // Asphalt highway + dashed lane markings
        cv.fillRect(0f, 0.70f, 1f, 1f, road)
        for (i in 0 until 5) {
            cv.fillRect(0.05f + i * 0.20f, 0.88f, 0.16f + i * 0.20f, 0.91f, sun)
        }
        // Car cabin roof + windows
        cv.fillQuad(0.28f, 0.43f, 0.66f, 0.43f, 0.76f, 0.56f, 0.20f, 0.56f, car)
        cv.fillQuad(0.31f, 0.46f, 0.47f, 0.46f, 0.47f, 0.55f, 0.24f, 0.55f, sky)
        cv.fillQuad(0.50f, 0.46f, 0.64f, 0.46f, 0.72f, 0.55f, 0.50f, 0.55f, sky)
        // Lower car body + bumpers + headlights
        cv.fillRoundRect(0.11f, 0.54f, 0.89f, 0.74f, 0.05f, car)
        cv.fillRect(0.84f, 0.58f, 0.89f, 0.64f, sun)
        cv.fillRect(0.11f, 0.58f, 0.15f, 0.64f, trim)
        cv.fillRect(0.14f, 0.68f, 0.86f, 0.71f, trim)
        // 2 Wheels with hubs
        for (wx in floatArrayOf(0.28f, 0.72f)) {
            cv.fillCircle(wx, 0.74f, 0.095f, wheel)
            cv.fillCircle(wx, 0.74f, 0.050f, sun)
            cv.fillCircle(wx, 0.74f, 0.020f, wheel)
        }
    }

    private fun drawBirthdayCake(cv: SandCanvas, bg: Byte, table: Byte, sponge: Byte, icing: Byte, flame: Byte, cherry: Byte) {
        cv.fillAll(bg)
        // Festive confetti dots
        val dots = floatArrayOf(0.12f, 0.15f, 0.86f, 0.14f, 0.15f, 0.42f, 0.88f, 0.44f, 0.24f, 0.26f, 0.76f, 0.24f)
        for (i in dots.indices step 2) cv.fillCircle(dots[i], dots[i + 1], 0.022f, if ((i / 2) % 2 == 0) flame else cherry)
        // Table & cake stand platter
        cv.fillRect(0f, 0.82f, 1f, 1f, table)
        cv.fillEllipse(0.50f, 0.82f, 0.42f, 0.05f, icing)
        // Bottom cake tier + wavy frosting drips
        cv.fillRoundRect(0.16f, 0.58f, 0.84f, 0.81f, 0.03f, sponge)
        cv.fillRect(0.16f, 0.58f, 0.84f, 0.64f, icing)
        for (i in 0 until 7) cv.fillCircle(0.21f + i * 0.096f, 0.64f, 0.035f, icing)
        // Top cake tier + frosting drips + cherries
        cv.fillRoundRect(0.26f, 0.37f, 0.74f, 0.58f, 0.03f, sponge)
        cv.fillRect(0.26f, 0.37f, 0.74f, 0.43f, icing)
        for (i in 0 until 5) {
            val cx = 0.31f + i * 0.095f
            cv.fillCircle(cx, 0.43f, 0.032f, icing)
            cv.fillCircle(cx, 0.36f, 0.022f, cherry)
        }
        // 3 Candles + glowing teardrop flames
        for (cx in floatArrayOf(0.36f, 0.50f, 0.64f)) {
            cv.fillRect(cx - 0.022f, 0.20f, cx + 0.022f, 0.36f, cherry)
            cv.fillEllipse(cx, 0.14f, 0.024f, 0.045f, flame)
            cv.fillCircle(cx, 0.15f, 0.012f, icing)
        }
    }

    private fun drawCoastalLighthouse(cv: SandCanvas, sky: Byte, sea: Byte, towerA: Byte, towerB: Byte, rock: Byte, beam: Byte) {
        cv.fillAll(sky)
        // Light beams radiating left & right from lantern room
        cv.fillTriangle(0.45f, 0.24f, 0f, 0.12f, 0f, 0.34f, beam)
        cv.fillTriangle(0.55f, 0.24f, 1f, 0.12f, 1f, 0.34f, beam)
        // Ocean waves + rocky headland
        cv.fillWave(0.72f, 0.022f, 3.5f, 0.4f, sea)
        cv.fillEllipse(0.50f, 0.82f, 0.34f, 0.14f, rock)
        // Tapered striped lighthouse tower
        cv.fillQuad(0.41f, 0.29f, 0.59f, 0.29f, 0.65f, 0.75f, 0.35f, 0.75f, towerA)
        cv.fillQuad(0.395f, 0.41f, 0.605f, 0.41f, 0.62f, 0.52f, 0.38f, 0.52f, towerB)
        cv.fillQuad(0.37f, 0.61f, 0.63f, 0.61f, 0.645f, 0.72f, 0.355f, 0.72f, towerB)
        // Balcony, glass lantern room & red dome roof
        cv.fillRect(0.38f, 0.27f, 0.62f, 0.30f, rock)
        cv.fillRect(0.43f, 0.19f, 0.57f, 0.27f, beam)
        cv.fillTriangle(0.40f, 0.19f, 0.60f, 0.19f, 0.50f, 0.10f, towerB)
        // Door & tower window
        cv.fillRect(0.47f, 0.65f, 0.53f, 0.75f, rock)
        cv.fillRect(0.48f, 0.45f, 0.52f, 0.50f, rock)
    }

    private fun drawMountainPine(cv: SandCanvas, sky: Byte, ground: Byte, pine: Byte, snow: Byte, trunk: Byte, star: Byte) {
        cv.fillAll(sky)
        // Twin snow-capped mountain peaks in background
        cv.fillTriangle(0.0f, 0.76f, 0.28f, 0.30f, 0.60f, 0.76f, trunk)
        cv.fillTriangle(0.28f, 0.30f, 0.19f, 0.45f, 0.37f, 0.45f, snow)
        cv.fillTriangle(0.42f, 0.76f, 0.76f, 0.26f, 1.0f, 0.76f, trunk)
        cv.fillTriangle(0.76f, 0.26f, 0.66f, 0.42f, 0.85f, 0.42f, snow)
        // Meadow floor
        cv.fillRect(0f, 0.75f, 1f, 1f, ground)
        // Pine trunk
        cv.fillRect(0.45f, 0.70f, 0.55f, 0.88f, trunk)
        // 4 Layered pine foliage tiers
        cv.fillTriangle(0.20f, 0.72f, 0.80f, 0.72f, 0.50f, 0.50f, pine)
        cv.fillTriangle(0.24f, 0.57f, 0.76f, 0.57f, 0.50f, 0.37f, pine)
        cv.fillTriangle(0.29f, 0.43f, 0.71f, 0.43f, 0.50f, 0.25f, pine)
        cv.fillTriangle(0.35f, 0.30f, 0.65f, 0.30f, 0.50f, 0.15f, pine)
        // Bright star topper + ornaments
        cv.fillStar(0.50f, 0.12f, 0.065f, star)
        val orn = floatArrayOf(0.42f, 0.38f, 0.58f, 0.40f, 0.37f, 0.53f, 0.52f, 0.51f, 0.63f, 0.54f, 0.34f, 0.66f, 0.50f, 0.65f, 0.66f, 0.67f)
        for (i in orn.indices step 2) cv.fillCircle(orn[i], orn[i + 1], 0.022f, if ((i / 2) % 2 == 0) star else snow)
    }

    private fun drawTropicalFish(cv: SandCanvas, water: Byte, sandBed: Byte, fishBody: Byte, stripe: Byte, coral: Byte, bubble: Byte) {
        cv.fillAll(water)
        // Sandy seabed + coral & seaweed
        cv.fillWave(0.82f, 0.025f, 2.5f, 0.2f, sandBed)
        cv.drawLine(0.14f, 0.84f, 0.12f, 0.58f, 0.03f, coral)
        cv.drawLine(0.13f, 0.70f, 0.20f, 0.61f, 0.025f, coral)
        cv.drawLine(0.85f, 0.84f, 0.88f, 0.56f, 0.03f, coral)
        cv.drawLine(0.87f, 0.68f, 0.80f, 0.60f, 0.025f, coral)
        // Rising bubbles
        cv.fillCircle(0.22f, 0.36f, 0.022f, bubble)
        cv.fillCircle(0.18f, 0.25f, 0.030f, bubble)
        cv.fillCircle(0.24f, 0.15f, 0.025f, bubble)
        // Fan tail + dorsal & pectoral fins
        cv.fillTriangle(0.66f, 0.48f, 0.89f, 0.30f, 0.89f, 0.66f, stripe)
        cv.fillTriangle(0.36f, 0.32f, 0.64f, 0.32f, 0.54f, 0.16f, stripe)
        cv.fillTriangle(0.42f, 0.64f, 0.62f, 0.64f, 0.54f, 0.76f, stripe)
        // Plump tropical fish body + vertical bands
        cv.fillEllipse(0.46f, 0.48f, 0.26f, 0.19f, fishBody)
        cv.fillRect(0.43f, 0.30f, 0.49f, 0.66f, stripe)
        cv.fillRect(0.55f, 0.32f, 0.60f, 0.64f, stripe)
        // Eye & smiling mouth
        cv.fillCircle(0.31f, 0.44f, 0.038f, bubble)
        cv.fillCircle(0.30f, 0.44f, 0.019f, coral)
        cv.drawLine(0.22f, 0.51f, 0.28f, 0.53f, 0.014f, coral)
    }

    private fun drawGourmetBurger(cv: SandCanvas, bg: Byte, plate: Byte, bun: Byte, patty: Byte, lettuce: Byte, cheese: Byte) {
        cv.fillAll(bg)
        cv.strokeRect(0.06f, 0.06f, 0.94f, 0.94f, 0.03f, plate)
        // Serving plate
        cv.fillEllipse(0.50f, 0.83f, 0.42f, 0.06f, plate)
        // Bottom bun
        cv.fillRoundRect(0.20f, 0.70f, 0.80f, 0.81f, 0.045f, bun)
        // Juicy dark patty
        cv.fillRoundRect(0.17f, 0.58f, 0.83f, 0.70f, 0.045f, patty)
        // Melted cheese triangles
        cv.fillRect(0.18f, 0.55f, 0.82f, 0.59f, cheese)
        cv.fillTriangle(0.28f, 0.58f, 0.42f, 0.58f, 0.35f, 0.67f, cheese)
        cv.fillTriangle(0.58f, 0.58f, 0.72f, 0.58f, 0.65f, 0.67f, cheese)
        // Ruffled lettuce + tomato slices
        for (i in 0 until 8) cv.fillCircle(0.20f + i * 0.085f, 0.53f, 0.042f, lettuce)
        cv.fillRect(0.22f, 0.46f, 0.78f, 0.51f, plate)
        // Domed sesame top bun
        cv.fillEllipse(0.50f, 0.43f, 0.31f, 0.19f, bun)
        cv.fillRect(0.19f, 0.43f, 0.81f, 0.47f, bun)
        val seeds = floatArrayOf(0.36f, 0.33f, 0.46f, 0.29f, 0.56f, 0.31f, 0.64f, 0.36f, 0.42f, 0.38f, 0.53f, 0.37f)
        for (i in seeds.indices step 2) cv.fillEllipse(seeds[i], seeds[i + 1], 0.018f, 0.009f, cheese)
    }

    private fun drawRoyalCrown(cv: SandCanvas, velvet: Byte, cushion: Byte, gold: Byte, ruby: Byte, emerald: Byte, pearl: Byte) {
        cv.fillAll(velvet)
        cv.strokeRect(0.06f, 0.06f, 0.94f, 0.94f, 0.03f, gold)
        // Royal velvet pillow base
        cv.fillRoundRect(0.14f, 0.73f, 0.86f, 0.88f, 0.06f, cushion)
        // Crown base band
        cv.fillRect(0.18f, 0.58f, 0.82f, 0.73f, gold)
        cv.fillRect(0.18f, 0.58f, 0.82f, 0.61f, ruby)
        cv.fillRect(0.18f, 0.70f, 0.82f, 0.73f, ruby)
        // 5 Royal crown spikes + pearl tips
        val tips = floatArrayOf(0.18f, 0.30f, 0.34f, 0.24f, 0.50f, 0.17f, 0.66f, 0.24f, 0.82f, 0.30f)
        val bases = floatArrayOf(0.18f, 0.34f, 0.50f, 0.66f, 0.82f)
        for (i in 0 until 5) {
            val leftX = (bases[i] - 0.10f).coerceAtLeast(0.18f)
            val rightX = (bases[i] + 0.10f).coerceAtMost(0.82f)
            val tx = tips[i * 2]
            val ty = tips[i * 2 + 1]
            cv.fillTriangle(leftX, 0.58f, rightX, 0.58f, tx, ty, gold)
            cv.fillCircle(tx, ty, 0.032f, pearl)
        }
        // Center diamond jewel + side gems
        cv.fillQuad(0.50f, 0.44f, 0.56f, 0.51f, 0.50f, 0.58f, 0.44f, 0.51f, ruby)
        for (gx in floatArrayOf(0.28f, 0.50f, 0.72f)) {
            cv.fillCircle(gx, 0.655f, 0.028f, if (gx == 0.50f) emerald else ruby)
        }
    }

    private fun drawSunflowerGarden(cv: SandCanvas, sky: Byte, grass: Byte, petal: Byte, center: Byte, leaf: Byte, fence: Byte) {
        cv.fillAll(sky)
        drawCloud(cv, 0.22f, 0.14f, 0.13f, fence)
        drawCloud(cv, 0.78f, 0.16f, 0.14f, fence)
        // White/wood picket fence + lawn
        for (i in 0 until 8) {
            val fx = 0.05f + i * 0.125f
            cv.fillRect(fx, 0.62f, fx + 0.07f, 0.82f, fence)
            cv.fillTriangle(fx, 0.62f, fx + 0.07f, 0.62f, fx + 0.035f, 0.57f, fence)
        }
        cv.fillRect(0f, 0.70f, 1f, 0.74f, fence)
        cv.fillRect(0f, 0.78f, 1f, 1f, grass)
        // Thick stem & twin leaves
        cv.fillRect(0.47f, 0.45f, 0.53f, 0.86f, leaf)
        cv.fillEllipse(0.36f, 0.66f, 0.11f, 0.05f, leaf)
        cv.fillEllipse(0.64f, 0.62f, 0.11f, 0.05f, leaf)
        // 16 Radiating sunflower petals
        for (i in 0 until 16) {
            val ang = i * (2.0 * PI / 16.0)
            val px = (0.50 + cos(ang) * 0.19).toFloat()
            val py = (0.37 + sin(ang) * 0.19).toFloat()
            cv.fillCircle(px, py, 0.058f, petal)
        }
        // Seed disk center + inner ring
        cv.fillCircle(0.50f, 0.37f, 0.135f, center)
        cv.drawRing(0.50f, 0.37f, 0.095f, 0.015f, petal)
    }

    private fun drawMushroomCottage(cv: SandCanvas, sky: Byte, grass: Byte, cap: Byte, stem: Byte, spot: Byte, door: Byte) {
        cv.fillAll(sky)
        drawCloud(cv, 0.22f, 0.14f, 0.13f, spot)
        cv.fillCircle(0.82f, 0.15f, 0.065f, spot)
        cv.fillRect(0f, 0.77f, 1f, 1f, grass)
        // Plump mushroom cottage stem
        cv.fillQuad(0.34f, 0.46f, 0.66f, 0.46f, 0.71f, 0.80f, 0.29f, 0.80f, stem)
        // Domed red/colored mushroom cap + spots
        cv.fillEllipse(0.50f, 0.42f, 0.37f, 0.22f, cap)
        cv.fillRect(0.14f, 0.42f, 0.86f, 0.48f, cap)
        cv.fillCircle(0.32f, 0.35f, 0.055f, spot)
        cv.fillCircle(0.52f, 0.28f, 0.062f, spot)
        cv.fillCircle(0.69f, 0.37f, 0.050f, spot)
        cv.fillCircle(0.44f, 0.41f, 0.038f, spot)
        // Round hobbit-style wooden door & little window
        cv.fillRect(0.43f, 0.62f, 0.57f, 0.80f, door)
        cv.fillCircle(0.50f, 0.62f, 0.07f, door)
        cv.fillCircle(0.54f, 0.69f, 0.012f, spot)
        cv.fillCircle(0.37f, 0.56f, 0.036f, spot)
        cv.drawRing(0.37f, 0.56f, 0.036f, 0.01f, door)
    }

    private fun drawCloud(cv: SandCanvas, cx: Float, cy: Float, width: Float, color: Byte) {
        val r = width * 0.32f
        cv.fillCircle(cx, cy, r * 1.15f, color)
        cv.fillCircle(cx - width * 0.35f, cy + r * 0.2f, r * 0.85f, color)
        cv.fillCircle(cx + width * 0.35f, cy + r * 0.2f, r * 0.85f, color)
    }

    // =========================================================================
    // FAST 2D SOFTWARE VECTOR RASTERIZER FOR SAND GRIDS
    // =========================================================================
    private class SandCanvas(
        private val grid: ByteArray,
        private val w: Int,
        private val yOffset: Int,
        private val h: Int
    ) {
        fun fillAll(color: Byte) {
            val start = yOffset * w
            val end = (yOffset + h) * w
            grid.fill(color, start, end)
        }

        private fun px(nx: Float): Int = (nx * w).roundToInt()
        private fun py(ny: Float): Int = (ny * h).roundToInt()

        fun fillRect(x0: Float, y0: Float, x1: Float, y1: Float, color: Byte) {
            val ix0 = px(min(x0, x1)).coerceIn(0, w)
            val ix1 = px(max(x0, x1)).coerceIn(0, w)
            val iy0 = py(min(y0, y1)).coerceIn(0, h)
            val iy1 = py(max(y0, y1)).coerceIn(0, h)
            for (y in iy0 until iy1) {
                val off = (yOffset + y) * w
                grid.fill(color, off + ix0, off + ix1)
            }
        }

        fun strokeRect(x0: Float, y0: Float, x1: Float, y1: Float, thickness: Float, color: Byte) {
            fillRect(x0, y0, x1, y0 + thickness, color)
            fillRect(x0, y1 - thickness, x1, y1, color)
            fillRect(x0, y0, x0 + thickness, y1, color)
            fillRect(x1 - thickness, y0, x1, y1, color)
        }

        fun fillRoundRect(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, color: Byte) {
            val rad = min(r, min(abs(x1 - x0), abs(y1 - y0)) * 0.5f)
            fillRect(x0 + rad, y0, x1 - rad, y1, color)
            fillRect(x0, y0 + rad, x1, y1 - rad, color)
            fillCircle(x0 + rad, y0 + rad, rad, color)
            fillCircle(x1 - rad, y0 + rad, rad, color)
            fillCircle(x0 + rad, y1 - rad, rad, color)
            fillCircle(x1 - rad, y1 - rad, rad, color)
        }

        fun fillCircle(cx: Float, cy: Float, r: Float, color: Byte) {
            fillEllipse(cx, cy, r, r, color)
        }

        fun fillEllipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Byte) {
            if (rx <= 0f || ry <= 0f) return
            val iy0 = py(cy - ry).coerceIn(0, h - 1)
            val iy1 = py(cy + ry).coerceIn(0, h - 1)
            for (y in iy0..iy1) {
                val ny = (y + 0.5f) / h
                val dy = (ny - cy) / ry
                val inside = 1f - dy * dy
                if (inside < 0f) continue
                val span = rx * sqrt(inside)
                val ix0 = px(cx - span).coerceIn(0, w)
                val ix1 = px(cx + span).coerceIn(0, w)
                if (ix1 > ix0) {
                    val off = (yOffset + y) * w
                    grid.fill(color, off + ix0, off + ix1)
                }
            }
        }

        fun drawRing(cx: Float, cy: Float, r: Float, thickness: Float, color: Byte) {
            val rOut = r + thickness * 0.5f
            val rIn = (r - thickness * 0.5f).coerceAtLeast(0f)
            val iy0 = py(cy - rOut).coerceIn(0, h - 1)
            val iy1 = py(cy + rOut).coerceIn(0, h - 1)
            val ix0 = px(cx - rOut).coerceIn(0, w - 1)
            val ix1 = px(cx + rOut).coerceIn(0, w - 1)
            for (y in iy0..iy1) {
                val ny = (y + 0.5f) / h - cy
                val off = (yOffset + y) * w
                for (x in ix0..ix1) {
                    val nx = (x + 0.5f) / w - cx
                    val d = hypot(nx, ny)
                    if (d in rIn..rOut) grid[off + x] = color
                }
            }
        }

        fun fillTriangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Byte) {
            val minX = px(minOf(x1, x2, x3)).coerceIn(0, w - 1)
            val maxX = px(maxOf(x1, x2, x3)).coerceIn(0, w - 1)
            val minY = py(minOf(y1, y2, y3)).coerceIn(0, h - 1)
            val maxY = py(maxOf(y1, y2, y3)).coerceIn(0, h - 1)
            val area = (x2 - x1) * (y3 - y1) - (x3 - x1) * (y2 - y1)
            if (abs(area) < 1e-6f) return
            val sign = if (area > 0f) 1f else -1f
            for (y in minY..maxY) {
                val ny = (y + 0.5f) / h
                val off = (yOffset + y) * w
                for (x in minX..maxX) {
                    val nx = (x + 0.5f) / w
                    val w1 = ((x2 - x1) * (ny - y1) - (y2 - y1) * (nx - x1)) * sign
                    val w2 = ((x3 - x2) * (ny - y2) - (y3 - y2) * (nx - x2)) * sign
                    val w3 = ((x1 - x3) * (ny - y3) - (y1 - y3) * (nx - x3)) * sign
                    if (w1 >= 0f && w2 >= 0f && w3 >= 0f) {
                        grid[off + x] = color
                    }
                }
            }
        }

        fun fillQuad(
            x1: Float, y1: Float,
            x2: Float, y2: Float,
            x3: Float, y3: Float,
            x4: Float, y4: Float,
            color: Byte
        ) {
            fillTriangle(x1, y1, x2, y2, x3, y3, color)
            fillTriangle(x1, y1, x3, y3, x4, y4, color)
        }

        fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float, color: Byte) {
            val r = thickness * 0.5f
            val minX = px(min(x1, x2) - r).coerceIn(0, w - 1)
            val maxX = px(max(x1, x2) + r).coerceIn(0, w - 1)
            val minY = py(min(y1, y2) - r).coerceIn(0, h - 1)
            val maxY = py(max(y1, y2) + r).coerceIn(0, h - 1)
            val dx = x2 - x1
            val dy = y2 - y1
            val lenSq = (dx * dx + dy * dy).coerceAtLeast(1e-6f)
            val rSq = r * r
            for (y in minY..maxY) {
                val ny = (y + 0.5f) / h
                val off = (yOffset + y) * w
                for (x in minX..maxX) {
                    val nx = (x + 0.5f) / w
                    val t = (((nx - x1) * dx + (ny - y1) * dy) / lenSq).coerceIn(0f, 1f)
                    val pxProj = x1 + t * dx
                    val pyProj = y1 + t * dy
                    val ddx = nx - pxProj
                    val ddy = ny - pyProj
                    if (ddx * ddx + ddy * ddy <= rSq) {
                        grid[off + x] = color
                    }
                }
            }
        }

        fun fillWave(baseY: Float, amp: Float, waves: Float, phase: Float, color: Byte) {
            for (x in 0 until w) {
                val nx = (x + 0.5f) / w
                val wy = baseY + sin((nx * waves * 2.0 * PI + phase)).toFloat() * amp
                val iy0 = py(wy).coerceIn(0, h)
                for (y in iy0 until h) {
                    grid[(yOffset + y) * w + x] = color
                }
            }
        }

        fun fillStar(cx: Float, cy: Float, outerR: Float, color: Byte) {
            val innerR = outerR * 0.42f
            val pts = FloatArray(20)
            for (i in 0 until 10) {
                val ang = -PI / 2.0 + i * (PI / 5.0)
                val rad = if (i % 2 == 0) outerR else innerR
                pts[i * 2] = (cx + cos(ang) * rad).toFloat()
                pts[i * 2 + 1] = (cy + sin(ang) * rad).toFloat()
            }
            for (i in 0 until 10) {
                val j = (i + 1) % 10
                fillTriangle(cx, cy, pts[i * 2], pts[i * 2 + 1], pts[j * 2], pts[j * 2 + 1], color)
            }
        }
    }
}
