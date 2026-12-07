package com.example.ui.auth

import androidx.compose.runtime.Composable

@Composable
fun AuthScreen(
    selectedPortalMode: String,
    onPortalModeChanged: (String) -> Unit,
    onAuthSuccess: () -> Unit,
    onNavigateToRegistration: () -> Unit = {}
) {
    LoginScreen(
        selectedPortalMode = selectedPortalMode,
        onPortalModeChanged = onPortalModeChanged,
        onNavigateToRegistration = onNavigateToRegistration,
        onAuthSuccess = onAuthSuccess
    )
}
