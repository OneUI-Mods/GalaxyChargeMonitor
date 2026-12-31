package dev.ryuya.galaxycharge

internal enum class ReadFailure { ROOT, BASIC, BOTH, POWER_SOURCE }

internal data class BatteryRead(val snapshot: Snapshot, val failure: ReadFailure? = null) {
    val rootFailed get() = failure == ReadFailure.ROOT || failure == ReadFailure.BOTH
    val hasNewReading get() = failure != ReadFailure.BASIC && failure != ReadFailure.BOTH
}

/** Rootの失敗と、基本情報を補う通常APIの失敗を分ける。代替取得も同じワーカー内で保護する。 */
internal fun readBattery(
    previous: Snapshot,
    rootRead: (() -> Snapshot)?,
    basicRead: () -> Snapshot,
    supplement: (Snapshot) -> Snapshot,
): BatteryRead {
    val root = rootRead?.let { runCatching(it).getOrNull() }
    if (root != null && ReadCommands.fields.any { root.text(it) != null }) {
        return try {
            BatteryRead(supplement(root))
        } catch (_: Exception) {
            BatteryRead(root, ReadFailure.POWER_SOURCE)
        }
    }
    // sysfs が空でも Root の許可があれば設定表は独立して取得できる。
    val rootFailed = rootRead != null && root == null
    return try {
        BatteryRead(basicRead(), if (rootFailed) ReadFailure.ROOT else null)
    } catch (_: Exception) {
        BatteryRead(previous, if (rootFailed) ReadFailure.BOTH else ReadFailure.BASIC)
    }
}

internal enum class CatalogState {
    UNREQUESTED, LOADING, READY, FAILED;

    fun cancelled() = if (this == LOADING) UNREQUESTED else this
}

/** 取得時の判定と描画値を固定し、後から読み込んだ設定で履歴を再解釈しない。 */
internal class HistorySample(
    val snapshot: Snapshot,
    val assessment: ChargeAssessment,
    val startsSegment: Boolean,
) {
    val watts = snapshot.batteryWatts()
    val batteryTemperature = snapshot.temperature("temp")
    val lrpTemperature = snapshot.temperature("lrp")
}

internal class SampleHistory {
    private val entries = ArrayDeque<HistorySample>()
    val samples: List<HistorySample> get() = entries
    private var interrupted = true

    fun interrupt() {
        interrupted = true
    }

    fun record(read: BatteryRead, assessment: ChargeAssessment?): HistorySample? {
        if (read.failure != null) interrupt()
        if (!read.hasNewReading || assessment == null) return null
        val snapshot = read.snapshot
        val previous = entries.lastOrNull()?.snapshot
        val startsSegment = interrupted || previous == null ||
            snapshot.time - previous.time !in 0L..90_000L || snapshot.error != null
        val sample = HistorySample(snapshot, assessment, startsSegment)
        entries.addLast(sample)
        if (entries.size > 360) entries.removeFirst()
        interrupted = read.failure != null || snapshot.error != null
        return sample
    }
}
