package dev.ryuya.galaxycharge

import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExportFilesTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun freezesHistoryBeforeTheWorkerStartsAndRejectsAnEmptyRequest() {
        val history = SampleHistory()
        val read = BatteryRead(Snapshot(1, emptyMap(), false))
        val assessment = ChargeAssessment(ChargeReason.UNKNOWN)
        val first = history.record(read, assessment)
        val export = HistoryExport(history.samples, Catalog())
        history.record(BatteryRead(read.snapshot.copy(time = 2)), assessment)
        assertSame(first, export.latest)
        assertEquals(1, export.history.size)
        assertThrows(IllegalArgumentException::class.java) {
            HistoryExport(emptyList(), Catalog()).write(ByteArrayOutputStream())
        }
    }

    @Test
    fun restoresTheFrozenPayloadFromOnlyItsIdAndChecksumAndDeletesIt() {
        val directory = temporary.newFolder()
        val original = """{"history":[{"value":"測定時点"}]}""".toByteArray()
        val file = ExportFiles(directory).prepare { it.write(original) }
        val restored = PendingExport(file.id, file.checksum.copyOf())
        val output = ByteArrayOutputStream()
        ExportFiles(directory).transfer(restored) { output }
        assertArrayEquals(original, output.toByteArray())
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test
    fun missingEmptyAndCorruptFilesNeverOpenTheDestination() {
        val directory = temporary.newFolder()
        val files = ExportFiles(directory)
        for (replacement in listOf(null, "", "wrong")) {
            val pending = files.prepare { it.write("right".toByteArray()) }
            val file = directory.listFiles()!!.single()
            if (replacement == null) file.delete() else file.writeText(replacement)
            var opened = false
            assertThrows(Exception::class.java) {
                ExportFiles(directory).transfer(pending) {
                    opened = true
                    ByteArrayOutputStream()
                }
            }
            assertFalse(opened)
            assertFalse(file.exists())
        }
    }

    @Test
    fun cancellationAndExceptionsCleanUpTheTemporaryFile() {
        val directory = temporary.newFolder()
        val files = ExportFiles(directory)
        val cancelled = files.prepare { it.write(1) }
        files.discard(cancelled)
        assertTrue(directory.listFiles()!!.isEmpty())
        assertThrows(IOException::class.java) {
            files.prepare { it.write(2); throw IOException() }
        }
        assertThrows(IllegalStateException::class.java) { files.prepare {} }
        val failed = files.prepare { it.write(3) }
        assertThrows(IOException::class.java) { files.transfer(failed) { throw IOException() } }
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test
    fun invalidIdsCannotReferToOtherPrivateFiles() {
        val privateFile = temporary.newFile("other.json")
        val files = ExportFiles(temporary.newFolder())
        assertThrows(IllegalArgumentException::class.java) {
            files.transfer(PendingExport("../other", byteArrayOf())) { ByteArrayOutputStream() }
        }
        assertTrue(privateFile.exists())
    }
}
