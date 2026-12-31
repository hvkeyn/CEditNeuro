package com.hvkeyn.ceditneuro.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.hvkeyn.ceditneuro.CEditNeuroApp
import com.hvkeyn.ceditneuro.agent.AgentNotifications
import com.hvkeyn.ceditneuro.agent.AgentStatus
import com.hvkeyn.ceditneuro.update.AppUpdate
import com.hvkeyn.ceditneuro.update.AppUpdater
import com.hvkeyn.ceditneuro.update.UpdateBus
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hvkeyn.ceditneuro.agent.AgentEvent
import com.hvkeyn.ceditneuro.agent.AgentDoctor
import com.hvkeyn.ceditneuro.agent.HarnessBook
import com.hvkeyn.ceditneuro.agent.AgentLoop
import com.hvkeyn.ceditneuro.agent.BackendChunk
import com.hvkeyn.ceditneuro.agent.ChatMessage
import com.hvkeyn.ceditneuro.agent.ToolTranscript
import com.hvkeyn.ceditneuro.agent.TokenUsage
import com.hvkeyn.ceditneuro.agent.UsageLedger
import com.hvkeyn.ceditneuro.agent.UsageRecord
import com.hvkeyn.ceditneuro.agent.ProjectMemory
import com.hvkeyn.ceditneuro.agent.ResearchSkill
import com.hvkeyn.ceditneuro.agent.SkillEntry
import com.hvkeyn.ceditneuro.agent.SkillLibrary
import com.hvkeyn.ceditneuro.agent.SkillNote
import com.hvkeyn.ceditneuro.agent.buildSetupPrompt
import com.hvkeyn.ceditneuro.agent.teamRolePrompt
import com.hvkeyn.ceditneuro.agent.teamSetupPrompt
import com.hvkeyn.ceditneuro.agent.buildSystemPrompt
import com.hvkeyn.ceditneuro.agent.deepseek.DeepSeekBackend
import com.hvkeyn.ceditneuro.data.AgentSettings
import com.hvkeyn.ceditneuro.data.RemoteServer
import com.hvkeyn.ceditneuro.data.DeviceProfile
import com.hvkeyn.ceditneuro.data.ProfileStore
import com.hvkeyn.ceditneuro.data.ProjectLibrary
import com.hvkeyn.ceditneuro.data.SettingsStore
import com.hvkeyn.ceditneuro.data.StoredChat
import com.hvkeyn.ceditneuro.data.StoredSession
import com.hvkeyn.ceditneuro.data.StoredShell
import com.hvkeyn.ceditneuro.net.AgentNet
import com.hvkeyn.ceditneuro.net.ExtensionBridge
import com.hvkeyn.ceditneuro.net.RemoteClient
import com.hvkeyn.ceditneuro.shell.DeviceShell
import com.hvkeyn.ceditneuro.workspace.StoragePaths
import com.hvkeyn.ceditneuro.shizuku.ShizukuCommandRunner
import com.hvkeyn.ceditneuro.shizuku.ShizukuShell
import com.hvkeyn.ceditneuro.shell.ProgramRun
import com.hvkeyn.ceditneuro.tools.BrowsePageTool
import com.hvkeyn.ceditneuro.tools.EditFileTool
import com.hvkeyn.ceditneuro.tools.HttpRequestTool
import com.hvkeyn.ceditneuro.tools.MailListTool
import com.hvkeyn.ceditneuro.tools.MailReadTool
import com.hvkeyn.ceditneuro.tools.MailSendTool
import com.hvkeyn.ceditneuro.tools.NotificationDismissTool
import com.hvkeyn.ceditneuro.tools.NotificationReplyTool
import com.hvkeyn.ceditneuro.tools.NotificationsTool
import com.hvkeyn.ceditneuro.tools.TimerTool
import com.hvkeyn.ceditneuro.tools.InstallApkTool
import com.hvkeyn.ceditneuro.tools.WebToAppTool
import com.hvkeyn.ceditneuro.tools.UninstallApkTool
import com.hvkeyn.ceditneuro.tools.InstallModuleTool
import com.hvkeyn.ceditneuro.tools.InstallAndroidSdkTool
import com.hvkeyn.ceditneuro.tools.InstallJdkTool
import com.hvkeyn.ceditneuro.tools.InstallProgramTool
import com.hvkeyn.ceditneuro.tools.InstallRuntimeTool
import com.hvkeyn.ceditneuro.tools.AppendSkillTool
import com.hvkeyn.ceditneuro.tools.DeleteSkillTool
import com.hvkeyn.ceditneuro.tools.ListSkillsTool
import com.hvkeyn.ceditneuro.tools.LoadToolsTool
import com.hvkeyn.ceditneuro.tools.ReadSkillTool
import com.hvkeyn.ceditneuro.tools.RememberTool
import com.hvkeyn.ceditneuro.tools.ResearchFigureTool
import com.hvkeyn.ceditneuro.tools.ResearchLogTool
import com.hvkeyn.ceditneuro.tools.ResearchReportTool
import com.hvkeyn.ceditneuro.agent.nextActiveSkills
import com.hvkeyn.ceditneuro.tools.SaveSkillTool
import com.hvkeyn.ceditneuro.tools.UseSkillTool
import com.hvkeyn.ceditneuro.tools.SearchSessionsTool
import com.hvkeyn.ceditneuro.tools.ReaderNoteTool
import com.hvkeyn.ceditneuro.tools.ReaderSketchTool
import com.hvkeyn.ceditneuro.tools.ToolGroups
import com.hvkeyn.ceditneuro.tools.ToolSession
import com.hvkeyn.ceditneuro.tools.ExecuteSystemActionTool
import com.hvkeyn.ceditneuro.tools.MobileUiStore
import com.hvkeyn.ceditneuro.tools.UiActTool
import com.hvkeyn.ceditneuro.tools.UiCollectTool
import com.hvkeyn.ceditneuro.tools.UiDisplayTool
import com.hvkeyn.ceditneuro.tools.UiFindTool
import com.hvkeyn.ceditneuro.tools.UiFrameTool
import com.hvkeyn.ceditneuro.tools.UiStatusTool
import com.hvkeyn.ceditneuro.tools.UiSnapshotTool
import com.hvkeyn.ceditneuro.tools.FetchSystemLayoutTool
import com.hvkeyn.ceditneuro.tools.ShizukuExecTool
import com.hvkeyn.ceditneuro.tools.ZipPathsTool
import com.hvkeyn.ceditneuro.tools.GitDiffTool
import com.hvkeyn.ceditneuro.tools.GitStatusTool
import com.hvkeyn.ceditneuro.tools.DeletePathTool
import com.hvkeyn.ceditneuro.tools.DownloadVideoTool
import com.hvkeyn.ceditneuro.tools.GlobTool
import com.hvkeyn.ceditneuro.tools.MkdirTool
import com.hvkeyn.ceditneuro.tools.MovePathTool
import com.hvkeyn.ceditneuro.tools.NetInfoTool
import com.hvkeyn.ceditneuro.tools.GrepTool
import com.hvkeyn.ceditneuro.tools.ListDirTool
import com.hvkeyn.ceditneuro.tools.ReadFileTool
import com.hvkeyn.ceditneuro.tools.RemoteConnectTool
import com.hvkeyn.ceditneuro.tools.RemoteGetTool
import com.hvkeyn.ceditneuro.tools.RemoteDeleteTool
import com.hvkeyn.ceditneuro.tools.RemoteListTool
import com.hvkeyn.ceditneuro.tools.RemoteMkdirTool
import com.hvkeyn.ceditneuro.tools.RemoteRenameTool
import com.hvkeyn.ceditneuro.tools.SpaceSyncTool
import com.hvkeyn.ceditneuro.tools.RemotePutTool
import com.hvkeyn.ceditneuro.tools.RemoteReadTool
import com.hvkeyn.ceditneuro.tools.RemoteWriteTool
import com.hvkeyn.ceditneuro.tools.SshExecTool
import com.hvkeyn.ceditneuro.tools.ShellTool
import com.hvkeyn.ceditneuro.tools.Tool
import com.hvkeyn.ceditneuro.tools.ToolRegistry
import com.hvkeyn.ceditneuro.tools.TeamTool
import com.hvkeyn.ceditneuro.tools.TeamUpdate
import com.hvkeyn.ceditneuro.tools.WriteFileTool
import com.hvkeyn.ceditneuro.workspace.FileEntry
import com.hvkeyn.ceditneuro.workspace.Workspace
import com.hvkeyn.ceditneuro.video.MediaProgress
import com.hvkeyn.ceditneuro.video.VideoEngine
import com.hvkeyn.ceditneuro.video.VideoSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** A file open in the editor. [onDisk] is the last known saved content. */
data class OpenFile(val path: String, val onDisk: String)

enum class ChatRole { User, Assistant, Reasoning, Tool, Error }

data class ChatEntry(
    val id: Long,
    val role: ChatRole,
    val text: String,
    val toolName: String? = null,
    val streaming: Boolean = false,
)

/** Shell command that runs a script file, or null when the type does not run on its own. */
internal fun runCommandFor(path: String, absolute: String): String? {
    val quoted = "'" + absolute.replace("'", "'\\''") + "'"
    val folder = "'" + absolute.substringBeforeLast('/').replace("'", "'\\''") + "'"
    return when (path.substringAfterLast('.', "").lowercase()) {
        "py" -> "cd $folder && python3 -u $quoted"
        "sh" -> "cd $folder && sh $quoted"
        else -> null
    }
}

internal fun isRunnable(path: String): Boolean = runCommandFor(path, path) != null


data class ShellLine(
    val id: Long,
    val command: String,
    val output: String,
    val running: Boolean = false,
    /** Ran as root or the Shizuku shell user instead of this app. */
    val elevated: Boolean = false,
)

data class FileClipboard(
    val absolutePath: String,
    val name: String,
    val cut: Boolean,
)

data class HostTrustPrompt(val serverId: String, val host: String, val fingerprint: String)

data class ReaderToc(val title: String, val page: Int)

data class BookLine(val mine: Boolean, val text: String)

data class ReaderMention(val title: String, val path: String)

data class ChatThreadInfo(
    val id: String,
    val title: String,
    val icon: String = "chat",
    val archived: Boolean = false,
)

data class ReaderView(
    val path: String,
    val title: String,
    val page: Int,
    val pageCount: Int,
    val chapter: String,
    val theme: String,
    val fontSp: Int,
    val fontName: String,
    val spacing: Float,
    val bookmarked: Boolean,
    val percent: Int,
    val toc: List<ReaderToc>,
    val bookmarks: List<Int>,
    val notes: List<com.hvkeyn.ceditneuro.data.ReaderNote>,
    val ink: List<com.hvkeyn.ceditneuro.data.PageInk> = emptyList(),
    val labels: List<com.hvkeyn.ceditneuro.data.PageLabel> = emptyList(),
    val bookChat: List<BookLine> = emptyList(),
    val anchor: Int = 0,
    val fraction: Float = 0f,
    val canBack: Boolean = false,
    val mentions: List<ReaderMention> = emptyList(),
    val nav: Int = 0,
    val land: Boolean = false,
    val landAnchor: Int = -1,
)

data class WorkspaceUiState(
    val projectRoot: String? = null,
    val recentProjects: List<String> = emptyList(),
    val rootEntries: List<FileEntry> = emptyList(),
    val dirContents: Map<String, List<FileEntry>> = emptyMap(),
    /** Workspace-relative files for quick open, capped to keep the dialog responsive. */
    val projectFiles: List<String> = emptyList(),
    val expandedDirs: Set<String> = emptySet(),
    val openFiles: List<OpenFile> = emptyList(),
    val activePath: String? = null,
    val dirtyPaths: Set<String> = emptySet(),
    val reloadCounter: Long = 0L,
    val chat: List<ChatEntry> = emptyList(),
    val chatThreads: List<ChatThreadInfo> = emptyList(),
    val activeThreadId: String = "main",
    val activeThreadTitle: String = "Main chat",
    val activeThreadIcon: String = "chat",
    val chatVisible: Boolean = false,
    val shellVisible: Boolean = false,
    val shellRunning: Boolean = false,
    val shellLines: List<ShellLine> = emptyList(),
    val shellElevated: Boolean = false,
    /** Skills switched on for this chat, as "scope:name". Their text goes into every run's setup. */
    val activeSkills: List<String> = emptyList(),
    /** False when this phone has no validated network, or the last agent call could not resolve a host. */
    val online: Boolean = true,
    val agentRunning: Boolean = false,
    val agentActivity: AgentActivity? = null,
    /** Live roster of the current read-only team, if one was called this run. */
    val team: TeamUi? = null,
    val message: String? = null,
    val execPrompt: String? = null,
    val hostPrompt: HostTrustPrompt? = null,
    val shareOffer: String? = null,
    val linkVisible: Boolean = false,
    val linkNote: String = "",
    val linkPeer: String = "",
    val linkSent: Int = 0,
    val linkGot: Int = 0,
    val linkDirect: Boolean = false,
    val linkClients: Int = 0,
    val linkActive: Int = 0,
    val linkSpeed: Int = 0,
    /** lead waits on this phone's code, follow joined another code, empty when the link is off. */
    val linkRole: String = "",
    val webVisible: Boolean = false,
    /** True while the running agent is waiting on the in-app browser. */
    val agentBrowsing: Boolean = false,
    val webUrl: String = "",
    val webGeneration: Int = 0,
    /** Browser identity mask: a Chrome UA plus the visible automation shim. */
    val webMask: Boolean = true,
    val appUpdate: AppUpdate? = null,
    val fileClipboard: FileClipboard? = null,
    val otherRuns: List<ProjectRunStatus> = emptyList(),
    val reader: ReaderView? = null,
    /** When a book is open, true puts it above chat and shell. False leaves those panels in front. */
    val readerInFront: Boolean = true,
) {
    val projectName: String?
        get() = projectRoot?.let { File(it).name.ifBlank { it } }
}

/** A project whose agent is still running, or just finished, while another folder is open. */
data class ProjectRunStatus(
    val path: String,
    val name: String,
    val phase: String,
    val focus: String,
    val running: Boolean,
)

/** Live line shown while the agent is waiting, thinking, or running a tool. */
data class AgentActivity(
    val phase: String,
    val context: String,
    val focus: String,
    val startedAt: Long,
    val goal: String = "",
)

data class TeamAgentUi(
    val role: String,
    val status: String,
    val summary: String = "",
    val startedAt: Long = 0L,
    val finishedAt: Long = 0L,
)

data class TeamUi(
    val task: String,
    val agents: List<TeamAgentUi>,
    val active: Boolean,
    val phase: String,
    val startedAt: Long,
)

private class LiveProject(
    val workspace: Workspace,
    val threadId: String,
    var threadTitle: String,
    var threadIcon: String,
    val conversation: MutableList<ChatMessage>,
    val buffers: MutableMap<String, String>,
    val idGenerator: AtomicLong,
    val epoch: AtomicLong = AtomicLong(0),
    var agentJob: Job? = null,
    val liveAnswer: StringBuilder = StringBuilder(),
    var runContext: List<ChatMessage>? = null,
    var runOutcome: String? = null,
    var thoughtTail: String = "",
    var lastThoughtUi: Long = 0L,
    var lastNoticeAt: Long = 0L,
    var lastNoticePhase: String = "",
    var unseenResult: String? = null,
    var treeGeneration: Long = 0L,
    var quickScanAt: Long = 0L,
    var quickFiles: List<String> = emptyList(),
    var persistJob: Job? = null,
    var ui: WorkspaceUiState,
)

class WorkspaceViewModel(
    private val appContext: Context,
    private val settingsStore: SettingsStore,
    private val agentScope: CoroutineScope,
) : ViewModel() {

    private val _state = MutableStateFlow(WorkspaceUiState())
    val state: StateFlow<WorkspaceUiState> = _state.asStateFlow()

    val settings: StateFlow<AgentSettings> = settingsStore.settings

    private var workspace: Workspace? = null
    private val projects = linkedMapOf<String, LiveProject>()
    private var current: LiveProject? = null
    private val usageLedger by lazy { UsageLedger(UsageLedger.file(appContext.filesDir)) }
    private val autoSaveJobs = mutableMapOf<String, Job>()
    private var editorSuggestionJob: Job? = null
    private val deviceShell = DeviceShell(appContext, { settingsStore.current.networkEnabled }) { settingsStore.current.proxy }
    private val shizukuShell = ShizukuShell(appContext)
    private val webBackend by lazy {
        com.hvkeyn.ceditneuro.agent.deepseek.web.DeepSeekWebBackend(appContext, { settingsStore.current })
    }
    private val qwenBackend by lazy {
        com.hvkeyn.ceditneuro.agent.qwen.web.QwenWebBackend(appContext, { settingsStore.current })
    }
    private val backend by lazy {
        DeepSeekBackend(settingsProvider = { settingsStore.current }, web = webBackend, qwen = qwenBackend)
    }
    private val agentNet = AgentNet { settingsStore.current.proxy }
    /** Reads a page or a link into the project. Shared by the agent tool and the browser handoff. */
    private val videoEngine by lazy {
        VideoEngine(deviceShell.toolchain, agentNet, { settingsStore.current.networkEnabled })
    }
    private val pendingDownloads = ArrayDeque<Pair<String, String>>()
    private val execMutex = Mutex()
    private var execWaiter: CompletableDeferred<Boolean>? = null
    private val hostMutex = Mutex()
    private var hostWaiter: CompletableDeferred<Boolean>? = null
    private var browseWaiter: CompletableDeferred<String>? = null
    private var browseGeneration = 0
    private var shizukuDenied = false
    private var browseReportJob: Job? = null
    private val remoteClient = RemoteClient(::ensureHostTrusted) { settingsStore.current.proxy }
    private val beacon = com.hvkeyn.ceditneuro.net.BeaconClient()
    private val peerLines = ArrayDeque<String>()
    private var beaconRole: String = ""
    private var linkName: String = "phone"
    private val seenPeers = mutableSetOf<String>()
    @Volatile
    private var parallelPeer: String = ""
    private var speedBytes = 0
    private var speedMark = System.currentTimeMillis()
    private val library = ProjectLibrary(appContext)
    private val chatThreads = com.hvkeyn.ceditneuro.data.ChatThreadStore(appContext)
    private val readerStore = com.hvkeyn.ceditneuro.data.ReaderStore(appContext)
    private val bookChats = HashMap<String, List<BookLine>>()
    private var pendingMarkup: com.hvkeyn.ceditneuro.data.ReaderRecord? = null
    private var markupJob: kotlinx.coroutines.Job? = null
    private var openPages: List<com.hvkeyn.ceditneuro.reader.BookPage> = emptyList()
    private var readerImages: Map<String, ByteArray> = emptyMap()
    private var openBookKey: String? = null
    private val readerStack = ArrayDeque<Pair<String, Int>>()
    private var readerMentions: List<ReaderMention> = emptyList()
    private var readerNav: Int = 0
    private var readerLand: Boolean = false
    private var readerLandAnchor: Int = -1
    private var sourceText: String = ""
    private val profiles = ProfileStore(appContext)
    private var profileJob: Job? = null
    private var profileGeneration = 0L
    private var profileWrittenGeneration = 0L
    private var profileWrittenAt = 0L
    private var activeProfileName = "default"
    private var allowEmptyProfile = false

    private var updateChecked = false
    private var updateJob: Job? = null
    private val activityJson = Json { ignoreUnknownKeys = true }
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var networkWasUp = false
    private var linkDown = false
    private var linkWatch: Job? = null

    init {
        watchNetwork()
        startExtensionBridge()
        settingsStore.afterChange = { scheduleProfile() }
        library.afterChange = { scheduleProfile() }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { ResearchSkill.ensure(appSkillsDir()) }
        }
        viewModelScope.launch {
            UpdateBus.failures.collect { message ->
                val replace = message.contains("UPDATE_INCOMPATIBLE", ignoreCase = true) ||
                    message.contains("VERSION_DOWNGRADE", ignoreCase = true) ||
                    message.contains("signatures do not match", ignoreCase = true)
                val permission = !replace && (
                    message.contains("USER_RESTRICTED", ignoreCase = true) ||
                    message.contains("not allowed", ignoreCase = true) ||
                    !AppUpdater.canInstallPackages(appContext)
                    )
                val exported = if (replace) {
                    withContext(Dispatchers.IO) { AppUpdater.exportUpdateApk(appContext)?.absolutePath }
                } else {
                    null
                }
                val text = when {
                    replace && exported != null ->
                        "This phone already has CEditNeuro signed with a different key, so Android will not replace it. " +
                            "The new APK is in Downloads:\n$exported\n" +
                            "Uninstall this app, then open that file. The phone profile is kept and the new install loads it."
                    replace ->
                        "This phone already has CEditNeuro signed with a different key, so Android will not replace it. " +
                            "Uninstall this app, then install the new APK. The phone profile is kept and the new install loads it."
                    permission ->
                        "Android is not letting this app install updates. Allow installs for CEditNeuro, then come back."
                    else -> message
                }
                _state.update { current ->
                    val shown = current.appUpdate ?: AppUpdate(versionName = "", notes = "", apkUrl = "")
                    current.copy(
                        appUpdate = shown.copy(
                            downloading = false,
                            installing = false,
                            error = text,
                            needsInstallPermission = permission,
                            replaceInstalled = replace,
                            exportedApk = exported,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Opens the last folder after process death, once storage access is granted.
     * Missing folders are dropped from the list. Chat and shell stay with their project.
     */
    fun restoreLastProject(storageGranted: Boolean) {
        if (!storageGranted) return
        if (workspace != null) {
            _state.update { it.copy(recentProjects = library.roots()) }
            return
        }
        adoptDeviceProfile()
        // Keep every saved root: shared storage can be briefly unavailable at boot.
        // Dropping it here used to erase a project from the list permanently.
        val roots = library.roots()
        val live = roots.filter { path -> File(path).isDirectory }
        _state.update { it.copy(recentProjects = roots) }
        live.firstOrNull()?.let { openProject(File(it)) }
    }

    fun profileNames(): List<String> = profiles.names().ifEmpty { listOf(activeProfileName) }

    fun activeProfileName(): String = activeProfileName

    fun saveProfileAs(name: String) {
        val safe = profiles.safeName(name)
        viewModelScope.launch(Dispatchers.IO) {
            flushProfile()
            activeProfileName = safe
            allowEmptyProfile = library.roots().isEmpty()
            flushProfile()
            showMessage("Profile $safe saved.")
        }
    }

    fun useProfile(name: String) {
        val safe = profiles.safeName(name)
        if (safe == activeProfileName) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { flushProfile() }
            val profile = withContext(Dispatchers.IO) { profiles.read(safe) }
            if (profile == null) {
                showMessage("Profile $safe is missing.")
                return@launch
            }
            applyProfile(profile)
        }
    }

    private fun adoptDeviceProfile() {
        activeProfileName = profiles.activeName()
        if (library.roots().isNotEmpty()) return
        val settings = settingsStore.current
        val configured = settings.providers.any { it.ready } || settings.remotes.isNotEmpty()
        if (configured) return
        val profile = profiles.readActive() ?: return
        val useful = profile.settings.providers.any { it.ready } ||
            profile.settings.remotes.isNotEmpty() ||
            profile.roots.isNotEmpty()
        if (!useful) return
        activeProfileName = profile.name.ifBlank { profiles.safeName(profile.name) }
        settingsStore.replace(profile.settings.normalized())
        val live = profile.roots.filter { path -> File(path).isDirectory }
        if (profile.roots.isNotEmpty()) library.replaceAll(profile.roots, profile.sessions)
        _state.update { it.copy(message = "Profile $activeProfileName loaded.") }
    }

    private fun applyProfile(profile: DeviceProfile) {
        projects.values.toList().forEach { project ->
            project.persistJob?.cancel()
            if (project.agentJob?.isActive == true) abandonAgent(project, announce = false)
        }
        projects.clear()
        current = null
        workspace = null
        activeProfileName = profile.name.ifBlank { profiles.safeName(profile.name) }
        profiles.markActive(activeProfileName)
        settingsStore.replace(profile.settings.normalized())
        val live = profile.roots.filter { path -> File(path).isDirectory }
        allowEmptyProfile = profile.roots.isEmpty()
        library.replaceAll(profile.roots, profile.sessions)
        _state.value = WorkspaceUiState(
            recentProjects = profile.roots,
            message = "Profile $activeProfileName loaded.",
        )
        live.firstOrNull()?.let { openProject(File(it)) }
    }

    private fun scheduleProfile() {
        profileGeneration++
        if (profileJob?.isActive == true) return
        val since = System.currentTimeMillis() - profileWrittenAt
        val wait = (PROFILE_MIN_INTERVAL_MS - since).coerceIn(800L, PROFILE_MIN_INTERVAL_MS)
        profileJob = viewModelScope.launch {
            delay(wait)
            withContext(Dispatchers.IO) { flushProfile() }
        }
    }

    private fun flushProfile() {
        val generation = profileGeneration
        val (roots, sessions) = library.snapshot()
        // Only read the existing 8 MB backup when the roots are empty; the normal
        // path used to decode the whole profile on every chat save.
        val existing = if (roots.isEmpty() && !allowEmptyProfile) profiles.read(activeProfileName) else null
        val keepPrevious = roots.isEmpty() && !allowEmptyProfile &&
            existing != null && existing.roots.isNotEmpty()
        profiles.write(
            name = activeProfileName,
            settings = settingsStore.current,
            roots = if (keepPrevious) existing.roots else roots,
            sessions = if (keepPrevious) existing.sessions else sessions,
        )
        profileWrittenGeneration = generation
        profileWrittenAt = System.currentTimeMillis()
    }

    fun openProject(root: File) {
        val canonical = runCatching { root.canonicalFile }.getOrElse { error ->
            showMessage("Cannot open project: ${error.message}")
            return
        }
        if (!canonical.isDirectory) {
            _state.update { it.copy(otherRuns = runStatuses(current)) }
            showMessage("Folder is not available right now: ${canonical.path}. It stays in the project list; check storage access and try again.")
            return
        }
        val index = chatThreads.ensureMigrated(canonical.path, library.load(canonical.path))
        val active = index.threads.firstOrNull { it.id == index.activeId && !it.archived }
            ?: index.threads.firstOrNull { !it.archived }
            ?: index.threads.first()
        if (current?.workspace?.root?.canonicalPath == canonical.path) {
            current?.let { project -> project.ui = projectSlice(_state.value); persistNow(project) }
            if (current?.threadId != active.id) showThreadProject(canonical.path, index, active)
            else {
                _state.update { it.copy(projectRoot = canonical.path, recentProjects = library.roots()) }
                refreshProjectTree()
            }
            return
        }

        current?.let { leaving ->
            leaving.ui = projectSlice(_state.value)
            persistNow(leaving)
        }

        val project = threadProject(canonical.path, active.id) ?: run {
            val created = runCatching { loadProject(canonical, active) }.getOrElse { error ->
                showMessage("Cannot open project: ${error.message}")
                return
            }
            projects[threadKey(canonical.path, active.id)] = created
            created
        }
        if (canonical.path !in library.roots()) {
            library.save(canonical.path, snapshotSession(project))
        }
        showProject(project)
    }

    fun addChatThread() {
        val project = current ?: return
        val root = project.workspace.root.canonicalPath
        val index = chatThreads.load(root)
        val id = "t${System.currentTimeMillis()}"
        val title = "Chat ${index.threads.size + 1}"
        val thread = com.hvkeyn.ceditneuro.data.StoredThread(id = id, title = title, icon = "chat", createdAt = System.currentTimeMillis())
        project.ui = projectSlice(_state.value)
        persistNow(project)
        chatThreads.save(root, index.copy(activeId = id, threads = index.threads + thread))
        val created = loadProject(File(root), thread)
        projects[threadKey(root, id)] = created
        showProject(created)
    }

    fun selectChatThread(id: String) {
        val project = current ?: return
        if (project.threadId == id) return
        val root = project.workspace.root.canonicalPath
        val index = chatThreads.load(root)
        val thread = index.threads.firstOrNull { it.id == id } ?: return
        project.ui = projectSlice(_state.value)
        persistNow(project)
        val restored = if (thread.archived) thread.copy(archived = false) else thread
        val nextIndex = index.copy(
            activeId = id,
            threads = index.threads.map { if (it.id == id) restored else it },
        )
        chatThreads.save(root, nextIndex)
        showThreadProject(root, nextIndex, restored)
    }

    fun renameChatThread(id: String, title: String, icon: String) {
        val project = current ?: return
        val root = project.workspace.root.canonicalPath
        val cleanTitle = title.trim().take(40).ifBlank { "Chat" }
        val cleanIcon = icon.trim().ifBlank { "chat" }
        val index = chatThreads.load(root)
        val next = index.threads.map {
            if (it.id == id) it.copy(title = cleanTitle, icon = cleanIcon) else it
        }
        chatThreads.save(root, index.copy(threads = next))
        if (project.threadId == id) {
            project.threadTitle = cleanTitle
            project.threadIcon = cleanIcon
        }
        _state.update {
            it.copy(
                chatThreads = threadInfo(index.copy(threads = next)),
                activeThreadTitle = if (project.threadId == id) cleanTitle else it.activeThreadTitle,
                activeThreadIcon = if (project.threadId == id) cleanIcon else it.activeThreadIcon,
            )
        }
    }

    fun archiveChatThread(id: String) {
        val project = current ?: return
        val root = project.workspace.root.canonicalPath
        val index = chatThreads.load(root)
        val nextThreads = index.threads.map { if (it.id == id) it.copy(archived = true) else it }
        if (nextThreads.none { !it.archived }) {
            showMessage("Keep at least one active chat.")
            return
        }
        chatThreads.save(root, index.copy(threads = nextThreads))
        if (project.threadId == id) {
            val next = nextThreads.first { !it.archived }
            chatThreads.save(root, index.copy(activeId = next.id, threads = nextThreads))
            project.ui = projectSlice(_state.value)
            persistNow(project)
            showThreadProject(root, index.copy(activeId = next.id, threads = nextThreads), next)
        } else {
            _state.update { it.copy(chatThreads = threadInfo(index.copy(threads = nextThreads))) }
        }
    }

    fun deleteChatThread(id: String) {
        val project = current ?: return
        val root = project.workspace.root.canonicalPath
        val index = chatThreads.load(root)
        val remaining = index.threads.filterNot { it.id == id }
        if (remaining.isEmpty()) {
            showMessage("A project needs one chat thread.")
            return
        }
        val removed = projects.remove(threadKey(root, id))
        removed?.persistJob?.cancel()
        if (removed?.agentJob?.isActive == true) abandonAgent(removed, announce = false)
        val next = remaining.firstOrNull { !it.archived } ?: remaining.first()
        chatThreads.save(root, index.copy(activeId = next.id, threads = remaining))
        if (project.threadId == id) {
            project.ui = projectSlice(_state.value)
            persistNow(project)
            showThreadProject(root, index.copy(activeId = next.id, threads = remaining), next)
        } else {
            _state.update { it.copy(chatThreads = threadInfo(index.copy(threads = remaining))) }
        }
    }

    fun forgetProject(path: String) {
        val canonical = runCatching { File(path).canonicalPath }.getOrDefault(path)
        val removed = projectsForRoot(canonical)
        removed.forEach { project ->
            projects.remove(threadKey(canonical, project.threadId))
            project.persistJob?.cancel()
            if (project.agentJob?.isActive == true) abandonAgent(project, announce = false)
        }
        chatThreads.forget(canonical)
        val leavingCurrent = current == null || removed.any { it === current } || workspace?.root?.canonicalPath == canonical
        val project = removed.firstOrNull()
        if (leavingCurrent) {
            current = null
            workspace = null
        }
        if (library.roots().size <= 1) allowEmptyProfile = true
        library.forget(canonical)
        val remaining = library.roots()
        if (!leavingCurrent) {
            _state.update { it.copy(recentProjects = remaining, otherRuns = runStatuses(current)) }
            return
        }
        val previous = _state.value
        _state.value = WorkspaceUiState(
            recentProjects = remaining,
            chatVisible = previous.chatVisible,
            shellVisible = previous.shellVisible,
            webVisible = previous.webVisible,
            webUrl = previous.webUrl,
            webGeneration = previous.webGeneration,
            agentBrowsing = previous.agentBrowsing,
            appUpdate = previous.appUpdate,
            otherRuns = runStatuses(null),
        )
        remaining.firstOrNull()?.let { openProject(File(it)) }
    }

    private fun loadProject(canonical: File, thread: com.hvkeyn.ceditneuro.data.StoredThread): LiveProject {
        val opened = Workspace(canonical)
        val session = thread.session
        val files = scanProjectFiles(opened.root)
        val created = LiveProject(
            workspace = opened,
            threadId = thread.id,
            threadTitle = thread.title,
            threadIcon = thread.icon,
            conversation = ToolTranscript.seal(session.conversation).toMutableList(),
            buffers = mutableMapOf(),
            idGenerator = AtomicLong(session.nextId),
            ui = WorkspaceUiState(
                projectRoot = canonical.path,
                rootEntries = opened.children(),
                projectFiles = files,
                chat = session.chat.map { entry ->
                    ChatEntry(
                        id = entry.id,
                        role = runCatching { ChatRole.valueOf(entry.role) }.getOrDefault(ChatRole.Assistant),
                        text = entry.text,
                        toolName = entry.toolName,
                    )
                },
                shellLines = session.shell.map { line ->
                    ShellLine(id = line.id, command = line.command, output = line.output)
                },
                activeSkills = session.activeSkills,
                chatThreads = threadInfo(chatThreads.load(canonical.path)),
                activeThreadId = thread.id,
                activeThreadTitle = thread.title,
                activeThreadIcon = thread.icon,
            ),
        )
        created.quickFiles = files
        created.quickScanAt = System.currentTimeMillis()
        return created
    }

    private fun showThreadProject(root: String, index: com.hvkeyn.ceditneuro.data.StoredThreadIndex, thread: com.hvkeyn.ceditneuro.data.StoredThread) {
        val key = threadKey(root, thread.id)
        val project = projects[key] ?: run {
            val created = loadProject(File(root), thread)
            projects[key] = created
            created
        }
        showProject(project)
    }

    private fun showProject(project: LiveProject) {
        current = project
        workspace = project.workspace
        project.unseenResult = null
        val previous = _state.value
        _state.value = project.ui.copy(
            projectRoot = project.workspace.root.canonicalPath,
            recentProjects = library.roots(),
            chatVisible = previous.chatVisible,
            shellVisible = previous.shellVisible,
            webVisible = previous.webVisible,
            webUrl = previous.webUrl,
            webGeneration = previous.webGeneration,
            agentBrowsing = previous.agentBrowsing,
            appUpdate = previous.appUpdate,
            execPrompt = previous.execPrompt,
            hostPrompt = previous.hostPrompt,
            otherRuns = runStatuses(project),
            online = previous.online,
        ).let { shown ->
            val index = chatThreads.load(project.workspace.root.canonicalPath)
            shown.copy(
                chatThreads = threadInfo(index),
                activeThreadId = project.threadId,
                activeThreadTitle = project.threadTitle,
                activeThreadIcon = project.threadIcon,
            )
        }
        project.ui = projectSlice(_state.value)
        openPages = emptyList()
        readerImages = emptyMap()
        openBookKey = null
        readerStack.clear()
        readerMentions = emptyList()
        sourceText = ""
        viewModelScope.launch { flushPendingDownload() }
        val restore = _state.value.reader?.path
        if (restore != null) {
            viewModelScope.launch {
                val opened = withContext(Dispatchers.IO) {
                    runCatching { loadReader(restore, keepPlace = true) }
                }
                opened.onFailure { showMessage(it.message ?: "Cannot open this book.") }
            }
        }
    }

    private fun projectSlice(state: WorkspaceUiState): WorkspaceUiState =
        state.copy(
            recentProjects = emptyList(),
            message = null,
            execPrompt = null,
            hostPrompt = null,
            appUpdate = null,
            otherRuns = emptyList(),
        )

    private fun runStatuses(except: LiveProject?): List<ProjectRunStatus> =
        projects.values.mapNotNull { project ->
            if (project === except) return@mapNotNull null
            val running = project.agentJob?.isActive == true
            val result = project.unseenResult
            if (!running && result.isNullOrBlank()) return@mapNotNull null
            val activity = project.ui.agentActivity
            ProjectRunStatus(
                path = project.workspace.root.canonicalPath,
                name = project.workspace.root.name.ifBlank { project.workspace.root.path },
                phase = if (running) activity?.phase ?: "Working" else result.orEmpty(),
                focus = if (running) activity?.focus.orEmpty() else "",
                running = running,
            )
        }

    private fun editProject(project: LiveProject, transform: (WorkspaceUiState) -> WorkspaceUiState) {
        if (current === project) {
            _state.update { global ->
                val next = transform(global)
                project.ui = projectSlice(next)
                next.copy(otherRuns = runStatuses(project))
            }
        } else {
            project.ui = projectSlice(transform(project.ui))
            _state.update { it.copy(otherRuns = runStatuses(current)) }
        }
    }

    fun toggleDirectory(path: String) {
        val ws = workspace ?: return
        _state.update { current ->
            if (path in current.expandedDirs) {
                current.copy(expandedDirs = current.expandedDirs - path)
            } else {
                current.copy(
                    expandedDirs = current.expandedDirs + path,
                    dirContents = current.dirContents + (path to ws.children(path)),
                )
            }
        }
    }

    fun openFile(path: String) {
        val ws = workspace ?: return
        val name = path.substringAfterLast('/')
        if (com.hvkeyn.ceditneuro.reader.BookText.prefersReader(name)) {
            openReader(path)
            return
        }
        if (name.endsWith(".zip", ignoreCase = true)) {
            viewModelScope.launch {
                val books = withContext(Dispatchers.IO) {
                    runCatching { com.hvkeyn.ceditneuro.reader.BookText.looksLikeBooks(ws.resolve(path)) }
                        .getOrDefault(false)
                }
                if (books) openReader(path) else openFileAsText(path)
            }
            return
        }
        openFileAsText(path)
    }

    private fun openFileAsText(path: String) {
        val ws = workspace ?: return
        if (_state.value.openFiles.any { it.path == path }) {
            _state.update { it.copy(activePath = path) }
            return
        }
        val binaryKind = com.hvkeyn.ceditneuro.ui.editor.previewKind(path)
        if (binaryKind == "image" || binaryKind == "video") {
            _state.update { it.copy(openFiles = it.openFiles + OpenFile(path, ""), activePath = path) }
            return
        }
        val content = runCatching { ws.read(path) }.getOrElse { error ->
            showMessage("Cannot read $path: ${error.message}")
            return
        }
        current?.buffers?.set(path, content)
        _state.update {
            it.copy(openFiles = it.openFiles + OpenFile(path, content), activePath = path)
        }
    }

    /** Renders the open composition to an MP4 beside it, then opens that video. */
    fun renderComposition(path: String) {
        val project = current ?: return
        val ws = workspace ?: return
        val html = runCatching { ws.resolve(path) }.getOrNull() ?: return
        val outPath = path.substringBeforeLast('.') + ".mp4"
        val out = runCatching { ws.resolve(outPath) }.getOrNull() ?: return
        viewModelScope.launch {
            val outcome = com.hvkeyn.ceditneuro.video.VideoRenderHub.render(html, out, 30, 1280)
            if (!outcome.ok) {
                showMessage(outcome.text)
                return@launch
            }
            refreshProjectTree(project, outPath)
            if (current === project) {
                _state.update { state ->
                    state.copy(openFiles = state.openFiles.filterNot { it.path == outPath })
                }
                openFile(outPath)
            }
            showMessage("Saved $outPath")
        }
    }

    /** Opens the reel editor for this video, creating the saved edit if it is new. */
    fun openReel(videoPath: String) {
        val ws = workspace ?: return
        val reelPath = videoPath.substringBeforeLast('.') + ".reel"
        val existing = runCatching { ws.resolve(reelPath) }.getOrNull()
        if (existing == null || !existing.isFile) {
            val name = videoPath.substringAfterLast('/')
            val text = com.hvkeyn.ceditneuro.video.CutList.write(
                com.hvkeyn.ceditneuro.video.CutList.Project(name, 1080, 1920, emptyList()),
            )
            runCatching { ws.write(reelPath, text) }.getOrElse {
                showMessage(it.message ?: "Could not start the edit.")
                return
            }
            current?.let { refreshProjectTree(it, reelPath) }
        }
        openFile(reelPath)
    }

    /** Writes the open reel and keeps that file as the edit. */
    fun saveReel(path: String, text: String) {
        val ws = workspace ?: return
        runCatching { ws.write(path, text) }.getOrElse {
            showMessage(it.message ?: "Could not save the edit.")
            return
        }
        current?.buffers?.set(path, text)
        _state.update { state ->
            state.copy(
                openFiles = state.openFiles.map { if (it.path == path) it.copy(onDisk = text) else it },
                dirtyPaths = state.dirtyPaths - path,
                reloadCounter = state.reloadCounter + 1,
            )
        }
        showMessage("Saved $path")
    }

    /** Renders the saved reel. The edit file stays, and the MP4 opens beside it. */
    fun renderReel(path: String) {
        val ws = workspace ?: return
        val text = contentFor(path).ifBlank {
            runCatching { ws.read(path) }.getOrDefault("")
        }
        val project = com.hvkeyn.ceditneuro.video.CutList.load(text)
        if (project == null || project.clips.isEmpty()) {
            showMessage("Add a video on the timeline, then render.")
            return
        }
        val sheet = com.hvkeyn.ceditneuro.video.CutList.page(project)
        if (sheet == null) {
            showMessage("The cut stays under 300 seconds.")
            return
        }
        val htmlPath = path.substringBeforeLast('.') + ".cut.html"
        runCatching { ws.write(htmlPath, sheet.html) }.getOrElse {
            showMessage(it.message ?: "Could not write the cut.")
            return
        }
        renderComposition(htmlPath)
    }

    /** Writes an edit list and a caption file beside the reel. */
    fun exportReel(path: String) {
        val ws = workspace ?: return
        val text = contentFor(path).ifBlank { runCatching { ws.read(path) }.getOrDefault("") }
        val project = com.hvkeyn.ceditneuro.video.CutList.load(text)
            ?: return showMessage("This edit cannot be exported.")
        val stem = path.substringBeforeLast('.')
        runCatching {
            ws.write("$stem.edl", com.hvkeyn.ceditneuro.video.CutList.edl(project))
            ws.write("$stem.srt", com.hvkeyn.ceditneuro.video.CutList.srt(project))
        }.getOrElse {
            showMessage(it.message ?: "Could not export.")
            return
        }
        current?.let { refreshProjectTree(it, "$stem.edl") }
        showMessage("Exported the edit list and the captions.")
    }

    /** Reads an edit list, another reel, or captions into this edit. */
    fun importEdit(reelPath: String, from: String) {
        val ws = workspace ?: return
        val text = contentFor(reelPath).ifBlank { runCatching { ws.read(reelPath) }.getOrDefault("") }
        val project = com.hvkeyn.ceditneuro.video.CutList.load(text)
            ?: return showMessage("This edit cannot take a file.")
        val incoming = runCatching { ws.read(from) }.getOrElse {
            showMessage(it.message ?: "Could not read that file.")
            return
        }
        val clips = com.hvkeyn.ceditneuro.video.CutList.takeIn(incoming, project.clips)
            ?: return showMessage("That file is not an edit list or captions.")
        saveReel(reelPath, com.hvkeyn.ceditneuro.video.CutList.write(project.copy(pieces = emptyList(), clips = clips)))
    }

    /** Cuts the open video into a composition and renders that MP4. */
    fun exportCut(path: String, pieces: List<com.hvkeyn.ceditneuro.video.CutList.Piece>, width: Int, height: Int) {
        val ws = workspace ?: return
        val name = path.substringAfterLast('/')
        val sheet = com.hvkeyn.ceditneuro.video.CutList.page(name, width, height, pieces)
        if (sheet == null) {
            showMessage("Add at least one piece. The cut stays under 300 seconds.")
            return
        }
        val htmlPath = path.substringBeforeLast('.') + ".cut.html"
        runCatching { ws.write(htmlPath, sheet.html) }.getOrElse {
            showMessage(it.message ?: "Could not write the cut.")
            return
        }
        renderComposition(htmlPath)
    }

    fun openReader(path: String) {
        if (workspace == null) {
            showMessage("Open a project folder first.")
            return
        }
        if (path.isBlank()) {
            showMessage("Open a txt, Markdown, HTML, FB2, or EPUB file, then tap Read.")
            return
        }
        _state.update { it.copy(activePath = path) }
        readerStack.clear()
        viewModelScope.launch {
            val opened = withContext(Dispatchers.IO) { runCatching { loadReader(path, keepPlace = false) } }
            opened.onFailure { showMessage(it.message ?: "Cannot open this book.") }
        }
    }

    fun closeReader() {
        readerStack.clear()
        readerMentions = emptyList()
        _state.update { it.copy(reader = null, readerInFront = true) }
    }

    /** Brings an already open book back over chat or shell without reading the file again. */
    fun showReader() {
        if (_state.value.reader == null) return
        _state.update { it.copy(readerInFront = true) }
    }

    fun readerBack() {
        val previous = readerStack.removeLastOrNull() ?: return
        viewModelScope.launch {
            val opened = withContext(Dispatchers.IO) {
                runCatching { loadReader(previous.first, keepPlace = false, forcedAnchor = previous.second) }
            }
            opened.onFailure { showMessage(it.message ?: "Cannot open this note.") }
        }
    }

    fun readerFollow(target: String, heading: String) {
        val ws = workspace ?: return
        val reader = _state.value.reader ?: return
        val from = java.io.File(reader.path)
        if (target.isBlank() || target.equals(from.name, ignoreCase = true) ||
            target.equals(from.nameWithoutExtension, ignoreCase = true)
        ) {
            jumpHeading(reader, heading)
            return
        }
        viewModelScope.launch {
            val hit = withContext(Dispatchers.IO) {
                com.hvkeyn.ceditneuro.reader.NoteVault.resolve(ws.root, from, target)
            }
            when (hit) {
                is com.hvkeyn.ceditneuro.reader.NoteVault.Hit.Missing -> {
                    val current = _state.value.reader
                    if (current != null && com.hvkeyn.ceditneuro.reader.NoteVault.anchorForHeading(sourceText, target) >= 0) {
                        jumpHeading(current, target)
                    } else {
                        val leaf = target.substringAfterLast('/').trim().trimEnd('.', ',', ';', ':', '!', '?')
                        showMessage("No note named \"$leaf\".")
                    }
                }
                is com.hvkeyn.ceditneuro.reader.NoteVault.Hit.Many ->
                    showMessage("Several notes are named ${target.substringAfterLast('/')}: ${hit.names.joinToString()}.")
                is com.hvkeyn.ceditneuro.reader.NoteVault.Hit.One -> {
                    if (hit.file.canonicalPath == from.canonicalPath) {
                        jumpHeading(reader, heading)
                    } else {
                        readerStack.addLast(reader.path to reader.anchor.coerceAtLeast(0))
                        val opened = withContext(Dispatchers.IO) {
                            runCatching { loadReader(hit.file.absolutePath, keepPlace = false, heading = heading) }
                        }
                        opened.onFailure {
                            readerStack.removeLastOrNull()
                            showMessage(it.message ?: "Cannot open this note.")
                        }
                    }
                }
            }
        }
    }

    private fun jumpHeading(reader: ReaderView, heading: String) {
        if (heading.isBlank()) return
        val at = com.hvkeyn.ceditneuro.reader.NoteVault.anchorForHeading(sourceText, heading)
        if (at < 0) {
            showMessage("No heading \"$heading\" in this note.")
            return
        }
        readerLand = true
        readerLandAnchor = at
        readerNav++
        publishReader(reader.path, reader.page, reader.theme, reader.fontSp, reader.title, reader.fontName, reader.spacing)
    }

    fun readerPageText(): String = sourceText

    fun readerImages(): Map<String, ByteArray> = readerImages

    fun readerTurn(delta: Int) {
        val reader = _state.value.reader ?: return
        readerGoTo((reader.page + delta).coerceIn(0, (reader.pageCount - 1).coerceAtLeast(0)))
    }

    fun readerGoTo(page: Int) {
        val reader = _state.value.reader ?: return
        val next = page.coerceIn(0, (openPages.size - 1).coerceAtLeast(0))
        publishReader(reader.path, next, reader.theme, reader.fontSp)
    }

    fun readerFont(delta: Int) {
        val reader = _state.value.reader ?: return
        val size = (reader.fontSp + delta).coerceIn(15, 28)
        if (size == reader.fontSp) return
        readerStyle(size, reader.fontName, reader.spacing, reader.theme)
    }

    fun readerStyle(fontSp: Int, fontName: String, spacing: Float, theme: String) {
        val reader = _state.value.reader ?: return
        readerLand = false
        val record = readerStore.read(reader.path)
        readerStore.write(
            record.copy(
                fontSp = fontSp.coerceIn(15, 28),
                fontName = fontName,
                spacing = spacing,
                theme = theme,
            ),
        )
        publishReader(reader.path, reader.page, theme, fontSp, reader.title, fontName, spacing)
    }

    fun readerProgress(page: Int, pageCount: Int, chapter: String, anchor: Int) {
        val reader = _state.value.reader ?: return
        if (page == reader.page && pageCount == reader.pageCount && chapter == reader.chapter && anchor == reader.anchor) return
        val record = readerStore.read(reader.path)
        val count = pageCount.coerceAtLeast(1)
        val fraction = page.toFloat() / count
        readerStore.write(record.copy(page = page, fraction = fraction, anchor = anchor.coerceAtLeast(0)))
        _state.update {
            it.copy(
                reader = reader.copy(
                    page = page,
                    pageCount = count,
                    chapter = chapter,
                    percent = ((page + 1) * 100 / count),
                    bookmarked = page in record.bookmarks,
                    anchor = anchor.coerceAtLeast(0),
                    fraction = fraction,
                ),
            )
        }
    }

    fun readerCycleTheme() {
        val reader = _state.value.reader ?: return
        val theme = when (reader.theme) {
            "day" -> "sepia"
            "sepia" -> "night"
            else -> "day"
        }
        publishReader(reader.path, reader.page, theme, reader.fontSp)
    }

    fun readerToggleBookmark() {
        val reader = _state.value.reader ?: return
        val record = readerStore.read(reader.path)
        val marks = if (reader.page in record.bookmarks) record.bookmarks - reader.page else record.bookmarks + reader.page
        readerStore.write(record.copy(bookmarks = marks.sorted()))
        publishReader(reader.path, reader.page, reader.theme, reader.fontSp)
    }

    fun readerAddNote(text: String) {
        val reader = _state.value.reader ?: return
        if (text.isBlank()) return
        val record = readerStore.read(reader.path)
        val note = com.hvkeyn.ceditneuro.data.ReaderNote(reader.page, text.trim(), System.currentTimeMillis())
        readerStore.write(record.copy(notes = record.notes + note))
        publishReader(reader.path, reader.page, reader.theme, reader.fontSp)
    }

    fun readerDeleteNote(note: com.hvkeyn.ceditneuro.data.ReaderNote) {
        val reader = _state.value.reader ?: return
        val record = readerStore.read(reader.path)
        readerStore.write(record.copy(notes = record.notes.filterNot { it == note }))
        publishReader(reader.path, reader.page, reader.theme, reader.fontSp)
    }

    fun readerAddInk(page: Int, color: Long, width: Float, points: List<com.hvkeyn.ceditneuro.data.InkPoint>) {
        val reader = _state.value.reader ?: return
        if (points.size < 2) return
        val stroke = com.hvkeyn.ceditneuro.data.PageInk(
            id = java.util.UUID.randomUUID().toString(),
            page = page,
            color = color,
            width = width,
            points = points,
        )
        patchMarkup(reader) { it.copy(ink = it.ink + stroke) }
    }

    fun readerAddLabel(page: Int, text: String, x: Float, y: Float, color: Long) {
        val reader = _state.value.reader ?: return
        if (text.isBlank()) return
        val record = readerStore.read(reader.path)
        val label = com.hvkeyn.ceditneuro.data.PageLabel(
            id = java.util.UUID.randomUUID().toString(),
            page = page,
            text = text.trim(),
            x = x.coerceIn(0.05f, 0.9f),
            y = y.coerceIn(0.05f, 0.9f),
            color = color,
        )
        patchMarkup(reader) { it.copy(labels = it.labels + label) }
    }

    fun readerMoveLabel(id: String, x: Float, y: Float, scale: Float, rotation: Float) {
        val reader = _state.value.reader ?: return
        patchMarkup(reader) { record ->
            record.copy(
                labels = record.labels.map { label ->
                    if (label.id != id) label else label.copy(
                        x = x.coerceIn(0f, 1f),
                        y = y.coerceIn(0f, 1f),
                        scale = scale.coerceIn(0.4f, 4f),
                        rotation = rotation,
                    )
                },
            )
        }
    }

    fun readerClearPage(page: Int) {
        val reader = _state.value.reader ?: return
        patchMarkup(reader) { record ->
            record.copy(
                ink = record.ink.filterNot { it.page == page },
                labels = record.labels.filterNot { it.page == page },
            )
        }
    }

    fun readerRestyle(id: String, color: Long? = null, width: Float? = null, scale: Float? = null, rotation: Float? = null) {
        val reader = _state.value.reader ?: return
        patchMarkup(reader) { record ->
            record.copy(
                ink = record.ink.map { stroke ->
                    if (stroke.id != id) stroke else stroke.copy(
                        color = color ?: stroke.color,
                        width = width ?: stroke.width,
                    )
                },
                labels = record.labels.map { label ->
                    if (label.id != id) label else label.copy(
                        color = color ?: label.color,
                        scale = scale ?: label.scale,
                        rotation = rotation ?: label.rotation,
                    )
                },
            )
        }
    }

    fun readerDeleteMarkup(id: String) {
        val reader = _state.value.reader ?: return
        patchMarkup(reader) { record ->
            record.copy(
                ink = record.ink.filterNot { it.id == id },
                labels = record.labels.filterNot { it.id == id },
            )
        }
    }

    private fun patchMarkup(
        reader: ReaderView,
        transform: (com.hvkeyn.ceditneuro.data.ReaderRecord) -> com.hvkeyn.ceditneuro.data.ReaderRecord,
    ) {
        val base = pendingMarkup?.takeIf { it.path == reader.path } ?: readerStore.read(reader.path)
        val next = transform(base)
        pendingMarkup = next
        _state.update { state ->
            val open = state.reader ?: return@update state
            if (open.path != reader.path) state else state.copy(reader = open.copy(ink = next.ink, labels = next.labels))
        }
        markupJob?.cancel()
        markupJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            val save = pendingMarkup ?: return@launch
            pendingMarkup = null
            readerStore.write(save)
        }
    }

    fun readerExplain(page: Int, passage: String) {
        readerAsk(page, passage, "Explain this page.")
    }

    fun readerAsk(page: Int, passage: String, question: String) {
        val reader = _state.value.reader ?: return
        val asked = question.trim().ifBlank { return }
        val book = bookPlain().ifBlank { passage.trim() }.ifBlank { "(This book has no text.)" }
        val prior = bookChats[reader.path].orEmpty()
        val shown = prior + BookLine(true, asked) + BookLine(false, "…")
        bookChats[reader.path] = shown
        _state.update { state ->
            val open = state.reader ?: return@update state
            state.copy(reader = open.copy(bookChat = shown), chatVisible = false, readerInFront = true)
        }
        viewModelScope.launch {
            val reply = StringBuilder()
            val messages = buildList {
                add(
                    com.hvkeyn.ceditneuro.agent.ChatMessage.system(
                        "Answer only from this one book, in Russian. Russian is the default language for every book answer. " +
                            "Use the book text below and the question. The reader is on the page named in the question. " +
                            "Browse files, list a folder, and do use tools.",
                    ),
                )
                prior.takeLast(8).forEach { line ->
                    add(
                        if (line.mine) com.hvkeyn.ceditneuro.agent.ChatMessage.user(line.text)
                        else com.hvkeyn.ceditneuro.agent.ChatMessage.assistant(line.text)
                    )
                }
                add(
                    com.hvkeyn.ceditneuro.agent.ChatMessage.user(
                        "Open page ${page + 1}.\n\nBook:\n$book\n\nQuestion: $asked",
                    ),
                )
            }
            runCatching {
                backend
                    .complete(messages, emptyList())
                    .collect { chunk ->
                        if (chunk is com.hvkeyn.ceditneuro.agent.BackendChunk.Text) {
                            reply.append(chunk.value)
                            replaceBookReply(reader.path, reply.toString())
                        }
                    }
            }.onFailure { error ->
                replaceBookReply(reader.path, error.message ?: "The book chat stopped.")
            }
            if (reply.isEmpty()) replaceBookReply(reader.path, "No answer.")
        }
    }

    private fun bookPlain(): String {
        val plain = com.hvkeyn.ceditneuro.reader.BookText.spoken(sourceText)
        val cap = 48_000
        return if (plain.length <= cap) plain else plain.take(cap) + "\n\n[The rest of the file was cut to fit.]"
    }

    private fun replaceBookReply(path: String, text: String) {
        val lines = bookChats[path].orEmpty()
        if (lines.isEmpty()) return
        val next = lines.dropLast(1) + BookLine(false, text)
        bookChats[path] = next
        _state.update { state ->
            val open = state.reader ?: return@update state
            if (open.path != path) state else state.copy(reader = open.copy(bookChat = next))
        }
    }

    private fun loadReader(path: String, keepPlace: Boolean, heading: String = "", forcedAnchor: Int? = null) {
        val ws = workspace ?: return
        val file = ws.resolve(path)
        val name = file.name
        if (!com.hvkeyn.ceditneuro.reader.BookText.supports(name)) {
            error("Read supports txt, Markdown, HTML, FB2, EPUB, and a zip of those files.")
        }
        val book = com.hvkeyn.ceditneuro.reader.BookText.parse(name, file.readBytes(), file.parentFile)
        val saved = readerStore.read(file.absolutePath)
        val font = saved.fontSp.coerceIn(15, 28)
        sourceText = book.chapters.joinToString("\n") { "\u0000${it.title}\n${it.text}" }
        readerImages = book.images
        openPages = com.hvkeyn.ceditneuro.reader.BookText.pages(book, charsFor(font))
        openBookKey = file.absolutePath
        val ext = name.substringAfterLast('.', "").lowercase()
        readerMentions = if (ext == "md" || ext == "markdown" || ext == "txt" || ext == "note" || ext == "notes") {
            com.hvkeyn.ceditneuro.reader.NoteVault.mentions(ws.root, file).map { (title, note) ->
                ReaderMention(title, note)
            }
        } else {
            emptyList()
        }
        val headingAt = if (heading.isBlank()) -1 else com.hvkeyn.ceditneuro.reader.NoteVault.anchorForHeading(sourceText, heading)
        if (heading.isNotBlank() && headingAt < 0) showMessage("No heading \"$heading\" in this note.")
        readerLand = forcedAnchor != null || headingAt >= 0
        readerLandAnchor = if (readerLand) (forcedAnchor ?: headingAt) else -1
        val page = if (readerLand) {
            0
        } else if (keepPlace) {
            _state.value.reader?.page ?: saved.page
        } else {
            saved.page
        }.coerceAtLeast(0)
        readerNav++
        publishReader(file.absolutePath, page, saved.theme, font, book.title, saved.fontName, saved.spacing)
    }

    private fun reflow(path: String, font: Int, theme: String, fraction: Float) {
        val ws = workspace ?: return
        readerLand = false
        val file = ws.resolve(path)
        val book = com.hvkeyn.ceditneuro.reader.BookText.parse(file.name, file.readBytes(), file.parentFile)
        openPages = com.hvkeyn.ceditneuro.reader.BookText.pages(book, charsFor(font))
        openBookKey = file.absolutePath
        val page = (fraction * openPages.size).toInt().coerceIn(0, openPages.lastIndex.coerceAtLeast(0))
        publishReader(file.absolutePath, page, theme, font)
    }

    private fun publishReader(
        path: String,
        page: Int,
        theme: String,
        font: Int,
        title: String? = null,
        fontName: String? = null,
        spacing: Float? = null,
    ) {
        pendingMarkup?.let { pending ->
            if (pending.path == path) {
                readerStore.write(pending)
                pendingMarkup = null
            }
        }
        val record = readerStore.read(path)
        val shown = openPages.getOrNull(page)
        val count = openPages.size.coerceAtLeast(1)
        val toc = ArrayList<ReaderToc>()
        openPages.forEachIndexed { index, item ->
            if (toc.none { it.title == item.chapter }) toc.add(ReaderToc(item.chapter, index))
        }
        val view = ReaderView(
            path = path,
            title = title ?: _state.value.reader?.title ?: File(path).name,
            page = page,
            pageCount = count,
            chapter = shown?.chapter.orEmpty(),
            theme = theme,
            fontSp = font,
            fontName = fontName ?: record.fontName,
            spacing = spacing ?: record.spacing,
            bookmarked = page in record.bookmarks,
            percent = ((page + 1) * 100 / count),
            toc = toc,
            bookmarks = record.bookmarks.filter { it in openPages.indices },
            notes = record.notes,
            ink = record.ink,
            labels = record.labels,
            bookChat = bookChats[path].orEmpty(),
            anchor = record.anchor,
            fraction = record.fraction,
            canBack = readerStack.isNotEmpty(),
            mentions = readerMentions,
            nav = readerNav,
            land = readerLand,
            landAnchor = readerLandAnchor,
        )
        readerStore.write(
            record.copy(
                path = path,
                theme = theme,
                fontSp = font,
                fontName = fontName ?: record.fontName,
                spacing = spacing ?: record.spacing,
            ),
        )
        _state.update { it.copy(reader = view, readerInFront = true) }
    }

    private fun charsFor(fontSp: Int): Int = (1800 * 20 / fontSp).coerceIn(500, 3_200)

    fun closeFile(path: String) {
        current?.buffers?.remove(path)
        _state.update { current ->
            val remaining = current.openFiles.filterNot { it.path == path }
            val nextActive = if (current.activePath == path) {
                remaining.lastOrNull()?.path
            } else {
                current.activePath
            }
            current.copy(
                openFiles = remaining,
                activePath = nextActive,
                dirtyPaths = current.dirtyPaths - path,
            )
        }
    }

    fun setActiveFile(path: String) {
        _state.update { it.copy(activePath = path) }
    }

    /** Current editor text for [path], preferring unsaved buffer content. */
    fun contentFor(path: String): String =
        current?.buffers?.get(path)
            ?: _state.value.openFiles.firstOrNull { it.path == path }?.onDisk
            ?: ""

    /**
     * One-shot, tool-free editor suggestion. The caller owns the editor buffer and applies
     * the returned text only after the person chooses Apply or Insert.
     */
    fun requestEditorSuggestion(
        mode: String,
        code: String,
        selection: String,
        instruction: String,
        onResult: (Result<String>) -> Unit,
    ) {
        editorSuggestionJob?.cancel()
        val project = current
        editorSuggestionJob = viewModelScope.launch {
            val system = """
                You are an inline code editor inside a phone IDE.
                Return ONLY the requested code or prose. Do not use Markdown fences. Do not explain unless the mode is explain.
                Preserve the existing indentation and language. Never invent APIs, files, or credentials.
                If the request is ambiguous, return a short TODO comment instead of a risky rewrite.
            """.trimIndent()
            val user = buildString {
                appendLine("Mode: $mode")
                appendLine("File: ${_state.value.activePath.orEmpty()}")
                if (instruction.isNotBlank()) appendLine("Instruction: $instruction")
                if (selection.isNotBlank()) {
                    appendLine("Selected text:")
                    appendLine("<<<SELECTION")
                    appendLine(selection.take(8_000))
                    appendLine("SELECTION>>>")
                }
                appendLine("Current file context:")
                appendLine("<<<CODE")
                appendLine(code.take(16_000))
                appendLine("CODE>>>")
                appendLine(
                    when (mode) {
                        "explain" -> "Explain the selected code briefly and concretely."
                        "rewrite" -> "Rewrite only the selected text. Return the replacement text only."
                        "snippet" -> "Generate a small, complete snippet that fits the instruction. Return code only."
                        else -> "Continue the code at the cursor. Return only the continuation, with no repeated prefix."
                    },
                )
            }.trimEnd()
            try {
                var output = StringBuilder()
                var usage: TokenUsage? = null
                backend.complete(
                    listOf(ChatMessage.system(system), ChatMessage.user(user)),
                    emptyList(),
                ).collect { chunk ->
                    when (chunk) {
                        is BackendChunk.Text -> output.append(chunk.value)
                        is BackendChunk.Finished -> usage = chunk.usage
                        else -> Unit
                    }
                }
                usage?.takeIf { !it.isEmpty }?.let { counted ->
                    project?.let { recordUsage(it, counted, "editor") }
                }
                val text = output.toString().trim()
                withContext(Dispatchers.Main) {
                    if (text.isBlank()) onResult(Result.failure(IllegalStateException("The model returned no text.")))
                    else onResult(Result.success(text))
                }
            } catch (error: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(Result.failure(error))
                }
            }
        }
    }

    fun cancelEditorSuggestion() {
        editorSuggestionJob?.cancel()
        editorSuggestionJob = null
    }

    fun onEditorTextChanged(path: String, text: String) {
        val buffers = current?.buffers ?: return
        if (buffers[path] == text) return
        buffers[path] = text
        if (path !in _state.value.dirtyPaths) {
            _state.update { it.copy(dirtyPaths = it.dirtyPaths + path) }
        }
        if (settingsStore.current.autoSave) {
            autoSaveJobs.remove(path)?.cancel()
            autoSaveJobs[path] = viewModelScope.launch {
                delay(1_100)
                if (current?.buffers?.get(path) == text && path in _state.value.dirtyPaths) {
                    saveFile(path)
                }
                autoSaveJobs.remove(path)
            }
        }
    }

    fun saveActiveFile() {
        _state.value.activePath?.let(::saveFile)
    }

    /** Saves every open file that has unsaved edits. Returns false if one of them failed. */
    fun saveDirtyFiles(): Boolean {
        val paths = _state.value.dirtyPaths.toList()
        if (paths.isEmpty()) return false
        return paths.all(::saveFile)
    }

    private fun saveFile(path: String): Boolean {
        val ws = workspace ?: return false
        val text = current?.buffers?.get(path) ?: return false
        return runCatching { ws.write(path, text) }
            .onSuccess {
                _state.update { current ->
                    current.copy(
                        dirtyPaths = current.dirtyPaths - path,
                        openFiles = current.openFiles.map {
                            if (it.path == path) it.copy(onDisk = text) else it
                        },
                    )
                }
            }
            .onFailure { showMessage("Save failed: ${it.message}") }
            .isSuccess
    }

    fun toggleChat() {
        _state.update {
            when {
                it.chatVisible && it.reader != null && it.readerInFront ->
                    it.copy(readerInFront = false, shellVisible = false)
                it.chatVisible ->
                    it.copy(chatVisible = false, shellVisible = false, readerInFront = it.reader != null)
                else ->
                    it.copy(chatVisible = true, shellVisible = false, readerInFront = false)
            }
        }
    }

    fun toggleShell() {
        _state.update {
            when {
                it.shellVisible && it.reader != null && it.readerInFront ->
                    it.copy(readerInFront = false, chatVisible = false)
                it.shellVisible ->
                    it.copy(shellVisible = false, chatVisible = false, readerInFront = it.reader != null)
                else ->
                    it.copy(shellVisible = true, chatVisible = false, readerInFront = false)
            }
        }
    }

    fun toggleWeb() {
        val current = _state.value
        if (current.webVisible) {
            if (browseWaiter?.isCompleted == false) {
                finishBrowse("The browser panel was hidden before the page finished.")
            }
            _state.update { it.copy(webVisible = false) }
            return
        }
        val url = current.webUrl.ifBlank { activeRemote()?.webUrl.orEmpty() }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _state.update { it.copy(webVisible = true, webUrl = "", shellVisible = false) }
            return
        }
        val reload = current.webUrl != url
        _state.update {
            it.copy(
                webVisible = true,
                webUrl = url,
                webGeneration = if (reload) it.webGeneration + 1 else it.webGeneration,
            )
        }
    }

    fun onBrowseLoaded(title: String, text: String) {
        browseReportJob?.cancel()
        browseReportJob = viewModelScope.launch {
            delay(400)
            val waiter = browseWaiter ?: return@launch
            if (waiter.isCompleted) return@launch
            val url = _state.value.webUrl
            val body = text.trim().take(6000)
            waiter.complete(
                buildString {
                    append("URL: ").append(url)
                    if (title.isNotBlank()) append("\nTitle: ").append(title)
                    append("\n\n")
                    append(if (body.isBlank()) "The page loaded with no visible text." else body)
                },
            )
        }
    }

    suspend fun browsePage(url: String, timeoutSec: Int = 25, mask: Boolean = true): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return "Only http and https pages can be opened in the browser."
        }
        val generation = ++browseGeneration
        finishBrowse("Superseded by a newer page.")
        val waiter = CompletableDeferred<String>()
        browseWaiter = waiter
        _state.update {
            it.copy(
                webVisible = true,
                agentBrowsing = true,
                webUrl = trimmed,
                webGeneration = it.webGeneration + 1,
                webMask = mask,
                shellVisible = false,
            )
        }
        val waitMs = timeoutSec.coerceIn(5, 90) * 1000L
        return try {
            withTimeout(waitMs) { waiter.await() }
        } catch (error: TimeoutCancellationException) {
            "The browser did not finish loading $trimmed within ${waitMs / 1000} seconds."
        } finally {
            if (browseGeneration == generation) {
                _state.update { it.copy(agentBrowsing = false) }
            }
        }
    }

    private fun finishBrowse(message: String) {
        browseReportJob?.cancel()
        browseWaiter?.let { waiter ->
            if (!waiter.isCompleted) waiter.complete(message)
        }
    }

    fun testRemote(server: RemoteServer) {
        viewModelScope.launch {
            val message = runCatching { remoteClient.probe(server) }
                .fold({ it }, { error -> error.message ?: "Connection failed." })
            showMessage(message)
        }
    }

    fun runShellCommand(command: String) {
        val project = current ?: run {
            showMessage("Open a project folder first.")
            return
        }
        val trimmed = command.trim()
        if (trimmed.isEmpty() || project.ui.shellRunning) return
        val elevated = project.ui.shellElevated
        val id = nextId(project)
        shellStopped = false
        editProject(project) {
            it.copy(
                shellVisible = true,
                shellRunning = true,
                shellLines = it.shellLines + ShellLine(id, trimmed, "", running = true, elevated = elevated),
            )
        }
        schedulePersist(project)
        val showLive: (String) -> Unit = { partial ->
            viewModelScope.launch(Dispatchers.Main) {
                editProject(project) { shown ->
                shown.copy(
                    shellLines = shown.shellLines.map { line ->
                        if (line.id == id && line.running) line.copy(output = partial) else line
                    },
                )
                }
            }
        }
        viewModelScope.launch {
            val rendered = runCatching {
                when {
                    elevated -> {
                        val blocked = prepareShizuku()
                        if (blocked != null) {
                            "exit=1\nRoot and Shizuku are not available. Turn off Root in the shell bar."
                        } else {
                            shizukuShell.exec(trimmed, project.workspace.root.path, 120)
                        }
                    }
                    ProgramRun.needsConsent(trimmed) && !ensureExecAllowed(
                        "The command runs a program outside the system shell.",
                    ) -> "exit=1\nRunning installed programs is not allowed. Turn it on in Settings to run compilers."
                    else -> withContext(Dispatchers.IO) {
                        deviceShell.run(
                            trimmed,
                            project.workspace.root,
                            timeoutSeconds = 900,
                            onProcess = { shellProcess = it },
                            onOutput = showLive,
                        ).render()
                    }
                }
            }.getOrElse { error -> "exit=1\n${error.message}" }
            shellProcess = null
            val final = if (shellStopped) "$rendered\nStopped." else rendered
            editProject(project) { shown ->
                shown.copy(
                    shellRunning = false,
                    shellLines = shown.shellLines.map { line ->
                        if (line.id == id) line.copy(output = final, running = false) else line
                    },
                )
            }
            refreshProjectTree(project)
            persistNow(project)
        }
    }

    @Volatile
    private var shellProcess: Process? = null

    @Volatile
    private var shellStopped = false

    fun stopShellCommand() {
        val process = shellProcess ?: return
        shellStopped = true
        runCatching { process.destroyForcibly() }
    }

    /** Saves the open script and runs it in the shell panel, where output streams and Stop works. */
    fun runActiveFile() {
        val path = _state.value.activePath ?: return
        val ws = workspace ?: return
        if (current?.ui?.shellRunning == true) {
            showMessage("A command is still running. Stop it first.")
            return
        }
        if (path in _state.value.dirtyPaths && !saveFile(path)) return
        val command = runCommandFor(path, File(ws.root, path).absolutePath) ?: run {
            showMessage("Only .py and .sh files run from here.")
            return
        }
        _state.update { it.copy(shellVisible = true, chatVisible = false, readerInFront = false) }
        val python = path.endsWith(".py", ignoreCase = true)
        if (python && !File(deviceShell.toolchain, "runtime-python").isFile) {
            viewModelScope.launch {
                showMessage("Installing Python for this app. The script starts when it is ready.")
                val installer = InstallRuntimeTool(
                    toolchain = deviceShell.toolchain,
                    net = agentNet,
                    networkAllowed = { settingsStore.current.networkEnabled },
                    ensureExec = this@WorkspaceViewModel::ensureExecAllowed,
                )
                val result = installer.execute(
                    kotlinx.serialization.json.buildJsonObject {
                        put("name", kotlinx.serialization.json.JsonPrimitive("python"))
                    },
                )
                if (result.isError) showMessage(result.content) else runShellCommand(command)
            }
            return
        }
        runShellCommand(command)
    }

    fun clearShell() {
        val project = current ?: return
        if (project.ui.shellRunning) return
        editProject(project) { it.copy(shellLines = emptyList()) }
        persistNow(project)
    }

    fun toggleShellElevated() {
        val project = current ?: return
        editProject(project) { it.copy(shellElevated = !it.shellElevated) }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    fun updateSettings(transform: (AgentSettings) -> AgentSettings) {
        val before = settingsStore.current.execAllowed
        settingsStore.update(transform)
        val after = settingsStore.current.execAllowed
        if (before != after && after != null) {
            _state.update { it.copy(execPrompt = null) }
            execWaiter?.complete(after)
        }
    }
    /** Turns the helper team on or off; the matching skill follows the switch. */
    fun toggleTeam() {
        val enabled = !settingsStore.current.teamEnabled
        updateSettings { it.copy(teamEnabled = enabled) }
        current?.let { project -> switchSkill(project, "agent-team", "app", enable = enabled) }
    }


    fun answerHostPrompt(allow: Boolean) {
        val prompt = _state.value.hostPrompt
        if (allow && prompt != null) {
            settingsStore.update { settings ->
                settings.copy(
                    remotes = settings.remotes.map { server ->
                        if (server.id == prompt.serverId) server.copy(trustedFingerprint = prompt.fingerprint) else server
                    },
                )
            }
        }
        _state.update { it.copy(hostPrompt = null) }
        hostWaiter?.complete(allow)
    }

    suspend fun ensureHostTrusted(serverId: String, host: String, fingerprint: String): Boolean {
        val known = settingsStore.current.remotes.find { it.id == serverId }
        if (known?.trustedFingerprint == fingerprint && fingerprint.isNotBlank()) return true
        return hostMutex.withLock {
            val again = settingsStore.current.remotes.find { it.id == serverId }
            if (again?.trustedFingerprint == fingerprint && fingerprint.isNotBlank()) return@withLock true
            val waiter = CompletableDeferred<Boolean>()
            hostWaiter = waiter
            _state.update { it.copy(hostPrompt = HostTrustPrompt(serverId, host, fingerprint)) }
            try {
                waiter.await()
            } finally {
                if (hostWaiter === waiter) {
                    hostWaiter = null
                    _state.update { it.copy(hostPrompt = null) }
                }
            }
        }
    }

    fun createShare() {
        val project = current ?: run {
            showMessage("Open a project folder first.")
            return
        }
        if (_state.value.shareOffer != null) {
            _state.update { it.copy(linkVisible = true) }
            return
        }
        seenPeers.clear()
        val code = (100000..999999).random().toString()
        _state.update {
            it.copy(
                shareOffer = code,
                linkVisible = true,
                linkNote = "This code stays yours. The other phone enters it and presses Join.",
                linkPeer = "",
                linkSent = 0,
                linkGot = 0,
                linkDirect = false,
            )
        }
        openBeacon(code, lead = true)
    }

    fun joinShare(code: String) {
        val trimmed = code.filter { it.isDigit() }
        val mine = _state.value.shareOffer
        if (trimmed.length != 6) {
            _state.update { it.copy(linkNote = "Enter the 6-digit code from the other phone.") }
            return
        }
        if (trimmed == mine) {
            _state.update { it.copy(linkNote = "That is your code. Send it to the other phone. They press Join.") }
            return
        }
        seenPeers.clear()
        _state.update {
            it.copy(
                linkVisible = true,
                linkNote = "Joining $trimmed…",
                linkPeer = "",
                linkActive = 0,
                linkClients = 0,
                linkDirect = false,
            )
        }
        openBeacon(trimmed, lead = false)
        viewModelScope.launch {
            kotlinx.coroutines.delay(12_000)
            if (_state.value.linkNote == "Joining $trimmed…") {
                val mine = _state.value.shareOffer
                if (!mine.isNullOrBlank()) openBeacon(mine, lead = true)
                _state.update {
                    it.copy(
                        linkNote = "No answer on $trimmed. Back on your code. The other phone enters it and presses Join.",
                        linkActive = 0,
                        linkClients = 0,
                        linkPeer = "",
                    )
                }
            }
        }
    }

    fun disconnectLink() {
        val wasOn = beaconRole.isNotEmpty() && _state.value.linkClients > 1
        com.hvkeyn.ceditneuro.net.LinkService.stop(appContext)
        beacon.leave()
        beaconRole = ""
        seenPeers.clear()
        if (wasOn) {
            current?.let { project ->
                appendChat(project, ChatRole.Tool, "Link closed. The lead and the other phones are told this phone left.", "link")
            }
        }
        _state.update {
            it.copy(
                linkNote = "Link is off. Tap Wait to use your code again, or enter another code and Join.",
                linkActive = 0,
                linkClients = 0,
                linkPeer = "",
                linkDirect = false,
                linkRole = "",
                linkSpeed = 0,
            )
        }
    }

    fun waitOnOwnCode() {
        val code = _state.value.shareOffer ?: return createShare()
        seenPeers.clear()
        _state.update {
            it.copy(
                linkNote = "This code stays yours. The other phone enters it and presses Join.",
                linkPeer = "",
                linkActive = 0,
                linkClients = 0,
            )
        }
        openBeacon(code, lead = true)
    }

    fun dismissShare() {
        _state.update { it.copy(linkVisible = false) }
    }

    fun showCopied() {
        showMessage("Code copied.")
    }

    private fun activeRemote(): RemoteServer? =
        settingsStore.current.remotes.find { it.id == settingsStore.current.activeRemoteId }

    fun adoptRemote(server: RemoteServer): RemoteServer {
        val settings = settingsStore.current
        val existing = settings.remotes.find {
            it.protocol == server.protocol &&
                it.host.equals(server.host, ignoreCase = true) &&
                it.port == server.port &&
                it.username == server.username
        }
        val saved = if (existing == null) {
            server
        } else {
            server.copy(
                id = existing.id,
                name = existing.name.ifBlank { server.name },
                trustedFingerprint = existing.trustedFingerprint,
            )
        }
        settingsStore.update {
            val remotes = if (existing == null) {
                it.remotes + saved
            } else {
                it.remotes.map { current -> if (current.id == saved.id) saved else current }
            }
            it.copy(remotes = remotes, activeRemoteId = saved.id)
        }
        return saved
    }

    fun answerExecPrompt(allow: Boolean) {
        settingsStore.update { it.copy(execAllowed = allow) }
        _state.update { it.copy(execPrompt = null) }
        execWaiter?.complete(allow)
    }

    /**
     * Shows the one-time allow dialog. A settings switch can answer it later without asking again.
     */
    suspend fun ensureExecAllowed(reason: String): Boolean {
        settingsStore.current.execAllowed?.let { return it }
        return execMutex.withLock {
            settingsStore.current.execAllowed?.let { return@withLock it }
            val waiter = CompletableDeferred<Boolean>()
            execWaiter = waiter
            _state.update { it.copy(execPrompt = reason) }
            try {
                waiter.await()
            } finally {
                if (execWaiter === waiter) {
                    execWaiter = null
                    _state.update { it.copy(execPrompt = null) }
                }
            }
        }
    }

    fun sendPrompt(prompt: String, attachments: List<android.net.Uri> = emptyList()) {
        val project = current ?: run {
            showMessage("Open a project folder first.")
            return
        }
        val prepared = com.hvkeyn.ceditneuro.agent.Attachments.prepare(
            appContext, project.workspace.root, prompt, attachments,
        )
        val model = settingsStore.current.model
        val images = if (model.seesImages()) prepared.imageDataUrls else emptyList()
        if (prepared.imageCount > 0 && !model.seesImages()) {
            showMessage("This model has images off. Turn on Images for it in Settings; the photo was not OCRed.")
        }
        startPrompt(project, prepared.prompt, images, fromPeer = false)
    }

    /**
     * A video link from a browser extension, a share sheet, or a `vidbee://download` link.
     * It becomes one agent turn; if no project is open or the agent is busy, it waits.
     */
    suspend fun requestDownload(url: String, quality: String = "best"): Boolean =
        withContext(Dispatchers.Main.immediate) {
            val clean = url.trim()
            if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                showMessage("That link is not an http(s) page.")
                return@withContext false
            }
            val chosen = normalizeQuality(quality)
            val project = current
            if (project == null) {
                pendingDownloads += clean to chosen
                showMessage("Open a project folder; the video link is waiting.")
                return@withContext true
            }
            if (project.agentJob?.isActive == true) {
                pendingDownloads += clean to chosen
                showMessage("The agent is busy; the video link is kept for the next run.")
                return@withContext true
            }
            if (!_state.value.online) {
                pendingDownloads += clean to chosen
                showMessage("No connection; the video link is kept.")
                return@withContext true
            }
            startExternalDownload(project, clean, chosen)
            true
        }

    private fun normalizeQuality(raw: String): String =
        raw.trim().lowercase().takeIf { it in VIDEO_QUALITIES } ?: "best"

    private suspend fun flushPendingDownload() {
        val project = current ?: return
        if (pendingDownloads.isEmpty()) return
        if (project.agentJob?.isActive == true) return
        if (!_state.value.online) return
        val (url, quality) = pendingDownloads.removeFirst()
        startExternalDownload(project, url, quality)
    }

    private fun startExternalDownload(project: LiveProject, url: String, quality: String) {
        val prompt = buildString {
            append("A browser extension sent this video link. Download it into the project with download_video.\n")
            append("First call load_tools group=video.\n")
            append("url: ").append(url).append('\n')
            append("quality: ").append(quality).append('\n')
            append("folder: downloads\n")
            append("Pass this url exactly to download_video; do not read the page first and do not replace the url ")
            append("with a media link you found. The tool resolves the page itself.\n")
            append("When the file is saved, report its project path, its size, and its format. ")
            append("If the page is DRM-protected, paid, or needs a login, say so and stop. Do not look for a bypass.")
        }
        sendPrompt(prompt)
        if (current === project) showMessage("Video link received. The agent is downloading it.")
    }

    private suspend fun installPythonRuntime() {
        val installer = InstallRuntimeTool(
            toolchain = deviceShell.toolchain,
            net = agentNet,
            networkAllowed = { settingsStore.current.networkEnabled },
            ensureExec = this@WorkspaceViewModel::ensureExecAllowed,
        )
        val result = installer.execute(buildJsonObject { put("name", "python") })
        if (result.isError) throw java.io.IOException(result.content)
    }

    /** The same download engine the agent tool calls, without waiting for a model turn. */
    suspend fun checkDownload(url: String, quality: String, destDir: File): String = withContext(Dispatchers.IO) {
        runCatching {
            destDir.mkdirs()
            val report = videoEngine.download(
                url = url,
                quality = normalizeQuality(quality),
                maxBytes = 4096L * 1024L * 1024L,
                destDir = destDir,
                allowYtDlpInstall = true,
                installPython = { installPythonRuntime() },
            )
            "ok ${report.file.absolutePath} ${report.bytes} ${report.engine} ${report.note}".trim()
        }.getOrElse { "error ${it.message ?: it.javaClass.simpleName}" }
    }

    private fun startExtensionBridge() {
        val started = runCatching {
            ExtensionBridge.start(
                info = { url -> bridgeVideoInfo(url) },
                download = { url, quality ->
                    runBlocking { withTimeoutOrNull(25_000) { requestDownload(url, quality) } ?: false }
                },
            )
        }.getOrDefault(false)
        if (!started) showMessage("The browser handoff port is busy; the rest of the app still works.")
    }

    /** The JSON the VidBee-shaped popup expects: title, duration, thumbnail, formats. */
    private suspend fun bridgeVideoInfo(url: String): JsonObject = withContext(Dispatchers.IO) {
        val result = videoEngine.inspect(url, allowYtDlpInstall = false)
        val formats = ArrayList<JsonObject>()
        result.ytInfo?.formats?.filter { it.muxed }?.forEach { format ->
            formats += buildJsonObject {
                put("format_id", format.id)
                put("ext", format.ext)
                format.height?.let { put("height", it) }
                format.width?.let { put("width", it) }
                put("vcodec", format.vcodec)
                put("acodec", format.acodec)
                format.filesize?.let { put("filesize", it) }
                put("resolution", if (format.height != null) "${format.width ?: 0}x${format.height}" else format.ext)
            }
        }
        result.info.links.take(10).forEachIndexed { index, link ->
            formats += buildJsonObject {
                put("format_id", "native-$index")
                put("ext", link.ext)
                link.height?.let { put("height", it) }
                put("resolution", link.height?.let { "${it}p" } ?: link.label)
                put("vcodec", "unknown")
                put("acodec", "unknown")
                link.bytes?.let { put("filesize", it) }
                put("format_note", link.kind.name.lowercase())
            }
        }
        buildJsonObject {
            put("title", result.info.title.ifBlank { url })
            put("thumbnail", result.info.thumbnail)
            result.info.durationSeconds?.let { put("duration", it) }
            put("webpage_url", url)
            put("engine", result.engine)
            if (result.info.note.isNotBlank()) put("note", result.info.note)
            put("formats", buildJsonArray { formats.forEach { add(it) } })
        }
    }

    /** Keeps the status shade honest during a long film download. */
    private fun noteVideoProgress(project: LiveProject, progress: MediaProgress) {
        val now = System.currentTimeMillis()
        if (now - project.lastNoticeAt < 900) return
        project.lastNoticeAt = now
        val detail = buildString {
            progress.percent?.let { append(it).append("% · ") }
            append(VideoSource.formatBytes(progress.receivedBytes))
            if (progress.speedBytesPerSecond > 0) {
                append(" · ").append(VideoSource.formatBytes(progress.speedBytesPerSecond)).append("/s")
            }
            if (progress.label.isNotBlank()) append(" · ").append(progress.label)
        }
        AgentNotifications.publish(
            appContext,
            agentStatus(
                project,
                "Downloading a video · $detail",
                "",
                "",
                project.ui.agentActivity?.startedAt ?: now,
            ),
        )
    }

    private fun startPrompt(
        project: LiveProject,
        prompt: String,
        images: List<String> = emptyList(),
        fromPeer: Boolean = false,
    ) {
        if (prompt.isBlank() || project.agentJob?.isActive == true) return
        if (!_state.value.online) {
            showMessage("No connection. The agent cannot work.")
            return
        }

        appendChat(project, ChatRole.User, prompt)
        val autoSkill = when {
            settingsStore.current.teamEnabled && wantsTeamSkill(prompt) -> "agent-team"
            wantsExplainerSkill(prompt) -> "visual-explainer"
            wantsReanimateSkill(prompt) -> "reanimate"
            wantsVisualSkill(prompt) -> "visualize"
            else -> null
        }
        if (autoSkill != null) {
            if (autoSkill == "reanimate") {
                switchSkill(project, "hyperframes", "app", enable = false)
            }
            val switched = switchSkill(project, autoSkill, "app", enable = true)
            if (switched.startsWith("Switched on")) {
                appendChat(project, ChatRole.Tool, switched, "skills")
            }
        }
        val skillsOn = (if (current === project) _state.value else project.ui).activeSkills
        if (skillsOn.isNotEmpty()) {
            appendChat(
                project,
                ChatRole.Tool,
                "Skills on for this run: " + skillsOn.joinToString { it.substringAfter(':') },
                "skills",
            )
        }
        val localChat = settingsStore.current.model.name == "mnn-pocket"
        val history = if (localChat) {
            // A 0.3B local model cannot carry a coding transcript; keep only the tail.
            project.conversation.takeLast(2)
        } else {
            project.conversation.toList()
        }
        project.runContext = null
        project.conversation += ChatMessage.user(prompt, images)
        val epoch = project.epoch.get()
        val openFile = _state.value.activePath?.substringAfterLast('/').orEmpty()
        val preparedChars = history.sumOf { it.content?.length ?: 0 } + prompt.length
        val goal = prompt.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(140).orEmpty()

        val loop = buildAgentLoop(project, goal)
        val finalText = StringBuilder()
        project.liveAnswer.clear()
        project.runOutcome = null
        project.thoughtTail = ""
        editProject(project) {
            it.copy(
                agentRunning = true,
                team = null,
                chatVisible = true,
                shellVisible = false,
                readerInFront = false,
                message = null,
                agentActivity = AgentActivity(
                    phase = "Preparing the request",
                    context = formatActivityContext(project, history.size + 1, preparedChars),
                    focus = if (openFile.isBlank()) "" else "open $openFile",
                    startedAt = System.currentTimeMillis(),
                    goal = goal,
                ),
            )
        }
        publishStatus(project, force = true)
        if (!fromPeer && _state.value.linkActive > 1) shareGoal(project, prompt)

        project.agentJob = agentScope.launch {
            runCatching {
                loop.run(
                    history,
                    prompt,
                    ToolTranscript.shellOutcomes(project.ui.shellLines.map { it.command to it.output }),
                    imageDataUrls = images,
                ).collect { event ->
                    if (project.epoch.get() == epoch) handleEvent(project, event, finalText)
                }
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (project.epoch.get() == epoch) {
                    val message = error.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(180)
                        ?: "The agent stopped."
                    appendChat(project, ChatRole.Error, message)
                    if (com.hvkeyn.ceditneuro.ui.chat.ChatLinks.looksOffline(message)) noteLinkDown()
                    project.runOutcome = message
                }
            }

            if (project.epoch.get() != epoch) return@launch
            val text = finalText.toString()
            project.liveAnswer.clear()
            commitRunContext(project, text)
            val outcome = project.runOutcome
            val activity = project.ui.agentActivity
            val started = activity?.startedAt ?: System.currentTimeMillis()
            val usedTeam = !project.ui.team?.agents.isNullOrEmpty()
            com.hvkeyn.ceditneuro.ui.CompanionProgressStore.recordRun(
                appContext,
                success = outcome == null,
                durationMs = (System.currentTimeMillis() - started).coerceAtLeast(0L),
                usedTeam = usedTeam,
            )
            val summary = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(160)
            if (current !== project) {
                project.unseenResult = outcome ?: summary?.take(80) ?: "+ Done"
            }
            editProject(project) { it.copy(agentRunning = false, agentActivity = null) }
            val status = if (outcome == null) {
                agentStatus(
                    project,
                    phase = "+ Done",
                    detail = summary?.ifBlank { null } ?: "Finished",
                    focus = activity?.focus.orEmpty(),
                    startedAt = started,
                    done = true,
                )
            } else {
                agentStatus(project, outcome, workLine(), activity?.focus.orEmpty(), started)
            }
            AgentNotifications.settle(appContext, status)
            val report = (summary ?: outcome ?: "done").take(180)
            if (_state.value.linkActive > 1) settleCrew(project, report, failed = outcome != null)
            persistNow(project)
        }
        // A link that arrived while this run was busy starts after the job is really done;
        // inside the job `agentJob.isActive` is still true and the next start would be dropped.
        project.agentJob?.invokeOnCompletion {
            viewModelScope.launch(Dispatchers.Main) { flushPendingDownload() }
        }
    }

    /** Sends a short follow-up so a stopped task can pick up from the chat history. */
    fun continueAgent(path: String? = null) {
        val project = projectFor(path)
        if (project == null) {
            showMessage("Open a project folder first.")
            return
        }
        if (project.agentJob?.isActive == true) return
        if (project.conversation.isEmpty() && project.ui.chat.isEmpty()) {
            showMessage("Nothing to continue yet.")
            return
        }
        startPrompt(
            project,
            "Continue the previous task from where it stopped. Do not repeat steps that already finished.",
        )
    }

    fun cancelAgent(path: String? = null) {
        val project = projectFor(path) ?: return
        abandonAgent(project, announce = true)
    }

    private fun projectFor(path: String?): LiveProject? {
        if (path.isNullOrBlank()) return current
        return projects[path]
    }

    fun checkForUpdate(manual: Boolean = false) {
        if (!manual && (updateChecked || _state.value.appUpdate != null)) return
        if (manual && _state.value.appUpdate?.downloading == true) return
        if (!manual) updateChecked = true
        viewModelScope.launch {
            val local = withContext(Dispatchers.IO) { AppUpdater.localVersion(appContext) }
            val offer = withContext(Dispatchers.IO) {
                runCatching { AppUpdater.latestNewerThan(local) }.getOrNull()
            }
            if (offer == null) {
                if (manual) showMessage("Version $local is up to date.")
                return@launch
            }
            _state.update {
                it.copy(appUpdate = offer.copy(error = null, downloading = false, installing = false))
            }
        }
    }

    /** Starts download and install after the user confirms the offered version. */
    fun confirmUpdate() {
        val offer = _state.value.appUpdate ?: return
        startUpdate(offer.copy(error = null, downloading = false, installing = false))
    }

    /** Called when the activity is back, so a permission grant can continue the install. */
    fun onAppResume() {
        val offer = _state.value.appUpdate ?: return
        if (!offer.needsInstallPermission || offer.downloading || offer.installing) return
        if (!AppUpdater.canInstallPackages(appContext)) return
        startUpdate(offer.copy(needsInstallPermission = false, error = null))
    }

    fun dismissUpdate() {
        updateJob?.cancel()
        updateJob = null
        _state.update { it.copy(appUpdate = null) }
    }

    fun retryUpdate() {
        val offer = _state.value.appUpdate ?: return
        startUpdate(offer.copy(error = null, downloading = false, installing = false, replaceInstalled = false))
    }

    fun allowInstalls() {
        AppUpdater.requestInstallPermission(appContext)
    }

    /** Copies the update into Downloads, closes this dialog, then opens Android's uninstall screen. */
    fun uninstallForUpdate(context: Context) {
        val ready = _state.value.appUpdate?.exportedApk?.let { File(it) }?.takeIf { it.isFile }
            ?: AppUpdater.exportUpdateApk(appContext)
        if (ready == null) {
            showMessage("Could not copy the update into Downloads.")
            return
        }
        _state.update { it.copy(appUpdate = null) }
        val opened = runCatching { AppUpdater.uninstallSelf(context) }
        if (opened.isFailure) {
            showMessage(opened.exceptionOrNull()?.message ?: "Could not open the uninstall screen.")
        }
    }

    fun stageCopy(path: String) = stageFile(path, cut = false)

    fun stageCut(path: String) = stageFile(path, cut = true)

    fun clearFileClipboard() {
        _state.update { it.copy(fileClipboard = null) }
    }

    fun renameEntry(path: String, newName: String) {
        val project = current ?: return
        val cleaned = newName.trim().replace('\\', '/').trim('/')
        if (cleaned.isEmpty() || cleaned.contains('/') || cleaned.contains('\u0000')) {
            showMessage("Use a single name without slashes.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val source = project.workspace.resolve(path)
                if (!source.exists()) error("That item is gone.")
                if (isProtectedFile(source, project)) error("That folder cannot be renamed.")
                val dest = File(source.parentFile, cleaned)
                if (dest.exists()) error("$cleaned already exists.")
                val from = project.workspace.relativize(source)
                if (!source.renameTo(dest)) error("Could not rename ${source.name}.")
                from to project.workspace.relativize(dest)
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { (from, to) ->
                    retargetPaths(project, from, to)
                    refreshProjectTree(project, to)
                    showMessage("Renamed to ${to.substringAfterLast('/')}")
                }.onFailure { showMessage(it.message ?: "Could not rename.") }
            }
        }
    }

    fun deleteEntry(path: String) {
        val project = current ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val source = project.workspace.resolve(path)
                if (!source.exists()) error("That item is gone.")
                if (isProtectedFile(source, project)) error("That folder cannot be deleted.")
                val from = project.workspace.relativize(source)
                val removed = if (source.isDirectory) source.deleteRecursively() else source.delete()
                if (!removed) error("Could not delete ${source.name}.")
                from
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { from ->
                    forgetPaths(project, from)
                    refreshProjectTree(project, from.substringBeforeLast('/', ""))
                    showMessage("Deleted ${from.substringAfterLast('/')}")
                }.onFailure { showMessage(it.message ?: "Could not delete.") }
            }
        }
    }

    fun pasteEntry(intoDir: String) {
        val clip = _state.value.fileClipboard ?: return
        val project = current ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val source = File(clip.absolutePath)
                if (!source.exists()) error("The copied item is gone.")
                val dir = project.workspace.resolve(intoDir)
                if (!dir.isDirectory) error("Choose a folder to paste into.")
                val dest = File(dir, source.name)
                if (dest.exists()) error("${source.name} already exists here.")
                val sourceCanon = source.canonicalFile
                val destCanon = dest.canonicalFile
                if (sourceCanon.isDirectory &&
                    (destCanon.path == sourceCanon.path || destCanon.path.startsWith(sourceCanon.path + File.separator))
                ) {
                    error("Cannot paste a folder into itself.")
                }
                val from = runCatching { project.workspace.relativize(source) }.getOrDefault(source.path)
                if (clip.cut) {
                    if (!source.renameTo(dest)) {
                        source.copyRecursively(dest, overwrite = false)
                        if (!source.deleteRecursively()) error("Could not finish the move.")
                    }
                } else {
                    source.copyRecursively(dest, overwrite = false)
                }
                from to project.workspace.relativize(dest)
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { (from, to) ->
                    if (clip.cut) {
                        retargetPaths(project, from, to)
                        _state.update { it.copy(fileClipboard = null) }
                    }
                    refreshProjectTree(project, to)
                    showMessage(if (clip.cut) "Moved ${to.substringAfterLast('/')}" else "Pasted ${to.substringAfterLast('/')}")
                }.onFailure { showMessage(it.message ?: "Could not paste.") }
            }
        }
    }

    private fun stageFile(path: String, cut: Boolean) {
        val project = current ?: return
        val file = runCatching { project.workspace.resolve(path) }.getOrElse {
            showMessage(it.message ?: "Bad path.")
            return
        }
        if (!file.exists()) {
            showMessage("That item is gone.")
            return
        }
        val absolute = runCatching { file.canonicalPath }.getOrElse {
            showMessage(it.message ?: "Bad path.")
            return
        }
        _state.update {
            it.copy(fileClipboard = FileClipboard(absolute, file.name, cut))
        }
        showMessage(if (cut) "Cut ${file.name}. Long-press a folder to paste." else "Copied ${file.name}. Long-press a folder to paste.")
    }

    private fun isProtectedFile(target: File, project: LiveProject): Boolean {
        val path = runCatching { target.canonicalPath }.getOrDefault(target.path)
        if (path == project.workspace.root.canonicalPath) return true
        return path in setOf("/", "/sdcard", "/storage", "/storage/emulated", "/storage/emulated/0")
    }

    private fun retargetPaths(project: LiveProject, from: String, to: String) {
        if (from == to) return
        project.buffers.keys.toList().forEach { key ->
            val mapped = mapStoredPath(key, from, to)
            if (mapped != key) project.buffers.remove(key)?.let { project.buffers[mapped] = it }
        }
        editProject(project) { shown ->
            shown.copy(
                openFiles = shown.openFiles.map { file ->
                    val mapped = mapStoredPath(file.path, from, to)
                    if (mapped == file.path) file else file.copy(path = mapped)
                },
                activePath = shown.activePath?.let { mapStoredPath(it, from, to) },
                dirtyPaths = shown.dirtyPaths.map { mapStoredPath(it, from, to) }.toSet(),
                expandedDirs = shown.expandedDirs.map { mapStoredPath(it, from, to) }.toSet(),
            )
        }
    }

    private fun forgetPaths(project: LiveProject, from: String) {
        project.buffers.keys.removeAll { it == from || it.startsWith("$from/") }
        editProject(project) { shown ->
            val open = shown.openFiles.filterNot { it.path == from || it.path.startsWith("$from/") }
            val activeGone = shown.activePath == from || shown.activePath?.startsWith("$from/") == true
            shown.copy(
                openFiles = open,
                activePath = if (activeGone) open.lastOrNull()?.path else shown.activePath,
                dirtyPaths = shown.dirtyPaths.filterNot { it == from || it.startsWith("$from/") }.toSet(),
            )
        }
    }

    private fun mapStoredPath(path: String, from: String, to: String): String = when {
        path == from -> to
        path.startsWith("$from/") -> to + path.removePrefix(from)
        else -> path
    }

    private fun startUpdate(offer: AppUpdate) {
        if (offer.downloading || offer.installing) return
        if (!AppUpdater.canInstallPackages(appContext)) {
            _state.update {
                it.copy(
                    appUpdate = offer.copy(
                        downloading = false,
                        installing = false,
                        needsInstallPermission = true,
                        error = "Allow this app to install updates, then come back.",
                    ),
                )
            }
            AppUpdater.requestInstallPermission(appContext)
            return
        }
        _state.update {
            it.copy(
                appUpdate = offer.copy(
                    downloading = true,
                    installing = false,
                    needsInstallPermission = false,
                    error = null,
                ),
            )
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val downloaded = runCatching {
                withContext(Dispatchers.IO) {
                    AppUpdater.download(appContext, offer.apkUrl) { received, total ->
                        viewModelScope.launch {
                            _state.update { current ->
                                val shown = current.appUpdate ?: return@update current
                                current.copy(
                                    appUpdate = shown.copy(
                                        received = received,
                                        total = total,
                                        downloading = true,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            downloaded.onSuccess { apk ->
                _state.update { current ->
                    val shown = current.appUpdate ?: offer
                    current.copy(
                        appUpdate = shown.copy(downloading = false, installing = true, error = null),
                    )
                }
                val installed = withContext(Dispatchers.IO) { runCatching { AppUpdater.install(appContext, apk) } }
                if (installed.isFailure) {
                    _state.update { current ->
                        val shown = current.appUpdate ?: offer
                        current.copy(
                            appUpdate = shown.copy(
                                downloading = false,
                                installing = false,
                                error = installed.exceptionOrNull()?.message ?: "Could not start the installer.",
                            ),
                        )
                    }
                }
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                _state.update { current ->
                    val shown = current.appUpdate ?: offer
                    current.copy(
                        appUpdate = shown.copy(
                            downloading = false,
                            installing = false,
                            error = error.message ?: "Download failed.",
                        ),
                    )
                }
            }
        }
    }

    /**
     * Keeps tool calls and tool results for the next Continue. The chat bubbles
     * are already on screen; this is the transcript the model actually sees.
     */
    private fun commitRunContext(project: LiveProject, finalText: String) {
        val saved = project.runContext
        project.runContext = null
        if (saved != null) {
            project.conversation.clear()
            project.conversation.addAll(ToolTranscript.seal(saved))
            val alreadyThere = project.conversation.lastOrNull()?.content == finalText
            if (finalText.isNotBlank() && !alreadyThere) {
                project.conversation += ChatMessage.assistant(finalText)
            }
            return
        }
        if (finalText.isNotBlank()) {
            project.conversation += ChatMessage.assistant(finalText)
        }
    }

    private fun abandonAgent(project: LiveProject, announce: Boolean) {
        val wasRunning = project.agentJob?.isActive == true || project.ui.agentRunning
        val partial = project.liveAnswer.toString()
        project.liveAnswer.clear()
        project.epoch.incrementAndGet()
        commitRunContext(project, partial)
        project.agentJob?.cancel()
        project.agentJob = null
        project.thoughtTail = ""
        project.lastNoticePhase = ""
        val started = project.ui.agentActivity?.startedAt ?: System.currentTimeMillis()
        if (current !== project && wasRunning) {
            project.unseenResult = if (announce) "Stopped" else "Left running task"
        }
        editProject(project) { it.copy(agentRunning = false, agentActivity = null) }
        if (announce && wasRunning) {
            val note = "Stopped by the user."
            appendChat(project, ChatRole.Error, note)
            project.runOutcome = note
            AgentNotifications.settle(
                appContext,
                agentStatus(project, note, "Continue resumes, or swipe this away.", "", started),
            )
        } else if (wasRunning) {
            AgentNotifications.dismiss(appContext, project.workspace.root.canonicalPath)
        }
    }

    private fun handleEvent(project: LiveProject, event: AgentEvent, finalText: StringBuilder) {
        when (event) {
            is AgentEvent.AssistantText -> {
                finalText.append(event.text)
                project.liveAnswer.append(event.text)
                appendStreaming(project, ChatRole.Assistant, event.text)
                if (project.ui.agentActivity?.phase != "Writing the answer") {
                    setActivity(project, phase = "Writing the answer", focus = "")
                }
            }

            is AgentEvent.Reasoning -> {
                appendStreaming(project, ChatRole.Reasoning, event.text)
                noteThought(project, event.text)
            }

            is AgentEvent.Activity -> {
                project.thoughtTail = ""
                val openFile = project.ui.activePath?.substringAfterLast('/').orEmpty()
                setActivity(
                    project,
                    phase = event.phase,
                    context = formatActivityContext(project, event.messages, event.chars),
                    focus = if (openFile.isBlank()) "" else "open $openFile",
                )
            }

            is AgentEvent.ToolStarted -> {
                appendChat(
                    project,
                    role = ChatRole.Tool,
                    text = visibleToolArguments(event.name, event.arguments),
                    toolName = "${event.name} →",
                )
                setActivity(
                    project,
                    phase = toolPhase(event.name, finished = false, error = false),
                    focus = toolFocus(event.name, event.arguments),
                )
            }

            is AgentEvent.ToolFinished -> {
                appendChat(
                    project,
                    role = if (event.result.isError) ChatRole.Error else ChatRole.Tool,
                    text = event.result.content,
                    toolName = "${event.name} ←",
                )
                val line = event.result.content
                    .lineSequence()
                    .firstOrNull { it.isNotBlank() }
                    .orEmpty()
                    .take(140)
                val phase = toolPhase(event.name, finished = true, error = event.result.isError)
                setActivity(project, phase = phase, focus = line)
            }

            is AgentEvent.TurnFinished -> {
                val note = when (event.reason) {
                    "length" -> "Stopped: the model hit its output limit. Continue resumes from here."
                    "connection" -> "Stopped: the connection dropped. Continue resumes from here."
                    "max_tool_rounds" -> "Stopped: this run reached its step limit. Continue keeps going."
                    "empty" -> "Stopped: the model returned an empty reply."
                    else -> null
                }
                if (note != null) {
                    appendChat(project, ChatRole.Error, note)
                    project.runOutcome = note
                }
            }

            is AgentEvent.Context -> project.runContext = event.messages
            is AgentEvent.Failed -> appendChat(project, ChatRole.Error, event.message)
        }
    }

    private suspend fun prepareShizuku(): String? {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            if (com.hvkeyn.ceditneuro.shizuku.SuShell.available()) return null
            return "Shell access is not available. Shizuku's server is not running and root is not present. " +
                "Do not call shizuku_exec, fetch_system_layout, execute_system_action, ui_snapshot, or ui_act again until shell access exists. " +
                "Enable CEdiNeuro in Android Accessibility for mobile control without Shizuku, or start Shizuku/root. " +
                "Install with install_apk and remove with uninstall_apk."
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            shizukuDenied = false
            return null
        }
        if (shizukuDenied) {
            return "Shizuku permission was not granted. Do not call shizuku_exec, fetch_system_layout, execute_system_action, ui_snapshot, or ui_act again. " +
                "Enable CEdiNeuro in Android Accessibility for mobile control without Shizuku. " +
                "Install with install_apk and remove with uninstall_apk. Do not open the app and tap through it."
        }
        return withContext(Dispatchers.Main) {
            val waiter = CompletableDeferred<Boolean>()
            val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
                if (!waiter.isCompleted) waiter.complete(result == PackageManager.PERMISSION_GRANTED)
            }
            Shizuku.addRequestPermissionResultListener(listener)
            try {
                Shizuku.requestPermission(SHIZUKU_REQUEST)
                val granted = withTimeoutOrNull(15_000) { waiter.await() } == true
                if (granted) {
                    null
                } else {
                    shizukuDenied = true
                    "Shizuku permission was not granted. Do not call shizuku_exec, fetch_system_layout, or execute_system_action again. " +
                        "Install with install_apk and remove with uninstall_apk. Do not open the app and tap through it."
                }
            } finally {
                Shizuku.removeRequestPermissionResultListener(listener)
            }
        }
    }

    private fun formatActivityContext(project: LiveProject, messages: Int, chars: Int): String {
        val model = settingsStore.current.modelLabel()
        val size = if (chars >= 1024) "${chars / 1024} KB" else "$chars B"
        val name = project.workspace.root.name.ifBlank { "project" }
        return "$model · $messages messages · $size · $name"
    }

    private fun setActivity(
        project: LiveProject,
        phase: String,
        context: String? = null,
        focus: String? = null,
    ) {
        editProject(project) { shown ->
            val previous = shown.agentActivity
            val started = previous?.startedAt ?: System.currentTimeMillis()
            shown.copy(
                agentActivity = AgentActivity(
                    phase = phase,
                    context = context ?: previous?.context.orEmpty(),
                    focus = focus ?: previous?.focus.orEmpty(),
                    startedAt = started,
                    goal = previous?.goal.orEmpty(),
                ),
            )
        }
        publishStatus(project)
    }

    private fun publishStatus(project: LiveProject, force: Boolean = false) {
        val activity = project.ui.agentActivity
        if (!project.ui.agentRunning || activity == null) return
        val now = System.currentTimeMillis()
        if (!force && activity.phase == project.lastNoticePhase && now - project.lastNoticeAt < 800) return
        project.lastNoticeAt = now
        project.lastNoticePhase = activity.phase
        AgentNotifications.publish(
            appContext,
            agentStatus(project, activity.phase, activity.context, activity.focus, activity.startedAt),
        )
    }

    private fun toolPhase(name: String, finished: Boolean, error: Boolean): String {
        val action = when (name) {
            "read_file" -> "Reading a file"
            "write_file" -> "Writing a file"
            "edit_file" -> "Editing a file"
            "list_dir" -> "Listing a folder"
            "grep" -> "Searching the project"
            "glob" -> "Finding files"
            "mkdir" -> "Creating a folder"
            "delete_path" -> "Deleting"
            "move_path" -> "Moving a file"
            "git_status" -> "Checking git"
            "git_diff" -> "Reading the diff"
            "run_command" -> "Running a command"
            "zip_paths" -> "Packing a zip"
            "http_request" -> "Requesting a page"
            "list_models" -> "Listing models"
            "chart" -> "Drawing a chart"
            "layout" -> "Drawing a card"
            "network_card" -> "Drawing a network"
            "ascii_art" -> "Drawing ASCII"
            "visual_card" -> "Drawing a schematic"
            "set_timer" -> "Setting a timer"
            "load_tools" -> "Loading tools"
            "fetch_system_layout" -> "Reading the screen"
            "execute_system_action" -> "Tapping the screen"
            "shizuku_exec" -> "Running a shell command"
            "install_apk" -> "Installing an APK"
            "web_to_app" -> "Building an app"
            "install_jdk" -> "Installing the JDK"
            "install_android_sdk" -> "Installing the Android SDK"
            "install_runtime" -> "Installing a runtime"
            "install_program" -> "Installing a program"
            "install_module" -> "Installing a module"
            "net_info" -> "Checking the network"
            "remote_connect" -> "Connecting to a server"
            "remote_list" -> "Listing a remote folder"
            "remote_read" -> "Reading a remote file"
            "remote_write" -> "Writing a remote file"
            "remote_put" -> "Uploading"
            "remote_get" -> "Downloading"
            "ssh_exec" -> "Running a remote command"
            "browse_page" -> "Opening a page"
            "list_skills" -> "Listing skills"
            "read_skill" -> "Reading a skill"
            "use_skill" -> "Switching a skill"
            "health_log" -> "Saving a reading"
            "health_panel" -> "Checking readings"
            "health_trend" -> "Checking a trend"
            "health_index" -> "Listing saved tests"
            "find_skills" -> "Searching skills"
            "review_skill" -> "Checking a skill"
            "save_skill" -> "Saving a skill"
            "append_skill" -> "Extending a skill"
            "delete_skill" -> "Deleting a skill"
            "remember" -> "Saving a project note"
            "harness_rrsi" -> "Checking a harness edit"
            "search_sessions" -> "Searching past chat"
            "research_log" -> "Logging a check"
            "research_report" -> "Writing the report"
            "research_figure" -> "Drawing a figure"
            "research_plot" -> "Drawing a chart"
            "research_run" -> "Running the study"
            "video_brief" -> "Reading a video"
            "learn" -> "Teaching"
            "crew" -> "Sharing the queue"
            "render_video" -> "Rendering a video"
            "download_video" -> "Downloading a video"
            "compress_media" -> "Shrinking a file"
            "sound_effect" -> "Adding a sound effect"
            "make_music" -> "Making music"
            "voiceover" -> "Recording a voiceover"
            "calculate" -> "Calculating"
            "reference" -> "Checking a reference"
            "capture_dump" -> "Recording packets"
            "read_dump" -> "Reading a dump"
            "net_audit" -> "Auditing the network"
            "debug_case" -> "Tracing a failure"
            "device_status" -> "Checking the phone"
            "list_apps" -> "Listing apps"
            "open_settings" -> "Opening settings"
            "clipboard" -> "Using the clipboard"
            "open_file" -> "Showing a file"
            else -> name.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
        return when {
            error -> "$action failed"
            finished -> "+ $action"
            else -> action
        }
    }

    private fun agentStatus(
        project: LiveProject,
        phase: String,
        detail: String,
        focus: String,
        startedAt: Long,
        done: Boolean = false,
    ): AgentStatus = AgentStatus(
        key = project.workspace.root.canonicalPath,
        name = project.workspace.root.name.ifBlank { "Agent" },
        phase = phase,
        detail = detail,
        focus = focus,
        startedAt = startedAt,
        workLine = workLine(),
        done = done,
        team = project.ui.team?.agents.orEmpty().map {
            com.hvkeyn.ceditneuro.agent.TeamStatusLine(
                role = it.role,
                status = it.status,
                startedAt = it.startedAt,
                finishedAt = it.finishedAt,
            )
        },
        teamStartedAt = project.ui.team?.startedAt ?: 0L,
    )

    private fun workLine(): String {
        val settings = settingsStore.current
        val work = when (settings.workFocus) {
            AgentSettings.WORK_BUILD -> "Build"
            AgentSettings.WORK_REMOTE -> "Remote"
            AgentSettings.WORK_STUDY -> "Study"
            else -> "Edit"
        }
        val network = if (settings.networkEnabled) "Network on" else "Network off"
        val programs = when (settings.execAllowed) {
            true -> "Programs on"
            false -> "Programs off"
            null -> "Programs ask"
        }
        val linked = _state.value.linkActive
        return "$work · $network · $programs" +
            (if (linked > 1) " · Linked $linked" else "") +
            parallelPeer.takeIf { it.isNotBlank() }?.let { "\nParallel: $it" }.orEmpty()
    }

    private fun openBeacon(code: String, lead: Boolean) {
        beaconRole = if (lead) "lead" else "follow"
        val device = android.os.Build.MODEL.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "phone" }
        linkName = device
        _state.update { it.copy(linkRole = beaconRole) }
        com.hvkeyn.ceditneuro.net.LinkService.start(appContext, code, "Waiting for the other phone.")
        beacon.start(code, device, onReady = {
            beacon.send("HERE")
            current?.workspace?.root?.name?.let { beacon.send("FOLDER $it") }
        }, onDirect = { direct ->
            _state.update { it.copy(linkDirect = direct) }
        }, onRoster = { body ->
            val names = body.split(' ').drop(1).filter { it.isNotBlank() }
            val total = synchronized(seenPeers) {
                seenPeers += names
                seenPeers.size
            }
            _state.update {
                it.copy(
                    linkActive = names.size,
                    linkClients = total,
                    linkPeer = names.joinToString(),
                    linkNote = if (names.size > 1) "Linked. $total in this code, ${names.size} active."
                    else "Only this phone. Waiting for the other one.",
                )
            }
            com.hvkeyn.ceditneuro.net.LinkService.update(
                appContext,
                code,
                if (names.size > 1) "$total in this code, ${names.size} active."
                else "Waiting for the other phone.",
            )
        }, onError = { message ->
            _state.update { it.copy(linkNote = "Link error: $message") }
        }) { name, text ->
            viewModelScope.launch {
                noteSpeed(text.length)
                val project = current
                if (text.startsWith("FOLDER ") && project == null) {
                    ensurePeerFolder(text.removePrefix("FOLDER "))
                    return@launch
                }
                val open = project ?: return@launch
                _state.update { it.copy(linkGot = it.linkGot + 1, linkPeer = name) }
                if (text == "LEFT") {
                    appendChat(open, ChatRole.Error, "$name left the link. Do not wait for that phone.")
                    synchronized(peerLines) { peerLines.add("$name left the link") }
                    return@launch
                }
                if (text == "HERE") {
                    if (beaconRole == "lead") pushFolder(open)
                    sendCrewSnap(open)
                    return@launch
                }
                if (text.startsWith("FILE ")) {
                    saveSharedFile(open, text.removePrefix("FILE "))
                    return@launch
                }
                val started = text.startsWith("CREW ") && applyCrew(open, name, text.removePrefix("CREW ").trim())
                val line = "$name: $text"
                synchronized(peerLines) {
                    peerLines.add(line)
                    while (peerLines.size > 8) peerLines.removeFirst()
                }
                parallelPeer = line.take(140)
                if (!started) appendChat(open, ChatRole.Reasoning, "Peer $line")
                if (open.ui.agentRunning) publishStatus(open, force = true)
                else if (!started) {
                    AgentNotifications.publish(
                        appContext,
                        agentStatus(open, "Parallel · $name", line, "", System.currentTimeMillis()),
                    )
                }
            }
        }
    }

    private fun ensurePeerFolder(name: String) {
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "shared" }
        val root = com.hvkeyn.ceditneuro.workspace.StoragePaths.primaryRoot()
        var dir = java.io.File(root, safe)
        var n = 2
        while (dir.exists()) {
            dir = java.io.File(root, "$safe-$n")
            n++
        }
        dir.mkdirs()
        openProject(dir)
    }

    private fun noteSpeed(bytes: Int) {
        speedBytes += bytes
        val now = System.currentTimeMillis()
        if (now - speedMark < 1_000) return
        val speed = (speedBytes * 1000 / (now - speedMark)).toInt()
        speedBytes = 0
        speedMark = now
        _state.update { it.copy(linkSpeed = speed) }
    }

    private fun shareGoal(project: LiveProject, prompt: String) {
        val text = prompt.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(180)
        if (text.isBlank()) return
        val (_, note) = com.hvkeyn.ceditneuro.tools.CrewBoard.update(
            com.hvkeyn.ceditneuro.tools.CrewBoard.file(project.workspace.root),
        ) { board ->
            val result = board.add(text)
            val id = Regex("t[0-9]+").find(result)?.value
            val stored = id?.let { board.taskText(it) }
            if (result.startsWith("Added") && id != null && stored != null) "ADD $id $stored" else ""
        }
        if (note.startsWith("ADD ")) beacon.relay("CREW $note")
    }

    private fun settleCrew(project: LiveProject, report: String, failed: Boolean) {
        val lines = com.hvkeyn.ceditneuro.tools.CrewBoard.update(
            com.hvkeyn.ceditneuro.tools.CrewBoard.file(project.workspace.root),
        ) { board ->
            val wire = ArrayList<String>()
            board.heldBy(linkName).forEach { id ->
                val verb = if (failed) "OPEN" else "DONE"
                val result = board.apply("$verb $id $linkName")
                if (result.startsWith("Finished") || result.startsWith("Released")) wire += "$verb $id $linkName"
            }
            val kind = if (failed) "FAIL" else "DONE"
            val gist = board.gist(kind, linkName, report)
            if (gist.startsWith("Shared")) wire += "GIST $kind $linkName $report"
            wire.joinToString("\n")
        }.second
        lines.lineSequence().filter { it.isNotBlank() }.forEach { beacon.relay("CREW $it") }
    }

    private fun sendCrewSnap(project: LiveProject) {
        val text = com.hvkeyn.ceditneuro.tools.CrewBoard.load(
            com.hvkeyn.ceditneuro.tools.CrewBoard.file(project.workspace.root),
        ).render()
        if (text.isBlank()) return
        val encoded = java.util.Base64.getEncoder().withoutPadding().encodeToString(text.toByteArray(Charsets.UTF_8))
        beacon.relay("CREW SNAP $encoded")
    }

    /** Returns true when an idle phone starts because another agent queued work. */
    private fun applyCrew(project: LiveProject, sender: String, line: String): Boolean {
        val (board, _) = com.hvkeyn.ceditneuro.tools.CrewBoard.update(
            com.hvkeyn.ceditneuro.tools.CrewBoard.file(project.workspace.root),
        ) { it.apply(line) }
        val running = project.agentJob?.isActive == true
        val wake = sender != linkName && !running && board.hasOpen() &&
            (line.startsWith("ADD ") || line.startsWith("SNAP "))
        if (!wake) return false
        startPrompt(
            project,
            "Other agents are on this link. Nobody assigns your task. " +
                "load_tools group=crew, then crew action=list. Claim one open task. " +
                "If the claim says it is held, claim a different open task. " +
                "Post a FACT when a finding is usable, a FAIL when an approach is wrong, and a DONE when the task is finished. " +
                "Do not repeat a claimed task or a known FAIL.",
            fromPeer = true,
        )
        return true
    }

    private fun pushFolder(project: LiveProject) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val root = project.workspace.root
            root.walkTopDown().filter { it.isFile && it.length() in 1..40_000 }.take(30).forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                if (relative.startsWith(".git") || relative.contains("/build/")) return@forEach
                beacon.sendFile(relative, file.readBytes())
                _state.update { it.copy(linkSent = it.linkSent + 1) }
            }
        }
    }

    private fun saveSharedFile(project: LiveProject, body: String) {
        val parts = body.split(' ', limit = 2)
        if (parts.size < 2 || parts[0].contains("..") || parts[0].startsWith("/")) return
        val bytes = android.util.Base64.decode(parts[1], android.util.Base64.NO_WRAP)
        val dest = java.io.File(project.workspace.root, parts[0])
        dest.parentFile?.mkdirs()
        dest.writeBytes(bytes)
        refreshProjectTree(project)
    }

    private fun takePeerFeed(): String = synchronized(peerLines) {
        if (peerLines.isEmpty()) "" else peerLines.joinToString("\n").also { peerLines.clear() }
    }

    private fun accessLine(): String {
        val settings = settingsStore.current
        val network = if (settings.networkEnabled) "network on" else "network off"
        val programs = when (settings.execAllowed) {
            true -> "programs allowed"
            false -> "programs blocked"
            null -> "programs not chosen yet"
        }
        return "$network, $programs"
    }

    private fun noteThought(project: LiveProject, delta: String) {
        project.thoughtTail = (project.thoughtTail + delta).takeLast(240)
        val now = System.currentTimeMillis()
        val alreadyThinking = project.ui.agentActivity?.phase == "Thinking"
        if (alreadyThinking && now - project.lastThoughtUi < 400) return
        project.lastThoughtUi = now
        val stage = thinkingStage(project.thoughtTail, isRussian(project))
        setActivity(project, phase = "Thinking", focus = stage)
        beacon.send(stage)
    }

    /** A short, stable status for the toolbar; never a raw fragment of the hidden reasoning. */
    private fun isRussian(project: LiveProject): Boolean =
        project.ui.chat.lastOrNull { it.role == ChatRole.User }?.text
            ?.any { it in '\u0400'..'\u04FF' } == true

    private fun thinkingStage(text: String, russian: Boolean): String {
        val lower = text.lowercase()
        return when {
            "svg" in lower || "diagram" in lower || "draw" in lower || "схем" in lower || "нарис" in lower ->
                if (russian) "Готовлю схему" else "Preparing the drawing"
            "test" in lower || "check" in lower || "verify" in lower || "тест" in lower || "провер" in lower ->
                if (russian) "Проверяю результат" else "Checking the result"
            "file" in lower || "read" in lower || "grep" in lower || "файл" in lower || "чит" in lower ->
                if (russian) "Читаю проект" else "Reading the project"
            "plan" in lower || "step" in lower || "план" in lower || "шаг" in lower ->
                if (russian) "Планирую следующий шаг" else "Planning the next step"
            else -> if (russian) "Работаю над запросом" else "Working through the request"
        }
    }

    private fun toolFocus(name: String, arguments: String): String {
        val shown = visibleToolArguments(name, arguments)
        val obj = runCatching { activityJson.parseToJsonElement(shown) as? JsonObject }.getOrNull()
        val keys = when (name) {
            "remote_connect" -> listOf("host", "protocol", "username")
            "grep", "glob" -> listOf("pattern", "path")
            "move_path" -> listOf("from", "to")
            else -> FOCUS_KEYS
        }
        val value = keys.firstNotNullOfOrNull { key ->
            (obj?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }
        return (value ?: shown).replace('\n', ' ').trim().take(140)
    }

    private fun visibleToolArguments(name: String, arguments: String): String {
        val shown = if (name == "remote_connect") {
            arguments
                .replace(PASSWORD_FIELD, "\"password\":\"***\"")
                .replace(URL_PASSWORD, "$1:***@")
        } else {
            arguments
        }
        return shown.ifBlank { "(no arguments)" }
    }

    private fun appendChat(project: LiveProject, role: ChatRole, text: String, toolName: String? = null) {
        editProject(project) { shown ->
            val sealed = shown.chat.map { if (it.streaming) it.copy(streaming = false) else it }
            shown.copy(chat = sealed + ChatEntry(nextId(project), role, text, toolName))
        }
        schedulePersist(project)
    }

    private fun appendStreaming(project: LiveProject, role: ChatRole, delta: String) {
        editProject(project) { shown ->
            val last = shown.chat.lastOrNull()
            if (last != null && last.role == role && last.streaming) {
                shown.copy(
                    chat = shown.chat.dropLast(1) + last.copy(text = last.text + delta),
                )
            } else {
                val sealed = shown.chat.map { if (it.streaming) it.copy(streaming = false) else it }
                shown.copy(chat = sealed + ChatEntry(nextId(project), role, delta, streaming = true))
            }
        }
        schedulePersist(project)
    }

    /** Called from file tools after the agent creates or edits a file. */
    private fun onAgentEditedFile(project: LiveProject, path: String) {
        refreshOpenFile(project, path)
        if (!path.startsWith("/")) refreshProjectTree(project, path)
    }

    private fun refreshOpenFile(project: LiveProject, path: String) {
        val shown = if (current === project) _state.value else project.ui
        if (shown.openFiles.none { it.path == path }) return
        if (path in shown.dirtyPaths) {
            if (current === project) {
                showMessage("The agent changed $path, but you have unsaved edits. Save or revert, then reopen it.")
            }
            return
        }
        val fresh = runCatching { project.workspace.read(path) }.getOrNull() ?: return
        project.buffers[path] = fresh
        editProject(project) { currentState ->
            currentState.copy(
                openFiles = currentState.openFiles.map {
                    if (it.path == path) it.copy(onDisk = fresh) else it
                },
                reloadCounter = currentState.reloadCounter + 1,
            )
        }
    }

    /**
     * Reloads the visible tree from disk. [revealPath] expands every parent directory
     * so a file the agent just created shows up without reopening the project.
     */
    private fun refreshProjectTree(revealPath: String? = null) {
        val project = current ?: return
        refreshProjectTree(project, revealPath)
    }

    private fun refreshProjectTree(project: LiveProject, revealPath: String? = null) {
        val ws = project.workspace
        val generation = ++project.treeGeneration
        val parents = ancestorDirs(revealPath)
        viewModelScope.launch(Dispatchers.IO) {
            val expandedSource = if (current === project) _state.value.expandedDirs else project.ui.expandedDirs
            val expandedNow = expandedSource + parents
            val rootEntries = runCatching { ws.children() }.getOrDefault(emptyList())
            val now = System.currentTimeMillis()
            val projectFiles = if (now - project.quickScanAt < QUICK_SCAN_TTL_MS && project.quickFiles.isNotEmpty()) {
                project.quickFiles
            } else {
                scanProjectFiles(ws.root).also {
                    project.quickFiles = it
                    project.quickScanAt = now
                }
            }
            val contents = expandedNow.associateWith { dir ->
                runCatching { ws.children(dir) }.getOrDefault(emptyList())
            }
            if (generation != project.treeGeneration) return@launch
            editProject(project) { shown ->
                shown.copy(
                    rootEntries = rootEntries,
                    projectFiles = projectFiles,
                    expandedDirs = shown.expandedDirs + parents,
                    dirContents = shown.dirContents + contents,
                )
            }
        }
    }

    private fun scanProjectFiles(root: File): List<String> {
        val skip = setOf(".git", ".ceditneuro", "node_modules", "build", ".gradle")
        return runCatching {
            root.walkTopDown()
                .onEnter { dir -> dir.name !in skip }
                .filter { it.isFile && it.extension.lowercase() !in QUICK_OPEN_BINARY }
                .take(MAX_QUICK_FILES)
                .map { it.relativeTo(root).invariantSeparatorsPath }
                .sorted()
                .toList()
        }.getOrDefault(emptyList())
    }

    private fun ancestorDirs(relativePath: String?): Set<String> {
        val parent = relativePath
            ?.replace('\\', '/')
            ?.trim('/')
            ?.substringBeforeLast('/', "")
            .orEmpty()
        if (parent.isEmpty()) return emptySet()
        val parts = parent.split('/')
        return parts.indices.map { index -> parts.take(index + 1).joinToString("/") }.toSet()
    }

    fun listSkills(): List<SkillEntry> = skillLibrary(current).list()

    fun readSkill(name: String, scope: String): SkillNote = skillLibrary(current).read(name, scope)

    fun writeSkill(name: String, body: String, scope: String, append: Boolean): SkillNote {
        val library = skillLibrary(current)
        return if (append) library.append(name, body, scope) else library.save(name, body, scope)
    }

    fun deleteSkill(name: String, scope: String): SkillNote = skillLibrary(current).delete(name, scope)

    private fun switchSkill(project: LiveProject, name: String, scope: String, enable: Boolean): String {
        val safe = SkillLibrary.normalizeName(name) ?: return "Skill name must be letters, digits, and hyphens."
        val where = when (scope.trim().lowercase()) {
            "project" -> "project"
            "app", "phone" -> "app"
            else -> return "scope is project or app."
        }
        val key = "$where:$safe"
        if (enable) {
            val note = skillLibrary(project).read(safe, where)
            if (note.error) return note.text
        }
        var message = ""
        editProject(project) { state ->
            val previous = state.activeSkills
            val next = nextActiveSkills(previous, key, enable)
            message = when {
                !enable -> "Switched off $safe ($where)."
                key in previous -> "Already on: $safe ($where). Follow it."
                else -> "Switched on $safe ($where). Follow it for this chat."
            }
            state.copy(activeSkills = next)
        }
        persistNow(project)
        return message
    }

    fun toggleSkill(entry: SkillEntry) {
        val project = current ?: return
        val key = "${entry.scope}:${entry.name}"
        val shown = if (current === project) _state.value else project.ui
        val turningOn = key !in shown.activeSkills
        if (turningOn && skillLibrary(project).read(entry.name, entry.scope).error) return
        editProject(project) {
            val on = key in it.activeSkills
            it.copy(activeSkills = if (on) it.activeSkills - key else it.activeSkills + key)
        }
        persistNow(project)
    }

    private fun activeSkillTexts(project: LiveProject, library: SkillLibrary): List<Pair<String, String>> {
        val shown = if (current === project) _state.value else project.ui
        return shown.activeSkills.mapNotNull { key ->
            val scope = key.substringBefore(':')
            val name = key.substringAfter(':')
            val note = library.read(name, scope)
            if (note.error) null else name to note.text
        }
    }

    private fun recordUsage(project: LiveProject, usage: TokenUsage, role: String) {
        if (usage.isEmpty) return
        val settings = settingsStore.current
        val record = UsageRecord(
            timestamp = System.currentTimeMillis(),
            project = project.workspace.root.name.ifBlank { project.workspace.root.path },
            provider = settings.provider.name,
            model = settings.modelLabel(),
            role = role,
            focus = settings.workFocus,
            promptTokens = usage.promptTokens,
            completionTokens = usage.completionTokens,
            cachedTokens = usage.cachedTokens,
            latencyMs = usage.latencyMs,
        )
        viewModelScope.launch(Dispatchers.IO) { usageLedger.append(record) }
    }

    private fun applyTeam(project: LiveProject, update: TeamUpdate) {
        editProject(project) { shown ->
            val started = shown.team?.startedAt ?: System.currentTimeMillis()
            shown.copy(
                team = TeamUi(
                    task = update.task,
                    agents = update.agents.map {
                        TeamAgentUi(it.role, it.status, it.summary, it.startedAt, it.finishedAt)
                    },
                    active = update.active,
                    phase = update.phase,
                    startedAt = started,
                ),
            )
        }
        val working = update.agents.count { it.status == "working" }
        val phase = if (update.active) "Team · $working/${update.agents.size}" else "Team · reports ready"
        setActivity(project, phase = phase, focus = update.task.take(100))
    }

    private fun skillLibrary(project: LiveProject?): SkillLibrary =
        SkillLibrary(project?.workspace?.root, appSkillsDir())

    private fun appSkillsDir(): File {
        val shared = File(StoragePaths.primaryRoot(), "CEditNeuro/skills")
        val allowed = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            androidx.core.content.ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        return (if (allowed) shared else File(appContext.filesDir, "skills")).apply { mkdirs() }
    }

    private fun buildAgentLoop(project: LiveProject, goal: String = ""): AgentLoop {
        val ws = project.workspace
        val epochAtBuild = project.epoch.get()
        val changeListener: (String, String, String) -> Unit = { path, _, _ ->
            if (project.epoch.get() == epochAtBuild) onAgentEditedFile(project, path)
        }

        val shizukuCommands = ShizukuCommandRunner(shizukuShell)
        val mobileUiStore = MobileUiStore()
        val mobileDump = File(appContext.getExternalFilesDir(null) ?: appContext.cacheDir, "ui-mobile-state.xml")
        val loadedGroups = ToolGroups.forFocus(settingsStore.current.workFocus).toMutableSet()
        if (_state.value.linkActive > 1) loadedGroups += "crew"
        val toolSession = ToolSession(loadedGroups)
        val tools = mutableListOf<Tool>(
            ListDirTool(ws),
            ReadFileTool(ws),
            WriteFileTool(ws, changeListener),
            EditFileTool(ws, changeListener),
            GrepTool(ws),
            GlobTool(ws),
            GitStatusTool(ws),
            GitDiffTool(ws),
            MkdirTool(ws),
            DeletePathTool(ws),
            MovePathTool(ws),
            ZipPathsTool(ws),
            ShellTool(deviceShell, ws, this::ensureExecAllowed) { command, rendered ->
                if (project.epoch.get() != epochAtBuild) {
                    rememberFinishedCommand(ws.root.canonicalPath, command, rendered)
                    return@ShellTool
                }
                appendShellLine(project, command, rendered)
                refreshProjectTree(project)
            },
            TimerTool(appContext),
            com.hvkeyn.ceditneuro.tools.RemoteZipTool(
                ws,
                agentNet,
                { settingsStore.current.networkEnabled },
            ) { path -> runCatching { ws.root.resolve(path) }; Unit },
            HttpRequestTool(ws, agentNet, { settingsStore.current.networkEnabled }) { path ->
                if (project.epoch.get() == epochAtBuild) onAgentEditedFile(project, path)
            },
            InstallModuleTool(ws, agentNet, { settingsStore.current.networkEnabled }) { path ->
                if (project.epoch.get() == epochAtBuild) onAgentEditedFile(project, path)
            },
            InstallRuntimeTool(
                toolchain = deviceShell.toolchain,
                net = agentNet,
                networkAllowed = { settingsStore.current.networkEnabled },
                ensureExec = this::ensureExecAllowed,
            ),
            ShizukuExecTool(ws, shizukuShell, this::prepareShizuku),
            LoadToolsTool(toolSession),
            ReaderNoteTool { text -> readerAddNote(text) },
            ReaderSketchTool { labels ->
                val page = _state.value.reader?.page ?: 0
                val body = labels.mapIndexed { index, line -> "${index + 1}. $line" }.joinToString("\n")
                readerAddLabel(page, body, 0.08f, 0.12f, 0xFF175CD3)
            },
            FetchSystemLayoutTool(
                shizukuCommands,
                this::prepareShizuku,
                File(appContext.getExternalFilesDir(null) ?: appContext.cacheDir, "ui-state.xml"),
            ),
            ExecuteSystemActionTool(shizukuCommands, this::prepareShizuku),
            UiSnapshotTool(shizukuCommands, this::prepareShizuku, mobileDump, mobileUiStore),
            UiActTool(shizukuCommands, this::prepareShizuku, mobileDump, mobileUiStore),
            UiFindTool(mobileUiStore),
            UiCollectTool(mobileUiStore),
            UiDisplayTool(appContext, shizukuCommands, this::prepareShizuku),
            UiFrameTool(appContext, shizukuCommands, this::prepareShizuku),
            UiStatusTool(),
            NetInfoTool(appContext),
            InstallApkTool(appContext, ws),
            WebToAppTool(appContext, ws),
            UninstallApkTool(appContext),
            InstallAndroidSdkTool(
                toolchain = deviceShell.toolchain,
                net = agentNet,
                networkAllowed = { settingsStore.current.networkEnabled },
                ensureExec = this::ensureExecAllowed,
                zipAlignSource = appContext.assets.open("ZipAlign.java").bufferedReader().use { it.readText() },
            ),
            InstallJdkTool(
                toolchain = deviceShell.toolchain,
                net = agentNet,
                networkAllowed = { settingsStore.current.networkEnabled },
                ensureExec = this::ensureExecAllowed,
            ),
            InstallProgramTool(
                workspace = ws,
                filesDir = appContext.filesDir,
                toolchain = deviceShell.toolchain,
                net = agentNet,
                networkAllowed = { settingsStore.current.networkEnabled },
                ensureExec = this::ensureExecAllowed,
            ),
            RemoteConnectTool(remoteClient, this::adoptRemote) { settingsStore.current.networkEnabled },
            BrowsePageTool({ settingsStore.current.networkEnabled }, this::browsePage),
            RemoteListTool(::activeRemote, remoteClient),
            RemoteReadTool(::activeRemote, remoteClient),
            RemoteWriteTool(::activeRemote, remoteClient),
            RemotePutTool(::activeRemote, remoteClient, ws),
            RemoteGetTool(::activeRemote, remoteClient, ws) { path ->
                if (project.epoch.get() == epochAtBuild) onAgentEditedFile(project, path)
            },
            SshExecTool(::activeRemote, remoteClient),
            com.hvkeyn.ceditneuro.tools.SecondMonitorTool(appContext),
            RemoteMkdirTool(::activeRemote, remoteClient),
            RemoteDeleteTool(::activeRemote, remoteClient),
            RemoteRenameTool(::activeRemote, remoteClient),
            NotificationsTool(),
            NotificationReplyTool(),
            NotificationDismissTool(),
            MailListTool { settingsStore.current },
            MailReadTool { settingsStore.current },
            MailSendTool { settingsStore.current },
            SpaceSyncTool(ws, ::activeRemote, remoteClient, android.os.Build.MODEL.replace(Regex("[^A-Za-z0-9]"), "")),
        )
        val skills = skillLibrary(project)
        val activeKeys = {
            val shown = if (current === project) _state.value else project.ui
            shown.activeSkills.toSet()
        }
        val switchOn = { name: String, scope: String -> switchSkill(project, name, scope, enable = true) }
        val switchOff = { name: String, scope: String -> switchSkill(project, name, scope, enable = false) }
        tools += listOf(
            ListSkillsTool(skills, activeKeys),
            ReadSkillTool(skills),
            UseSkillTool(skills) { name, scope, enable -> switchSkill(project, name, scope, enable) },
            SaveSkillTool(skills, switchOn),
            AppendSkillTool(skills, switchOn),
            DeleteSkillTool(skills, switchOff),
            RememberTool(ws.root),
            com.hvkeyn.ceditneuro.tools.HarnessRrsiTool(ws.root),
            ResearchLogTool(ws),
            com.hvkeyn.ceditneuro.tools.HealthLogTool(ws),
            com.hvkeyn.ceditneuro.tools.HealthPanelTool(ws),
            com.hvkeyn.ceditneuro.tools.HealthTrendTool(ws),
            com.hvkeyn.ceditneuro.tools.HealthIndexTool(ws),
            com.hvkeyn.ceditneuro.tools.FindSkillsTool(agentNet) { settingsStore.current.networkEnabled },
            com.hvkeyn.ceditneuro.tools.ReviewSkillTool(skills, agentNet) { settingsStore.current.networkEnabled },
            com.hvkeyn.ceditneuro.tools.ScanSkillTool(skills),
            ResearchReportTool(ws),
            ResearchFigureTool(ws),
            com.hvkeyn.ceditneuro.tools.ResearchPlotTool(ws),
            com.hvkeyn.ceditneuro.tools.ResearchRunTool(ws),
            com.hvkeyn.ceditneuro.tools.PaperTextTool(appContext, ws),
            com.hvkeyn.ceditneuro.tools.LearnTool(ws),
            com.hvkeyn.ceditneuro.tools.CrewTool(ws, { linkName }) { beacon.relay("CREW $it") },
            com.hvkeyn.ceditneuro.tools.VideoBriefTool(agentNet) { settingsStore.current.networkEnabled },
            com.hvkeyn.ceditneuro.tools.CalculateTool(),
            com.hvkeyn.ceditneuro.tools.ChartTool(),
            com.hvkeyn.ceditneuro.tools.LayoutTool(),
            com.hvkeyn.ceditneuro.tools.DesignSystemTool(),
            com.hvkeyn.ceditneuro.tools.StageReviewTool(ws),
            com.hvkeyn.ceditneuro.tools.PocketModelTool(appContext),
            com.hvkeyn.ceditneuro.tools.NetworkCardTool(),
            com.hvkeyn.ceditneuro.tools.AsciiArtTool(),
            com.hvkeyn.ceditneuro.tools.VisualCardTool(),
            com.hvkeyn.ceditneuro.tools.ArchifyTool(ws),
            com.hvkeyn.ceditneuro.tools.VisualStudioTool(ws),
            com.hvkeyn.ceditneuro.tools.ListModelsTool(
                current = { settingsStore.current },
                replace = { settingsStore.replace(it) },
            ),
            com.hvkeyn.ceditneuro.tools.ReferenceTool(agentNet) { settingsStore.current.networkEnabled },
            com.hvkeyn.ceditneuro.tools.CaptureDumpTool(appContext, ws),
            com.hvkeyn.ceditneuro.tools.DebugCaseTool(ws),
            com.hvkeyn.ceditneuro.tools.ReadDumpTool(ws),
            com.hvkeyn.ceditneuro.tools.NetAuditTool(appContext) { settingsStore.current.networkEnabled },
            com.hvkeyn.ceditneuro.tools.DeviceStatusTool(appContext),
            com.hvkeyn.ceditneuro.tools.ListAppsTool(appContext),
            com.hvkeyn.ceditneuro.tools.OpenSettingsTool(appContext),
            com.hvkeyn.ceditneuro.tools.ClipboardTool(appContext),
            com.hvkeyn.ceditneuro.tools.OpenFileTool(appContext, ws),
            com.hvkeyn.ceditneuro.tools.EditVideoTool(ws),
            DownloadVideoTool(
                workspace = ws,
                engine = videoEngine,
                networkAllowed = { settingsStore.current.networkEnabled },
                installPython = { installPythonRuntime() },
                onProgress = { progress -> noteVideoProgress(project, progress) },
                onSaved = { path ->
                    viewModelScope.launch(Dispatchers.Main) {
                        if (project.epoch.get() == epochAtBuild) {
                            refreshProjectTree(project, path)
                            if (current === project) openFile(path)
                        }
                    }
                },
            ),
            com.hvkeyn.ceditneuro.tools.CompressMediaTool(ws),
            com.hvkeyn.ceditneuro.tools.ReaVideoTool(ws),
            com.hvkeyn.ceditneuro.tools.RenderVideoTool(ws) { path ->
                if (project.epoch.get() != epochAtBuild) return@RenderVideoTool
                refreshProjectTree(project, path)
                if (current === project) openFile(path)
            },
            com.hvkeyn.ceditneuro.tools.SoundEffectTool(appContext, ws) { path ->
                if (project.epoch.get() == epochAtBuild) refreshProjectTree(project, path)
            },
            com.hvkeyn.ceditneuro.tools.MakeMusicTool(ws) { path ->
                if (project.epoch.get() == epochAtBuild) refreshProjectTree(project, path)
            },
            com.hvkeyn.ceditneuro.tools.VoiceoverTool(appContext, ws) { path ->
                if (project.epoch.get() == epochAtBuild) refreshProjectTree(project, path)
            },
            com.hvkeyn.ceditneuro.tools.WebSearchTool(agentNet, { settingsStore.current.networkEnabled }),
            SearchSessionsTool {
                val saved = library.load(ws.root.canonicalPath)
                val shown = if (current === project) _state.value else project.ui
                saved.copy(
                    chat = shown.chat.takeLast(MAX_STORED_CHAT).map { entry ->
                        StoredChat(entry.id, entry.role.name, entry.text, entry.toolName)
                    },
                    conversation = project.conversation.toList(),
                    shell = shown.shellLines.filterNot { it.running }.takeLast(MAX_STORED_SHELL).map { line ->
                        StoredShell(line.id, line.command, line.output)
                    },
                )
            },
        )

        val remote = activeRemote()
        val remoteSummary = if (remote == null) {
            "No remote is connected yet. When the user gives a host, login, and password, call remote_connect."
        } else {
            "A remote is already connected: ${remote.protocol}://${remote.username}@${remote.host}:${remote.port}, " +
                "start path ${remote.startPath}." +
                remote.webUrl.takeIf { it.isNotBlank() }?.let { " Site URL: $it." }.orEmpty() +
                " Call remote_connect again if the user gives a different server."
        }

        val helperToolNames = setOf(
            "list_dir", "read_file", "grep", "glob", "git_status", "git_diff",
            "list_skills", "read_skill", "search_sessions", "calculate",
            "web_search", "browse_page", "video_brief", "read_dump", "net_audit",
            "find_skills", "review_skill", "device_status", "list_apps",
        )
        val helperTools = tools.filter { it.name in helperToolNames }
        val helperRegistry = ToolRegistry(helperTools)
        val helperSession = ToolSession(setOf("study", "remote")).apply {
            present = helperTools.map { it.name }.toSet()
        }
        val helperNames = helperTools.joinToString(", ") { it.name }
        tools += TeamTool(ws.root, { request ->
            val helper = AgentLoop(
                backend = backend,
                toolRegistry = helperRegistry,
                toolSession = helperSession,
                systemPrompt = teamRolePrompt(request.role),
                setupPrompt = teamSetupPrompt(request, ws.root.absolutePath, helperNames),
                onUsage = { usage -> recordUsage(project, usage, request.role) },
                maxToolRounds = 12,
                maxAutoBatches = 1,
            )
            val report = StringBuilder()
            helper.run(emptyList(), request.question).collect { event ->
                when (event) {
                    is AgentEvent.AssistantText -> report.append(event.text)
                    is AgentEvent.Failed -> report.append("\nHelper error: ").append(event.message)
                    else -> Unit
                }
            }
            report.toString().trim().ifBlank { "No report." }
        }, { settingsStore.current.teamEnabled }) { update ->
            if (project.epoch.get() == epochAtBuild) {
                viewModelScope.launch(Dispatchers.Main) { applyTeam(project, update) }
            }
        }

        toolSession.present = tools.map { it.name }.toSet()
        val localModel = settingsStore.current.model.name == "mnn-pocket"
        return AgentLoop(
            backend = backend,
            toolRegistry = ToolRegistry(tools),
            toolSession = toolSession,
            systemPrompt = if (localModel) localModelPrompt(ws.root.absolutePath) else buildSystemPrompt(),
            peerFeed = ::takePeerFeed,
            onUsage = { usage -> recordUsage(project, usage, "main") },
            setupPrompt = if (localModel) {
                "Project root: ${ws.root.absolutePath}\nThis local model has no tools. Answer in the user's language, be concise, and say when a task needs the cloud model."
            } else buildSetupPrompt(
                projectRoot = ws.root.absolutePath,
                toolchainBin = deviceShell.toolchainBin.absolutePath,
                remoteSummary = remoteSummary,
                workFocus = settingsStore.current.workFocus,
                accessLine = accessLine(),
                storageLine = StoragePaths.describe(),
                loadedGroups = loadedGroups,
                projectRules = buildString {
                    val rules = readProjectRules(ws.root)
                    if (rules.isNotBlank()) append(rules)
                    val names = ws.root.list()?.filter { it != ".ceditneuro" }.orEmpty()
                    if (names.isEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append("This project folder is empty. Do not treat it as the user's notes. ")
                        append("Ask which folder to open, or use an absolute path the user already gave.")
                    }
                },
                goal = goal,
                memory = ProjectMemory.read(ws.root),
                skillCatalog = skills.catalog(),
                activeSkills = activeSkillTexts(project, skills),
                teamEnabled = settingsStore.current.teamEnabled,
            ),
        )
    }

    private fun localModelPrompt(projectRoot: String): String =
        "You are CEdiNeuro's local assistant running on this Android phone. " +
            "Project: $projectRoot. Answer in the user's language. Be concise: the context is 8K tokens. " +
            "You have no tools, no file access, no vision, and no web access in this local mode. " +
            "Do not claim you read or changed a file. For a task that needs files, tools, or current facts, say that the cloud model is required. " +
            "Do not invent numbers, paths, or sources."

    private fun appendShellLine(project: LiveProject, command: String, rendered: String) {
        editProject(project) {
            it.copy(
                shellLines = it.shellLines + ShellLine(nextId(project), command, rendered),
            )
        }
        schedulePersist(project)
    }

    private fun rememberFinishedCommand(
        rootPath: String,
        command: String,
        rendered: String,
        id: Long? = null,
    ) {
        val existing = library.load(rootPath)
        val lineId = id ?: (existing.nextId + 1)
        library.updateSession(
            rootPath,
            existing.copy(
                shell = (existing.shell + StoredShell(lineId, command, rendered)).takeLast(MAX_STORED_SHELL),
                nextId = maxOf(existing.nextId, lineId),
            ),
        )
    }

    private fun snapshotSession(project: LiveProject): StoredSession {
        val shown = if (current === project) _state.value else project.ui
        return StoredSession(
            chat = shown.chat.takeLast(MAX_STORED_CHAT).map { entry ->
                StoredChat(
                    id = entry.id,
                    role = entry.role.name,
                    text = entry.text.take(MAX_STORED_CHAT_TEXT),
                    toolName = entry.toolName,
                )
            },
            conversation = ToolTranscript.trim(project.conversation.toList(), MAX_STORED_CONVERSATION).map { message ->
                val text = message.content
                if (message.role == "tool" && text != null && text.length > MAX_STORED_TOOL_CHARS) {
                    message.copy(content = text.take(MAX_STORED_TOOL_CHARS) + "\n[older tool output trimmed for storage]")
                } else message
            },
            shell = shown.shellLines.filterNot { it.running }.takeLast(MAX_STORED_SHELL).map { line ->
                StoredShell(id = line.id, command = line.command, output = line.output)
            },
            nextId = project.idGenerator.get(),
            activeSkills = shown.activeSkills,
        )
    }

    private fun schedulePersist(project: LiveProject) {
        project.persistJob?.cancel()
        project.persistJob = viewModelScope.launch {
            delay(400)
            persistNow(project)
        }
    }

    private fun persistNow(project: LiveProject) {
        val root = project.workspace.root.canonicalPath
        val session = snapshotSession(project)
        val index = chatThreads.load(root)
        chatThreads.save(root, index.copy(
            activeId = project.threadId,
            threads = index.threads.map {
                if (it.id == project.threadId) it.copy(title = project.threadTitle, icon = project.threadIcon, session = session) else it
            },
        ))
        if (root in library.roots()) library.updateSession(root, session)
        else library.save(root, session)
    }

    private fun threadKey(root: String, id: String): String = "$root\u0000$id"

    private fun threadProject(root: String, id: String): LiveProject? = projects[threadKey(root, id)]

    private fun projectsForRoot(root: String): List<LiveProject> =
        projects.values.filter { it.workspace.root.canonicalPath == root }

    private fun threadInfo(index: com.hvkeyn.ceditneuro.data.StoredThreadIndex): List<ChatThreadInfo> =
        index.threads.map { ChatThreadInfo(it.id, it.title, it.icon, it.archived) }

    private fun nextId(project: LiveProject): Long = project.idGenerator.incrementAndGet()

    fun agentDoctorReport(): String {
        val (_, saved) = library.snapshot()
        val merged = saved.toMutableMap()
        projects.forEach { (root, project) ->
            val session = merged[root] ?: com.hvkeyn.ceditneuro.data.StoredSession()
            merged[root] = session.copy(conversation = project.conversation.toList())
        }
        return AgentDoctor.report(merged).also { _ ->
            val root = _state.value.projectRoot
            if (root != null) {
                HarnessBook(File(root)).noteDoctor(AgentDoctor.measure(merged))
            }
        }
    }

    private fun showMessage(text: String) {
        _state.update { it.copy(message = text) }
    }

    private fun readProjectRules(root: File): String {
        val file = File(root, "AGENTS.md")
        if (!file.isFile || file.length() > 64_000L) return ""
        return runCatching { file.readText(Charsets.UTF_8).trim().take(6_000) }.getOrDefault("")
    }

    /** Opens the book, document, or page a chat link points at. */
    fun openChatLink(raw: String) {
        val target = com.hvkeyn.ceditneuro.ui.chat.ChatLinks.target(raw) ?: return
        if (com.hvkeyn.ceditneuro.ui.chat.ChatLinks.isWeb(target)) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(intent) }
                .onFailure { showMessage("No app on this phone can open that link.") }
            return
        }
        val ws = workspace ?: run {
            showMessage("Open a project folder first.")
            return
        }
        val file = com.hvkeyn.ceditneuro.ui.chat.ChatLinks.file(ws.root.absolutePath, target)
            ?: runCatching { ws.resolve(target) }.getOrNull()?.takeIf { it.isFile }
        if (file == null || !file.isFile) {
            showMessage("That file is not in this project.")
            return
        }
        val path = ws.relativize(file)
        val name = file.name
        when {
            com.hvkeyn.ceditneuro.reader.BookText.supports(name) -> openReader(path)
            name.endsWith(".pdf", ignoreCase = true) -> showExternal(file)
            else -> {
                _state.update { it.copy(chatVisible = false, readerInFront = false) }
                openFile(path)
            }
        }
    }

    private fun showExternal(file: java.io.File) {
        val uri = runCatching {
            FileProvider.getUriForFile(appContext, appContext.packageName + ".files", file)
        }.getOrElse {
            showMessage("That file cannot be opened from here.")
            return
        }
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(intent) }
            .onFailure { showMessage("No app on this phone can open that file.") }
    }

    private fun watchNetwork() {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        fun publish() = applyNetwork(manager, announce = false)
        networkWasUp = networkIsUp(manager)
        publish()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = publish()
            override fun onLost(network: Network) = publish()
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = publish()
        }
        networkCallback = callback
        runCatching { manager.registerDefaultNetworkCallback(callback) }
    }

    /** The radio can stay "validated" through a blip, so the callback never fires when the link returns. */
    fun recheckNetwork() {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        applyNetwork(manager, announce = true)
    }

    private fun applyNetwork(manager: ConnectivityManager, announce: Boolean) {
        val up = networkIsUp(manager)
        networkWasUp = up
        if (up) linkDown = false
        val online = up && !linkDown
        if (_state.value.online != online) _state.update { it.copy(online = online) }
        if (online && pendingDownloads.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.Main) { flushPendingDownload() }
        }
        if (online) {
            linkWatch?.cancel()
        } else {
            armLinkWatch()
            if (announce) showMessage("Still no connection.")
        }
    }

    private fun armLinkWatch() {
        if (linkWatch?.isActive == true) return
        linkWatch = viewModelScope.launch {
            repeat(45) {
                delay(4_000)
                val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return@launch
                applyNetwork(manager, announce = false)
                if (_state.value.online) return@launch
            }
        }
    }

    private fun noteLinkDown() {
        linkDown = true
        if (_state.value.online) _state.update { it.copy(online = false) }
        armLinkWatch()
    }

    private fun networkIsUp(manager: ConnectivityManager): Boolean {
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    override fun onCleared() {
        ExtensionBridge.stop()
        linkWatch?.cancel()
        networkCallback?.let { callback ->
            val manager = appContext.getSystemService(ConnectivityManager::class.java)
            runCatching { manager?.unregisterNetworkCallback(callback) }
        }
        current?.let { project -> project.ui = projectSlice(_state.value) }
        projects.values.forEach { project ->
            project.persistJob?.cancel()
            persistNow(project)
        }
        runCatching { flushProfile() }
        super.onCleared()
    }

    companion object {
        private val FOCUS_KEYS = listOf(
            "path", "command", "url", "host", "cwd", "query", "pattern",
            "local_path", "remote_path", "from", "to", "name", "source", "dest",
        )
        private val PASSWORD_FIELD = Regex(""""password"\s*:\s*"(?:\\.|[^"\\])*"""")
        private val URL_PASSWORD = Regex("""((?:sftp|ftps|ftp|ssh)://[^:/\s"]+):([^@"\s]+)@""")
        private const val SHIZUKU_REQUEST = 31
        private const val MAX_STORED_CHAT = 400
        private const val MAX_STORED_SHELL = 200
        private const val MAX_STORED_CONVERSATION = 80
        private val VIDEO_QUALITIES = setOf("best", "1080", "720", "480", "360", "worst", "audio")

        fun factory(context: Context, settingsStore: SettingsStore): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            val scope = (appContext as CEditNeuroApp).agentScope
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    WorkspaceViewModel(appContext, settingsStore, scope) as T
            }
        }
    }
}


private const val MAX_QUICK_FILES = 2_000
private const val QUICK_SCAN_TTL_MS = 1_500L
private const val PROFILE_MIN_INTERVAL_MS = 5_000L
private const val MAX_STORED_TOOL_CHARS = 12_000
private const val MAX_STORED_CHAT_TEXT = 24_000

private val QUICK_OPEN_BINARY = setOf(
    "ttf", "otf", "woff", "woff2", "wav", "mp3", "ogg", "m4a", "flac",
    "zip", "jar", "apk", "so", "class", "dex", "a", "o", "pyc",
)
