package com.bbva.bbvabiocheck.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bbva.bbvabiocheck.data.auth.TokenStorage
import com.bbva.bbvabiocheck.data.remote.AuthResult
import com.bbva.bbvabiocheck.data.remote.BioCheckApiClient
import com.bbva.bbvabiocheck.data.remote.BiometricRecordUi
import com.bbva.bbvabiocheck.data.remote.LookupResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BioCheckUiState(
    val isLoggedIn: Boolean = false,
    val currentUsername: String = "",
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val dniInput: String = "",
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val hasSearched: Boolean = false,
    val customerName: String = "",
    val records: List<BiometricRecordUi> = emptyList()
)

class BioCheckViewModel(application: Application) : AndroidViewModel(application) {

    private val tokenStorage = TokenStorage(application)
    private val apiClient = BioCheckApiClient()

    private val _uiState = MutableStateFlow(
        BioCheckUiState(
            isLoggedIn = !tokenStorage.getIdToken().isNullOrBlank(),
            currentUsername = tokenStorage.getUsername().orEmpty()
        )
    )
    val uiState: StateFlow<BioCheckUiState> = _uiState.asStateFlow()

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(loginError = "Ingresa tu usuario y contraseña") }
            return
        }

        _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
        viewModelScope.launch {
            when (val result = apiClient.login(username, password)) {
                is AuthResult.Success -> {
                    tokenStorage.saveSession(result.idToken, result.username)
                    _uiState.update {
                        it.copy(
                            isLoggedIn = true,
                            currentUsername = result.username,
                            isLoggingIn = false,
                            loginError = null,
                            dniInput = "",
                            searchError = null,
                            hasSearched = false,
                            customerName = "",
                            records = emptyList()
                        )
                    }
                }
                is AuthResult.Error -> {
                    _uiState.update {
                        it.copy(isLoggingIn = false, loginError = result.message)
                    }
                }
            }
        }
    }

    fun onDniChange(raw: String) {
        val filtered = raw.filter { it.isDigit() }.take(8)
        _uiState.update { it.copy(dniInput = filtered, searchError = null) }
    }

    fun clearSearch() {
        _uiState.update {
            it.copy(
                dniInput = "",
                searchError = null,
                hasSearched = false,
                customerName = "",
                records = emptyList()
            )
        }
    }

    fun consultDni() {
        val dni = _uiState.value.dniInput
        if (dni.length != 8) {
            _uiState.update { it.copy(searchError = "Ingresa un DNI válido de 8 dígitos") }
            return
        }

        val token = tokenStorage.getIdToken()
        if (token.isNullOrBlank()) {
            handleSessionExpired()
            return
        }

        _uiState.update { it.copy(isSearching = true, searchError = null) }
        viewModelScope.launch {
            when (val result = apiClient.consultByDni(dni, token)) {
                is LookupResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            hasSearched = true,
                            customerName = result.customerName,
                            records = result.records,
                            searchError = null
                        )
                    }
                }
                is LookupResult.SessionExpired -> handleSessionExpired()
                is LookupResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            hasSearched = false,
                            customerName = "",
                            records = emptyList(),
                            searchError = result.message
                        )
                    }
                }
            }
        }
    }

    fun logout() {
        tokenStorage.clear()
        _uiState.value = BioCheckUiState(isLoggedIn = false)
    }

    private fun handleSessionExpired() {
        tokenStorage.clear()
        _uiState.value = BioCheckUiState(
            isLoggedIn = false,
            loginError = "Sesión expirada. Inicia sesión nuevamente"
        )
    }
}
