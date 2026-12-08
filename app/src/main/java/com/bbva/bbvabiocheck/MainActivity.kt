package com.bbva.bbvabiocheck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bbva.bbvabiocheck.ui.BioCheckViewModel
import com.bbva.bbvabiocheck.ui.screens.ConsultScreen
import com.bbva.bbvabiocheck.ui.screens.LoginScreen
import com.bbva.bbvabiocheck.ui.theme.BBVABioCheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BBVABioCheckTheme {
                val vm: BioCheckViewModel = viewModel()
                val state by vm.uiState.collectAsState()

                Box(modifier = Modifier.safeDrawingPadding()) {
                    if (!state.isLoggedIn) {
                        LoginScreen(
                            isLoading = state.isLoggingIn,
                            errorMessage = state.loginError,
                            onLogin = vm::login
                        )
                    } else {
                        ConsultScreen(
                            state = state,
                            onDniChange = vm::onDniChange,
                            onClearSearch = vm::clearSearch,
                            onConsult = vm::consultDni,
                            onLogout = vm::logout
                        )
                    }
                }
            }
        }
    }
}
