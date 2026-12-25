package dev.ryuya.galaxycharge

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.textview.MaterialTextView
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// 配色切替による画面再作成でも測定履歴と一時停止状態を引き継ぐ。
internal class MonitorSession : ViewModel() {
    var latest = HistorySample(
        Snapshot(0, emptyMap(), false), ChargeAssessment(ChargeReason.UNKNOWN), true,
    )
    val history = SampleHistory()
    var paused = false
    var rootWanted: Boolean? = null
    var rootFailed = false
    var failure: ReadFailure? = null
    var catalog = Catalog()
    var cacheLoaded = false
    var catalogState = CatalogState.UNREQUESTED
    var query = ""
}

class MainActivity : AppCompatActivity() {
    private val session by lazy { ViewModelProvider(this)[MonitorSession::class.java] }
    private val exports by lazy { ViewModelProvider(this)[ExportSession::class.java] }
    private val main = Handler(Looper.getMainLooper())
    private var worker: ExecutorService? = null
    private var reader: RootReader? = null
    private val catalogStore by lazy { CatalogStore(applicationContext) }
    private val catalog get() = session.catalog
    private lateinit var body: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView
    private lateinit var connect: MaterialButton
    private lateinit var pause: MaterialButton
    private var visible = false
    private var paused: Boolean
        get() = session.paused
        set(value) { session.paused = value }
    private var busy = false
    private var pollAgain = false
    private var epoch = 0
    private var page = 0
    private val snapshot get() = session.latest.snapshot
    private val samples get() = session.history.samples
    private var interval = 5
    private val poll = Runnable { collect() }
    private val bindings = mutableListOf<() -> Unit>()
    private var exportButton: MaterialButton? = null
    private val side by lazy { dp(maxOf(16, (resources.configuration.screenWidthDp - 640) / 2)) }
    private val statusDot by lazy {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color(com.google.android.material.R.attr.colorTertiary))
            setBounds(0, 0, dp(8), dp(8))
        }
    }
    private val export =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            exports.complete(uri)
        }

    private fun observeExport() {
        exports.state.observe(this) { state ->
            updateExportButton()
            when (state) {
                ExportSession.State.READY -> {
                    exports.state.value = ExportSession.State.PICKING
                    try {
                        export.launch("galaxy-charge-${System.currentTimeMillis()}.json")
                    } catch (_: ActivityNotFoundException) {
                        exports.complete(null, launchFailed = true)
                    } catch (_: SecurityException) {
                        exports.complete(null, launchFailed = true)
                    }
                }
                ExportSession.State.SUCCEEDED, ExportSession.State.FAILED -> {
                    toast(if (state == ExportSession.State.SUCCEEDED) R.string.exported else R.string.export_failed)
                    exports.state.value = ExportSession.State.IDLE
                }
                else -> Unit
            }
        }
    }

    private fun updateExportButton() {
        exportButton?.isEnabled = samples.isNotEmpty() && exports.state.value == ExportSession.State.IDLE
    }

    override fun onCreate(state: Bundle?) {
        if (isMaterialYouEnabled(this)) DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(state)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        exports.restore(state)
        observeExport()
        if (session.rootWanted == null) {
            session.rootWanted = getPreferences(0).getBoolean("root_connected", false)
        }
        interval =
            getPreferences(0).getInt("interval", 5).takeIf { it in listOf(2, 5, 10, 30) } ?: 5
        val layout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(color(com.google.android.material.R.attr.colorSurface))
            }
        val toolbar =
            MaterialToolbar(this).apply {
                title = getString(R.string.app_name)
                subtitle = getString(R.string.readonly)
                setTitleTextAppearance(
                    this@MainActivity,
                    com.google.android.material.R.style.TextAppearance_Material3_TitleLarge,
                )
                setSubtitleTextAppearance(
                    this@MainActivity,
                    com.google.android.material.R.style.TextAppearance_Material3_LabelLarge,
                )
                setSubtitleTextColor(color(androidx.appcompat.R.attr.colorPrimary))
                setContentInsetsRelative(side, side)
            }
        layout.addView(toolbar)
        // 状態表示は測定ごとに時刻と色を更新する。
        status =
            label(getString(R.string.basic_only), 12).apply {
                setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
                background =
                    GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(color(com.google.android.material.R.attr.colorSurfaceContainerHigh))
                    }
                setPadding(dp(12), dp(6), dp(14), dp(6))
                compoundDrawablePadding = dp(8)
                gravity = Gravity.CENTER_VERTICAL
                setCompoundDrawablesRelative(statusDot, null, null, null)
            }
        layout.addView(
            status,
            LinearLayout.LayoutParams(-2, -2).apply {
                marginStart = side
                marginEnd = side
                bottomMargin = dp(10)
            },
        )
        val actions = LinearLayout(this)
        connect =
            MaterialButton(this).apply {
                setText(R.string.connect)
                setOnClickListener {
                    session.rootWanted = true
                    if (session.catalogState == CatalogState.FAILED)
                        session.catalogState = CatalogState.UNREQUESTED
                    paused = false
                    updateStatus()
                    updatePage()
                    scheduleNow()
                }
            }
        pause =
            MaterialButton(
                    this,
                    null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle,
                )
                .apply {
                    setText(R.string.pause)
                    setOnClickListener {
                        paused = !paused
                        if (paused) cancelRead() else scheduleNow()
                        updateStatus()
                        updatePage()
                    }
                }
        actions.setPadding(side, 0, side, dp(4))
        connect.minHeight = dp(48)
        pause.minHeight = dp(48)
        actions.addView(connect, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(pause, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        layout.addView(actions)
        scroll = ScrollView(this).apply { isFillViewport = true }
        content = FrameLayout(this)
        layout.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = BottomNavigationView(this)
        nav.labelVisibilityMode =
            com.google.android.material.navigation.NavigationBarView.LABEL_VISIBILITY_LABELED
        val labels =
            intArrayOf(
                R.string.overview,
                R.string.limits,
                R.string.settings,
                R.string.history,
                R.string.info,
            )
        val icons =
            intArrayOf(
                R.drawable.ic_charge,
                R.drawable.ic_limits,
                R.drawable.ic_table,
                R.drawable.ic_history,
                R.drawable.ic_info,
            )
        for (i in labels.indices) nav.menu.add(0, i + 1, i, labels[i]).setIcon(icons[i])
        nav.setOnItemSelectedListener {
            val next = it.itemId - 1
            if (next != page) {
                if (page == 2) WindowCompat.getInsetsController(window, layout).hide(WindowInsetsCompat.Type.ime())
                page = next
                buildPage()
                ViewCompat.requestApplyInsets(layout)
            }
            true
        }
        // 通常の下端余白はナビゲーション側に任せ、検索中はキーボード分を一度だけ確保する。
        ViewCompat.setOnApplyWindowInsetsListener(layout) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val searching = page == 2 && keyboard > safe.bottom
            toolbar.isVisible = !searching
            status.isVisible = !searching
            actions.isVisible = !searching
            nav.isVisible = !searching
            view.setPadding(safe.left, safe.top, safe.right, if (searching) keyboard else 0)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(nav) { view, insets ->
            val bottom =
                insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                ).bottom
            view.setPadding(0, 0, 0, bottom)
            insets
        }
        layout.addView(nav)
        setContentView(layout)
        val dark =
            resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, layout).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        updateStatus()
        val restoredPage = state?.getInt("page") ?: 0
        if (restoredPage in 1..4) nav.selectedItemId = restoredPage + 1 else buildPage()
        if (state != null && page != 2) scroll.post { scroll.scrollTo(0, state.getInt("pageOffset")) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("page", page)
        outState.putInt("pageOffset", scroll.scrollY)
        exports.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        visible = true
        val executor = Executors.newSingleThreadExecutor()
        worker = executor
        if (session.cacheLoaded) {
            scheduleNow()
            return
        }
        executor.execute {
            val cached = catalogStore.load()
            main.post {
                if (worker !== executor) return@post
                session.cacheLoaded = true
                session.catalog = cached
                if (cached.properties.isNotEmpty()) session.catalogState = CatalogState.READY
                updatePage()
                scheduleNow()
            }
        }
    }

    private fun cancelRead() {
        epoch++
        busy = false
        pollAgain = false
        main.removeCallbacks(poll)
        reader?.close()
        reader = null
        session.history.interrupt()
        session.catalogState = session.catalogState.cancelled()
    }

    override fun onStop() {
        visible = false
        cancelRead()
        worker?.shutdownNow()
        worker = null
        super.onStop()
    }

    private fun scheduleNow() {
        main.removeCallbacks(poll)
        if (visible && !paused && session.cacheLoaded) {
            if (busy) pollAgain = true else main.post(poll)
        }
    }

    private fun collect() {
        val executor = worker ?: return
        if (!visible || paused || busy) return
        busy = true
        val generation = epoch
        val useRoot = session.rootWanted == true
        val readCatalog = useRoot && session.catalogState == CatalogState.UNREQUESTED
        if (readCatalog) {
            session.catalogState = CatalogState.LOADING
            if (page == 2) updatePage()
        }
        val source = reader ?: RootReader().also { reader = it }
        val previous = snapshot
        val currentCatalog = catalog
        executor.execute {
            val read = readBattery(previous, if (useRoot) source::snapshot else null, ::basic) {
                it.withPowerSource(batteryBroadcast())
            }
            val updated = if (readCatalog && !read.rootFailed) {
                runCatching { catalogStore.replace(source.catalog()) }.getOrNull()
            } else null
            val assessment = if (read.hasNewReading) {
                ChargeAssessment.from(read.snapshot, (updated ?: currentCatalog).properties)
            } else null
            main.post {
                if (!visible || paused || epoch != generation) return@post
                busy = false
                if (readCatalog) {
                    if (updated != null) session.catalog = updated
                    session.catalogState = if (updated == null) CatalogState.FAILED else CatalogState.READY
                }
                if (useRoot) {
                    session.rootFailed = read.rootFailed
                    // 進行中の読み取りの後に届いた再取得要求は、その読み取りの失敗で取り消さない。
                    val connected = !read.rootFailed
                    session.rootWanted = connected || pollAgain
                    val preferences = getPreferences(0)
                    if (preferences.getBoolean("root_connected", false) != connected) {
                        preferences.edit().putBoolean("root_connected", connected).apply()
                    }
                }
                session.failure = read.failure
                session.history.record(read, assessment)?.let { session.latest = it }
                updateStatus()
                if (page != 2 || readCatalog) updatePage()
                if (pollAgain) {
                    pollAgain = false
                    scheduleNow()
                } else {
                    val delay = if (snapshot.text("status") == "Charging") interval else maxOf(interval, 10)
                    main.postDelayed(poll, delay * 1000L)
                }
            }
        }
    }

    private fun batteryBroadcast(): Intent? =
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    private fun Snapshot.withPowerSource(battery: Intent?): Snapshot {
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        return if (plugged == null || plugged < 0) this
        else copy(fields = fields + ("android_plugged" to plugged.toString()))
    }

    private fun basic(): Snapshot {
        val intent = batteryBroadcast()
        val batteryPresent = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) != false
        val values = buildMap {
            if (batteryPresent) {
                if (intent != null) {
                    batteryLevelPercent(
                        intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                        intent.getIntExtra(BatteryManager.EXTRA_SCALE, 0),
                    )?.let { put("capacity", it.toString()) }
                    intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                        .takeIf { it != Int.MIN_VALUE }?.let { put("temp", it.toString()) }
                    intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
                        .takeIf { it > 0 }?.let { put("voltage_now", (it * 1000L).toString()) }
                    val status = when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0)) {
                        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                        BatteryManager.BATTERY_STATUS_FULL -> "Full"
                        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
                        else -> "Unknown"
                    }
                    put("status", status)
                }
                getSystemService(BatteryManager::class.java)
                    ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                    ?.takeIf { it != Int.MIN_VALUE }?.let { put("current_now", it.toString()) }
            }
        }
        check(values.isNotEmpty()) { "Battery information unavailable" }
        return Snapshot(System.currentTimeMillis(), values, false).withPowerSource(intent)
    }

    private fun powerSourceLabel(): String? {
        val label = when (snapshot.text("android_plugged")?.toIntOrNull()) {
            0 -> R.string.power_source_battery
            BatteryManager.BATTERY_PLUGGED_AC -> R.string.power_source_ac
            BatteryManager.BATTERY_PLUGGED_USB -> R.string.power_source_usb
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> R.string.power_source_wireless
            BatteryManager.BATTERY_PLUGGED_DOCK -> R.string.power_source_dock
            else -> return null
        }
        return getString(label)
    }

    private fun readError(): Int? = when (session.failure) {
        ReadFailure.ROOT -> R.string.read_error
        ReadFailure.BASIC -> R.string.basic_read_error
        ReadFailure.BOTH -> R.string.both_read_error
        ReadFailure.POWER_SOURCE -> R.string.power_source_error
        null -> if (session.rootFailed) R.string.read_error else null
    }

    private fun updateStatus() {
        val disconnected = session.failure == ReadFailure.BASIC || session.failure == ReadFailure.BOTH
        val message = when {
            paused -> R.string.paused
            disconnected -> R.string.no_reading
            snapshot.root -> R.string.root_connected
            else -> R.string.basic_only
        }
        val time = if (snapshot.time == 0L) "" else
            " · " + DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(snapshot.time))
        status.updateText(getString(message) + time)
        statusDot.setColor(
            color(
                when {
                    readError() != null -> androidx.appcompat.R.attr.colorError
                    paused -> com.google.android.material.R.attr.colorOutline
                    snapshot.root -> androidx.appcompat.R.attr.colorPrimary
                    else -> com.google.android.material.R.attr.colorTertiary
                }
            )
        )
        status.invalidate()
        connect.isVisible = !snapshot.root || session.rootFailed
        connect.updateText(getString(if (session.rootFailed) R.string.retry else R.string.connect))
        pause.updateText(getString(if (paused) R.string.resume else R.string.pause))
    }

    /** タブを切り替えたときだけビューを構築し、測定時は登録済みの表示項目を更新する。 */
    private fun buildPage() {
        bindings.clear()
        exportButton = null
        content.removeAllViews()
        scroll.removeAllViews()
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (page == 2) {
            settings()
        } else {
            body.setPadding(side, dp(8), side, dp(24))
            scroll.addView(body)
            scroll.scrollTo(0, 0)
            content.addView(scroll)
            when (page) {
                0 -> overview()
                1 -> limits()
                3 -> history()
                else -> info()
            }
        }
        updatePage()
    }

    private fun updatePage() {
        bindings.forEach { it() }
    }

    private fun TextView.updateText(value: String) {
        if (!android.text.TextUtils.equals(text, value)) text = value
    }

    private fun TextView.showText(value: String?) {
        isVisible = value != null
        if (value != null) updateText(value)
    }

    private fun liveLabel(size: Int, bold: Boolean = false, text: () -> String?): MaterialTextView {
        val view = label("", size, bold)
        bindings.add { view.showText(text()) }
        return view
    }

    private fun limit(group: String): String? {
        val result = snapshot.voteResults().singleOrNull { it.group == group } ?: return null
        if (result.value < 0) return null
        val source = snapshot.selectedVote(group)?.name ?: getString(R.string.unconfirmed_result)
        return "${result.value} mA · $source"
    }

    private fun overview() {
        errorCallout()
        card {
            addView(eyebrow(getString(R.string.battery_power)))
            addView(
                liveLabel(42, true) { session.latest.watts?.let { "%.2f W".format(it) } ?: "— W" }
                    .apply { setPadding(0, dp(2), 0, dp(6)) }
            )
            addView(label(getString(R.string.power_note), 12))
            divider(this)
            pair(this, R.string.power_source) { powerSourceLabel() }
        }
        assessmentCard()
        metrics(
            listOf(
                R.string.battery_level to { number("capacity", 1.0, "%") },
                R.string.voltage to { number("voltage_now", 1e6, "V") },
                R.string.battery_current to { number("current_now", 1e6, "A") },
                R.string.lrp_temp to { temperature("lrp") },
                R.string.battery_temp to { temperature("temp") },
                R.string.usb_temp to { temperature("usb_temp") },
            )
        )
        card {
            pair(this, R.string.charging_state) { snapshot.text("status") }
            pair(this, R.string.charging_method, true, rootOnly = true) { snapshot.text("charging_type") }
            pair(this, R.string.direct_state, true) { snapshot.text("direct_charging_chg_status") }
            pair(this, R.string.direct_step, true) {
                snapshot.text("direct_charging_step")?.let {
                    if (it == "-1") getString(R.string.step_unused) else it
                }
            }
        }
        card {
            addView(eyebrow(getString(R.string.current_limits)))
            pair(this, R.string.input_limit) { limit("ICL") }
            pair(this, R.string.battery_limit, true) { limit("FCC") }
        }
    }

    private fun assessmentCard() {
        card(hero = true) {
            addView(eyebrow(getString(R.string.why_now)))
            val heading = label("", 22, true).apply { setPadding(0, dp(4), 0, dp(8)) }
            val badge = pill("")
            val explanation = label("", 14)
            val evidence = label("", 14)
            val correlation = label(getString(R.string.reason_step_correlation), 12)
            val thermal = label("", 13)
            val controls = label("", 13)
            val limitations = label(getString(R.string.reason_not_exhaustive), 12)
            addView(heading)
            addView(badge, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(8) })
            addView(explanation)
            addView(evidence)
            addView(correlation)
            addView(thermal)
            addView(controls)
            addView(limitations)
            bindings.add {
                val assessment = session.latest.assessment
                val reason = assessment.reason
                val step = assessment.step
                val inferred = (reason == ChargeReason.LATE_STEP || reason == ChargeReason.STEP) &&
                    step?.matchesCurrentLimit == true && step.inferredFromCable
                val title = when (reason) {
                    ChargeReason.NOT_CHARGING -> R.string.reason_not_charging
                    ChargeReason.FULL -> R.string.reason_full
                    ChargeReason.BASIC_ONLY -> R.string.reason_basic
                    ChargeReason.THERMAL -> R.string.reason_thermal
                    ChargeReason.PROTECTION -> R.string.reason_protection
                    ChargeReason.OTHER_CONTROL -> R.string.reason_other
                    ChargeReason.CONSTANT_VOLTAGE -> R.string.reason_cv
                    ChargeReason.LATE_STEP -> R.string.reason_late_step
                    ChargeReason.STEP -> R.string.reason_step
                    ChargeReason.UNKNOWN -> R.string.reason_unknown
                }
                heading.showText(
                    if (reason == ChargeReason.LATE_STEP && step != null) getString(title, step.index)
                    else getString(title)
                )
                val detail = when (reason) {
                    ChargeReason.NOT_CHARGING -> R.string.reason_not_charging_body
                    ChargeReason.FULL -> R.string.reason_full_body
                    ChargeReason.BASIC_ONLY -> R.string.reason_basic_body
                    ChargeReason.THERMAL -> R.string.reason_thermal_body
                    ChargeReason.PROTECTION -> R.string.reason_protection_body
                    ChargeReason.OTHER_CONTROL -> R.string.reason_other_body
                    ChargeReason.CONSTANT_VOLTAGE -> R.string.reason_cv_body
                    ChargeReason.LATE_STEP, ChargeReason.STEP -> R.string.reason_step_body
                    ChargeReason.UNKNOWN -> R.string.reason_unknown_body
                }
                explanation.showText(getString(detail))
                val confidence = when {
                    inferred -> R.string.reason_inferred
                    reason == ChargeReason.THERMAL || reason == ChargeReason.PROTECTION ||
                        reason == ChargeReason.OTHER_CONTROL || reason == ChargeReason.STEP ||
                        reason == ChargeReason.LATE_STEP -> R.string.reason_reported
                    reason == ChargeReason.UNKNOWN || reason == ChargeReason.BASIC_ONLY ->
                        R.string.reason_undetermined
                    else -> R.string.reason_observed
                }
                badge.showText(getString(confidence))
                evidence.showText(step?.let {
                    val message = when (it.comparison) {
                        StepComparison.MATCH -> R.string.reason_step_match
                        StepComparison.DIFFERENT_VALUE -> R.string.reason_step_reference
                        StepComparison.UNSUPPORTED_SOURCE -> R.string.reason_step_source
                        StepComparison.UNCONFIRMED -> R.string.reason_step_unconfirmed
                    }
                    getString(message, it.index, amps(it.currentMa), amps(it.maximumMa))
                })
                correlation.isVisible = inferred
                val charging = snapshot.root && snapshot.text("status") == "Charging"
                limitations.isVisible = charging
                val requests = assessment.thermalRequests
                val thermalMessage = when {
                    !assessment.votesAvailable -> R.string.reason_thermal_unknown
                    requests.isEmpty() -> R.string.reason_thermal_not_reported
                    requests.any { it.selected } -> R.string.reason_thermal_selected
                    else -> R.string.reason_thermal_requested
                }
                thermal.showText(if (charging) getString(thermalMessage) else null)
                val lines = assessment.controls.filter {
                    it.kind != ControlKind.DIRECT_MODE &&
                        ((it.selected && (it.vote.group == "ICL" || it.vote.group == "FCC")) ||
                            it in requests || (it.selected && it.kind == ControlKind.BATTERY_PROTECTION))
                }
                controls.showText(if (lines.isEmpty()) null else lines.joinToString("\n", transform = ::controlText))
            }
        }
    }

    private fun controlText(control: ControlEvidence): String {
        val vote = control.vote
        val value = when {
            vote.value < 0 -> getString(R.string.unavailable)
            vote.group == "FCC" || vote.group == "ICL" || vote.group == "TOPOFF" -> amps(vote.value)
            vote.group == "FV" || vote.group == "DCFV" || vote.group == "IV" -> "${vote.value} mV"
            else -> vote.value.toString()
        }
        return getString(
            R.string.reason_control,
            if (control.kind == ControlKind.UNKNOWN) vote.name else getString(controlLabel(control.kind)),
            vote.group,
            value,
            getString(if (control.selected) R.string.selected else R.string.reason_requested),
        )
    }

    private fun amps(milliamps: Long): String = "%.2f A".format(milliamps / 1000.0)

    private fun controlLabel(kind: ControlKind): Int =
        when (kind) {
            ControlKind.LRP -> R.string.control_lrp
            ControlKind.CHARGER_TEMPERATURE -> R.string.control_charger_temp
            ControlKind.MIXED_TEMPERATURE -> R.string.control_mixed_temp
            ControlKind.BATTERY_PROTECTION -> R.string.control_protection
            ControlKind.CHARGE_LEVEL -> R.string.control_charge_level
            ControlKind.USAGE_POLICY -> R.string.control_usage
            ControlKind.INPUT_ADJUSTMENT -> R.string.control_input
            ControlKind.USB_LIMIT -> R.string.control_usb
            ControlKind.STEP -> R.string.control_step
            ControlKind.CABLE -> R.string.control_cable
            ControlKind.AGING -> R.string.control_aging
            ControlKind.DIRECT_MODE -> R.string.control_direct
            ControlKind.UNKNOWN -> R.string.control_unknown
        }

    private fun limits() {
        section(R.string.votes_title)
        note(getString(R.string.votes_note))
        body.addView(liveLabel(13) {
            if (snapshot.votes().isNotEmpty()) null
            else getString(if (snapshot.root) R.string.no_votes else R.string.root_hint)
        })
        val groups = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(groups)
        val rows = mutableMapOf<String, Pair<View, TextView>>()
        var lastSnapshot: Snapshot? = null
        bindings.add {
            if (lastSnapshot !== snapshot) {
                lastSnapshot = snapshot
                val grouped = snapshot.votes().groupBy { it.group }
                val names = snapshot.voteResults().map { it.group }.toSet() + grouped.keys
                for ((name, row) in rows) row.first.isVisible = name in names
                for (group in names) {
                    // 新しい投票グループが現れたときだけ表示枠を増やす。
                    val (container, values) = rows.getOrPut(group) {
                        val text = label("", 14)
                        val view = card(parent = groups) {
                            addView(label(group, 18, true))
                            addView(text)
                        }
                        view to text
                    }
                    container.isVisible = true
                    val unit = when (group) {
                        "FCC", "ICL", "TOPOFF" -> " mA"
                        "FV", "DCFV", "IV", "MAX_APDO_VOLT" -> " mV"
                        else -> ""
                    }
                    val entries = grouped[group].orEmpty()
                    values.showText(buildString {
                        if (snapshot.selectedVote(group) == null) {
                            snapshot.voteResults().filter { it.group == group }.forEach {
                                append(getString(R.string.unconfirmed_result))
                                append(" · ${it.name} · ${it.value}$unit\n")
                            }
                        }
                        for (vote in entries) {
                            if (vote.winner) append(getString(R.string.selected)).append(" · ")
                            append("${vote.name}\n${vote.value}$unit\n")
                        }
                    }.trimEnd())
                }
            }
        }
        section(R.string.reference_tables)
        note(getString(R.string.reference_note))
        val tables = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(tables)
        var displayed: Catalog? = null
        bindings.add {
            if (catalog !== displayed) {
                displayed = catalog
                tables.removeAllViews()
                referenceTables(tables)
            }
        }
        if (Build.DISPLAY == "CP2A.260605.016.S948QOPU1BZI9" && Build.MODEL == "SM-S948Q")
            note(getString(R.string.hysteresis_note))
        section(R.string.all_temperatures)
        metrics(
            listOf(
                R.string.charger_temp to { temperature("chg_temp") },
                R.string.direct_temp to { temperature("dchg_temp") },
                R.string.wireless_temp to { temperature("batt_wpc_temp") },
            )
        )
        card {
            listOf(
                "siop_level", "pd_disable", "batt_current_event", "batt_misc_event",
                "batt_swelling_control", "batt_full_capacity", "fg_full_voltage",
                "direct_charging_ratio", "direct_charging_iin", "dc_vbus", "time_to_full_now",
            ).forEach { key ->
                addView(liveLabel(14) { key + "\n" + (snapshot.text(key) ?: getString(R.string.unavailable)) })
            }
        }
    }

    private fun referenceTables(parent: LinearLayout) {
        catalog.properties
            .filter { it.key.contains("temp_table_LRP") }
            .forEach { p ->
                if (p.numbers()?.size !in listOf(12, 15)) return@forEach
                card(parent = parent) {
                    addView(label(p.key.substringAfter("temp_table_"), 17, true))
                    for (screen in listOf(false, true)) {
                        val t = LrpThresholds.from(p, screen) ?: continue
                        addView(
                            label(
                                getString(
                                    R.string.lrp_line,
                                    getString(
                                        if (screen) R.string.screen_on else R.string.screen_off
                                    ),
                                    celsius(t.first),
                                    celsius(t.firstRecovery),
                                    celsius(t.second),
                                    celsius(t.secondRecovery),
                                    t.reset?.let(::celsius) ?: "—",
                                ),
                                14,
                            )
                        )
                    }
                }
            }
        val pairs =
            listOf(
                "chg_high_temp" to "chg_high_temp_recovery",
                "dchg_high_temp" to "dchg_high_temp_recovery",
                "dchg_high_batt_temp" to "dchg_high_batt_temp_recovery",
                "wpc_high_temp" to "wpc_high_temp_recovery",
                "wpc_store_high_temp" to "wpc_store_high_temp_recovery",
                "wpc_store_lcd_on_high_temp" to "wpc_store_lcd_on_high_temp_rec",
                "mix_high_temp" to "mix_high_temp_recovery",
                "mix_v2_lrp_cond" to "mix_v2_lrp_recov",
                "overheatlimit_threshold" to "overheatlimit_recovery",
                "tx_high_threshold" to "tx_high_recovery",
                "tx_low_threshold" to "tx_low_recovery",
            )
        for ((start, recovery) in pairs) {
            val a = catalog.property("battery,$start")?.numbers() ?: continue
            val b = catalog.property("battery,$recovery")?.numbers() ?: continue
            if (a.size != b.size) continue
            card(parent = parent) {
                addView(label(start, 16, true))
                a.indices.forEach { i ->
                    addView(
                        label("[$i] " + celsius(a[i] / 10.0) + " / " + celsius(b[i] / 10.0), 14)
                    )
                }
                addView(label(getString(R.string.array_note), 12))
            }
        }
    }

    private fun settings() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, dp(8), side, 0)
        }
        content.addView(panel)
        val box = TextInputLayout(this).apply {
            hint = getString(R.string.settings_search)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            val radius = dp(16).toFloat()
            setBoxCornerRadii(radius, radius, radius, radius)
        }
        val search = TextInputEditText(box.context).apply {
            isSingleLine = true
            setText(session.query)
        }
        box.addView(search)
        panel.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        section(R.string.settings)
        note(getString(R.string.settings_note))
        val error = label(getString(R.string.catalog_error), 14).apply {
            setTextColor(color(androidx.appcompat.R.attr.colorError))
        }
        body.addView(error)
        val refresh = MaterialButton(this).apply {
            setOnClickListener {
                if (paused || session.catalogState == CatalogState.LOADING) return@setOnClickListener
                session.catalogState = CatalogState.UNREQUESTED
                session.rootWanted = true
                scheduleNow()
                updatePage()
            }
        }
        body.addView(refresh)
        val summary = label("", 13)
        body.addView(summary)
        val empty = label(getString(R.string.empty), 14)
        body.addView(empty)
        body.setPadding(0, 0, 0, dp(12))
        val rows = SettingsAdapter(::label, ::dp)
        val list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            itemAnimator = null
            adapter = ConcatAdapter(SettingsHeader(body), rows)
            setPadding(0, 0, 0, dp(24))
            clipToPadding = false
        }
        panel.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val header = body
        fun filter() {
            val query = session.query.trim().lowercase()
            val items = if (query.isEmpty()) catalog.rows else catalog.rows.filter { query in it.searchText }
            empty.isVisible = query.isNotEmpty() && items.isEmpty()
            header.isVisible = query.isEmpty() || items.isEmpty() || error.isVisible
            rows.submitList(items) { list.scrollToPosition(0) }
        }
        search.doAfterTextChanged {
            session.query = it?.toString().orEmpty()
            filter()
        }
        var displayed: Catalog? = null
        bindings.add {
            val loading = !session.cacheLoaded || session.catalogState == CatalogState.LOADING ||
                (!paused && session.rootWanted == true && session.catalogState == CatalogState.UNREQUESTED)
            error.isVisible = session.catalogState == CatalogState.FAILED
            refresh.isEnabled = !paused && !loading
            refresh.showText(getString(when {
                paused -> R.string.refresh_paused
                loading -> R.string.catalog_loading
                else -> R.string.refresh_settings
            }))
            box.isVisible = catalog.rows.isNotEmpty()
            if (displayed !== catalog) {
                displayed = catalog
                summary.showText(
                    if (catalog.rows.isEmpty()) getString(R.string.settings_empty)
                    else getString(
                        R.string.settings_count, catalog.rows.size,
                        getString(if (catalog.fresh) R.string.live_values else R.string.cached_values),
                    ) + "\n" + DateFormat.getDateTimeInstance().format(Date(catalog.captured))
                )
                filter()
            }
            header.isVisible = session.query.isBlank() || empty.isVisible || error.isVisible
        }
    }

    private fun history() {
        section(R.string.history)
        note(getString(R.string.history_note))
        val button = MaterialButton(this).apply {
            setText(R.string.export)
            setOnClickListener {
                exports.prepare(HistoryExport(samples, catalog))
            }
        }
        body.addView(button)
        exportButton = button
        val empty = label(getString(R.string.history_empty), 13)
        body.addView(empty)
        val charts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(charts)
        val plots = listOf(false, true).map { temperature ->
            val plot = HistoryPlot(this, samples, temperature)
            card(parent = charts) {
                addView(label(getString(if (temperature) R.string.temp_history else R.string.battery_power), 17, true))
                addView(plot, LinearLayout.LayoutParams(-1, dp(180)))
                if (temperature) {
                    addView(label(getString(R.string.battery_temp) + " / " + getString(R.string.lrp_temp), 12))
                }
            }
            plot
        }
        val recent = label("", 13)
        card(parent = charts) { addView(recent) }
        val clock = DateFormat.getTimeInstance(DateFormat.MEDIUM)
        var last: HistorySample? = null
        bindings.add {
            updateExportButton()
            empty.isVisible = samples.size < 2
            charts.isVisible = samples.size >= 2
            if (last !== samples.lastOrNull()) {
                last = samples.lastOrNull()
                plots.forEach { it.samplesChanged() }
                recent.showText(samples.takeLast(12).asReversed().joinToString("\n") { sample ->
                    clock.format(Date(sample.snapshot.time)) + "   " +
                        (sample.watts?.let { "%.2f W".format(it) } ?: "—") +
                        "   LRP " + (sample.lrpTemperature?.let(::celsius) ?: "—")
                })
            }
        }
    }

    private fun info() {
        section(R.string.info)
        addMaterialYouCard(body)
        card {
            addView(label(getString(R.string.device), 17, true))
            addView(
                label(
                    Build.MODEL +
                        " · Android " +
                        Build.VERSION.RELEASE +
                        "\n" +
                        Build.DISPLAY +
                        "\n" +
                        BuildConfig.VERSION_NAME,
                    14,
                )
            )
        }
        card {
            addView(label(getString(R.string.scope), 17, true))
            addView(label(getString(R.string.scope_body), 14))
        }
        card {
            addView(label(getString(R.string.limitations), 17, true))
            addView(label(getString(R.string.limitations_body), 14))
        }
        card {
            addView(label(getString(R.string.polling), 17, true))
            val chips =
                ChipGroup(this@MainActivity).apply {
                    isSingleSelection = true
                    isSelectionRequired = true
                }
            listOf(2, 5, 10, 30).forEach { seconds ->
                chips.addView(
                    Chip(this@MainActivity).apply {
                        text = "${seconds}s"
                        isCheckable = true
                        isChecked = interval == seconds
                        setOnCheckedChangeListener { _, checked ->
                            if (checked) {
                                interval = seconds
                                getPreferences(0).edit().putInt("interval", seconds).apply()
                            }
                        }
                    }
                )
            }
            addView(chips)
            addView(label(getString(R.string.poll_note), 13))
        }
        body.addView(
            MaterialButton(
                this,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle,
            ).apply {
                minHeight = dp(48)
                setText(R.string.licenses)
                setOnClickListener { showLicenses() }
            }
        )
        section(R.string.raw_fields)
        card {
            val keys = listOf("clock", "android_plugged") + ReadCommands.fields
            keys.filter { it != "voter_status" }.forEach { key ->
                addView(liveLabel(12) { snapshot.fields[key]?.let { "$key\n$it" } })
            }
        }
    }

    private fun showLicenses() = LicenseDocuments.show(this)

    private fun color(attr: Int) = MaterialColors.getColor(this, attr, "MainActivity")

    /** アクセシビリティ用の見出し属性を付ける。 */
    private fun section(id: Int) {
        body.addView(
            label(getString(id), 22, true).apply {
                androidx.core.widget.TextViewCompat.setTextAppearance(
                    this,
                    com.google.android.material.R.style.TextAppearance_Material3_TitleLarge,
                )
                setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
                ViewCompat.setAccessibilityHeading(this, true)
                setPadding(dp(4), dp(16), dp(4), dp(6))
            }
        )
    }

    private fun note(text: String) {
        body.addView(
            label(text, 13).apply {
                setLineSpacing(dp(2).toFloat(), 1f)
                setPadding(dp(4), 0, dp(4), dp(12))
            }
        )
    }

    /** 取得エラーがあるときだけ概要の上部に表示する。 */
    private fun errorCallout() {
        val accent = color(androidx.appcompat.R.attr.colorError)
        val message = label("", 14)
        bindings.add { message.showText(readError()?.let { getString(it) }) }
        val c =
            MaterialCardView(this).apply {
                radius = dp(16).toFloat()
                cardElevation = 0f
                strokeWidth = dp(1)
                strokeColor = accent
                setCardBackgroundColor(color(com.google.android.material.R.attr.colorSurfaceContainerLow))
            }
        bindings.add { c.isVisible = message.isVisible }
        c.addView(
            message.apply {
                setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
                setLineSpacing(dp(2).toFloat(), 1f)
                setPadding(dp(16), dp(12), dp(16), dp(12))
            }
        )
        body.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
    }

    /** カード冒頭の小見出し。 */
    private fun eyebrow(text: String) =
        label(text, 13, true).apply {
            letterSpacing = 0.04f
            ViewCompat.setAccessibilityHeading(this, true)
        }

    private fun pill(text: String) =
        label(text, 12).apply {
            androidx.core.widget.TextViewCompat.setTextAppearance(
                this,
                com.google.android.material.R.style.TextAppearance_Material3_LabelMedium,
            )
            setTextColor(color(com.google.android.material.R.attr.colorOnSecondaryContainer))
            background =
                GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(color(com.google.android.material.R.attr.colorSecondaryContainer))
                }
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }

    private fun divider(box: LinearLayout): View {
        val separator = com.google.android.material.divider.MaterialDivider(this)
        box.addView(
            separator,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            },
        )
        return separator
    }

    private fun card(
        hero: Boolean = false,
        parent: LinearLayout = body,
        block: LinearLayout.() -> Unit,
    ): MaterialCardView {
        val c =
            MaterialCardView(this).apply {
                radius = dp(22).toFloat()
                cardElevation = 0f
                strokeWidth = if (hero) dp(1) else 0
                if (hero) strokeColor = color(androidx.appcompat.R.attr.colorPrimary)
                setCardBackgroundColor(color(com.google.android.material.R.attr.colorSurfaceContainerHigh))
            }
        val box =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(16), dp(20), dp(16))
            }
        box.block()
        c.addView(box)
        parent.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        return c
    }

    private fun metrics(entries: List<Pair<Int, () -> String>>) {
        val columns =
            if (
                resources.configuration.fontScale > 1.3 ||
                    resources.configuration.screenWidthDp < 380
            )
                1
            else 2
        entries.chunked(columns).forEach { group ->
            val row = LinearLayout(this)
            group.forEachIndexed { index, (id, value) ->
                val c =
                    MaterialCardView(this).apply {
                        radius = dp(18).toFloat()
                        cardElevation = 0f
                        strokeWidth = 0
                        setCardBackgroundColor(
                            color(com.google.android.material.R.attr.colorSurfaceContainerHigh)
                        )
                    }
                val box =
                    LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(12), dp(16), dp(14))
                    }
                box.addView(
                    label(getString(id), 12).apply {
                        androidx.core.widget.TextViewCompat.setTextAppearance(
                            this,
                            com.google.android.material.R.style.TextAppearance_Material3_LabelMedium,
                        )
                        setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant))
                    }
                )
                box.addView(
                    liveLabel(23, true, value).apply {
                        androidx.core.widget.TextViewCompat.setTextAppearance(
                            this,
                            com.google.android.material.R.style.TextAppearance_Material3_TitleLarge,
                        )
                        setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
                        fontFeatureSettings = "tnum"
                    }
                )
                c.addView(box)
                row.addView(
                    c,
                    LinearLayout.LayoutParams(0, -1, 1f).apply {
                        if (index > 0) marginStart = dp(8)
                    },
                )
            }
            body.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        body.addView(View(this), LinearLayout.LayoutParams(-1, dp(4)))
    }

    /** 大きな文字では項目名と値を縦に並べる。 */
    private fun pair(
        box: LinearLayout,
        id: Int,
        divided: Boolean = false,
        rootOnly: Boolean = false,
        value: () -> String?,
    ) {
        val separator = if (divided) divider(box) else null
        val stacked = resources.configuration.fontScale > 1.3
        val row =
            LinearLayout(this).apply {
                orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(40)
            }
        val key =
            label(getString(id), 14).apply {
                setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant))
            }
        val v =
            liveLabel(14, true) { value() ?: getString(R.string.unavailable) }.apply {
                fontFeatureSettings = "tnum"
                if (!stacked) gravity = Gravity.END
            }
        if (stacked) {
            row.addView(key, LinearLayout.LayoutParams(-1, -2))
            row.addView(v, LinearLayout.LayoutParams(-1, -2))
        } else {
            row.addView(key, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
        }
        box.addView(row, LinearLayout.LayoutParams(-1, -2))
        if (rootOnly) bindings.add {
            row.isVisible = snapshot.root
            separator?.isVisible = snapshot.root
        }
    }

    private fun label(text: String, size: Int, bold: Boolean = false): MaterialTextView =
        MaterialTextView(this).apply {
            this.text = text
            // 文字サイズをMaterial 3の役割に対応付け、端末の文字倍率を反映する。
            val role =
                when {
                    size >= 40 -> com.google.android.material.R.style.TextAppearance_Material3_DisplayMedium
                    size >= 36 -> com.google.android.material.R.style.TextAppearance_Material3_DisplaySmall
                    size >= 22 -> com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall
                    size >= 17 -> com.google.android.material.R.style.TextAppearance_Material3_TitleMedium
                    size >= 15 && bold -> com.google.android.material.R.style.TextAppearance_Material3_TitleMedium
                    size >= 15 -> com.google.android.material.R.style.TextAppearance_Material3_BodyLarge
                    size >= 14 && bold -> com.google.android.material.R.style.TextAppearance_Material3_TitleSmall
                    size >= 14 -> com.google.android.material.R.style.TextAppearance_Material3_BodyMedium
                    bold -> com.google.android.material.R.style.TextAppearance_Material3_LabelLarge
                    else -> com.google.android.material.R.style.TextAppearance_Material3_BodySmall
                }
            androidx.core.widget.TextViewCompat.setTextAppearance(this, role)
            setTextColor(
                MaterialColors.getColor(
                    this,
                    when {
                        size <= 13 && bold -> androidx.appcompat.R.attr.colorPrimary
                        size <= 13 -> com.google.android.material.R.attr.colorOnSurfaceVariant
                        else -> com.google.android.material.R.attr.colorOnSurface
                    },
                )
            )
            if (size >= 36) fontFeatureSettings = "tnum"
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun number(key: String, divisor: Double, unit: String): String =
        snapshot
            .number(key)
            ?.takeIf { key != "capacity" || it in 0.0..100.0 }
            ?.let {
                if (unit == "%") "%.0f %%".format(it) else "%.2f %s".format(it / divisor, unit)
            } ?: getString(R.string.unavailable)

    private fun temperature(key: String) =
        snapshot.temperature(key)?.let(::celsius) ?: getString(R.string.unavailable)

    private fun celsius(value: Double) = "%.1f ℃".format(value)

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun toast(id: Int) {
        Toast.makeText(this, id, Toast.LENGTH_SHORT).show()
    }
}
