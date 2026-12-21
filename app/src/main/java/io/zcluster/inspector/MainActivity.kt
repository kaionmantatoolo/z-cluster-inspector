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
import android.os.Bundle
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
    private lateinit var scan: Button
    private lateinit var save: Button
    private lateinit var copy: Button
    private lateinit var qr: Button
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
        addText(content, "HK RHD Edition • 0.2.1", 16f, muted)
        addText(content, "Zeekr 7X / OS 2.1.2 · Read-only diagnostics", 15f, muted)
        val controls = card()
        addText(controls, "Capture setup", 20f, text, true)
        parked = CheckBox(this).apply {
            text = "I am safely parked in P and will remain stationary."
            setTextColor(this@MainActivity.text)
            textSize = 16f
            setOnCheckedChangeListener { _, _ -> updateButtons() }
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
        status = addText(controls, "Ready. No data accessed yet.", 15f, accent)
        val output = card()
        addText(output, "Report export", 20f, text, true)
        addText(output, "Review locally before sharing. No network permission; your chosen document provider may sync the exported file.", 14f, muted)
        save = button("Save JSON file") { startExport() }
        copy = button("Copy JSON") { copyReport() }
        output.addView(save)
        output.addView(copy)
        qr = button("Show offline QR report") { openQr() }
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
        val toggle = Button(this).apply {
            text = "Show raw JSON"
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
        parked.isChecked = false
        if (::qrPanel.isInitialized) clearQr()
        updateButtons()
        super.onPause()
    }
    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("scenario", scenario.selectedItemPosition)
        // Bound saved-state size; no persistent background history.
        report?.toString()?.takeIf { it.length <= 100_000 }?.let { outState.putString("report", it) }
        pendingExport?.takeIf { it.length <= 100_000 }?.let { outState.putString("pendingExport", it) }
    }

    private fun runScan() {
        if (!foreground || !parked.isChecked || scanning) return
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
            val result = runCatching { Inspector(applicationContext).scan(selected) }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                scanning = false
                result.onSuccess { report = it; renderReport() }
                    .onFailure {
                        status.text = "Inspection failed: " + it.javaClass.simpleName
                        summary.removeAllViews()
                        addText(summary, "No report collected.", 15f, muted)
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
        addText(summary, "Warnings / errors: $errors", 14f, muted)
        status.text = if (errors == 0) "Snapshot captured. Review before exporting." else "Snapshot captured with $errors warning(s). See JSON."
    }

    private fun clearQr() {
        qrPages = emptyList()
        qrIndex = 0
        qrPanel.removeAllViews()
        qrPanel.visibility = View.GONE
    }
    private fun openQr() {
        val snapshot = report ?: return
        // Explicit user action; the report may contain platform-supplied identifiers.
        android.app.AlertDialog.Builder(this)
            .setTitle("Offline QR export")
            .setMessage("Review raw JSON before sharing. QR pages contain the entire diagnostic report, compressed but not encrypted. Scan only with a trusted local device.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Show QR") { _, _ ->
                try {
                    qrPages = ReportQr.pages(snapshot.toString())
                    qrIndex = 0
                    showQrPage()
                } catch (_: Exception) { clearQr(); status.text = "QR export unavailable. Use Save JSON or photos." }
            }.show()
    }
    private fun showQrPage() {
        if (qrPages.isEmpty()) return
        qrPanel.removeAllViews()
        qrPanel.visibility = View.VISIBLE
        addText(qrPanel, "QR page ${qrIndex + 1} / ${qrPages.size} · " + (report?.optString("scenario") ?: ""), 20f, accent, true)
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
                putExtra(Intent.EXTRA_TITLE, "zcluster-v0.2.1-" + rSafeScenario(snapshot.optString("scenario")) + "-" + System.currentTimeMillis() + ".json")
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
        scenario.isEnabled = !scanning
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
    private fun button(title: String, action: () -> Unit) = Button(this).apply {
        text = title; isAllCaps = false; textSize = 16f
        minHeight = dp(48); setOnClickListener { action() }
    }
    companion object { private const val EXPORT_REQUEST = 401 }
}
