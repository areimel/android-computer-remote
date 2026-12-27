package com.areimel.couchremote.skin

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/** How one kind of key looks. Controls take one of these; skins may pass their own per key. */
@Immutable
data class KeyStyle(
    val container: Brush,
    val pressedContainer: Brush,
    val content: Color,
    val shape: Shape,
    val border: BorderStroke? = null,
    val elevation: Dp = Dp.Unspecified,
)

@Immutable
data class DpadStyle(
    /** The ring or plus that holds the four directions. */
    val ring: Brush,
    val ringPressed: Brush,
    val arrows: Color,
    /** The OK button in the middle. */
    val center: KeyStyle,
    val border: BorderStroke? = null,
)

@Immutable
data class TouchpadStyle(
    val surface: Brush,
    val shape: Shape,
    val hint: Color,
    val border: BorderStroke? = null,
)

/** Colours for the parts around the remote that every skin shares: status bar, sheets, dialogs. */
@Immutable
data class ChromeStyle(
    val surface: Color,
    val onSurface: Color,
    val accent: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

/**
 * Everything visual about a skin. All colours, shapes and type live here and nowhere else:
 * controls read them from [LocalSkinStyle] and never hard-code a look.
 */
@Immutable
data class SkinStyle(
    /** Behind the remote body, edge to edge. */
    val backdrop: Brush,
    /** The remote body itself. */
    val body: Brush,
    val bodyShape: Shape,
    val bodyBorder: BorderStroke? = null,
    /** Text and icons drawn straight on the body. */
    val onBody: Color,
    val key: KeyStyle,
    /** For the one or two keys the skin wants to stand out. */
    val accentKey: KeyStyle,
    val dpad: DpadStyle,
    val touchpad: TouchpadStyle,
    val keyLabel: TextStyle,
    val caption: TextStyle,
    val chrome: ChromeStyle,
    val haptics: Boolean = true,
)

val LocalSkinStyle = staticCompositionLocalOf<SkinStyle> {
    error("No SkinStyle provided. Wrap content in SkinTheme.")
}
