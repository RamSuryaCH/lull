package app.stillwater

import android.os.Bundle
import androidx.activity.ComponentActivity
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
class MainActivity : ComponentActivity() {
    @Inject lateinit var installedApps: InstalledApps
    private val vm: MainViewModel by viewModels()
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val s = settings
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
                    Surface(Modifier.fillMaxSize(), color = if (s != null && !s.onboardingDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background) {
                        if (s != null) Box(Modifier.statusBarsPadding()) { AppNav(vm, s, resumeTick) }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
        resumeTick++
    }
}
