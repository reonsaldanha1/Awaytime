package com.example.awaytime.ui.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.awaytime.R
import com.example.awaytime.data.AwayTimeManager
import com.example.awaytime.data.DistractionManager
import com.example.awaytime.data.WidgetPreferences
import com.example.awaytime.model.DailyAwayStats
import com.example.awaytime.model.WeeklyAwayStats
import com.example.awaytime.model.WidgetAccent
import com.example.awaytime.model.WidgetTheme
import com.example.awaytime.theme.*
import com.example.awaytime.data.AppTimerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WidgetCategoryItem(
    val id: String,
    val title: String,
    val description: String,
    val iconRes: Int,
    val badgeColor: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    initialPage: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { WidgetPreferences(context) }

    var currentTab by remember { mutableStateOf("Home") }

    val items = listOf(
        WidgetCategoryItem("daily", "Dailyaway", "Track your time away from your phone", R.drawable.ic_timer, PastelBlue),
        WidgetCategoryItem("weekly", "Weeklyaway", "Weekly away time & apps used over the week", R.drawable.ic_chart, PastelPeach),
        WidgetCategoryItem("customize", "Customize Widget", "Accent color, fonts & minimal black/white style", R.drawable.ic_palette, PastelYellow),
        WidgetCategoryItem("distractions", "Distractions", "Notification reading & app distraction blocker", R.drawable.ic_bell, PastelCoral),
        WidgetCategoryItem("streaks", "Focus & Streaks", "Current offline streak & phone-free intervals", R.drawable.ic_hourglass, PastelPink),
        WidgetCategoryItem("goals", "Daily Goals", "Set daily task deadlines with pre & on-time reminder alerts", R.drawable.ic_target, PastelMint),
        WidgetCategoryItem("app_timers", "App Timers", "Set specific app daily limits & auto-block access", R.drawable.ic_timer, PastelCoral),
        WidgetCategoryItem("pause_launch", "Pause Before Launch", "10s mindful pause & quote before opening selected apps", R.drawable.ic_hourglass, PastelTeal),
        WidgetCategoryItem("permissions", "Tracking & Permissions", "Usage Access permission for millisecond precision", R.drawable.ic_shield, PastelPurple)
    )

    var selectedItem by remember {
        mutableStateOf<WidgetCategoryItem?>(
            if (!initialPage.isNullOrBlank()) items.firstOrNull { it.id == initialPage } else null
        )
    }

    BackHandler(enabled = selectedItem != null) {
        selectedItem = null
    }

    LaunchedEffect(selectedItem) {
        currentTab = when (selectedItem?.id) {
            "customize", "themes" -> "Widget"
            "permissions" -> "Settings"
            null -> "Home"
            else -> "Home"
        }
    }

    var hasPermission by remember { mutableStateOf(AwayTimeManager.hasUsageStatsPermission(context)) }
    var showPermissionDialog by remember { mutableStateOf(!hasPermission) }
    var hasNotificationPermission by remember { mutableStateOf(DistractionManager.hasNotificationListenerPermission(context)) }
    var showNotificationPermissionDialog by remember { mutableStateOf(false) }

    var todayStats by remember { mutableStateOf(AwayTimeManager.getTodayAwayStats(context)) }
    var weeklyStats by remember { mutableStateOf(AwayTimeManager.getWeeklyAwayStats(context)) }
    var dailyWellbeingData by remember { mutableStateOf(AwayTimeManager.getDailyWellbeingData(context)) }
    var weeklyAwayData by remember { mutableStateOf(AwayTimeManager.getWeeklyAwayData(context)) }

    var selectedTheme by remember { mutableStateOf(prefs.theme) }
    var selectedAccent by remember { mutableStateOf(prefs.accent) }
    var showTimeline by remember { mutableStateOf(prefs.showTimeline) }
    var showSparkle by remember { mutableStateOf(prefs.showSparkle) }
    var targetHours by remember { mutableStateOf(prefs.targetGoalHours) }

    val coroutineScope = rememberCoroutineScope()

    // Sequential permission check: if usage permission is already granted, prompt notification permission if not yet asked
    LaunchedEffect(hasPermission) {
        if (hasPermission && !hasNotificationPermission && !prefs.hasPromptedNotificationPermission) {
            showNotificationPermissionDialog = true
            prefs.hasPromptedNotificationPermission = true
        }
    }

    LaunchedEffect(selectedItem) {
        if (selectedItem?.id == "daily") {
            val fresh = withContext(Dispatchers.IO) { AwayTimeManager.getDailyWellbeingData(context) }
            dailyWellbeingData = fresh
        } else if (selectedItem?.id == "weekly") {
            val fresh = withContext(Dispatchers.IO) { AwayTimeManager.getWeeklyAwayData(context) }
            weeklyAwayData = fresh
        }
    }

    // Re-check permission and refresh stats whenever app resumes
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val perm = AwayTimeManager.hasUsageStatsPermission(context)
                hasPermission = perm
                val notifPerm = DistractionManager.hasNotificationListenerPermission(context)
                hasNotificationPermission = notifPerm
                if (perm) {
                    showPermissionDialog = false
                    if (!notifPerm && !prefs.hasPromptedNotificationPermission) {
                        showNotificationPermissionDialog = true
                        prefs.hasPromptedNotificationPermission = true
                    }
                }
                coroutineScope.launch(Dispatchers.IO) {
                    val tStats = AwayTimeManager.getTodayAwayStats(context)
                    val wStats = AwayTimeManager.getWeeklyAwayStats(context)
                    val dData = AwayTimeManager.getDailyWellbeingData(context)
                    val wData = AwayTimeManager.getWeeklyAwayData(context)
                    withContext(Dispatchers.Main) {
                        todayStats = tStats
                        weeklyStats = wStats
                        dailyWellbeingData = dData
                        weeklyAwayData = wData
                    }
                    AppTimerManager.startOrUpdateMonitoring(context)
                    triggerWidgetUpdate(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val homeAlpha by animateFloatAsState(
        targetValue = if (selectedItem != null) 0f else 1f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "homeAlpha"
    )
    val homeScale by animateFloatAsState(
        targetValue = if (selectedItem != null) 0.96f else 1f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "homeScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = homeAlpha
                    scaleX = homeScale
                    scaleY = homeScale
                }
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            // App Title and Logo
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_awaytime_logo),
                    contentDescription = "Awaytime Logo",
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Awaytime",
                    color = TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // List of cards
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    WidgetConfigCard(
                        item = item,
                        onClick = { selectedItem = item }
                    )
                }
            }
        }

        // First-launch Usage Access Permission Dialog
        if (showPermissionDialog && !hasPermission) {
            AlertDialog(
                onDismissRequest = { showPermissionDialog = false },
                title = {
                    Text(
                        text = "Usage Access Permission",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Awaytime requires Usage Access permission to track your time away from your phone and accurately update your home screen widgets.",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showPermissionDialog = false
                            openUsageAccessSettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Grant Permission", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showPermissionDialog = false
                        if (!hasNotificationPermission && !prefs.hasPromptedNotificationPermission) {
                            showNotificationPermissionDialog = true
                            prefs.hasPromptedNotificationPermission = true
                        }
                    }) {
                        Text("Not Now", color = TextMuted)
                    }
                },
                containerColor = Color(0xFF0C0D12),
                shape = RoundedCornerShape(24.dp)
            )
        }

        // Notification Reading Permission Dialog (prompted sequentially after Usage Access)
        if (showNotificationPermissionDialog && !hasNotificationPermission) {
            AlertDialog(
                onDismissRequest = { showNotificationPermissionDialog = false },
                title = {
                    Text(
                        text = "Notification Reading Permission",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Awaytime needs Notification Access to show notifications under Distractions and allow you to block distracting app notifications.",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNotificationPermissionDialog = false
                            openNotificationListenerSettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PastelCoral),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Grant Access", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNotificationPermissionDialog = false }) {
                        Text("Not Now", color = TextMuted)
                    }
                },
                containerColor = Color(0xFF0C0D12),
                shape = RoundedCornerShape(24.dp)
            )
        }

        // Fullscreen pages transition with fast fluid native slide & fade
        AnimatedVisibility(
            visible = selectedItem != null,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> (fullWidth * 0.15f).toInt() },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing)),
            exit = slideOutHorizontally(
                targetOffsetX = { fullWidth -> (fullWidth * 0.15f).toInt() },
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))
        ) {
            AnimatedContent(
                targetState = selectedItem,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                     scaleIn(initialScale = 0.98f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing))
                        )
                },
                label = "pageContentTransition"
            ) { currentItem ->
                when (currentItem?.id) {
                    "daily" -> DailyWellbeingScreen(
                        data = dailyWellbeingData,
                        onDismiss = { selectedItem = null }
                    )
                    "weekly" -> WeeklyAwayScreen(
                        data = weeklyAwayData,
                        onDismiss = { selectedItem = null }
                    )
                    "customize", "themes" -> CustomizeWidgetScreen(
                        prefs = prefs,
                        onDismiss = { selectedItem = null }
                    )
                    "distractions" -> DistractionsScreen(
                        onDismiss = { selectedItem = null },
                        onNavigateToAppTimers = {
                            selectedItem = items.firstOrNull { it.id == "app_timers" }
                        }
                    )
                    "permissions" -> TrackingPermissionsScreen(
                        onDismiss = { selectedItem = null }
                    )
                    "streaks", "focus" -> FocusStreaksScreen(
                        todayStats = todayStats,
                        onDismiss = { selectedItem = null }
                    )
                    "goals" -> DailyGoalsScreen(
                        onDismiss = { selectedItem = null }
                    )
                    "app_timers" -> AppTimersScreen(
                        onDismiss = { selectedItem = null }
                    )
                    "pause_launch" -> PauseLaunchScreen(
                        onDismiss = { selectedItem = null }
                    )
                    else -> currentItem?.let { item ->
                        GenericConfigPage(
                            item = item,
                            prefs = prefs,
                            todayStats = todayStats,
                            weeklyStats = weeklyStats,
                            hasPermission = hasPermission,
                            selectedTheme = selectedTheme,
                            selectedAccent = selectedAccent,
                            showTimeline = showTimeline,
                            showSparkle = showSparkle,
                            targetHours = targetHours,
                            onThemeChange = {
                                selectedTheme = it
                                prefs.theme = it
                                triggerWidgetUpdate(context)
                            },
                            onAccentChange = {
                                selectedAccent = it
                                prefs.accent = it
                                triggerWidgetUpdate(context)
                            },
                            onTimelineChange = {
                                showTimeline = it
                                prefs.showTimeline = it
                                triggerWidgetUpdate(context)
                            },
                            onSparkleChange = {
                                showSparkle = it
                                prefs.showSparkle = it
                                triggerWidgetUpdate(context)
                            },
                            onTargetHoursChange = {
                                targetHours = it
                                prefs.targetGoalHours = it
                            },
                            onRequestPermission = {
                                openUsageAccessSettings(context)
                            },
                            onDismiss = { selectedItem = null }
                        )
                    }
                }
            }
        }

        // Floating Bottom Navigation Bar: Home, Widget & Settings
        FloatingBottomBar(
            currentTab = currentTab,
            onTabSelected = { tab ->
                currentTab = tab
                when (tab) {
                    "Home" -> selectedItem = null
                    "Widget" -> selectedItem = items.first { it.id == "customize" }
                    "Settings" -> selectedItem = items.first { it.id == "permissions" }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
fun GenericConfigPage(
    item: WidgetCategoryItem,
    prefs: WidgetPreferences,
    todayStats: DailyAwayStats,
    weeklyStats: WeeklyAwayStats,
    hasPermission: Boolean,
    selectedTheme: WidgetTheme,
    selectedAccent: WidgetAccent,
    showTimeline: Boolean,
    showSparkle: Boolean,
    targetHours: Int,
    onThemeChange: (WidgetTheme) -> Unit,
    onAccentChange: (WidgetAccent) -> Unit,
    onTimelineChange: (Boolean) -> Unit,
    onSparkleChange: (Boolean) -> Unit,
    onTargetHoursChange: (Int) -> Unit,
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                WidgetConfigSheetDirect(
                    item = item,
                    prefs = prefs,
                    todayStats = todayStats,
                    weeklyStats = weeklyStats,
                    hasPermission = hasPermission,
                    selectedTheme = selectedTheme,
                    selectedAccent = selectedAccent,
                    showTimeline = showTimeline,
                    showSparkle = showSparkle,
                    targetHours = targetHours,
                    onThemeChange = onThemeChange,
                    onAccentChange = onAccentChange,
                    onTimelineChange = onTimelineChange,
                    onSparkleChange = onSparkleChange,
                    onTargetHoursChange = onTargetHoursChange,
                    onRequestPermission = onRequestPermission
                )
            }
        }
    }
}

@Composable
fun WidgetConfigCard(
    item: WidgetCategoryItem,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "cardPressScale"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, CardStroke, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = item.badgeColor),
                onClick = onClick
            ),
        color = CardDark
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Squircle pastel icon badge
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(item.badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = item.iconRes),
                    contentDescription = null,
                    tint = Color(0xFF1A1C24),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.title,
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = "Configure",
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun FloatingBottomBar(
    currentTab: String,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(32.dp))
            .border(1.dp, CardStroke, RoundedCornerShape(32.dp)),
        color = BottomNavBg,
        shadowElevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Home Tab
            BottomNavItem(
                title = "Home",
                iconRes = R.drawable.ic_home,
                isSelected = currentTab == "Home",
                onClick = { onTabSelected("Home") }
            )

            // Widget Tab (opens Customize Widget)
            BottomNavItem(
                title = "Widget",
                iconRes = R.drawable.ic_widgets_grid,
                isSelected = currentTab == "Widget",
                onClick = { onTabSelected("Widget") }
            )

            // Settings Tab (opens Tracking & Permissions)
            BottomNavItem(
                title = "Settings",
                iconRes = R.drawable.ic_settings,
                isSelected = currentTab == "Settings",
                onClick = { onTabSelected("Settings") }
            )
        }
    }
}

@Composable
fun BottomNavItem(
    title: String,
    iconRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navItemScale"
    )

    val bgColor by animateColorAsState(
        targetValue = if (isSelected) BottomNavActive else Color.Transparent,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "navItemBg"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isSelected) TextPrimary else TextSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "navItemColor"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                color = contentColor,
                fontSize = 13.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/**
 * Clean configuration options without widget preview or "Add to Home Screen" button
 */
@Composable
fun WidgetConfigSheetDirect(
    item: WidgetCategoryItem,
    prefs: WidgetPreferences,
    todayStats: DailyAwayStats,
    weeklyStats: WeeklyAwayStats,
    hasPermission: Boolean,
    selectedTheme: WidgetTheme,
    selectedAccent: WidgetAccent,
    showTimeline: Boolean,
    showSparkle: Boolean,
    targetHours: Int,
    onThemeChange: (WidgetTheme) -> Unit,
    onAccentChange: (WidgetAccent) -> Unit,
    onTimelineChange: (Boolean) -> Unit,
    onSparkleChange: (Boolean) -> Unit,
    onTargetHoursChange: (Int) -> Unit,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp, top = 8.dp)
    ) {
        // Accent Colors Picker
        Text(
            text = "ACCENT COLOR",
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sparkle & Timeline Color", color = TextPrimary, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WidgetAccent.values().forEach { acc ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(acc.colorLong))
                            .border(
                                width = if (selectedAccent == acc) 2.5.dp else 0.dp,
                                color = if (selectedAccent == acc) TextPrimary else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { onAccentChange(acc) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Widget Themes Selector
        Text(
            text = "WIDGET THEME",
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetTheme.values().forEach { th ->
                val isSelected = selectedTheme == th
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Color(0xFF26374A) else Color(0xFF1E212C))
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) AccentBlue else CardStroke,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onThemeChange(th) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = th.displayName,
                        color = if (isSelected) TextPrimary else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Toggles
        Text(
            text = "DISPLAY PREFERENCES",
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Timeline Bar Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show 24h Timeline Bar", color = TextPrimary, fontSize = 15.sp)
                Text("Fills away intervals up to current hour", color = TextSecondary, fontSize = 12.sp)
            }
            Switch(
                checked = showTimeline,
                onCheckedChange = onTimelineChange,
                colors = SwitchDefaults.colors(checkedThumbColor = TextPrimary, checkedTrackColor = AccentBlue)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Sparkle Icon Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show Sparkle Badge", color = TextPrimary, fontSize = 15.sp)
                Text("8-point status star on widget", color = TextSecondary, fontSize = 12.sp)
            }
            Switch(
                checked = showSparkle,
                onCheckedChange = onSparkleChange,
                colors = SwitchDefaults.colors(checkedThumbColor = TextPrimary, checkedTrackColor = AccentBlue)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Daily Goal Hours
        Text(
            text = "DAILY DETOX GOAL",
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(6, 8, 10, 12, 14).forEach { hours ->
                val isSelected = targetHours == hours
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) AccentBlue else Color(0xFF1E212C))
                        .clickable { onTargetHoursChange(hours) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${hours}h",
                        color = if (isSelected) TextPrimary else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Permission Card / Status
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, CardStroke, RoundedCornerShape(16.dp)),
            color = Color(0xFF1A1C26)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Usage Access Status", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (hasPermission) "Active (Precise tracking enabled)" else "Missing (Tap to grant)",
                        color = if (hasPermission) Color(0xFF69E094) else Color(0xFFFFAB91),
                        fontSize = 12.sp
                    )
                }
                if (!hasPermission) {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Enable", color = TextPrimary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

fun openUsageAccessSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }
}

fun triggerWidgetUpdate(context: Context) {
    try {
        val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
        val smallIds = appWidgetManager.getAppWidgetIds(android.content.ComponentName(context, com.example.awaytime.widget.AwayWidgetSmallProvider::class.java))
        for (id in smallIds) {
            com.example.awaytime.widget.AwayWidgetSmallProvider.updateAppWidget(context, appWidgetManager, id)
        }
        val weeklyIds = appWidgetManager.getAppWidgetIds(android.content.ComponentName(context, com.example.awaytime.widget.AwayWidgetWeeklyProvider::class.java))
        for (id in weeklyIds) {
            com.example.awaytime.widget.AwayWidgetWeeklyProvider.updateAppWidget(context, appWidgetManager, id)
        }
    } catch (e: Exception) {}

    val intent = Intent("com.example.awaytime.ACTION_REFRESH_WIDGETS").apply {
        setPackage(context.packageName)
    }
    context.sendBroadcast(intent)
}
