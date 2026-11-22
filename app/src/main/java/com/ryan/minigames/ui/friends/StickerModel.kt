package com.ryan.minigames.ui.friends

data class GameSticker(
    val id: String,
    val title: String = "",
    val subtitle: String = "",
    val emoji: String = "",
    val bgColorHex: String = "#B9E4E8",
    val imageBase64: String? = null,
    val rawPayload: String = ""
) {
    val isImage: Boolean get() = !imageBase64.isNullOrEmpty()
}

object StickerHelper {

    val PRESET_STICKERS = listOf(
        GameSticker("ggwp", "GG WP!", "WELL PLAYED", "🏆", "#B9E4E8", rawPayload = "[STICKER:ggwp]"),
        GameSticker("mabar", "AYO MABAR!", "LET'S PLAY", "🎮", "#B9E4E8", rawPayload = "[STICKER:mabar]"),
        GameSticker("on_fire", "ON FIRE!", "UNSTOPPABLE", "🔥", "#B9E4E8", rawPayload = "[STICKER:on_fire]"),
        GameSticker("nice_try", "NICE TRY!", "GOOD EFFORT", "👏", "#B9E4E8", rawPayload = "[STICKER:nice_try]"),
        GameSticker("mikir", "MIKIR KERAS", "THINKING...", "🧠", "#B9E4E8", rawPayload = "[STICKER:mikir]"),
        GameSticker("mental", "KENA MENTAL", "EMOTIONAL DAMAGE", "💀", "#B9E4E8", rawPayload = "[STICKER:mental]"),
        GameSticker("gas", "GAS POLL!", "SPEED UP", "⚡", "#B9E4E8", rawPayload = "[STICKER:gas]"),
        GameSticker("menang", "MENANG TELAK", "EASY VICTORY", "👑", "#B9E4E8", rawPayload = "[STICKER:menang]"),
        GameSticker("ez", "EZ PEAZY", "TOO EASY", "😎", "#B9E4E8", rawPayload = "[STICKER:ez]"),
        GameSticker("rematch", "REMATCH!", "ONE MORE ROUND", "⚔️", "#FFFFFF", rawPayload = "[STICKER:rematch]"),
        GameSticker("ampun", "AMPUN BANG!", "SURRENDER", "🏳️", "#FFFFFF", rawPayload = "[STICKER:ampun]"),
        GameSticker("hoki", "HOKI DOANG", "PURE LUCK", "🎲", "#B9E4E8", rawPayload = "[STICKER:hoki]")
    )

    fun findPreset(id: String): GameSticker? {
        return PRESET_STICKERS.find { it.id.equals(id, ignoreCase = true) }
    }

    fun parseSticker(text: String): GameSticker? {
        if (text.startsWith("[STICKER:")) {
            val id = text.removePrefix("[STICKER:").removeSuffix("]")
            return findPreset(id)?.copy(rawPayload = text)
        }
        if (text.startsWith("[STICKER_CUSTOM:")) {
            val content = text.removePrefix("[STICKER_CUSTOM:").removeSuffix("]")
            val parts = content.split("::")
            if (parts.size >= 4) {
                return GameSticker(
                    id = "custom",
                    title = parts[0],
                    subtitle = parts[1],
                    emoji = parts[2],
                    bgColorHex = parts[3],
                    rawPayload = text
                )
            }
        }
        if (text.startsWith("[STICKER_IMAGE:")) {
            val base64 = text.removePrefix("[STICKER_IMAGE:").removeSuffix("]")
            return GameSticker(
                id = "photo",
                title = "Stiker Foto",
                subtitle = "FOTO",
                emoji = "📸",
                bgColorHex = "#FFFFFF",
                imageBase64 = base64,
                rawPayload = text
            )
        }
        return null
    }

    fun formatImage(base64: String): String {
        return "[STICKER_IMAGE:$base64]"
    }
}
