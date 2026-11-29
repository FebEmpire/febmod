package com.feb.mod.addon

import java.util.concurrent.ConcurrentHashMap

internal object AddonResourceGate {
    private val inactiveOwners = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var shuttingDown = false

    fun activate(owner: String) {
        check(!shuttingDown) { "FebMod is shutting down; addons cannot be activated" }
        inactiveOwners.remove(owner)
    }

    fun deactivate(owner: String) {
        inactiveOwners.add(owner)
    }

    fun beginShutdown() {
        shuttingDown = true
    }

    fun requireActive(owner: String) {
        check(!shuttingDown && owner !in inactiveOwners) {
            "Addon '$owner' cannot register resources because it is inactive"
        }
    }
}
