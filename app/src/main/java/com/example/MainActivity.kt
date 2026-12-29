package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.CurrencyOption
import com.example.data.GeometryType
import com.example.data.Project
import com.example.ui.DataUiState
import com.example.ui.StudioViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.QuotationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.SurfacesScreen
import com.example.ui.screens.ThreeDViewScreen
import com.example.ui.theme.SmartViewProTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class StudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    QUOTE("Quote", Icons.Filled.Calculate, Icons.Outlined.Calculate),
    SURFACES("Surfaces", Icons.Filled.Layers, Icons.Outlined.Layers),
    STUDIO("Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    VIEW_3D("3D View", Icons.Filled.ViewInAr, Icons.Outlined.ViewInAr),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Required BEFORE any Compose UI, ViewModel, or Firebase call
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SmartViewProTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            SmartViewStudioShell(
                currentUserId = uid,
                userEmail = currentUser?.email.orEmpty(),
                userName = currentUser?.displayName.orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartViewStudioShell(
    currentUserId: String,
    userEmail: String,
    userName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val vm: StudioViewModel = viewModel(
        key = currentUserId,
        factory = StudioViewModel.provideFactory(context)
    )

    val projectsState by vm.projectsState.collectAsStateWithLifecycle()
    val activeProject by vm.activeProject.collectAsStateWithLifecycle()
    val projectBuildings by vm.projectBuildings.collectAsStateWithLifecycle()
    val activeBuilding by vm.activeBuilding.collectAsStateWithLifecycle()
    val activeSurfaces by vm.activeSurfaces.collectAsStateWithLifecycle()
    val activeDesigns by vm.activeDesigns.collectAsStateWithLifecycle()
    val activeQuotations by vm.activeQuotations.collectAsStateWithLifecycle()
    val diagnosticsState by vm.diagnosticsState.collectAsStateWithLifecycle()
    val quoteDraft by vm.quoteDraft.collectAsStateWithLifecycle()
    val liveCalc by vm.liveCalculation.collectAsStateWithLifecycle()
    val preparedImage by vm.preparedImage.collectAsStateWithLifecycle()
    val generatedBitmap by vm.generatedPreviewBitmap.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val feedback by vm.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableStateOf(StudioTab.QUOTE) }
    var showProjectMenu by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showNewBuildingDialog by remember { mutableStateOf(false) }

    val projects = (projectsState as? DataUiState.Success)?.data.orEmpty()
    val diagnostics = (diagnosticsState as? DataUiState.Success)?.data.orEmpty()
    val selectedDesign = remember(activeDesigns, activeBuilding, quoteDraft.selectedDesignId) {
        activeDesigns.firstOrNull { it.id == quoteDraft.selectedDesignId }
            ?: activeDesigns.firstOrNull { it.id == activeBuilding?.preferredDesignId }
            ?: activeDesigns.firstOrNull { it.selected }
            ?: activeDesigns.firstOrNull()
    }

    LaunchedEffect(Unit) {
        vm.prepareSampleBuildingPhoto(context)
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    if (activeTab != StudioTab.QUOTE) {
        BackHandler { activeTab = StudioTab.QUOTE }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Box {
                        Column(
                            modifier = Modifier
                                .clickable { showProjectMenu = true }
                                .testTag("project_switcher_button")
                        ) {
                            Text(
                                text = "SMARTVIEW PRO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeProject?.name ?: "Select Project",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    Icons.Outlined.ExpandMore,
                                    contentDescription = "Switch project",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showProjectMenu,
                            onDismissRequest = { showProjectMenu = false }
                        ) {
                            projects.forEach { p ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(p.name, fontWeight = FontWeight.SemiBold)
                                            Text(p.referenceCode, style = MaterialTheme.typography.labelSmall)
                                        }
                                    },
                                    onClick = {
                                        vm.selectProject(p.id)
                                        showProjectMenu = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("+ New Project") },
                                onClick = {
                                    showProjectMenu = false
                                    showNewProjectDialog = true
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                StudioTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
                when (activeTab) {
                    StudioTab.QUOTE -> QuotationScreen(
                        project = activeProject,
                        building = activeBuilding,
                        selectedDesign = selectedDesign,
                        generatedBitmap = generatedBitmap,
                        quoteDraft = quoteDraft,
                        calculation = liveCalc,
                        savedQuotations = activeQuotations,
                        isBusy = isBusy,
                        onLoadSampleProject = { vm.seedSector4Project() },
                        onOpenNewProject = { showNewProjectDialog = true },
                        onUpdateDraft = vm::updateQuoteDraft,
                        onSaveQuotation = vm::saveCurrentQuotation,
                        onApproveQuotation = vm::approveCurrentQuotation,
                        onReviseQuotation = vm::reviseApprovedQuotation,
                        onLoadQuotation = vm::loadQuotationIntoDraft,
                        onNewDraft = vm::startNewQuoteDraft,
                        onDeleteQuotation = vm::deleteQuotation,
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )

                    StudioTab.SURFACES -> SurfacesScreen(
                        project = activeProject,
                        building = activeBuilding,
                        surfaces = activeSurfaces,
                        calculation = liveCalc,
                        currency = CurrencyOption.fromRaw(quoteDraft.currency),
                        isBusy = isBusy,
                        onLoadSampleProject = { vm.seedSector4Project() },
                        onOpenNewProject = { showNewProjectDialog = true },
                        onSaveSurface = vm::saveSurface,
                        onDeleteSurface = vm::deleteSurface
                    )

                    StudioTab.STUDIO -> StudioScreen(
                        project = activeProject,
                        building = activeBuilding,
                        buildings = projectBuildings,
                        surfaces = activeSurfaces,
                        designs = activeDesigns,
                        preparedImage = preparedImage,
                        generatedBitmap = generatedBitmap,
                        aiState = aiState,
                        isBusy = isBusy,
                        onLoadSampleProject = { vm.seedSector4Project() },
                        onOpenNewProject = { showNewProjectDialog = true },
                        onOpenNewBuilding = { showNewBuildingDialog = true },
                        onSelectBuilding = vm::selectBuilding,
                        onPhotoPicked = { uri, label -> vm.preparePhotoFromUri(context, uri, label) },
                        onGenerateDesign = { cat, custom, renderImg ->
                            vm.generateDesignProposal(context, cat, custom, renderImg)
                        },
                        onClearAiState = vm::clearAiState,
                        onToggleFavorite = vm::toggleFavoriteDesign,
                        onSelectDesignForQuote = { d ->
                            vm.selectPreferredDesign(d)
                        },
                        onApplyPaletteToSurfaces = vm::applyDesignPaletteToSurfaces,
                        onApplyClientPalette = { name, primary, secondary, accent ->
                            vm.applyClientPalette(context, name, primary, secondary, accent)
                        },
                        onDeleteDesign = vm::deleteDesign
                    )

                    StudioTab.VIEW_3D -> ThreeDViewScreen(
                        project = activeProject,
                        building = activeBuilding,
                        surfaces = activeSurfaces,
                        isBusy = isBusy,
                        onLoadSampleProject = { vm.seedSector4Project() },
                        onOpenNewProject = { showNewProjectDialog = true },
                        onUpdateGeometryType = vm::updateBuildingGeometryType
                    )

                    StudioTab.SETTINGS -> SettingsScreen(
                        userEmail = userEmail,
                        userName = userName,
                        providers = providers,
                        diagnostics = diagnostics,
                        onSignOut = {
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { name, client, company, address, ref ->
                vm.createProject(name, client, company, address, ref)
                showNewProjectDialog = false
            }
        )
    }

    if (showNewBuildingDialog) {
        NewBuildingDialog(
            onDismiss = { showNewBuildingDialog = false },
            onCreate = { name, desc, geo ->
                vm.createBuilding(name, desc, geo)
                showNewBuildingDialog = false
            }
        )
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var ref by remember { mutableStateOf("WGV-2026-") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create SmartView Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = company,
                    onValueChange = { company = it },
                    label = { Text("Client company") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = client,
                    onValueChange = { client = it },
                    label = { Text("Contact person") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Site address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it },
                    label = { Text("Reference code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, client, company, address, ref) },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NewBuildingDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, GeometryType) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var geoType by remember { mutableStateOf(GeometryType.AI_CONCEPT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Building Structure") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Building name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Geometry Basis", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeometryType.entries.forEach { gt ->
                        FilterChip(
                            selected = geoType == gt,
                            onClick = { geoType = gt },
                            label = { Text(gt.badge.split(" ").first(), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, desc, geoType) },
                enabled = name.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
