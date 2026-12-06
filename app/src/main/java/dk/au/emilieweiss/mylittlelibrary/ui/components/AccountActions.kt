package dk.au.emilieweiss.mylittlelibrary.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

class AccountNavigation(
    val onProfileClick: () -> Unit,
    val onSignOutClick: () -> Unit
)

val LocalAccountNavigation = compositionLocalOf { AccountNavigation({}, {}) }

@Composable
fun RowScope.AccountActions(showProfile: Boolean = true) {
    val account = LocalAccountNavigation.current
    if (showProfile) {
        IconButton(onClick = account.onProfileClick) {
            Icon(Icons.Default.AccountCircle, contentDescription = "Profil")
        }
    }
    IconButton(onClick = account.onSignOutClick) {
        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Log ud")
    }
}
