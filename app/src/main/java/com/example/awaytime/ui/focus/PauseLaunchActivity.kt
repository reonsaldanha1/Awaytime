package com.example.awaytime.ui.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.awaytime.R
import com.example.awaytime.data.MotivationalQuotes
import com.example.awaytime.data.PauseLaunchManager
import com.example.awaytime.util.AppIconCache
import kotlinx.coroutines.delay

class PauseLaunchActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
    }

    private var targetPackage by mutableStateOf("")
    private var sessionTrigger by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        targetPackage = intent?.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        sessionTrigger++

        setContent {
            PauseLaunchCountdownScreen(
                packageName = targetPackage,
                sessionTrigger = sessionTrigger,
                onRefreshQuote = { sessionTrigger++ },
                onCloseAndGoHome = {
                    if (targetPackage.isNotBlank()) {
                        PauseLaunchManager.markDismissed(targetPackage)
                    }
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(homeIntent)
                    finish()
                },
                onTimerFinished = {
                    if (targetPackage.isNotBlank()) {
                        PauseLaunchManager.grantPass(targetPackage)
                        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        }
                        if (launchIntent != null) {
                            startActivity(launchIntent)
                        }
                    }
                    finish()
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        sessionTrigger++
    }
}

@Composable
fun PauseLaunchCountdownScreen(
    packageName: String,
    sessionTrigger: Int,
    onRefreshQuote: () -> Unit,
    onCloseAndGoHome: () -> Unit,
    onTimerFinished: () -> Unit
) {
    val context = LocalContext.current
    val totalSeconds = PauseLaunchManager.PAUSE_DURATION_SECONDS
    var secondsLeft by remember(packageName) { mutableIntStateOf(totalSeconds) }
    var hasLaunched by remember(packageName) { mutableStateOf(false) }

    val currentQuote = remember(sessionTrigger) {
        MotivationalQuotes.getRandomQuote()
    }

    val appLabel = remember(packageName) {
        if (packageName.isNotBlank()) {
            try {
                val pm = context.packageManager
                val ai = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(ai).toString()
            } catch (e: Exception) {
                packageName
            }
        } else "App"
    }

    val appIconBitmap = remember(packageName) {
        if (packageName.isNotBlank()) {
            AppIconCache.getOrLoadFromPackageManager(context, packageName)
        } else null
    }

    BackHandler {
        onCloseAndGoHome()
    }

    LaunchedEffect(packageName) {
        secondsLeft = totalSeconds
        hasLaunched = false
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        if (!hasLaunched) {
            hasLaunched = true
            onTimerFinished()
        }
    }

    val progressTarget = secondsLeft.toFloat() / totalSeconds.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 900, easing = LinearEasing),
        label = "pauseProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            // App Badge Pill
            Surface(
                color = Color(0xFF11141D),
                shape = CircleShape,
                modifier = Modifier.border(1.dp, Color(0xFF1F2534), CircleShape)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    if (appIconBitmap != null) {
                        Image(
                            bitmap = appIconBitmap,
                            contentDescription = appLabel,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "Opening $appLabel",
                        color = Color(0xFFD0D5E2),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // 10-Second Circular Countdown Ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(164.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    drawArc(
                        color = Color(0xFF1A1F2B),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFF69E094),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$secondsLeft",
                        color = Color.White,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (secondsLeft == 1) "second" else "seconds",
                        color = Color(0xFF8E95A5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Motivational Quote (Dot Matrix Font)
            val dotMatrixFont = remember { FontFamily(Font(R.font.dot_matrix)) }
            AnimatedContent(
                targetState = currentQuote,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))
                        .togetherWith(fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)))
                },
                label = "pauseQuoteTransition"
            ) { quote ->
                Text(
                    text = quote,
                    color = Color.White,
                    fontFamily = dotMatrixFont,
                    fontSize = if (quote.length > 50) 18.sp else 21.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 1.2.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = if (quote.length > 50) 27.sp else 31.sp,
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onRefreshQuote
                        )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Take a deep breath. Do you really need to open $appLabel right now?",
                color = Color(0xFF8E95A5),
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Close Button before timer ends
            Button(
                onClick = onCloseAndGoHome,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF5252),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_home),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Close & Stay Focused",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
