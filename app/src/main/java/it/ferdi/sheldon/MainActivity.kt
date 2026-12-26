package it.ferdi.sheldon

import android.Manifest
import android.content.Intent
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import it.ferdi.sheldon.data.ImageCategory
import it.ferdi.sheldon.data.MediaItem
import it.ferdi.sheldon.ui.SheldonScreen
import it.ferdi.sheldon.ui.SheldonViewModel
import it.ferdi.sheldon.ui.theme.SheldonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SheldonTheme {
                SheldonApp()
            }
        }
    }
}

private data class MediaPermissionState(
    val hasAccess: Boolean,
    val hasFullAccess: Boolean
)

private sealed interface PendingSystemAction {
    data class Move(val items: List<MediaItem>, val folder: String) : PendingSystemAction
    data class Delete(val items: List<MediaItem>) : PendingSystemAction
}

@androidx.compose.runtime.Composable
private fun SheldonApp(viewModel: SheldonViewModel = viewModel()) {
    val context = LocalContext.current
    val state = viewModel.state
    var pendingAction by remember { mutableStateOf<PendingSystemAction?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val permission = readImagePermissionState(context)
        viewModel.updatePermission(permission.hasAccess, permission.hasFullAccess)
        if (permission.hasAccess) {
            viewModel.refresh(context, permission.hasFullAccess)
        }
    }

    val systemActionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingAction
        pendingAction = null
        if (result.resultCode == Activity.RESULT_OK && action != null) {
            when (action) {
                is PendingSystemAction.Move -> viewModel.moveImages(context, action.items, action.folder)
                is PendingSystemAction.Delete -> viewModel.refresh(context, state.hasFullAccess)
            }
        } else {
            viewModel.clearSelection()
        }
    }

    LaunchedEffect(Unit) {
        val permission = readImagePermissionState(context)
        viewModel.updatePermission(permission.hasAccess, permission.hasFullAccess)
        if (permission.hasAccess) {
            viewModel.refresh(context, permission.hasFullAccess)
        }
    }

    SheldonScreen(
        state = state,
        visibleItems = viewModel.visibleItems(),
        onRequestPermission = {
            permissionLauncher.launch(requiredImagePermissions())
        },
        onAnalyzeDuplicates = { viewModel.analyzeDuplicates(context) },
        onSemanticQueryChanged = viewModel::setSemanticQuery,
        onSemanticSearch = { viewModel.searchSemantically(context) },
        onRefresh = {
            val permission = readImagePermissionState(context)
            viewModel.updatePermission(permission.hasAccess, permission.hasFullAccess)
            if (permission.hasAccess) viewModel.refresh(context, permission.hasFullAccess)
        },
        onSearchChanged = viewModel::setSearch,
        onCategorySelected = viewModel::setCategory,
        onToggleSelection = viewModel::toggleSelection,
        onSelectAll = viewModel::selectVisible,
        onMoveRequest = { folder ->
            val selected = viewModel.selectedItems()
            if (selected.isNotEmpty()) {
                if (selected.size > 200) {
                    Toast.makeText(context, "Per volta puoi spostare al massimo 200 immagini.", Toast.LENGTH_LONG).show()
                } else {
                    val request = MediaStore.createWriteRequest(
                        context.contentResolver,
                        selected.map { it.uri }
                    )
                    pendingAction = PendingSystemAction.Move(selected, folder)
                    systemActionLauncher.launch(
                        IntentSenderRequest.Builder(request.intentSender).build()
                    )
                }
            }
        },
        onDeleteRequest = {
            val selected = viewModel.selectedItems()
            if (selected.isNotEmpty()) {
                if (selected.size > 200) {
                    Toast.makeText(context, "Per volta puoi eliminare al massimo 200 immagini.", Toast.LENGTH_LONG).show()
                } else {
                    val request = MediaStore.createDeleteRequest(
                        context.contentResolver,
                        selected.map { it.uri }
                    )
                    pendingAction = PendingSystemAction.Delete(selected)
                    systemActionLauncher.launch(
                        IntentSenderRequest.Builder(request.intentSender).build()
                    )
                }
            }
        },
        onCorrectCategory = { category -> viewModel.correctSelected(context, category) },
        onOpenChatGptLibrary = { openExternalPage(context, "https://chatgpt.com/library") },
        onOpenChatGptImages = { openExternalPage(context, "https://chatgpt.com/images/") },
        onOpenChatGptGuide = { openExternalPage(context, "https://help.openai.com/it-it/articles/11084440-images-in-chatgpt") },
        onClearSelection = viewModel::clearSelection
    )
}

private fun readImagePermissionState(context: android.content.Context): MediaPermissionState {
    return when {
        Build.VERSION.SDK_INT >= 34 -> {
            val full = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
            val selected = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
            MediaPermissionState(full || selected, full)
        }
        Build.VERSION.SDK_INT >= 33 -> {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
            MediaPermissionState(granted, granted)
        }
        else -> {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            MediaPermissionState(granted, granted)
        }
    }
}

private fun requiredImagePermissions(): Array<String> {
    return when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}


private fun openExternalPage(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "Impossibile aprire il collegamento.", Toast.LENGTH_LONG).show()
    }
}
