package com.smartattendance.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartattendance.app.data.local.prefs.AppSettings
import com.smartattendance.app.data.local.prefs.SettingsDataStore
import com.smartattendance.app.domain.model.ThemeMode
import com.smartattendance.app.ui.navigation.SmartAttendanceNavGraph
import com.smartattendance.app.ui.screens.applock.AppLockScreen
import com.smartattendance.app.ui.theme.SmartAttendanceTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@Immutable
private data class RootUiShell(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val shouldCheckLock: Boolean = false,
    val lockSettings: AppSettings? = null
)

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var unlocked by rememberSaveable { mutableStateOf(false) }

            val rootFlow = remember(settingsDataStore) {
                settingsDataStore.settingsFlow
                    .map { s ->
                        val needLock = s.appLockEnabled && s.pinHash.isNotEmpty()
                        RootUiShell(
                            themeMode = s.themeMode,
                            shouldCheckLock = needLock,
                            lockSettings = if (needLock) s else null
                        )
                    }
                    .distinctUntilChanged()
            }
            val shell by rootFlow.collectAsStateWithLifecycle(initialValue = RootUiShell())

            SmartAttendanceTheme(themeMode = shell.themeMode) {
                val locked = shell.shouldCheckLock && !unlocked && shell.lockSettings != null
                AnimatedContent(
                    targetState = locked,
                    transitionSpec = {
                        (fadeIn(tween(200)) + scaleIn(initialScale = 0.98f, animationSpec = tween(200)))
                            .togetherWith(fadeOut(tween(150)))
                    },
                    label = "appLockTransition"
                ) { isLocked ->
                    val lockSettings = shell.lockSettings
                    if (isLocked && lockSettings != null) {
                        AppLockScreen(
                            settings = lockSettings,
                            settingsDataStore = settingsDataStore,
                            onUnlocked = { unlocked = true }
                        )
                    } else {
                        SmartAttendanceNavGraph()
                    }
                }
            }
        }
    }
}
