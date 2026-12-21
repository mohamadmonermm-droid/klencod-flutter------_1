package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ThemeMode
import com.example.data.WeldCategory
import com.example.ui.AiHubScreen
import com.example.ui.DashboardScreen
import com.example.ui.HeaderShieldIcon
import com.example.ui.OfflineStatusPill
import com.example.ui.RegisterSampleScreen
import com.example.ui.Routes
import com.example.ui.SampleDetailScreen
import com.example.ui.SamplesListScreen
import com.example.ui.SmartInspectScreen
import com.example.ui.ToolsScreen
import com.example.ui.UiFeedback
import com.example.ui.WeldInspectorViewModel
import com.example.ui.theme.WeldInspectorTheme

private data class BottomNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopLevelDestinations = listOf(
    BottomNavDestination(
        route = Routes.DASHBOARD,
        label = "الرئيسية",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    BottomNavDestination(
        route = Routes.SAMPLES,
        label = "العينات",
        selectedIcon = Icons.Filled.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy
    ),
    BottomNavDestination(
        route = Routes.INSPECT,
        label = "فحص ذكي",
        selectedIcon = Icons.Filled.DocumentScanner,
        unselectedIcon = Icons.Outlined.DocumentScanner
    ),
    BottomNavDestination(
        route = Routes.AI_HUB,
        label = "التدريب",
        selectedIcon = Icons.Filled.Memory,
        unselectedIcon = Icons.Outlined.Memory
    ),
    BottomNavDestination(
        route = Routes.TOOLS,
        label = "الأدوات",
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: WeldInspectorViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val useDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            WeldInspectorTheme(darkTheme = useDark) {
                WeldInspectorApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeldInspectorApp(viewModel: WeldInspectorViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    val allSamples by viewModel.allSamples.collectAsStateWithLifecycle()
    val filteredSamples by viewModel.filteredSamples.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val allModels by viewModel.allModels.collectAsStateWithLifecycle()
    val activeModel by viewModel.activeModel.collectAsStateWithLifecycle()
    val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val inspectionState by viewModel.inspectionState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val defaultInspectorName by viewModel.defaultInspectorName.collectAsStateWithLifecycle()
    val defaultVerificationSource by viewModel.defaultVerificationSource.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val prefillExt by viewModel.prefillExternalPath.collectAsStateWithLifecycle()
    val prefillInt by viewModel.prefillInternalPath.collectAsStateWithLifecycle()
    val prefillCat by viewModel.prefillCategory.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.feedback.collect { event ->
            val msg = when (event) {
                is UiFeedback.Success -> event.message
                is UiFeedback.Error -> event.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isTopLevel = TopLevelDestinations.any { it.route == currentRoute }
    val currentTitle = when (currentRoute) {
        Routes.DASHBOARD -> "فحص لحام الأسطوانات"
        Routes.SAMPLES -> "سجل العينات المرجعية"
        Routes.INSPECT -> "الفحص والتحليل الذكي"
        Routes.AI_HUB -> "الذكاء الاصطناعي والتدريب"
        Routes.TOOLS -> "البيانات والأدوات"
        else -> "فحص لحام الأسطوانات"
    }

    val referenceCount = remember(allSamples) {
        allSamples.count { it.isReferenceSample && it.category != WeldCategory.UNCERTAIN.code }
    }

    fun navigateToTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isTopLevel) {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 12.dp, end = 4.dp)) {
                                HeaderShieldIcon()
                            }
                        },
                        actions = {
                            if (currentRoute != Routes.DASHBOARD) {
                                Box(modifier = Modifier.padding(end = 12.dp)) {
                                    OfflineStatusPill()
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            },
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useNavRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                stats = stats,
                                activeModel = activeModel,
                                onRegisterClick = {
                                    viewModel.consumePrefillImages()
                                    navController.navigate(Routes.REGISTER)
                                },
                                onInspectClick = { navigateToTopLevel(Routes.INSPECT) },
                                onSamplesClick = { navigateToTopLevel(Routes.SAMPLES) },
                                onAiHubClick = { navigateToTopLevel(Routes.AI_HUB) }
                            )
                        }

                        composable(Routes.SAMPLES) {
                            SamplesListScreen(
                                samples = filteredSamples,
                                searchQuery = searchQuery,
                                selectedFilter = selectedCategory,
                                imageStorage = viewModel.imageStorage,
                                onSearchChange = viewModel::updateSearchQuery,
                                onFilterChange = viewModel::selectCategoryFilter,
                                onSampleClick = { id ->
                                    navController.navigate(Routes.sampleDetail(id))
                                },
                                onRegisterClick = {
                                    viewModel.consumePrefillImages()
                                    navController.navigate(Routes.REGISTER)
                                }
                            )
                        }

                        composable(Routes.INSPECT) {
                            SmartInspectScreen(
                                state = inspectionState,
                                activeModel = activeModel,
                                referenceCount = referenceCount,
                                imageStorage = viewModel.imageStorage,
                                onExternalSelected = viewModel::setInspectionExternalUri,
                                onInternalSelected = viewModel::setInspectionInternalUri,
                                onRunAnalysis = viewModel::runSmartInspection,
                                onToggleOverlay = viewModel::toggleInspectionOverlay,
                                onClear = viewModel::clearInspection,
                                onSaveAsSample = {
                                    viewModel.prepareRegisterFromInspection {
                                        navController.navigate(Routes.REGISTER)
                                    }
                                },
                                onOpenSampleDetail = { id ->
                                    navController.navigate(Routes.sampleDetail(id))
                                }
                            )
                        }

                        composable(Routes.AI_HUB) {
                            AiHubScreen(
                                stats = stats,
                                activeModel = activeModel,
                                allModels = allModels,
                                isBusy = isBusy,
                                onExportDataset = viewModel::exportTrainingDataset,
                                onImportModel = viewModel::importTfliteModel,
                                onRemoveModel = viewModel::removeModel
                            )
                        }

                        composable(Routes.TOOLS) {
                            ToolsScreen(
                                stats = stats,
                                history = allHistory,
                                themeMode = themeMode,
                                defaultInspectorName = defaultInspectorName,
                                defaultVerificationSource = defaultVerificationSource,
                                isBusy = isBusy,
                                onExportBackup = viewModel::exportBackup,
                                onRestoreBackup = viewModel::restoreBackup,
                                onThemeModeChange = viewModel::setThemeMode,
                                onSaveDefaults = viewModel::saveInspectorDefaults
                            )
                        }

                        composable(
                            route = Routes.REGISTER_EDIT,
                            arguments = listOf(
                                navArgument("editId") {
                                    type = NavType.LongType
                                    defaultValue = -1L
                                }
                            )
                        ) { entry ->
                            val editId = entry.arguments?.getLong("editId") ?: -1L
                            val existing = remember(editId, allSamples) {
                                if (editId > 0L) allSamples.firstOrNull { it.id == editId } else null
                            }
                            RegisterSampleScreen(
                                existingSample = existing,
                                prefillExternalPath = if (existing == null) prefillExt else null,
                                prefillInternalPath = if (existing == null) prefillInt else null,
                                prefillCategory = if (existing == null) prefillCat else WeldCategory.fromCode(existing.category),
                                defaultInspectorName = defaultInspectorName,
                                defaultVerificationSource = defaultVerificationSource,
                                imageStorage = viewModel.imageStorage,
                                isBusy = isBusy,
                                onBack = {
                                    viewModel.consumePrefillImages()
                                    navController.popBackStack()
                                },
                                onSave = { id, code, cap, extPath, extUri, intPath, intUri, cat, split, source, inspector, notes ->
                                    viewModel.saveNewOrEditedSample(
                                        existingSampleId = id,
                                        cylinderCode = code,
                                        capacityKg = cap,
                                        externalImagePathOrUri = extPath,
                                        externalNewUri = extUri,
                                        internalImagePathOrUri = intPath,
                                        internalNewUri = intUri,
                                        category = cat,
                                        datasetSplit = split,
                                        verificationSource = source,
                                        inspectorName = inspector,
                                        inspectionNotes = notes,
                                        onSuccess = { savedId ->
                                            viewModel.consumePrefillImages()
                                            navController.popBackStack()
                                            if (id == null) {
                                                navController.navigate(Routes.sampleDetail(savedId))
                                            }
                                        }
                                    )
                                }
                            )
                        }

                        composable(
                            route = Routes.SAMPLE_DETAIL,
                            arguments = listOf(
                                navArgument("sampleId") { type = NavType.LongType }
                            )
                        ) { entry ->
                            val sampleId = entry.arguments?.getLong("sampleId") ?: -1L
                            val sample by viewModel.repository.observeSampleById(sampleId)
                                .collectAsStateWithLifecycle(initialValue = allSamples.firstOrNull { it.id == sampleId })
                            val sampleHistory by viewModel.repository.observeHistoryForSample(sampleId)
                                .collectAsStateWithLifecycle(initialValue = emptyList())

                            SampleDetailScreen(
                                sample = sample,
                                history = sampleHistory,
                                defaultInspectorName = defaultInspectorName,
                                imageStorage = viewModel.imageStorage,
                                isBusy = isBusy,
                                onBack = { navController.popBackStack() },
                                onEdit = { id -> navController.navigate(Routes.registerEdit(id)) },
                                onDelete = { target ->
                                    viewModel.deleteSample(target) {
                                        navController.popBackStack()
                                    }
                                },
                                onCorrectClassification = viewModel::correctSampleClassification,
                                onReanalyze = viewModel::analyzeSavedSample,
                                onExportPdf = viewModel::exportPdfReport
                            )
                        }
                    }
                }
            }
        }
    }
}
