package com.akhm.study.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akhm.study.ui.AkhmRoute
import com.akhm.study.ui.theme.LocalAkhmColors

private data class NavItem(
    val route: AkhmRoute,
    val label: String
)

private val NAV_ITEMS = listOf(
    NavItem(AkhmRoute.TIMER, "◉ Timer"),
    NavItem(AkhmRoute.HISTORY, "⌁ History"),
    NavItem(AkhmRoute.STATS, "▤ Totals")
)

@Composable
fun FloatingNavBar(
    currentRoute: AkhmRoute,
    onSelect: (AkhmRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAkhmColors.current
    val outerShape = RoundedCornerShape(19.dp)
    val activeShape = RoundedCornerShape(13.dp)
    val activeBrush = remember(colors.cyan, colors.violet) {
        Brush.horizontalGradient(
            listOf(colors.cyan.copy(alpha = 0.17f), colors.violet.copy(alpha = 0.16f))
        )
    }

    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clip(outerShape)
            .background(colors.navSurface)
            .border(1.dp, colors.line2, outerShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (item in NAV_ITEMS) {
            val selected = currentRoute == item.route
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 96.dp, minHeight = 46.dp)
                    .clip(activeShape)
                    .then(
                        if (selected) {
                            Modifier
                                .background(activeBrush)
                                .border(1.dp, colors.line2, activeShape)
                        } else {
                            Modifier.background(Color.Transparent)
                        }
                    )
                    .clickable(role = Role.Tab) { onSelect(item.route) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.label,
                    color = if (selected) colors.ink else colors.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                )
            }
        }
    }
}
