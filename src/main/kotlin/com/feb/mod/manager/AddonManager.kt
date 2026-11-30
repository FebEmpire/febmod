package com.feb.mod.manager

import com.feb.mod.addon.AddonContext
import com.feb.mod.addon.AddonMetadata
import com.feb.mod.addon.AddonResourceGate
import com.feb.mod.addon.FebAddon
import com.google.gson.Gson
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory
import java.io.File
import java.net.URLClassLoader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object AddonManager {
    private val logger = LoggerFactory.getLogger("febmod/addons")
    private val gson = Gson()
    private val loadedAddons = mutableListOf<LoadedAddon>()
    private val usedIds = mutableSetOf<String>()
    private val stateLock = Any()
    private val loadStarted = AtomicBoolean(false)
    private val shutdownStarted = AtomicBoolean(false)

    fun loadAddons() {
        if (shutdownStarted.get() || !loadStarted.compareAndSet(false, true)) return

        val addonsDir = FabricLoader.getInstance()
            .gameDir
            .resolve("febmod/addons")
            .toFile()

        if (!addonsDir.exists()) {
            addonsDir.mkdirs()
            return
        }

        val jars = addonsDir.listFiles { file ->
            file.isFile && file.extension == "jar"
        } ?: return

        jars.forEach(::loadAddon)
    }

    fun unloadAddon(id: String): Boolean {
        val addon = synchronized(stateLock) {
            loadedAddons.firstOrNull { it.metadata.id == id }?.also {
                loadedAddons.remove(it)
                usedIds.remove(id)
            }
        } ?: return false

        addon.context.stopAcceptingResources()
        cleanupAddonWithBudget(addon, System.nanoTime() + TimeUnit.SECONDS.toNanos(2))

        logger.info("Addon unload initiated: $id")

        return true
    }

    fun unloadAll() {
        val addons = synchronized(stateLock) {
            loadedAddons.asReversed().toList().also { loaded ->
                loadedAddons.clear()
                loaded.forEach { usedIds.remove(it.metadata.id) }
            }
        }
        addons.forEach { it.context.stopAcceptingResources() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        addons.forEach { cleanupAddonWithBudget(it, deadline) }
    }

    fun shutdown() {
        if (!shutdownStarted.compareAndSet(false, true)) return

        AddonResourceGate.beginShutdown()

        val addons = synchronized(stateLock) {
            loadedAddons.asReversed().toList().also {
                loadedAddons.clear()
                usedIds.clear()
            }
        }
        addons.forEach { it.context.stopAcceptingResources() }

        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        addons.forEach { cleanupAddonWithBudget(it, deadline) }
    }

    fun getAddons(): List<FebAddon> =
        snapshotAddons().map { it.instance }

    fun getAddonEntries(): List<Pair<AddonMetadata, FebAddon>> =
        snapshotAddons().map { it.metadata to it.instance }

    fun getMetadata(id: String): AddonMetadata? =
        snapshotAddons()
            .firstOrNull { it.metadata.id == id }
            ?.metadata

    fun getAddon(id: String): FebAddon? =
        snapshotAddons()
            .firstOrNull { it.metadata.id == id }
            ?.instance

    private fun loadAddon(jar: File) {
        if (shutdownStarted.get()) return

        var reservedId: String? = null
        val classLoader = URLClassLoader(
            arrayOf(jar.toURI().toURL()),
            Thread.currentThread().contextClassLoader
        )

        try {
            val metadata = classLoader.getResourceAsStream("febmod.addon.json")
                ?.use { stream ->
                    gson.fromJson(stream.reader(), AddonMetadata::class.java)
                }

            if (metadata == null) {
                logger.warn("${jar.name} has no febmod.addon.json, we are NOT loading this")
                classLoader.close()
                return
            }

            if (!metadata.id.matches(Regex("[a-zA-Z0-9_-]+"))) {
                logger.warn("${jar.name} has an invalid 'id' (${metadata.id}), we are NOT loading this")
                classLoader.close()
                return
            }

            if (!usedIds.add(metadata.id)) {
                logger.warn("${jar.name} uses id '${metadata.id}' which is already taken by another addon, we are NOT loading this")
                classLoader.close()
                return
            }
            reservedId = metadata.id

            val clazz = classLoader.loadClass(metadata.entrypoint)
            val instance = clazz.getDeclaredConstructor().newInstance()

            if (instance !is FebAddon) {
                logger.warn("${jar.name} entrypoint does not implement FebAddon, we are NOT loading this")
                usedIds.remove(metadata.id)
                classLoader.close()
                return
            }

            val context = AddonContext(metadata.id)

            runCatching {
                instance.initialize(context)
            }.onFailure {
                usedIds.remove(metadata.id)

                runCatching {
                    context.cleanup()
                }.onFailure { cleanupError ->
                    logger.error("Failed to clean up failed addon: ${metadata.id}", cleanupError)
                }

                classLoader.close()
                throw it
            }

            val addon = LoadedAddon(
                metadata = metadata,
                instance = instance,
                context = context,
                classLoader = classLoader
            )
            val accepted = synchronized(stateLock) {
                if (shutdownStarted.get()) {
                    false
                } else {
                    loadedAddons.add(addon)
                    true
                }
            }

            if (!accepted) {
                reservedId = null
                context.stopAcceptingResources()
                context.cleanup()
                classLoader.close()
                return
            }

            logger.info(
                "Loaded addon: ${metadata.name} v${metadata.version} (id=${metadata.id})"
            )
            reservedId = null
        } catch (e: Exception) {
            logger.error("Failed to load addon from ${jar.name}", e)

            if (synchronized(stateLock) { loadedAddons.none { it.classLoader == classLoader } }) {
                reservedId?.let { id ->
                    synchronized(stateLock) { usedIds.remove(id) }
                }
                runCatching {
                    classLoader.close()
                }
            }
        }
    }

    private data class LoadedAddon(
        val metadata: AddonMetadata,
        val instance: FebAddon,
        val context: AddonContext,
        val classLoader: URLClassLoader
    )

    private fun snapshotAddons(): List<LoadedAddon> =
        synchronized(stateLock) { loadedAddons.toList() }

    private fun cleanupAddon(addon: LoadedAddon) {
        try {
            addon.context.cleanup()
        } catch (t: Throwable) {
            logger.error("Failed to clean up addon: ${addon.metadata.id}", t)
        }

        try {
            addon.classLoader.close()
        } catch (t: Throwable) {
            logger.error("Failed to close classloader for addon: ${addon.metadata.id}", t)
        }
    }

    private fun cleanupAddonWithBudget(addon: LoadedAddon, deadline: Long) {
        val finished = CountDownLatch(1)
        val thread = Thread({
            try {
                addon.instance.unload()
            } catch (t: Throwable) {
                logger.error("Failed to unload addon: ${addon.metadata.id}", t)
            } finally {
                cleanupAddon(addon)
                finished.countDown()
            }
        }, "FebMod-Addon-Unload-${addon.metadata.id}").apply {
            isDaemon = true
        }

        try {
            thread.start()
        } catch (t: Throwable) {
            logger.error("Could not start cleanup thread for addon: ${addon.metadata.id}", t)
            cleanupAddon(addon)
            return
        }

        val remaining = deadline - System.nanoTime()
        if (remaining > 0) {
            try {
                if (!finished.await(remaining, TimeUnit.NANOSECONDS)) {
                    logger.warn(
                        "Addon '${addon.metadata.id}' is still cleaning up after the shutdown budget; " +
                            "its daemon cleanup thread will continue without blocking Minecraft"
                    )
                    thread.interrupt()
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                logger.warn("Interrupted while waiting for addon '${addon.metadata.id}' cleanup", e)
                thread.interrupt()
            }
        } else {
            logger.warn(
                "Addon '${addon.metadata.id}' cleanup started after the shutdown budget; " +
                    "its daemon cleanup thread will continue without blocking Minecraft"
            )
        }
    }
}