package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.StoppableProvider

private val btcPoller = CryptoPricePoller(
    "btc",
    "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies=usd"
)

object BTCProvider : StoppableProvider by btcPoller {
    fun get(): Double = btcPoller.get()
}
