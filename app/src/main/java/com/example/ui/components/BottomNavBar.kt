package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.NavTab
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraNavBarBg
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary

private data class NavItem(
    val tab: NavTab,
    val icon: ImageVector,
    val labelRes: Int,
)

@Composable
fun SonoraBottomNavBar(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        NavItem(NavTab.LIBRARY, Icons.Rounded.GridView, R.string.nav_library),
        NavItem(NavTab.EQUALIZER, Icons.Rounded.Equalizer, R.string.nav_equalizer),
        NavItem(NavTab.SEARCH, Icons.Rounded.Search, R.string.nav_search),
        NavItem(NavTab.QUEUE, Icons.Rounded.QueueMusic, R.string.nav_queue),
        NavItem(NavTab.SETTINGS, Icons.Rounded.Settings, R.string.nav_settings),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SonoraNavBarBg)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val active = item.tab == selectedTab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(item.tab) }
                    .padding(vertical = 3.dp)
                    .testTag("nav_tab_${item.tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (active) SonoraMintAccent.copy(alpha = 0.16f) else Color.Transparent)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = stringResource(item.labelRes),
                        tint = if (active) SonoraTextPrimary else SonoraTextMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = stringResource(item.labelRes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (active) SonoraTextPrimary else SonoraTextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
