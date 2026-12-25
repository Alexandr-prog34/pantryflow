package com.pantryflow.client

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.util.prefs.Preferences

fun main() = application {
    val preferences = remember {
        val node = Preferences.userRoot().node(System.getProperty("pantryflow.preferences", "pantryflow/client"))
        object : PantryPreferences {
            override fun get(key: String): String? = node.get(key, null)
            override fun put(key: String, value: String?) {
                if (value == null) node.remove(key) else node.put(key, value)
            }
        }
    }
    val state = remember {
        PantryState(preferences, System.getenv("PANTRYFLOW_BACKEND_URL") ?: "http://127.0.0.1:8080")
    }
    DisposableEffect(state) { onDispose(state::close) }
    Window(
        onCloseRequest = ::exitApplication,
        title = "PantryFlow",
        state = rememberWindowState(width = 980.dp, height = 750.dp),
        onPreviewKeyEvent = { it.key == Key.Escape && it.type == KeyEventType.KeyUp && state.back() },
    ) {
        PantryApp(state)
    }
}
