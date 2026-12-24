package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.Provider

object XNOProvider : Provider {
    override val id = "xno"

    override fun initialize() {
    }

    fun get(): Double = CryptoPrices.get("nano")
}