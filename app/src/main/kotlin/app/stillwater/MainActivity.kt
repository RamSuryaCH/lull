package app.stillwater

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import app.stillwater.data.usage.InstalledApps
import app.stillwater.ui.MainViewModel
import app.stillwater.ui.components.LocalInstalledApps
import app.stillwater.ui.nav.AppNav
import app.stillwater.ui.theme.StillwaterTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : androidx.fragment.app.FragmentActivity() {
    @Inject lateinit var installedApps: InstalledApps
    private val vm: MainViewModel by viewModels()
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 12+ already drops touches that pass through untrusted overlays; older versions need this (LULL-SEC-017).
        if (android.os.Build.VERSION.SDK_INT < 31) window.decorView.filterTouchesWhenObscured = true
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val locked by vm.locked.collectAsStateWithLifecycle()
            val s = settings
            // With App lock on, keep Lull's screens out of Recents thumbnails and screenshots.
            androidx.compose.runtime.DisposableEffect(s?.appLock) {
                if (s?.appLock == true) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                onDispose { }
            }
            val follow = s?.followSystem == true
            val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
            val dark = follow && sysDark
            androidx.compose.runtime.DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                    navigationBarStyle = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                )
                onDispose { }
            }
            StillwaterTheme(followSystem = follow) {
                CompositionLocalProvider(LocalInstalledApps provides installedApps) {
                    // Always the page colour and its ink. Onboarding paints its own green cover behind the status bar
                    // (a green Surface here made every uncoloured text white, unreadable on later steps).
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                        if (s != null && s.appLock && locked) {
                            app.stillwater.ui.screens.LockScreen(onUnlocked = vm::markUnlocked, onLockUnavailable = { vm.disableLockWithoutScreenLock() })
                        } else if (s != null) Box(if (s.onboardingDone) Modifier.statusBarsPadding() else Modifier) { AppNav(vm, s, resumeTick) }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.onBackground()
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
        resumeTick++
    }
}
