package com.pantryflow.client

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel

class MainActivity : ComponentActivity() {
    private val model by viewModels<PantryViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state = model.state
            BackHandler(enabled = state.home != null || state.busy) { state.back() }
            PantryApp(state)
        }
    }
}

class PantryViewModel(app: Application) : AndroidViewModel(app) {
    private val preferences = app.getSharedPreferences("pantryflow", Context.MODE_PRIVATE)
    val state = PantryState(
        object : PantryPreferences {
            override fun get(key: String): String? = preferences.getString(key, null)
            override fun put(key: String, value: String?) {
                preferences.edit().putString(key, value).apply()
            }
        },
        defaultBackend = "http://10.0.2.2:8080",
    )

    override fun onCleared() = state.close()
}
