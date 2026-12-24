package io.zcluster.inspector

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.hardware.display.DisplayManager
import android.content.res.ColorStateList
import org.json.JSONArray
import android.view.View
import android.view.WindowInsets
import android.widget.*
import org.json.JSONObject
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var content: LinearLayout
    private lateinit var scenario: Spinner
    private lateinit var parked: CheckBox
    private lateinit var scan: TextView
    private lateinit var save: TextView
    private lateinit var copy: TextView
    private lateinit var qr: TextView
    private lateinit var quickQr: TextView
    private lateinit var baselineButton: TextView
    private lateinit var monitorButton: TextView
    private var baseline: JSONObject? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var monitorManager: DisplayManager? = null
    private var monitorStart: String? = null
    private var monitorEnd: String? = null
    private var monitorReason = ""
    private var monitorOverflow = false
    private var events = JSONArray()
    private val timeout = Runnable { stopMonitor("timeout") }
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = recordEvent("added", id)
        override fun onDisplayRemoved(id: Int) = recordEvent("removed", id)
        override fun onDisplayChanged(id: Int) = recordEvent("changed", id)
    }
    private var qrMode = "Full report"
    private lateinit var qrPanel: LinearLayout
    private var qrPages = emptyList<String>()
    private var qrIndex = 0
    private lateinit var status: TextView
    private lateinit var summary: LinearLayout
    private lateinit var detail: TextView
    private var report: JSONObject? = null
    private var pendingExport: String? = null
    private var scanning = false
    private var exporting = false
    private var foreground = false
    private val scenarios = arrayOf("No CarPlay", "CarPlay + Waze", "CarPlay + Google Maps", "OEM navigation", "Other", "CarPlay + Pelican")
    private val background = Color.rgb(16, 21, 28)
    private val panel = Color.rgb(27, 35, 45)
    private val text = Color.rgb(234, 240, 246)
    private val muted = Color.rgb(163, 178, 195)
    private val accent = Color.rgb(141, 224, 207)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = ScrollView(this).apply { setBackgroundColor(this@MainActivity.background); isFillViewport = true }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(24))
        }
        root.addView(content)
        setContentView(root)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        addText(content, "Z-CLUSTER", 14f, accent, true)
        addText(content, "Inspector", 34f, text, true)
        addText(content, "HK RHD Edition • 0.2.3", 16f, muted)
        addText(content, "Zeekr 7X / OS 2.1.2 · Read-only diagnostics", 15f, muted)
        val controls = card()
        addText(controls, "Capture setup", 20f, text, true)
        parked = CheckBox(this).apply {
            text = "I am safely parked in P and will remain stationary."
            setTextColor(this@MainActivity.text)
            textSize = 16f
            setOnCheckedChangeListener { _, checked -> if (!checked) stopMonitor("parking_ack_removed"); updateButtons() }
        }
        controls.addView(parked)
        addText(controls, "Scenario (manual label)", 14f, muted)
        scenario = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, scenarios)
            setSelection(savedInstanceState?.getInt("scenario", 0) ?: 0)
        }
        controls.addView(scenario, LinearLayout.LayoutParams(-1, dp(48)))
        scan = button("Run inspection") { runScan() }
        controls.addView(scan)
        monitorButton = button("Monitor displays (60s, parked)") {
            if (monitorManager == null) startMonitor() else stopMonitor("manual")
        }
        controls.addView(monitorButton)
        baselineButton = button("Pin current snapshot (optional)") {
            if (baseline == null) {
                baseline = report
                status.text = "Pinned baseline: " + (baseline?.optString("scenario") ?: "")
            } else {
                baseline = null
                status.text = "Automatic previous-snapshot comparison restored."
            }
            updateButtons()
        }
        controls.addView(baselineButton)
        status = addText(controls, "Ready. No data accessed yet.", 15f, accent)
        val output = card()
        addText(output, "Report export", 20f, text, true)
        addText(output, "Review locally before sharing. No network permission; your chosen document provider may sync the exported file.", 14f, muted)
        save = button("Save JSON file") { startExport() }
        copy = button("Copy JSON") { copyReport() }
        output.addView(save)
        output.addView(copy)
        quickQr = button("Quick QR · one photo (summary only)") { openQr(true) }
        output.addView(quickQr)
        qr = button("Full offline QR report (all pages)") { openQr(false) }
        output.addView(qr)
        qrPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        output.addView(qrPanel)
        detail = TextView(this).apply {
            setTextColor(muted); textSize = 13f; typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        val toggle = button("Show raw JSON") {}.apply {
            setOnClickListener {
                val showing = detail.visibility == View.VISIBLE
                detail.visibility = if (showing) View.GONE else View.VISIBLE
                text = if (showing) "Show raw JSON" else "Hide raw JSON"
            }
        }
        output.addView(toggle)
        detail.visibility = View.GONE
        output.addView(detail)
        summary = card()
        addText(summary, "Results", 20f, text, true)
        addText(summary, "Run an inspection to collect a snapshot.", 15f, muted)
        savedInstanceState?.getString("baseline")?.let {
            try { baseline = JSONObject(it) } catch (_: Exception) {}
        }
        savedInstanceState?.getString("report")?.let {
            // Report data already redacted; restore only session state.
            try { report = JSONObject(it); renderReport() } catch (_: Exception) {}
        }
        pendingExport = savedInstanceState?.getString("pendingExport")
        updateButtons()
    }

    override fun onResume() { super.onResume(); foreground = true; updateButtons() }
    override fun onPause() {
        foreground = false
        stopMonitor("paused")
        parked.isChecked = false
        if (::qrPanel.isInitialized) clearQr()
        updateButtons()
        super.onPause()
    }
    override fun onDestroy() { stopMonitor("destroyed"); worker.shutdownNow(); super.onDestroy() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("scenario", scenario.selectedItemPosition)
        // Bound saved-state size; no persistent background history.
        report?.toString()?.takeIf { it.length <= 100_000 }?.let { outState.putString("report", it) }
        baseline?.toString()?.takeIf { it.length <= 100_000 }?.let { outState.putString("baseline", it) }
        pendingExport?.takeIf { it.length <= 100_000 }?.let { outState.putString("pendingExport", it) }
    }

    private fun runScan() {
        if (!foreground || !parked.isChecked || scanning) return
        stopMonitor("snapshot")
        val previous = report
        val comparison = SnapshotTools.comparisonBaseline(baseline, previous)
        val comparisonMode = if (baseline != null) "pinned" else "previous"
        val capturedEvents = eventReport()
        monitorStart = null
        events = JSONArray()
        scanning = true
        report = null
        detail.text = ""
        clearQr()
        summary.removeAllViews()
        addText(summary, "Collecting snapshot…", 15f, muted)
        status.text = "Inspecting visible Android interfaces…"
        updateButtons()
        val selected = scenario.selectedItem.toString()
        worker.execute {
            val result = runCatching {
                Inspector(applicationContext).scan(selected).apply {
                    if (comparison != null) put("snapshotDiff", SnapshotTools.diff(comparison, this).put("baselineMode", comparisonMode))
                    if (capturedEvents != null) put("displayEvents", capturedEvents)
                }
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                scanning = false
                result.onSuccess { report = it; renderReport() }
                    .onFailure {
                        report = previous
                        if (previous != null) renderReport() else {
                            summary.removeAllViews()
                            addText(summary, "No report collected.", 15f, muted)
                        }
                        status.text = "Inspection failed: " + it.javaClass.simpleName + (if (previous != null) " (previous snapshot retained)" else "")
                    }
                parked.isChecked = false
                updateButtons()
            }
        }
    }

    private fun renderReport() {
        val r = report ?: return
        detail.text = r.toString(2)
        val displays = r.optJSONObject("displayTopology")
        val packages = r.optJSONObject("packageDiscovery")
        val permissions = r.optJSONObject("permissionAudit")
        val frameworks = r.optJSONObject("frameworkDiscovery")
        val system = r.optJSONObject("systemIdentity")
        val visible = displays?.optInt("visibleCount", -1) ?: -1
        val count = displays?.optInt("clusterCandidates", -1) ?: -1
        val errors = r.optJSONArray("errors")?.length() ?: 0
        summary.removeAllViews()
        addText(summary, "Results / " + r.optString("scenario"), 20f, text, true)
        val fields = system?.optJSONObject("observedBuild")
        addText(summary, "System identity", 16f, accent, true)
        addText(summary, fields?.let { it.optString("model") + " · Android " + it.optString("release") + " / API " + it.optInt("sdk") } ?: "Unavailable", 15f, text)
        addText(summary, "Container hints: " + when (system?.optJSONObject("containerHints")?.optBoolean("suspected")) {
            true -> "detected (not proof)"; false -> "not detected"; null -> "unknown"
        }, 14f, muted)
        addText(summary, "Display topology", 16f, accent, true)
        addText(summary, if (visible < 0) "Unavailable" else "$visible visible display(s) · $count size-matched cluster candidate(s)", 15f, text)
        displays?.optJSONArray("displays")?.let { list ->
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                addText(summary, "ID " + item.optInt("id") + " · " + item.optInt("widthPx") + " × " +
                    item.optInt("heightPx") + " · " + item.optString("stateName"), 17f, text, true)
                addText(summary, "Name: " + item.optString("name") + " · flags " + item.optString("flagsHex") +
                    " · " + item.optString("refreshHz") + " Hz", 15f, muted)
                addText(summary, "Private: " + item.optBoolean("privateFlag") +
                    " · Presentation flag: " + item.optBoolean("presentationFlag") +
                    " · Category listed: " + item.optBoolean("presentationCategoryListed"), 15f, muted)
                if (item.optBoolean("clusterSizeCandidate")) addText(summary, "Cluster size match (heuristic)", 15f, accent)
                if (item.optBoolean("hudSizeCandidate")) addText(summary, "HUD size match (logical display only)", 15f, accent)
            }
        }
        addText(summary, "Package discovery", 16f, accent, true)
        addText(summary, packages?.optJSONArray("relevantPackages")?.let { "${it.length()} relevant visible packages" } ?: "Unavailable", 15f, text)
        packages?.optJSONArray("relevantPackages")?.let { list ->
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                addText(summary, item.optString("package") + " · " + item.optString("versionName"), 15f, muted)
            }
        }
        addText(summary, "Target package visibility", 16f, accent, true)
        packages?.optJSONArray("targetedQueries")?.let { list ->
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                addText(summary, item.optString("package") + " · " + item.optString("status"), 14f, muted)
            }
        }
        addText(summary, "Navigation SDK discovery", 16f, accent, true)
        val navigation = r.optJSONObject("navigationDiscovery")
        val hints = navigation?.optJSONArray("providerSummary")
        if (hints == null) addText(summary, "Unavailable", 15f, muted)
        else {
            addText(summary, "${navigation?.optInt("inspectedCount") ?: 0} packages inspected · ${hints.length()} provider hints", 15f, text)
            addText(summary, "Visible: " + navigation?.optInt("visiblePackageCount",-1) + " · system-flagged: " + navigation?.optInt("visibleSystemFlagCount",-1) + " · candidate names: " + navigation?.optInt("componentNamesScannedTotal",-1), 14f, muted)
            if (hints.length() == 0) addText(summary, "No visible identifiers; embedded SDKs may be hidden.", 14f, muted)
            for (i in 0 until hints.length()) {
                val item = hints.optJSONObject(i) ?: continue
                addText(summary, item.optString("provider") + " — identifier hint only", 14f, accent)
                val names = item.optJSONArray("packages") ?: continue
                for (j in 0 until names.length()) addText(summary, names.optString(j), 13f, muted)
            }
            if (navigation?.optString("status") != "ok") addText(summary, "Partial scan; see JSON for limits/errors.", 14f, muted)
        }
        navigation?.optJSONArray("packages")?.let { list ->
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                addText(summary, item.optString("package") + " · " + item.optString("metadataStatus"), 15f, text)
            }
        }
        navigation?.optJSONArray("declaredHandlers")?.let { list ->
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val names = item.optJSONArray("packages")
                addText(summary, item.optString("kind") + " · " + item.optString("status") +
                    " · " + (names?.length() ?: 0) + " visible", 14f, muted)
                if (names != null) for (j in 0 until names.length()) addText(summary, names.optString(j), 14f, muted)
            }
        }
        addText(summary, "Permission audit", 16f, accent, true)
        addText(summary, permissions?.optJSONArray("declaredPermissions")?.let { "${it.length()} declared permissions" } ?: "Manifest unavailable", 15f, text)
        addText(summary, "Framework presence", 16f, accent, true)
        val candidates = frameworks?.optJSONArray("candidates")
        if (candidates == null) addText(summary, "Unavailable", 15f, muted)
        else for (i in 0 until candidates.length()) {
            val item = candidates.optJSONObject(i) ?: continue
            addText(summary, item.optString("class") + " — " + item.optString("status"), 14f, muted)
        }
        addText(summary, "Cluster / projection component hints", 16f, accent, true)
        SnapshotTools.objects(navigation?.optJSONArray("packages")).forEach { p ->
            val hits = SnapshotTools.objects(p.optJSONArray("clusterComponentHints"))
            if (hits.isNotEmpty() || p.optBoolean("componentMatchesTruncated")) {
                addText(summary, p.optString("package") + " · " + p.optInt("matchingComponentCount") + " lexical matches", 14f, text)
                hits.take(10).forEach { h -> addText(summary, h.optString("kind") + ": " + h.optString("name"), 14f, muted) }
            }
        }
        r.optJSONObject("snapshotDiff")?.let { d ->
            addText(summary, "Snapshot comparison", 16f, accent, true)
            addText(summary, d.optString("beforeScenario") + " → " + d.optString("afterScenario") + " · " + d.optInt("changeCount") + " changed fields", 15f, text)
            SnapshotTools.objects(d.optJSONArray("changes")).take(12).forEach { addText(summary,it.optString("field"),14f,muted) }
        }
        r.optJSONObject("displayEvents")?.let { e ->
            addText(summary, "Display monitor · " + e.optString("stopReason"), 16f, accent, true)
            addText(summary, (e.optJSONArray("events")?.length() ?: 0).toString() + " callbacks (not proof of content changes)", 14f, muted)
        }
        addText(summary, "Warnings / errors: $errors", 14f, muted)
        status.text = if (errors == 0) "Snapshot captured. Review before exporting." else "Snapshot captured with $errors warning(s). See JSON."
    }

    private fun clearQr() {
        qrPages = emptyList()
        qrIndex = 0
        qrPanel.removeAllViews()
        qrPanel.visibility = View.GONE
    }
    private fun openQr(quick: Boolean) {
        val snapshot = report ?: return
        // Explicit user action; the report may contain platform-supplied identifiers.
        android.app.AlertDialog.Builder(this)
            .setTitle(if (quick) "Quick QR export" else "Offline QR export")
            .setMessage(if (quick) "Compact summary only; omitted details remain in full JSON. Not encrypted. Share only with a trusted device." else "Review raw JSON before sharing. QR pages contain the entire diagnostic report, compressed but not encrypted. Scan only with a trusted local device.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Show QR") { _, _ ->
                try {
                    qrMode = if (quick) "Quick summary" else "Full report"
                    qrPages = ReportQr.pages(if (quick) SnapshotTools.quick(snapshot) else snapshot.toString())
                    qrIndex = 0
                    showQrPage()
                } catch (_: Exception) { clearQr(); status.text = "QR export unavailable. Use Save JSON or photos." }
            }.show()
    }
    private fun showQrPage() {
        if (qrPages.isEmpty()) return
        qrPanel.removeAllViews()
        qrPanel.visibility = View.VISIBLE
        addText(qrPanel, "$qrMode · QR page ${qrIndex + 1} / ${qrPages.size} · " + (report?.optString("scenario") ?: ""), 20f, accent, true)
        addText(qrPanel, "Scan each page with iPhone Shortcuts (Scan QR/Barcode → Copy to Clipboard) or photograph every QR. No link or network needed.", 15f, text)
        val matrix = ReportQr.matrix(qrPages[qrIndex])
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            pixels[y * matrix.width + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
        }
        val bitmap = Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        val qrImage = ImageView(this).apply {
            setImageBitmap(bitmap)
            contentDescription = "Report QR page ${qrIndex + 1} of ${qrPages.size}"
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
        }
        val size = minOf(dp(400), (resources.displayMetrics.widthPixels - dp(96)).coerceAtLeast(dp(120)))
        qrPanel.addView(qrImage, LinearLayout.LayoutParams(size, size))
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        nav.addView(button("Previous") { if (qrIndex > 0) { qrIndex--; showQrPage() } }.apply { isEnabled = qrIndex > 0 }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(button("Next") { if (qrIndex < qrPages.lastIndex) { qrIndex++; showQrPage() } }.apply { isEnabled = qrIndex < qrPages.lastIndex }, LinearLayout.LayoutParams(0, -2, 1f))
        qrPanel.addView(nav)
        qrPanel.addView(button("Close QR") { clearQr() })
    }

    private fun startExport() {
        val snapshot = report ?: return
        pendingExport = snapshot.toString(2)
        try {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "zcluster-v0.2.3-" + rSafeScenario(snapshot.optString("scenario")) + "-" + System.currentTimeMillis() + ".json")
            }, EXPORT_REQUEST)
        } catch (_: Exception) {
            pendingExport = null
            status.text = "Document picker unavailable. Use Copy JSON if supported."
        }
    }
    @Deprecated("Uses platform Activity result for API 28 compatibility without dependencies.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != EXPORT_REQUEST) return
        val snapshot = pendingExport
        pendingExport = null
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null || snapshot == null) {
            status.text = "Export cancelled or no snapshot available."
            return
        }
        if (uri.scheme != "content") {
            status.text = "Unsupported document URI."
            return
        }
        exporting = true
        updateButtons()
        worker.execute {
            val result = runCatching {
                contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(snapshot.toByteArray(Charsets.UTF_8))
                } ?: error("No output stream")
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                exporting = false
                status.text = if (result.isSuccess) "JSON file saved." else
                    "Save failed: " + result.exceptionOrNull()?.javaClass?.simpleName
                updateButtons()
            }
        }
    }
    private fun copyReport() {
        val snapshot = report ?: return
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Z-Cluster diagnostic", snapshot.toString(2)))
            status.text = "JSON copied. Paste into a trusted local destination."
        } catch (_: Exception) { status.text = "Clipboard unavailable in this environment." }
    }
    private fun updateButtons() {
        if (!::scan.isInitialized || !::save.isInitialized || !::copy.isInitialized) return
        scan.isEnabled = foreground && parked.isChecked && !scanning && !exporting
        save.isEnabled = report != null && !scanning && !exporting
        copy.isEnabled = save.isEnabled
        if (::qr.isInitialized) qr.isEnabled = save.isEnabled && foreground
        if (::quickQr.isInitialized) quickQr.isEnabled = save.isEnabled && foreground
        if (::baselineButton.isInitialized) {
            baselineButton.isEnabled = save.isEnabled && foreground
            baselineButton.text = if (baseline == null) "Pin current snapshot (optional)" else "Unpin baseline · use previous snapshot"
        }
        if (::monitorButton.isInitialized) monitorButton.isEnabled = foreground && (monitorManager != null || (parked.isChecked && !scanning && !exporting))
        scenario.isEnabled = !scanning
    }

    private fun recordEvent(kind: String, id: Int) {
        if (!foreground || monitorManager == null || !parked.isChecked) return
        if (events.length() >= 64) { monitorOverflow = true; return }
        events.put(JSONObject().put("kind",kind).put("id",id).put("utc",java.time.Instant.now().toString()))
        status.text = "Display monitor: " + events.length() + " callback(s). Stop or wait 60 seconds, then Run inspection."
    }
    private fun startMonitor() {
        if (!foreground || !parked.isChecked || scanning || exporting || monitorManager != null) return
        val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        try {
            events = JSONArray(); monitorOverflow = false
            monitorStart = java.time.Instant.now().toString(); monitorEnd = null
            monitorManager = dm
            dm.registerDisplayListener(displayListener, mainHandler)
            mainHandler.postDelayed(timeout, 60_000)
            monitorButton.text = "Stop display monitor"
            status.text = "Display monitoring (60 seconds). Remain parked. Connect/disconnect CarPlay from phone if desired."
        } catch (_: Exception) {
            stopMonitor("unavailable")
            status.text = "Display monitor unavailable."
        }
        updateButtons()
    }
    private fun stopMonitor(reason: String) {
        val dm = monitorManager ?: return
        monitorManager = null
        mainHandler.removeCallbacks(timeout)
        try { dm.unregisterDisplayListener(displayListener) } catch (_: Exception) {}
        monitorEnd = java.time.Instant.now().toString()
        monitorReason = reason
        if (::monitorButton.isInitialized) monitorButton.text = "Monitor displays (60s, parked)"
        if (::status.isInitialized) status.text = "Monitor stopped: " + events.length() + " callback(s). Run inspection to include log."
        updateButtons()
    }
    private fun eventReport(): JSONObject? {
        val start = monitorStart ?: return null
        return JSONObject().put("startUtc",start).put("endUtc",monitorEnd ?: JSONObject.NULL)
            .put("stopReason",monitorReason).put("truncated",monitorOverflow).put("events",events)
            .put("interpretation","Foreground Android display callbacks only; not CarPlay state or pixel changes.")
    }

    private fun rSafeScenario(value: String) = value.lowercase(java.util.Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun addText(parent: LinearLayout, value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(5))
            parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    }
    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(panel); cornerRadius = dp(16).toFloat() }
        setPadding(dp(16), dp(14), dp(16), dp(14))
        content.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
    }
    private fun button(title: String, action: () -> Unit) = object : TextView(this) {
        override fun getAccessibilityClassName(): CharSequence = "android.widget.Button"
    }.apply {
        text = title
        textSize = 17f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        minHeight = dp(52)
        maxLines = 2
        fun surface(fill: Int, stroke: Int) = GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(9).toFloat(); setStroke(dp(1), stroke)
        }
        background = StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), surface(Color.rgb(35,45,54), Color.rgb(67,80,91)))
            addState(intArrayOf(android.R.attr.state_pressed), surface(Color.rgb(41,85,79), accent))
            addState(intArrayOf(android.R.attr.state_focused), surface(Color.rgb(25,62,67), accent))
            addState(intArrayOf(), surface(Color.rgb(26,57,61), Color.rgb(96,157,145)))
        }
        setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(Color.rgb(145,157,167), Color.WHITE)))
        setPadding(dp(18), dp(10),dp(18),dp(10))
        isFocusable = true
        isClickable = true
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(5) }
    }
    companion object { private const val EXPORT_REQUEST = 401 }
}
