package com.symbiux.memory.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.LightText
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import com.symbiux.memory.ui.theme.LocalReduceMotion

// Main bottom tabs for Memory matching the attached Light and Dark mockups.
enum class MemoryTab(
    val labelRes: Int,
    val testTag: String
) {
    PHOTOS(
        labelRes = R.string.nav_photos,
        testTag = "tab_photos"
    ),
    ALBUMS(
        labelRes = R.string.nav_albums,
        testTag = "tab_albums"
    ),
    SHARE(
        labelRes = R.string.nav_share,
        testTag = "tab_share"
    )
}

// Floating dark pill navigation bar with white active pill and black text,
// matching 01-Photos, 03-Albums, 19-Photos-dark, and 20-Albums-dark.
@Composable
fun FloatingBottomBar(
    selectedTab: MemoryTab,
    onTabSelected: (MemoryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val isDark = LocalIsDarkTheme.current
    val containerColor = if (isDark) FloatingPillDark else FloatingPillLight

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 28.dp, vertical = 16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = containerColor,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .testTag("floating_bottom_bar")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                MemoryTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val label = stringResource(tab.labelRes)
                    val targetBg = if (isSelected) Color.White else Color.Transparent
                    val targetFg = if (isSelected) LightText else Color.White

                    val pillColor = if (reduceMotion) {
                        targetBg
                    } else {
                        val anim by animateColorAsState(targetBg, spring(), label = "tabBg")
                        anim
                    }
                    val contentColor = if (reduceMotion) {
                        targetFg
                    } else {
                        val anim by animateColorAsState(targetFg, spring(), label = "tabFg")
                        anim
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillColor)
                            .clickable(
                                role = Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = { onTabSelected(tab) }
                            )
                            .semantics {
                                selected = isSelected
                                contentDescription = label
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag(tab.testTag)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
