package com.nocturne.music

import com.nocturne.music.core.ui.backdropSource
import com.nocturne.music.core.utils.NocturneLog
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.foundation.background
import com.nocturne.music.core.components.ProgressiveArtworkCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Surface
import androidx.core.view.WindowCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.nocturne.music.core.ui.LocalHazeState
import com.nocturne.music.core.ui.FrozenPlayerGlass
import com.nocturne.music.core.ui.LocalFrozenPlayerGlass
import com.nocturne.music.core.ui.frozenPlayerGlassSource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nocturne.music.core.components.BottomNavItem
import com.nocturne.music.core.components.BottomNavigationBar
import com.nocturne.music.core.playback.PlaybackController
import com.nocturne.music.core.updater.UpdateManager
import com.nocturne.music.features.category.CategoryScreen
import com.nocturne.music.features.player.PlayerScreen
import com.nocturne.music.features.profile.ProfileScreen
import com.nocturne.music.theme.NocturneTheme
import com.nocturne.music.theme.NocturneThemeColors
import com.nocturne.music.ui.main.AppViewModel
import com.nocturne.music.features.player.FluidMorphCurve
import com.nocturne.music.features.player.MiniPlayerEntryMode
import com.nocturne.music.features.player.UnifiedPlayerOverlay
import com.nocturne.music.features.player.computeMorphBackdropDimAlpha
import com.nocturne.music.features.player.phaseProgress
import com.nocturne.music.features.player.rememberPlayerMorphController
import androidx.compose.ui.draw.drawBehind
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var playbackController: PlaybackController
    @Inject lateinit var updateManager: UpdateManager
    @Inject lateinit var userAccountManager: com.nocturne.music.core.data.local.UserAccountManager
    @Inject lateinit var musicService: com.nocturne.music.core.music.MusicService
    @Inject lateinit var userPreferencesManager: com.nocturne.music.core.data.local.UserPreferencesManager
    @Inject lateinit var jadooDspManager: com.nocturne.music.core.audio.dsp.JadooDspManager

    private val appViewModel: AppViewModel by lazy {
        androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java]
    }

    /**
     * Requests the display mode with the highest refresh rate that keeps the current resolution
     * (e.g. 120 Hz on a 120 Hz phone), so the app's VSYNC-driven Compose animations (swipe
     * carousel, cover motion, ambient/mesh backgrounds) are sampled at the panel's real refresh
     * rate instead of being capped to 60 Hz by a default mode. Best-effort: ignored by devices or
     * OEM policies that do not allow per-app mode selection.
     */
    private fun applyHighestRefreshRate() {
        runCatching {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val currentMode = display.mode ?: return
            val modes = display.supportedModes.map { mode ->
                com.nocturne.music.core.utils.DisplayModeSummary(
                    id = mode.modeId,
                    width = mode.physicalWidth,
                    height = mode.physicalHeight,
                    refreshRate = mode.refreshRate,
                )
            }
            val best = com.nocturne.music.core.utils.pickHighestRefreshRateMode(
                modes = modes,
                currentWidth = currentMode.physicalWidth,
                currentHeight = currentMode.physicalHeight,
            ) ?: return
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != best.id) {
                attrs.preferredDisplayModeId = best.id
                window.attributes = attrs
            }
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _: Boolean ->
        requestIgnoreBatteryOptimizations()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Explicit dark baseline avoids EdgeToEdge's auto-style configuration-change view
        // re-applying light system bars on rotation; Paper applies its light style per destination.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        applyHighestRefreshRate()

        if (intent?.getBooleanExtra("open_player", false) == true ||
            intent?.action == "android.intent.action.MUSIC_PLAYER" ||
            intent?.hasCategory(Intent.CATEGORY_APP_MUSIC) == true) {
            if (!playbackController.playbackState.value.nowPlaying.title.isNullOrBlank()) {
                appViewModel.setPlayerMaximized(true)
            }
        }

        NocturneThemeColors.theme = userPreferencesManager.themeMode

        setContent {
            val themeMode by userPreferencesManager.themeModeFlow.collectAsStateWithLifecycle()
            NocturneTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = com.nocturne.music.core.components.editorial.EditorialColors.canvas
                ) {
                    NocturneApp(playbackController, appViewModel, userAccountManager, userPreferencesManager, updateManager, jadooDspManager)
                }
            }
        }

        // ── Deferred non-critical startup work ──
        // Everything below waits for the first frame so cold start stays responsive.
        // NOTE: lifecycleScope has NO Compose MonotonicFrameClock, so withFrameNanos here
        // throws IllegalStateException and crashed every cold start — Handler.post defers
        // until after the first frame is drawn instead.
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            lifecycleScope.launch {
                try {
                    updateManager.checkForUpdates(BuildConfig.VERSION_CODE)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    com.nocturne.music.core.utils.NocturneLog.w("MainActivity", "Update check failed: ${com.nocturne.music.core.utils.NocturneLog.describe(e)}")
                }

                // Request notification permission for Android 13+ (first launch only)
                val needsNotificationPermission = withContext(Dispatchers.IO) {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                }
                if (needsNotificationPermission) {
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    requestIgnoreBatteryOptimizations()
                }
            }
        }
    }

    private fun requestIgnoreBatteryOptimizations() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        lifecycleScope.launch {
            val shouldPrompt = withContext(Dispatchers.IO) {
                val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
                powerManager != null && !powerManager.isIgnoringBatteryOptimizations(packageName)
            }
            if (shouldPrompt) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (e: Exception) {
                    com.nocturne.music.core.utils.NocturneLog.w("MainActivity", "Direct battery prompt failed, falling back to settings: ${com.nocturne.music.core.utils.NocturneLog.describe(e)}")
                    try {
                        val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        startActivity(fallbackIntent)
                    } catch (e2: Exception) {
                        com.nocturne.music.core.utils.NocturneLog.w("MainActivity", "Battery settings unavailable: ${com.nocturne.music.core.utils.NocturneLog.describe(e2)}")
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        playbackController.playerUiVisible = true
        com.nocturne.music.core.sources.monochrome.MonochromeSessionManager.onAppForegrounded()
    }

    override fun onStop() {
        playbackController.playerUiVisible = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_player", false) ||
            intent.action == "android.intent.action.MUSIC_PLAYER" ||
            intent.hasCategory(Intent.CATEGORY_APP_MUSIC)) {
            if (!playbackController.playbackState.value.nowPlaying.title.isNullOrBlank()) {
                appViewModel.setPlayerMaximized(true)
            }
        }
    }
}

fun NavController.safeNavigate(route: String, popUpRoute: String? = null) {
    try {
        navigate(route) {
            launchSingleTop = true
            popUpRoute?.let {
                popUpTo(it) { inclusive = true }
            }
        }
    } catch (e: Exception) {
        com.nocturne.music.core.utils.NocturneLog.w("Nocturne", "Operation failed", e)
    }
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun NocturneApp(
    playbackController: PlaybackController,
    appViewModel: AppViewModel,
    userAccountManager: com.nocturne.music.core.data.local.UserAccountManager,
    userPreferencesManager: com.nocturne.music.core.data.local.UserPreferencesManager,
    updateManager: UpdateManager,
    dspManager: com.nocturne.music.core.audio.dsp.JadooDspManager
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "splash"

    // Paper is the light editorial theme. Its status/navigation icon contrast follows whether
    // the current destination uses the light editorial surfaces or a dark legacy surface.
    // The full-screen Now Playing overlay is always dark/artwork-backed, so it keeps light icons
    // even when it was opened over a Paper editorial tab.
    val activeThemeForBars = NocturneThemeColors.theme
    val morphController = rememberPlayerMorphController()
    val editorialLightBars = activeThemeForBars == com.nocturne.music.theme.AppThemeMode.PAPER && (
        currentRoute in setOf("home", "browse", "radio", "library", "search") ||
            currentRoute.startsWith("library/")
        ) && !morphController.isVisible
    val barIconView = androidx.compose.ui.platform.LocalView.current
    val barIconActivity = androidx.compose.runtime.remember(barIconView) {
        (barIconView.context as? ComponentActivity) ?: generateSequence(barIconView.context) {
            (it as? android.content.ContextWrapper)?.baseContext
        }.firstNotNullOfOrNull { it as? ComponentActivity }
    }
    val useEditorialLightBars = activeThemeForBars == com.nocturne.music.theme.AppThemeMode.PAPER &&
        editorialLightBars
    val applySystemBarContrast: () -> Unit = androidx.compose.runtime.remember(
        useEditorialLightBars,
        barIconActivity,
    ) {
        {
            barIconActivity?.let { activity ->
                // Dark themes, Now Playing and dark legacy pages use light system-bar icons;
                // Paper's light editorial surfaces switch to dark icons so clocks and controls
                // stay readable.
                val transparent = android.graphics.Color.TRANSPARENT
                if (useEditorialLightBars) {
                    activity.enableEdgeToEdge(
                        statusBarStyle = androidx.activity.SystemBarStyle.light(transparent, transparent),
                        navigationBarStyle = androidx.activity.SystemBarStyle.light(transparent, transparent),
                    )
                } else {
                    activity.enableEdgeToEdge(
                        statusBarStyle = androidx.activity.SystemBarStyle.dark(transparent),
                        navigationBarStyle = androidx.activity.SystemBarStyle.dark(transparent),
                    )
                }
            }
        }
    }
    LaunchedEffect(applySystemBarContrast) { applySystemBarContrast() }
    val barsLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(barsLifecycleOwner, applySystemBarContrast) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                applySystemBarContrast()
            }
        }
        barsLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { barsLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    var previousRoute by remember { mutableStateOf(currentRoute) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != previousRoute) {
            previousRoute = currentRoute
        }
    }

    var isHistoryDrawerOpen by remember { mutableStateOf(false) }
    var isLoadingTrack by remember { mutableStateOf(false) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    val isPlayerMaximizedByVm by appViewModel.isPlayerMaximized.collectAsStateWithLifecycle()

    val isPlayerOpen by remember {
        androidx.compose.runtime.derivedStateOf { morphController.isVisible }
    }
    val isFullPlayerCoveredState = remember {
        androidx.compose.runtime.derivedStateOf { morphController.currentProgress > 0.90f }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        val activity = context as? ComponentActivity
        if (activity?.intent?.getBooleanExtra("open_update", false) == true) {
            navController.safeNavigate("check_update")
            activity.intent?.removeExtra("open_update")
        }
    }

    val bottomNavItems = remember {
        listOf(
            BottomNavItem("Home", Icons.Rounded.Home, "home"),
            BottomNavItem("New", Icons.Rounded.GridView, "browse"),
            BottomNavItem("Radio", Icons.Rounded.Sensors, "radio"),
            BottomNavItem("Library", Icons.Rounded.LibraryMusic, "library"),
            BottomNavItem("Search", Icons.Rounded.Search, "search")
        )
    }
    val bottomNavRoutes = remember(bottomNavItems) { bottomNavItems.map { it.route }.toSet() }

    val navigatePrimary: (String) -> Unit = { route ->
        appViewModel.setRoute(route)
        if (route == "search") {
            appViewModel.triggerSearchTabReset()
        }
        if (route != currentRoute) {
            if (route == "home") {
                navController.popBackStack("home", inclusive = false, saveState = true)
            } else {
                navController.navigate(route) {
                    popUpTo("home") {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = (route != "search")
                }
            }
        }
    }
    val navigateToCategory: (String, String, String?) -> Unit = { title, browseId, params ->
        val encTitle = android.net.Uri.encode(title)
        val encBrowseId = android.net.Uri.encode(browseId)
        val encParams = android.net.Uri.encode(params.orEmpty())
        navController.safeNavigate("category/$encTitle?browseId=$encBrowseId&params=$encParams")
    }
    val navigateToProfile: () -> Unit = { navController.safeNavigate("profile") }
    val navigateToSearchTab: () -> Unit = { navigatePrimary("search") }

    val isSelectionModeActive by appViewModel.isSelectionModeActive.collectAsStateWithLifecycle()
    val isSecondaryScreen = currentRoute?.startsWith("category/") == true ||
                            currentRoute == "liked_songs" ||
                            currentRoute == "history" ||
                            currentRoute?.startsWith("library/") == true ||
                            currentRoute?.startsWith("playlist/") == true ||
                            currentRoute?.startsWith("album/") == true ||
                            currentRoute?.startsWith("artist/") == true ||
                            currentRoute?.startsWith("remote_playlist/") == true

    // Universal Robust Immersive Controller for secondary screens (detail, artist, category, album)
    val mainView = androidx.compose.ui.platform.LocalView.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val latestIsPlayerOpen by androidx.compose.runtime.rememberUpdatedState(isPlayerOpen)
    val latestShouldHideStatusBar by androidx.compose.runtime.rememberUpdatedState(
        isSecondaryScreen && currentRoute != "history"
    )

    val immersiveWindow = androidx.compose.runtime.remember(mainView) {
        (mainView.context as? android.app.Activity)?.window ?: generateSequence(mainView.context) {
            (it as? android.content.ContextWrapper)?.baseContext
        }.firstNotNullOfOrNull { it as? android.app.Activity }?.window
    }
    val immersiveController = androidx.compose.runtime.remember(immersiveWindow, mainView) {
        val decorView = immersiveWindow?.decorView
        immersiveWindow?.let { androidx.core.view.WindowCompat.getInsetsController(it, decorView ?: mainView) }?.apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    LaunchedEffect(isPlayerOpen, isSecondaryScreen, currentRoute) {
        if (!isPlayerOpen) {
            com.nocturne.music.core.utils.StatusBarVisibilityCoordinator.apply(
                window = immersiveWindow,
                controller = immersiveController,
                hide = isSecondaryScreen && currentRoute != "history",
                force = false,
            )
        }
    }

    DisposableEffect(immersiveWindow, immersiveController, mainView, lifecycleOwner) {
        val decorView = immersiveWindow?.decorView
        fun reassertIfNeeded() {
            if (!latestIsPlayerOpen) {
                val shouldHide = latestShouldHideStatusBar
                com.nocturne.music.core.utils.StatusBarVisibilityCoordinator.apply(
                    window = immersiveWindow,
                    controller = immersiveController,
                    hide = shouldHide,
                    force = shouldHide,
                )
            }
        }

        val focusListener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) reassertIfNeeded()
        }
        try {
            decorView?.viewTreeObserver?.addOnWindowFocusChangeListener(focusListener)
        } catch (_: Exception) {}

        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                reassertIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            try {
                val observer = decorView?.viewTreeObserver
                if (observer?.isAlive == true) {
                    observer.removeOnWindowFocusChangeListener(focusListener)
                }
            } catch (_: Exception) {}
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    // Re-assert immersive status bar hiding after player minimize animation finishes
    LaunchedEffect(isPlayerOpen, isSecondaryScreen, currentRoute) {
        if (!isPlayerOpen && isSecondaryScreen && currentRoute != "history") {
            kotlinx.coroutines.delay(420)
            com.nocturne.music.core.utils.StatusBarVisibilityCoordinator.apply(
                window = immersiveWindow,
                controller = immersiveController,
                hide = true,
            )
        }
    }
    val playbackState = playbackController.playbackState.collectAsStateWithLifecycle()
    val hasTrack by remember { androidx.compose.runtime.derivedStateOf { playbackState.value.currentMediaItem != null } }
    val isAbout = currentRoute == "about" || currentRoute == "sources"
    val showBottomNav = ((currentRoute in bottomNavRoutes) || (isSecondaryScreen && hasTrack)) && !isAbout
    val hazeState = remember { HazeState() }
    val frozenPlayerGlass = remember(currentRoute, hasTrack) { FrozenPlayerGlass() }
    val canPreparePlayerGlass by remember(hasTrack, morphController) {
        androidx.compose.runtime.derivedStateOf { hasTrack && !morphController.isVisible }
    }

    LaunchedEffect(isPlayerMaximizedByVm, hasTrack, isSecondaryScreen) {
        if (isPlayerMaximizedByVm && hasTrack) {
            if (isHistoryDrawerOpen) isHistoryDrawerOpen = false
            appViewModel.setPlayerMaximized(false)
            // The docked mini-player is always the full-width capsule; the morph starts from it.
            morphController.expand(coroutineScope, MiniPlayerEntryMode.PILL_FULL_WIDTH)
        } else if (!hasTrack && morphController.isVisible) {
            morphController.snapCollapsed(coroutineScope)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = com.nocturne.music.core.components.editorial.EditorialColors.canvas
    ) { innerPadding ->
        // Edge-to-edge app: children manage their own insets, but Scaffold's padding is
        // still applied so gesture-nav areas are never drawn under.
        Box(modifier = Modifier.fillMaxSize().then(Modifier.padding(innerPadding))) {
            CompositionLocalProvider(
                LocalHazeState provides hazeState,
                LocalFrozenPlayerGlass provides frozenPlayerGlass,
                com.nocturne.music.features.player.LocalFullPlayerCoveredState provides isFullPlayerCoveredState,
            ) {
                // 1. Main Navigation Layer (scales down 1.0 -> 0.94 and dims smoothly as player expands)
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        if (isFullPlayerCoveredState.value) hideFromAccessibility()
                    }
                    .graphicsLayer {
                        val p = morphController.currentProgress
                        if (p >= 0.85f) {
                            alpha = 0f
                        } else {
                            alpha = 1f
                            // Keep NavHost stationary while dock Haze blur is active [0..0.48]
                            // so Haze RenderEffect blur never flickers on drag/expand start.
                            val eased = FluidMorphCurve.transform(phaseProgress(p, 0.48f, 1.0f))
                            val s = 1f - 0.065f * eased
                            scaleX = s
                            scaleY = s
                            translationY = -6.dp.toPx() * eased
                        }
                    }
                    .backdropSource(state = hazeState)
                    .frozenPlayerGlassSource(frozenPlayerGlass, canPreparePlayerGlass) {
                        hasTrack && !morphController.isVisible
                    },
                enterTransition = { fadeIn(tween(300)) + scaleIn(initialScale = 0.95f, animationSpec = tween(300)) },
                exitTransition = { fadeOut(tween(300)) + scaleOut(targetScale = 0.95f, animationSpec = tween(300)) },
                popEnterTransition = { fadeIn(tween(300)) + scaleIn(initialScale = 0.95f, animationSpec = tween(300)) },
                popExitTransition = { fadeOut(tween(300)) + scaleOut(targetScale = 0.95f, animationSpec = tween(300)) }
            ) {
                composable(
                    route = "home"
                ) {
                    com.nocturne.music.features.home.ListenNowScreen(
                        onTrackLoadingChanged = { loading -> isLoadingTrack = loading },
                        onArtistNavigate = { browseId -> navController.safeNavigate("artist/$browseId") },
                        onAlbumNavigate = { browseId -> navController.safeNavigate("album/$browseId") },
                        onPlaylistNavigate = { browseId -> navController.safeNavigate("remote_playlist/$browseId") },
                        onLikedSongsNavigate = { navController.safeNavigate("liked_songs") },
                        onDownloadedPlaylistNavigate = { playlistId -> navController.safeNavigate("playlist/$playlistId") },
                        onProfileClick = navigateToProfile,
                        onBrowseClick = { navigatePrimary("browse") },
                    )
                }
                composable("browse") {
                    com.nocturne.music.features.search.EditorialBrowseScreen(
                        onCategoryNavigate = navigateToCategory,
                        onSearchClick = navigateToSearchTab,
                    )
                }
                composable("radio") {
                    com.nocturne.music.features.home.RadioScreen(
                        onTrackLoadingChanged = { loading -> isLoadingTrack = loading },
                        onArtistNavigate = { browseId -> navController.safeNavigate("artist/$browseId") },
                        onAlbumNavigate = { browseId -> navController.safeNavigate("album/$browseId") },
                        onPlaylistNavigate = { browseId -> navController.safeNavigate("remote_playlist/$browseId") },
                        onBrowseClick = { navigatePrimary("browse") },
                    )
                }
                composable("search") {
                    com.nocturne.music.features.search.EditorialSearchScreen(
                        onTrackPlay = { loading -> isLoadingTrack = loading },
                        onCategoryNavigate = navigateToCategory,
                        onArtistNavigate = { browseId -> navController.safeNavigate("artist/$browseId") },
                        onAlbumNavigate = { browseId -> navController.safeNavigate("album/$browseId") },
                        onPlaylistNavigate = { browseId -> navController.safeNavigate("remote_playlist/$browseId") },
                        onProfileClick = navigateToProfile,
                    )
                }
                composable(
                    route = "category/{categoryName}?browseId={browseId}&params={params}",
                    arguments = listOf(
                        androidx.navigation.navArgument("categoryName") { type = androidx.navigation.NavType.StringType },
                        androidx.navigation.navArgument("browseId") {
                            type = androidx.navigation.NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        androidx.navigation.navArgument("params") {
                            type = androidx.navigation.NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val categoryName = backStackEntry.arguments?.getString("categoryName")?.let { str ->
                        android.net.Uri.decode(str)
                    } ?: "Trending"
                    val browseId = backStackEntry.arguments?.getString("browseId")?.let { str ->
                        android.net.Uri.decode(str).takeIf { it.isNotBlank() }
                    }
                    val params = backStackEntry.arguments?.getString("params")?.let { str ->
                        android.net.Uri.decode(str).takeIf { it.isNotBlank() }
                    }
                    CategoryScreen(
                        categoryName = categoryName,
                        browseId = browseId,
                        params = params,
                        onBackClick = { navController.popBackStack() },
                        onTrackPlay = { loading -> isLoadingTrack = loading },
                        onArtistNavigate = { bId -> navController.safeNavigate("artist/$bId") },
                        onAlbumNavigate = { bId -> navController.safeNavigate("album/$bId") },
                        onPlaylistNavigate = { bId -> navController.safeNavigate("remote_playlist/$bId") }
                    )
                }
                composable("library") {
                    com.nocturne.music.features.library.EditorialLibraryScreen(
                        onNavigateToLikedSongs = { navController.safeNavigate("liked_songs") },
                        onNavigateToPlaylist = { playlistId -> navController.safeNavigate("playlist/$playlistId") },
                        onNavigateToCollection = { collection -> navController.safeNavigate("library/$collection") },
                        onNavigateToArtist = { artistName ->
                            navController.safeNavigate("artist/${android.net.Uri.encode(artistName)}")
                        },
                        onNavigateToProfile = navigateToProfile,
                        onNavigateToSearch = navigateToSearchTab,
                        onNavigateToHistory = { navController.safeNavigate("history") },
                    )
                }
                composable(
                    route = "library/{collection}",
                    arguments = listOf(androidx.navigation.navArgument("collection") { type = androidx.navigation.NavType.StringType }),
                ) { backStackEntry ->
                    val collection = backStackEntry.arguments?.getString("collection") ?: "playlists"
                    com.nocturne.music.features.library.LibraryCollectionScreen(
                        collection = collection,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToLikedSongs = { navController.safeNavigate("liked_songs") },
                        onNavigateToPlaylist = { playlistId -> navController.safeNavigate("playlist/$playlistId") },
                        onNavigateToArtist = { artistName ->
                            navController.safeNavigate("artist/${android.net.Uri.encode(artistName)}")
                        },
                        onNavigateToSearch = navigateToSearchTab,
                    )
                }
                composable("history") {
                    com.nocturne.music.features.history.HistoryScreen(
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToArtist = { artistName ->
                            navController.safeNavigate("artist/${android.net.Uri.encode(artistName)}")
                        },
                        onNavigateToAlbum = { albumId ->
                            navController.safeNavigate("album/${android.net.Uri.encode(albumId)}")
                        }
                    )
                }
                composable(
                    route = "liked_songs"
                ) {
                    com.nocturne.music.features.library.LikedSongsScreen(
                        onNavigateBack = { navController.popBackStack() },
                        playbackController = playbackController,
                        isSelectionModeActive = isSelectionModeActive,
                        onSelectionModeChange = { active -> appViewModel.setSelectionModeActive(active) },
                        onAlbumNavigate = { albumId -> navController.navigate("album/$albumId") },
                        onPlaylistNavigate = { playlistId -> navController.navigate("remote_playlist/$playlistId") }
                    )
                }
                composable(
                    route = "playlist/{playlistId}",
                    arguments = listOf(androidx.navigation.navArgument("playlistId") { type = androidx.navigation.NavType.LongType })
                ) {
                    com.nocturne.music.features.library.PlaylistScreen(
                        onNavigateBack = { navController.popBackStack() },
                        playbackController = playbackController,
                        isSelectionModeActive = isSelectionModeActive,
                        onSelectionModeChange = { active -> appViewModel.setSelectionModeActive(active) }
                    )
                }
                composable("profile") { 
                    ProfileScreen(
                        hazeState = hazeState,
                        onNavigateToAbout = { navController.safeNavigate("about") },
                        onNavigateToSources = { navController.safeNavigate("sources") },
                        onNavigateToCheckUpdate = { navController.safeNavigate("check_update") },
                        onNavigateToEqualizer = { navController.safeNavigate("equalizer") },
                        userAccountManager = userAccountManager,
                        updateManager = updateManager
                    ) 
                }
                composable("equalizer") {
                    com.nocturne.music.features.equalizer.EqualizerScreen(
                        onNavigateBack = { navController.popBackStack() },
                        dspManager = dspManager,
                        userPreferencesManager = userPreferencesManager
                    )
                }
                composable("check_update") {
                    com.nocturne.music.features.profile.CheckUpdateScreen(
                        onNavigateBack = { navController.popBackStack() },
                        updateManager = updateManager
                    )
                }
                composable("sources") {
                    com.nocturne.music.features.sources.SourcesScreen(
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable("about") {
                    com.nocturne.music.features.profile.AboutScreen(
                        onNavigateBack = { navController.popBackStack() },
                        userAccountManager = userAccountManager
                    )
                }
                composable(
                    route = "remote_playlist/{browseId}"
                ) { backStackEntry ->
                    val browseId = backStackEntry.arguments?.getString("browseId") ?: ""
                    com.nocturne.music.features.playlist.RemotePlaylistScreen(
                        browseId = browseId,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable(
                    route = "artist/{browseId}"
                ) { backStackEntry ->
                    val browseId = backStackEntry.arguments?.getString("browseId") ?: ""
                    com.nocturne.music.features.artist.ArtistScreen(
                        browseId = browseId,
                        onNavigateBack = { navController.popBackStack() },
                        onAlbumNavigate = { albumId -> navController.navigate("album/$albumId") }
                    )
                }
                composable(
                    route = "album/{browseId}"
                ) { backStackEntry ->
                    val browseId = backStackEntry.arguments?.getString("browseId") ?: ""
                    com.nocturne.music.features.album.AlbumScreen(
                        browseId = browseId,
                        onNavigateBack = { navController.popBackStack() },
                        onArtistClick = { artistName ->
                            navController.navigate("artist/${android.net.Uri.encode(artistName)}")
                        }
                    )
                }
            }

            // 2 & 3. Native Docked BottomNavigationBar + Continuous 1:1 Morph Overlay
            androidx.compose.animation.SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val config = androidx.compose.ui.platform.LocalConfiguration.current
                    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }
                    val dragTravelPx = com.nocturne.music.features.player.computeComfortableDragTravelPx(
                        screenHeightPx = screenHeightPx,
                        density = density.density,
                        isLandscape = config.screenWidthDp > config.screenHeightDp
                    )
                    var playerContainerBounds by remember(config.screenWidthDp, config.screenHeightDp) { mutableStateOf<Rect?>(null) }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showBottomNav && !isSelectionModeActive,
                        enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }, animationSpec = tween(400)),
                        exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }, animationSpec = tween(400)),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        BottomNavigationBar(
                            items = bottomNavItems,
                            currentRoute = currentRoute,
                            isHistoryDrawerOpen = isHistoryDrawerOpen,
                            playbackStateProvider = { playbackState.value },
                            hasTrack = hasTrack,
                            isLoadingTrack = isLoadingTrack,
                            hazeState = hazeState,
                            onPlayerContainerBoundsChanged = { playerContainerBounds = it },
                            isMorphOverlayActiveProvider = { morphController.isVisible },
                            expansionProgressProvider = { morphController.currentProgress },
                            onCloseDrawer = { isHistoryDrawerOpen = false },
                            onPlayPause = { playbackController.togglePlayPause() },
                            onNext = { playbackController.skipToNext() },
                            onPrevious = { playbackController.skipToPrevious() },
                            onExpandPlayer = {
                                if (isHistoryDrawerOpen) isHistoryDrawerOpen = false
                                morphController.expand(coroutineScope, MiniPlayerEntryMode.PILL_FULL_WIDTH)
                            },
                            onStartDragPlayer = { initialDelta ->
                                if (isHistoryDrawerOpen) isHistoryDrawerOpen = false
                                morphController.startDrag(MiniPlayerEntryMode.PILL_FULL_WIDTH, fromExpanded = false)
                                morphController.dragByDelta(initialDelta, dragTravelPx)
                            },
                            onDragPlayer = { totalDelta ->
                                morphController.dragByDelta(totalDelta, dragTravelPx)
                            },
                            onReleaseDragPlayer = { velocityY ->
                                morphController.releaseDrag(velocityY, coroutineScope, dragTravelPx)
                            },
                            onItemClick = { route ->
                                navigatePrimary(route)
                            }
                        )
                    }

                    val isPlayerVisibleForBack by remember {
                        androidx.compose.runtime.derivedStateOf { morphController.isVisible }
                    }
                    BackHandler(enabled = isPlayerVisibleForBack) {
                        morphController.collapse(coroutineScope)
                    }

                    // Continuous atmospheric depth scrim behind the rising Circle/Pill player orb
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = computeMorphBackdropDimAlpha(morphController.currentProgress)
                            }
                            .background(NocturneThemeColors.canvas)
                    )

                    PlayerOverlayPlaybackHost(
                        playbackStateState = playbackState,
                    ) { overlayPlaybackState ->
                    UnifiedPlayerOverlay(
                        morphController = morphController,
                        hazeState = hazeState,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        playbackState = overlayPlaybackState,
                        currentPositionFlow = playbackController.currentPosition,
                        sleepTimerRemainingMsFlow = playbackController.sleepTimerRemainingMs,
                        hasTrack = hasTrack,
                        isLoadingTrack = isLoadingTrack,
                        measuredStartRectProvider = { playerContainerBounds },
                        onPlayPause = { playbackController.togglePlayPause() },
                        onNext = { playbackController.skipToNext() },
                        onPrevious = { playbackController.skipToPrevious() },
                        onSwipePrevious = { playbackController.skipToPrevious(forcePreviousTrack = true) },
                        onSeek = { pos -> playbackController.seekTo(pos) },
                        onShuffleClick = { playbackController.shuffleUpcoming() },
                        onRepeatClick = { playbackController.toggleRepeatMode() },
                        onSkipToQueueItem = { index -> playbackController.skipToQueueItem(index) },
                        onStartSleepTimer = { duration -> playbackController.startSleepTimer(duration) },
                        onStartSleepTimerEndOfTrack = { playbackController.startSleepTimerEndOfTrack() },
                        onCancelSleepTimer = { playbackController.cancelSleepTimer() },
                        onArtistClick = { artistName ->
                            morphController.snapCollapsed(coroutineScope)
                            navController.navigate("artist/${android.net.Uri.encode(artistName)}")
                        },
                        onAlbumClick = { rawAlbumId ->
                            val directAlbumId = rawAlbumId.takeIf { it.startsWith("MPRE") || it.startsWith("OLAK") }
                                ?: playbackState.value.currentMediaItem?.mediaMetadata?.extras?.getString("albumId")?.takeIf { it.startsWith("MPRE") || it.startsWith("OLAK") }
                            val albumTarget = directAlbumId ?: rawAlbumId.takeIf { it.isNotBlank() }

                            if (!albumTarget.isNullOrBlank()) {
                                morphController.snapCollapsed(coroutineScope)
                                navController.navigate("album/${android.net.Uri.encode(albumTarget)}")
                            }
                        },
                        onMoveQueueItem = { from, to -> playbackController.moveQueueItem(from, to) },
                        onRemoveQueueItem = { index -> playbackController.removeQueueItem(index) }
                    )
                    }

                    // Global interactive Native Lossless verification prompt: shown when the
                    // automatic background session renewal needs the user to complete the check.
                    val showMonochromeVerifyPrompt by com.nocturne.music.core.sources.monochrome.MonochromeSessionManager
                        .interactivePromptVisible
                        .collectAsStateWithLifecycle()
                    if (showMonochromeVerifyPrompt) {
                        com.nocturne.music.features.profile.MonochromeVerificationDialog(
                            onVerified = { playbackController.reloadCurrentQuality() },
                            onDismiss = {
                                com.nocturne.music.core.sources.monochrome.MonochromeSessionManager.dismissInteractivePrompt()
                            },
                        )
                    }
                }
            }
        }
    }
}
}

/**
 * Keeps playback-state invalidation local to the overlay subtree: MainActivity passes the
 * State object and the lambda performs the read, so play/pause/buffering/track changes don't
 * recompose the whole Scaffold/NavHost.
 */
@androidx.compose.runtime.Composable
private fun PlayerOverlayPlaybackHost(
    playbackStateState: androidx.compose.runtime.State<com.nocturne.music.core.playback.PlaybackState>,
    content: @androidx.compose.runtime.Composable (com.nocturne.music.core.playback.PlaybackState) -> Unit,
) {
    // This non-inline composable owns the single playbackStateState.value read, so play/pause,
    // buffering and track metadata updates never invalidate MainActivity's Scaffold/NavHost scope.
    content(playbackStateState.value)
}










