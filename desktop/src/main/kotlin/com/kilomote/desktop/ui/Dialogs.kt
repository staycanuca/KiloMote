@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kilomote.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.TvOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kilomote.desktop.ConfigStore
import com.kilomote.desktop.RemoteController
import com.kilomote.desktop.Shortcut
import com.kilomote.desktop.TvDevice
import com.kilomote.desktop.net.TvDiscovery
import com.kilomote.desktop.net.WebOsClient
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
private fun DialogColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .widthIn(min = 340.dp, max = 500.dp)
            .heightIn(max = 500.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
fun AddTvDialog(controller: RemoteController, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var ip by remember { mutableStateOf("") }
    var foundResults by remember { mutableStateOf<List<TvDiscovery.Found>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Scanning for LG webOS TVs on your network…") }

    val scan: () -> Unit = {
        if (!scanning && !pairing) {
            scanning = true
            scanned = false
            status = "Scanning for LG webOS TVs…"
            scope.launch {
                foundResults = runCatching { controller.discover() }.getOrDefault(emptyList())
                scanning = false
                scanned = true
                status = if (foundResults.isEmpty()) {
                    "No TV found automatically. Enter the TV IP address (shown in TV Settings > Network)."
                } else {
                    "Select a TV to pair:"
                }
            }
        }
    }

    val startPair: (String) -> Unit = { address ->
        if (!pairing) {
            val clean = address.trim()
            ip = clean
            pairing = true
            status = "Connecting to $clean… Accept the prompt on the TV with your TV remote."
            scope.launch {
                val outcome = runCatching { controller.addTv(clean) }
                    .getOrElse { RemoteController.AddTvOutcome.Error(it.message ?: "Pairing failed") }
                when (outcome) {
                    is RemoteController.AddTvOutcome.Added -> onDismiss()
                    is RemoteController.AddTvOutcome.Error -> {
                        pairing = false
                        status = outcome.message
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) { scan() }

    AlertDialog(
        onDismissRequest = { if (!pairing) onDismiss() },
        title = { Text("Add a TV") },
        text = {
            DialogColumn {
                Text(
                    "Make sure the PC and TV are on the same Wi-Fi/LAN. When pairing starts, confirm the prompt on the TV.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = ip,
                        onValueChange = { ip = it },
                        label = { Text("TV IP address") },
                        placeholder = { Text("192.168.1.50") },
                        singleLine = true,
                        enabled = !pairing,
                        modifier = Modifier.weight(1f)
                    )
                    Button(enabled = !pairing && ip.isNotBlank(), onClick = { startPair(ip) }) {
                        Text(if (pairing) "Pairing…" else "Pair")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = scan, enabled = !scanning && !pairing) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (scanning) "Scanning…" else "Scan network")
                    }
                    if (scanning) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                }
                if (pairing) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (foundResults.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Found on network", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    foundResults.forEach { found ->
                        val saved = controller.config.tvs.firstOrNull { it.ip == found.ip }
                        Surface(
                            onClick = {
                                if (saved != null) {
                                    controller.selectTv(saved.id)
                                    onDismiss()
                                } else {
                                    startPair(found.ip)
                                }
                            },
                            enabled = !pairing,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.Tv, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        saved?.name ?: "LG webOS TV",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(found.ip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    if (saved != null) "Saved" else "Pair",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else if (scanned && !scanning) {
                    Text(
                        "Tip: find the TV IP in Settings > Network > Wi-Fi connection > Advanced settings on the TV.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Windows may ask for network access the first time. Allow KiloMote on private networks; discovery uses SSDP multicast and TCP port 3001.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !pairing) { Text("Close") }
        }
    )
}

@Composable
fun TvSwitcherDialog(controller: RemoteController, onDismiss: () -> Unit, onAddTv: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TVs") },
        text = {
            DialogColumn(Modifier.heightIn(max = 420.dp)) {
                if (controller.config.tvs.isEmpty()) {
                    Text("No TVs saved yet.", color = colors.onSurfaceVariant)
                }
                controller.config.tvs.forEach { tv ->
                    val active = tv.id == controller.config.activeId
                    Surface(
                        onClick = {
                            controller.selectTv(tv.id)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Tv, null, tint = if (active) colors.onPrimaryContainer else colors.onSurface)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tv.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) colors.onPrimaryContainer else colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (active) "Active · ${tv.ip}" else tv.ip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAddTv) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add TV")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsDialog(
    controller: RemoteController,
    onDismiss: () -> Unit,
    onAddTv: () -> Unit,
    onEditTv: (TvDevice) -> Unit,
    onEditFavourites: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            DialogColumn {
                SectionLabel("Saved TVs")
                if (controller.config.tvs.isEmpty()) {
                    Text("No TVs saved yet.", color = colors.onSurfaceVariant)
                }
                controller.config.tvs.forEach { tv ->
                    val active = tv.id == controller.config.activeId
                    Surface(
                        onClick = { controller.selectTv(tv.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Tv, null,
                                tint = if (active) colors.onPrimaryContainer else colors.onSurface
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tv.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) colors.onPrimaryContainer else colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (active) "Active · ${tv.ip}" else tv.ip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onEditTv(tv) }) {
                                Icon(Icons.Rounded.Edit, "Edit ${tv.name}", tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
                            }
                        }
                    }
                }
                TextButton(onClick = onAddTv) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a TV")
                }

                HorizontalDivider(color = colors.outlineVariant)
                SectionLabel("Remote")
                ToggleRow(
                    title = "Touchpad instead of D-pad",
                    subtitle = "Start the remote in touchpad mode",
                    checked = controller.config.touchpadDefault
                ) { controller.setTouchpadDefault(it) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Favourite TV apps", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (controller.config.shortcuts.isEmpty()) "No apps selected" else controller.config.shortcuts.joinToString(" · ") { it.label },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onEditFavourites,
                        enabled = controller.activeTv != null
                    ) { Text("Edit (${controller.config.shortcuts.size}/8)") }
                }

                HorizontalDivider(color = colors.outlineVariant)
                SectionLabel("Appearance")
                ToggleRow(
                    title = "Light theme",
                    subtitle = "Off uses the dark remote palette",
                    checked = controller.config.lightTheme
                ) { controller.setLightTheme(it) }
                ToggleRow(
                    title = "Keep window on top",
                    subtitle = "The remote stays above other windows",
                    checked = controller.config.alwaysOnTop
                ) { controller.setAlwaysOnTop(it) }

                HorizontalDivider(color = colors.outlineVariant)
                SectionLabel("About")
                Text(
                    "KiloMote Desktop 2.0.0",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Remote for LG webOS TVs · Local network only · No ads or tracking\n\n" +
                        "KiloMote is independent of LG Electronics. LG and webOS are trademarks of LG Electronics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Text(
                    "Config: ${ConfigStore.configDirectory()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun EditTvDialog(tv: TvDevice, controller: RemoteController, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var name by remember(tv.id) { mutableStateOf(tv.name) }
    var ip by remember(tv.id) { mutableStateOf(tv.ip) }
    var mac by remember(tv.id) { mutableStateOf(tv.mac) }
    var confirmRemove by remember { mutableStateOf(false) }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${tv.name}?") },
            text = {
                Text("This removes the saved pairing key from this PC. You can pair again later. The TV may keep the old device entry until you remove it in its own settings.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        controller.removeTv(tv.id)
                        onDismiss()
                    }
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TV details") },
        text = {
            DialogColumn {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("TV name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("IP address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text("MAC address(es) for wake-on-LAN") },
                    supportingText = { Text("Example: AA:BB:CC:DD:EE:FF (comma-separated for several)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Wake-on-LAN also needs “Mobile TV On” / Wake-on-LAN enabled on the TV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = ip.isNotBlank(),
                onClick = {
                    controller.updateTv(tv.id, name, ip, mac)
                    onDismiss()
                }
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmRemove = true }) {
                    Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp), tint = colors.error)
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", color = colors.error)
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun ShortcutsDialog(controller: RemoteController, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<WebOsClient.AppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(controller.config.shortcuts.map { it.id }.toSet()) }
    var maxReached by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            apps = controller.loadApps()
            if (apps.isEmpty()) error = "The TV did not return any apps. Check the connection and try again."
        } catch (e: Exception) {
            error = e.message ?: "Could not load apps from the TV"
        } finally {
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Favourite TV apps (max 8)") },
        text = {
            DialogColumn {
                when {
                    loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("Loading apps from the TV…")
                        }
                    }
                    error != null -> Text(error!!, color = colors.error)
                    apps.isEmpty() -> Text("No apps found.", color = colors.onSurfaceVariant)
                    else -> {
                        Text(
                            "Selected ${selected.size}/8. Tap an app to toggle it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        if (maxReached) {
                            Text("You can choose at most 8 apps.", style = MaterialTheme.typography.bodySmall, color = colors.error)
                        }
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                            items(apps, key = { it.id }) { app ->
                                val checked = app.id in selected
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        if (checked) {
                                            selected = selected - app.id
                                            maxReached = false
                                        } else if (selected.size >= 8) {
                                            maxReached = true
                                        } else {
                                            selected = selected + app.id
                                            maxReached = false
                                        }
                                    }.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { want ->
                                            if (want) {
                                                if (selected.size >= 8) maxReached = true else {
                                                    selected = selected + app.id
                                                    maxReached = false
                                                }
                                            } else {
                                                selected = selected - app.id
                                                maxReached = false
                                            }
                                        }
                                    )
                                    Text(
                                        app.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !loading && apps.isNotEmpty(),
                onClick = {
                    scope.launch {
                        controller.setShortcuts(apps.filter { it.id in selected }.map { Shortcut(it.id, it.title) })
                        onDismiss()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Shows every app on the TV, with a search box, and launches the one you pick. */
@Composable
fun AppsDialog(controller: RemoteController, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var apps by remember { mutableStateOf<List<WebOsClient.AppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            apps = controller.loadApps().sortedBy { it.title.lowercase() }
            if (apps.isEmpty()) error = "The TV did not return any apps. Check the connection and try again."
        } catch (e: Exception) {
            error = e.message ?: "Could not load apps from the TV"
        } finally {
            loading = false
        }
    }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.title.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("All apps") },
        text = {
            DialogColumn {
                when {
                    loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Loading apps from the TV…")
                    }
                    error != null -> Text(error!!, color = colors.error)
                    else -> {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            label = { Text("Search apps") },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (filtered.isEmpty()) {
                            Text("No apps match \"$query\".", color = colors.onSurfaceVariant)
                        } else {
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                                items(filtered, key = { it.id }) { app ->
                                    Surface(
                                        onClick = {
                                            controller.launchApp(app.id)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.Apps, null, tint = colors.onSurfaceVariant)
                                            Text(
                                                app.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun InputPickerDialog(controller: RemoteController, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var inputs by remember { mutableStateOf<List<WebOsClient.InputSource>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            inputs = controller.loadInputs()
        } catch (e: Exception) {
            error = e.message ?: "Could not read the TV inputs"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Input") },
        text = {
            DialogColumn {
                when {
                    inputs == null && error == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Reading inputs from the TV…")
                    }
                    error != null -> Text(error!!, color = colors.error)
                    inputs.isNullOrEmpty() -> Text("TV not reachable or no inputs returned.", color = colors.onSurfaceVariant)
                    else -> {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                            items(inputs!!, key = { it.id }) { input ->
                                Surface(
                                    onClick = {
                                        controller.startInput(input.id)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                ) {
                                    Text(input.label, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ModeDialog(mode: WebOsClient.Mode, controller: RemoteController, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var choices by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var applying by remember { mutableStateOf(false) }

    LaunchedEffect(mode) {
        val result = controller.loadModeChoices(mode)
        if (result.isSuccess) {
            val list = result.getOrNull().orEmpty()
            if (list.isEmpty()) error = "The TV didn't provide any selectable modes." else choices = list
        } else {
            error = result.exceptionOrNull()?.message ?: "Could not read modes from the TV"
        }
    }

    AlertDialog(
        onDismissRequest = { if (!applying) onDismiss() },
        title = { Text(mode.title) },
        text = {
            DialogColumn {
                if (applying) LinearProgressIndicator(Modifier.fillMaxWidth())
                when {
                    error != null -> {
                        Text(error!!, color = colors.error)
                        TextButton(onClick = {
                            controller.openTvSettings(mode.category, "Choose your mode in the TV's settings")
                            onDismiss()
                        }) { Text("Open TV settings") }
                    }
                    choices == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Reading modes from the TV…")
                    }
                    else -> {
                        choices!!.forEachIndexed { index, (id, label) ->
                            Surface(
                                onClick = {
                                    if (!applying) {
                                        applying = true
                                        scope.launch {
                                            when (val result = controller.applyMode(mode, id)) {
                                                is WebOsClient.Result.Error -> controller.notify(result.message)
                                                WebOsClient.Result.NeedsPairing -> controller.notify("Accept the pairing prompt on the TV")
                                                WebOsClient.Result.Success -> Unit
                                            }
                                            applying = false
                                            onDismiss()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (index == 0) colors.primaryContainer else colors.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = index == 0, onClick = null)
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (index == 0) colors.onPrimaryContainer else colors.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (!applying) onDismiss() }) { Text("Close") } }
    )
}

@Composable
fun MessageDialog(controller: RemoteController, onDismiss: () -> Unit) {
    var message by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Send message to TV") },
        text = {
            DialogColumn {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message") },
                    placeholder = { Text("Dinner is ready!") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "The TV shows this as a notification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(enabled = message.isNotBlank(), onClick = {
                controller.showOnTv(message)
                onDismiss()
            }) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun KeyboardDialog(controller: RemoteController, onDismiss: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    var text by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TV keyboard") },
        text = {
            DialogColumn {
                OutlinedTextField(
                    value = text,
                    onValueChange = { current ->
                        if (current.length > sent.length && current.startsWith(sent)) {
                            controller.sendText(current.substring(sent.length))
                        } else if (sent.length > current.length && sent.startsWith(current)) {
                            controller.deleteText(sent.length - current.length)
                        } else {
                            controller.sendText(current, replace = true)
                        }
                        sent = current
                        text = current
                    },
                    label = { Text("Type to send to the TV…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                                controller.sendEnter()
                                true
                            } else false
                        }
                )
                Text(
                    "Text is sent to the focused field on the TV. Press Enter to confirm there.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                controller.sendEnter()
                onDismiss()
            }) { Text("Send Enter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private data class MoreTile(val icon: ImageVector, val label: String, val action: () -> Unit)

@Composable
fun MoreDialog(
    controller: RemoteController,
    onDismiss: () -> Unit,
    onPicture: () -> Unit,
    onSound: () -> Unit,
    onAudio: () -> Unit,
    onMessage: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var slider by remember(controller.brightness) {
        mutableStateOf((controller.brightness ?: 0).toFloat())
    }

    val adjustBrightness: (Int) -> Unit = { delta ->
        val current = controller.brightness
        if (current == null) {
            controller.openTvSettings("picture", "Adjust brightness in the TV's Picture settings")
            onDismiss()
        } else {
            controller.setBrightnessLevel((current + delta).coerceIn(0, 100))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("More controls") },
        text = {
            DialogColumn {
                val tiles = listOf(
                    MoreTile(Icons.Rounded.Image, "Picture mode", onPicture),
                    MoreTile(Icons.Rounded.GraphicEq, "Sound mode", onSound),
                    MoreTile(Icons.Rounded.Speaker, "Audio output", onAudio),
                    MoreTile(
                        Icons.Rounded.TvOff,
                        if (controller.isScreenOff) "Screen on" else "Screen off"
                    ) { controller.toggleScreen() },
                    MoreTile(Icons.AutoMirrored.Rounded.Message, "Message on TV", onMessage),
                    MoreTile(Icons.Rounded.LiveTv, "Guide") {
                        controller.sendKey("GUIDE")
                        onDismiss()
                    }
                )
                tiles.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { tile ->
                            LabeledTile(tile.icon, tile.label, Modifier.weight(1f)) { tile.action() }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                Text("Color keys", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        "RED" to Color(0xFFE53935),
                        "GREEN" to Color(0xFF43A047),
                        "YELLOW" to Color(0xFFFDD835),
                        "BLUE" to Color(0xFF1E88E5)
                    ).forEach { (key, color) ->
                        ColorKey(color, key.lowercase().replaceFirstChar(Char::uppercase), Modifier.weight(1f)) {
                            controller.sendKey(key)
                        }
                    }
                }

                Text("Brightness", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircleKey(Icons.Rounded.Remove, "Brightness down", size = 44.dp) { adjustBrightness(-5) }
                    Slider(
                        value = slider,
                        onValueChange = { slider = it },
                        onValueChangeFinished = { controller.setBrightnessLevel(slider.roundToInt()) },
                        enabled = controller.brightness != null,
                        modifier = Modifier.weight(1f)
                    )
                    CircleKey(Icons.Rounded.Add, "Brightness up", size = 44.dp) { adjustBrightness(5) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.BrightnessMedium, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(controller.brightness?.toString() ?: "Unavailable", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
