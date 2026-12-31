package com.kilomote.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kilomote.desktop.net.WebOsClient
import com.kilomote.desktop.ui.AddTvDialog
import com.kilomote.desktop.ui.AppsDialog
import com.kilomote.desktop.ui.EditTvDialog
import com.kilomote.desktop.ui.InputPickerDialog
import com.kilomote.desktop.ui.KeyboardDialog
import com.kilomote.desktop.ui.KiloMoteTheme
import com.kilomote.desktop.ui.MessageDialog
import com.kilomote.desktop.ui.ModeDialog
import com.kilomote.desktop.ui.MoreDialog
import com.kilomote.desktop.ui.RemoteScreen
import com.kilomote.desktop.ui.SettingsDialog
import com.kilomote.desktop.ui.ShortcutsDialog
import com.kilomote.desktop.ui.TvSwitcherDialog

private sealed interface AppDialog {
    data object AddTv : AppDialog
    data object TvSwitcher : AppDialog
    data object Settings : AppDialog
    data class EditTv(val tv: TvDevice) : AppDialog
    data object Shortcuts : AppDialog
    data object Apps : AppDialog
    data object Inputs : AppDialog
    data object Keyboard : AppDialog
    data object More : AppDialog
    data class Mode(val mode: WebOsClient.Mode) : AppDialog
    data object Message : AppDialog
}

@Composable
fun App(controller: RemoteController) {
    KiloMoteTheme(light = controller.config.lightTheme) {
        AppContent(controller)
    }
}

@Composable
private fun AppContent(controller: RemoteController) {
    var dialog by remember { mutableStateOf<AppDialog?>(null) }

    androidx.compose.runtime.LaunchedEffect(dialog) {
        controller.dialogOpen = dialog != null
    }

    RemoteScreen(
        controller = controller,
        onAddTv = { dialog = AppDialog.AddTv },
        onSelectTv = { dialog = if (controller.hasTv) AppDialog.TvSwitcher else AppDialog.AddTv },
        onSettings = { dialog = AppDialog.Settings },
        onEditFavourites = { dialog = if (controller.hasTv) AppDialog.Shortcuts else AppDialog.AddTv },
        onApps = { dialog = if (controller.hasTv) AppDialog.Apps else AppDialog.AddTv },
        onInput = { dialog = if (controller.hasTv) AppDialog.Inputs else AppDialog.AddTv },
        onType = { dialog = if (controller.hasTv) AppDialog.Keyboard else AppDialog.AddTv },
        onMessage = { dialog = if (controller.hasTv) AppDialog.Message else AppDialog.AddTv },
        onMore = { dialog = if (controller.hasTv) AppDialog.More else AppDialog.AddTv }
    )

    when (val current = dialog) {
        null -> Unit
        AppDialog.AddTv -> AddTvDialog(controller) { dialog = null }
        AppDialog.TvSwitcher -> TvSwitcherDialog(
            controller = controller,
            onDismiss = { dialog = null },
            onAddTv = { dialog = AppDialog.AddTv }
        )
        AppDialog.Settings -> SettingsDialog(
            controller = controller,
            onDismiss = { dialog = null },
            onAddTv = { dialog = AppDialog.AddTv },
            onEditTv = { dialog = AppDialog.EditTv(it) },
            onEditFavourites = { dialog = AppDialog.Shortcuts }
        )
        is AppDialog.EditTv -> EditTvDialog(current.tv, controller) { dialog = null }
        AppDialog.Shortcuts -> ShortcutsDialog(controller) { dialog = null }
        AppDialog.Apps -> AppsDialog(controller) { dialog = null }
        AppDialog.Inputs -> InputPickerDialog(controller) { dialog = null }
        AppDialog.Keyboard -> KeyboardDialog(controller) { dialog = null }
        is AppDialog.Mode -> ModeDialog(current.mode, controller) { dialog = null }
        AppDialog.Message -> MessageDialog(controller) { dialog = null }
        AppDialog.More -> MoreDialog(
            controller = controller,
            onDismiss = { dialog = null },
            onPicture = { dialog = AppDialog.Mode(WebOsClient.Mode.PICTURE) },
            onSound = { dialog = AppDialog.Mode(WebOsClient.Mode.SOUND) },
            onAudio = {
                controller.openTvSettings("sound", "Choose Sound Out in the TV's Sound settings")
                dialog = null
            },
            onMessage = { dialog = AppDialog.Message }
        )
    }
}
