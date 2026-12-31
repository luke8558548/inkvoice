package com.inkvoice.reader

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inkvoice.reader.ui.InkVoiceViewModel
import com.inkvoice.reader.ui.LibraryScreen
import com.inkvoice.reader.ui.ReaderScreen
import com.inkvoice.reader.ui.SettingsSheet
import com.inkvoice.reader.ui.theme.InkVoiceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: InkVoiceViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            // Request notification permission on Android 13+ for lock-screen media controls
            val notifPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            // Native Samsung / Android Storage Access Framework document picker for EPUB & TXT
            val docPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    vm.importDocument(uri)
                }
            }

            // Native folder picker for the 3rd "My Folder" tab
            val folderPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                if (treeUri != null) {
                    vm.linkFolder(treeUri)
                }
            }

            InkVoiceTheme(readerTheme = state.settings.readerTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (state.activeBook == null) {
                        LibraryScreen(
                            state = state,
                            onImportBook = {
                                docPicker.launch(
                                    arrayOf(
                                        "application/epub+zip",
                                        "application/pdf",
                                        "text/plain",
                                        "application/octet-stream"
                                    )
                                )
                            },
                            onOpenBook = { vm.openBook(it) },
                            onDeleteBook = { vm.deleteBook(it) },
                            onOpenSettings = { vm.setShowSettings(true) },
                            onToggleDayNight = { vm.toggleDayNightMode() },
                            onLoadCatalog = { vm.loadFreeCatalog(it) },
                            onDownloadCatalogBook = { vm.downloadCatalogBook(it) },
                            onPickFolder = { folderPicker.launch(null) },
                            onRefreshFolder = { vm.refreshLinkedFolder() },
                            onImportFolderBook = { uriStr -> vm.importDocument(android.net.Uri.parse(uriStr)) }
                        )
                    } else {
                        ReaderScreen(
                            state = state,
                            viewModel = vm
                        )
                    }

                    if (state.showSettings) {
                        SettingsSheet(
                            settings = state.settings,
                            onDismiss = { vm.setShowSettings(false) },
                            onSave = { vm.updateSettings(it) }
                        )
                    }
                }
            }
        }
    }
}
