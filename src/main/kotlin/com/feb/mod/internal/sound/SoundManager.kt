
package com.feb.mod.internal.sound

import org.slf4j.LoggerFactory
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent

internal object SoundManager {

    private val logger = LoggerFactory.getLogger("febmod/config/sounds")

    private data class SoundKey(
        val owner: String,
        val name: String
    )

    private val sounds = ConcurrentHashMap<SoundKey, File>()

    private val activeClips =
        ConcurrentHashMap<SoundKey, MutableSet<Clip>>()

    private val pendingPlayback = ConcurrentHashMap<SoundKey, MutableSet<Thread>>()
    private val lifecycleLock = Any()

    @Volatile
    private var shuttingDown = false

    fun register(
        owner: String,
        name: String,
        file: File
    ): Boolean {
        require(owner.isNotBlank())
        require(name.isNotBlank())

        if (!file.isFile || !file.canRead()) {
            logger.warn("Cannot register sound '$name': file is unavailable")
            return false
        }

        val key = SoundKey(owner, name)
        return synchronized(lifecycleLock) {
            if (shuttingDown) false else sounds.putIfAbsent(key, file) == null
        }
    }

    fun unregister(
        owner: String,
        name: String
    ): Boolean {
        val key = SoundKey(owner, name)
        val removed = synchronized(lifecycleLock) {
            sounds.remove(key) != null
        }

        pendingPlayback.remove(key)?.forEach(Thread::interrupt)
        stop(owner, name)

        return removed
    }

    fun play(
        owner: String,
        name: String
    ): Boolean {
        val key = SoundKey(owner, name)
        synchronized(lifecycleLock) {
            if (shuttingDown) return false
            val file = sounds[key] ?: return false
            val thread = Thread({
                var clip: Clip? = null

                try {
                    val audio = AudioSystem.getAudioInputStream(file)
                    try {
                        clip = AudioSystem.getClip()
                        clip.open(audio)
                    } finally {
                        audio.close()
                    }

                    val currentClip = clip
                    val accepted = synchronized(lifecycleLock) {
                        if (shuttingDown || sounds[key] != file) {
                            false
                        } else {
                            activeClips
                                .computeIfAbsent(key) {
                                    ConcurrentHashMap.newKeySet()
                                }
                                .add(currentClip)
                            true
                        }
                    }
                    if (!accepted) {
                        closeClip(currentClip)
                        return@Thread
                    }

                    val cleaned = AtomicBoolean(false)
                    fun cleanup() {
                        if (!cleaned.compareAndSet(false, true)) return

                        activeClips[key]?.let { clips ->
                            clips.remove(currentClip)
                            if (clips.isEmpty()) activeClips.remove(key, clips)
                        }
                        closeClip(currentClip)
                    }

                    currentClip.addLineListener { event ->
                        if (event.type == LineEvent.Type.STOP) cleanup()
                    }
                    currentClip.start()
                } catch (e: Exception) {
                    logger.error("Failed to play sound '$name' for owner '$owner'", e)
                    clip?.let {
                        activeClips[key]?.remove(it)
                        closeClip(it)
                    }
                } finally {
                    pendingPlayback[key]?.let { threads ->
                        threads.remove(Thread.currentThread())
                        if (threads.isEmpty()) pendingPlayback.remove(key, threads)
                    }
                }
            }, "FebMod-Sound-$name").apply {
                isDaemon = true
            }
            pendingPlayback.computeIfAbsent(key) {
                ConcurrentHashMap.newKeySet()
            }.add(thread)
            thread.start()
        }

        return true
    }

    fun stop(
        owner: String,
        name: String
    ): Boolean {
        val key = SoundKey(owner, name)
        val (stoppedPending, clips) = synchronized(lifecycleLock) {
            val threads = pendingPlayback.remove(key)?.toList().orEmpty()
            threads.forEach(Thread::interrupt)
            threads.isNotEmpty() to activeClips.remove(key)?.toList().orEmpty()
        }

        clips.forEach(::closeClip)
        return stoppedPending || clips.isNotEmpty()
    }

    fun stopAll(owner: String) {
        val clips = synchronized(lifecycleLock) {
            pendingPlayback.entries
                .filter { it.key.owner == owner }
                .forEach { (key, threads) ->
                    threads.toList().forEach(Thread::interrupt)
                    pendingPlayback.remove(key, threads)
                }

            activeClips.keys
                .filter { it.owner == owner }
                .flatMap { key -> activeClips.remove(key)?.toList().orEmpty() }
            }

        clips.forEach(::closeClip)
    }

    fun clear(owner: String) {
        synchronized(lifecycleLock) {
            sounds.keys
                .filter { it.owner == owner }
                .forEach(sounds::remove)
        }
        stopAll(owner)
    }

    fun shutdown() {
        val threads: List<Thread>
        val clips: List<Clip>

        synchronized(lifecycleLock) {
            if (shuttingDown) return
            shuttingDown = true
            threads = pendingPlayback.values.flatMap { it.toList() }
            clips = activeClips.values.flatMap { it.toList() }
            pendingPlayback.clear()
            activeClips.clear()
            sounds.clear()
        }

        threads.forEach(Thread::interrupt)
        if (clips.isNotEmpty()) {
            Thread({
                clips.forEach(::closeClip)
            }, "FebMod-Sound-Shutdown").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun closeClip(clip: Clip) {
        try {
            clip.stop()
            clip.close()
        } catch (e: Exception) {
            logger.warn("Failed to close an active sound clip", e)
        }
    }
}
