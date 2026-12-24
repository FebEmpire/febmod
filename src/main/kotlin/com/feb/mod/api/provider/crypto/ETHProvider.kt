package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.Provider

object ETHProvider : Provider {
    override val id = "eth"

    override fun initialize() {
    }

    fun get(): Double = CryptoPrices.get("ethereum")
}