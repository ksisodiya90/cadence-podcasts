package app.podiumpodcasts.podium.background

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal data class PlaybackCheckpoint(val ids: List<String>, val positionMs: Long) {
    fun <T : Any> resolve(available: Map<String, T>): Pair<List<T>, Long> =
        ids.mapNotNull { available[it] } to
            if (ids.isNotEmpty() && ids.first() in available.keys) positionMs else 0L
}

internal class PlaybackCheckpointStore(private val file: File) {
    fun save(value: PlaybackCheckpoint?) {
        if (value == null || value.ids.isEmpty()) {
            Files.deleteIfExists(file.toPath())
            return
        }
        val temp = File.createTempFile("queue", ".tmp", file.parentFile)
        try {
            temp.outputStream().buffered().let { java.io.DataOutputStream(it) }.use { out ->
                out.writeLong(value.positionMs.coerceAtLeast(0))
                out.writeInt(value.ids.size)
                value.ids.forEach(out::writeUTF)
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    fun read(): PlaybackCheckpoint? {
        if (!file.exists()) return null
        return file.inputStream().buffered().let { java.io.DataInputStream(it) }.use { input ->
            val position = input.readLong()
            val size = input.readInt()
            require(position >= 0 && size > 0 && size <= file.length() / 2)
            PlaybackCheckpoint(List(size) { input.readUTF() }, position)
        }
    }
}
