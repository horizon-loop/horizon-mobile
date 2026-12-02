package com.horizonloop.mobile.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzTabBar
import com.horizonloop.mobile.HzTabItem
import com.horizonloop.mobile.HzTheme
import kotlinx.coroutines.launch

/** Settings › Appearance: Light, Dark, System (segment order). */
object ThemeMode {
    const val Light = 0
    const val Dark = 1
    const val System = 2
}

/** Screens pushed over the tabs. */
sealed interface Route {
    data class Session(val conversation: Conversation, val approve: Boolean = false) : Route
    data object Review : Route
    data object Components : Route
    data object AgentComponents : Route
}

/** The pushed-screen actions every tab can take. */
class Navigator(val push: (Route) -> Unit, val pop: () -> Unit)

/**
 * The gallery: four tabs under a floating tab bar, with Session, Review and Components pushed over them. System back
 * (predictive: the top screen shrinks and slides with the gesture, revealing the one below) pops the stack; the
 * Approve sheet registers its own back handler on top.
 */
@Composable
fun GalleryApp(themeMode: Int, onThemeMode: (Int) -> Unit) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val stack = remember { mutableStateListOf<Route>() }
    val enter = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val nav = remember {
        Navigator(
            push = { route ->
                stack += route
                scope.launch {
                    enter.snapTo(1f)
                    enter.animateTo(0f, tween(280))
                }
            },
            pop = {
                scope.launch {
                    enter.animateTo(1f, tween(200))
                    stack.removeLastOrNull()
                    enter.snapTo(0f)
                }
            },
        )
    }

    val back = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    val gesture = (back.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent
    NavigationBackHandler(
        state = back,
        isBackEnabled = stack.isNotEmpty(),
        onBackCompleted = {
            stack.removeLastOrNull()
            scope.launch { enter.snapTo(0f) }
        },
    )

    Box(Modifier.fillMaxSize().background(HzTheme.colors.bg)) {
        val top = stack.lastOrNull()
        val revealing = gesture != null || enter.value > 0f
        if (top == null || revealing && stack.size == 1) {
            TabsHost(safe, tab, { tab = it }, inboxBadge = "2", nav = nav, themeMode = themeMode, onThemeMode = onThemeMode)
        }
        if (revealing && stack.size > 1) Pushed(stack[stack.size - 2], safe, nav)
        if (top != null) {
            key(stack.size) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = gesture?.progress ?: 0f
                            val s = 1f - 0.1f * p
                            scaleX = s
                            scaleY = s
                            val fromRight = gesture?.swipeEdge == NavigationEvent.EDGE_RIGHT
                            transformOrigin = TransformOrigin(if (fromRight) 0f else 1f, 0.5f)
                            translationX = enter.value * size.width
                            shape = androidx.compose.foundation.shape.RoundedCornerShape((32 * p).dp)
                            clip = p > 0f
                        },
                ) {
                    Pushed(top, safe, nav)
                }
            }
        }
    }
}

@Composable
private fun Pushed(route: Route, safe: PaddingValues, nav: Navigator) {
    when (route) {
        is Route.Session -> SessionScreen(safe, route.conversation, onBack = nav.pop, approveOnStart = route.approve, onReview = { nav.push(Route.Review) })
        Route.Review -> ReviewScreen(safe, onBack = nav.pop)
        Route.Components -> ComponentsScreen(safe, onBack = nav.pop)
        Route.AgentComponents -> AgentComponentsScreen(safe, onBack = nav.pop)
    }
}

/** The four tab screens with the floating tab bar over them (16 from the sides, 4 above the bottom inset). */
@Composable
fun TabsHost(
    safe: PaddingValues,
    tab: Int,
    onTab: (Int) -> Unit,
    inboxBadge: String,
    nav: Navigator,
    themeMode: Int = ThemeMode.System,
    onThemeMode: (Int) -> Unit = {},
) {
    Box(Modifier.fillMaxSize().background(HzTheme.colors.bg)) {
        when (tab) {
            0 -> AgentsScreen(safe, nav)
            1 -> RunsScreen(safe, nav)
            2 -> InboxScreen(safe, nav)
            else -> SettingsScreen(safe, themeMode, onThemeMode)
        }
        HzTabBar(
            items = listOf(
                HzTabItem("Agents", HzIcons.Bot),
                HzTabItem("Runs", HzIcons.Activity),
                HzTabItem("Inbox", HzIcons.Inbox, badge = inboxBadge),
                HzTabItem("Settings", HzIcons.Settings),
            ),
            selectedIndex = tab,
            onSelect = onTab,
            modifier = bottomTray(safe),
        )
    }
}

/** A bottom tray's place: 16 from the sides, 4 above the bottom inset. */
fun BoxScope.bottomTray(safe: PaddingValues, sides: Dp = 16.dp, above: Dp = 4.dp): Modifier =
    Modifier.align(Alignment.BottomCenter).padding(start = sides, end = sides, bottom = safe.calculateBottomPadding() + above)
