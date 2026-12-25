package com.akhm.study.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.akhm.study.BuildConfig
import com.akhm.study.R
import com.akhm.study.ui.theme.GlassPanel
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import com.akhm.study.ui.theme.SoftActionButton

@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    onOpenLinkError: (String) -> Unit
) {
    val colors = LocalAkhmColors.current
    val uriHandler = LocalUriHandler.current
    val igUrl = stringResource(R.string.about_instagram_url)

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            elevated = true,
            contentPadding = PaddingValues(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                NeonPill(text = "OFFLINE STUDY VAULT", tone = PillTone.INFO, showPulseDot = true)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    color = colors.ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.about_developer),
                    color = colors.ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = stringResource(R.string.welcome_follow_prompt),
                    color = colors.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = stringResource(R.string.welcome_instagram_label),
                    color = colors.cyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clickable {
                            runCatching { uriHandler.openUri(igUrl) }
                                .onFailure { onOpenLinkError("No browser installed to open Instagram.") }
                        }
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "100% Permanent Offline · Zero Network Permissions · SQLite WAL · Native Compose & PDF",
                    color = colors.muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Open-Source Credits\n• Jetpack Compose & AndroidX — Apache-2.0\n• Kotlin & Coroutines — Apache-2.0",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(18.dp))
                SoftActionButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
