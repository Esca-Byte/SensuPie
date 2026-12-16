package com.sensupie.app.ui.panels

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.ui.theme.SensuPieTheme
import com.sensupie.app.ui.theme.segmentedCardShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class BtDeviceRow(
    val address: String,
    val name: String,
    val connected: Boolean,
    val majorClass: Int,
    val device: BluetoothDevice,
)

class BluetoothPanelActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        setContent {
            val settings by PieStateRepository.settings.collectAsState()
            SensuPieTheme(settings = settings) {
                BluetoothQuickPanelSheet(
                    onDismiss = {
                        finish()
                        @Suppress("DEPRECATION")
                        overridePendingTransition(0, 0)
                    }
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun BluetoothQuickPanelSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val btManager = remember { context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager }
    val adapter: BluetoothAdapter? = remember { btManager?.adapter }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    fun closeWithAnim() {
        scope.launch {
            visible = false
            delay(170)
            onDismiss()
        }
    }

    var hasConnectPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        )
    }

    var btState by remember { mutableIntStateOf(adapter?.state ?: BluetoothAdapter.STATE_OFF) }
    var devices by remember { mutableStateOf<List<BtDeviceRow>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }

    fun refreshDevices() {
        if (adapter == null || !hasConnectPerm) {
            devices = emptyList()
            return
        }
        btState = adapter.state
        if (!adapter.isEnabled) {
            devices = emptyList()
            return
        }
        val bonded = runCatching { adapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        val gattConnected = runCatching {
            btManager?.getConnectedDevices(BluetoothProfile.GATT)?.map { it.address }?.toSet().orEmpty()
        }.getOrDefault(emptySet())

        devices = bonded.map { dev ->
            val connectedReflect = runCatching {
                val m = dev.javaClass.getMethod("isConnected")
                (m.invoke(dev) as? Boolean) == true
            }.getOrDefault(false)
            val isConn = connectedReflect || dev.address in gattConnected
            val label = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: dev.address
            val major = runCatching { dev.bluetoothClass?.majorDeviceClass ?: BluetoothClass.Device.Major.UNCATEGORIZED }
                .getOrDefault(BluetoothClass.Device.Major.UNCATEGORIZED)
            BtDeviceRow(
                address = dev.address,
                name = label,
                connected = isConn,
                majorClass = major,
                device = dev,
            )
        }.sortedWith(compareByDescending<BtDeviceRow> { it.connected }.thenBy { it.name.lowercase() })
    }

    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshDevices()
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasConnectPerm = result[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        refreshDevices()
    }

    LaunchedEffect(hasConnectPerm) {
        if (!hasConnectPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                )
            )
        } else {
            refreshDevices()
        }
    }

    DisposableEffect(context, hasConnectPerm) {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, adapter?.state ?: BluetoothAdapter.STATE_OFF)
                        refreshDevices()
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_STARTED -> isScanning = true
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> isScanning = false
                    BluetoothDevice.ACTION_FOUND -> {
                        val found: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (found != null && hasConnectPerm) {
                            val addr = found.address ?: return
                            if (devices.none { it.address == addr }) {
                                val nm = runCatching { found.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: return
                                val major = runCatching { found.bluetoothClass?.majorDeviceClass ?: BluetoothClass.Device.Major.UNCATEGORIZED }
                                    .getOrDefault(BluetoothClass.Device.Major.UNCATEGORIZED)
                                devices = devices + BtDeviceRow(addr, nm, false, major, found)
                            }
                        }
                    }
                    else -> refreshDevices()
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            runCatching {
                if (hasConnectPerm && adapter?.isDiscovering == true) adapter.cancelDiscovery()
            }
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val scrimAlpha by animateFloatAsState(targetValue = if (visible) 0.44f else 0f, label = "btScrim")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::closeWithAnim,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .navigationBarsPadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 6.dp,
                shadowElevation = 18.dp,
            ) {
                val isOn = btState == BluetoothAdapter.STATE_ON || btState == BluetoothAdapter.STATE_TURNING_ON
                val connectedCount = devices.count { it.connected }
                val subtitle = when {
                    adapter == null -> "Unavailable on this device"
                    btState == BluetoothAdapter.STATE_TURNING_ON -> "Turning on…"
                    btState == BluetoothAdapter.STATE_TURNING_OFF -> "Turning off…"
                    !isOn -> "Off"
                    connectedCount > 0 -> "$connectedCount device${if (connectedCount > 1) "s" else ""} connected"
                    else -> "On · Select a device"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Drag pill handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )

                    // Primary Bluetooth Toggle Card (matches Android Wi-Fi & Internet Panel!)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (isOn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isOn) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isOn) Icons.Default.BluetoothConnected else Icons.Default.BluetoothDisabled,
                                    contentDescription = null,
                                    tint = if (isOn) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bluetooth",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOn) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = isOn,
                                onCheckedChange = { wantOn ->
                                    if (!hasConnectPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        permLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                                        return@Switch
                                    }
                                    if (adapter == null) return@Switch
                                    if (wantOn) {
                                        @Suppress("DEPRECATION")
                                        val directOk = runCatching { adapter.enable() }.getOrDefault(false)
                                        if (!directOk) {
                                            runCatching {
                                                enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                            }
                                        }
                                    } else {
                                        @Suppress("DEPRECATION")
                                        val directOff = runCatching { adapter.disable() }.getOrDefault(false)
                                        if (!directOff) {
                                            val shellOk = runCatching {
                                                Runtime.getRuntime().exec(arrayOf("cmd", "bluetooth_manager", "disable")).waitFor() == 0
                                            }.getOrDefault(false) && !adapter.isEnabled
                                            if (!shellOk) {
                                                // Android 13+ restricts programmatic BT disable for user apps; open system Quick Settings shade or Bluetooth toggle
                                                Toast.makeText(context, "Android requires turning Bluetooth off from Quick Settings or Settings", Toast.LENGTH_SHORT).show()
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                                closeWithAnim()
                                            }
                                        }
                                    }
                                    refreshDevices()
                                },
                            )
                        }
                    }

                    // Permission prompt if user hasn't granted Nearby Devices yet
                    if (!hasConnectPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Surface(
                            onClick = {
                                permLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allow Nearby Devices", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Text("Lets Sensu show your paired earbuds, watches and speakers here", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                                FilledTonalButton(onClick = {
                                    permLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                                }) {
                                    Text("Allow")
                                }
                            }
                        }
                    } else if (isOn) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (devices.isEmpty()) "No saved devices" else "Saved devices",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                onClick = {
                                    runCatching {
                                        if (adapter?.isDiscovering == true) {
                                            adapter.cancelDiscovery()
                                            isScanning = false
                                        } else {
                                            adapter?.startDiscovery()
                                            isScanning = true
                                        }
                                    }
                                },
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stop scan", style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan nearby", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        if (devices.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 250.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(devices.size) { index ->
                                    val row = devices[index]
                                    Surface(
                                        onClick = {
                                            if (row.connected) {
                                                // Open Android's small native Media Output / Bluetooth audio switcher popup!
                                                val ok = openMediaOutputPanel(context)
                                                if (ok) closeWithAnim()
                                            } else {
                                                val triggered = tryConnectBluetoothDevice(context, adapter, row.device)
                                                if (triggered) {
                                                    Toast.makeText(context, "Connecting to ${row.name}…", Toast.LENGTH_SHORT).show()
                                                    scope.launch {
                                                        delay(900)
                                                        refreshDevices()
                                                    }
                                                } else {
                                                    val ok = openMediaOutputPanel(context)
                                                    if (!ok) {
                                                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                    }
                                                    closeWithAnim()
                                                }
                                            }
                                        },
                                        shape = segmentedCardShape(index, devices.size),
                                        color = if (row.connected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (row.connected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surfaceVariant
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = iconForMajorClass(row.majorClass),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(19.dp),
                                                    tint = if (row.connected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = row.name,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = if (row.connected) "Connected · Tap to switch output" else "Saved · Tap to connect",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (row.connected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (row.connected) {
                                                Icon(
                                                    imageVector = Icons.Default.GraphicEq,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Action Bar (matching Android's Wi-Fi & Internet Panel footer!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val opened = openMediaOutputPanel(context)
                                if (opened) closeWithAnim()
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.SpeakerGroup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Audio output")
                        }

                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                                closeWithAnim()
                            },
                            shape = CircleShape,
                        ) {
                            Text("See more")
                        }

                        Spacer(Modifier.weight(1f))

                        Button(
                            onClick = ::closeWithAnim,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

private fun iconForMajorClass(major: Int): ImageVector = when (major) {
    BluetoothClass.Device.Major.AUDIO_VIDEO -> Icons.Default.Headphones
    BluetoothClass.Device.Major.WEARABLE -> Icons.Default.Watch
    BluetoothClass.Device.Major.PHONE -> Icons.Default.Smartphone
    BluetoothClass.Device.Major.COMPUTER -> Icons.Default.Laptop
    BluetoothClass.Device.Major.PERIPHERAL -> Icons.Default.Keyboard
    else -> Icons.Default.Bluetooth
}

private fun openMediaOutputPanel(context: Context): Boolean {
    val actions = listOf(
        "com.android.settings.panel.action.MEDIA_OUTPUT",
        "android.settings.MEDIA_BROADCAST_DIALOG",
        Settings.Panel.ACTION_VOLUME,
    )
    for (act in actions) {
        val ok = runCatching {
            val intent = Intent(act).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (ok) return true
    }
    return false
}

@SuppressLint("MissingPermission")
private fun tryConnectBluetoothDevice(context: Context, adapter: BluetoothAdapter?, device: BluetoothDevice): Boolean {
    if (adapter == null) return false
    var requested = false
    runCatching { device.createBond() }
    for (profileId in listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)) {
        val ok = adapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                runCatching {
                    val connectMethod = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                    connectMethod.isAccessible = true
                    connectMethod.invoke(proxy, device)
                }
                runCatching { adapter.closeProfileProxy(profile, proxy) }
            }
            override fun onServiceDisconnected(profile: Int) = Unit
        }, profileId)
        if (ok) requested = true
    }
    return requested
}
