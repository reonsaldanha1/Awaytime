package com.example.awaytime.ui.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.awaytime.R
import com.example.awaytime.data.AppTimerManager
import com.example.awaytime.data.AwayTimeManager
import com.example.awaytime.data.DistractionManager
import com.example.awaytime.data.FocusSessionManager
import com.example.awaytime.data.MotivationalQuotes
import com.example.awaytime.data.WidgetPreferences
import com.example.awaytime.model.DailyAwayStats
import com.example.awaytime.model.DailyWellbeingData
import com.example.awaytime.model.WeeklyAwayStats
import com.example.awaytime.model.WidgetAccent
import com.example.awaytime.model.WidgetTheme
import com.example.awaytime.theme.*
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
        WidgetCategoryItem("distractions", "Distractions", "Lock distracting apps & manage app limits", R.drawable.ic_bell, PastelCoral),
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
            "daily" -> "Dailyaway"
            "streaks", "focus" -> "Focus"
            "permissions" -> "Settings"
            null -> "Home"
            else -> "Home"
        }
    }

    var hasPermission by remember { mutableStateOf(AwayTimeManager.hasUsageStatsPermission(context)) }
    var showPermissionDialog by remember { mutableStateOf(!hasPermission) }
    var hasOverlayPermission by remember { mutableStateOf(FocusSessionManager.canDrawOverlays(context)) }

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
                hasOverlayPermission = FocusSessionManager.canDrawOverlays(context)
                if (perm) {
                    showPermissionDialog = false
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
                .padding(horizontal = 18.dp)
        ) {
            Spacer(modifier = Modifier.height(22.dp))

            // Obsidian Sanctuary Top Header
            val completedSessions = remember(todayStats) { FocusSessionManager.getCompletedSessions(context) }
            val isFocusActiveNow = remember(todayStats) { FocusSessionManager.isFocusActive(context) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_awaytime_logo),
                        contentDescription = "Awaytime Logo",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Awaytime",
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }

                Surface(
                    color = MindfulEmeraldBg,
                    shape = CircleShape,
                    modifier = Modifier
                        .border(1.dp, MindfulEmeraldDeep.copy(alpha = 0.35f), CircleShape)
                        .clickable {
                            selectedItem = items.first { it.id == "streaks" }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MindfulEmerald)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFocusActiveNow) "Focus Active" else "$completedSessions focus",
                            color = MindfulEmerald,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val dailyQuote = remember { MotivationalQuotes.getRandomQuote() }

            // Obsidian Sanctuary Dashboard Feed
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Today's Balance Hero Card
                item {
                    TodayBalanceHeroCard(
                        todayStats = todayStats,
                        wellbeingData = dailyWellbeingData,
                        onClick = {
                            selectedItem = items.first { it.id == "daily" }
                        }
                    )
                }

                // 2. Quick Focus Action Card ("Ready to detach?")
                item {
                    QuickDetachCard(
                        isFocusActive = isFocusActiveNow,
                        onStartFocus = {
                            if (!isFocusActiveNow) {
                                val allowed = FocusSessionManager.getAllowedPackages(context)
                                    .ifEmpty { FocusSessionManager.getDefaultEssentialPackages(context) }
                                FocusSessionManager.startFocusSession(context, 25, allowed)
                            }
                            selectedItem = items.first { it.id == "streaks" }
                        }
                    )
                }

                // 3. Section Header: FEATURES & ANALYTICS
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FEATURES & ANALYTICS",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "${items.size} Modules",
                            color = SoftCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 4. Feature Cards
                items(items, key = { it.id }) { item ->
                    WidgetConfigCard(
                        item = item,
                        onClick = { selectedItem = item }
                    )
                }

                // 5. Daily Mindful Insight Card
                item {
                    DailyInsightCard(quote = dailyQuote)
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
                    }) {
                        Text("Not Now", color = TextMuted)
                    }
                },
                containerColor = Color(0xFF0C0D12),
                shape = RoundedCornerShape(24.dp)
            )
        }

        // Mandatory Display Over Other Apps Permission Dialog
        if (!hasOverlayPermission && !showPermissionDialog) {
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                ),
                title = {
                    Text(
                        text = "Display Over Other Apps Required",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Display Over Other Apps is a mandatory permission for Awaytime to enforce Focus mode, Pause Before Launch timers, and App Limits.",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            FocusSessionManager.openOverlaySettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Grant Permission", color = TextPrimary, fontWeight = FontWeight.SemiBold)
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

        // Floating Bottom Navigation Bar: Home, Dailyaway, Focus & Settings
        FloatingBottomBar(
            currentTab = currentTab,
            onTabSelected = { tab ->
                currentTab = tab
                when (tab) {
                    "Home" -> selectedItem = null
                    "Dailyaway" -> selectedItem = items.first { it.id == "daily" }
                    "Focus" -> selectedItem = items.first { it.id == "streaks" }
                    "Settings" -> selectedItem = items.first { it.id == "permissions" }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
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
fun TodayBalanceHeroCard(
    todayStats: DailyAwayStats,
    wellbeingData: DailyWellbeingData,
    onClick: () -> Unit
) {
    val totalDayMs = (todayStats.totalAwayMillis + wellbeingData.totalScreenMillis).coerceAtLeast(1L)
    val awayRatio = (todayStats.totalAwayMillis.toFloat() / totalDayMs.toFloat()).coerceIn(0f, 1f)
    val offlinePercent = (awayRatio * 100).toInt()
    val animatedRatio by animateFloatAsState(
        targetValue = awayRatio,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "heroAwayRatio"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        color = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF101920), ObsidianSurface)
                    )
                )
                .padding(20.dp)
        ) {
            // Top Row: TODAY'S BALANCE + delta pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MindfulEmerald)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TODAY'S BALANCE",
                        color = TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                val comp = wellbeingData.comparison
                val badgeText = if (comp != null) {
                    val arrow = if (comp.isReduction) "↘" else "↗"
                    "$arrow ${comp.formattedDiff} (${if (comp.isReduction) "-" else "+"}${kotlin.math.abs(comp.percentChange)}%)"
                } else {
                    "$offlinePercent% offline today"
                }
                val isPositive = comp?.isReduction ?: true

                Surface(
                    color = if (isPositive) MindfulEmeraldBg else Color(0x26F59E0B),
                    shape = CircleShape
                ) {
                    Text(
                        text = badgeText,
                        color = if (isPositive) MindfulEmerald else EnergeticAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Middle Row: Time Away readout + Circular Gauge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Time Away",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 36.sp)) {
                                append("${todayStats.awayHours}")
                            }
                            withStyle(SpanStyle(color = MindfulEmerald, fontWeight = FontWeight.Bold, fontSize = 22.sp)) {
                                append("h ")
                            }
                            withStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 36.sp)) {
                                append("${todayStats.awayMinutes}")
                            }
                            withStyle(SpanStyle(color = MindfulEmerald, fontWeight = FontWeight.Bold, fontSize = 22.sp)) {
                                append("m")
                            }
                        },
                        letterSpacing = (-0.8).sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = TextSecondary)) {
                                append("Screen time: ")
                            }
                            withStyle(SpanStyle(color = ElectricVioletSoft, fontWeight = FontWeight.SemiBold)) {
                                append(wellbeingData.formattedTotalScreenTime)
                            }
                        },
                        fontSize = 13.sp
                    )
                }

                // Circular Offline Gauge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(92.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 9.dp.toPx()
                        drawArc(
                            color = ObsidianSurfaceElevated,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = MindfulEmerald,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedRatio,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$offlinePercent%",
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Offline",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Horizontal Multi-Segment Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(ObsidianSurfaceElevated)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (animatedRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(animatedRatio.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(MindfulEmerald)
                        )
                    }
                    val screenWeight = (1f - animatedRatio).coerceAtLeast(0f)
                    if (screenWeight > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(screenWeight * 0.7f)
                                .fillMaxHeight()
                                .background(ElectricVioletBright)
                        )
                        Box(
                            modifier = Modifier
                                .weight((screenWeight * 0.3f).coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .background(SoftCyan)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MindfulEmerald))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Away (${todayStats.formattedAwayTime()})",
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ElectricVioletBright))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Screen (${wellbeingData.formattedTotalScreenTime})",
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun QuickDetachCard(
    isFocusActive: Boolean,
    onStartFocus: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(22.dp)),
        color = ObsidianSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_hourglass),
                    contentDescription = null,
                    tint = ElectricVioletSoft,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFocusActive) "Focus Active" else "Ready to detach?",
                    color = TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isFocusActive) "Tap to manage active focus session"
                    else "Step away from screens for a 25m reset",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onStartFocus,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFocusActive) MindfulEmerald else ElectricVioletBright,
                    contentColor = Color(0xFF0A0E14)
                ),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_hourglass),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFocusActive) "View" else "Start 25m",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun DailyInsightCard(quote: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        color = ObsidianSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_sparkle),
                contentDescription = null,
                tint = MindfulEmerald,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "\"${quote.lowercase().replaceFirstChar { it.uppercase() }}\"",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    lineHeight = 19.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Awaytime Daily Insight",
                    color = TextSecondary,
                    fontSize = 11.5.sp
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

    val badgeLabel = when (item.id) {
        "daily" -> "Live"
        "pause_launch" -> "10s"
        else -> null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = item.badgeColor),
                onClick = onClick
            ),
        color = ObsidianSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Obsidian squircle icon badge with luminous tint
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurfaceElevated)
                    .border(1.dp, item.badgeColor.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = item.iconRes),
                    contentDescription = null,
                    tint = item.badgeColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (badgeLabel != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = if (item.id == "daily") MindfulEmeraldBg else ObsidianSurfaceElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = badgeLabel,
                                color = if (item.id == "daily") MindfulEmerald else TextSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = "Configure",
                tint = TextMuted,
                modifier = Modifier.size(18.dp)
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
            .border(1.dp, ObsidianBorder, RoundedCornerShape(32.dp)),
        color = BottomNavBg,
        shadowElevation = 20.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BottomNavItem(
                title = "Home",
                iconRes = R.drawable.ic_home,
                isSelected = currentTab == "Home",
                onClick = { onTabSelected("Home") }
            )

            BottomNavItem(
                title = "Dailyaway",
                iconRes = R.drawable.ic_timer,
                isSelected = currentTab == "Dailyaway",
                onClick = { onTabSelected("Dailyaway") }
            )

            BottomNavItem(
                title = "Focus",
                iconRes = R.drawable.ic_hourglass,
                isSelected = currentTab == "Focus",
                onClick = { onTabSelected("Focus") }
            )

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
        targetValue = if (isSelected) ElectricVioletSoft else TextSecondary,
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
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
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
