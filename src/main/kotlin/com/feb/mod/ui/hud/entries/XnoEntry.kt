package com.feb.mod.ui.hud.entries

import com.feb.mod.api.provider.crypto.XNO
import com.feb.mod.ui.hud.HudEntry
import java.util.Locale

object XnoEntry : HudEntry {
    override val id = "xno"
    override val displayName = "XNO Price"

    override fun getText(): String {
        val price = XNO.get()

        if (price <= 0.0) {
            return "XNO: Loading"
        }

        return String.format(Locale.US, "XNO: $%.4f", price)
    }
}