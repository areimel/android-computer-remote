package com.areimel.couchremote.skin

/** Every skin the app offers, in picker order. Adding a skin is one line here. */
object SkinRegistry {
    val all: List<RemoteSkin> = listOf(SlateSkin, GrapeSkin, ClassicSkin)

    val default: RemoteSkin = all.first()

    fun byId(id: String?): RemoteSkin = all.firstOrNull { it.id == id } ?: default
}
