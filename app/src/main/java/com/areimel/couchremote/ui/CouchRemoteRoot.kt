package com.areimel.couchremote.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.areimel.couchremote.settings.ConnectScreen

/** Picks the screen. There are only two, so plain state stands in for navigation. */
@Composable
fun CouchRemoteRoot(viewModel: AppViewModel) {
    val restoring by viewModel.restoring.collectAsStateWithLifecycle()
    val showRemote by viewModel.showRemote.collectAsStateWithLifecycle()
    val linkState by viewModel.linkState.collectAsStateWithLifecycle()
    val computers by viewModel.computers.collectAsStateWithLifecycle()
    val skin by viewModel.skin.collectAsStateWithLifecycle()
    val isDemo by viewModel.isDemo.collectAsStateWithLifecycle()
    val demoSent by viewModel.demoSent.collectAsStateWithLifecycle()

    // The window background stays up for the moment it takes to read settings.
    if (restoring && !showRemote) return

    // The connect screen is always dark.
    SystemBarIcons(darkBackground = !showRemote || skin.style.chrome.isDark)

    if (showRemote) {
        RemoteScreen(
            skin = skin,
            linkState = linkState,
            isDemo = isDemo,
            demoSent = demoSent,
            onAction = viewModel::send,
            onRetry = viewModel::retryNow,
            onDisconnect = viewModel::disconnect,
            onSkinChosen = viewModel::setSkin,
        )
    } else {
        ConnectScreen(
            computers = computers,
            linkState = linkState,
            onConnect = viewModel::connect,
            onSave = viewModel::saveComputer,
            onDelete = viewModel::deleteComputer,
            onTryDemo = viewModel::connectDemo,
        )
    }
}

/** Light status and navigation icons on a dark background, dark ones on a light one. */
@Composable
private fun SystemBarIcons(darkBackground: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkBackground
            isAppearanceLightNavigationBars = !darkBackground
        }
    }
}
