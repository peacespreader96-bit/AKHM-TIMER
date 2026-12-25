package com.akhm.study.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akhm.study.domain.StudyStats
import com.akhm.study.domain.StudyTime
import com.akhm.study.ui.theme.DangerActionButton
import com.akhm.study.ui.theme.GhostActionButton
import com.akhm.study.ui.theme.GlassPanel
import com.akhm.study.ui.theme.GlassTextField
import com.akhm.study.ui.theme.KeyValueRow
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.MetricGlassCard
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import com.akhm.study.ui.theme.PrimaryGradientButton
import com.akhm.study.ui.theme.SoftActionButton
import java.util.Locale

@Composable
fun StatsScreen(
    stats: StudyStats,
    walActive: Boolean,
    storageError: String?,
    hasPhotos: Boolean,
    onExportPdf: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onEditProfile: () -> Unit,
    onRemovePhotos: () -> Unit,
    onOpenAbout: () -> Unit,
    onEraseArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    var eraseExpanded by remember { mutableStateOf(false) }
    var eraseText by remember { mutableStateOf("") }
    var showEraseDialog by remember { mutableStateOf(false) }

    if (showEraseDialog) {
        AlertDialog(
            onDismissRequest = { showEraseDialog = false },
            title = { Text("Permanently erase archive?") },
            text = { Text("All study blocks, streaks, profile names, and saved photos will be permanently deleted from this device. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEraseDialog = false
                        eraseText = ""
                        eraseExpanded = false
                        onEraseArchive()
                    }
                ) {
                    Text("Erase forever", color = colors.red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEraseDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "SIGNAL, NOT NOISE",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "Your statistics",
                    color = colors.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            NeonPill(text = "LIVE TOTALS", tone = PillTone.INFO)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricGlassCard(
                label = "TOTAL STUDY TIME",
                value = StudyTime.formatDuration(stats.totalMs),
                description = "Exact interval durations",
                modifier = Modifier.weight(1f)
            )
            MetricGlassCard(
                label = "STUDY BLOCKS",
                value = stats.blocks.size.toString(),
                description = "Saved, non-deleted blocks",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Text(
                text = "Overview",
                color = colors.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val overview = listOf(
                "Study days" to stats.studiedDaysCount.toString(),
                "Average per studied day" to StudyTime.formatDuration(stats.averagePerStudiedDayMs),
                "Longest block" to StudyTime.formatDuration(stats.longestBlockMs),
                "Current streak" to "${stats.currentStreakDays} days",
                "Longest streak" to "${stats.longestStreakDays} days"
            )
            overview.forEachIndexed { idx, (k, v) ->
                KeyValueRow(keyText = k, valueText = v, showDivider = idx < overview.lastIndex)
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "By month",
                color = colors.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val months = stats.months.entries.sortedByDescending { it.key }
            if (months.isEmpty()) {
                Text("No records yet.", color = colors.muted, fontSize = 12.sp)
            } else {
                months.forEachIndexed { idx, (ym, ms) ->
                    KeyValueRow(
                        keyText = StudyTime.formatMonthYear(ym),
                        valueText = StudyTime.formatDuration(ms),
                        showDivider = idx < months.lastIndex
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "By subject",
                color = colors.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val subjects = stats.subjects.entries.sortedByDescending { it.value }
            if (subjects.isEmpty()) {
                Text("No records yet.", color = colors.muted, fontSize = 12.sp)
            } else {
                subjects.forEachIndexed { idx, (sub, ms) ->
                    KeyValueRow(
                        keyText = sub,
                        valueText = StudyTime.formatDuration(ms),
                        showDivider = idx < subjects.lastIndex
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.ink.copy(alpha = 0.03f))
                    .border(1.dp, colors.line, RoundedCornerShape(15.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = if (storageError == null) "Offline SQLite Vault" else "Vault Error",
                        color = if (storageError == null) colors.ink else colors.red,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = storageError
                            ?: if (walActive) "WAL mode active · Zero network access · Automatic atomic saves." else "Local SQLite active · Zero network access.",
                        color = colors.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                NeonPill(
                    text = if (storageError == null) "OFFLINE" else "ERROR",
                    tone = if (storageError == null) PillTone.LIVE else PillTone.WARN
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "PORTABLE ARCHIVE",
            color = colors.muted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp
        )
        Text(
            text = "Backup & reports",
            color = colors.ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryGradientButton(
                    text = "Export report / Save as PDF ↗",
                    onClick = onExportPdf,
                    modifier = Modifier.fillMaxWidth()
                )
                SoftActionButton(
                    text = "Download complete backup (.json)",
                    onClick = onExportBackup,
                    modifier = Modifier.fillMaxWidth()
                )
                SoftActionButton(
                    text = "Restore / merge a backup",
                    onClick = onRestoreBackup,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Backups use v3 study-hour-flow-backup JSON (including saved & deleted blocks, active session, profile, and photos). Restoring merges safely without silently overwriting your archive.",
                    color = colors.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                GhostActionButton(
                    text = "Change names",
                    onClick = onEditProfile,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasPhotos) {
                    GhostActionButton(
                        text = "Remove saved photos",
                        onClick = onRemovePhotos,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                GhostActionButton(
                    text = "About AKHM",
                    onClick = onOpenAbout,
                    modifier = Modifier.fillMaxWidth()
                )

                // Danger Zone
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.ink.copy(alpha = 0.03f))
                        .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Permanently erase this archive",
                        color = colors.red,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { eraseExpanded = !eraseExpanded }
                    )
                    AnimatedVisibility(visible = eraseExpanded) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Text(
                                text = "Download a backup first. This removes all data from this device and cannot be undone.",
                                color = colors.muted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            GlassTextField(
                                value = eraseText,
                                onValueChange = { eraseText = it.uppercase(Locale.ROOT) },
                                label = "TYPE ERASE TO CONFIRM",
                                placeholder = "ERASE",
                                maxLength = 10
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            DangerActionButton(
                                text = "Erase this archive",
                                enabled = eraseText.trim().uppercase(Locale.ROOT) == "ERASE",
                                onClick = { showEraseDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
