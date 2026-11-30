package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.StoppableProvider

private val solPoller = CryptoPricePoller(
    "sol",
    "https://api.coingecko.com/api/v3/simple/price?ids=solana&vs_currencies=usd"
)

object SOLProvider : StoppableProvider by solPoller {
    fun get(): Double = solPoller.get()
}
