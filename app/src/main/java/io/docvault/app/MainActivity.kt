package io.docvault.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.docvault.app.security.VaultCrypto
import io.docvault.app.ui.MainViewModel
import io.docvault.app.ui.navigation.Routes
import io.docvault.app.ui.screens.AddDocumentScreen
import io.docvault.app.ui.screens.BackupRestoreScreen
import io.docvault.app.ui.screens.CameraScannerScreen
import io.docvault.app.ui.screens.CategoriesScreen
import io.docvault.app.ui.screens.DocumentDetailsScreen
import io.docvault.app.ui.screens.DocumentPreviewScreen
import io.docvault.app.ui.screens.DocumentProcessingScreen
import io.docvault.app.ui.screens.FavoritesScreen
import io.docvault.app.ui.screens.HomeScreen
import io.docvault.app.ui.screens.LibraryScreen
import io.docvault.app.ui.screens.OpenSourceLicencesScreen
import io.docvault.app.ui.screens.PermissionConsentScreen
import io.docvault.app.ui.screens.PermissionsManagementScreen
import io.docvault.app.ui.screens.PrivacyExplanationScreen
import io.docvault.app.ui.screens.PrivacyPolicyScreen
import io.docvault.app.ui.screens.SettingsScreen
import io.docvault.app.ui.screens.SmartSearchScreen
import io.docvault.app.ui.screens.WelcomeScreen
import io.docvault.app.ui.theme.DocVaultTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val prefsState by viewModel.prefsState.collectAsState()

            LaunchedEffect(prefsState.screenshotProtectionEnabled) {
                if (prefsState.screenshotProtectionEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            DocVaultTheme(themeMode = prefsState.themeMode) {
                if (prefsState.isLoaded) {
                    DocVaultAppScaffold(viewModel = viewModel)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            VaultCrypto.cleanSecureTempDir(this)
        }
    }
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private fun NavController.navigateSingleTop(route: String) {
    navigate(route) {
        launchSingleTop = true
    }
}

private fun NavController.navigateBottomTab(route: String) {
    if (route == Routes.HOME) {
        val popped = popBackStack(Routes.HOME, inclusive = false)
        if (!popped) {
            navigate(Routes.HOME) {
                popUpTo(graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    } else {
        navigate(route) {
            popUpTo(Routes.HOME) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }
}

@Composable
private fun DocVaultAppScaffold(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val prefsState by viewModel.prefsState.collectAsState()
    val allDocuments by viewModel.allDocuments.collectAsState()
    val categoriesWithStats by viewModel.categoriesWithStats.collectAsState()
    val allCategories by viewModel.allCategories.collectAsState()
    val allSubcategories by viewModel.allSubcategories.collectAsState()
    val favoriteDocuments by viewModel.favoriteDocuments.collectAsState()
    val totalCount by viewModel.totalCount.collectAsState()
    val processingState by viewModel.processingState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val bottomNavItems = listOf(
        BottomNavItem(Routes.HOME, "Home", Icons.Outlined.Home),
        BottomNavItem(Routes.LIBRARY, "Library", Icons.Outlined.Folder),
        BottomNavItem(Routes.SMART_SEARCH, "Search", Icons.Outlined.Search),
        BottomNavItem(Routes.SETTINGS, "Settings", Icons.Outlined.Settings)
    )

    val showBottomBar = currentRoute in setOf(
        Routes.HOME,
        Routes.LIBRARY,
        Routes.LIBRARY_WITH_CATEGORY,
        Routes.CATEGORIES,
        Routes.FAVORITES,
        Routes.SMART_SEARCH,
        Routes.SETTINGS
    )

    val startDestination = if (prefsState.onboardingCompleted) Routes.HOME else Routes.WELCOME

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route ||
                            (item.route == Routes.LIBRARY && currentRoute in setOf(
                                Routes.LIBRARY_WITH_CATEGORY,
                                Routes.CATEGORIES
                            )) ||
                            (item.route == Routes.HOME && currentRoute == Routes.FAVORITES)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateBottomTab(item.route) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(150)) }
        ) {
            // 1. Welcome
            composable(Routes.WELCOME) {
                WelcomeScreen(
                    onContinue = { navController.navigate(Routes.PRIVACY_EXPLANATION) }
                )
            }

            // 2. Privacy Explanation
            composable(Routes.PRIVACY_EXPLANATION) {
                PrivacyExplanationScreen(
                    onContinue = { navController.navigate(Routes.PERMISSION_CONSENT) },
                    onBack = { navController.popBackStack() }
                )
            }

            // 3. Permission Consent
            composable(Routes.PERMISSION_CONSENT) {
                PermissionConsentScreen(
                    onComplete = {
                        viewModel.completeOnboarding()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.WELCOME) { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() },
                    onCameraExplained = { viewModel.markCameraExplained() }
                )
            }

            // 4. Home
            composable(Routes.HOME) {
                HomeScreen(
                    totalCount = totalCount,
                    recentDocuments = allDocuments,
                    favoriteDocuments = favoriteDocuments,
                    categories = categoriesWithStats,
                    repository = viewModel.repository,
                    onSearchClick = { navController.navigate(Routes.SMART_SEARCH) },
                    onAddDocumentClick = { navController.navigate(Routes.ADD_DOCUMENT) },
                    onDocumentClick = { id -> navController.navigate(Routes.documentDetailsRoute(id)) },
                    onToggleFavorite = { id, fav -> viewModel.toggleFavorite(id, fav) },
                    onCategoryClick = { catId -> navController.navigate(Routes.libraryRoute(catId)) },
                    onSeeAllCategories = { navController.navigate(Routes.CATEGORIES) },
                    onSeeAllFavorites = { navController.navigate(Routes.FAVORITES) },
                    onSeeAllDocuments = { navController.navigate(Routes.LIBRARY) }
                )
            }

            // 5. Document Library
            composable(
                route = Routes.LIBRARY_WITH_CATEGORY,
                arguments = listOf(
                    navArgument("categoryId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val catId = entry.arguments?.getString("categoryId")
                LibraryScreen(
                    documents = allDocuments,
                    categories = categoriesWithStats,
                    initialCategoryId = catId,
                    repository = viewModel.repository,
                    onDocumentClick = { id -> navController.navigate(Routes.documentDetailsRoute(id)) },
                    onToggleFavorite = { id, fav -> viewModel.toggleFavorite(id, fav) },
                    onAddDocumentClick = { navController.navigate(Routes.ADD_DOCUMENT) },
                    onOpenCategories = { navController.navigate(Routes.CATEGORIES) }
                )
            }

            // 6. Categories
            composable(Routes.CATEGORIES) {
                CategoriesScreen(
                    categories = categoriesWithStats,
                    subcategories = allSubcategories,
                    onBack = { navController.popBackStack() },
                    onCategoryClick = { catId -> navController.navigate(Routes.libraryRoute(catId)) },
                    onCreateCategory = { viewModel.createCustomCategory(it) },
                    onCreateSubcategory = { catId, name -> viewModel.createCustomSubcategory(catId, name) },
                    onDeleteCustomCategory = { viewModel.deleteCustomCategory(it) }
                )
            }

            // 7. Add Document
            composable(Routes.ADD_DOCUMENT) {
                AddDocumentScreen(
                    onBack = { navController.popBackStack() },
                    onUriSelected = { uri ->
                        viewModel.startImportFromUri(uri)
                        navController.navigate(Routes.DOCUMENT_PROCESSING)
                    },
                    onOpenCamera = { navController.navigate(Routes.CAMERA_SCANNER) },
                    onCameraExplained = { viewModel.markCameraExplained() }
                )
            }

            // 8. Camera Scanner
            composable(Routes.CAMERA_SCANNER) {
                CameraScannerScreen(
                    onBack = { navController.popBackStack() },
                    onCaptured = { bytes, name, mime ->
                        viewModel.startImportFromBytes(bytes, name, mime)
                        navController.navigate(Routes.DOCUMENT_PROCESSING) {
                            popUpTo(Routes.ADD_DOCUMENT) { inclusive = true }
                        }
                    }
                )
            }

            // 9. Document Processing
            composable(Routes.DOCUMENT_PROCESSING) {
                DocumentProcessingScreen(
                    state = processingState,
                    categories = allCategories,
                    onKeepBoth = { viewModel.resolveDuplicateKeepBoth(it) },
                    onReplaceExisting = { prep, existingId -> viewModel.resolveDuplicateReplace(prep, existingId) },
                    onConfirmCategory = { prep, title, catId -> viewModel.confirmAndSave(prep, title, catId) },
                    onCancelDuplicate = {
                        viewModel.resetProcessingState()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onOpenDocument = { docId ->
                        viewModel.resetProcessingState()
                        navController.navigate(Routes.documentDetailsRoute(docId)) {
                            popUpTo(Routes.HOME) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onDone = {
                        viewModel.resetProcessingState()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                )
            }

            // 10. Document Preview
            composable(
                route = Routes.DOCUMENT_PREVIEW,
                arguments = listOf(navArgument("documentId") { type = NavType.StringType })
            ) { entry ->
                val docId = entry.arguments?.getString("documentId")
                val doc = allDocuments.find { it.id == docId }
                DocumentPreviewScreen(
                    document = doc,
                    repository = viewModel.repository,
                    onBack = { navController.popBackStack() }
                )
            }

            // 11. Document Details
            composable(
                route = Routes.DOCUMENT_DETAILS,
                arguments = listOf(navArgument("documentId") { type = NavType.StringType })
            ) { entry ->
                val docId = entry.arguments?.getString("documentId")
                val doc = allDocuments.find { it.id == docId }
                DocumentDetailsScreen(
                    document = doc,
                    categories = allCategories,
                    subcategories = allSubcategories,
                    repository = viewModel.repository,
                    onBack = { navController.popBackStack() },
                    onOpenPreview = { id -> navController.navigate(Routes.documentPreviewRoute(id)) },
                    onToggleFavorite = { id, fav -> viewModel.toggleFavorite(id, fav) },
                    onRename = { id, title -> viewModel.renameDocument(id, title) },
                    onUpdateCategory = { id, catId, subId -> viewModel.updateDocumentCategory(id, catId, subId) },
                    onExportToUri = { id, uri -> viewModel.exportSingleDocument(id, uri) },
                    onDelete = { id ->
                        viewModel.deleteDocument(id) {
                            navController.popBackStack()
                        }
                    }
                )
            }

            // 12. Smart Search
            composable(Routes.SMART_SEARCH) {
                SmartSearchScreen(
                    query = searchQuery,
                    results = searchResults,
                    isSearching = isSearching,
                    repository = viewModel.repository,
                    onQueryChange = { viewModel.updateSearchQuery(it) },
                    onDocumentClick = { id -> navController.navigate(Routes.documentDetailsRoute(id)) },
                    onToggleFavorite = { id, fav -> viewModel.toggleFavorite(id, fav) }
                )
            }

            // 13. Favorites
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    favorites = favoriteDocuments,
                    repository = viewModel.repository,
                    onBack = { navController.popBackStack() },
                    onDocumentClick = { id -> navController.navigate(Routes.documentDetailsRoute(id)) },
                    onToggleFavorite = { id, fav -> viewModel.toggleFavorite(id, fav) }
                )
            }

            // 14. Settings
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    prefsState = prefsState,
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onScreenshotProtectionChange = { viewModel.setScreenshotProtection(it) },
                    onOpenBackupRestore = { navController.navigate(Routes.BACKUP_RESTORE) },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS_MANAGEMENT) },
                    onOpenPrivacyPolicy = { navController.navigate(Routes.PRIVACY_POLICY) },
                    onOpenLicencesAndAbout = { navController.navigate(Routes.OPEN_SOURCE_LICENCES) }
                )
            }

            // 15. Privacy Policy
            composable(Routes.PRIVACY_POLICY) {
                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
            }

            // 16. Open Source Licences & About
            composable(Routes.OPEN_SOURCE_LICENCES) {
                OpenSourceLicencesScreen(onBack = { navController.popBackStack() })
            }

            // 17. Backup & Restore
            composable(Routes.BACKUP_RESTORE) {
                BackupRestoreScreen(
                    allDocuments = allDocuments,
                    onBack = { navController.popBackStack() },
                    onCreateBackup = { uri, pass, ids -> viewModel.createBackup(uri, pass, ids) },
                    onRestoreBackup = { uri, pass -> viewModel.restoreBackup(uri, pass) }
                )
            }

            // 18. Permissions Management
            composable(Routes.PERMISSIONS_MANAGEMENT) {
                PermissionsManagementScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
