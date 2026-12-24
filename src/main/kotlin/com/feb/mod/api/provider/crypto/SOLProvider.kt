package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.Provider

object SOLProvider : Provider {
    override val id = "sol"

    override fun initialize() {
    }

    fun get(): Double = CryptoPrices.get("solana")
}