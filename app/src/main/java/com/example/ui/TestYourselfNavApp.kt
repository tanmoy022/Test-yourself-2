package com.example.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.data.model.AppRoutes
import com.example.ui.screens.ActiveExamScreen
import com.example.ui.screens.ExamHistoryScreen
import com.example.ui.screens.ExamResultScreen
import com.example.ui.screens.ExamSetupScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.QuestionsScreen
import com.example.ui.screens.ReviewQuestionsScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.AppViewModelFactory
import com.example.ui.viewmodel.ExamViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.QuestionsViewModel
import com.example.ui.viewmodel.ScannerViewModel
import com.example.ui.viewmodel.SettingsViewModel

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelTabs = listOf(
    BottomNavTab(AppRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(AppRoutes.SCANNER, "Scanner", Icons.Rounded.DocumentScanner, Icons.Outlined.DocumentScanner, "nav_scanner"),
    BottomNavTab(AppRoutes.QUESTIONS, "Questions", Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks, "nav_questions"),
    BottomNavTab(AppRoutes.EXAM_HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    BottomNavTab(AppRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun TestYourselfNavApp(
    container: AppContainer,
    mainViewModel: MainViewModel
) {
    val factory = AppViewModelFactory(container)
    val scannerViewModel: ScannerViewModel = viewModel(factory = factory)
    val questionsViewModel: QuestionsViewModel = viewModel(factory = factory)
    val examViewModel: ExamViewModel = viewModel(factory = factory)
    val historyViewModel: HistoryViewModel = viewModel(factory = factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevelTabs.any { it.route == currentRoute }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    TopLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopLevel(tab.route) },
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
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoutes.HOME,
            modifier = Modifier.padding(if (showBottomBar) innerPadding else androidx.compose.foundation.layout.PaddingValues())
        ) {
            composable(AppRoutes.HOME) {
                val homeState by mainViewModel.homeState.collectAsStateWithLifecycle()
                HomeScreen(
                    state = homeState,
                    onStartExam = {
                        examViewModel.prepareSetup(emptySet())
                        navController.navigate(AppRoutes.EXAM_SETUP)
                    },
                    onScanNewPage = { navigateTopLevel(AppRoutes.SCANNER) },
                    onOpenQuestions = { navigateTopLevel(AppRoutes.QUESTIONS) },
                    onOpenHistory = { navigateTopLevel(AppRoutes.EXAM_HISTORY) },
                    onOpenResult = { examId ->
                        navController.navigate(AppRoutes.examResultRoute(examId))
                    }
                )
            }

            composable(AppRoutes.SCANNER) {
                val state by scannerViewModel.uiState.collectAsStateWithLifecycle()
                ScannerScreen(
                    state = state,
                    viewModel = scannerViewModel,
                    onNavigateToReview = {
                        navController.navigate(AppRoutes.REVIEW)
                    }
                )
            }

            composable(AppRoutes.REVIEW) {
                val state by scannerViewModel.uiState.collectAsStateWithLifecycle()
                ReviewQuestionsScreen(
                    state = state,
                    viewModel = scannerViewModel,
                    onBack = { navController.popBackStack() },
                    onSavedNavigateToLibrary = {
                        navigateTopLevel(AppRoutes.QUESTIONS)
                    }
                )
            }

            composable(AppRoutes.QUESTIONS) {
                val state by questionsViewModel.uiState.collectAsStateWithLifecycle()
                QuestionsScreen(
                    state = state,
                    viewModel = questionsViewModel,
                    onStartExamWithSelected = { selectedIds ->
                        examViewModel.prepareSetup(selectedIds)
                        navController.navigate(AppRoutes.EXAM_SETUP)
                    },
                    onOpenScanner = { navigateTopLevel(AppRoutes.SCANNER) }
                )
            }

            composable(AppRoutes.EXAM_SETUP) {
                val draft by examViewModel.setupDraft.collectAsStateWithLifecycle()
                val available by examViewModel.availableQuestionCount.collectAsStateWithLifecycle()
                ExamSetupScreen(
                    draft = draft,
                    availableCount = available,
                    viewModel = examViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenScanner = { navigateTopLevel(AppRoutes.SCANNER) },
                    onExamStarted = {
                        navController.navigate(AppRoutes.ACTIVE_EXAM) {
                            popUpTo(AppRoutes.EXAM_SETUP) { inclusive = true }
                        }
                    },
                    onAutoSubmitted = { examId ->
                        navController.navigate(AppRoutes.examResultRoute(examId)) {
                            popUpTo(AppRoutes.HOME) { inclusive = false }
                        }
                    }
                )
            }

            composable(AppRoutes.ACTIVE_EXAM) {
                val state by examViewModel.activeExam.collectAsStateWithLifecycle()
                ActiveExamScreen(
                    state = state,
                    viewModel = examViewModel,
                    onSubmitted = { examId ->
                        navController.navigate(AppRoutes.examResultRoute(examId)) {
                            popUpTo(AppRoutes.HOME) { inclusive = false }
                        }
                    },
                    onExitWithoutSaving = {
                        navController.popBackStack(AppRoutes.HOME, inclusive = false)
                    }
                )
            }

            composable(
                route = AppRoutes.EXAM_RESULT_PATTERN,
                arguments = listOf(navArgument(AppRoutes.ARG_EXAM_ID) { type = NavType.LongType })
            ) { entry ->
                val examId = entry.arguments?.getLong(AppRoutes.ARG_EXAM_ID) ?: -1L
                LaunchedEffect(examId) {
                    if (examId > 0) historyViewModel.loadExamDetail(examId)
                }
                val result by historyViewModel.selectedResult.collectAsStateWithLifecycle()
                val isLoading by historyViewModel.isLoadingDetail.collectAsStateWithLifecycle()
                ExamResultScreen(
                    result = result,
                    isLoading = isLoading,
                    onBack = { navController.popBackStack() },
                    onGoHome = {
                        navController.navigate(AppRoutes.HOME) {
                            popUpTo(AppRoutes.HOME) { inclusive = true }
                        }
                    },
                    onTakeAnotherExam = {
                        examViewModel.prepareSetup(emptySet())
                        navController.navigate(AppRoutes.EXAM_SETUP) {
                            popUpTo(AppRoutes.HOME) { inclusive = false }
                        }
                    }
                )
            }

            composable(AppRoutes.EXAM_HISTORY) {
                val state by historyViewModel.uiState.collectAsStateWithLifecycle()
                ExamHistoryScreen(
                    state = state,
                    viewModel = historyViewModel,
                    onOpenResult = { examId ->
                        navController.navigate(AppRoutes.examResultRoute(examId))
                    },
                    onStartExam = {
                        examViewModel.prepareSetup(emptySet())
                        navController.navigate(AppRoutes.EXAM_SETUP)
                    }
                )
            }

            composable(AppRoutes.SETTINGS) {
                val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
                val defaults by settingsViewModel.examDefaults.collectAsStateWithLifecycle()
                val qCount by settingsViewModel.questionCount.collectAsStateWithLifecycle()
                val hCount by settingsViewModel.historyCount.collectAsStateWithLifecycle()
                val connState by settingsViewModel.connectionState.collectAsStateWithLifecycle()
                val feedback by settingsViewModel.feedbackMessage.collectAsStateWithLifecycle()
                SettingsScreen(
                    themeMode = themeMode,
                    examDefaults = defaults,
                    questionCount = qCount,
                    historyCount = hCount,
                    connectionState = connState,
                    feedbackMessage = feedback,
                    viewModel = settingsViewModel
                )
            }
        }
    }
}
