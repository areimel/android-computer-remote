package com.areimel.couchremote.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.connection.ShortcutInfo
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.remote.RemoteScope

/** A remote that goes nowhere, with the shortcuts a typical PC offers. */
private object PreviewScope : RemoteScope {
    override val shortcuts =
        listOf("Browser", "YouTube", "Files", "Kodi").map { ShortcutInfo(it.lowercase(), it) }

    override fun send(action: RemoteAction) = Unit

    override fun openKeyboard() = Unit
}

/** Shows [skin] as the app does, for @Preview functions in skin files. */
@Composable
internal fun SkinPreview(skin: RemoteSkin) {
    SkinTheme(skin) {
        // The top padding stands in for the host's top bar.
        Box(Modifier.fillMaxSize().background(skin.style.backdrop).padding(top = 48.dp)) {
            skin.content(PreviewScope, Modifier.fillMaxSize())
        }
    }
}
