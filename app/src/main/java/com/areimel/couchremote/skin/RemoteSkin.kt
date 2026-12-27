package com.areimel.couchremote.skin

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.areimel.couchremote.remote.RemoteScope

/**
 * One look and layout for the remote. A skin is a single file: a [SkinStyle] plus a
 * composable that arranges the shared controls from ui/controls. To add one, write the
 * file and add it to [SkinRegistry].
 */
class RemoteSkin(
    val id: String,
    val name: String,
    val tagline: String,
    val style: SkinStyle,
    /** Draws the whole remote inside the space [Modifier] gives it. */
    val content: @Composable (scope: RemoteScope, modifier: Modifier) -> Unit,
)
