package com.abolfazl.accesstube

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.abolfazl.updater.UpdateManager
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.media3.common.util.UnstableApi
import com.abolfazl.accesstube.player.PlayerController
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

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppNavigation(settings: AppSettings) {
    val context = LocalContext.current

    val searchState = remember { SearchState() }
    val player = remember { PlayerController(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var videoUrl by rememberSaveable { mutableStateOf("") }
    var videoAudioOnly by rememberSaveable { mutableStateOf(false) }

    // Tiny back stack of routes: "home", "video", "settings", "settings/<category>".
    var stack by rememberSaveable { mutableStateOf(arrayListOf("home")) }
    fun push(route: String) { stack = ArrayList(stack + route) }
    fun pop() { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    BackHandler(enabled = stack.size > 1) { pop() }

    // A change or a tip can open a screen. Back from there leads to the home page.
    fun openAction(action: String) {
        stack = when {
            action == "search" -> arrayListOf("home")
            action == "updates" -> arrayListOf("home", "updates")
            action == "settings" -> arrayListOf("home", "settings")
            action.startsWith("settings_") ->
                arrayListOf("home", "settings", SettingsRoutes.PREFIX + action.removePrefix("settings_"))
            else -> stack
        }
    }

    val updates = remember { UpdateController(context.applicationContext) }

    // Android 13 and later: ask for the notification permission (used for "update ready").
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    updates.requestNotifications = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // After an update, show what is new once. A first install shows nothing.
    var announcement by remember { mutableStateOf<List<ChangeRelease>?>(null) }
    LaunchedEffect(Unit) {
        val current = UpdateManager.installedVersion(context)
        val last = Usage.lastSeenVersion
        if (last == null) {
            Usage.lastSeenVersion = current
        } else if (last != current) {
            val news = ChangelogParser.since(ChangelogStore.load(context), last, current)
            Usage.lastSeenVersion = current
            if (news.isNotEmpty()) announcement = news
        }
        updates.onAppStart(settings)
    }

    // The channel invitation is decided once, when the app starts.
    var showInvite by remember { mutableStateOf(settings.showChannelPrompt.value) }

    val route = stack.last()
    val titleRes = when {
        route == "home" -> R.string.home_title
        route == "video" -> R.string.video_title
        route == "updates" -> R.string.updates_title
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
                route == "home" -> SearchScreen(searchState, settings, onOpen = { url, audioOnly ->
                    videoUrl = url
                    videoAudioOnly = audioOnly
                    push("video")
                })
                route == "video" -> VideoScreen(videoUrl, videoAudioOnly, player, settings)
                route == "updates" -> UpdatesScreen(updates, settings, onAction = ::openAction)
                route == "settings" -> SettingsHomeScreen(onOpen = { push(SettingsRoutes.PREFIX + it) })
                else -> SettingsCategoryScreen(
                    id = route.removePrefix(SettingsRoutes.PREFIX),
                    settings = settings,
                    updates = updates,
                    onOpenRoute = { push(it) },
                    onNeedNotifications = { updates.requestNotifications?.invoke() },
                )
            }
        }
    }

    UpdateDialogHost(updates, settings)

    announcement?.let { news ->
        ChangeAnnouncementDialog(
            news = news,
            onMore = {
                announcement = null
                openAction("updates")
            },
            onClose = { announcement = null },
        )
    }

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

@Composable
private fun ChangeAnnouncementDialog(news: List<ChangeRelease>, onMore: () -> Unit, onClose: () -> Unit) {
    val items = news.flatMap { it.items }.take(6)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.announce_title, news.first().version)) },
        text = {
            Column(
                Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { item ->
                    val tag = when (item.tag) {
                        "new" -> stringResource(R.string.tag_new) + ": "
                        "fix" -> stringResource(R.string.tag_fix) + ": "
                        "improved" -> stringResource(R.string.tag_improved) + ": "
                        else -> ""
                    }
                    Text(tag + item.text)
                }
            }
        },
        confirmButton = { TextButton(onClick = onMore) { Text(stringResource(R.string.announce_more)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.announce_close)) } },
    )
}
