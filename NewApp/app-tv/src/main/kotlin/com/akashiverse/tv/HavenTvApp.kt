package com.akashiverse.tv

import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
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
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.havenBackdrop
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.update.HavenUpdateBanner
import com.akashiverse.feature.detail.presentation.tv.DetailScreen
import com.akashiverse.feature.home.presentation.mobile.HomeSectionScreen
import com.akashiverse.feature.home.presentation.tv.HomeScreen
import com.akashiverse.feature.livetv.presentation.tv.LiveTvScreen
import com.akashiverse.feature.livetv.presentation.tv.SportsEventsScreen
import com.akashiverse.feature.player.presentation.tv.PlayerScreen
import com.akashiverse.feature.search.presentation.tv.SearchScreen
import com.akashiverse.feature.settings.presentation.tv.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Shell de la app de Android TV.
 *
 * El riel lateral es *overlay*: el contenido reserva solo el ancho colapsado (72 dp) y el
 * riel se dibuja encima. Se expande cuando recibe foco y se colapsa cuando lo pierde, sin
 * animar el ancho (solo se permite `alpha` y `transform`). El reproductor es la excepción:
 * ocupa la pantalla completa y el riel se oculta para no tapar el video.
 *
 * Reglas de Atrás, en este orden:
 * 1. En el reproductor: vuelve al contenido anterior.
 * 2. Con el riel enfocado en un destino raíz: pide confirmación para salir.
 * 3. Con el riel enfocado en detalle: vuelve al contenido anterior.
 * 4. Contenido en un destino raíz: lleva el foco al riel (abre el menú sin robarlo).
 * 5. Cualquier otra pantalla: vuelve atrás.
 */
@Composable
fun HavenTvApp(
    onExit: () -> Unit,
    shellViewModel: ShellViewModel = hiltViewModel(),
) {
    val exploreEnabled by shellViewModel.exploreEnabled.collectAsStateWithLifecycle()
    val activeProfileId by shellViewModel.activeProfileId.collectAsStateWithLifecycle()
    val availableUpdate by shellViewModel.availableUpdate.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = if (backStackEntry?.destination?.route == HavenRoutes.PREVIEW_PATTERN) {
        navController.previousBackStackEntry?.destination?.route ?: HavenRoutes.HOME
    } else {
        backStackEntry?.destination?.route ?: HavenRoutes.HOME
    }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val destinations = remember(exploreEnabled) { tvDestinations(exploreEnabled) }
    val rootRoutes = remember(destinations) { destinations.map { it.route }.toSet() }
    val railFocusRequesters = remember(destinations) {
        destinations.associate { it.route to FocusRequester() }
    }

    var railFocused by remember { mutableStateOf(false) }
    var embeddedFullscreen by remember { mutableStateOf(false) }
    var exitDialogVisible by remember { mutableStateOf(false) }
    val contentFocusRequester = remember { FocusRequester() }

    LaunchedEffect(currentRoute) {
        embeddedFullscreen = false
    }

    val navigationProfile = androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(activeProfileId)
    }
    androidx.compose.runtime.LaunchedEffect(activeProfileId) {
        if (navigationProfile.value != activeProfileId) {
            navigationProfile.value = activeProfileId
            rootRoutes.forEach { navController.clearBackStack(it) }
            navController.navigate(HavenRoutes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            railFocused = false
            exitDialogVisible = false
        }
    }

    val isPlayer = currentRoute == HavenRoutes.PLAYER_PATTERN
    val hideRail = isPlayer || embeddedFullscreen

    LaunchedEffect(hideRail) {
        if (hideRail) railFocused = false
    }

    BackHandler(enabled = !exitDialogVisible && !embeddedFullscreen) {
        when {
            isPlayer -> navController.popBackStack()

            railFocused && currentRoute in rootRoutes -> exitDialogVisible = true

            railFocused -> navController.popBackStack()

            currentRoute in rootRoutes -> scope.focusRail(railFocusRequesters, currentRoute)

            else -> navController.popBackStack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (hideRail) Modifier.background(HavenColors.BgPrimary) else Modifier.havenBackdrop()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hideRail) {
                        Modifier
                    } else {
                        Modifier.padding(start = RailCollapsedWidth)
                    },
                )
                .focusRequester(contentFocusRequester)
                .focusGroup(),
        ) {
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
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(HavenRoutes.HOME) {
                Column(modifier = Modifier.fillMaxSize()) {
                    val pendingUpdate = availableUpdate
                    if (pendingUpdate != null) {
                        HavenUpdateBanner(
                            versionName = pendingUpdate.versionName,
                            onOpenUpdates = {
                                navController.navigate(HavenRoutes.SETTINGS) { launchSingleTop = true }
                            },
                            onDismiss = { shellViewModel.dismissUpdateBanner(pendingUpdate.tagName) },
                            modifier = Modifier.padding(horizontal = 48.dp, vertical = 12.dp),
                        )
                    }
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
                        modifier = Modifier.weight(1f),
                    )
                }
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

            composable(HavenRoutes.SEARCH) {
                SearchScreen(
                    onOpenMedia = { mediaId ->
                        navController.navigate(HavenRoutes.preview(mediaId))
                    },
                )
            }

            composable(HavenRoutes.MOVIES) {
                HomeSectionScreen(
                    sectionKeyName = com.akashiverse.feature.home.presentation.common.HomeSectionKey.RECENT_MOVIES.name,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { mediaId ->
                        navController.navigate(HavenRoutes.preview(mediaId))
                    },
                    onPlayEpisode = { mediaId, episodeId, title ->
                        navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                    },
                    showBackButton = false,
                )
            }

            composable(HavenRoutes.SERIES) {
                HomeSectionScreen(
                    sectionKeyName = com.akashiverse.feature.home.presentation.common.HomeSectionKey.NEW_SERIES.name,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { mediaId ->
                        navController.navigate(HavenRoutes.preview(mediaId))
                    },
                    onPlayEpisode = { mediaId, episodeId, title ->
                        navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                    },
                    showBackButton = false,
                )
            }

            composable(HavenRoutes.ANIME) {
                HomeSectionScreen(
                    sectionKeyName = com.akashiverse.feature.home.presentation.common.HomeSectionKey.NEW_ANIME.name,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { mediaId ->
                        navController.navigate(HavenRoutes.preview(mediaId))
                    },
                    onPlayEpisode = { mediaId, episodeId, title ->
                        navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                    },
                    showBackButton = false,
                )
            }

            composable(HavenRoutes.UHD_4K) {
                HomeSectionScreen(
                    sectionKeyName = com.akashiverse.feature.home.presentation.common.HomeSectionKey.UHD_4K.name,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { mediaId ->
                        navController.navigate(HavenRoutes.preview(mediaId))
                    },
                    onPlayEpisode = { mediaId, episodeId, title ->
                        navController.navigate(HavenRoutes.player(mediaId, episodeId, title))
                    },
                    showBackButton = false,
                )
            }

            composable(HavenRoutes.LIVE_TV) {
                LiveTvScreen(
                    onOpenSources = {
                        navController.navigate(HavenRoutes.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    onFullscreenChange = { embeddedFullscreen = it },
                )
            }

            composable(HavenRoutes.SPORTS) {
                SportsEventsScreen(
                    onOpenLiveChannels = {
                        navController.navigate(HavenRoutes.LIVE_TV) {
                            launchSingleTop = true
                        }
                    },
                    onFullscreenChange = { embeddedFullscreen = it },
                )
            }

            composable(HavenRoutes.LIBRARY) {
                HavenLibraryScreen(
                    onOpenFavorite = { favorite ->
                        if (favorite.kind == FavoriteKind.CHANNEL) {
                            navController.navigate(HavenRoutes.LIVE_TV) {
                                launchSingleTop = true
                            }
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
                com.akashiverse.feature.explore.presentation.tv.ExploreScreen(
                    onOpenMedia = { id -> navController.navigate(HavenRoutes.preview(id)) },
                )
            }

            dialog(
                route = HavenRoutes.PREVIEW_PATTERN,
                arguments = listOf(navArgument(HavenRoutes.MEDIA_ID) { type = NavType.StringType }),
                dialogProperties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                ContentPreviewScreen(
                    isTv = true,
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
                    onOpenMedia = { id ->
                        navController.navigate(HavenRoutes.preview(id))
                    },
                )
            }

            composable(
                route = HavenRoutes.PLAYER_PATTERN,
                arguments = tvPlayerArguments,
            ) {
                PlayerScreen(
                    onBack = { navController.popBackStack() },
                    onBrowse = { navController.navigate(HavenRoutes.HOME) {
                        popUpTo(HavenRoutes.HOME) { inclusive = false }
                        launchSingleTop = true
                    } },
                    onOpenMedia = { targetId ->
                        navController.popBackStack()
                        navController.navigate(HavenRoutes.preview(targetId))
                    },
                )
            }
        }
        }

        if (!hideRail) {
            TvSideRail(
                destinations = destinations,
                currentRoute = currentRoute,
                expanded = railFocused,
                focusRequesters = railFocusRequesters,
                contentFocusRequester = contentFocusRequester,
                onFocusChanged = { railFocused = it },
                onExitToContent = {
                    railFocused = false
                    scope.focusContent(contentFocusRequester, focusManager)
                },
                onSelect = { route ->
                    embeddedFullscreen = false
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                    railFocused = false
                    scope.focusContent(contentFocusRequester, focusManager)
                },
            )
        }
    }

    if (exitDialogVisible) {
        HavenExitDialog(
            onDismiss = {
                exitDialogVisible = false
                scope.focusRail(railFocusRequesters, currentRoute)
            },
            onConfirm = {
                exitDialogVisible = false
                onExit()
            },
        )
    }
}

/** Destinos raíz del riel. «Explorar» solo existe cuando se activó en Ajustes. */
private fun tvDestinations(exploreEnabled: Boolean): List<TvDestination> = buildList {
    add(TvDestination(HavenRoutes.HOME, R.string.nav_home, DesignR.drawable.ic_nav_home))
    add(TvDestination(HavenRoutes.SEARCH, R.string.nav_search, DesignR.drawable.ic_nav_search))
    add(TvDestination(HavenRoutes.MOVIES, R.string.nav_movies, DesignR.drawable.ic_nav_movies))
    add(TvDestination(HavenRoutes.SERIES, R.string.nav_series, DesignR.drawable.ic_nav_series))
    add(TvDestination(HavenRoutes.ANIME, R.string.nav_anime, DesignR.drawable.ic_nav_anime))
    add(TvDestination(HavenRoutes.UHD_4K, R.string.nav_uhd_4k, DesignR.drawable.ic_nav_uhd_4k))
    add(TvDestination(HavenRoutes.LIVE_TV, R.string.nav_live, DesignR.drawable.ic_nav_live))
    add(TvDestination(HavenRoutes.SPORTS, R.string.nav_sports, DesignR.drawable.ic_nav_sports))
    add(TvDestination(HavenRoutes.LIBRARY, R.string.nav_library, DesignR.drawable.ic_nav_bookmark))
    add(TvDestination(HavenRoutes.SETTINGS, R.string.nav_settings, DesignR.drawable.ic_nav_settings))
    if (exploreEnabled) {
        add(TvDestination(HavenRoutes.EXPLORE, R.string.nav_explore, DesignR.drawable.ic_nav_explore))
    }
}

private data class TvDestination(
    val route: String,
    val labelRes: Int,
    val iconRes: Int,
)

/** Argumentos del reproductor: episodio y título son opcionales y llegan como `null`. */
private val tvPlayerArguments = listOf(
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

/**
 * Riel lateral. Colapsado muestra solo íconos; al recibir foco se expande y aparece el
 * texto. No hay animación de ancho: cambia de medida en un frame, como exige el perfil
 * de rendimiento del televisor objetivo.
 */
@Composable
private fun TvSideRail(
    destinations: List<TvDestination>,
    currentRoute: String,
    expanded: Boolean,
    focusRequesters: Map<String, FocusRequester>,
    contentFocusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onExitToContent: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val compactRail = destinations.size >= 8

    Row(
        modifier = Modifier
            .fillMaxHeight()
            .width(if (expanded) RailExpandedWidth else RailCollapsedWidth)
            .background(HavenColors.SurfaceBase),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .focusGroup()
                .onFocusChanged { onFocusChanged(it.hasFocus) }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                        onExitToContent()
                        true
                    } else {
                        false
                    }
                },
            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "rail-profile") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (com.akashiverse.core.ui.component.LocalProfileEntry.current != null)
                        com.akashiverse.core.ui.component.HavenProfileEntry(Modifier.size(38.dp), compact = true)
                    else Image(
                        painter = painterResource(DesignR.drawable.ic_haven_logo),
                        contentDescription = null,
                        modifier = Modifier.size(RailLogoSize),
                    )
                }
            }

            itemsIndexed(destinations, key = { _, d -> d.route }) { _, destination ->
                TvRailItem(
                    label = stringResource(destination.labelRes),
                    iconRes = destination.iconRes,
                    expanded = expanded,
                    compact = compactRail,
                    selected = destination.route == currentRoute,
                    focusRequester = focusRequesters.getValue(destination.route),
                    rightRequester = contentFocusRequester,
                    onClick = { onSelect(destination.route) },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(HavenColors.Border),
        )
    }
}

/** Ítem del riel: ícono siempre, etiqueta solo con el riel expandido. */
@Composable
private fun TvRailItem(
    label: String,
    iconRes: Int,
    expanded: Boolean,
    compact: Boolean = false,
    selected: Boolean,
    focusRequester: FocusRequester,
    rightRequester: FocusRequester,
    onClick: () -> Unit,
) {
    val tint = if (selected) HavenColors.AccentBright else HavenColors.TextSecondary

    HavenFocusableCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .focusProperties {
                right = rightRequester
            },
        shape = HavenGlassTokens.ControlShape,
        containerColor = Color.Transparent,
        glassStyle = HavenGlassStyle.Control,
        selected = selected,
        focusPadding = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.padding(start = 14.dp, end = 8.dp) else Modifier)
                .padding(vertical = if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) {
                Arrangement.spacedBy(12.dp)
            } else {
                Arrangement.Center
            },
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = if (expanded) null else label,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
            if (expanded) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Confirmación de salida: `Dialog` de Compose, con foco inicial en «Cancelar». */
@Composable
private fun HavenExitDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    val spacing = HavenTheme.spacing
    val shape = HavenGlassTokens.HeroShape

    LaunchedEffect(Unit) {
        runCatching { cancelFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .havenGlass(
                    shape = shape,
                    tint = HavenColors.SurfaceBase,
                    style = HavenGlassStyle.Overlay,
                )
                .padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "¿Salir de HAVEN?",
                style = MaterialTheme.typography.titleMedium,
                color = HavenColors.TextPrimary,
            )
            Text(
                text = "Se cerrará la aplicación y volverás a la pantalla de inicio del " +
                    "televisor.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                modifier = Modifier.padding(top = spacing.sm),
            ) {
                HavenButton(
                    text = "Cancelar",
                    onClick = onDismiss,
                    variant = HavenButtonVariant.Secondary,
                    modifier = Modifier.focusRequester(cancelFocus),
                )
                HavenButton(
                    text = "Salir",
                    onClick = onConfirm,
                )
            }
        }
    }
}

/**
 * Lleva el foco a un ítem del riel. Se esperan dos frames porque el riel cambia de ancho
 * al enfocarse y el ítem todavía no está medido cuando se pide el foco.
 */
private fun CoroutineScope.focusRail(
    requesters: Map<String, FocusRequester>,
    route: String,
) {
    launch {
        withFrameNanos { }
        withFrameNanos { }
        runCatching { requesters[route]?.requestFocus() }
    }
}

/**
 * Devuelve el foco al contenido activo tras elegir o salir del riel:
 * espera a que la pantalla destino termine de componerse y solicita foco directo al grupo de contenido,
 * evitando que el foco rebote hacia el riel lateral.
 */
private fun CoroutineScope.focusContent(
    contentFocusRequester: FocusRequester,
    focusManager: FocusManager,
) {
    launch {
        focusManager.clearFocus(force = true)
        withFrameNanos { }
        withFrameNanos { }
        withFrameNanos { }
        val focused = runCatching {
            contentFocusRequester.requestFocus()
            true
        }.getOrDefault(false)
        if (!focused) {
            runCatching { focusManager.moveFocus(FocusDirection.Right) }
        }
    }
}

private val RailCollapsedWidth = 64.dp
private val RailExpandedWidth = 216.dp
private val RailLogoSize = 32.dp
