package dev.ryuya.galaxycharge

import java.io.File
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.UUID

internal class PendingExport(val id: String, val checksum: ByteArray)

/** 保存先を開く前に、選択開始時に確定したファイルを復元できることを確認する。 */
internal class ExportFiles(private val directory: File) {
    private fun file(id: String): File {
        require(UUID.fromString(id).toString() == id)
        return File(directory, "$id.json")
    }

    fun prepare(write: (OutputStream) -> Unit): PendingExport {
        check(directory.isDirectory || directory.mkdirs())
        val id = UUID.randomUUID().toString()
        val source = file(id)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            DigestOutputStream(source.outputStream(), digest).use(write)
            check(source.length() > 0)
            return PendingExport(id, digest.digest())
        } catch (error: Exception) {
            source.delete()
            throw error
        }
    }

    fun discard(pending: PendingExport) {
        file(pending.id).delete()
    }

    fun transfer(pending: PendingExport, openDestination: () -> OutputStream) {
        val source = file(pending.id)
        try {
            source.inputStream().use { input ->
                check(input.channel.size() > 0)
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
                check(digest.digest().contentEquals(pending.checksum))
                input.channel.position(0)
                openDestination().use { output -> input.copyTo(output) }
            }
        } finally {
            source.delete()
        }
    }
}
