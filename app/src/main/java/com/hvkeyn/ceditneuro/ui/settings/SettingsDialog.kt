package com.hvkeyn.ceditneuro.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Intent
import android.provider.Settings
import com.hvkeyn.ceditneuro.agent.SkillEntry
import com.hvkeyn.ceditneuro.agent.SkillNote
import com.hvkeyn.ceditneuro.data.AgentSettings
import com.hvkeyn.ceditneuro.data.CatalogModel
import com.hvkeyn.ceditneuro.data.ModelCatalog
import com.hvkeyn.ceditneuro.data.ModelProvider
import com.hvkeyn.ceditneuro.data.RemoteServer
import com.hvkeyn.ceditneuro.net.ProviderBalance
import com.hvkeyn.ceditneuro.access.MobileAccessibilityService
import com.hvkeyn.ceditneuro.ui.CompanionMood
import com.hvkeyn.ceditneuro.ui.CompanionProgressStore
import com.hvkeyn.ceditneuro.ui.CompanionRoster
import com.hvkeyn.ceditneuro.ui.chat.CompanionAvatar
import com.hvkeyn.ceditneuro.ui.theme.NeuroSelected
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsDialog(
    settings: AgentSettings,
    onSettingsChange: ((AgentSettings) -> AgentSettings) -> Unit,
    onTestRemote: (RemoteServer) -> Unit,
    versionName: String,
    profileName: String,
    profileNames: List<String>,
    onSaveProfile: (String) -> Unit,
    onUseProfile: (String) -> Unit,
    onCheckUpdate: () -> Unit,
    onListSkills: () -> List<SkillEntry>,
    onReadSkill: (String, String) -> SkillNote,
    onWriteSkill: (String, String, String, Boolean) -> SkillNote,
    onDeleteSkill: (String, String) -> SkillNote,
    onOpenUsage: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    var profileDraft by rememberSaveable(profileName) { mutableStateOf(profileName) }
    var openSection by rememberSaveable { mutableStateOf("models") }
    val settingsContext = LocalContext.current
    val companionPicker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                val file = java.io.File(settingsContext.filesDir, "companion-custom.img")
                settingsContext.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                draft = draft.copy(companionImage = file.absolutePath)
            }
        }
    }
    val spritePicker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                val file = java.io.File(settingsContext.filesDir, "companion-sprite.img")
                settingsContext.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                draft = draft.copy(companionSprite = file.absolutePath)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "Language models",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SettingsSection(
                        title = "Models",
                        summary = draft.modelLabel(),
                        expanded = openSection == "models",
                        onToggle = { openSection = if (openSection == "models") "" else "models" },
                    ) {
                        draft.providers.forEach { provider ->
                            ProviderCard(
                                provider = provider,
                                selectedProviderId = draft.activeProviderId,
                                selectedModel = draft.activeModel,
                                onSelectModel = { modelName ->
                                    draft = draft.copy(
                                        activeProviderId = provider.id,
                                        activeModel = modelName,
                                    )
                                },
                                onChange = { updated ->
                                    draft = draft.copy(
                                        providers = draft.providers.map { item ->
                                            if (item.id == provider.id) updated else item
                                        },
                                    )
                                },
                                onRemove = if (provider.builtin || draft.providers.size == 1) {
                                    null
                                } else {
                                    {
                                        val remaining = draft.providers.filterNot { it.id == provider.id }
                                        draft = draft.copy(providers = remaining).normalized()
                                    }
                                },
                            )
                        }
                        if (draft.providers.none { it.id == ModelCatalog.WEB_PHONE_ID }) {
                            TextButton(onClick = {
                                draft = draft.copy(providers = draft.providers + ModelCatalog.webPhone())
                            }) { Text("Add free DeepSeek web (on this phone)") }
                        }
                        if (draft.providers.none { it.id == ModelCatalog.QWEN_PHONE_ID }) {
                            TextButton(onClick = {
                                draft = draft.copy(providers = draft.providers + ModelCatalog.qwenPhone())
                            }) { Text("Add free Qwen web (on this phone)") }
                        }
                        if (draft.providers.none { it.id == ModelCatalog.WEB_BRIDGE_ID }) {
                            TextButton(onClick = {
                                draft = draft.copy(providers = draft.providers + ModelCatalog.webBridge())
                            }) { Text("Add free DeepSeek web bridge (computer)") }
                        }
                        AddProviderForm(
                            onAdd = { provider ->
                                draft = draft.copy(providers = draft.providers + provider)
                            },
                        )
                    }
                    if (draft.model.supportsReasoning) {
                        SettingsSection(
                            title = "Reasoning",
                            summary = if (draft.thinkingEnabled) draft.reasoningEffort else "Off",
                            expanded = openSection == "reasoning",
                            onToggle = { openSection = if (openSection == "reasoning") "" else "reasoning" },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Thinking", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = draft.thinkingEnabled,
                                    onCheckedChange = { draft = draft.copy(thinkingEnabled = it) },
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AgentSettings.REASONING_EFFORTS.forEach { effort ->
                                    FilterChip(
                                        selected = draft.reasoningEffort == effort,
                                        onClick = { draft = draft.copy(reasoningEffort = effort) },
                                        label = { Text(effort) },
                                    )
                                }
                            }
                        }
                    }
                    SettingsSection(
                        title = "Agent",
                        summary = "${workLabel(draft.workFocus)} · Net ${if (draft.networkEnabled) "on" else "off"} · Run ${if (draft.execAllowed == true) "on" else "off"}",
                        expanded = openSection == "agent",
                        onToggle = { openSection = if (openSection == "agent") "" else "agent" },
                    ) {
                        Text("Work", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "Edit keeps file tools. Build also loads installers. Remote also loads the server tools. Study loads the research log, report, and figure.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                AgentSettings.WORK_EDIT to "Edit",
                                AgentSettings.WORK_BUILD to "Build",
                                AgentSettings.WORK_REMOTE to "Remote",
                                AgentSettings.WORK_STUDY to "Study",
                            ).forEach { (id, label) ->
                                FilterChip(
                                    selected = draft.workFocus == id,
                                    onClick = { draft = draft.copy(workFocus = id) },
                                    label = { Text(label) },
                                )
                            }
                        }
                        ToggleRow(
                            title = "Agent network",
                            detail = "Let the agent download files and install modules.",
                            checked = draft.networkEnabled,
                            onCheckedChange = { draft = draft.copy(networkEnabled = it) },
                        )
                        ToggleRow(
                            title = "You should know",
                            detail = "A local note above the message when a reply hides a failure or crosses a limit you set. It does not call another model.",
                            checked = draft.youShouldKnow,
                            onCheckedChange = { draft = draft.copy(youShouldKnow = it) },
                        )
                        ToggleRow(
                            title = "Run installed programs",
                            detail = "Lets the agent install and start compilers inside this app. Asked once if left unset.",
                            checked = draft.execAllowed == true,
                            onCheckedChange = { draft = draft.copy(execAllowed = it) },
                        )
                        ToggleRow(
                            title = "Auto-approve edits",
                            detail = "Reserved for the diff review flow; edits already apply immediately.",
                            checked = draft.autoApproveEdits,
                            onCheckedChange = { draft = draft.copy(autoApproveEdits = it) },
                        )
                        ToggleRow(
                            title = "Auto-save",
                            detail = "Write the active file about a second after typing stops. Save-all remains available.",
                            checked = draft.autoSave,
                            onCheckedChange = { draft = draft.copy(autoSave = it) },
                        )
                        Text("Editor theme", style = MaterialTheme.typography.labelLarge)
                        Text("Phone control", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = if (MobileAccessibilityService.connected) {
                                "Accessibility control is on. No Shizuku or root is needed."
                            } else {
                                "Enable CEdiNeuro in Android Accessibility to control another app without Shizuku or root."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = {
                            runCatching {
                                settingsContext.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }) { Text("Open accessibility settings") }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "darcula" to "Darcula",
                                "github" to "GitHub",
                                "vs2019" to "VS2019",
                                "eclipse" to "Eclipse",
                            ).forEach { (id, label) ->
                                FilterChip(
                                    selected = draft.editorTheme == id,
                                    onClick = { draft = draft.copy(editorTheme = id) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                    SettingsSection(
                        title = "Companion",
                        summary = if (!draft.companionEnabled) "Off" else when {
                            draft.companionSprite == "sample" -> "Pixel"
                            draft.companionSprite.isNotBlank() -> "Custom sprite"
                            else -> (CompanionRoster.byId(draft.companionCharacter)?.name ?: "Auto") +
                                " · Lv ${CompanionProgressStore.peek(settingsContext).level()}"
                        },
                        expanded = openSection == "companion",
                        onToggle = { openSection = if (openSection == "companion") "" else "companion" },
                    ) {
                        ToggleRow(
                            title = "Show the companion",
                            detail = "A small status character above the composer. It reads the agent state; it has no model and no tools.",
                            checked = draft.companionEnabled,
                            onCheckedChange = { draft = draft.copy(companionEnabled = it) },
                        )
                        Text(
                            text = "Auto picks a stable character for each project from the ones suited to the current work focus. Pick a name to keep one everywhere.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Choose a character",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        val sampleFrame = remember {
                            runCatching {
                                settingsContext.assets.open("companions/sample/atlas.png").use { input ->
                                    android.graphics.BitmapFactory.decodeStream(input)
                                }
                            }.getOrNull()?.let { bitmap ->
                                android.graphics.Bitmap.createBitmap(
                                    bitmap,
                                    0,
                                    0,
                                    (bitmap.width / 4).coerceAtLeast(1),
                                    (bitmap.height / 8).coerceAtLeast(1),
                                ).asImageBitmap()
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CompanionChoice(
                                name = "Auto",
                                selected = draft.companionCharacter == CompanionRoster.AUTO &&
                                    draft.companionSprite.isBlank(),
                                onClick = {
                                    draft = draft.copy(
                                        companionCharacter = CompanionRoster.AUTO,
                                        companionSprite = "",
                                    )
                                },
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            if (sampleFrame != null) {
                                CompanionChoice(
                                    name = "Pixel",
                                    selected = draft.companionSprite == "sample",
                                    onClick = { draft = draft.copy(companionSprite = "sample") },
                                ) {
                                    Image(
                                        bitmap = sampleFrame,
                                        contentDescription = "Pixel companion",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(58.dp),
                                    )
                                }
                            }
                            CompanionRoster.all.forEach { character ->
                                CompanionChoice(
                                    name = character.name,
                                    selected = draft.companionCharacter == character.id &&
                                        draft.companionSprite.isBlank(),
                                    onClick = {
                                        draft = draft.copy(
                                            companionCharacter = character.id,
                                            companionSprite = "",
                                        )
                                    },
                                ) {
                                    CompanionAvatar(
                                        character = character,
                                        mood = CompanionMood.IDLE,
                                        modifier = Modifier.size(58.dp),
                                    )
                                }
                            }
                        }
                        val selectedCharacter = CompanionRoster.byId(draft.companionCharacter)
                        Text(
                            text = when {
                                draft.companionSprite == "sample" -> "Pixel — bundled CC0 sample sprite."
                                draft.companionSprite.isNotBlank() -> "Custom sprite sheet."
                                selectedCharacter != null -> "${selectedCharacter.name} — ${selectedCharacter.tagline}"
                                else -> "Auto follows the project and current work focus."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val petProgress = remember { CompanionProgressStore.peek(settingsContext) }
                        Text(
                            text = "Pet level ${petProgress.level()} · ${petProgress.completed} completed runs · ${petProgress.achievements.size} achievements. Tap the pet above the composer for the day card and quiet mode.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (draft.companionImage.isNotBlank()) {
                            val imageFile = java.io.File(draft.companionImage)
                            if (imageFile.isFile) {
                                val bitmap = remember(imageFile.absolutePath, imageFile.lastModified()) {
                                    android.graphics.BitmapFactory.decodeFile(imageFile.absolutePath)?.asImageBitmap()
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Custom companion",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape),
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                companionPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                            }) { Text(if (draft.companionImage.isBlank()) "Choose an image" else "Replace image") }
                            if (draft.companionImage.isNotBlank()) {
                                TextButton(onClick = { draft = draft.copy(companionImage = "") }) { Text("Use drawn roster") }
                            }
                        }
                        Text(
                            text = "A custom image stays on this phone. Use only art you have the right to use; copyrighted characters are not bundled.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Sprite sheet: 4 columns × 8 rows, one transparent frame per cell. Rows: idle, sleep, think, work, team, happy, worry, offline.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                spritePicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                            }) { Text(if (draft.companionSprite.isBlank()) "Choose sprite sheet" else "Replace sprite sheet") }
                            TextButton(onClick = { draft = draft.copy(companionSprite = "sample") }) { Text("Use sample atlas") }
                            if (draft.companionSprite.isNotBlank()) {
                                TextButton(onClick = { draft = draft.copy(companionSprite = "") }) { Text("Use image/roster") }
                            }
                        }
                        if (draft.companionSprite == "sample") {
                            val sample = remember {
                                runCatching {
                                    settingsContext.assets.open("companions/sample/atlas.png").use { input ->
                                        android.graphics.BitmapFactory.decodeStream(input)
                                    }
                                }.getOrNull()
                            }
                            if (sample != null) {
                                val frame = remember(sample) {
                                    android.graphics.Bitmap.createBitmap(
                                        sample,
                                        0,
                                        0,
                                        (sample.width / 4).coerceAtLeast(1),
                                        (sample.height / 8).coerceAtLeast(1),
                                    ).asImageBitmap()
                                }
                                Image(
                                    bitmap = frame,
                                    contentDescription = "Sample sprite frame",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(64.dp),
                                )
                            }
                        }
                        ToggleRow(
                            title = "Pixel effects",
                            detail = "Sleep z, thinking dots, work sparks, team links, happy stars, and worry glitches around the character.",
                            checked = draft.companionEffects,
                            onCheckedChange = { draft = draft.copy(companionEffects = it) },
                        )
                    }
                    SettingsSection(
                        title = "Servers",
                        summary = draft.remotes.find { it.id == draft.activeRemoteId }?.label() ?: "None",
                        expanded = openSection == "servers",
                        onToggle = { openSection = if (openSection == "servers") "" else "servers" },
                    ) {
                        RemoteSettingsSection(
                            draft = draft,
                            onDraft = { draft = it },
                            onTest = onTestRemote,
                        )
                    }
                    SettingsSection(
                        title = "Proxy",
                        summary = if (draft.proxy.usable()) "${draft.proxy.type} ${draft.proxy.host}:${draft.proxy.port}" else "Off",
                        expanded = openSection == "proxy",
                        onToggle = { openSection = if (openSection == "proxy") "" else "proxy" },
                    ) {
                        Text(
                            text = "Used for this app's requests to your servers: HTTP, FTP, SFTP, and mail. The model chat stays direct.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ToggleRow(
                            title = "Use proxy",
                            detail = "Turn this on after the host and port are filled.",
                            checked = draft.proxy.enabled,
                            onCheckedChange = { draft = draft.copy(proxy = draft.proxy.copy(enabled = it)) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("socks", "http").forEach { kind ->
                                FilterChip(
                                    selected = draft.proxy.type == kind,
                                    onClick = { draft = draft.copy(proxy = draft.proxy.copy(type = kind)) },
                                    label = { Text(kind) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.proxy.host,
                            onValueChange = { draft = draft.copy(proxy = draft.proxy.copy(host = it.trim())) },
                            label = { Text("Host") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.proxy.port.toString(),
                            onValueChange = { draft = draft.copy(proxy = draft.proxy.copy(port = it.toIntOrNull() ?: draft.proxy.port)) },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.proxy.username,
                            onValueChange = { draft = draft.copy(proxy = draft.proxy.copy(username = it)) },
                            label = { Text("Username, if the proxy asks") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.proxy.password,
                            onValueChange = { draft = draft.copy(proxy = draft.proxy.copy(password = it)) },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SettingsSection(
                        title = "Desk",
                        summary = draft.mailHost.ifBlank { "Mail and notifications" },
                        expanded = openSection == "desk",
                        onToggle = { openSection = if (openSection == "desk") "" else "desk" },
                    ) {
                        val context = LocalContext.current
                        Text(
                            text = "The agent can list, reply to, and clear notifications, and read or send mail, after you allow access and save the mailbox.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Text("Allow notification access") }
                        OutlinedTextField(
                            value = draft.mailHost,
                            onValueChange = { draft = draft.copy(mailHost = it.trim()) },
                            label = { Text("IMAP host") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.mailPort.toString(),
                            onValueChange = { draft = draft.copy(mailPort = it.toIntOrNull() ?: draft.mailPort) },
                            label = { Text("IMAP port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.mailUsername,
                            onValueChange = { draft = draft.copy(mailUsername = it.trim()) },
                            label = { Text("Mail login") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.mailPassword,
                            onValueChange = { draft = draft.copy(mailPassword = it) },
                            label = { Text("Mail password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.smtpHost,
                            onValueChange = { draft = draft.copy(smtpHost = it.trim()) },
                            label = { Text("SMTP host, if different") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.smtpPort.toString(),
                            onValueChange = { draft = draft.copy(smtpPort = it.toIntOrNull() ?: draft.smtpPort) },
                            label = { Text("SMTP port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SettingsSection(
                        title = "Skills",
                        summary = "Procedures the agent can follow",
                        expanded = openSection == "skills",
                        onToggle = { openSection = if (openSection == "skills") "" else "skills" },
                    ) {
                        SkillsEditor(onListSkills, onReadSkill, onWriteSkill, onDeleteSkill)
                    }
                    SettingsSection(
                        title = "Token usage",
                        summary = "Spend, cache, models",
                        expanded = openSection == "usage",
                        onToggle = { openSection = if (openSection == "usage") "" else "usage" },
                    ) {
                        Text(
                            "A local ledger of prompt, completion, cached, and latency per call. It stores no prompts or code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onOpenUsage) { Text("Open usage report") }
                    }
                    SettingsSection(
                        title = "Profile",
                        summary = profileName,
                        expanded = openSection == "profile",
                        onToggle = { openSection = if (openSection == "profile") "" else "profile" },
                    ) {
                        Text(
                            text = "Saved in CEditNeuro/profiles on this phone. A new install loads the active profile after storage access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = profileDraft,
                                onValueChange = { profileDraft = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("Name") },
                            )
                            TextButton(
                                onClick = { onSaveProfile(profileDraft) },
                                enabled = profileDraft.isNotBlank(),
                            ) { Text("Save") }
                        }
                        if (profileNames.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                profileNames.forEach { name ->
                                    FilterChip(
                                        selected = name == profileName,
                                        onClick = { onUseProfile(name) },
                                        label = { Text(name) },
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Version $versionName",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCheckUpdate) { Text("Check for updates") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            onSettingsChange { draft.normalized() }
                            onDismiss()
                        },
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (!expanded) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
        }
        HorizontalDivider()
    }
}

private fun workLabel(focus: String): String = when (focus) {
    AgentSettings.WORK_BUILD -> "Build"
    AgentSettings.WORK_REMOTE -> "Remote"
    AgentSettings.WORK_STUDY -> "Study"
    else -> "Edit"
}

@Composable
private fun ToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ProviderCard(
    provider: ModelProvider,
    selectedProviderId: String,
    selectedModel: String,
    onSelectModel: (String) -> Unit,
    onChange: (ModelProvider) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(provider.name, style = MaterialTheme.typography.titleMedium)
            if (onRemove != null) {
                TextButton(onClick = onRemove) { Text("Remove") }
            }
        }
        if (provider.id != ModelCatalog.WEB_PHONE_ID && provider.id != ModelCatalog.QWEN_PHONE_ID) {
            OutlinedTextField(
                value = provider.apiUrl,
                onValueChange = { onChange(provider.copy(apiUrl = it)) },
                label = { Text("API URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (provider.id == ModelCatalog.WEB_PHONE_ID) {
            WebPhoneLine()
        } else if (provider.id == ModelCatalog.QWEN_PHONE_ID) {
            QwenPhoneLine()
        } else if (provider.keyless) {
            Text(
                text = "No key and no payment: the bridge on your computer talks to the free DeepSeek web chat with your account. " +
                    "Run it there with python app.py. Keep 127.0.0.1 and run adb reverse tcp:8000 tcp:8000, or start it with " +
                    "HOST=0.0.0.0 and put the computer's LAN address here. The context is 64K, so old turns are shortened.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BridgeLine(provider.apiUrl)
        } else {
            OutlinedTextField(
                value = provider.apiKey,
                onValueChange = { onChange(provider.copy(apiKey = it)) },
                label = { Text("API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            BalanceLine(provider.apiUrl, provider.apiKey)
        }
        if (provider.id != ModelCatalog.WEB_PHONE_ID && provider.id != ModelCatalog.QWEN_PHONE_ID) {
            ModelsLine(provider.apiUrl, provider.apiKey) { fetched ->
                onChange(
                    provider.copy(
                        models = ModelCatalog.adopt(fetched.names, provider.models, fetched.contextTokens),
                    ),
                )
            }
        }
        provider.models.forEach { model ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                RadioButton(
                    selected = provider.id == selectedProviderId && model.name == selectedModel,
                    onClick = { onSelectModel(model.name) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(model.displayName, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("Images", style = MaterialTheme.typography.labelSmall)
                Switch(
                    checked = model.seesImages(),
                    onCheckedChange = { enabled ->
                        onChange(
                            provider.copy(
                                models = provider.models.map {
                                    if (it.name == model.name) it.copy(supportsVision = enabled) else it
                                },
                            ),
                        )
                    },
                )
            }
        }
        AddModelRow(provider.apiUrl, provider.apiKey, provider.models.map { it.name }) { name, displayName, reasoning, vision ->
            onChange(
                provider.copy(
                    models = provider.models + CatalogModel(
                        name = name,
                        displayName = displayName.ifBlank { name },
                        supportsReasoning = reasoning,
                        supportsVision = vision,
                    ),
                ),
            )
        }
        HorizontalDivider()
    }
}

@Composable
private fun BalanceLine(apiUrl: String, apiKey: String) {
    var text by remember(apiUrl, apiKey) { mutableStateOf(if (apiKey.isBlank()) "No API key." else "Checking balance…") }
    val scope = rememberCoroutineScope()
    fun refresh() {
        if (apiKey.isBlank()) {
            text = "No API key."
            return
        }
        text = "Checking balance…"
        scope.launch {
            text = withContext(Dispatchers.IO) { ProviderBalance.lookup(apiUrl, apiKey) }
        }
    }
    LaunchedEffect(apiUrl, apiKey) { refresh() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { refresh() }, enabled = apiKey.isNotBlank()) { Text("Balance") }
    }
}

@Composable
private fun BridgeLine(apiUrl: String) {
    var text by remember(apiUrl) { mutableStateOf("Not checked yet.") }
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = {
            text = "Checking…"
            scope.launch { text = withContext(Dispatchers.IO) { ProviderBalance.bridge(apiUrl) } }
        }) { Text("Check") }
    }
}

@Composable
private fun ModelsLine(apiUrl: String, apiKey: String, onModels: (ProviderBalance.FetchModels) -> Unit) {
    var text by remember(apiUrl) { mutableStateOf("Ask the host which models it has. A local server needs no key.") }
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(
            onClick = {
                text = "Fetching models…"
                scope.launch {
                    val fetched = withContext(Dispatchers.IO) { ProviderBalance.fetchModels(apiUrl, apiKey) }
                    if (fetched.names.isEmpty()) {
                        text = fetched.note
                    } else {
                        onModels(fetched)
                        text = "Saved ${fetched.names.size}: " + fetched.names.take(6).joinToString(", ")
                    }
                }
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Models") }
    }
}

@Composable
private fun AddModelRow(
    apiUrl: String,
    apiKey: String,
    existing: List<String>,
    onAdd: (name: String, displayName: String, reasoning: Boolean, vision: Boolean) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var reasoning by rememberSaveable { mutableStateOf(false) }
    var vision by rememberSaveable { mutableStateOf(true) }
    var note by remember(apiUrl) { mutableStateOf("A hidden name is added only after this host accepts it.") }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Add a model", style = MaterialTheme.typography.labelLarge)
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Model id") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Display name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Reasoning", style = MaterialTheme.typography.bodySmall)
            Switch(checked = reasoning, onCheckedChange = { reasoning = it })
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Images (vision)", style = MaterialTheme.typography.bodySmall)
            Switch(checked = vision, onCheckedChange = { vision = it })
        }
        TextButton(
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) return@TextButton
                if (existing.any { it.equals(trimmed, ignoreCase = true) }) {
                    note = "Already in this list."
                    return@TextButton
                }
                note = "Checking $trimmed…"
                scope.launch {
                    val verdict = withContext(Dispatchers.IO) {
                        ProviderBalance.probeModel(apiUrl, apiKey, trimmed)
                    }
                    if (!verdict.startsWith("This host has ")) {
                        note = verdict
                        return@launch
                    }
                    onAdd(trimmed, displayName.trim(), reasoning, vision)
                    name = ""
                    displayName = ""
                    reasoning = false
                    vision = true
                    note = verdict
                }
            },
            enabled = name.isNotBlank(),
        ) { Text("Add model") }
    }
}

@Composable
private fun AddProviderForm(onAdd: (ModelProvider) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var apiUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var modelId by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var fetched by remember { mutableStateOf(ProviderBalance.FetchModels()) }
    var fetchNote by remember { mutableStateOf("Connecting asks the host for its model list. A local server needs no key.") }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Add a provider", style = MaterialTheme.typography.titleSmall)
        Text(
            text = "OpenAI-compatible host. The key is saved only in device settings.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = apiUrl,
            onValueChange = { apiUrl = it },
            label = { Text("API URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = modelId,
            onValueChange = { modelId = it },
            label = { Text("Model id") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Display name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = fetchNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = {
                    fetchNote = "Fetching models…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { ProviderBalance.fetchModels(apiUrl, apiKey) }
                        fetched = result
                        fetchNote = if (result.names.isEmpty()) {
                            result.note
                        } else {
                            "Found ${result.names.size}: " + result.names.take(6).joinToString(", ")
                        }
                    }
                },
                enabled = apiUrl.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Models") }
        }
        TextButton(
            onClick = {
                val providerName = name.trim()
                val url = apiUrl.trim()
                val typed = modelId.trim()
                if (providerName.isEmpty() || url.isEmpty()) return@TextButton
                scope.launch {
                    val result = if (fetched.names.isNotEmpty()) {
                        fetched
                    } else {
                        fetchNote = "Fetching models…"
                        withContext(Dispatchers.IO) { ProviderBalance.fetchModels(url, apiKey) }
                    }
                    val ids = result.names.ifEmpty { listOf(typed).filter { it.isNotEmpty() } }
                    if (ids.isEmpty()) {
                        fetchNote = result.note.ifBlank { "That host did not return a model list." }
                        return@launch
                    }
                    val models = ModelCatalog.adopt(ids, emptyList(), result.contextTokens).map { item ->
                        if (result.names.isEmpty() && item.name == typed && displayName.isNotBlank()) {
                            item.copy(displayName = displayName.trim())
                        } else {
                            item
                        }
                    }
                    onAdd(
                        ModelProvider(
                            id = "custom-" + System.currentTimeMillis().toString(36),
                            name = providerName,
                            apiUrl = url,
                            apiKey = apiKey.trim(),
                            keyless = apiKey.isBlank(),
                            models = models,
                        ),
                    )
                    name = ""
                    apiUrl = ""
                    apiKey = ""
                    modelId = ""
                    displayName = ""
                    fetched = ProviderBalance.FetchModels()
                    fetchNote = "Connecting asks the host for its model list. A local server needs no key."
                }
            },
            enabled = name.isNotBlank() && apiUrl.isNotBlank(),
        ) { Text("Add provider") }
    }
}

@Composable
private fun SkillsEditor(
    onListSkills: () -> List<SkillEntry>,
    onReadSkill: (String, String) -> SkillNote,
    onWriteSkill: (String, String, String, Boolean) -> SkillNote,
    onDeleteSkill: (String, String) -> SkillNote,
) {
    var scope by rememberSaveable { mutableStateOf("project") }
    var name by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var entries by remember { mutableStateOf(onListSkills()) }
    val shown = entries.filter { it.scope == scope }
    Text(
        text = "A skill is a short procedure. Project skills stay in the open folder. Phone skills are available in every project. The agent can list, read, save, and extend them.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = scope == "project", onClick = { scope = "project" }, label = { Text("This project") })
        FilterChip(selected = scope == "app", onClick = { scope = "app" }, label = { Text("On this phone") })
    }
    if (shown.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            shown.forEach { entry ->
                FilterChip(
                    selected = name == entry.name,
                    onClick = {
                        name = entry.name
                        val loaded = onReadSkill(entry.name, entry.scope)
                        if (loaded.error) note = loaded.text else body = loaded.text
                    },
                    label = { Text(entry.name) },
                )
            }
        }
    }
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        label = { Text("Procedure") },
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 180.dp),
    )
    Row {
        TextButton(onClick = {
            val saved = onWriteSkill(name, body, scope, false)
            note = saved.text
            if (!saved.error) {
                name = SkillLibraryName.normalize(name).orEmpty().ifBlank { name }
                entries = onListSkills()
            }
        }) { Text("Save") }
        TextButton(onClick = {
            val saved = onWriteSkill(name, body, scope, true)
            note = saved.text
            if (!saved.error) {
                val loaded = onReadSkill(name, scope)
                if (!loaded.error) body = loaded.text
                entries = onListSkills()
            }
        }) { Text("Extend") }
        TextButton(onClick = {
            val removed = onDeleteSkill(name, scope)
            note = removed.text
            if (!removed.error) {
                body = ""
                entries = onListSkills()
            }
        }) { Text("Delete") }
    }
    if (note.isNotEmpty()) {
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private object SkillLibraryName {
    fun normalize(raw: String): String? = com.hvkeyn.ceditneuro.agent.SkillLibrary.normalizeName(raw)
}


@Composable
private fun CompanionChoice(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) NeuroSelected else MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            content()
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
