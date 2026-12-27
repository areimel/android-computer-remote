package com.areimel.couchremote

import android.app.Application

class CouchRemoteApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
