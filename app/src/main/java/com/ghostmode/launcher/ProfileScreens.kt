package com.ghostmode.launcher

import androidx.compose.foundation.layout.safeDrawing
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ghostmode.launcher.data.ProfileWithApps

/** Edit a profile's name and color. Changes save when you leave the screen. */
@Composable
fun ProfileEditor(
    vm: LauncherViewModel,
    profile: ProfileWithApps,
    canDelete: Boolean,
    onOpenPicker: () -> Unit,
    onDone: () -> Unit,
    onDeleted: () -> Unit
) {
    var name by remember(profile.profile.id) { mutableStateOf(profile.profile.name) }
    var accent by remember(profile.profile.id) { mutableStateOf(profile.profile.accent) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() {
        vm.updateProfile(
            profile.profile.copy(name = name.trim().ifEmpty { profile.profile.name }, accent = accent)
        )
    }

    BackHandler {
        save()
        onDone()
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader(title = "Edit profile") {
            save()
            onDone()
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))
        Text("Color", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AccentPalette.forEach { swatch ->
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = 3.dp,
                            color = if (swatch == accent) Color.White else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { accent = swatch }
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Surface(
            onClick = onOpenPicker,
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Apps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${profile.apps.size} selected", color = Color.White.copy(alpha = 0.6f))
            }
        }

        Spacer(Modifier.weight(1f))
        if (canDelete) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text("Delete profile")
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${profile.profile.name}?") },
            text = { Text("The profile and its app list are removed. Your apps stay installed.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteProfile(profile.profile.id)
                    onDeleted()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

/** Choose which installed apps appear on a profile. Each tap saves immediately. */
@Composable
fun AppPicker(
    vm: LauncherViewModel,
    profile: ProfileWithApps,
    apps: List<AppInfo>,
    onDone: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val chosen = remember(profile.apps) { profile.apps.map { it.packageName }.toSet() }
    val visible = remember(apps, query) {
        apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    BackHandler { onDone() }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader(title = "Apps for ${profile.profile.name}", onBack = onDone)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(Modifier.weight(1f)) {
            items(visible, key = { it.packageName }) { app ->
                val checked = app.packageName in chosen
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.setAppSelected(profile.profile.id, app.packageName, !checked) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(packageName = app.packageName, label = app.label, size = 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = app.label,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Checkbox(checked = checked, onCheckedChange = null)
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}
