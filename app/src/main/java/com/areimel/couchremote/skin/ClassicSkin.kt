package com.areimel.couchremote.skin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.areimel.couchremote.connection.ShortcutInfo
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.remote.RemoteScope

// --- Palette ---------------------------------------------------------------------------------

private val Legend = Color(0xFFF1F3F6)
private val DimLegend = Color(0xFF8B93A1)
private val Ink = Color(0xFF17130A)
private val Amber = Color(0xFFE0A33A)
private val Slate = Color(0xFF1C2028)

/** Top-lit fill shared by every rubber part. */
private fun rubber(top: Long, bottom: Long) =
    Brush.verticalGradient(listOf(Color(top), Color(bottom)))

/** A thin highlight on the upper edge that fades into shadow at the bottom. */
private val KeyEdge = BorderStroke(
    1.dp,
    Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x0DFFFFFF), Color(0x66000000))),
)

private val KeyShape = RoundedCornerShape(8.dp)

private fun rubberKey(
    top: Long,
    bottom: Long,
    pressedTop: Long,
    pressedBottom: Long,
    content: Color = Legend,
    shape: Shape = KeyShape,
) = KeyStyle(
    container = rubber(top, bottom),
    pressedContainer = rubber(pressedTop, pressedBottom),
    content = content,
    shape = shape,
    border = KeyEdge,
    elevation = 2.dp,
)

internal val ClassicDarkKey = rubberKey(0xFF3A3E46, 0xFF272A30, 0xFF50555F, 0xFF3C4048)
internal val ClassicPillKey = ClassicDarkKey.copy(shape = RoundedCornerShape(22.dp))
internal val ClassicLitKey = rubberKey(0xFFF0B654, 0xFFC8882A, 0xFFFFCE7C, 0xFFE0A33A, content = Ink)
internal val ClassicPowerKey =
    rubberKey(0xFFD4453F, 0xFF9C2723, 0xFFEC6A63, 0xFFC03A35, shape = CircleShape)

// The four coloured keys, a little washed out so that they read as rubber.
internal val ClassicRedKey = rubberKey(0xFFB24A48, 0xFF8A3331, 0xFFCC6664, 0xFFAA4644)
internal val ClassicGreenKey = rubberKey(0xFF46855A, 0xFF316340, 0xFF5FA274, 0xFF468259)
internal val ClassicYellowKey = rubberKey(0xFFCFAE4A, 0xFFA98A2E, 0xFFE6C868, 0xFFC7A845, content = Ink)
internal val ClassicBlueKey = rubberKey(0xFF46699F, 0xFF314D7C, 0xFF6086BE, 0xFF476A9E)

private val Condensed = FontFamily(
    Font(
        DeviceFontFamilyName("sans-serif-condensed"),
        weight = FontWeight.Bold,
    ),
)

private val ClassicStyle = SkinStyle(
    backdrop = rubber(0xFF2B313B, 0xFF14171C),
    // Lighter towards the sides, for a faint gloss.
    body = Brush.horizontalGradient(
        listOf(
            Color(0xFF20252E),
            Color(0xFF13161C),
            Color(0xFF0E1014),
            Color(0xFF13161C),
            Color(0xFF1B1F27),
        ),
    ),
    bodyShape = RoundedCornerShape(30.dp),
    bodyBorder = BorderStroke(1.5.dp, rubber(0xFF6A7282, 0xFF343A46)),
    onBody = Legend,
    key = ClassicDarkKey,
    accentKey = ClassicLitKey,
    dpad = DpadStyle(
        ring = rubber(0xFF30343C, 0xFF1D2026),
        ringPressed = rubber(0xFF565C68, 0xFF454A55),
        arrows = Legend,
        center = rubberKey(0xFF5A606C, 0xFF40454F, 0xFF747B89, 0xFF5A606C, shape = CircleShape),
        border = KeyEdge,
    ),
    touchpad = TouchpadStyle(
        surface = rubber(0xFF252932, 0xFF1A1D23),
        shape = RoundedCornerShape(14.dp),
        hint = DimLegend,
        border = BorderStroke(1.dp, Color(0xFF454C59)),
    ),
    keyLabel = TextStyle(
        fontFamily = Condensed,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
    ),
    caption = TextStyle(
        fontFamily = Condensed,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        letterSpacing = 0.8.sp,
    ),
    chrome = ChromeStyle(
        surface = Slate,
        onSurface = Color(0xFFE8EAEE),
        accent = Amber,
        onAccent = Ink,
        isDark = true,
    ),
)

val ClassicSkin: RemoteSkin = RemoteSkin(
    id = "classic",
    name = "Classic",
    tagline = "Every button at once",
    style = ClassicStyle,
    content = { scope, modifier -> ClassicRemote(scope, modifier) },
)

// --- Previews --------------------------------------------------------------------------------

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ClassicSmallPreview() = SkinPreview(ClassicSkin)

@Preview(widthDp = 412, heightDp = 915)
@Composable
private fun ClassicLargePreview() = SkinPreview(ClassicSkin)
