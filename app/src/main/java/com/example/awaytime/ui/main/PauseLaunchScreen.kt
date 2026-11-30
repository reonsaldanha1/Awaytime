package com.example.awaytime.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.awaytime.R
import com.example.awaytime.data.FocusSessionManager
import com.example.awaytime.data.PauseLaunchAppItem
import com.example.awaytime.data.PauseLaunchManager
import com.example.awaytime.theme.PastelTeal
import com.example.awaytime.util.AppIconCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PauseCardBg = Color(0xFF0C0D12)
private val PauseCardBorder = Color(0xFF1C1F28)
private val PauseMutedGray = Color(0xFFA2A9B8)

@Composable
fun PauseLaunchScreen(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var appsList by remember { mutableStateOf<List<PauseLaunchAppItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") } // "All", "Enabled"
    var hasOverlayPerm by remember { mutableStateOf(FocusSessionManager.canDrawOverlays(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = FocusSessionManager.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        appsList = withContext(Dispatchers.IO) {
            PauseLaunchManager.getInstalledApps(context)
        }
        isLoading = false
    }

    BackHandler {
        onDismiss()
    }

    val enabledCount = remember(appsList) { appsList.count { it.isPausedEnabled } }

    val filteredApps = remember(appsList, searchQuery, selectedFilter) {
        appsList.filter { item ->
            val matchesSearch = searchQuery.isBlank() || item.appName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                "Enabled" -> item.isPausedEnabled
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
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
                    text = "Pause Before Launch",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Info Card
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, PauseCardBorder, RoundedCornerShape(24.dp)),
                        color = PauseCardBg
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Mindful 10s Pause",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Shows a 10-second timer & motivational quote before opening selected apps.",
                                        color = PauseMutedGray,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(PastelTeal.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_hourglass),
                                        contentDescription = null,
                                        tint = PastelTeal,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                color = Color(0xFF131922),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (enabledCount > 0) Color(0xFF69E094) else Color(0xFF6B7280))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (enabledCount == 1) "1 app has Pause Before Launch active"
                                        else "$enabledCount apps have Pause Before Launch active",
                                        color = Color(0xFFD0D5E2),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Overlay Permission Warning
                if (!hasOverlayPerm) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, Color(0xFF543025), RoundedCornerShape(18.dp))
                                .clickable { FocusSessionManager.openOverlaySettings(context) },
                            color = Color(0xFF1F120E)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Display Over Other Apps Required",
                                        color = Color(0xFFFFAB91),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Tap to grant permission so Awaytime can show the 10-second pause screen when you open an app.",
                                        color = Color(0xFFD7CCC8),
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Grant",
                                    color = Color(0xFFFFAB91),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps...", color = PauseMutedGray, fontSize = 14.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTeal,
                            unfocusedBorderColor = PauseCardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = PauseCardBg,
                            unfocusedContainerColor = PauseCardBg
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Filter Pills
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PauseFilterChip(
                            label = "All (${appsList.size})",
                            selected = selectedFilter == "All",
                            onClick = { selectedFilter = "All" }
                        )
                        PauseFilterChip(
                            label = "Enabled ($enabledCount)",
                            selected = selectedFilter == "Enabled",
                            onClick = { selectedFilter = "Enabled" }
                        )
                    }
                }

                if (isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PastelTeal, strokeWidth = 2.5.dp)
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, PauseCardBorder, RoundedCornerShape(20.dp)),
                            color = PauseCardBg
                        ) {
                            Text(
                                text = if (selectedFilter == "Enabled") "No apps selected yet. Switch to All to pick apps."
                                else "No matching apps found.",
                                color = PauseMutedGray,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredApps, key = { it.packageName }) { item ->
                        PauseLaunchAppRow(
                            item = item,
                            onToggle = { enabled ->
                                PauseLaunchManager.setPackagePaused(context, item.packageName, enabled)
                                appsList = appsList.map {
                                    if (it.packageName == item.packageName) it.copy(isPausedEnabled = enabled) else it
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .border(
                width = 1.dp,
                color = if (selected) PastelTeal else PauseCardBorder,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        color = if (selected) PastelTeal.copy(alpha = 0.18f) else PauseCardBg
    ) {
        Text(
            text = label,
            color = if (selected) PastelTeal else PauseMutedGray,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun PauseLaunchAppRow(
    item: PauseLaunchAppItem,
    onToggle: (Boolean) -> Unit
) {
    val iconBitmap = remember(item.packageName) {
        AppIconCache.getOrCreate(item.packageName, item.iconDrawable)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = if (item.isPausedEnabled) PastelTeal.copy(alpha = 0.4f) else PauseCardBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onToggle(!item.isPausedEnabled) },
        color = PauseCardBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = item.appName,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1A1E29)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.appName.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appName,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (item.isPausedEnabled) "10s pause before opening" else "Opens immediately",
                    color = if (item.isPausedEnabled) Color(0xFF69E094) else PauseMutedGray,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            SmoothToggleSwitch(
                checked = item.isPausedEnabled,
                onCheckedChange = onToggle,
                activeTrackColor = Color(0xFF69E094),
                activeThumbColor = Color.Black
            )
        }
    }
}
