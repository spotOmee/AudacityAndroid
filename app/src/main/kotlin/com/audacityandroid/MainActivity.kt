package com.audacityandroid

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.audacityandroid.model.AudacityTool
import com.audacityandroid.model.ExportAudioFormat
import com.audacityandroid.model.SampleFormatOption
import com.audacityandroid.model.paletteForTheme
import com.audacityandroid.prefs.PrefsCategory
import com.audacityandroid.state.ActiveDialog
import com.audacityandroid.state.AudacityStateStore
import com.audacityandroid.ui.*

class MainActivity : ComponentActivity() {

    private lateinit var store: AudacityStateStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableImmersiveDesktopWindow()

        store = AudacityStateStore(applicationContext)
        handleIncomingAudioIntent(intent)

        setContent {
            val palette = paletteForTheme(store.prefs.theme)
            var canvasWidthPx by remember { mutableFloatStateOf(900f) }
            var workspaceHeightDp by remember { mutableFloatStateOf(300f) }

            var pendingExportParams by remember {
                mutableStateOf<ExportParams?>(null)
            }

            val importAudioLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) store.importAudioFile(uri)
            }

            val importRawLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) store.activeDialog = ActiveDialog.ImportRaw(uri)
            }

            val openProjectLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) store.openProjectFromUri(uri)
            }

            val saveProjectLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/octet-stream")
            ) { uri ->
                if (uri != null) store.saveProjectToUri(uri, store.projectName)
            }

            val exportAudioLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("*/*")
            ) { uri ->
                val p = pendingExportParams
                if (uri != null && p != null) {
                    store.exportAudioFile(uri, p.format, p.sampleFormat, p.sampleRate, p.stereo, p.selectionOnly)
                }
                pendingExportParams = null
            }

            val recordPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    store.startRecording()
                } else {
                    store.statusMessage = "Microphone permission is required for recording."
                }
            }

            fun requestRecord() {
                if (store.isRecording) {
                    store.stopAllAudio()
                    return
                }
                val hasPerm = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    store.startRecording()
                } else {
                    recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.windowBg)
                    .onPreviewKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val ctrl = ev.isCtrlPressed
                        val shift = ev.isShiftPressed
                        when {
                            ev.key == Key.Spacebar -> { store.playOrStop(); true }
                            ctrl && ev.key == Key.Z -> { store.undo(); true }
                            ctrl && ev.key == Key.Y -> { store.redo(); true }
                            ctrl && ev.key == Key.X -> { store.cutSelection(); true }
                            ctrl && ev.key == Key.C -> { store.copySelection(); true }
                            ctrl && ev.key == Key.V -> { store.pasteAtCursor(); true }
                            ctrl && ev.key == Key.A && !shift -> { store.selectAll(); true }
                            ctrl && ev.key == Key.A && shift -> { store.selectNone(); true }
                            ctrl && ev.key == Key.P -> { store.activeDialog = ActiveDialog.Preferences(PrefsCategory.DEVICES); true }
                            ctrl && ev.key == Key.B -> { store.activeDialog = ActiveDialog.AddLabel(store.selectionStartSec, store.selectionEndSec); true }
                            ctrl && ev.key == Key.N && !shift -> { store.newProject(); true }
                            ctrl && ev.key == Key.One -> { store.zoomIn(); true }
                            ctrl && ev.key == Key.Two -> { store.zoomNormal(); true }
                            ctrl && ev.key == Key.Three -> { store.zoomOut(); true }
                            ctrl && ev.key == Key.F -> { store.fitToWidth(canvasWidthPx); true }
                            ctrl && ev.key == Key.R -> { store.lastEffectAction?.invoke(); true }
                            ev.key == Key.F1 -> { store.activeTool = AudacityTool.SELECTION; true }
                            ev.key == Key.F2 -> { store.activeTool = AudacityTool.ENVELOPE; true }
                            ev.key == Key.F3 -> { store.activeTool = AudacityTool.DRAW; true }
                            ev.key == Key.F4 -> { store.activeTool = AudacityTool.ZOOM; true }
                            ev.key == Key.F6 -> { store.activeTool = AudacityTool.MULTI_TOOL; true }
                            ev.key == Key.R && !ctrl -> { requestRecord(); true }
                            ev.key == Key.L && !ctrl -> { store.toggleLoop(); true }
                            ev.key == Key.P && !ctrl -> { store.togglePause(); true }
                            ev.key == Key.MoveHome -> { store.skipToStart(); true }
                            ev.key == Key.MoveEnd -> { store.skipToEnd(); true }
                            else -> false
                        }
                    }
            ) {
                AudacityMenuBar(
                    store = store,
                    palette = palette,
                    viewportWidthPx = canvasWidthPx,
                    availableTrackHeightDp = workspaceHeightDp,
                    onOpenAudioPicker = { importAudioLauncher.launch(arrayOf("audio/*")) },
                    onOpenRawPicker = { importRawLauncher.launch(arrayOf("*/*")) },
                    onOpenProjectPicker = { openProjectLauncher.launch(arrayOf("*/*")) },
                    onSaveProjectPicker = { saveProjectLauncher.launch("${store.projectName}.audproj") }
                )

                AudacityToolbarsDock(
                    store = store,
                    palette = palette,
                    viewportWidthPx = canvasWidthPx,
                    onRequestRecordPermission = { requestRecord() }
                )

                AudacityTrackWorkspace(
                    store = store,
                    palette = palette,
                    onCanvasWidthChanged = { canvasWidthPx = it },
                    modifier = Modifier
                        .weight(1f)
                        .onSizeChanged { sz ->
                            val density = resources.displayMetrics.density
                            workspaceHeightDp = sz.height / density
                        }
                )

                AudacityBottomDock(
                    store = store,
                    palette = palette
                )

                AudacityDialogsHost(
                    store = store,
                    palette = palette,
                    onLaunchExportFile = { format, sampleFormat, sampleRate, stereo, selectionOnly ->
                        pendingExportParams = ExportParams(format, sampleFormat, sampleRate, stereo, selectionOnly)
                        exportAudioLauncher.launch("${store.projectName}.${format.extension}")
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingAudioIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::store.isInitialized) {
            store.stopAllAudio()
        }
    }

    private fun handleIncomingAudioIntent(intent: Intent?) {
        val uri: Uri? = intent?.data
        if (uri != null && (intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_EDIT)) {
            store.importAudioFile(uri)
        }
    }

    private fun enableImmersiveDesktopWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

private data class ExportParams(
    val format: ExportAudioFormat,
    val sampleFormat: SampleFormatOption,
    val sampleRate: Int,
    val stereo: Boolean,
    val selectionOnly: Boolean
)
