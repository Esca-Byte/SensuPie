package com.sensupie.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sensupie.app.controls.PieActionExecutor
import com.sensupie.app.data.HapticStrength
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.ui.onboarding.OnboardingScreen
import com.sensupie.app.ui.practice.PracticeActivity
import com.sensupie.app.ui.tabs.HandleTabScreen
import com.sensupie.app.ui.tabs.HomeTabScreen
import com.sensupie.app.ui.tabs.LookTabScreen
import com.sensupie.app.ui.tabs.SettingsTabScreen
import com.sensupie.app.ui.tabs.SlicesTabScreen
import com.sensupie.app.ui.theme.SensuPieTheme
import kotlinx.coroutines.delay

private data class NavTabEntry(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Skips placement of inactive keep-alive tabs so switching [isActive] triggers ONLY the
 * sub-millisecond Placement phase (0ms recomposition, 0ms re-measurement, 0ms View inflation!).
 */
private fun Modifier.keepAliveTabVisibility(isActive: Boolean): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        if (isActive) {
            placeable.placeRelative(0, 0)
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PieStateRepository.init(applicationContext)
        enableEdgeToEdge()

        var initialTab = 0
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                val nowPaused = !PieStateRepository.settings.value.isPaused
                PieStateRepository.updateSettings { it.copy(isPaused = nowPaused) }
                Toast.makeText(
                    this,
                    if (nowPaused) "Sensu paused" else "Sensu resumed",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            ACTION_OPEN_PRACTICE -> {
                startActivity(Intent(this, PracticeActivity::class.java))
            }
            ACTION_OPEN_SETTINGS -> {
                initialTab = 4
            }
        }

        setContent {
            val settings by PieStateRepository.settings.collectAsState()
            val runtime by PieStateRepository.runtime.collectAsState()
            val context = LocalContext.current
            val localView = LocalView.current

            LaunchedEffect(settings.hideFromRecents) {
                runCatching {
                    val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    am.appTasks.forEach { it.setExcludeFromRecents(settings.hideFromRecents) }
                }
            }

            var accessibilityOn by remember { mutableStateOf(PieStateRepository.isAccessibilityEnabled(context)) }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                accessibilityOn = PieStateRepository.isAccessibilityEnabled(context)
            }

            SensuPieTheme(settings = settings) {
                if (!settings.onboardingCompleted) {
                    OnboardingScreen(
                        settings = settings,
                        onFinish = {
                            PieStateRepository.updateSettings { it.copy(onboardingCompleted = true) }
                        },
                    )
                } else {
                    var selectedTab by remember { mutableIntStateOf(initialTab) }
                    var pendingSlicesSheet by remember { mutableStateOf<String?>(null) }

                    // Mount initial tab immediately, then pre-warm remaining tabs one per idle frame so every tab click is instant.
                    val mountedTabs = remember { mutableStateListOf(initialTab) }
                    LaunchedEffect(Unit) {
                        for (tabIdx in 0..4) {
                            if (tabIdx == initialTab) continue
                            delay(55)
                            if (tabIdx !in mountedTabs) mountedTabs.add(tabIdx)
                        }
                    }

                    val tabs = remember {
                        listOf(
                            NavTabEntry("Home", Icons.Filled.Home, Icons.Outlined.Home),
                            NavTabEntry("Slices", Icons.Filled.DonutLarge, Icons.Outlined.DonutLarge),
                            NavTabEntry("Look", Icons.Filled.Palette, Icons.Outlined.Palette),
                            NavTabEntry("Handle", Icons.Filled.Swipe, Icons.Outlined.Swipe),
                            NavTabEntry("Settings", Icons.Filled.Tune, Icons.Outlined.Tune),
                        )
                    }

                    fun selectTabInstant(targetIdx: Int) {
                        if (targetIdx !in mountedTabs) mountedTabs.add(targetIdx)
                        if (selectedTab != targetIdx) {
                            selectedTab = targetIdx
                            if (settings.hapticsEnabled) {
                                PieActionExecutor.performHaptic(context, HapticStrength.LIGHT, view = localView)
                            }
                            PieActionExecutor.playFeedbackSound(settings.soundPack, 0.96f + targetIdx * 0.03f, context)
                        }
                    }

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding()),
                        ) {
                            if (0 in mountedTabs) {
                                Box(modifier = Modifier.fillMaxSize().keepAliveTabVisibility(selectedTab == 0)) {
                                    HomeTabScreen(
                                        settings = settings,
                                        runtime = runtime,
                                        accessibilityOn = accessibilityOn,
                                        onJumpToTab = { selectTabInstant(it) },
                                        onOpenSlicesSection = { sheet ->
                                            pendingSlicesSheet = sheet
                                            selectTabInstant(1)
                                        },
                                    )
                                }
                            }
                            if (1 in mountedTabs) {
                                Box(modifier = Modifier.fillMaxSize().keepAliveTabVisibility(selectedTab == 1)) {
                                    SlicesTabScreen(
                                        settings = settings,
                                        runtime = runtime,
                                        initialSubSheet = pendingSlicesSheet,
                                        onConsumedInitialSheet = { pendingSlicesSheet = null },
                                    )
                                }
                            }
                            if (2 in mountedTabs) {
                                Box(modifier = Modifier.fillMaxSize().keepAliveTabVisibility(selectedTab == 2)) {
                                    LookTabScreen(settings = settings)
                                }
                            }
                            if (3 in mountedTabs) {
                                Box(modifier = Modifier.fillMaxSize().keepAliveTabVisibility(selectedTab == 3)) {
                                    HandleTabScreen(settings = settings)
                                }
                            }
                            if (4 in mountedTabs) {
                                Box(modifier = Modifier.fillMaxSize().keepAliveTabVisibility(selectedTab == 4)) {
                                    SettingsTabScreen(
                                        settings = settings,
                                        runtime = runtime,
                                    )
                                }
                            }

                            // 120Hz Zero-Layout-Thrash Sliding Pill Navigation Bar (GPU drawBehind indicator!)
                            val pillFraction by animateFloatAsState(
                                targetValue = selectedTab.toFloat(),
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow * 1.9f,
                                ),
                                label = "navPillSlide",
                            )
                            val pillColor = MaterialTheme.colorScheme.primaryContainer
                            val selectedTint = MaterialTheme.colorScheme.onPrimaryContainer
                            val unselectedTint = MaterialTheme.colorScheme.onSurfaceVariant

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shadowElevation = 10.dp,
                                tonalElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .height(68.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                        .drawBehind {
                                            val slotW = size.width / tabs.size
                                            val insetX = 3.dp.toPx()
                                            val leftX = pillFraction * slotW + insetX
                                            val pillW = (slotW - insetX * 2f).coerceAtLeast(10f)
                                            drawRoundRect(
                                                color = pillColor,
                                                topLeft = Offset(leftX, 0f),
                                                size = Size(pillW, size.height),
                                                cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f),
                                            )
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    tabs.forEachIndexed { idx, tab ->
                                        val selected = selectedTab == idx
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { selectTabInstant(idx) },
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                tint = if (selected) selectedTint else unselectedTint,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = tab.label,
                                                fontSize = 11.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) selectedTint else unselectedTint,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_PAUSE = "com.sensupie.app.action.TOGGLE_PAUSE"
        const val ACTION_OPEN_PRACTICE = "com.sensupie.app.action.OPEN_PRACTICE"
        const val ACTION_OPEN_SETTINGS = "com.sensupie.app.action.OPEN_SETTINGS"
    }
}
