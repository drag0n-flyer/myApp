package org.example.app.ui.nav

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.VerticalDivider
import org.example.app.core.layout.PaneLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/** Bottom bar plus one destination per tab. Later tasks pass real screens as [tabContent]. */
@Composable
fun MainTabs(
    modifier: Modifier = Modifier,
    /** The tabs shown; the live build hides Calls until E6. */
    tabs: List<MainTab> = MainTab.entries,
    /** Wide windows: a navigation rail at the start replaces the bottom bar (the Mac sidebar, spec 6.9). */
    rail: Boolean = false,
    /** Wide windows: the pane beside the tab's list (the open chat); null shows the tabs alone. */
    detail: (@Composable () -> Unit)? = null,
    tabContent: @Composable (MainTab) -> Unit,
) {
    val navController = rememberNavController()
    val reduce = rememberReduceMotion()
    val entry by navController.currentBackStackEntryAsState()
    val current = MainTab.fromRoute(entry?.destination?.route) ?: MainTab.start

    val select = { tab: MainTab ->
        if (tab != current) {
            navController.navigate(tab.route) {
                popUpTo(MainTab.start.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val host: @Composable (Modifier) -> Unit = { hostModifier ->
        // The tab's content cross-fades (not the library's slow default).
        NavHost(
            navController, startDestination = MainTab.start.route, modifier = hostModifier,
            enterTransition = { fadeIn(Motion.standard(reduce)) }, exitTransition = { fadeOut(Motion.exit(reduce)) },
            popEnterTransition = { fadeIn(Motion.standard(reduce)) }, popExitTransition = { fadeOut(Motion.exit(reduce)) },
        ) {
            for (tab in tabs) composable(tab.route) { tabContent(tab) }
        }
    }

    if (rail) {
        Row(modifier.fillMaxSize()) {
            NavigationRail {
                Spacer(Modifier.weight(1f))
                for (tab in tabs) {
                    NavigationRailItem(
                        selected = tab == current,
                        onClick = { select(tab) },
                        icon = { TabIcon(if (tab == current) tab.icon else tab.iconOutline, tab == current, reduce) },
                        label = { TabLabel(stringResource(tab.label)) },
                        colors = NavigationRailItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            VerticalDivider()
            host(Modifier.width(PaneLayout.LIST_PANE_DP.dp).fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars))
            if (detail != null) {
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) { detail() }
            }
        }
        return
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar {
                for (tab in tabs) {
                    NavigationBarItem(
                        selected = tab == current,
                        onClick = { select(tab) },
                        icon = { TabIcon(if (tab == current) tab.icon else tab.iconOutline, tab == current, reduce) },
                        label = { TabLabel(stringResource(tab.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        },
    ) { padding -> host(Modifier.padding(padding)) }
}

/** A tab's icon: the selected one pops a little when it is chosen (the indicator behind it is the library's). */
@Composable
private fun TabIcon(icon: Int, selected: Boolean, reduce: Boolean) {
    val scale by animateFloatAsState(if (selected && !reduce) 1.12f else 1f, Motion.pop(reduce), label = "tabIcon")
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
}

/** The most the person's font scale grows a tab label: four labels must stay on one line each on a narrow phone. */
internal const val TAB_LABEL_MAX_FONT_SCALE = 1.3f

/** A tab's label: one line, its text size capped (only here; icons and the rest keep the font size). */
@Composable
internal fun TabLabel(text: String) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(TAB_LABEL_MAX_FONT_SCALE))) {
        Text(text, maxLines = 1, softWrap = false)
    }
}
