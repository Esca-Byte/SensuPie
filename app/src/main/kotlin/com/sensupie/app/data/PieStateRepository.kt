package com.sensupie.app.data

import android.Manifest
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.app.NotificationManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import com.sensupie.app.controls.PieActionExecutor
import com.sensupie.app.overlay.PieAccessibilityService
import com.sensupie.app.reliability.KeepAliveService
import com.sensupie.app.reliability.WatchdogJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isGame: Boolean,
)

data class CalendarEventInfo(
    val id: Long,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val allDay: Boolean,
    val location: String = "",
)

data class NowPlayingState(
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val packageName: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val artBitmap: Bitmap? = null,
)

data class SwipeStats(
    val dayKey: String = "",
    val todaySwipes: Int = 0,
    val totalSwipes: Int = 0,
    val sliceCounts: Map<String, Int> = emptyMap(),
) {
    fun topSliceLabel(): String? = sliceCounts.maxByOrNull { it.value }?.key
}

data class RuntimeStatus(
    val serviceConnected: Boolean = false,
    val serviceConnectedSinceMs: Long = 0L,
    val currentForegroundPackage: String = "",
    val recentPackages: List<String> = emptyList(),
    val handlesHiddenUntilMs: Long = 0L,
    val keyboardHeightPx: Int = 0,
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val notificationCount: Int = 0,
    val logs: List<ReliabilityLogEntry> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val awaitingAccessibilityReturn: Boolean = false,
    val swipeStats: SwipeStats = SwipeStats(),
)

object PieStateRepository {
    private const val PREFS_NAME = "sensu_pie_prefs"
    private const val KEY_SETTINGS_JSON = "settings_json_v5"
    private const val KEY_LOGS_JSON = "reliability_logs_json"
    private const val KEY_STATS_JSON = "swipe_stats_json_v1"

    private lateinit var appContext: Context
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val iconCache = object : LruCache<String, Bitmap>(80) {}

    private val _settings = MutableStateFlow(SensuSettings())
    val settings: StateFlow<SensuSettings> = _settings.asStateFlow()

    private val _runtime = MutableStateFlow(RuntimeStatus())
    val runtime: StateFlow<RuntimeStatus> = _runtime.asStateFlow()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawSettings = prefs.getString(KEY_SETTINGS_JSON, null)
        if (!rawSettings.isNullOrBlank()) {
            runCatching {
                _settings.value = SensuSettings.fromJson(JSONObject(rawSettings))
            }
        } else {
            val v4 = prefs.getString("settings_json_v4", null)
            if (!v4.isNullOrBlank()) {
                runCatching {
                    val parsed = SensuSettings.fromJson(JSONObject(v4))
                    val upgraded = parsed.copy(
                        hapticsEnabled = true,
                        soundPack = if (parsed.soundPack == SoundPack.OFF) SoundPack.MATERIAL else parsed.soundPack,
                    )
                    _settings.value = upgraded
                    persistSettings(upgraded)
                }
            } else {
                val legacy = prefs.getString("settings_json_v3", null) ?: prefs.getString("settings_json_v2", null) ?: prefs.getString("settings_json", null)
                if (!legacy.isNullOrBlank()) {
                    runCatching {
                        val migrated = SensuSettings.fromJson(JSONObject(legacy)).let { s ->
                            s.copy(
                                pieRadiusDp = 154,
                                sliderBandThicknessDp = 26,
                                cornerRoundnessDp = 14, outlineWidthDp = 0f, centerHolePercent = 36,
                                hapticsEnabled = true,
                                soundPack = if (s.soundPack == SoundPack.OFF) SoundPack.MATERIAL else s.soundPack,
                            )
                        }
                        _settings.value = migrated
                        persistSettings(migrated)
                    }
                }
            }
        }
        PieActionExecutor.initAudioAndHaptics(appContext)
        val rawLogs = prefs.getString(KEY_LOGS_JSON, null)
        val savedLogs = if (!rawLogs.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawLogs)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(ReliabilityLogEntry.fromJson(it)) }
                    }
                }
            }.getOrDefault(emptyList())
        } else emptyList()

        val exitLogs = collectHistoricalExitLogs(appContext)
        val loadedStats = loadSwipeStats(prefs)
        _runtime.value = _runtime.value.copy(
            logs = (savedLogs + exitLogs).distinctBy { "${it.timestampMs / 1000}_${it.title}" }
                .sortedByDescending { it.timestampMs }
                .take(60),
            swipeStats = loadedStats,
        )

        refreshInstalledAppsAsync()
        syncKeepAliveAndJobs(_settings.value)
    }

    private fun collectHistoricalExitLogs(context: Context): List<ReliabilityLogEntry> {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.getHistoricalProcessExitReasons(context.packageName, 0, 10).map { info ->
                val reasonTitle = when (info.reason) {
                    ApplicationExitInfo.REASON_USER_REQUESTED -> "Force-stopped or swiped away"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "Closed by Android to free memory"
                    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Closed for using too much battery"
                    ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "Crashed"
                    ApplicationExitInfo.REASON_ANR -> "Stopped responding"
                    ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "Restarted after a permission change"
                    ApplicationExitInfo.REASON_FREEZER -> "Closed while frozen"
                    else -> "Closed by the system"
                }
                ReliabilityLogEntry(
                    timestampMs = info.timestamp,
                    title = reasonTitle,
                    detail = info.description ?: "System process exit (${info.reason})",
                )
            }
        }.getOrDefault(emptyList())
    }

    fun getAppIconBitmap(packageName: String): Bitmap? {
        if (packageName.isBlank() || !::appContext.isInitialized) return null
        iconCache.get(packageName)?.let { return it }
        return runCatching {
            val drawable = appContext.packageManager.getApplicationIcon(packageName)
            val size = 96
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            iconCache.put(packageName, bmp)
            bmp
        }.getOrNull()
    }

    fun markAwaitingAccessibilityReturn(awaiting: Boolean) {
        _runtime.value = _runtime.value.copy(awaitingAccessibilityReturn = awaiting)
    }

    fun updateKeyboardHeight(px: Int) {
        if (_runtime.value.keyboardHeightPx != px) {
            _runtime.value = _runtime.value.copy(keyboardHeightPx = px)
        }
    }

    fun updateSettings(transform: (SensuSettings) -> SensuSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        persistSettings(next)
        syncKeepAliveAndJobs(next)
    }

    private fun persistSettings(state: SensuSettings) {
        if (!::appContext.isInitialized) return
        val json = state.toJson().toString()
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SETTINGS_JSON, json)
            .apply()
    }

    private fun syncKeepAliveAndJobs(state: SensuSettings) {
        if (!::appContext.isInitialized) return
        runCatching {
            val intent = Intent(appContext, KeepAliveService::class.java)
            if (state.keepAliveForegroundService) {
                appContext.startForegroundService(intent)
            } else {
                appContext.stopService(intent)
            }
            WatchdogJob.schedule(appContext)
        }
    }

    fun addLog(title: String, detail: String) {
        val entry = ReliabilityLogEntry(System.currentTimeMillis(), title, detail)
        val nextLogs = (listOf(entry) + _runtime.value.logs).take(60)
        _runtime.value = _runtime.value.copy(logs = nextLogs)
        if (::appContext.isInitialized) {
            val arr = JSONArray().apply { nextLogs.forEach { put(it.toJson()) } }
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LOGS_JSON, arr.toString())
                .apply()
        }
    }

    fun onServiceConnected(): Boolean {
        val shouldReturn = _runtime.value.awaitingAccessibilityReturn
        _runtime.value = _runtime.value.copy(
            serviceConnected = true,
            serviceConnectedSinceMs = System.currentTimeMillis(),
            awaitingAccessibilityReturn = false,
        )
        addLog("Accessibility service turned on", "Edge handles ready")
        return shouldReturn
    }

    fun onServiceDisconnected() {
        _runtime.value = _runtime.value.copy(
            serviceConnected = false,
            serviceConnectedSinceMs = 0L,
        )
        addLog("Accessibility service turned off", "Overlay stopped")
    }

    fun onForegroundPackageChanged(pkg: String) {
        if (pkg.isBlank() || pkg == "com.android.systemui") return
        val cur = _runtime.value
        val myPkg = if (::appContext.isInitialized) appContext.packageName else "com.sensupie.app"
        val nextRecents = if (pkg != myPkg) {
            (listOf(pkg) + cur.recentPackages.filter { it != pkg }).take(8)
        } else {
            cur.recentPackages
        }
        _runtime.value = cur.copy(
            currentForegroundPackage = pkg,
            recentPackages = nextRecents,
        )
    }

    fun hideHandlesTemporarily(durationMs: Long = 60_000L) {
        _runtime.value = _runtime.value.copy(
            handlesHiddenUntilMs = System.currentTimeMillis() + durationMs,
        )
    }

    fun clearTemporaryHandleHide() {
        if (_runtime.value.handlesHiddenUntilMs != 0L) {
            _runtime.value = _runtime.value.copy(handlesHiddenUntilMs = 0L)
        }
    }

    fun exportSettingsJson(): String = _settings.value.toJson().toString(2)

    fun importSettingsJson(raw: String): Result<SensuSettings> = runCatching {
        val obj = JSONObject(raw.trim())
        val parsed = SensuSettings.fromJson(obj).copy(onboardingCompleted = true)
        _settings.value = parsed
        persistSettings(parsed)
        syncKeepAliveAndJobs(parsed)
        addLog("Backup imported", "Restored Sensu configuration from JSON")
        parsed
    }

    fun resetSettingsToDefaults() {
        val fresh = SensuSettings(onboardingCompleted = true)
        _settings.value = fresh
        persistSettings(fresh)
        syncKeepAliveAndJobs(fresh)
        addLog("Settings reset", "Restored default Sensu configuration")
    }

    private fun currentDayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun loadSwipeStats(prefs: android.content.SharedPreferences): SwipeStats {
        val today = currentDayKey()
        val raw = prefs.getString(KEY_STATS_JSON, null) ?: return SwipeStats(dayKey = today)
        return runCatching {
            val obj = JSONObject(raw)
            val savedDay = obj.optString("dayKey", today)
            val total = obj.optInt("totalSwipes", 0)
            if (savedDay != today) {
                SwipeStats(dayKey = today, todaySwipes = 0, totalSwipes = total)
            } else {
                val countsObj = obj.optJSONObject("sliceCounts")
                val map = buildMap {
                    if (countsObj != null) {
                        val keys = countsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            put(k, countsObj.optInt(k, 0))
                        }
                    }
                }
                SwipeStats(
                    dayKey = today,
                    todaySwipes = obj.optInt("todaySwipes", 0),
                    totalSwipes = total,
                    sliceCounts = map,
                )
            }
        }.getOrDefault(SwipeStats(dayKey = today))
    }

    fun recordSwipeAction(label: String) {
        val today = currentDayKey()
        val cur = _runtime.value.swipeStats
        val baseCounts = if (cur.dayKey == today) cur.sliceCounts else emptyMap()
        val baseToday = if (cur.dayKey == today) cur.todaySwipes else 0
        val cleanLabel = label.trim().ifBlank { "Action" }
        val nextCounts = baseCounts.toMutableMap().apply {
            put(cleanLabel, (this[cleanLabel] ?: 0) + 1)
        }
        val next = SwipeStats(
            dayKey = today,
            todaySwipes = baseToday + 1,
            totalSwipes = cur.totalSwipes + 1,
            sliceCounts = nextCounts,
        )
        _runtime.value = _runtime.value.copy(swipeStats = next)
        persistSwipeStats(next)
    }

    fun resetSwipeStats() {
        val fresh = SwipeStats(dayKey = currentDayKey())
        _runtime.value = _runtime.value.copy(swipeStats = fresh)
        persistSwipeStats(fresh)
    }

    private fun persistSwipeStats(stats: SwipeStats) {
        if (!::appContext.isInitialized) return
        val countsObj = JSONObject().apply {
            stats.sliceCounts.forEach { (k, v) -> put(k, v) }
        }
        val obj = JSONObject().apply {
            put("dayKey", stats.dayKey)
            put("todaySwipes", stats.todaySwipes)
            put("totalSwipes", stats.totalSwipes)
            put("sliceCounts", countsObj)
        }
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATS_JSON, obj.toString())
            .apply()
    }

    fun updateNowPlaying(state: NowPlayingState, activeNotifications: Int) {
        _runtime.value = _runtime.value.copy(
            nowPlaying = state,
            notificationCount = activeNotifications,
        )
    }

    fun refreshInstalledAppsAsync() {
        if (!::appContext.isInitialized) return
        ioScope.launch {
            val pm = appContext.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            val apps = resolveInfos.mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == appContext.packageName) return@mapNotNull null
                val label = ri.loadLabel(pm).toString().ifBlank { pkg }
                val appInfo = ri.activityInfo?.applicationInfo
                val isGame = appInfo != null && appInfo.category == ApplicationInfo.CATEGORY_GAME
                InstalledAppInfo(pkg, label, isGame)
            }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }

            _runtime.value = _runtime.value.copy(installedApps = apps)

            // Auto-populate default "Apps" ring with 5 real installed apps on first load (like Sensu!)
            val curSettings = _settings.value
            val appsRing = curSettings.customRings.firstOrNull { it.id == SensuSettings.DEFAULT_APPS_RING_ID }
            if (appsRing != null && !appsRing.autoSeeded && apps.isNotEmpty()) {
                val preferredKeywords = listOf("dialer", "phone", "messaging", "mms", "chrome", "browser", "maps", "camera", "youtube", "whatsapp", "settings")
                val picked = mutableListOf<InstalledAppInfo>()
                for (kw in preferredKeywords) {
                    val match = apps.firstOrNull {
                        it !in picked && (it.packageName.contains(kw, true) || it.label.contains(kw, true))
                    }
                    if (match != null) picked.add(match)
                    if (picked.size == 5) break
                }
                for (fallback in apps) {
                    if (picked.size >= 5) break
                    if (fallback !in picked) picked.add(fallback)
                }
                if (picked.isNotEmpty()) {
                    picked.forEach { getAppIconBitmap(it.packageName) }
                    val seededItems = picked.map { app ->
                        PieSliceItem(
                            kind = PieItemKind.APP,
                            packageName = app.packageName,
                            customLabel = app.label,
                        )
                    }
                    updateSettings { s ->
                        s.copy(
                            customRings = s.customRings.map { r ->
                                if (r.id == SensuSettings.DEFAULT_APPS_RING_ID) {
                                    r.copy(autoSeeded = true, items = seededItems)
                                } else r
                            }
                        )
                    }
                }
            }
        }
    }

    // Permission checks
    fun isAccessibilityEnabled(context: Context): Boolean {
        if (_runtime.value.serviceConnected) return true
        val expected = ComponentName(context, PieAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun hasDndAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun hasNotificationListenerAccess(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(context.packageName)
    }

    fun hasCalendarPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun hasWriteSecureSettings(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isShizukuInstalled(context: Context): Boolean =
        runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)

    fun queryRemainingTodayEvents(context: Context): List<CalendarEventInfo> {
        if (!hasCalendarPermission(context)) return emptyList()
        return runCatching {
            val now = System.currentTimeMillis()
            val endWindow = now + 48L * 60L * 60L * 1000L
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            android.content.ContentUris.appendId(builder, now)
            android.content.ContentUris.appendId(builder, endWindow)
            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            val list = mutableListOf<CalendarEventInfo>()
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext() && list.size < 6) {
                    list.add(
                        CalendarEventInfo(
                            id = cursor.getLong(0),
                            title = cursor.getString(1)?.ifBlank { "No title" } ?: "No title",
                            startMs = cursor.getLong(2),
                            endMs = cursor.getLong(3),
                            allDay = cursor.getInt(4) == 1,
                            location = cursor.getString(5).orEmpty(),
                        )
                    )
                }
            }
            list
        }.getOrDefault(emptyList())
    }
}
