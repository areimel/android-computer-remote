package com.areimel.couchremote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.connection.LinkState
import com.areimel.couchremote.connection.ShortcutInfo
import com.areimel.couchremote.protocol.RemoteCommand
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.remote.RemoteScope
import com.areimel.couchremote.skin.RemoteSkin
import com.areimel.couchremote.skin.SkinTheme
import com.areimel.couchremote.ui.controls.KeyboardSheet

/** The remote itself: the chosen skin under a slim status bar, plus the sheets and dialogs. */
@Composable
fun RemoteScreen(
    skin: RemoteSkin,
    linkState: LinkState,
    isDemo: Boolean,
    demoSent: List<RemoteCommand>,
    onAction: (RemoteAction) -> Unit,
    onRetry: () -> Unit,
    onDisconnect: () -> Unit,
    onSkinChosen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var keyboardOpen by rememberSaveable { mutableStateOf(false) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingSleep by rememberSaveable { mutableStateOf(false) }

    val connected = linkState as? LinkState.Connected
    val send by rememberUpdatedState(onAction)
    // Sleep is held back until the user confirms it, wherever it was pressed.
    val dispatch: (RemoteAction) -> Unit = remember {
        { action ->
            if (action == RemoteAction.Press.Sleep) confirmingSleep = true else send(action)
        }
    }
    val offered = connected?.shortcuts.orEmpty()
    val scope = remember(offered, dispatch) {
        object : RemoteScope {
            override val shortcuts: List<ShortcutInfo> = offered
            override fun send(action: RemoteAction) = dispatch(action)
            override fun openKeyboard() {
                keyboardOpen = true
            }
        }
    }

    BackHandler(onBack = onDisconnect)

    Box(modifier.fillMaxSize().then(if (connected != null) Modifier.keepScreenOn() else Modifier)) {
        // Crossfade composes each skin under its own key, so skin-local state resets on a switch.
        Crossfade(targetState = skin, animationSpec = tween(200), label = "skin") { shown ->
            SkinTheme(shown) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(shown.style.backdrop)
                        // Not the keyboard inset: the remote must not squash behind the sheet.
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
                ) {
                    RemoteTopBar(
                        status = connectionStatus(linkState, isDemo),
                        onBack = onDisconnect,
                        onRetry = onRetry,
                        onPickSkin = { pickerOpen = true },
                        onOpenKeyboard = { keyboardOpen = true },
                    )
                    if (isDemo) DemoLogStrip(demoSent)
                    shown.content(
                        scope,
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        SkinTheme(skin) {
            if (pickerOpen) {
                SkinPicker(
                    currentId = skin.id,
                    onPick = {
                        pickerOpen = false
                        onSkinChosen(it)
                    },
                    onDismiss = { pickerOpen = false },
                )
            }
            if (keyboardOpen) {
                KeyboardSheet(
                    onAction = dispatch,
                    onDismiss = { keyboardOpen = false },
                    // The sheet is its own window, so the activity never sees its volume keys.
                    modifier = Modifier.onPreviewKeyEvent {
                        val action = when (it.key) {
                            Key.VolumeUp -> RemoteAction.Press.VolumeUp
                            Key.VolumeDown -> RemoteAction.Press.VolumeDown
                            else -> null
                        }
                        if (action != null && it.type == KeyEventType.KeyDown) dispatch(action)
                        action != null
                    },
                )
            }
            if (confirmingSleep) {
                SleepDialog(
                    hostName = connected?.hostName ?: "the PC",
                    onConfirm = {
                        confirmingSleep = false
                        send(RemoteAction.Press.Sleep)
                    },
                    onDismiss = { confirmingSleep = false },
                )
            }
        }
    }
}
