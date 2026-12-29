package com.mocas.ui.components.bar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocas.ui.model.BadgeStyle
import com.mocas.ui.model.BottomNavigationStyle
import com.mocas.ui.model.BottomNavTab

@Composable
fun SnapBottomNavBar(
    selectedTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
    pendingEventCount: Int = 0,
    badgeStyle: BadgeStyle = BadgeStyle.NUMBER,
    navigationStyle: BottomNavigationStyle = BottomNavigationStyle.STANDARD,
    showLabels: Boolean = true
) {
    when (navigationStyle) {
        BottomNavigationStyle.STANDARD -> StandardBottomNavigation(
            selectedTab, onTabSelected, modifier, pendingEventCount, badgeStyle, showLabels
        )
        BottomNavigationStyle.TOOLBAR -> ToolbarBottomNavigation(
            selectedTab, onTabSelected, modifier, pendingEventCount, badgeStyle, showLabels
        )
    }
}

@Composable
private fun StandardBottomNavigation(
    selectedTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit,
    modifier: Modifier,
    pendingEventCount: Int,
    badgeStyle: BadgeStyle,
    showLabels: Boolean
) {
    Surface(modifier = modifier.fillMaxWidth()) {
        NavigationBar(
            modifier = Modifier,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp
        ) {
            BottomNavTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.25f else 1f,
                    animationSpec = spring(dampingRatio = 0.4f, stiffness = 400f),
                    label = "standardNavIconScale"
                )
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}").padding(vertical = 2.dp),
                    icon = {
                        BadgedBox(badge = { EventBadge(tab, pendingEventCount, badgeStyle) }) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.titleRes),
                                modifier = Modifier.size(24.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                            )
                        }
                    },
                    label = if (showLabels) {
                        {
                            Text(
                                text = stringResource(tab.titleRes),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    } else null,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
private fun ToolbarBottomNavigation(
    selectedTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit,
    modifier: Modifier,
    pendingEventCount: Int,
    badgeStyle: BadgeStyle,
    showLabels: Boolean
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.4f, stiffness = 400f),
                    label = "toolbarNavIconScale"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_tab_${tab.name.lowercase()}")
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 2.dp, vertical = if (showLabels) 5.dp else 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BadgedBox(badge = { EventBadge(tab, pendingEventCount, badgeStyle) }) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.titleRes),
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(21.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                        )
                    }
                    if (showLabels) {
                        Text(
                            text = stringResource(tab.titleRes),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventBadge(tab: BottomNavTab, pendingEventCount: Int, badgeStyle: BadgeStyle) {
    if (tab == BottomNavTab.EVENTOS && pendingEventCount > 0) {
        when (badgeStyle) {
            BadgeStyle.DOT -> Badge(containerColor = MaterialTheme.colorScheme.error)
            BadgeStyle.NUMBER -> Badge(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = Color.White
            ) { Text(pendingEventCount.toString()) }
            BadgeStyle.NONE -> Unit
        }
    }
}
