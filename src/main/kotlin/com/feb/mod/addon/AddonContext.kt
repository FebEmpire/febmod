package com.feb.mod.addon

import com.feb.mod.api.chat.ChatApi
import com.feb.mod.api.command.CommandApi
import com.feb.mod.api.event.Event
import com.feb.mod.api.event.EventBus
import com.feb.mod.api.input.KeybindApi
import com.feb.mod.api.gui.GuiApi
import com.feb.mod.api.sound.SoundPlayerApi
import com.feb.mod.api.ui.HudAPI
import com.feb.mod.manager.AddonConfigManager
import org.slf4j.LoggerFactory
import java.util.concurrent.Future
import java.util.concurrent.ExecutorService
import java.util.concurrent.atomic.AtomicBoolean
import java.util.Timer

class AddonContext(val id: String) {

    private val resources = ManagedResources(id)
    private val cleanedUp = AtomicBoolean(false)
    val events = AddonEvents(id)
    val chat = ChatApi(id)
    val commands = CommandApi(id)
    val gui = GuiApi(id)
    val hud = HudAPI(id)
    val sound = SoundPlayerApi(id)

    init {
        AddonResourceGate.activate(id)
    }

    fun onUnload(cleanup: () -> Unit) {
        AddonResourceGate.requireActive(id)
        resources.add(cleanup)
    }

    fun <T : Future<*>> manage(task: T): T {
        onUnload { task.cancel(true) }
        return task
    }

    fun <T : Thread> manage(thread: T): T {
        onUnload { thread.interrupt() }
        return thread
    }

    fun <T : ExecutorService> manage(executor: T): T {
        onUnload { executor.shutdownNow() }
        return executor
    }

    fun <T : Timer> manage(timer: T): T {
        onUnload { timer.cancel() }
        return timer
    }

    fun <T : AutoCloseable> manage(resource: T): T {
        onUnload { resource.close() }
        return resource
    }

    fun <T : Any> config(
        default: T,
        clazz: Class<T>
    ): AddonConfig<T> =
        AddonConfig(id, default, clazz)

    inline fun <reified T : Any> config(
        default: T
    ): AddonConfig<T> =
        config(default, T::class.java)

    fun cleanup() {
        stopAcceptingResources()
        if (!cleanedUp.compareAndSet(false, true)) return

        cleanupStep("commands") { CommandApi.clear(id) }
        cleanupStep("event listeners") { EventBus.unregister(id) }
        cleanupStep("keybinds") { KeybindApi.clear(id) }
        cleanupStep("HUD registrations") { hud.cleanup() }
        cleanupStep("sounds") { sound.clear() }
        resources.cleanup()
    }

    internal fun stopAcceptingResources() {
        AddonResourceGate.deactivate(id)
    }

    private fun cleanupStep(name: String, cleanup: () -> Unit) {
        try {
            cleanup()
        } catch (t: Throwable) {
            logger.error("Failed to clean up addon '$id' $name", t)
        }
    }

    private class ManagedResources(private val owner: String) {
        private val callbacks = ArrayDeque<() -> Unit>()
        private val lock = Any()
        private var closed = false

        fun add(cleanup: () -> Unit) {
            synchronized(lock) {
                check(!closed) { "Addon '$owner' resources have already been cleaned up" }
                callbacks.addLast(cleanup)
            }
        }

        fun cleanup() {
            val pending = synchronized(lock) {
                if (closed) return
                closed = true
                buildList {
                    while (callbacks.isNotEmpty()) {
                        add(callbacks.removeLast())
                    }
                }
            }

            pending.forEach { cleanup ->
                try {
                    cleanup()
                } catch (t: Throwable) {
                    logger.error("Failed to run a cleanup callback for addon '$owner'", t)
                }
            }
        }
    }

    companion object {
        private val logger = LoggerFactory.getLogger("febmod/addons")
    }
}

class AddonEvents(
    @PublishedApi internal val owner: String
) {

    fun register(listener: Any) =
        EventBus.register(owner, listener)

    inline fun <reified T : Event> on(
        priority: Event.Priority = Event.Priority.MEDIUM,
        receiveCancelled: Boolean = false,
        once: Boolean = false,
        noinline handler: (T) -> Unit
    ): EventBus.Subscription =
        EventBus.register(
            owner,
            priority,
            receiveCancelled,
            once,
            handler
        )
}

class AddonConfig<T : Any>(
    private val addonId: String,
    private val default: T,
    private val clazz: Class<T>
) {

    var current: T =
        AddonConfigManager.load(addonId, default, clazz)
        private set

    fun save() =
        AddonConfigManager.save(addonId, current)

    fun update(block: (T) -> Unit) {
        block(current)
        save()
    }

    fun reload() {
        current =
            AddonConfigManager.load(addonId, default, clazz)
    }
}
