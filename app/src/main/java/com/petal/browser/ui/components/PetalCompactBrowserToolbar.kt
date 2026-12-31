package com.petal.browser.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.petal.browser.R
import com.petal.browser.unit.PetalBrowserUtils

@Composable
fun PetalCompactBrowserToolbar(
    url: String,
    title: String,
    favicon: Bitmap?,
    progress: Float,
    isIncognito: Boolean,
    isLoading: Boolean,
    isBottom: Boolean,
    tabCount: Int,
    onHomeClick: () -> Unit,
    onAddressClick: () -> Unit,
    onNewTabClick: () -> Unit,
    onTabsClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onHomeClick, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = stringResource(R.string.bar_home),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            AddressPill(
                url = if (PetalBrowserUtils.isHomePage(url)) "" else url,
                title = title,
                favicon = favicon,
                progress = progress,
                isIncognito = isIncognito,
                isLoading = isLoading,
                onAddressClick = onAddressClick,
                isBottom = isBottom,
                inMergedBar = true,
                isLiquidGlass = false,
                modifier = Modifier.weight(1f)
            )

            IconButton(onClick = onNewTabClick, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.bar_new_tab),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            val tabsDescription = stringResource(R.string.bar_tabs_count, tabCount)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onTabsClick)
                    .semantics {
                        contentDescription = tabsDescription
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(32.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(9.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tabCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.ui_show_more_options),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
