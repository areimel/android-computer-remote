package com.areimel.couchremote.skin

import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.ui.controls.DpadDirection

/** The remote action for a D-pad direction; the same in every skin. */
internal val DpadDirection.press: RemoteAction.Press
    get() = when (this) {
        DpadDirection.Up -> RemoteAction.Press.DpadUp
        DpadDirection.Down -> RemoteAction.Press.DpadDown
        DpadDirection.Left -> RemoteAction.Press.DpadLeft
        DpadDirection.Right -> RemoteAction.Press.DpadRight
    }
