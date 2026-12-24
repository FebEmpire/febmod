package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.Provider

object LTCProvider : Provider {
    override val id = "ltc"

    override fun initialize() {
    }

    fun get(): Double = CryptoPrices.get("litecoin")
}