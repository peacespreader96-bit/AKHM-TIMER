package com.akhm.study.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akhm.study.R
import com.akhm.study.domain.StudyProfile
import com.akhm.study.domain.StudyTime
import com.akhm.study.ui.theme.GlassPanel
import com.akhm.study.ui.theme.GlassTextField
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import com.akhm.study.ui.theme.PrimaryGradientButton

@Composable
fun SetupScreen(
    existingProfile: StudyProfile?,
    onSaveProfile: (name: String, timerName: String) -> Unit,
    onOpenLinkError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    val uriHandler = LocalUriHandler.current
    val igUrl = stringResource(R.string.about_instagram_url)

    var name by remember(existingProfile) { mutableStateOf(existingProfile?.name.orEmpty()) }
    var timerName by remember(existingProfile) { mutableStateOf(existingProfile?.timerName.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .padding(top = 12.dp),
        contentPadding = PaddingValues(24.dp)
    ) {
        NeonPill(
            text = "INITIALIZE YOUR ARCHIVE",
            tone = PillTone.INFO,
            showPulseDot = true
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.ink)) { append("Your hours.\n") }
                withStyle(SpanStyle(color = colors.cyan)) { append("Your progress.") }
            },
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Set up your private AKHM study space. Everything works 100% offline and saves directly on this device.",
            color = colors.muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(20.dp))

        GlassTextField(
            value = name,
            onValueChange = {
                name = it
                validationError = null
            },
            label = "YOUR NAME",
            placeholder = "e.g. Afroz",
            maxLength = StudyTime.MAX_PROFILE_TEXT
        )
        Spacer(modifier = Modifier.height(14.dp))
        GlassTextField(
            value = timerName,
            onValueChange = {
                timerName = it
                validationError = null
            },
            label = "NAME YOUR TIMER",
            placeholder = "e.g. Deep work",
            maxLength = StudyTime.MAX_PROFILE_TEXT
        )

        if (validationError != null) {
            Text(
                text = validationError!!,
                color = colors.red,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        PrimaryGradientButton(
            text = if (existingProfile == null) "Create my study space ↗" else "Save changes ↗",
            onClick = {
                if (name.trim().isEmpty() || timerName.trim().isEmpty()) {
                    validationError = "Enter both your name and a timer name."
                } else {
                    onSaveProfile(name, timerName)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))
        Column {
            Text(
                text = "Zero internet permission. Your study logs never leave this device unless you export a backup.",
                color = colors.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${stringResource(R.string.welcome_credit)} · ${stringResource(R.string.welcome_instagram_label)}",
                color = colors.cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable {
                    runCatching { uriHandler.openUri(igUrl) }
                        .onFailure { onOpenLinkError("No browser installed to open Instagram.") }
                }
            )
        }
    }
}
