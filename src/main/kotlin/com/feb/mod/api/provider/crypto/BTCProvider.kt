package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.Provider

object BTCProvider : Provider {
    override val id = "btc"

    override fun initialize() {
    }

    fun get(): Double = CryptoPrices.get("bitcoin")
}