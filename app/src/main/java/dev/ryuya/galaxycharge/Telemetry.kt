package dev.ryuya.galaxycharge

internal fun batteryLevelPercent(level: Int, scale: Int): Int? =
    if (scale > 0 && level in 0..scale) ((level * 100L + scale / 2) / scale).toInt() else null

internal data class Vote(val group: String, val name: String, val value: Long, val winner: Boolean)

internal data class VoteResult(val group: String, val name: String, val value: Long)

internal data class VoteReport(val votes: List<Vote>, val results: List<VoteResult>)

internal data class Snapshot(
    val time: Long,
    val fields: Map<String, String>,
    val root: Boolean,
    val error: String? = null,
) {
    private val report by lazy {
        // 充電終了後も残る投票行は参照用に残し、現在の採用項目としては扱わない。
        VoteParser.report(fields["voter_status"].orEmpty(), root && status == "Charging")
    }

    fun number(name: String): Double? =
        fields[name]?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }

    fun temperature(name: String): Double? {
        fun read(key: String) = number(key)?.div(10)?.takeIf { it in -50.0..150.0 }
        return if (name == "temp") read(name) ?: read("batt_temp") ?: read("android_temp") else read(name)
    }

    fun text(name: String): String? =
        fields[name]?.takeIf { it.isNotBlank() && it != "UNAVAILABLE" }

    val status: String? get() = text("status") ?: text("android_status")

    val capacityPercent: Double?
        get() = number("capacity")?.takeIf { it in 0.0..100.0 }
            ?: number("android_capacity")?.takeIf { it in 0.0..100.0 }

    val voltageMicrovolts: Double?
        get() = number("voltage_now")?.takeIf { it > 0 }
            ?: number("batt_voltage_now")?.takeIf { it > 0 }
            ?: number("android_voltage_now")?.takeIf { it > 0 }

    // current_now を mA で返す実装があるため、単位が明示された瞬時値を優先する。
    val explicitCurrentMicroamps: Double? get() = current("batt_current_ua_now")
    val currentMicroamps: Double?
        get() = explicitCurrentMicroamps ?: current("android_current_now") ?: current("current_now")

    private fun current(key: String) =
        text(key)?.toIntOrNull()?.takeUnless { it == Int.MIN_VALUE }?.toDouble()

    /** 補完した項目の取得元を区別し、情報画面と履歴に元の sysfs 値を残す。 */
    fun withAndroidFields(values: Map<String, String>): Snapshot {
        val combined = fields.toMutableMap()
        values["android_plugged"]?.let { combined["android_plugged"] = it }
        fun supplement(key: String) {
            values[key]?.let { combined["android_$key"] = it }
        }
        if (status == null) supplement("status")
        if (capacityPercent == null) supplement("capacity")
        if (temperature("temp") == null) supplement("temp")
        if (voltageMicrovolts == null) supplement("voltage_now")
        if (explicitCurrentMicroamps == null) supplement("current_now")
        return copy(fields = combined)
    }

    fun batteryWatts(): Double? {
        val voltage = voltageMicrovolts ?: return null
        return currentMicroamps?.let { voltage * it / 1e12 }?.takeIf { it.isFinite() }
    }

    fun votes(): List<Vote> = report.votes

    fun voteResults(): List<VoteResult> = report.results

    fun selectedVote(group: String): Vote? = votes().firstOrNull { it.group == group && it.winner }
}

internal object VoteParser {
    private val winning = Regex("""^([A-Z][A-Z0-9_]*):\s+voter=(\S+)\s+type=\S+\s+v=(-?\d+)$""")
    private val active = Regex("""^([A-Z][A-Z0-9_]*):\s+([^\s:][^:]*):\s+en=1\s+v=(-?\d+)(?:\s+p=.*)?$""")

    fun results(raw: String): List<VoteResult> = report(raw).results

    fun parse(raw: String): List<Vote> = report(raw).votes

    /** 報告行と要求行の順序に依存せず、同じグループに複数の結果があれば採用を断定しない。 */
    fun report(raw: String, charging: Boolean = true): VoteReport {
        val results = mutableListOf<VoteResult>()
        val enabled = mutableListOf<Vote>()
        val byGroup = mutableMapOf<String, VoteResult?>()
        for (line in raw.lineSequence()) {
            val text = line.trim()
            val result = winning.matchEntire(text)
            if (result != null) {
                val (group, name, number) = result.destructured
                val entry = VoteResult(group, name, number.toLongOrNull() ?: continue)
                results.add(entry)
                byGroup[group] = if (group in byGroup) null else entry
            } else {
                val (group, name, number) = active.matchEntire(text)?.destructured ?: continue
                enabled.add(Vote(group, name, number.toLongOrNull() ?: continue, false))
            }
        }
        val votes = enabled.map { vote ->
            val result = byGroup[vote.group]
            if (charging && vote.value >= 0 && result != null &&
                result.name == vote.name && result.value == vote.value
            )
                vote.copy(winner = true)
            else vote
        }
        return VoteReport(votes, results)
    }
}

internal object Frames {
    private val validKey = Regex("[a-zA-Z0-9_,.-]{1,160}")

    fun requireKey(key: String) = require(validKey.matches(key)) { "Invalid field" }

    fun parse(raw: String, header: String): Map<String, String> {
        require(raw.length <= 2_000_000) { "Response too large" }
        val lines = raw.lineSequence().toList()
        val start = lines.indexOf(header)
        require(start >= 0 && lines.getOrNull(start + 1)?.trim() == "0") {
            "Root access unavailable"
        }
        val end = lines.indexOfLast { it == "GCM_END" }
        require(end > start + 1) { "Incomplete response" }
        val out = linkedMapOf<String, String>()
        var key: String? = null
        val value = StringBuilder()
        fun commit() {
            key?.let {
                require(!out.containsKey(it))
                out[it] = value.toString().trim()
            }
            value.clear()
        }
        for (line in lines.subList(start + 2, end)) {
            if (line.startsWith("@gcm:")) {
                commit()
                key = line.removePrefix("@gcm:")
                requireKey(key)
                require(out.size < 1024)
            } else if (key != null) value.append(line).append('\n')
        }
        commit()
        return out
    }

    fun snapshot(raw: String): Snapshot {
        val values = parse(raw, "GCM_SNAPSHOT/1")
        require(values.keys.all { it == "clock" || it in ReadCommands.fields })
        return Snapshot(
            values["clock"]?.toLongOrNull()?.times(1000) ?: System.currentTimeMillis(),
            values,
            true,
        )
    }
}

internal data class Property(val key: String, val bytes: ByteArray) {
    val presence
        get() = bytes.isEmpty()

    private val textValues by lazy {
        val textual = key.substringAfter(',') in textKeys || key.endsWith("_name")
        if (!textual || presence || bytes.last() != 0.toByte() ||
            bytes.none { it.toInt() in 32..126 } ||
            bytes.any { it != 0.toByte() && it.toInt() !in 32..126 }
        ) null
        else bytes.toString(Charsets.US_ASCII).trimEnd('\u0000').split('\u0000')
    }

    private val numericValues by lazy {
        if (presence || bytes.size % 4 != 0 || textValues != null) null
        else List(bytes.size / 4) { index ->
            var value = 0L
            for (offset in 0..3) {
                value = (value shl 8) or (bytes[index * 4 + offset].toLong() and 255L)
            }
            value
        }
    }

    private val hexadecimal by lazy {
        if (presence) return@lazy ""
        val output = CharArray(bytes.size * 3 - 1)
        var position = 0
        for (byte in bytes) {
            val value = byte.toInt() and 255
            if (position != 0) output[position++] = ' '
            output[position++] = digits[value ushr 4]
            output[position++] = digits[value and 15]
        }
        output.concatToString()
    }

    fun numbers(): List<Long>? = numericValues

    // 電池の温度区分は、充電器やLRPの制御開始・復帰温度とは独立している。
    val isBatteryZoneThreshold: Boolean
        get() = zoneThreshold.matches(key) && numbers()?.singleOrNull()?.temperatureCelsius() != null

    fun temperaturesCelsius(): List<Double>? = numbers()?.map { it.temperatureCelsius() ?: return null }

    fun strings(): List<String>? = textValues

    fun display(): String {
        if (presence) return "∅"
        strings()?.let { return it.joinToString(" · ") }
        val values = numbers() ?: return hex()
        val signed = isBatteryZoneThreshold || signedTemperature.matches(key)
        return values.joinToString(", ") { if (signed) it.toInt().toString() else it.toString() }
    }

    fun hex(): String = hexadecimal

    companion object {
        private val digits = "0123456789abcdef".toCharArray()
        private val zoneThreshold = Regex(
            "battery[0-9]*,wire(?:less)?_(?:cold_cool3|cool3_cool2|cool2_cool1|cool1_normal|normal_warm|warm_overheat)_thresh"
        )
        private val signedTemperature = Regex(
            "battery[0-9]*,(?:(?:chg_|usb_|wpc_)?temp_table_data|tx_low_(?:threshold|recovery))"
        )
        private val textKeys = setOf(
            "name", "compatible", "status", "vendor", "chip_vendor", "io-channel-names", "pinctrl-names",
        )
    }
}

internal object PropertyParser {
    const val MAX_BYTES = 16 * 1024

    fun parse(raw: String): List<Property> =
        Frames.parse(raw, "GCM_CATALOG/2")
            .map { (key, value) ->
                val footer = value.substringAfterLast('\n')
                require(footer != "@error") { "Property read failed" }
                require(footer != "@overflow") { "Property too large" }
                require(footer.startsWith("@ok:")) { "Incomplete property" }
                val size = footer.substring(4).toIntOrNull()
                require(size != null && size in 0..MAX_BYTES)
                val bytes = decodeHex(value.substringBeforeLast('\n', ""))
                require(bytes.size == size) { "Incomplete property" }
                Property(key, bytes)
            }
            .also { require(it.isNotEmpty()) { "Charging settings unavailable" } }
            .sortedBy { it.key }

    private fun digit(char: Char): Int = when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + 10
        in 'A'..'F' -> char - 'A' + 10
        else -> throw IllegalArgumentException("Invalid hex digit")
    }

    /** 1バイトにつき必ず16進数字2桁を読み、隣のバイトとの区切りも検証する。 */
    fun decodeHex(text: String): ByteArray {
        val result = ByteArray(minOf(MAX_BYTES, (text.length + 1) / 3))
        var count = 0
        var index = 0
        while (index < text.length) {
            if (text[index].isWhitespace()) {
                index++
                continue
            }
            require(count < result.size && index + 1 < text.length)
            val high = digit(text[index++])
            val low = digit(text[index++])
            require(index == text.length || text[index].isWhitespace())
            result[count++] = ((high shl 4) or low).toByte()
        }
        return if (count == result.size) result else result.copyOf(count)
    }
}

/** 温度と確認できたセルだけを符号付き32ビットの0.1℃単位で読む。生の設定値は変更しない。 */
internal fun Long.temperatureCelsius(): Double? =
    toInt().takeIf { it in -500..1500 }?.div(10.0)

internal data class LrpThresholds(
    val first: Double,
    val firstRecovery: Double,
    val second: Double,
    val secondRecovery: Double,
    val reset: Double?,
) {
    companion object {
        private val tableKey = Regex("battery[0-9]*,temp_table_LRP(?:_[a-zA-Z0-9_]+)?")

        fun from(property: Property?, screenOn: Boolean): LrpThresholds? {
            if (property == null || !tableKey.matches(property.key)) return null
            val v = property.numbers() ?: return null
            if (v.size != 12 && v.size != 15) return null
            val a = if (screenOn) 6 else 2
            val b = if (screenOn) 4 else 0
            val reset = if (v.size == 15) {
                v[if (screenOn) 9 else 8].temperatureCelsius() ?: return null
            } else null
            return LrpThresholds(
                v[a].temperatureCelsius() ?: return null,
                v[a + 1].temperatureCelsius() ?: return null,
                v[b].temperatureCelsius() ?: return null,
                v[b + 1].temperatureCelsius() ?: return null,
                reset,
            )
        }
    }
}
