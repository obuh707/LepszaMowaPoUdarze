package pl.treningwymowy.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Zapisuje nagrania jako pliki WAV w folderze Muzyka/TreningWymowy/<sesja>/
 * (widoczne w menedżerze plików i po podłączeniu telefonu do komputera).
 */
object RecordingStore {

    const val ROOT = "MowaPoUdarze"

    fun wav(pcm: ByteArray, rate: Int = VoiceRecorder.RATE): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + pcm.size); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1)
            putInt(rate); putInt(rate * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(pcm.size)
        }.array()
        return header + pcm
    }

    fun relativePath(folder: String) = "${Environment.DIRECTORY_MUSIC}/$ROOT/$folder"

    fun safeName(text: String) = text.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")

    fun save(context: Context, folder: String, name: String, pcm: ByteArray): Uri? = try {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "${safeName(name)}.wav")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav")
            put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath(folder))
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { it.write(wav(pcm)) }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    } catch (e: Exception) {
        null
    }

    fun delete(context: Context, uri: Uri) {
        try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
    }
}
