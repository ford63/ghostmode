package com.ghostmode.launcher

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ghostmode.launcher.data.GhostDatabase
import com.ghostmode.launcher.data.Pref
import com.ghostmode.launcher.data.ProfileApp
import com.ghostmode.launcher.data.ProfileEntity
import com.ghostmode.launcher.data.ProfileWithApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = GhostDatabase.get(app).dao()
    private val packageManager = app.packageManager
    private val ownPackage = app.packageName

    val profiles: StateFlow<List<ProfileWithApps>> =
        dao.observeProfiles().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeId: StateFlow<Long?> =
        dao.observePref(ACTIVE_KEY)
            .map { it?.toLongOrNull() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    init {
        refreshApps()
        viewModelScope.launch {
            // First run: start with Work and Personal so there is something to switch between.
            if (dao.profileCount() == 0) {
                val work = dao.insertProfile(
                    ProfileEntity(name = "Work", accent = AccentPalette[0], sortOrder = 0)
                )
                dao.insertProfile(
                    ProfileEntity(name = "Personal", accent = AccentPalette[1], sortOrder = 1)
                )
                dao.setPref(Pref(ACTIVE_KEY, work.toString()))
            }
        }
    }

    /** Reloads the installed app list. Called on start and whenever the launcher returns to front. */
    fun refreshApps() {
        viewModelScope.launch {
            _apps.value = withContext(Dispatchers.IO) { queryLauncherApps() }
        }
    }

    @Suppress("DEPRECATION")
    private fun queryLauncherApps(): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { AppInfo(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
            .filter { it.packageName != ownPackage }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun setActive(profileId: Long) {
        viewModelScope.launch { dao.setPref(Pref(ACTIVE_KEY, profileId.toString())) }
    }

    /** Creates a profile, makes it active, and hands its id back for editing. */
    fun createProfile(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val count = dao.profileCount()
            val id = dao.insertProfile(
                ProfileEntity(
                    name = "New profile",
                    accent = AccentPalette[count % AccentPalette.size],
                    sortOrder = dao.nextSortOrder()
                )
            )
            dao.setPref(Pref(ACTIVE_KEY, id.toString()))
            onCreated(id)
        }
    }

    fun updateProfile(profile: ProfileEntity) {
        viewModelScope.launch { dao.updateProfile(profile) }
    }

    /** The last remaining profile can't be deleted. Deleting never uninstalls apps. */
    fun deleteProfile(profileId: Long) {
        viewModelScope.launch {
            if (dao.profileCount() > 1) {
                dao.clearApps(profileId)
                dao.deleteProfile(profileId)
            }
        }
    }

    fun setAppSelected(profileId: Long, packageName: String, selected: Boolean) {
        viewModelScope.launch {
            if (selected) {
                dao.addApp(ProfileApp(profileId, packageName, dao.nextPosition(profileId)))
            } else {
                dao.removeApp(profileId, packageName)
            }
        }
    }

    companion object {
        const val ACTIVE_KEY = "active_profile"
    }
}
