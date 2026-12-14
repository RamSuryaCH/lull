package app.stillwater.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.stillwater.system.AppLock
import app.stillwater.ui.components.FocusArt
import app.stillwater.ui.components.rememberHaptics

/**
 * Covers the whole app while the optional app lock is closed. Nothing behind it is composed, so no
 * usage data is on screen (and FLAG_SECURE keeps it out of Recents and screenshots).
 */
@Composable
fun LockScreen(onUnlocked: () -> Unit, onLockUnavailable: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val brand = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onPrimary
    var message by remember { mutableStateOf<String?>(null) }
    val available = remember { AppLock.canAuthenticate(context) }
    fun ask() = AppLock.authenticate(context, "Unlock Lull", null) { ok, error ->
        if (ok) { haptics.confirm(); onUnlocked() } else { if (error != null) haptics.reject(); message = error }
    }
    // Ask straight away; the button is there if the person cancels.
    LaunchedEffect(available) { if (available) ask() }

    Box(Modifier.fillMaxSize().background(brand)) {
        FocusArt(ink, Modifier.fillMaxSize(), rise = true)
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(ink.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, null, tint = ink, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("Lull is locked", style = MaterialTheme.typography.displayLarge, color = ink)
            Spacer(Modifier.height(8.dp))
            Text(
                if (available) "Use your fingerprint, face or screen lock to open it." else "This phone no longer has a screen lock, so App lock can't check it's you.",
                style = MaterialTheme.typography.bodyLarge, color = ink.copy(alpha = 0.85f),
            )
            message?.let { Spacer(Modifier.height(8.dp)); Text(it, style = MaterialTheme.typography.bodyMedium, color = ink) }
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = { if (available) ask() else onLockUnavailable() },
                modifier = Modifier.fillMaxWidth().height(58.dp), shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = brand),
            ) { Text(if (available) "Unlock" else "Turn off App lock and open", style = MaterialTheme.typography.labelLarge) }
            if (!available) TextButton(onClick = {}, enabled = false, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Removing a screen lock needs its PIN, so only the owner can get here.", color = ink.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
