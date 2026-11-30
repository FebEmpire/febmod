package com.feb.mod.feature

enum class HypixelRank(
    val prefix: String,
    val color: Int,
    val plusColor: Int? = null
) {
    NON("[NON]", 0xAAAAAA),
    VIP("[VIP]", 0x55FF55),
    VIP_PLUS("[VIP+]", 0x55FF55, 0xFFAA00),
    MVP("[MVP]", 0x55FFFF),
    MVP_PLUS("[MVP+]", 0x55FFFF),
    MVP_PLUS_PLUS("[MVP++]", 0xFFAA00),
    YOUTUBE("[YOUTUBE]", 0xFF5555),
    EVENTS("[EVENTS]", 0xFFAA00),
    GM("[GM]", 0x00AA00),
    ADMIN("[ADMIN]", 0xAA0000),
    OWNER("[OWNER]", 0xAA0000)
}
