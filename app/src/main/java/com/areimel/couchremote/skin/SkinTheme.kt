package com.areimel.couchremote.skin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** Makes [skin]'s style available to every control inside [content]. */
@Composable
fun SkinTheme(skin: RemoteSkin, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSkinStyle provides skin.style, content = content)
}
