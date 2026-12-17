package com.example

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.security.BiometricHelper
import com.example.security.configureAppCheck
import com.example.ui.components.ArzipkuBottomBar
import com.example.ui.components.TopTab
import com.example.ui.navigation.ArzipkuRoute
import com.example.ui.screens.AddDocumentScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.DocumentViewerScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.ArzipkuTheme
import com.example.ui.viewmodel.VaultEvent
import com.example.ui.viewmodel.VaultViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val initialDocId = intent?.getStringExtra("open_document_id")
        setContent {
            ArzipkuRootApp(initialDocumentId = initialDocId)
        }
    }
}

private enum class RootGateState {
    ONBOARDING,
    APP_LOCK,
    VAULT
}

private fun NavDestination?.tabOrder(): Int = when {
    this?.hasRoute<ArzipkuRoute.Home>() == true -> 0
    this?.hasRoute<ArzipkuRoute.Documents>() == true -> 1
    this?.hasRoute<ArzipkuRoute.Trash>() == true -> 2
    this?.hasRoute<ArzipkuRoute.Settings>() == true -> 3
    else -> -1
}

@Composable
fun ArzipkuRootApp(
    initialDocumentId: String? = null,
    viewModel: VaultViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sharingState by viewModel.sharingState.collectAsStateWithLifecycle()
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    val aiDraftState by viewModel.aiDraftState.collectAsStateWithLifecycle()
    val aiDetailState by viewModel.aiDetailState.collectAsStateWithLifecycle()
    val aiSearchState by viewModel.aiSearchState.collectAsStateWithLifecycle()
    val aiChecklistState by viewModel.aiChecklistState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? FragmentActivity
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleDriveConsentResult(context, result.data)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(uiState.preferences.isSignedIn) {
        if (uiState.preferences.isSignedIn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(initialDocumentId, uiState.preferences.isSignedIn) {
        if (!initialDocumentId.isNullOrBlank() && uiState.preferences.isSignedIn) {
            navController.navigate(ArzipkuRoute.DocumentDetail(initialDocumentId))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is VaultEvent.LaunchDriveConsent -> {
                    driveConsentLauncher.launch(
                        IntentSenderRequest.Builder(event.pendingIntent.intentSender).build()
                    )
                }
                is VaultEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is VaultEvent.OpenLocalFile -> {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            event.file
                        )
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, event.mimeType)
                            clipData = ClipData.newUri(context.contentResolver, event.file.name, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Buka dokumen dengan"))
                    }.onFailure {
                        snackbarHostState.showSnackbar("Tidak ada aplikasi yang dapat membuka tipe berkas ini.")
                    }
                }
                is VaultEvent.ShareLocalFile -> {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            event.file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = event.mimeType
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            clipData = ClipData.newUri(context.contentResolver, event.file.name, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Bagikan ${event.title}"))
                    }.onFailure {
                        snackbarHostState.showSnackbar("Gagal membagikan berkas.")
                    }
                }
                is VaultEvent.ShareViaWhatsApp -> {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            event.file
                        )
                        val pm = context.packageManager
                        val whatsappPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
                        val targetIntent = whatsappPackages.firstNotNullOfOrNull { pkg ->
                            Intent(Intent.ACTION_SEND).apply {
                                type = event.mimeType
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, event.title)
                                putExtra(Intent.EXTRA_SUBJECT, event.title)
                                clipData = ClipData.newUri(context.contentResolver, event.file.name, uri)
                                setPackage(pkg)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }.takeIf { it.resolveActivity(pm) != null }
                        }
                        if (targetIntent != null) {
                            context.startActivity(targetIntent)
                        } else {
                            val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                                type = event.mimeType
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, event.title)
                                putExtra(Intent.EXTRA_SUBJECT, event.title)
                                clipData = ClipData.newUri(context.contentResolver, event.file.name, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(fallbackIntent, "Kirim ${event.title}"))
                            snackbarHostState.showSnackbar("WhatsApp tidak terpasang; pilih aplikasi berbagi lainnya.")
                        }
                    }.onFailure {
                        snackbarHostState.showSnackbar("Gagal mengirim berkas ke WhatsApp.")
                    }
                }
                is VaultEvent.OpenCalendarIntent -> {
                    runCatching {
                        context.startActivity(event.intent)
                    }.onFailure {
                        snackbarHostState.showSnackbar("Aplikasi kalender tidak tersedia di perangkat.")
                    }
                }
            }
        }
    }

    ArzipkuTheme(
        themeMode = uiState.preferences.themeMode,
        accentColor = uiState.preferences.accentColor,
        visualStyle = uiState.preferences.visualStyle
    ) {
        val gateState = when {
            !uiState.preferences.isSignedIn -> RootGateState.ONBOARDING
            uiState.isAppLocked -> RootGateState.APP_LOCK
            else -> RootGateState.VAULT
        }

        AnimatedContent(
            targetState = gateState,
            transitionSpec = {
                (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = FastOutSlowInEasing))) togetherWith
                    fadeOut(tween(180, easing = FastOutSlowInEasing))
            },
            label = "rootGateTransition"
        ) { targetGate ->
            when (targetGate) {
                RootGateState.ONBOARDING -> {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing
                    ) { _ ->
                        OnboardingScreen(
                            isLoading = uiState.authLoading,
                            errorMessage = uiState.authError,
                            onSignInClick = {
                                if (activity != null) {
                                    viewModel.signInWithGoogle(activity)
                                }
                            }
                        )
                    }
                }
                RootGateState.APP_LOCK -> {
                    AppLockScreen(
                        preferBiometric = uiState.preferences.preferBiometric,
                        hasPinConfigured = uiState.preferences.hasPinConfigured,
                        onRequestBiometric = {
                            if (activity != null) {
                                BiometricHelper.authenticate(
                                    activity = activity,
                                    title = "Buka Brankas Arzipku",
                                    subtitle = "Verifikasi identitas untuk mengakses dokumen pribadi Anda",
                                    onSuccess = { viewModel.unlockApp() },
                                    onError = { /* Allow fallback to PIN */ }
                                )
                            }
                        },
                        onVerifyPin = { pin -> viewModel.verifyPin(pin) }
                    )
                }
                RootGateState.VAULT -> {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentDestination = navBackStackEntry?.destination

                    val selectedTab = when {
                        currentDestination?.hasRoute<ArzipkuRoute.Home>() == true -> TopTab.HOME
                        currentDestination?.hasRoute<ArzipkuRoute.Documents>() == true -> TopTab.DOCUMENTS
                        currentDestination?.hasRoute<ArzipkuRoute.Trash>() == true -> TopTab.TRASH
                        currentDestination?.hasRoute<ArzipkuRoute.Settings>() == true -> TopTab.SETTINGS
                        else -> null
                    }

                    val navigateToTopTab: (TopTab) -> Unit = { tab ->
                        if (tab == TopTab.DOCUMENTS) {
                            viewModel.setDocumentsFilter(categoryId = null, onlyExpiring = false)
                        }
                        if (selectedTab != tab) {
                            val target: ArzipkuRoute = when (tab) {
                                TopTab.HOME -> ArzipkuRoute.Home
                                TopTab.DOCUMENTS -> ArzipkuRoute.Documents
                                TopTab.TRASH -> ArzipkuRoute.Trash
                                TopTab.SETTINGS -> ArzipkuRoute.Settings
                            }
                            navController.navigate(target) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            AnimatedVisibility(
                                visible = selectedTab != null,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it },
                                exit = fadeOut(tween(150)) + slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it }
                            ) {
                                if (selectedTab != null) {
                                    ArzipkuBottomBar(
                                        selectedTab = selectedTab,
                                        onSelectTab = navigateToTopTab,
                                        onAddClick = {
                                            navController.navigate(ArzipkuRoute.AddDocument())
                                        }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding())
                        ) {
                            val bottomPad = innerPadding.calculateBottomPadding()

                            NavHost(
                                navController = navController,
                                startDestination = ArzipkuRoute.Home,
                                enterTransition = {
                                    val fromTab = initialState.destination.tabOrder()
                                    val toTab = targetState.destination.tabOrder()
                                    when {
                                        fromTab >= 0 && toTab >= 0 -> {
                                            val direction = if (toTab >= fromTab) {
                                                AnimatedContentTransitionScope.SlideDirection.Start
                                            } else {
                                                AnimatedContentTransitionScope.SlideDirection.End
                                            }
                                            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                                slideIntoContainer(direction, tween(240, easing = FastOutSlowInEasing))
                                        }
                                        else -> {
                                            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                                slideIntoContainer(
                                                    AnimatedContentTransitionScope.SlideDirection.Start,
                                                    tween(250, easing = FastOutSlowInEasing)
                                                ) +
                                                scaleIn(initialScale = 0.98f, animationSpec = tween(250))
                                        }
                                    }
                                },
                                exitTransition = {
                                    val fromTab = initialState.destination.tabOrder()
                                    val toTab = targetState.destination.tabOrder()
                                    when {
                                        fromTab >= 0 && toTab >= 0 -> {
                                            val direction = if (toTab >= fromTab) {
                                                AnimatedContentTransitionScope.SlideDirection.Start
                                            } else {
                                                AnimatedContentTransitionScope.SlideDirection.End
                                            }
                                            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                                slideOutOfContainer(direction, tween(220, easing = FastOutSlowInEasing))
                                        }
                                        else -> {
                                            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                                scaleOut(targetScale = 0.97f, animationSpec = tween(220))
                                        }
                                    }
                                },
                                popEnterTransition = {
                                    val fromTab = initialState.destination.tabOrder()
                                    val toTab = targetState.destination.tabOrder()
                                    if (fromTab >= 0 && toTab >= 0) {
                                        val direction = if (toTab >= fromTab) {
                                            AnimatedContentTransitionScope.SlideDirection.Start
                                        } else {
                                            AnimatedContentTransitionScope.SlideDirection.End
                                        }
                                        fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                            slideIntoContainer(direction, tween(240, easing = FastOutSlowInEasing))
                                    } else {
                                        fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                            scaleIn(initialScale = 0.97f, animationSpec = tween(220))
                                    }
                                },
                                popExitTransition = {
                                    val fromTab = initialState.destination.tabOrder()
                                    val toTab = targetState.destination.tabOrder()
                                    if (fromTab >= 0 && toTab >= 0) {
                                        val direction = if (toTab >= fromTab) {
                                            AnimatedContentTransitionScope.SlideDirection.Start
                                        } else {
                                            AnimatedContentTransitionScope.SlideDirection.End
                                        }
                                        fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                            slideOutOfContainer(direction, tween(220, easing = FastOutSlowInEasing))
                                    } else {
                                        fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                            slideOutOfContainer(
                                                AnimatedContentTransitionScope.SlideDirection.End,
                                                tween(240, easing = FastOutSlowInEasing)
                                            )
                                    }
                                }
                            ) {
                    composable<ArzipkuRoute.Home> {
                        HomeScreen(
                            uiState = uiState,
                            bottomPadding = bottomPad,
                            onSyncNow = { viewModel.syncNow() },
                            onOpenDocumentsByCategory = { catId ->
                                viewModel.setDocumentsFilter(categoryId = catId, onlyExpiring = false, ownerTag = null)
                                navController.navigate(ArzipkuRoute.Documents) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenDocumentsByOwner = { owner ->
                                viewModel.setDocumentsFilter(categoryId = null, onlyExpiring = false, ownerTag = owner)
                                navController.navigate(ArzipkuRoute.Documents) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenExpiringDocuments = {
                                viewModel.setDocumentsFilter(categoryId = null, onlyExpiring = true, ownerTag = null)
                                navController.navigate(ArzipkuRoute.Documents) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenDocumentDetail = { docId ->
                                navController.navigate(ArzipkuRoute.DocumentDetail(docId))
                            },
                            onAddDocument = {
                                navController.navigate(ArzipkuRoute.AddDocument())
                            },
                            onAddCategory = viewModel::addCategory,
                            onUpdateCategory = viewModel::updateCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onReorderCategories = viewModel::reorderCategories
                        )
                    }

                    composable<ArzipkuRoute.Documents> {
                        DocumentsScreen(
                            uiState = uiState,
                            bottomPadding = bottomPad,
                            onFilterChanged = viewModel::setDocumentsFilter,
                            onSyncNow = { viewModel.syncNow() },
                            onIndexOcrNow = {
                                viewModel.indexPendingOcrDocuments(forceAll = false, showFeedback = true)
                            },
                            onOpenDocumentDetail = { docId ->
                                navController.navigate(ArzipkuRoute.DocumentDetail(docId))
                            },
                            onAddDocument = { catId ->
                                navController.navigate(ArzipkuRoute.AddDocument(preselectedCategoryId = catId))
                            },
                            onReorderDocuments = viewModel::reorderDocumentsInCategory,
                            onToggleCategoryTimeline = viewModel::setCategoryShowTimeline,
                            onUpdateDocumentAlias = viewModel::updateDocumentAlias,
                            onAddCategory = viewModel::addCategory,
                            onUpdateCategory = viewModel::updateCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            mergeState = mergeState,
                            onMergeDocumentsToPdf = viewModel::mergeDocumentsToPdf,
                            onResetMergeState = viewModel::resetMergePdfState,
                            onShareMergedViaWhatsApp = viewModel::shareFileViaWhatsApp,
                            onShareMergedGeneric = viewModel::sharePdfFileGeneric,
                            onOpenMergedPdf = { res ->
                                if (res.savedDocumentId != null) {
                                    navController.navigate(ArzipkuRoute.DocumentViewer(res.savedDocumentId))
                                } else {
                                    viewModel.openPdfFileExternal(res.file)
                                }
                            },
                            aiSearchState = aiSearchState,
                            onRunAiSmartSearch = viewModel::runAiSmartSearch,
                            onClearAiSmartSearch = viewModel::clearAiSmartSearch,
                            aiChecklistState = aiChecklistState,
                            onRunAiChecklist = viewModel::runAiDocumentChecklist,
                            onResetAiChecklist = viewModel::resetAiChecklist
                        )
                    }

                    composable<ArzipkuRoute.AddDocument> { backStack ->
                        val route = backStack.toRoute<ArzipkuRoute.AddDocument>()
                        AddDocumentScreen(
                            categories = uiState.categories,
                            existingOwnerTags = uiState.distinctOwnerTags,
                            preselectedCategoryId = route.preselectedCategoryId,
                            aiDraftState = aiDraftState,
                            onAnalyzeWithAi = viewModel::analyzeDraftWithAi,
                            onResetAiDraft = viewModel::resetAiDraftState,
                            createTempCameraFile = viewModel::createTempCameraFile,
                            onAddCategory = viewModel::addCategory,
                            onSaveDocument = { name, catId, number, expiry, uri, mime, offline, ownerTag, notes, ocrText, alias ->
                                viewModel.addDocument(
                                    name = name,
                                    categoryId = catId,
                                    documentNumber = number,
                                    expiryDateMillis = expiry,
                                    sourceUri = uri,
                                    preferredMimeType = mime,
                                    offlineAvailable = offline,
                                    ownerTag = ownerTag,
                                    notes = notes,
                                    ocrText = ocrText,
                                    alias = alias,
                                    onComplete = { navController.popBackStack() }
                                )
                            },
                            onBack = { navController.popBackStack() },
                            onShowMessage = { msg -> viewModel.showMessage(msg) }
                        )
                    }

                    composable<ArzipkuRoute.DocumentDetail> { backStack ->
                        val route = backStack.toRoute<ArzipkuRoute.DocumentDetail>()
                        val doc by viewModel.observeDocument(route.documentId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val versions by viewModel.observeVersions(route.documentId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val category = uiState.categories.firstOrNull { it.id == doc?.categoryId }

                        DocumentDetailScreen(
                            document = doc,
                            category = category,
                            allCategories = uiState.categories,
                            versions = versions,
                            blockScreenshots = uiState.preferences.blockScreenshots,
                            sharingState = sharingState,
                            aiDetailState = aiDetailState,
                            onPrepareAiDetail = viewModel::prepareAiDetailForDocument,
                            onRunAiSummary = viewModel::runDocumentAiSummary,
                            onClearAiSummary = viewModel::clearDocumentAiSummary,
                            onRefineMetadataWithAi = viewModel::refineDocumentMetadataWithAi,
                            onApplyRefinedMetadata = viewModel::applyRefinedMetadata,
                            onDismissRefinedMetadata = viewModel::dismissRefinedMetadata,
                            onSendAiChatQuestion = viewModel::sendDocumentChatQuestion,
                            onClearAiChat = viewModel::clearDocumentChat,
                            onBack = { navController.popBackStack() },
                            onToggleOffline = viewModel::toggleOfflineAvailable,
                            onOpenInAppViewer = { docId ->
                                navController.navigate(ArzipkuRoute.DocumentViewer(docId))
                            },
                            onOpenFile = viewModel::openDocumentFile,
                            onSaveToDevice = viewModel::saveDocumentToDevice,
                            onShareFile = viewModel::shareDocumentFile,
                            onShareWhatsApp = viewModel::shareDocumentViaWhatsApp,
                            onAddVersion = viewModel::addDocumentVersion,
                            onUpdateMetadata = viewModel::updateDocumentMetadata,
                            onAddToCalendar = viewModel::addExpiryToCalendar,
                            onResolveConflict = viewModel::resolveConflict,
                            onLoadDrivePermissions = viewModel::loadDocumentPermissions,
                            onShareDriveGmail = viewModel::shareDocumentWithGmail,
                            onRevokeDrivePermission = viewModel::revokeDocumentPermission,
                            onMoveToTrash = { docId ->
                                viewModel.moveToTrash(docId) {
                                    navController.popBackStack()
                                }
                            },
                            onShowMessage = { msg -> viewModel.showMessage(msg) }
                        )
                    }

                    composable<ArzipkuRoute.DocumentViewer> { backStack ->
                        val route = backStack.toRoute<ArzipkuRoute.DocumentViewer>()
                        val doc by viewModel.observeDocument(route.documentId)
                            .collectAsStateWithLifecycle(initialValue = null)

                        DocumentViewerScreen(
                            document = doc,
                            blockScreenshots = uiState.preferences.blockScreenshots,
                            onLoadFile = viewModel::loadFileForInAppViewer,
                            onOpenExternal = viewModel::openDocumentFile,
                            onShareFile = viewModel::shareDocumentFile,
                            onShareWhatsApp = viewModel::shareDocumentViaWhatsApp,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<ArzipkuRoute.Trash> {
                        TrashScreen(
                            uiState = uiState,
                            bottomPadding = bottomPad,
                            onRestore = viewModel::restoreFromTrash,
                            onDeletePermanently = viewModel::deletePermanently
                        )
                    }

                    composable<ArzipkuRoute.Settings> {
                        SettingsScreen(
                            uiState = uiState,
                            sharingState = sharingState,
                            bottomPadding = bottomPad,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetAccentColor = viewModel::setAccentColor,
                            onSetVisualStyle = viewModel::setVisualStyle,
                            onSetAppLockEnabled = viewModel::setAppLockEnabled,
                            onSetPreferBiometric = viewModel::setPreferBiometric,
                            onSetupPin = viewModel::setupPin,
                            onSetBlockScreenshots = viewModel::setBlockScreenshots,
                            onSyncNow = { viewModel.syncNow() },
                            onReauthorizeDrive = viewModel::reauthorizeDrive,
                            onLoadFolderPermissions = viewModel::loadVaultFolderPermissions,
                            onShareFolderGmail = viewModel::shareVaultFolderWithGmail,
                            onRevokeFolderPermission = viewModel::revokeVaultFolderPermission,
                            onExportBackup = viewModel::exportBackup,
                            onSignOut = viewModel::signOut,
                            onShowMessage = { msg -> viewModel.showMessage(msg) }
                        )
                    }
                }
            }
        }
                }
            }
        }
    }
}
