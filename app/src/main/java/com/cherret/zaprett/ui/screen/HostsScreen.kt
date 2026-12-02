package com.cherret.zaprett.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cherret.zaprett.R
import com.cherret.zaprett.data.ListType
import com.cherret.zaprett.ui.component.GenerateManifestDialog
import com.cherret.zaprett.ui.component.ListSwitchItem
import com.cherret.zaprett.ui.viewmodel.HostsViewModel
import com.cherret.zaprett.utils.getHostListMode
import com.cherret.zaprett.utils.getManifestsPath
import com.cherret.zaprett.utils.getZaprettPath

@Composable
fun HostsScreen(navController: NavController, viewModel: HostsViewModel = viewModel()) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.listUiState.collectAsState()
    val showPermissionDialog by viewModel.showNoPermissionDialog.collectAsState()
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val path = when (getHostListMode(prefs)) {
                ListType.whitelist -> getZaprettPath().resolve("files/lists/include")
                ListType.blacklist -> getZaprettPath().resolve("files/lists/exclude")
            }
            viewModel.prepareImport(context, path, uri)
        }
    }
    val showGenerateManifestDialog by viewModel.showGenerateManifestDialog.collectAsState()
    val pendingName by viewModel.pendingFileName.collectAsState()
    val pendingUri by viewModel.pendingFileUri.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    if (!state.error.isNullOrEmpty()) {
        AlertDialog(
            onDismissRequest = {
                viewModel.clearError()
            },
            title = { Text(stringResource(R.string.error_text)) },
            text = {
                Text(stringResource(R.string.error_unknown))
            },
            dismissButton = {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip: ClipData = ClipData.newPlainText("Error log", state.error)
                    clipboard.setPrimaryClip(clip)
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S) {
                        Toast.makeText(context, context.getString(R.string.log_copied), Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(stringResource(R.string.btn_copy_log))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearError()
                }) {
                    Text(stringResource(R.string.btn_continue))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.title_hosts),
                        fontSize = 40.sp,
                        fontFamily = FontFamily(Font(R.font.unbounded, FontWeight.Normal))
                    )
                },
                windowInsets = WindowInsets(0)
            )
        },
        content = { paddingValues ->
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = {
                    viewModel.refresh()
                },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        top = paddingValues.calculateTopPadding(),
                        bottom = paddingValues.calculateBottomPadding() + 80.dp
                    ),
                    modifier = Modifier.navigationBarsPadding().fillMaxSize()
                ) {
                    item {
                        ListTypeChoose(viewModel, prefs)
                    }
                    when {
                        state.items.isEmpty() -> {
                            item {
                                Box(
                                    modifier = Modifier.fillParentMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        stringResource(R.string.empty_list),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        else -> {
                            items(state.items) { item ->
                                ListSwitchItem (
                                    item = item.data,
                                    isChecked = item.isChecked,
                                    isUsing = item.isUsing,
                                    onCheckedChange = { isChecked ->
                                        viewModel.onCheckedChange(item, isChecked, snackbarHostState, scope)
                                    },
                                    onDeleteClick = {
                                        viewModel.deleteItem(item, snackbarHostState, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingMenu(navController, filePickerLauncher)
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    )
    if (showPermissionDialog) {
        AlertDialog(
            title = { Text(text = stringResource(R.string.error_no_storage_title)) },
            text = { Text(text = stringResource(R.string.no_storage_permission_message)) },
            onDismissRequest = {
                viewModel.hideNoPermissionDialog()
                navController.popBackStack()
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.hideNoPermissionDialog()
                    navController.popBackStack()
                }) {
                    Text(stringResource(R.string.btn_continue))
                }
            }
        )
    }
    if (showGenerateManifestDialog && pendingName != null && pendingUri != null) {
        GenerateManifestDialog(
            path = pendingName!!,
            onConfirm = { manifest ->
                val manifestPath = when (getHostListMode(prefs)) {
                    ListType.whitelist -> getManifestsPath().resolve("lists/include")
                    ListType.blacklist -> getManifestsPath().resolve("lists/exclude")
                }
            viewModel.import(context, manifestPath, manifest)
        }, onDismiss = {viewModel.cancelImport() })
    }
}

@Composable
private fun FloatingMenu(
    navController: NavController,
    launcher: ActivityResultLauncher<Array<String>>
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FloatingActionButton(
            modifier = Modifier.size(80.dp),
            onClick = { expanded = !expanded }
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.btn_add_host)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.btn_download_host)) },
                onClick = {
                    expanded = false
                    navController.navigate("repo?source=hosts") {
                        launchSingleTop = true
                    }
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = stringResource(R.string.btn_download_host)
                    )
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.btn_add_host)) },
                onClick = {
                    expanded = false
                    addHost(launcher)
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.UploadFile,
                        contentDescription = stringResource(R.string.btn_add_host)
                    )
                }
            )
        }
    }
}


@Composable
fun ListTypeChoose(viewModel: HostsViewModel, prefs : SharedPreferences) {
    val listType = remember { mutableStateOf(getHostListMode(prefs))}
    val options = listOf(stringResource(R.string.title_whitelist), stringResource(R.string.title_blacklist))
    val selectedIndex = if (listType.value == ListType.whitelist) 0 else 1

    SingleChoiceSegmentedButtonRow (
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        options.forEachIndexed { index, label ->
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = options.size
                ),
                onClick = {
                    listType.value = if (index == 0) ListType.whitelist else ListType.blacklist
                    viewModel.setListType(listType.value)
                          },
                selected = index == selectedIndex,
                label = {
                    Text(
                        label
                    )
                }
            )
        }
    }
}
private fun addHost(launcher: ActivityResultLauncher<Array<String>>) {
    launcher.launch(arrayOf("text/plain"))
}