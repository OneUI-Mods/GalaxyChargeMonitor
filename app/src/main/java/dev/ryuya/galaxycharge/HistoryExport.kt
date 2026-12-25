package dev.ryuya.galaxycharge

import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.JsonWriter
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import java.io.File
import java.io.OutputStream
import java.util.concurrent.Executors

/** 押下時点の履歴と設定表を固定し、全件分の文字列やJSON配列をメモリに作らない。 */
internal class HistoryExport(
    samples: List<HistorySample>,
    private val catalog: Catalog,
) {
    val history = samples.toList()
    val latest: HistorySample get() = history.last()

    fun write(output: OutputStream) {
        require(history.isNotEmpty())
        JsonWriter(output.bufferedWriter()).use { writer ->
            writer.beginObject()
            writer.name("schema").value(1L)
            writer.name("model").value(Build.MODEL)
            writer.name("firmware").value(Build.FINGERPRINT)
            writer.name("powerMeaning").value("Net battery-side power, not USB input power")
            writer.name("latest").sample(latest)
            writer.name("history").beginArray()
            history.forEach { writer.sample(it) }
            writer.endArray()
            writer.name("settingsCaptured").value(catalog.captured)
            writer.name("settings").beginArray()
            for (row in catalog.rows) {
                writer.beginObject()
                writer.name("key").value(row.key)
                writer.name("bytesHex").value(row.hex)
                writer.endObject()
            }
            writer.endArray()
            writer.endObject()
        }
    }

    private fun JsonWriter.sample(sample: HistorySample) {
        val snapshot = sample.snapshot
        val assessment = sample.assessment
        beginObject()
        name("time").value(snapshot.time)
        name("root").value(snapshot.root)
        name("startsSegment").value(sample.startsSegment)
        name("fields").beginObject()
        snapshot.fields.forEach { (key, value) -> name(key).value(value) }
        endObject()
        name("batteryNetWatts")
        if (sample.watts != null) value(sample.watts) else nullValue()
        name("assessment").beginObject()
        name("reason").value(assessment.reason.name)
        name("votesAvailable").value(assessment.votesAvailable)
        name("controls").beginArray()
        for (control in assessment.controls) {
            beginObject()
            name("kind").value(control.kind.name)
            name("group").value(control.vote.group)
            name("name").value(control.vote.name)
            name("value").value(control.vote.value)
            name("selected").value(control.selected)
            endObject()
        }
        endArray()
        assessment.step?.let { step ->
            name("step").beginObject()
            name("index").value(step.index.toLong())
            name("count").value(step.count.toLong())
            name("currentMa").value(step.currentMa)
            name("maximumMa").value(step.maximumMa)
            name("matchesCurrentLimit").value(step.matchesCurrentLimit)
            name("valueMatches").value(step.valueMatches)
            name("sourceSupported").value(step.sourceSupported)
            name("voteConsistent").value(step.voteConsistent)
            name("inferredFromCable").value(step.inferredFromCable)
            endObject()
        }
        endObject()
        endObject()
    }
}

/** 画面の再作成をまたいで準備と転送を続け、保存先の選択中だけ復元情報を保存する。 */
internal class ExportSession(application: Application) : AndroidViewModel(application) {
    enum class State { IDLE, WORKING, READY, PICKING, SUCCEEDED, FAILED }

    val state = MutableLiveData(State.IDLE)
    private val executor = Executors.newSingleThreadExecutor()
    private val files by lazy { ExportFiles(File(application.cacheDir, "pending-history")) }
    @Volatile private var pending: PendingExport? = null

    fun prepare(data: HistoryExport) {
        if (state.value != State.IDLE) return
        state.value = State.WORKING
        executor.execute {
            runCatching { files.prepare(data::write) }
                .onSuccess {
                    pending = it
                    state.postValue(State.READY)
                }
                .onFailure { state.postValue(State.FAILED) }
        }
    }

    fun save(out: Bundle) {
        if (state.value != State.PICKING) return
        val file = pending ?: return
        out.putString("exportId", file.id)
        out.putByteArray("exportChecksum", file.checksum)
    }

    fun restore(saved: Bundle?) {
        if (state.value != State.IDLE) return
        val id = saved?.getString("exportId") ?: return
        val checksum = saved.getByteArray("exportChecksum") ?: return
        pending = PendingExport(id, checksum)
        state.value = State.PICKING
    }

    fun complete(uri: Uri?, launchFailed: Boolean = false) {
        val file = pending
        pending = null
        state.value = State.WORKING
        executor.execute {
            val result = runCatching {
                if (uri == null) {
                    if (file != null) files.discard(file)
                    if (launchFailed) State.FAILED else State.IDLE
                } else {
                    files.transfer(checkNotNull(file)) {
                        checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                    }
                    State.SUCCEEDED
                }
            }
            state.postValue(result.getOrDefault(State.FAILED))
        }
    }

    override fun onCleared() {
        executor.execute { pending?.let { files.discard(it) } }
        executor.shutdown()
    }
}
