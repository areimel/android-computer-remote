package com.areimel.couchremote

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.areimel.couchremote.connection.LinkState
import com.areimel.couchremote.ui.AppViewModel
import com.areimel.couchremote.ui.CouchRemoteRoot
import com.areimel.couchremote.ui.volumeAction

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels { AppViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Both screens start dark; the remote screen adjusts the icon colours for its skin.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { CouchRemoteRoot(viewModel) }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
    }

    /** While the remote is showing, the phone's volume buttons change the PC's volume. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = volumeAction(event.keyCode)
        // With no PC to send to, the buttons keep their normal job.
        val remoteActive = viewModel.showRemote.value && viewModel.linkState.value is LinkState.Connected
        if (action == null || !remoteActive) return super.dispatchKeyEvent(event)
        // Android repeats ACTION_DOWN while the button is held; ACTION_UP is only swallowed.
        if (event.action == KeyEvent.ACTION_DOWN) viewModel.send(action)
        return true
    }
}
