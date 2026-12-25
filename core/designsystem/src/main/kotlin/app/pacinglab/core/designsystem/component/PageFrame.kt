package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.theme.LocalLook

/**
 * The frame of a page opened on top of a tab: Material's scaffold over the page the design theme draws.
 *
 * @param loose the page holds text or charts that stand on it without a card; a theme whose page is a picture lays a
 *   quiet sheet under them.
 */
@Composable
fun PageScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    loose: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val look = LocalLook.current
    if (!look.drawsPage) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            content = content,
        )
        return
    }
    Scaffold(
        modifier = modifier.then(look.page()),
        topBar = topBar,
        snackbarHost = { Box(Modifier.padding(bottom = barRoom())) { snackbarHost() } },
        floatingActionButton = { Box(Modifier.padding(bottom = barRoom())) { floatingActionButton() } },
        containerColor = Color.Transparent,
        contentColor = look.colors.onSurface,
    ) { padding ->
        if (loose) Sheet(padding)
        content(padding)
    }
}

/** The theme's quiet surface under the app bar, behind what stands on the page without a card. */
@Composable
internal fun Sheet(padding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).then(LocalLook.current.sheet()))
}

/** The app bar of a page opened on top of a tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val look = LocalLook.current
    if (look.drawsPage) {
        TopAppBar(
            title = { ProvideTextStyle(look.pageTitle) { title() } },
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = look.titleInk,
            ),
        )
    } else {
        TopAppBar(title = title, modifier = modifier, navigationIcon = navigationIcon, actions = actions)
    }
}

/** The room the app's bar takes at the bottom of a screen while it floats over it; none when screens end above it. */
val LocalBarRoom = compositionLocalOf { 0.dp }

/** The room to leave free at the end of a screen, so that a bar floating over it never covers its last line. */
@Composable
fun barRoom(): Dp = LocalBarRoom.current

/** The padding inside a screen's list, with room for a floating bar at its end. */
@Composable
fun pagePadding(side: Dp = 16.dp, top: Dp = 16.dp, bottom: Dp = 16.dp): PaddingValues =
    PaddingValues(start = side, top = top, end = side, bottom = bottom + barRoom())
