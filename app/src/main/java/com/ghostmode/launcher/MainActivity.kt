package com.ghostmode.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()
    private var isDefaultHome by mutableStateOf(false)

    /** Bumped each time Home is pressed while Ghost Mode is open, so it returns to the home screen. */
    private var homeTick by mutableIntStateOf(0)

    private val homeRoleRequest = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { isDefaultHome = isHomeRoleHeld() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                GhostRoot(
                    vm = vm,
                    isDefaultHome = isDefaultHome,
                    homeTick = homeTick,
                    onSetAsHome = { requestHomeRole() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isDefaultHome = isHomeRoleHeld()
        vm.refreshApps()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeTick++
    }

    private fun isHomeRoleHeld(): Boolean =
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    /** Asks Android to make Ghost Mode the home app. Falls back to the home settings screen. */
    private fun requestHomeRole() {
        runCatching {
            homeRoleRequest.launch(
                getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)
            )
        }.onFailure {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }
}

sealed interface Screen {
    data object Home : Screen
    data class Edit(val profileId: Long) : Screen
    /** [back] is the screen to return to, so the picker reopens from wherever it was launched. */
    data class Picker(val profileId: Long, val back: Screen) : Screen
}

@Composable
fun GhostRoot(
    vm: LauncherViewModel,
    isDefaultHome: Boolean,
    homeTick: Int,
    onSetAsHome: () -> Unit
) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    val profiles by vm.profiles.collectAsState()
    val activeId by vm.activeId.collectAsState()
    val apps by vm.apps.collectAsState()
    val active = profiles.firstOrNull { it.profile.id == activeId } ?: profiles.firstOrNull()

    LaunchedEffect(homeTick) { screen = Screen.Home }

    // The home screen never exits on Back. Other screens register their own handlers.
    BackHandler(enabled = screen == Screen.Home) { }

    AnimatedContent(targetState = screen, label = "screen") { current ->
        when (current) {
            Screen.Home -> {
                if (active != null) {
                    HomeScreen(
                        vm = vm,
                        profile = active,
                        profiles = profiles,
                        apps = apps,
                        isDefaultHome = isDefaultHome,
                        onCreateProfile = { vm.createProfile { id -> screen = Screen.Edit(id) } },
                        onOpenEditor = { id -> screen = Screen.Edit(id) },
                        onOpenPicker = { id -> screen = Screen.Picker(id, Screen.Home) },
                        onSetAsHome = onSetAsHome
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {}
                }
            }

            is Screen.Edit -> profiles.firstOrNull { it.profile.id == current.profileId }?.let { p ->
                ProfileEditor(
                    vm = vm,
                    profile = p,
                    canDelete = profiles.size > 1,
                    onOpenPicker = { screen = Screen.Picker(p.profile.id, current) },
                    onDone = { screen = Screen.Home },
                    onDeleted = { screen = Screen.Home }
                )
            }

            is Screen.Picker -> profiles.firstOrNull { it.profile.id == current.profileId }?.let { p ->
                AppPicker(
                    vm = vm,
                    profile = p,
                    apps = apps,
                    onDone = { screen = current.back }
                )
            }
        }
    }
}
