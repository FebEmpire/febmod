package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.StoppableProvider

private val ethPoller = CryptoPricePoller(
    "eth",
    "https://api.coingecko.com/api/v3/simple/price?ids=ethereum&vs_currencies=usd"
)

object ETHProvider : StoppableProvider by ethPoller {
    fun get(): Double = ethPoller.get()
}
