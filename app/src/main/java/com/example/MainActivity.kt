package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.theme.SosOpsTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            SosOpsTheme {
                val viewModel: LauncherViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val documentPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    viewModel.onDocumentSelected(uri)
                }

                LauncherScreen(
                    uiState = uiState,
                    onImportClick = {
                        documentPickerLauncher.launch(arrayOf("*/*"))
                    },
                    onStartGameClick = viewModel::onStartGameClicked,
                    onInspectArchiveClick = viewModel::openArchiveSheet,
                    onRescanArchiveClick = viewModel::rescanActivePackage,
                    onClearPackageClick = viewModel::clearPackage,
                    onOpenRuntimeInfoClick = viewModel::openRuntimeSheet,
                    onDismissRuntimeSheet = viewModel::dismissRuntimeSheet,
                    onDismissArchiveSheet = viewModel::dismissArchiveSheet,
                    onArchiveSearchQueryChanged = viewModel::onArchiveSearchQueryChanged
                )
            }
        }
    }
}
