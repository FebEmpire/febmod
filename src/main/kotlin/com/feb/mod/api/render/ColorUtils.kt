package com.feb.mod.api.render

import java.awt.Color

object ColorUtils {

    fun fromHex(hex: String): Color {
        val value = hex.removePrefix("#")

        require(value.length == 6 || value.length == 8) {
            "HEX color must be RRGGBB or RRGGBBAA"
        }

        require(value.all { it.digitToIntOrNull(16) != null }) {
            "Invalid HEX color: $hex"
        }

        val parsed = value.toLong(16)

        return if (value.length == 6) {
            Color(parsed.toInt())
        } else {
            Color(
                ((parsed shr 24) and 0xFF).toInt(),
                ((parsed shr 16) and 0xFF).toInt(),
                ((parsed shr 8) and 0xFF).toInt(),
                (parsed and 0xFF).toInt()
            )
        }
    }

    fun toHex(color: Color, includeAlpha: Boolean = false): String {
        return if (includeAlpha) {
            "#%02X%02X%02X%02X".format(
                color.red,
                color.green,
                color.blue,
                color.alpha
            )
        } else {
            "#%02X%02X%02X".format(
                color.red,
                color.green,
                color.blue
            )
        }
    }
}
