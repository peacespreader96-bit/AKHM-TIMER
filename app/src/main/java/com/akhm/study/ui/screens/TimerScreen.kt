package com.akhm.study.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyStats
import com.akhm.study.domain.StudyTime
import com.akhm.study.ui.theme.GlassPanel
import com.akhm.study.ui.theme.GlassTextField
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.MetricGlassCard
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import com.akhm.study.ui.theme.PrimaryGradientButton
import com.akhm.study.ui.theme.SoftActionButton
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    archive: StudyArchive,
    stats: StudyStats,
    nowMs: Long,
    recoveredAtBoot: Boolean,
    photoBitmaps: List<Bitmap>,
    onToggleSession: (subject: String) -> Unit,
    onFinishSession: (subject: String) -> Unit,
    onSubjectChanged: (subject: String) -> Unit,
    onPickPhotos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    val active = archive.active
    val isRunning = active?.isRunning == true
    val elapsedMs = active?.elapsedAt(nowMs) ?: 0L

    var subjectText by remember(active?.id) { mutableStateOf(active?.subject.orEmpty()) }

    LaunchedEffect(subjectText, active?.id) {
        if (active != null && subjectText != active.subject) {
            delay(300L)
            onSubjectChanged(subjectText)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NeonPill(
                    text = when {
                        isRunning -> "NEURAL FOCUS ENGINE · LIVE"
                        active != null -> "SESSION PAUSED · READY TO RESUME"
                        else -> "FOCUS ENGINE READY"
                    },
                    tone = if (isRunning) PillTone.LIVE else PillTone.INFO,
                    showPulseDot = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = archive.profile?.timerName ?: "Study timer",
                    color = colors.ink,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "STUDY ARCHIVE FOR ${(archive.profile?.name ?: "").uppercase()}",
                    color = colors.muted,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonPill(
                        text = when {
                            isRunning -> "● SESSION ACTIVE"
                            active != null -> "Ⅱ SESSION PAUSED"
                            else -> "● STANDBY"
                        },
                        tone = when {
                            isRunning -> PillTone.LIVE
                            active != null -> PillTone.WARN
                            else -> PillTone.NEUTRAL
                        }
                    )
                    NeonPill(
                        text = "${StudyTime.formatIndiaTime(nowMs).uppercase()} IST",
                        tone = PillTone.NEUTRAL
                    )
                    if (recoveredAtBoot && active != null) {
                        NeonPill(text = "SESSION RECOVERED", tone = PillTone.WARN)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.cyan.copy(alpha = 0.14f),
                                    colors.violet.copy(alpha = 0.06f),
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
                            fontSize = 52.sp,
                            letterSpacing = (-2).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = "HH : MM : SS  /  ELAPSED FOCUS TIME",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.8.sp
                )

                Spacer(modifier = Modifier.height(18.dp))
                GlassTextField(
                    value = subjectText,
                    onValueChange = { subjectText = it },
                    label = "CURRENT SUBJECT",
                    placeholder = "Optional · e.g. Mathematics",
                    maxLength = StudyTime.MAX_SUBJECT_TEXT,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrimaryGradientButton(
                        text = when {
                            active == null -> "Start studying"
                            isRunning -> "Pause session"
                            else -> "Resume session"
                        },
                        onClick = { onToggleSession(subjectText) }
                    )
                    if (active != null) {
                        SoftActionButton(
                            text = "Finish & save",
                            onClick = { onFinishSession(subjectText) }
                        )
                    }
                }

                Text(
                    text = "Your timer stays accurate in the background and across restarts.",
                    color = colors.muted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    photoBitmaps.forEachIndexed { idx, bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Saved personal photo ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .border(1.dp, colors.line2, RoundedCornerShape(17.dp))
                        )
                    }
                    if (photoBitmaps.size < StudyTime.MAX_PHOTOS) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(13.dp))
                                .border(1.dp, colors.line2, RoundedCornerShape(13.dp))
                                .clickable(onClick = onPickPhotos)
                                .padding(horizontal = 13.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "＋ Add a photo",
                                color = colors.cyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "YOUR MOMENTUM",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "Study at a glance",
                    color = colors.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            NeonPill(text = stats.todayDate.toString())
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricGlassCard(
                label = "TODAY'S FOCUS",
                value = StudyTime.formatDuration(stats.todayCombinedMs),
                description = "Time studied in India time",
                modifier = Modifier.weight(1f)
            )
            MetricGlassCard(
                label = "ALL-TIME TOTAL",
                value = StudyTime.formatDuration(stats.totalMs),
                description = "Across saved study blocks",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
