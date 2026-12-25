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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyBlock
import com.akhm.study.domain.StudyTime
import com.akhm.study.ui.theme.GlassPanel
import com.akhm.study.ui.theme.GlassTextField
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import com.akhm.study.ui.theme.PrimaryGradientButton
import java.time.LocalDate

@Composable
fun HistoryScreen(
    archive: StudyArchive,
    nowMs: Long,
    onAddMissedBlock: (startMs: Long, endMs: Long, subject: String, onDone: () -> Unit) -> Unit,
    onSoftDeleteBlock: (blockId: String) -> Unit,
    onRestoreBlock: (blockId: String) -> Unit,
    onShowError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    val visibleBlocks = remember(archive.blocks) { archive.visibleBlocks().reversed() }
    val deletedBlocks = remember(archive.blocks) { archive.deletedBlocks() }
    val grouped = remember(visibleBlocks) {
        val map = LinkedHashMap<LocalDate, MutableList<StudyBlock>>()
        for (block in visibleBlocks) {
            val day = StudyTime.dayKey(block.startMs)
            map.getOrPut(day) { mutableListOf() }.add(block)
        }
        map
    }

    var missedExpanded by remember { mutableStateOf(false) }
    var trashExpanded by remember { mutableStateOf(false) }
    var startInput by remember { mutableStateOf("") }
    var endInput by remember { mutableStateOf("") }
    var missedSubject by remember { mutableStateOf("") }
    var pendingDeleteBlock by remember { mutableStateOf<StudyBlock?>(null) }

    pendingDeleteBlock?.let { block ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBlock = null },
            title = { Text("Move to recovery bin?") },
            text = {
                Text(
                    "Move this ${StudyTime.formatDuration(block.totalDurationMs)} study block to the recovery bin? You can restore it anytime."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSoftDeleteBlock(block.id)
                        pendingDeleteBlock = null
                    }
                ) {
                    Text("Move to bin", color = colors.red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBlock = null }) {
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
                    text = "YOUR TIMELINE",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "Study history",
                    color = colors.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            NeonPill(text = "${visibleBlocks.size} RECORDS")
        }

        Spacer(modifier = Modifier.height(14.dp))
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(18.dp)
        ) {
            // Expandable missed block card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.ink.copy(alpha = 0.03f))
                    .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = if (missedExpanded) "− Add a missed study block" else "＋ Add a missed study block",
                    color = colors.ink,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { missedExpanded = !missedExpanded }
                )
                AnimatedVisibility(visible = missedExpanded) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            text = "Format: YYYY-MM-DDTHH:MM (India time, 24-hour)",
                            color = colors.muted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        GlassTextField(
                            value = startInput,
                            onValueChange = { startInput = it },
                            label = "START TIME · INDIA",
                            placeholder = "2026-12-26T09:00",
                            maxLength = 19
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        GlassTextField(
                            value = endInput,
                            onValueChange = { endInput = it },
                            label = "END TIME · INDIA",
                            placeholder = "2026-12-26T10:30",
                            maxLength = 19
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        GlassTextField(
                            value = missedSubject,
                            onValueChange = { missedSubject = it },
                            label = "SUBJECT",
                            placeholder = "Optional subject",
                            maxLength = StudyTime.MAX_SUBJECT_TEXT
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        PrimaryGradientButton(
                            text = "Add block to history",
                            onClick = {
                                val s = StudyTime.parseIndiaLocal(startInput)
                                val e = StudyTime.parseIndiaLocal(endInput)
                                if (s == null || e == null) {
                                    onShowError("Use strict YYYY-MM-DDTHH:MM format (e.g. 2026-12-26T09:00).")
                                } else {
                                    onAddMissedBlock(s, e, missedSubject) {
                                        startInput = ""
                                        endInput = ""
                                        missedSubject = ""
                                        missedExpanded = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Active unfinished session banner
            archive.active?.let { active ->
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(colors.amber.copy(alpha = 0.08f))
                        .border(1.dp, colors.amber.copy(alpha = 0.30f), RoundedCornerShape(15.dp))
                        .padding(13.dp)
                ) {
                    Text(
                        text = "Active session not yet saved",
                        color = colors.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "${StudyTime.formatDuration(active.elapsedAt(nowMs))} elapsed · finish it from the Timer tab.",
                        color = colors.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (grouped.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(17.dp))
                        .border(1.dp, colors.line, RoundedCornerShape(17.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No study blocks yet",
                        color = colors.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Your finished sessions will appear here.",
                        color = colors.muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            } else {
                grouped.forEach { (day, items) ->
                    val daySum = items.sumOf { it.totalDurationMs }
                    Text(
                        text = "${StudyTime.formatIndiaDate(day).uppercase()} · ${StudyTime.formatDuration(daySum)}",
                        color = colors.cyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                    )
                    items.forEach { block ->
                        StudyBlockCard(
                            block = block,
                            isDeleted = false,
                            onAction = { pendingDeleteBlock = block }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            if (deletedBlocks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.ink.copy(alpha = 0.03f))
                        .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { trashExpanded = !trashExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Deleted records · recovery bin",
                            color = colors.ink,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                        NeonPill(text = "${deletedBlocks.size}", tone = PillTone.WARN)
                    }
                    AnimatedVisibility(visible = trashExpanded) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Text(
                                text = "Deleted blocks stay here until you erase the archive.",
                                color = colors.muted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            deletedBlocks.forEach { block ->
                                StudyBlockCard(
                                    block = block,
                                    isDeleted = true,
                                    onAction = { onRestoreBlock(block.id) }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyBlockCard(
    block: StudyBlock,
    isDeleted: Boolean,
    onAction: () -> Unit
) {
    val colors = LocalAkhmColors.current
    val startDay = StudyTime.dayKey(block.startMs)
    val endDay = StudyTime.dayKey(block.endMs)
    val tags = buildList {
        add(block.subject.ifBlank { "No subject" })
        if (block.pauseCount > 0) add("${block.pauseCount} pause(s)")
        if (block.pausedDurationMs > 0L) add("${StudyTime.formatDuration(block.pausedDurationMs)} paused")
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(colors.ink.copy(alpha = 0.03f))
            .border(1.dp, colors.line, RoundedCornerShape(17.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = "${StudyTime.formatIndiaTime(block.startMs)} → ${StudyTime.formatIndiaTime(block.endMs)}",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = buildString {
                    append(StudyTime.formatIndiaDate(block.startMs))
                    if (startDay != endDay) {
                        append(" · ended ")
                        append(StudyTime.formatIndiaDate(block.endMs))
                    }
                },
                color = colors.muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 3.dp)
            )
            Text(
                text = tags,
                color = colors.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = StudyTime.formatDuration(block.totalDurationMs),
                color = colors.mint,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isDeleted) "Restore" else "Delete",
                color = if (isDeleted) colors.cyan else colors.red,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.ink.copy(alpha = 0.04f))
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
