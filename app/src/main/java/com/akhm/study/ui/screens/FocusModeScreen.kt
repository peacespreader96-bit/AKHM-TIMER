package com.akhm.study.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyTime
import com.akhm.study.ui.theme.IconGlassButton
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import com.akhm.study.ui.theme.PrimaryGradientButton
import com.akhm.study.ui.theme.SoftActionButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusModeScreen(
    archive: StudyArchive,
    nowMs: Long,
    onToggleSession: (subject: String) -> Unit,
    onFinishSession: (subject: String) -> Unit,
    onExitFocus: () -> Unit
) {
    val colors = LocalAkhmColors.current
    val view = LocalView.current
    val active = archive.active
    val isRunning = active?.isRunning == true
    val elapsedMs = active?.elapsedAt(nowMs) ?: 0L
    val subject = active?.subject.orEmpty()

    BackHandler(onBack = onExitFocus)

    DisposableEffect(view, isRunning) {
        view.keepScreenOn = isRunning
        onDispose { view.keepScreenOn = false }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        IconGlassButton(
            symbol = "✕",
            contentDescription = "Exit focus mode",
            onClick = onExitFocus,
            modifier = Modifier.align(Alignment.TopEnd)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NeonPill(
                text = when {
                    isRunning -> "● FOCUS MODE ACTIVE"
                    active != null -> "Ⅱ SESSION PAUSED"
                    else -> "● STANDBY"
                },
                tone = when {
                    isRunning -> PillTone.LIVE
                    active != null -> PillTone.WARN
                    else -> PillTone.NEUTRAL
                },
                showPulseDot = isRunning
            )
            if (subject.isNotBlank()) {
                Text(
                    text = subject,
                    color = colors.cyan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.cyan.copy(alpha = 0.18f),
                                colors.violet.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                }
                Text(
                    text = StudyTime.formatClock(elapsedMs),
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 68.sp,
                        letterSpacing = (-3).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = "${StudyTime.formatIndiaTime(nowMs).uppercase()} IST",
                color = colors.muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                letterSpacing = 1.6.sp
            )
            Spacer(modifier = Modifier.height(30.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrimaryGradientButton(
                    text = when {
                        active == null -> "Start studying"
                        isRunning -> "Pause session"
                        else -> "Resume session"
                    },
                    onClick = { onToggleSession(subject) }
                )
                if (active != null) {
                    SoftActionButton(
                        text = "Finish & save",
                        onClick = { onFinishSession(subject) }
                    )
                }
            }
        }
    }
}
