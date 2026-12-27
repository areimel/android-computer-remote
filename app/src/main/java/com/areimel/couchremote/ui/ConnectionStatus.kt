package com.areimel.couchremote.ui

import android.view.KeyEvent
import com.areimel.couchremote.connection.LinkError
import com.areimel.couchremote.connection.LinkState
import com.areimel.couchremote.remote.RemoteAction

/** What the top bar says about the link. */
internal data class ConnectionStatus(val text: String, val tone: Tone) {
    enum class Tone { GOOD, BUSY, BAD }

    val canRetry: Boolean get() = tone == Tone.BAD
}

internal fun connectionStatus(state: LinkState, isDemo: Boolean): ConnectionStatus = when {
    isDemo -> ConnectionStatus("Demo mode", ConnectionStatus.Tone.GOOD)
    state is LinkState.Connected -> ConnectionStatus(state.hostName, ConnectionStatus.Tone.GOOD)
    state is LinkState.Failed -> ConnectionStatus(
        when (state.error) {
            LinkError.LOST -> "Connection lost · Retry"
            LinkError.UNREACHABLE -> "Unreachable · Retry"
            LinkError.REPLACED -> "In use on another device · Retry"
            LinkError.BAD_TOKEN, LinkError.PROTOCOL -> "Couldn't connect"
        },
        ConnectionStatus.Tone.BAD,
    )
    else -> ConnectionStatus("Connecting…", ConnectionStatus.Tone.BUSY)
}

/** Failures that retrying can't fix: the user has to change something on the connect screen. */
internal fun returnsToConnectScreen(state: LinkState): Boolean = state is LinkState.Failed &&
    (state.error == LinkError.BAD_TOKEN || state.error == LinkError.PROTOCOL)

/** The PC action for a phone volume button, or null for any other key. */
internal fun volumeAction(keyCode: Int): RemoteAction? = when (keyCode) {
    KeyEvent.KEYCODE_VOLUME_UP -> RemoteAction.Press.VolumeUp
    KeyEvent.KEYCODE_VOLUME_DOWN -> RemoteAction.Press.VolumeDown
    else -> null
}
