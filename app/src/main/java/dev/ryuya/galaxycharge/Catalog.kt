package dev.ryuya.galaxycharge

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

internal data class SettingDescription(
    val label: String,
    val category: String,
    val unit: String,
    val note: String,
)

/** 一覧の再表示や検索のたびにバイト列を変換しないよう、ワーカーで行を用意する。 */
internal class SettingRow(property: Property, description: SettingDescription?) {
    val key = property.key
    val englishTitle = key.substringAfter(',').replace('_', ' ')
    val japaneseTitle = description?.label ?: key
    val presence = property.presence
    val display = property.display()
    val hex = property.hex()
    val details = description?.let { if (it.note.isBlank()) it.unit else it.unit + "\n" + it.note }
    val searchText = listOfNotNull(
        key, englishTitle, japaneseTitle, display, description?.category, description?.note,
        description?.unit, if (presence) "Presence flag 存在フラグ 存在标志 존재 플래그" else null,
    ).joinToString(" ").lowercase()

    // 英語名・表示値・存在フラグはキーと元バイト列から決まる。詳細画面の値も比較する。
    fun hasSameContent(other: SettingRow): Boolean =
        key == other.key && hex == other.hex && japaneseTitle == other.japaneseTitle && details == other.details
}

internal class Catalog(
    val properties: List<Property> = emptyList(),
    val captured: Long = 0L,
    val fresh: Boolean = false,
    descriptions: Map<String, SettingDescription> = emptyMap(),
) {
    val rows = properties.map { SettingRow(it, descriptions[it.key]) }
    private val byKey = properties.associateBy { it.key }
    val hasBatteryZoneThresholds = properties.any { it.isBatteryZoneThreshold }

    fun property(key: String): Property? = byKey[key]
}

/** メタデータと端末キャッシュの入出力はすべてワーカー上で行う。 */
internal class CatalogStore(private val context: Context) {
    private val cache by lazy { AtomicFile(File(context.filesDir, "charging-properties-v2.json")) }
    private val generation = Build.FINGERPRINT + ":" + BuildConfig.VERSION_CODE

    fun load(): Catalog {
        val descriptions = descriptions(context)
        return runCatching {
            val root = synchronized(cacheLock) {
                cache.openRead().use { stream ->
                    require(stream.channel.size() in 1L..MAX_CACHE_SIZE)
                    JSONObject(stream.bufferedReader().readText())
                }
            }
            require(root.getString("generation") == generation)
            val array = root.getJSONArray("properties")
            require(array.length() in 1..1024)
            val keys = mutableSetOf<String>()
            val properties = List(array.length()) { index ->
                val entry = array.getJSONObject(index)
                val key = entry.getString("key")
                Frames.requireKey(key)
                require(keys.add(key))
                val bytes = PropertyParser.decodeHex(entry.get("hex") as String)
                require(bytes.size == entry.getInt("size"))
                Property(key, bytes)
            }
            Catalog(properties, root.getLong("captured"), false, descriptions)
        }.getOrElse { Catalog() }
    }

    fun replace(items: List<Property>): Catalog {
        require(items.size in 1..1024)
        val keys = mutableSetOf<String>()
        for (item in items) {
            Frames.requireKey(item.key)
            require(keys.add(item.key) && item.bytes.size <= PropertyParser.MAX_BYTES)
        }
        val catalog = Catalog(items, System.currentTimeMillis(), true, descriptions(context))
        try {
            persist(catalog)
        } catch (_: Exception) {
            // 保存に失敗しても正常に取得できた値は画面に返す。
        }
        return catalog
    }

    private fun persist(catalog: Catalog) {
        val entries = JSONArray()
        catalog.properties.forEach {
            entries.put(JSONObject().put("key", it.key).put("size", it.bytes.size).put("hex", it.hex()))
        }
        val data = JSONObject().put("generation", generation)
            .put("captured", catalog.captured).put("properties", entries)
            .toString().toByteArray()
        require(data.size <= MAX_CACHE_SIZE)
        synchronized(cacheLock) {
            val stream = cache.startWrite()
            try {
                stream.write(data)
                cache.finishWrite(stream)
            } catch (error: Exception) {
                cache.failWrite(stream)
                throw error
            }
        }
    }

    companion object {
        private const val MAX_CACHE_SIZE = 2_000_000L
        private val cacheLock = Any()
        private var metadata: Map<String, SettingDescription>? = null

        @Synchronized
        private fun descriptions(context: Context): Map<String, SettingDescription> {
            metadata?.let { return it }
            return runCatching {
                val array = JSONArray(
                    context.assets.open("setting-metadata.json").bufferedReader().use { it.readText() }
                )
                (0 until array.length()).associate { index ->
                    val entry = array.getJSONObject(index)
                    entry.getString("key") to SettingDescription(
                        entry.getString("label"),
                        entry.getString("category"),
                        entry.getString("unit"),
                        entry.getString("note"),
                    )
                }
            }.getOrDefault(emptyMap()).also { metadata = it }
        }
    }
}
