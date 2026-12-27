package com.areimel.couchremote

import android.content.Context
import android.os.Build
import com.areimel.couchremote.connection.ConnectionController
import com.areimel.couchremote.connection.DemoLink
import com.areimel.couchremote.connection.TcpRemoteLink
import com.areimel.couchremote.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's long-lived objects, wired by hand. */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)

    /** Lives as long as the process. Main thread, as [ConnectionController] requires. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val controller = ConnectionController(
        scope = scope,
        tcpLinkFactory = { TcpRemoteLink(clientName = Build.MODEL) },
        demoLinkFactory = { DemoLink() },
    )
}
