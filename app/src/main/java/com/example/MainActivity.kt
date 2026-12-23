package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BasijDatabase
import com.example.data.BasijRepository
import com.example.data.SessionManager
import com.example.ui.BasijApp
import com.example.ui.BasijViewModel
import com.example.ui.NotificationHelper
import com.example.ui.theme.BasijTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BasijViewModel by viewModels {
        val database = BasijDatabase.getInstance(applicationContext)
        BasijViewModel.Factory(
            repository = BasijRepository(database.basijDao()),
            sessionManager = SessionManager(applicationContext),
            notificationHelper = NotificationHelper(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.data?.toString()?.let { viewModel.handleDeepLink(it) }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            BasijTheme(darkTheme = uiState.profile.darkMode) {
                BasijApp(viewModel = viewModel, state = uiState)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(intent.data?.toString())
    }
}
