package com.abolfazl.accesstube

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.abolfazl.accesstube.settings.AppSettings

@Composable
fun AccessTubeApp(settings: AppSettings) {
    val context = LocalContext.current
    val dark = when (settings.themeMode.value) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val scheme = when {
        settings.dynamicColor.value && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme) {
        Surface(Modifier.fillMaxSize()) { AppNavigation(settings) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppNavigation(settings: AppSettings) {
    val context = LocalContext.current

    // Tiny back stack of routes: "home", "settings", "settings/<category>".
    var stack by rememberSaveable { mutableStateOf(arrayListOf("home")) }
    fun push(route: String) { stack = ArrayList(stack + route) }
    fun pop() { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    BackHandler(enabled = stack.size > 1) { pop() }

    val updates = remember { UpdateController(context.applicationContext) }
    LaunchedEffect(Unit) {
        if (settings.autoCheckUpdates.value) updates.check(silent = true)
    }

    // The channel invitation is decided once, when the app starts.
    var showInvite by remember { mutableStateOf(settings.showChannelPrompt.value) }

    val route = stack.last()
    val titleRes = when {
        route == "home" -> R.string.home_title
        route == "settings" -> R.string.settings
        else -> categoryTitle(route.removePrefix(SettingsRoutes.PREFIX))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titleRes)) },
                navigationIcon = {
                    if (stack.size > 1) {
                        IconButton(onClick = { pop() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (route == "home") {
                        TextButton(onClick = { push("settings") }) { Text(stringResource(R.string.settings)) }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                route == "home" -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.home_placeholder), style = MaterialTheme.typography.bodyLarge)
                }
                route == "settings" -> SettingsHomeScreen(onOpen = { push(SettingsRoutes.PREFIX + it) })
                else -> SettingsCategoryScreen(route.removePrefix(SettingsRoutes.PREFIX), settings, updates)
            }
        }
    }

    UpdateDialogs(updates)

    if (showInvite) {
        ChannelInviteDialog(
            onJoin = {
                openChannel(context)
                settings.showChannelPrompt.set(false)
                showInvite = false
            },
            onLater = { dontShowAgain ->
                if (dontShowAgain) settings.showChannelPrompt.set(false)
                showInvite = false
            },
        )
    }
}

@Composable
private fun ChannelInviteDialog(onJoin: () -> Unit, onLater: (dontShowAgain: Boolean) -> Unit) {
    var dontShowAgain by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { onLater(dontShowAgain) },
        title = { Text(stringResource(R.string.invite_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.invite_text))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = dontShowAgain, role = Role.Checkbox, onValueChange = { dontShowAgain = it }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(checked = dontShowAgain, onCheckedChange = null)
                    Text(stringResource(R.string.invite_dont_show))
                }
            }
        },
        confirmButton = { TextButton(onClick = onJoin) { Text(stringResource(R.string.invite_join)) } },
        dismissButton = { TextButton(onClick = { onLater(dontShowAgain) }) { Text(stringResource(R.string.invite_later)) } },
    )
}
