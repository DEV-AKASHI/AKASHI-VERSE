package com.akashiverse.mobile

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.dialog
import com.akashiverse.feature.detail.presentation.common.ContentPreviewScreen
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.ui.component.HavenGlassIconButton
import com.akashiverse.core.ui.component.havenBackdrop
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.update.HavenUpdateBanner
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.model.MediaType
import com.akashiverse.feature.detail.presentation.mobile.DetailScreen
import com.akashiverse.feature.explore.presentation.mobile.ExploreScreen
import com.akashiverse.feature.home.presentation.mobile.CategoryCatalogScreen
import com.akashiverse.feature.home.presentation.mobile.HomeScreen
import com.akashiverse.feature.home.presentation.mobile.HomeSectionScreen
import com.akashiverse.feature.livetv.presentation.mobile.LiveTvScreen
import com.akashiverse.feature.livetv.presentation.mobile.SportsEventsScreen
import com.akashiverse.feature.player.presentation.mobile.PlayerScreen
import com.akashiverse.feature.search.presentation.mobile.SearchScreen
import com.akashiverse.feature.settings.presentation.mobile.SettingsScreen
import kotlinx.coroutines.launch

/**
 * Grafo de navegación de la app móvil con barra lateral desplegable (botón hamburguesa ☰).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HavenMobileApp(shellViewModel: ShellViewModel = hiltViewModel()) {
    val exploreEnabled by shellViewModel.exploreEnabled.collectAsStateWithLifecycle()
    val activeProfileId by shellViewModel.activeProfileId.collectAsStateWithLifecycle()
    val startDestinationRoute by shellViewModel.startDestinationRoute.collectAsStateWithLifecycle()
    val availableUpdate by shellViewModel.availableUpdate.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val didApplyInitialRoute = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    androidx.compose.runtime.LaunchedEffect(startDestinationRoute) {
        val initialRoute = startDestinationRoute ?: return@LaunchedEffect
        if (!didApplyInitialRoute.value) {
            didApplyInitialRoute.value = true
            if (initialRoute != HavenRoutes.HOME) {
                navController.navigate(initialRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = if (backStackEntry?.destination?.route == HavenRoutes.PREVIEW_PATTERN) {
        navController.previousBackStackEntry?.destination?.route ?: HavenRoutes.HOME
    } else {
        backStackEntry?.destination?.route ?: HavenRoutes.HOME
    }

    val destinations = remember(exploreEnabled) { mobileDestinations(exploreEnabled) }
    val rootRoutes = destinations.map { it.route }
    val isRootRoute = currentRoute in rootRoutes
    val isPlayerRoute = currentRoute.startsWith("player")
    val currentTitle = destinations.firstOrNull { it.route == currentRoute }?.label ?: "HAVEN"

    val scope = rememberCoroutineScope()
    var drawerOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    suspend fun closeDrawer() { drawerOpen = false }

    BackHandler(enabled = drawerOpen) { drawerOpen = false }

    val navigationProfile = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(activeProfileId)
    }
    androidx.compose.runtime.LaunchedEffect(activeProfileId) {
        if (navigationProfile.value != activeProfileId) {
            navigationProfile.value = activeProfileId
            didApplyInitialRoute.value = true
            rootRoutes.forEach { navController.clearBackStack(it) }
            navController.navigate(HavenRoutes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            closeDrawer()
        }
    }

    fun navigateToRoot(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isFullscreenLive = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val pendingLiveGroup = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    androidx.compose.runtime.LaunchedEffect(currentRoute) {
        if (currentRoute != HavenRoutes.LIVE_TV && currentRoute != HavenRoutes.SPORTS) {
            isFullscreenLive.value = false
        }
    }
    val hideChromeForFullscreen = isFullscreenLive.value &&
        (currentRoute == HavenRoutes.LIVE_TV || currentRoute == HavenRoutes.SPORTS)

    StaticNavigationDrawer(
        open = drawerOpen,
        onDismiss = { drawerOpen = false },
        drawerContent = {
            HavenDrawerSheet(
                destinations = destinations,
                currentRoute = currentRoute,
                onSelect = { route ->
                    scope.launch { closeDrawer() }
                    navigateToRoot(route)
                },
            )
        },
    ) {
        val isHomeRoute = currentRoute == HavenRoutes.HOME && !hideChromeForFullscreen

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isPlayerRoute) Modifier.background(HavenColors.BgPrimary) else Modifier.havenBackdrop()),
            containerColor = Color.Transparent,
            contentWindowInsets = if (isPlayerRoute || hideChromeForFullscreen) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.safeDrawing
            },
            topBar = {
                if (isRootRoute && !hideChromeForFullscreen) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HavenTopHeaderBar(
                            title = if (isHomeRoute) "HAVEN" else currentTitle,
                            isHome = isHomeRoute,
                            translucent = false,
                            onOpenDrawer = {
                                scope.launch {
                                    drawerOpen = true
                                }
                            },
                            showSearch = currentRoute != HavenRoutes.SEARCH,
                            onOpenSearch = { navigateToRoot(HavenRoutes.SEARCH) },
                            showSettings = currentRoute != HavenRoutes.SETTINGS,
                            onOpenSettings = { navigateToRoot(HavenRoutes.SETTINGS) },
                        )
                        val pendingUpdate = availableUpdate
                        if (pendingUpdate != null && currentRoute != HavenRoutes.SETTINGS) {
                            HavenUpdateBanner(
                                versionName = pendingUpdate.versionName,
                                onOpenUpdates = { navigateToRoot(HavenRoutes.SETTINGS) },
                                onDismiss = { shellViewModel.dismissUpdateBanner(pendingUpdate.tagName) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (isRootRoute && !hideChromeForFullscreen) {
                    HavenBottomBar(
                        currentRoute = currentRoute,
                        onSelect = ::navigateToRoot,
                    )
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = HavenRoutes.HOME,
                    enterTransition = {
                        EnterTransition.None
                    },
                    exitTransition = {
                        ExitTransition.None
                    },
                    popEnterTransition = {
                        EnterTransition.None
                    },
                    popExitTransition = {
                        ExitTransition.None
                    },
                    modifier = if (hideChromeForFullscreen) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    },
                ) {
                composable(HavenRoutes.HOME) {
                    HomeScreen(
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                        onContinueWatching = { mediaId, episodeId, title ->
                            navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                        },
                        onSeeMore = { sectionKey ->
                            navController.navigate(HavenRoutes.section(sectionKey.name))
                        },
                    )
                }

                composable(
                    route = HavenRoutes.SECTION_PATTERN,
                    arguments = listOf(navArgument(HavenRoutes.SECTION_KEY) { type = NavType.StringType }),
                ) { entry ->
                    val keyName = entry.arguments?.getString(HavenRoutes.SECTION_KEY).orEmpty()
                    HomeSectionScreen(
                        sectionKeyName = keyName,
                        onBack = { navController.popBackStack() },
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                        onPlayEpisode = { mediaId, episodeId, title ->
                            navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                        },
                    )
                }

                composable(HavenRoutes.MOVIES) {
                    CategoryCatalogScreen(
                        mediaType = MediaType.MOVIE,
                        emptyMessage = "No hay películas disponibles en este momento.",
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                    )
                }

                composable(HavenRoutes.SERIES) {
                    CategoryCatalogScreen(
                        mediaType = MediaType.SERIES,
                        emptyMessage = "No hay series disponibles en este momento.",
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                    )
                }

                composable(HavenRoutes.ANIME) {
                    CategoryCatalogScreen(
                        mediaType = MediaType.ANIME,
                        emptyMessage = "No hay animes disponibles en este momento.",
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                        onOpenLiveCategory = {
                            pendingLiveGroup.value = "Anime"
                            navigateToRoot(HavenRoutes.LIVE_TV)
                        },
                    )
                }

                composable(HavenRoutes.UHD_4K) {
                    HomeSectionScreen(
                        sectionKeyName = com.akashiverse.feature.home.presentation.common.HomeSectionKey.UHD_4K.name,
                        onBack = { navigateToRoot(HavenRoutes.HOME) },
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                        onPlayEpisode = { mediaId, episodeId, title ->
                            navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                        },
                        showBackButton = false,
                    )
                }

                composable(HavenRoutes.SEARCH) {
                    SearchScreen(
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                    )
                }

                composable(HavenRoutes.LIVE_TV) {
                    LiveTvScreen(
                        onOpenSources = {
                            navigateToRoot(HavenRoutes.SETTINGS)
                        },
                        initialGroup = pendingLiveGroup.value,
                        onFullscreenChange = { isFullscreenLive.value = it },
                    )
                }

                composable(HavenRoutes.SPORTS) {
                    SportsEventsScreen(
                        onOpenLiveChannels = {
                            navigateToRoot(HavenRoutes.LIVE_TV)
                        },
                        onFullscreenChange = { isFullscreenLive.value = it },
                    )
                }

                composable(HavenRoutes.LIBRARY) {
                    HavenLibraryScreen(
                        onOpenFavorite = { favorite ->
                            if (favorite.kind == FavoriteKind.CHANNEL) {
                                navigateToRoot(HavenRoutes.LIVE_TV)
                            } else {
                                navController.navigate(HavenRoutes.preview(favorite.id))
                            }
                        },
                        onPlayProgress = { progress ->
                            navController.navigate(
                                HavenRoutes.player(progress.mediaId, progress.episodeId, null),
                            )
                        },
                    )
                }

                composable(HavenRoutes.SETTINGS) {
                    SettingsScreen()
                }

                composable(HavenRoutes.EXPLORE) {
                    ExploreScreen(
                        onOpenMedia = { id -> navController.navigate(HavenRoutes.preview(id)) },
                    )
                }

                dialog(
                    route = HavenRoutes.PREVIEW_PATTERN,
                    arguments = listOf(navArgument(HavenRoutes.MEDIA_ID) { type = NavType.StringType }),
                    dialogProperties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    ContentPreviewScreen(
                        isTv = false,
                        onClose = { navController.popBackStack() },
                        onPlay = { mediaId, episodeId, title ->
                            navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                        },
                        onDetails = { mediaId ->
                            navController.navigate(HavenRoutes.detail(mediaId))
                        },
                    )
                }

                composable(
                    route = HavenRoutes.DETAIL_PATTERN,
                    arguments = listOf(
                        navArgument(HavenRoutes.MEDIA_ID) { type = NavType.StringType },
                    ),
                ) {
                    DetailScreen(
                        onBack = { navController.popBackStack() },
                        onPlay = { mediaId, episodeId, title ->
                            navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                        },
                        onOpenMedia = { mediaId ->
                            navController.navigate(HavenRoutes.preview(mediaId))
                        },
                    )
                }

                composable(
                    route = HavenRoutes.PLAYER_PATTERN,
                    arguments = playerArguments,
                ) {
                    PlayerScreen(
                        onBack = { navController.popBackStack() },
                        onBrowse = { navigateToRoot(HavenRoutes.HOME) },
                        onOpenMedia = { targetId ->
                            navController.popBackStack()
                            navController.navigate(HavenRoutes.preview(targetId))
                        },
                    )
                }
            }
            }
        }
    }
}

/** Focusable popup keeps the drawer modal while its sheet and scrim appear instantly. */
@Composable
private fun StaticNavigationDrawer(
    open: Boolean,
    onDismiss: () -> Unit,
    drawerContent: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        content()
        if (open) {
            androidx.compose.ui.window.Popup(
                alignment = Alignment.TopStart,
                onDismissRequest = onDismiss,
                properties = androidx.compose.ui.window.PopupProperties(focusable = true),
            ) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.matchParentSize()
                        .background(HavenColors.BgPrimary.copy(alpha = 0.72f))
                        .semantics { contentDescription = "Cerrar menú" }
                        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null, onClickLabel = "Cerrar menú") {
                            onDismiss()
                        })
                    Box(Modifier.fillMaxHeight().width(320.dp)
                        .semantics { paneTitle = "Navegación" }) { drawerContent() }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HavenTopHeaderBar(
    title: String,
    isHome: Boolean,
    translucent: Boolean,
    onOpenDrawer: () -> Unit,
    showSearch: Boolean,
    onOpenSearch: () -> Unit,
    showSettings: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgModifier = modifier.fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 14.dp, vertical = 6.dp)
        .havenGlass(
            shape = HavenGlassTokens.ChromeShape,
            tint = HavenColors.SurfaceBase,
            style = HavenGlassStyle.Chrome,
        )

    Column(modifier = bgModifier) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .havenGlass(
                                shape = RoundedCornerShape(10.dp),
                                tint = HavenColors.SurfaceHigh,
                                style = HavenGlassStyle.Control,
                                selected = true,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_haven_logo),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = HavenColors.TextPrimary,
                        )
                    }
                }
            },
            navigationIcon = {
                HavenGlassIconButton(onClick = onOpenDrawer, modifier = Modifier.padding(start = 4.dp).size(48.dp)) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_menu),
                        contentDescription = "Abrir menú",
                        tint = HavenColors.TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
            actions = {
                if (showSearch) {
                    HavenGlassIconButton(onClick = onOpenSearch, modifier = Modifier.size(48.dp)) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_nav_search),
                            contentDescription = "Buscar",
                            tint = HavenColors.TextPrimary,
                        )
                    }
                }
                if (showSettings) {
                    HavenGlassIconButton(onClick = onOpenSettings, modifier = Modifier.padding(end = 4.dp).size(48.dp)) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_nav_settings),
                            contentDescription = "Ajustes",
                            tint = HavenColors.TextPrimary.copy(alpha = 0.86f),
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = HavenColors.TextPrimary,
            ),
        )
    }
}

@Composable
internal fun HavenBottomBar(currentRoute: String, onSelect: (String) -> Unit) {
    val barItems = remember {
        listOf(
            HavenDestination(HavenRoutes.HOME, "Inicio", DesignR.drawable.ic_nav_home),
            HavenDestination(HavenRoutes.SEARCH, "Buscar", DesignR.drawable.ic_nav_search),
            HavenDestination(HavenRoutes.LIVE_TV, "TV", DesignR.drawable.ic_nav_live),
            HavenDestination(HavenRoutes.SPORTS, "Deportes", DesignR.drawable.ic_nav_sports),
            HavenDestination(HavenRoutes.LIBRARY, "Mi lista", DesignR.drawable.ic_nav_bookmark),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .havenGlass(
                shape = RoundedCornerShape(28.dp),
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Chrome,
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        barItems.forEach { item ->
            val selected = currentRoute == item.route ||
                (item.route == HavenRoutes.HOME && currentRoute in setOf(HavenRoutes.MOVIES, HavenRoutes.SERIES, HavenRoutes.ANIME, HavenRoutes.UHD_4K))
            HavenFocusableCard(
                onClick = { onSelect(item.route) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
                role = androidx.compose.ui.semantics.Role.Tab,
                containerColor = Color.Transparent,
                glassStyle = HavenGlassStyle.Control,
                selected = selected,
                focusPadding = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics { this.selected = selected }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painterResource(item.iconRes),
                        null,
                        modifier = Modifier.size(22.dp),
                        tint = if (selected) HavenColors.AccentBright else HavenColors.TextSecondary,
                    )
                    Text(
                        item.label,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        color = if (selected) HavenColors.TextPrimary else HavenColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HavenDrawerSheet(
    destinations: List<HavenDestination>,
    currentRoute: String,
    onSelect: (String) -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier.havenGlass(
            shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
            tint = HavenColors.SurfaceBase,
            style = HavenGlassStyle.Overlay,
        ),
        drawerTonalElevation = 0.dp,
        drawerContainerColor = Color.Transparent,
        drawerContentColor = HavenColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "HAVEN",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = HavenColors.AccentPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "YOUR WORLD OF ENTERTAINMENT",
                    style = MaterialTheme.typography.labelSmall,
                    color = HavenColors.TextSecondary,
                )
            }

            HorizontalDivider(
                color = HavenColors.GlassHighlight.copy(alpha = 0.14f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            com.akashiverse.core.ui.component.HavenProfileEntry(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
            destinations.forEach { destination ->
                val selected = currentRoute == destination.route
                HavenFocusableCard(
                    onClick = { onSelect(destination.route) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .semantics { this.selected = selected },
                    shape = HavenGlassTokens.ControlShape,
                    containerColor = Color.Transparent,
                    glassStyle = HavenGlassStyle.Control,
                    selected = selected,
                    focusPadding = 0.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            painterResource(destination.iconRes),
                            null,
                            tint = if (selected) HavenColors.AccentBright else HavenColors.TextSecondary,
                        )
                        Text(
                            destination.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = HavenColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

/** Destinos raíz en la barra lateral. «Explorar» aparece solo cuando está activado en Ajustes. */
private fun mobileDestinations(exploreEnabled: Boolean): List<HavenDestination> = buildList {
    add(HavenDestination(HavenRoutes.HOME, "Inicio", DesignR.drawable.ic_nav_home))
    add(HavenDestination(HavenRoutes.MOVIES, "Películas", DesignR.drawable.ic_nav_movies))
    add(HavenDestination(HavenRoutes.SERIES, "Series", DesignR.drawable.ic_nav_series))
    add(HavenDestination(HavenRoutes.ANIME, "Animes", DesignR.drawable.ic_nav_anime))
    add(HavenDestination(HavenRoutes.UHD_4K, "4K UHD", DesignR.drawable.ic_nav_uhd_4k))
    add(HavenDestination(HavenRoutes.LIVE_TV, "En vivo", DesignR.drawable.ic_nav_live))
    add(HavenDestination(HavenRoutes.SPORTS, "Deportes", DesignR.drawable.ic_nav_sports))
    add(HavenDestination(HavenRoutes.SEARCH, "Buscar", DesignR.drawable.ic_nav_search))
    add(HavenDestination(HavenRoutes.LIBRARY, "Mi lista", DesignR.drawable.ic_nav_bookmark))
    add(HavenDestination(HavenRoutes.SETTINGS, "Ajustes", DesignR.drawable.ic_nav_settings))
    if (exploreEnabled) {
        add(HavenDestination(HavenRoutes.EXPLORE, "Explorar", DesignR.drawable.ic_nav_explore))
    }
}

private data class HavenDestination(
    val route: String,
    val label: String,
    val iconRes: Int,
)

/** Argumentos del reproductor: episodio y título son opcionales y llegan como `null`. */
private val playerArguments = listOf(
    navArgument(HavenRoutes.MEDIA_ID) { type = NavType.StringType },
    navArgument(HavenRoutes.EPISODE_ID) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
    navArgument(HavenRoutes.TITLE) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
)
