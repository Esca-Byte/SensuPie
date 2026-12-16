package com.sensupie.app.controls

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.app.SearchManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import com.sensupie.app.data.HapticStrength
import com.sensupie.app.data.PieActionId
import com.sensupie.app.data.PieItemKind
import com.sensupie.app.data.PieSliceItem
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.data.SliderKind
import com.sensupie.app.data.SoundPack
import com.sensupie.app.overlay.PieAccessibilityService
import com.sensupie.app.ui.panels.BluetoothPanelActivity
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object PieActionExecutor {
    private var torchEnabled = false
    private var torchLevelFraction = 0f
    private var torchCallbackRegistered = false
    private var previousScreenTimeoutMs = 60_000
    private var lastSliderTickMs = 0L
    private var lastToggleSnapshotMs = 0L
    private val toggleStateCache = HashMap<PieActionId, Boolean?>()

    @Volatile
    private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<SoundPack, Int>()
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()
    @Volatile
    private var pendingPlayRequest: Pair<Int, Float>? = null
    @Volatile
    private var soundInitStarted = false
    private val mainHandler = Handler(Looper.getMainLooper())

    fun initAudioAndHaptics(context: Context) {
        ensureTorchCallback(context)
        ensureSoundPoolLoaded(context.applicationContext)
    }

    private fun ensureSoundPoolLoaded(appCtx: Context) {
        if (soundInitStarted && soundPool != null) return
        synchronized(this) {
            if (soundInitStarted && soundPool != null) return
            soundInitStarted = true
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build()
            sp.setOnLoadCompleteListener { pool, sampleId, status ->
                if (status == 0) {
                    loadedSampleIds.add(sampleId)
                    val pending = pendingPlayRequest
                    if (pending != null && pending.first == sampleId) {
                        pendingPlayRequest = null
                        pool.play(sampleId, 0.72f, 0.72f, 1, 0, pending.second.coerceIn(0.6f, 1.8f))
                    }
                }
            }
            soundPool = sp

            thread(name = "sensu-sfx-init", isDaemon = true) {
                runCatching {
                    val dir = File(appCtx.cacheDir, "sensu_sfx_v3").apply { mkdirs() }
                    for (pack in SoundPack.entries) {
                        if (pack == SoundPack.OFF) continue
                        val wavFile = File(dir, "pack_${pack.name.lowercase()}.wav")
                        if (!wavFile.exists() || wavFile.length() < 200L) {
                            wavFile.writeBytes(synthesizePackWav(pack))
                        }
                        val id = sp.load(wavFile.absolutePath, 1)
                        soundIds[pack] = id
                    }
                }
            }
        }
    }

    private fun synthesizePackWav(pack: SoundPack): ByteArray {
        val sampleRate = 44100
        val durationMs = 95
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            // Smooth 1.2ms attack ramp to prevent speaker pop
            val attack = (t / 0.0012).coerceAtMost(1.0)
            val raw: Double = when (pack) {
                SoundPack.MATERIAL -> {
                    // M3 Expressive warm pitch-drop pop
                    val sweepPhase = 2.0 * PI * (480.0 * t + 210.0 * (1.0 - exp(-t * 95.0)) / 95.0)
                    (sin(sweepPhase) * 0.78 + sin(sweepPhase * 2.0) * 0.22) * exp(-t * 68.0)
                }
                SoundPack.GLASS -> {
                    // Crystalline multi-partial bell ping
                    (sin(2.0 * PI * 1340.0 * t) * 0.62 +
                        sin(2.0 * PI * 2790.0 * t) * 0.26 * exp(-t * 85.0) +
                        sin(2.0 * PI * 4180.0 * t) * 0.12 * exp(-t * 130.0)) * exp(-t * 46.0)
                }
                SoundPack.CLAY -> {
                    // Soft earthen ceramic tap
                    (sin(2.0 * PI * 320.0 * t) * 0.82 + sin(2.0 * PI * 690.0 * t) * 0.24 * exp(-t * 120.0)) * exp(-t * 78.0)
                }
                SoundPack.KEYS -> {
                    // Crisp tactile mechanical switch click + PBT thock
                    val click = sin(2.0 * PI * 2150.0 * t) * exp(-t * 280.0) * 0.55
                    val thock = sin(2.0 * PI * 430.0 * t) * exp(-t * 88.0) * 0.68
                    click + thock
                }
                SoundPack.NOIR -> {
                    // Precision damped camera shutter tick
                    val snap = sin(2.0 * PI * 1120.0 * t) * exp(-t * 240.0) * 0.62
                    val body = sin(2.0 * PI * 265.0 * t) * exp(-t * 110.0) * 0.58
                    snap + body
                }
                SoundPack.PEBBLE -> {
                    // Smooth river-stone clack
                    (sin(2.0 * PI * 820.0 * t) * 0.65 + sin(2.0 * PI * 1290.0 * t) * 0.35) * exp(-t * 96.0)
                }
                SoundPack.TILE -> {
                    // Glazed porcelain snap
                    (sin(2.0 * PI * 1080.0 * t) * 0.64 + sin(2.0 * PI * 1840.0 * t) * 0.36 * exp(-t * 90.0)) * exp(-t * 74.0)
                }
                SoundPack.WOOD -> {
                    // Warm rosewood marimba tap (1 : 3.98 woody harmonic)
                    (sin(2.0 * PI * 440.0 * t) * 0.74 + sin(2.0 * PI * 1750.0 * t) * 0.28 * exp(-t * 135.0)) * exp(-t * 64.0)
                }
                SoundPack.OFF -> 0.0
            }
            val v = (raw * attack * 0.82 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            pcm[i] = v
        }

        val dataBytes = pcm.size * 2
        val out = ByteArrayOutputStream(44 + dataBytes)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }
        out.write(header.array())
        val pcmBuf = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) pcmBuf.putShort(s)
        out.write(pcmBuf.array())
        return out.toByteArray()
    }

    private fun ensureTorchCallback(context: Context) {
        if (torchCallbackRegistered) return
        torchCallbackRegistered = true
        runCatching {
            val cm = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                        torchEnabled = enabled
                        if (!enabled) torchLevelFraction = 0f
                        else if (torchLevelFraction <= 0f) torchLevelFraction = 1f
                        toggleStateCache[PieActionId.FLASHLIGHT] = enabled
                    }

                    override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            runCatching {
                                val max = cm.getCameraCharacteristics(cameraId)
                                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                                if (max > 1) {
                                    torchLevelFraction = (newStrengthLevel.toFloat() / max).coerceIn(0f, 1f)
                                }
                            }
                        }
                    }
                },
                null,
            )
        }
    }

    /**
     * Fast cached live-state query for stateful toggle slices (refreshed at most once every 350ms so 120Hz Canvas draw stays zero-jank).
     * Returns true = ON, false = OFF, null = non-stateful action.
     */
    fun isSliceToggleActive(context: Context, slice: PieSliceItem): Boolean? {
        if (slice.kind != PieItemKind.ACTION) return null
        ensureTorchCallback(context)
        val now = System.currentTimeMillis()
        if (now - lastToggleSnapshotMs > 350L) {
            lastToggleSnapshotMs = now
            toggleStateCache.clear()
        }
        if (toggleStateCache.containsKey(slice.actionId)) {
            return toggleStateCache[slice.actionId]
        }
        val computed: Boolean? = runCatching {
            when (slice.actionId) {
                PieActionId.FLASHLIGHT -> torchEnabled
                PieActionId.BLUETOOTH_SETTINGS, PieActionId.BLUETOOTH_PAGE -> {
                    val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    bm?.adapter?.isEnabled == true
                }
                PieActionId.WIFI_PANEL, PieActionId.WIFI_SETTINGS -> {
                    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                }
                PieActionId.MOBILE_DATA -> {
                    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
                }
                PieActionId.AUTO_ROTATE -> Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                PieActionId.ADAPTIVE_BRIGHTNESS -> Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == 1
                PieActionId.DO_NOT_DISTURB -> {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                }
                PieActionId.DARK_THEME -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                PieActionId.LOCATION_SETTINGS -> {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    lm?.isLocationEnabled == true
                }
                PieActionId.BATTERY_SAVER -> {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    pm?.isPowerSaveMode == true
                }
                PieActionId.KEEP_AWAKE -> Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000) >= 10 * 60 * 1000
                PieActionId.NIGHT_LIGHT -> Settings.Secure.getInt(context.contentResolver, "night_display_activated", 0) == 1
                PieActionId.COLOR_INVERSION -> Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED, 0) == 1
                PieActionId.EXTRA_DIM -> Settings.Secure.getInt(context.contentResolver, "reduce_bright_colors_activated", 0) == 1
                else -> null
            }
        }.getOrNull()
        toggleStateCache[slice.actionId] = computed
        return computed
    }

    fun performHaptic(
        context: Context,
        strength: HapticStrength,
        heavy: Boolean = false,
        view: View? = null,
    ) {
        if (strength == HapticStrength.OFF) return
        var vibrated = false
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (vibrator.hasVibrator()) {
                val hasAmp = vibrator.hasAmplitudeControl()
                val durationMs = when {
                    heavy -> 38L
                    strength == HapticStrength.LIGHT -> 11L
                    strength == HapticStrength.MEDIUM -> 20L
                    else -> 32L
                }
                val amp = if (!hasAmp) {
                    VibrationEffect.DEFAULT_AMPLITUDE
                } else {
                    when {
                        heavy -> 255
                        strength == HapticStrength.LIGHT -> 105
                        strength == HapticStrength.MEDIUM -> 180
                        else -> 255
                    }
                }
                val effect = VibrationEffect.createOneShot(durationMs, amp)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val vAttrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
                        .build()
                    vibrator.vibrate(effect, vAttrs)
                } else {
                    @Suppress("DEPRECATION")
                    val aAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(effect, aAttrs)
                }
                vibrated = true
            }
        }
        if (!vibrated && view != null) {
            runCatching {
                val fb = when {
                    heavy -> HapticFeedbackConstants.LONG_PRESS
                    strength == HapticStrength.LIGHT -> HapticFeedbackConstants.CLOCK_TICK
                    else -> HapticFeedbackConstants.KEYBOARD_TAP
                }
                @Suppress("DEPRECATION")
                view.performHapticFeedback(fb, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
            }
        }
    }

    fun performThrottledSliderTick(context: Context, strength: HapticStrength, view: View? = null) {
        if (strength == HapticStrength.OFF) return
        val now = System.currentTimeMillis()
        if (now - lastSliderTickMs < 45L) return
        lastSliderTickMs = now
        performHaptic(context, HapticStrength.LIGHT, heavy = false, view = view)
    }

    fun playFeedbackSound(soundPack: SoundPack, pitchMultiplier: Float = 1.0f, context: Context? = null) {
        if (soundPack == SoundPack.OFF) return
        if (context != null) ensureSoundPoolLoaded(context.applicationContext)
        val sp = soundPool ?: return
        val sampleId = soundIds[soundPack] ?: return
        val rate = pitchMultiplier.coerceIn(0.65f, 1.65f)
        if (sampleId in loadedSampleIds) {
            sp.play(sampleId, 0.68f, 0.68f, 1, 0, rate)
        } else {
            pendingPlayRequest = sampleId to rate
        }
    }

    fun playSoundPackPreview(context: Context, soundPack: SoundPack) {
        if (soundPack == SoundPack.OFF) return
        ensureSoundPoolLoaded(context.applicationContext)
        playFeedbackSound(soundPack, 0.94f, context)
        mainHandler.postDelayed({ playFeedbackSound(soundPack, 1.08f, context) }, 95L)
        mainHandler.postDelayed({ playFeedbackSound(soundPack, 1.24f, context) }, 195L)
    }

    fun getSliderNormalizedLevel(context: Context, kind: SliderKind): Float {
        return runCatching {
            when (kind) {
                SliderKind.OFF -> 0f
                SliderKind.BRIGHTNESS -> {
                    val b = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                    // Perceptual square-root curve matching Android's system brightness slider
                    sqrt((b.coerceIn(1, 255) / 255f)).coerceIn(0f, 1f)
                }
                SliderKind.MEDIA_VOLUME -> getStreamFraction(context, AudioManager.STREAM_MUSIC)
                SliderKind.RING_VOLUME -> getStreamFraction(context, AudioManager.STREAM_RING)
                SliderKind.ALARM_VOLUME -> getStreamFraction(context, AudioManager.STREAM_ALARM)
                SliderKind.FLASHLIGHT -> if (torchEnabled) torchLevelFraction.coerceIn(0.1f, 1f) else 0f
                SliderKind.MEDIA_SEEK -> {
                    val np = PieStateRepository.runtime.value.nowPlaying
                    if (np.durationMs > 0L) (np.positionMs.toFloat() / np.durationMs).coerceIn(0f, 1f) else 0.35f
                }
                SliderKind.NOTIFICATION_VOLUME -> getStreamFraction(context, AudioManager.STREAM_NOTIFICATION)
            }
        }.getOrDefault(0.5f)
    }

    fun applySliderNormalizedLevel(context: Context, kind: SliderKind, level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        runCatching {
            when (kind) {
                SliderKind.OFF -> Unit
                SliderKind.BRIGHTNESS -> {
                    if (Settings.System.canWrite(context)) {
                        // Works smoothly even when Adaptive Brightness is enabled
                        val raw = (clamped.pow(2f) * 255f).toInt().coerceIn(1, 255)
                        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, raw)
                    }
                }
                SliderKind.MEDIA_VOLUME -> setStreamFraction(context, AudioManager.STREAM_MUSIC, clamped)
                SliderKind.RING_VOLUME -> setStreamFraction(context, AudioManager.STREAM_RING, clamped)
                SliderKind.ALARM_VOLUME -> setStreamFraction(context, AudioManager.STREAM_ALARM, clamped)
                SliderKind.FLASHLIGHT -> setTorchStrength(context, clamped)
                SliderKind.MEDIA_SEEK -> NotificationClearer.seekToFraction(clamped)
                SliderKind.NOTIFICATION_VOLUME -> setStreamFraction(context, AudioManager.STREAM_NOTIFICATION, clamped)
            }
        }
    }

    private fun getStreamFraction(context: Context, stream: Int): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val cur = am.getStreamVolume(stream)
        return (cur.toFloat() / max).coerceIn(0f, 1f)
    }

    private fun setStreamFraction(context: Context, stream: Int, fraction: Float) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val target = (fraction * max).toInt().coerceIn(0, max)
        am.setStreamVolume(stream, target, 0)
    }

    fun executeSlice(context: Context, item: PieSliceItem, service: PieAccessibilityService?) {
        when (item.kind) {
            PieItemKind.APP -> launchPackage(context, item.packageName)
            PieItemKind.URL_SHORTCUT -> openUrl(context, item.url)
            PieItemKind.APP_SHORTCUT -> {
                runCatching {
                    val intent = Intent.parseUri(item.shortcutIntentUri, Intent.URI_INTENT_SCHEME).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }
            PieItemKind.ACTION -> executeAction(context, item.actionId, item.url, service)
            PieItemKind.MODULE -> {
                if (item.moduleKind == com.sensupie.app.data.SmartModuleKind.NOW_PLAYING) {
                    val pkg = PieStateRepository.runtime.value.nowPlaying.packageName
                    if (pkg.isNotBlank()) launchPackage(context, pkg)
                }
            }
            PieItemKind.RING -> Unit
        }
    }

    fun launchPackage(context: Context, packageName: String) {
        if (packageName.isBlank()) return
        runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent != null) context.startActivity(intent)
        }
    }

    fun openCalendarEvent(context: Context, eventId: Long) {
        runCatching {
            val uri = android.content.ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun createNewCalendarEvent(context: Context) {
        runCatching {
            val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private fun openUrl(context: Context, rawUrl: String) {
        val normalized = when {
            rawUrl.isBlank() -> "https://www.google.com"
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
            else -> "https://$rawUrl"
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun executeAction(
        context: Context,
        action: PieActionId,
        customUrl: String,
        service: PieAccessibilityService?,
    ) {
        val fgPkg = PieStateRepository.runtime.value.currentForegroundPackage
        when (action) {
            PieActionId.BACK -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            PieActionId.HOME, PieActionId.CLOSE_APP -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            PieActionId.RECENTS, PieActionId.CLEAR_RECENT_APPS -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            PieActionId.PREVIOUS_APP -> {
                val recents = PieStateRepository.runtime.value.recentPackages
                val target = recents.firstOrNull { it != fgPkg } ?: recents.firstOrNull()
                if (target != null) launchPackage(context, target)
                else service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            }
            PieActionId.NOTIFICATIONS -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            PieActionId.QUICK_SETTINGS -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            PieActionId.CLOSE_PANEL -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            PieActionId.SPLIT_SCREEN -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            PieActionId.ALL_APPS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_ACCESSIBILITY_ALL_APPS)
                } else {
                    service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                }
            }
            PieActionId.ASSISTANT -> startSafeIntent(context, Intent(Intent.ACTION_VOICE_COMMAND))
            PieActionId.WEB_SEARCH -> startSafeIntent(context, Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, ""))
            PieActionId.OPEN_URL -> openUrl(context, customUrl)

            PieActionId.SCREENSHOT -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            PieActionId.LOCK_SCREEN -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            PieActionId.POWER_MENU -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            PieActionId.FLASHLIGHT -> setTorch(context, !torchEnabled)
            PieActionId.WIFI_PANEL -> startSafeIntent(context, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            PieActionId.WIFI_SETTINGS -> startSafeIntent(context, Intent(Settings.ACTION_WIFI_SETTINGS))
            PieActionId.BLUETOOTH_SETTINGS -> {
                startSafeIntent(
                    context,
                    Intent(context, BluetoothPanelActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
            PieActionId.BLUETOOTH_PAGE -> startSafeIntent(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            PieActionId.MOBILE_DATA -> startSafeIntent(context, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
            PieActionId.HOTSPOT_SETTINGS -> startSafeIntent(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
            PieActionId.LOCATION_SETTINGS -> startSafeIntent(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            PieActionId.NFC_PANEL -> startSafeIntent(context, Intent(Settings.Panel.ACTION_NFC))
            PieActionId.AIRPLANE_MODE -> startSafeIntent(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))

            PieActionId.AUTO_ROTATE -> toggleSystemInt(context, Settings.System.ACCELEROMETER_ROTATION, Settings.ACTION_DISPLAY_SETTINGS)
            PieActionId.ROTATE_LEFT -> setUserRotation(context, 1)
            PieActionId.ROTATE_RIGHT -> setUserRotation(context, 3)
            PieActionId.ADAPTIVE_BRIGHTNESS -> toggleSystemInt(context, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.ACTION_DISPLAY_SETTINGS)
            PieActionId.SCREEN_TIMEOUT -> cycleScreenTimeout(context)
            PieActionId.KEEP_AWAKE -> toggleKeepAwake(context)

            PieActionId.DARK_THEME -> toggleSecureInt(context, "ui_night_mode", 2, 1, Settings.ACTION_DISPLAY_SETTINGS)
            PieActionId.NIGHT_LIGHT -> toggleSecureInt(context, "night_display_activated", 1, 0, Settings.ACTION_NIGHT_DISPLAY_SETTINGS)
            PieActionId.COLOR_INVERSION -> toggleSecureInt(context, Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED, 1, 0, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            PieActionId.GRAYSCALE -> toggleSecureInt(context, "accessibility_display_daltonizer_enabled", 1, 0, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            PieActionId.EXTRA_DIM -> toggleSecureInt(context, "reduce_bright_colors_activated", 1, 0, Settings.ACTION_ACCESSIBILITY_SETTINGS)

            PieActionId.DO_NOT_DISTURB -> toggleDnd(context)
            PieActionId.SOUND_MODE -> cycleRingerMode(context)
            PieActionId.BATTERY_SAVER -> startSafeIntent(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            PieActionId.BATTERY_SETTINGS -> {
                val opened = runCatching {
                    context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
                if (!opened) startSafeIntent(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            }
            PieActionId.DISPLAY_SETTINGS -> startSafeIntent(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))
            PieActionId.SOUND_SETTINGS -> startSafeIntent(context, Intent(Settings.ACTION_SOUND_SETTINGS))
            PieActionId.DATA_USAGE -> startSafeIntent(context, Intent(Settings.ACTION_DATA_USAGE_SETTINGS))
            PieActionId.ALARMS -> startSafeIntent(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
            PieActionId.TIMER -> startSafeIntent(context, Intent(AlarmClock.ACTION_SHOW_TIMERS))
            PieActionId.SWITCH_KEYBOARD -> {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
            PieActionId.ACCESSIBILITY_BUTTON -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_ACCESSIBILITY_BUTTON)
            PieActionId.ACCESSIBILITY_SHORTCUT -> service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_ACCESSIBILITY_SHORTCUT)
            PieActionId.HIDE_HANDLES -> {
                PieStateRepository.hideHandlesTemporarily(60_000L)
                Toast.makeText(context, "Handles hidden for 60s", Toast.LENGTH_SHORT).show()
            }

            PieActionId.PLAY_PAUSE -> dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            PieActionId.NEXT_TRACK -> dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
            PieActionId.PREVIOUS_TRACK -> dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            PieActionId.VOLUME_UP -> adjustVolume(context, AudioManager.ADJUST_RAISE, showUi = true)
            PieActionId.VOLUME_DOWN -> adjustVolume(context, AudioManager.ADJUST_LOWER, showUi = true)
            PieActionId.MUTE -> adjustVolume(context, AudioManager.ADJUST_TOGGLE_MUTE, showUi = true)
            PieActionId.SHOW_VOLUME_SLIDER -> adjustVolume(context, AudioManager.ADJUST_SAME, showUi = true)
            PieActionId.VOLUME_PANEL -> startSafeIntent(context, Intent(Settings.Panel.ACTION_VOLUME))
            PieActionId.MEDIA_OUTPUT -> startSafeIntent(context, Intent("com.android.settings.panel.action.MEDIA_OUTPUT"))
            PieActionId.CLEAR_NOTIFICATIONS -> NotificationClearer.clearAllActive()

            PieActionId.PAGE_DOWN -> service?.scrollActiveList(forward = true, repeat = 1)
            PieActionId.PAGE_UP -> service?.scrollActiveList(forward = false, repeat = 1)
            PieActionId.SCROLL_TO_BOTTOM -> service?.scrollActiveList(forward = true, repeat = 6)
            PieActionId.SCROLL_TO_TOP -> service?.scrollActiveList(forward = false, repeat = 6)
            PieActionId.FORWARD -> service?.performSwipeForward()

            PieActionId.APP_INFO -> openAppInfo(context, fgPkg)
            PieActionId.FORCE_STOP -> {
                service?.requestAutoForceStop(fgPkg)
                openAppInfo(context, fgPkg)
            }
            PieActionId.DEVELOPER_OPTIONS, PieActionId.LAYOUT_BOUNDS -> startSafeIntent(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            PieActionId.WIRELESS_DEBUGGING -> startSafeIntent(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            PieActionId.ANIMATION_SPEED -> cycleAnimatorScale(context)
            PieActionId.SHOW_TAPS -> toggleSystemInt(context, "show_touches", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        }
    }

    private fun startSafeIntent(context: Context, intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun openAppInfo(context: Context, pkg: String) {
        val target = pkg.ifBlank { context.packageName }
        startSafeIntent(
            context,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", target, null)),
        )
    }

    private fun setTorch(context: Context, enable: Boolean) {
        runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { camId ->
                cm.getCameraCharacteristics(camId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            cm.setTorchMode(id, enable)
            torchEnabled = enable
            torchLevelFraction = if (enable) 1f else 0f
        }
    }

    private fun setTorchStrength(context: Context, fraction: Float) {
        if (fraction < 0.08f) {
            setTorch(context, false)
            return
        }
        runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { camId ->
                cm.getCameraCharacteristics(camId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val maxLevel = cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                if (maxLevel > 1) {
                    val level = (fraction * maxLevel).toInt().coerceIn(1, maxLevel)
                    cm.turnOnTorchWithStrengthLevel(id, level)
                    torchEnabled = true
                    torchLevelFraction = level.toFloat() / maxLevel
                    return
                }
            }
            setTorch(context, fraction >= 0.45f)
        }
    }

    private fun toggleKeepAwake(context: Context) {
        if (!Settings.System.canWrite(context)) {
            startSafeIntent(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return
        }
        val cur = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
        if (cur >= 10 * 60 * 1000) {
            val restore = previousScreenTimeoutMs.coerceIn(15_000, 5 * 60 * 1000)
            setScreenTimeout(context, restore)
        } else {
            previousScreenTimeoutMs = cur
            setScreenTimeout(context, 30 * 60 * 1000)
        }
    }

    private fun toggleSystemInt(context: Context, key: String, fallbackAction: String) {
        if (!Settings.System.canWrite(context)) {
            startSafeIntent(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return
        }
        runCatching {
            val cur = Settings.System.getInt(context.contentResolver, key, 0)
            Settings.System.putInt(context.contentResolver, key, if (cur == 0) 1 else 0)
        }.onFailure {
            startSafeIntent(context, Intent(fallbackAction))
        }
    }

    private fun setUserRotation(context: Context, rotation: Int) {
        if (!Settings.System.canWrite(context)) {
            startSafeIntent(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return
        }
        runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
            Settings.System.putInt(context.contentResolver, Settings.System.USER_ROTATION, rotation)
        }
    }

    private fun cycleScreenTimeout(context: Context) {
        val steps = listOf(30_000, 60_000, 120_000, 300_000, 600_000)
        val cur = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
        val next = steps.firstOrNull { it > cur } ?: steps.first()
        setScreenTimeout(context, next)
    }

    private fun setScreenTimeout(context: Context, ms: Int) {
        if (!Settings.System.canWrite(context)) {
            startSafeIntent(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return
        }
        runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
            Toast.makeText(context, "Screen timeout: ${ms / 1000}s", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleSecureInt(context: Context, key: String, onVal: Int, offVal: Int, fallbackAction: String) {
        if (!PieStateRepository.hasWriteSecureSettings(context)) {
            startSafeIntent(context, Intent(fallbackAction))
            return
        }
        runCatching {
            val cur = Settings.Secure.getInt(context.contentResolver, key, offVal)
            Settings.Secure.putInt(context.contentResolver, key, if (cur == onVal) offVal else onVal)
        }.onFailure {
            startSafeIntent(context, Intent(fallbackAction))
        }
    }

    private fun cycleAnimatorScale(context: Context) {
        if (!PieStateRepository.hasWriteSecureSettings(context)) {
            startSafeIntent(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            return
        }
        runCatching {
            val cur = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
            val next = when {
                cur >= 0.9f -> 0.5f
                cur >= 0.3f -> 0.0f
                else -> 1.0f
            }
            Settings.Global.putFloat(context.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, next)
            Settings.Global.putFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, next)
            Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, next)
            Toast.makeText(context, "Animations: ${next}x", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleDnd(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            startSafeIntent(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        val next = if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        nm.setInterruptionFilter(next)
    }

    private fun cycleRingerMode(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted && am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
            startSafeIntent(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        runCatching {
            am.ringerMode = when (am.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
        }
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun adjustVolume(context: Context, direction: Int, showUi: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            if (showUi) AudioManager.FLAG_SHOW_UI else 0,
        )
    }
}
