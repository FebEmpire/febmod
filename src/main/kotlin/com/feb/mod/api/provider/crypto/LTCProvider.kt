package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.StoppableProvider

private val ltcPoller = CryptoPricePoller(
    "ltc",
    "https://api.coingecko.com/api/v3/simple/price?ids=litecoin&vs_currencies=usd"
)

object LTCProvider : StoppableProvider by ltcPoller {
    fun get(): Double = ltcPoller.get()
}
