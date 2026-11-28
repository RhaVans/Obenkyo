package com.Obenkyo.navigation

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.Obenkyo.R
import com.Obenkyo.data.db.BootstrapState
import com.Obenkyo.data.model.KanjiGrouping
import com.Obenkyo.data.model.ScriptType
import com.Obenkyo.data.model.SelectionAlgorithm
import com.Obenkyo.data.model.StudyModule
import com.Obenkyo.data.model.TestInputMode
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.ObenkyoFloatingBottomBar
import com.Obenkyo.ui.components.ObenkyoNavigationRail
import com.Obenkyo.ui.components.ObenkyoTab
import com.Obenkyo.ui.motion.AnimatedSpotlightOverlay
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.SpotlightStepData
import com.Obenkyo.ui.screens.ActiveTestScreen
import com.Obenkyo.ui.screens.BootstrapOverlay
import com.Obenkyo.ui.screens.CoursesScreen
import com.Obenkyo.ui.screens.FlashcardDeckScreen
import com.Obenkyo.ui.screens.GlobalSearchScreen
import com.Obenkyo.ui.screens.GrammarListScreen
import com.Obenkyo.ui.screens.GrammarReaderScreen
import com.Obenkyo.ui.screens.HomeScreen
import com.Obenkyo.ui.screens.KanaTableScreen
import com.Obenkyo.ui.screens.KanjiDetailScreen
import com.Obenkyo.ui.screens.KanjiExplorerScreen
import com.Obenkyo.ui.screens.NumbersTimeScreen
import com.Obenkyo.ui.screens.OnboardingScreen
import com.Obenkyo.ui.screens.ParticlesScreen
import com.Obenkyo.ui.screens.PersonalListDetailScreen
import com.Obenkyo.ui.screens.PracticeDelivery
import com.Obenkyo.ui.screens.PracticeLauncherSheet
import com.Obenkyo.ui.screens.SettingsScreen
import com.Obenkyo.ui.screens.StatsScreen
import com.Obenkyo.ui.screens.VocabExplorerScreen
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ObenkyoRoot(
    repository: ObenkyoRepository,
    bootstrapState: BootstrapState,
    onRetryBootstrap: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    if (bootstrapState !is BootstrapState.Ready) {
        BootstrapOverlay(state = bootstrapState, onRetry = onRetryBootstrap)
        return
    }

    val settingsState by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    val settings = settingsState
    if (settings == null) {
        Box(modifier = Modifier.fillMaxSize().background(colors.canvasBg))
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val personalLists by repository.personalListsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val motionEnabled = LocalMotionEnabled.current
    val scope = rememberCoroutineScope()

    val activeTab: ObenkyoTab? = when {
        currentDest?.hasRoute<ObenkyoRoute.Home>() == true -> ObenkyoTab.HOME
        currentDest?.hasRoute<ObenkyoRoute.Courses>() == true -> ObenkyoTab.COURSES
        currentDest?.hasRoute<ObenkyoRoute.Stats>() == true -> ObenkyoTab.STATS
        currentDest?.hasRoute<ObenkyoRoute.Settings>() == true -> ObenkyoTab.SETTINGS
        else -> null
    }

    var bottomBarScrollVisible by remember { mutableStateOf(true) }
    var launcherState by remember { mutableStateOf<Pair<StudyModule, PracticeDelivery>?>(null) }

    var heroBounds by remember { mutableStateOf<Rect?>(null) }
    var wotdBounds by remember { mutableStateOf<Rect?>(null) }
    var coursesTabBounds by remember { mutableStateOf<Rect?>(null) }
    var tourStepIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(settings.hasSeenHomeTour) {
        if (!settings.hasSeenHomeTour) {
            tourStepIndex = 0
        }
    }

    LaunchedEffect(tourStepIndex, settings.hasSeenHomeTour) {
        if (!settings.hasSeenHomeTour && tourStepIndex == 2) {
            bottomBarScrollVisible = true
        }
    }

    val configuration = LocalConfiguration.current
    val isLargeScreen = configuration.screenWidthDp >= 600 ||
        (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && configuration.screenWidthDp >= 560)

    fun switchTab(tab: ObenkyoTab) {
        bottomBarScrollVisible = true
        val target: ObenkyoRoute = when (tab) {
            ObenkyoTab.HOME -> ObenkyoRoute.Home
            ObenkyoTab.COURSES -> ObenkyoRoute.Courses
            ObenkyoTab.STATS -> ObenkyoRoute.Stats
            ObenkyoTab.SETTINGS -> ObenkyoRoute.Settings
        }
        val hasHomeInStack = runCatching {
            navController.getBackStackEntry<ObenkyoRoute.Home>()
            true
        }.getOrDefault(false)
        navController.navigate(target) {
            if (hasHomeInStack) {
                popUpTo<ObenkyoRoute.Home> {
                    saveState = true
                }
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    var tourDismissed by remember(settings.hasSeenHomeTour) { mutableStateOf(false) }

    val initialRoute: ObenkyoRoute = remember(settings.hasCompletedOnboarding) {
        if (settings.hasCompletedOnboarding) ObenkyoRoute.Home else ObenkyoRoute.Onboarding
    }
    val showHomeTour = activeTab == ObenkyoTab.HOME &&
        settings.hasCompletedOnboarding &&
        !settings.hasSeenHomeTour &&
        !tourDismissed &&
        launcherState == null

    SharedTransitionLayout {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.canvasBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isLargeScreen && activeTab != null) {
                        ObenkyoNavigationRail(
                            currentTab = activeTab,
                            onSelectTab = ::switchTab
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = initialRoute,
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing),
                            enterTransition = {
                                if (!motionEnabled) fadeIn(snap()) else {
                                    val fromTab = tabIndexOf(initialState)
                                    val toTab = tabIndexOf(targetState)
                                    when {
                                        fromTab >= 0 && toTab >= 0 && fromTab != toTab -> {
                                            val dir = if (toTab > fromTab) {
                                                AnimatedContentTransitionScope.SlideDirection.Left
                                            } else {
                                                AnimatedContentTransitionScope.SlideDirection.Right
                                            }
                                            slideIntoContainer(dir, ObenkyoMotion.IntOffsetSpatialSpring) + fadeIn(tween(220))
                                        }
                                        else -> slideIntoContainer(
                                            AnimatedContentTransitionScope.SlideDirection.Left,
                                            ObenkyoMotion.IntOffsetSpatialSpring
                                        ) + fadeIn(tween(240))
                                    }
                                }
                            },
                            exitTransition = {
                                if (!motionEnabled) fadeOut(snap()) else {
                                    val fromTab = tabIndexOf(initialState)
                                    val toTab = tabIndexOf(targetState)
                                    when {
                                        fromTab >= 0 && toTab >= 0 && fromTab != toTab -> {
                                            val dir = if (toTab > fromTab) {
                                                AnimatedContentTransitionScope.SlideDirection.Left
                                            } else {
                                                AnimatedContentTransitionScope.SlideDirection.Right
                                            }
                                            slideOutOfContainer(dir, ObenkyoMotion.IntOffsetSpatialSpring) + fadeOut(tween(160))
                                        }
                                        else -> fadeOut(tween(160))
                                    }
                                }
                            },
                            popEnterTransition = {
                                if (!motionEnabled) fadeIn(snap()) else {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        ObenkyoMotion.IntOffsetSpatialSpring
                                    ) + fadeIn(tween(220))
                                }
                            },
                            popExitTransition = {
                                if (!motionEnabled) fadeOut(snap()) else {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        ObenkyoMotion.IntOffsetSpatialSpring
                                    ) + fadeOut(tween(180))
                                }
                            }
                        ) {
                            composable<ObenkyoRoute.Onboarding> {
                                OnboardingScreen(
                                    repository = repository,
                                    onCompleted = {
                                        navController.navigate(ObenkyoRoute.Home) {
                                            popUpTo<ObenkyoRoute.Onboarding> { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<ObenkyoRoute.Home> {
                                HomeScreen(
                                    repository = repository,
                                    onOpenSearch = { navController.navigate(ObenkyoRoute.GlobalSearch()) },
                                    onOpenPracticeLauncher = { mod, delivery -> launcherState = mod to delivery },
                                    onOpenWeakFlashcards = {
                                        navController.navigate(
                                            ObenkyoRoute.FlashcardDeck(
                                                module = StudyModule.KANJI.name,
                                                weakOnly = true
                                            )
                                        )
                                    },
                                    onOpenFlashcardsDeck = { mod, cat ->
                                        navController.navigate(
                                            ObenkyoRoute.FlashcardDeck(
                                                module = mod.name,
                                                categoryParam = cat
                                            )
                                        )
                                    },
                                    onOpenQuickQuiz = { mod, cat ->
                                        val inputMode = if (mod == StudyModule.VOCAB && settings.defaultTestMode == TestInputMode.HANDWRITING_DRAW) {
                                            TestInputMode.MULTIPLE_CHOICE.code
                                        } else {
                                            settings.defaultTestMode.code
                                        }
                                        navController.navigate(
                                            ObenkyoRoute.ActiveTest(
                                                module = mod.name,
                                                categoryParam = cat,
                                                inputMode = inputMode,
                                                algorithm = settings.defaultAlgorithm.code,
                                                questionCount = settings.defaultQuizLength
                                            )
                                        )
                                    },
                                    onOpenKana = { script ->
                                        navController.navigate(ObenkyoRoute.KanaTable(script.name))
                                    },
                                    onOpenKanjiExplorer = { lvl ->
                                        navController.navigate(ObenkyoRoute.KanjiExplorer(initialBucket = lvl))
                                    },
                                    onOpenCourses = { switchTab(ObenkyoTab.COURSES) },
                                    onHeroBounds = { heroBounds = it },
                                    onWotdBounds = { wotdBounds = it },
                                    onBottomBarVisibilityChange = { bottomBarScrollVisible = it }
                                )
                            }

                            composable<ObenkyoRoute.Courses> {
                                CoursesScreen(
                                    repository = repository,
                                    onOpenKana = { script ->
                                        navController.navigate(ObenkyoRoute.KanaTable(script.name))
                                    },
                                    onOpenKanji = { lvl -> navController.navigate(ObenkyoRoute.KanjiExplorer(initialBucket = lvl)) },
                                    onOpenKanjiDetail = { ch -> navController.navigate(ObenkyoRoute.KanjiDetail(ch)) },
                                    onOpenVocab = { navController.navigate(ObenkyoRoute.VocabExplorer()) },
                                    onOpenParticles = { navController.navigate(ObenkyoRoute.ParticlesExplorer) },
                                    onOpenGrammar = { navController.navigate(ObenkyoRoute.GrammarList) },
                                    onOpenGrammarReader = { raw, title ->
                                        navController.navigate(ObenkyoRoute.GrammarReader(raw, title))
                                    },
                                    onOpenNumbers = { navController.navigate(ObenkyoRoute.NumbersTime) },
                                    onOpenStats = { switchTab(ObenkyoTab.STATS) },
                                    onOpenPracticeLauncher = { mod, delivery -> launcherState = mod to delivery },
                                    onBottomBarVisibilityChange = { bottomBarScrollVisible = it }
                                )
                            }

                            composable<ObenkyoRoute.Stats> {
                                StatsScreen(
                                    repository = repository,
                                    onOpenPersonalList = { summary ->
                                        navController.navigate(
                                            ObenkyoRoute.PersonalListDetail(
                                                listId = summary.id,
                                                listName = summary.name,
                                                listType = summary.listType
                                            )
                                        )
                                    },
                                    onOpenWeakFlashcards = {
                                        navController.navigate(
                                            ObenkyoRoute.FlashcardDeck(
                                                module = StudyModule.KANJI.name,
                                                weakOnly = true
                                            )
                                        )
                                    },
                                    onOpenQuickSession = {
                                        launcherState = StudyModule.HIRAGANA to PracticeDelivery.FLASHCARDS
                                    },
                                    onOpenKana = { script ->
                                        navController.navigate(ObenkyoRoute.KanaTable(script.name))
                                    },
                                    onOpenKanjiJlpt = { lvl ->
                                        navController.navigate(ObenkyoRoute.KanjiExplorer(initialBucket = lvl))
                                    },
                                    onOpenVocabJlpt = { lvl ->
                                        navController.navigate(ObenkyoRoute.VocabExplorer(initialJlpt = lvl))
                                    },
                                    onBottomBarVisibilityChange = { bottomBarScrollVisible = it }
                                )
                            }

                            composable<ObenkyoRoute.Settings> {
                                SettingsScreen(
                                    repository = repository,
                                    onReplayQuickTour = {
                                        scope.launch {
                                            repository.settings.setHasSeenHomeTour(false)
                                            tourStepIndex = 0
                                            switchTab(ObenkyoTab.HOME)
                                        }
                                    },
                                    onBottomBarVisibilityChange = { bottomBarScrollVisible = it }
                                )
                            }

                        composable<ObenkyoRoute.GlobalSearch> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.GlobalSearch>()
                            GlobalSearchScreen(
                                initialQuery = r.initialQuery,
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onOpenKanji = { ch -> navController.navigate(ObenkyoRoute.KanjiDetail(ch)) },
                                onOpenKana = { script -> navController.navigate(ObenkyoRoute.KanaTable(script.name)) },
                                onOpenGrammar = { raw, title ->
                                    navController.navigate(ObenkyoRoute.GrammarReader(raw, title))
                                }
                            )
                        }

                        composable<ObenkyoRoute.KanaTable> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.KanaTable>()
                            val script = ScriptType.entries.firstOrNull { it.name == r.script } ?: ScriptType.HIRAGANA
                            KanaTableScreen(
                                initialScript = script,
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onStartFlashcards = { mod ->
                                    navController.navigate(ObenkyoRoute.FlashcardDeck(module = mod.name))
                                },
                                onStartQuiz = { mod ->
                                    launcherState = mod to PracticeDelivery.QUIZ
                                }
                            )
                        }

                        composable<ObenkyoRoute.KanjiExplorer> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.KanjiExplorer>()
                            val grouping = KanjiGrouping.entries.firstOrNull { it.name == r.initialGrouping } ?: KanjiGrouping.JLPT
                            KanjiExplorerScreen(
                                initialGrouping = grouping,
                                initialBucket = r.initialBucket,
                                repository = repository,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@composable,
                                onBack = { navController.popBackStack() },
                                onOpenDetail = { ch -> navController.navigate(ObenkyoRoute.KanjiDetail(ch)) },
                                onStartFlashcards = { cat, grp, listId ->
                                    navController.navigate(
                                        ObenkyoRoute.FlashcardDeck(
                                            module = StudyModule.KANJI.name,
                                            categoryParam = cat,
                                            groupMode = grp,
                                            personalListId = listId
                                        )
                                    )
                                },
                                onStartQuiz = { cat, grp, listId ->
                                    navController.navigate(
                                        ObenkyoRoute.ActiveTest(
                                            module = StudyModule.KANJI.name,
                                            categoryParam = cat,
                                            groupMode = grp,
                                            inputMode = settings.defaultTestMode.code,
                                            algorithm = settings.defaultAlgorithm.code,
                                            questionCount = settings.defaultQuizLength,
                                            personalListId = listId
                                        )
                                    )
                                }
                            )
                        }

                        composable<ObenkyoRoute.KanjiDetail> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.KanjiDetail>()
                            KanjiDetailScreen(
                                kanjiChar = r.kanjiChar,
                                repository = repository,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@composable,
                                onBack = { navController.popBackStack() },
                                onOpenComponentKanji = { ch -> navController.navigate(ObenkyoRoute.KanjiDetail(ch)) },
                                onPracticeSingleDraw = { ch ->
                                    navController.navigate(
                                        ObenkyoRoute.ActiveTest(
                                            module = StudyModule.KANJI.name,
                                            categoryParam = ch,
                                            inputMode = TestInputMode.HANDWRITING_DRAW.code,
                                            algorithm = SelectionAlgorithm.EVERY_ONCE.code,
                                            questionCount = 1,
                                            focusKeysCsv = ch
                                        )
                                    )
                                }
                            )
                        }

                        composable<ObenkyoRoute.VocabExplorer> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.VocabExplorer>()
                            VocabExplorerScreen(
                                initialJlpt = r.initialJlpt,
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onStartFlashcards = { cat, grp, listId ->
                                    navController.navigate(
                                        ObenkyoRoute.FlashcardDeck(
                                            module = StudyModule.VOCAB.name,
                                            categoryParam = cat,
                                            groupMode = grp,
                                            personalListId = listId
                                        )
                                    )
                                },
                                onStartQuiz = { cat, grp, listId ->
                                    navController.navigate(
                                        ObenkyoRoute.ActiveTest(
                                            module = StudyModule.VOCAB.name,
                                            categoryParam = cat,
                                            groupMode = grp,
                                            inputMode = if (settings.defaultTestMode == TestInputMode.HANDWRITING_DRAW) {
                                                TestInputMode.MULTIPLE_CHOICE.code
                                            } else {
                                                settings.defaultTestMode.code
                                            },
                                            algorithm = settings.defaultAlgorithm.code,
                                            questionCount = settings.defaultQuizLength,
                                            personalListId = listId
                                        )
                                    )
                                }
                            )
                        }

                        composable<ObenkyoRoute.ParticlesExplorer> {
                            ParticlesScreen(
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onStartParticleQuiz = {
                                    navController.navigate(
                                        ObenkyoRoute.ActiveTest(
                                            module = StudyModule.PARTICLES.name,
                                            inputMode = TestInputMode.MULTIPLE_CHOICE.code,
                                            questionCount = 10
                                        )
                                    )
                                }
                            )
                        }

                        composable<ObenkyoRoute.GrammarList> {
                            GrammarListScreen(
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onOpenLesson = { raw, title ->
                                    navController.navigate(ObenkyoRoute.GrammarReader(raw, title))
                                }
                            )
                        }

                        composable<ObenkyoRoute.GrammarReader> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.GrammarReader>()
                            GrammarReaderScreen(
                                rawName = r.rawName,
                                title = r.title,
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onNavigateChapter = { raw, title ->
                                    navController.navigate(ObenkyoRoute.GrammarReader(raw, title)) {
                                        popUpTo<ObenkyoRoute.GrammarReader> { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable<ObenkyoRoute.NumbersTime> {
                            NumbersTimeScreen(
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onStartNumbersFlashcards = {
                                    navController.navigate(ObenkyoRoute.FlashcardDeck(module = StudyModule.NUMBERS.name))
                                },
                                onStartNumbersQuiz = {
                                    launcherState = StudyModule.NUMBERS to PracticeDelivery.QUIZ
                                }
                            )
                        }

                        composable<ObenkyoRoute.PersonalListDetail> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.PersonalListDetail>()
                            PersonalListDetailScreen(
                                listId = r.listId,
                                listName = r.listName,
                                listType = r.listType,
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onOpenKanjiDetail = { ch -> navController.navigate(ObenkyoRoute.KanjiDetail(ch)) },
                                onStartFlashcards = {
                                    val mod = if (r.listType == "KANJI") StudyModule.KANJI else StudyModule.VOCAB
                                    navController.navigate(
                                        ObenkyoRoute.FlashcardDeck(
                                            module = mod.name,
                                            groupMode = "PERSONAL",
                                            personalListId = r.listId
                                        )
                                    )
                                },
                                onStartQuiz = {
                                    val mod = if (r.listType == "KANJI") StudyModule.KANJI else StudyModule.VOCAB
                                    navController.navigate(
                                        ObenkyoRoute.ActiveTest(
                                            module = mod.name,
                                            groupMode = "PERSONAL",
                                            personalListId = r.listId,
                                            inputMode = TestInputMode.MULTIPLE_CHOICE.code,
                                            questionCount = 15
                                        )
                                    )
                                }
                            )
                        }

                        composable<ObenkyoRoute.FlashcardDeck> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.FlashcardDeck>()
                            FlashcardDeckScreen(
                                moduleName = r.module,
                                categoryParam = r.categoryParam,
                                groupMode = r.groupMode,
                                personalListId = r.personalListId,
                                weakOnly = r.weakOnly,
                                repository = repository,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<ObenkyoRoute.ActiveTest> { entry ->
                            val r = entry.toRoute<ObenkyoRoute.ActiveTest>()
                            ActiveTestScreen(
                                moduleName = r.module,
                                categoryParam = r.categoryParam,
                                groupMode = r.groupMode,
                                inputModeCode = r.inputMode,
                                algorithmCode = r.algorithm,
                                questionCount = r.questionCount,
                                personalListId = r.personalListId,
                                focusKeysCsv = r.focusKeysCsv,
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onDrillMissedFlashcards = { modName, keysCsv ->
                                    navController.navigate(
                                        ObenkyoRoute.FlashcardDeck(
                                            module = modName,
                                            categoryParam = keysCsv
                                        )
                                    )
                                }
                            )
                        }
                    }

                    if (!isLargeScreen && activeTab != null) {
                        ObenkyoFloatingBottomBar(
                            currentTab = activeTab,
                            visible = bottomBarScrollVisible,
                            onSelectTab = ::switchTab,
                            onCoursesTabBounds = { coursesTabBounds = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showHomeTour,
                enter = fadeIn(if (motionEnabled) tween(140) else snap()),
                exit = fadeOut(if (motionEnabled) tween(110) else snap())
            ) {
                val dismissTour: () -> Unit = {
                    tourDismissed = true
                    scope.launch { repository.settings.setHasSeenHomeTour(true) }
                }
                val steps = listOf(
                    SpotlightStepData(
                        title = t(R.string.ui_tour_s1_title),
                        body = t(R.string.ui_tour_s1_body),
                        targetRect = heroBounds
                    ),
                    SpotlightStepData(
                        title = t(R.string.ui_tour_s2_title),
                        body = t(R.string.ui_tour_s2_body),
                        targetRect = wotdBounds
                    ),
                    SpotlightStepData(
                        title = t(R.string.ui_tour_s3_title),
                        body = t(R.string.ui_tour_s3_body),
                        targetRect = coursesTabBounds
                    )
                )
                AnimatedSpotlightOverlay(
                    steps = steps,
                    currentIndex = tourStepIndex.coerceIn(0, steps.lastIndex),
                    nextLabel = t(R.string.ui_tour_next),
                    doneLabel = t(R.string.ui_tour_done),
                    skipLabel = t(R.string.ui_skip),
                    onNext = {
                        if (tourStepIndex + 1 < steps.size) {
                            tourStepIndex += 1
                        } else {
                            dismissTour()
                        }
                    },
                    onSkip = dismissTour
                )
            }
        }
        }
    }

    launcherState?.let { (mod, delivery) ->
        PracticeLauncherSheet(
            initialModule = mod,
            initialDelivery = delivery,
            defaultAlgorithm = settings.defaultAlgorithm,
            defaultInputMode = settings.defaultTestMode,
            defaultCount = settings.defaultQuizLength,
            personalLists = personalLists,
            onDismiss = { launcherState = null },
            onLaunchFlashcards = { module, cat, groupMode, listId, weakOnly ->
                launcherState = null
                navController.navigate(
                    ObenkyoRoute.FlashcardDeck(
                        module = module.name,
                        categoryParam = cat,
                        groupMode = groupMode,
                        personalListId = listId,
                        weakOnly = weakOnly
                    )
                )
            },
            onLaunchQuiz = { module, cat, groupMode, inputMode, algo, count, listId ->
                launcherState = null
                navController.navigate(
                    ObenkyoRoute.ActiveTest(
                        module = module.name,
                        categoryParam = cat,
                        groupMode = groupMode,
                        inputMode = inputMode.code,
                        algorithm = algo.code,
                        questionCount = count,
                        personalListId = listId
                    )
                )
            }
        )
    }
}

private fun tabIndexOf(entry: NavBackStackEntry): Int = when {
    entry.destination.hasRoute<ObenkyoRoute.Home>() -> 0
    entry.destination.hasRoute<ObenkyoRoute.Courses>() -> 1
    entry.destination.hasRoute<ObenkyoRoute.Stats>() -> 2
    entry.destination.hasRoute<ObenkyoRoute.Settings>() -> 3
    else -> -1
}
