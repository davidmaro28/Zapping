package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.local.LocalUserDataStore
import com.example.data.model.ChannelType
import com.example.data.model.DigestUiState
import com.example.data.model.PressUiState
import com.example.data.model.WeatherUiState
import com.example.media.PlaybackControllerHolder
import com.example.ui.components.AddCustomChannelDialog
import com.example.ui.components.AddCustomSourceDialog
import com.example.ui.components.DailyDigestSheet
import com.example.ui.components.ManageSourcesSheet
import com.example.ui.components.PersistentMiniPlayer
import com.example.ui.components.SettingsSheet
import com.example.ui.viewmodel.DigestViewModel
import com.example.ui.viewmodel.PressViewModel
import com.example.ui.viewmodel.PulsoSessionViewModel
import com.example.ui.viewmodel.WeatherViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PulsoTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    RADIO(R.string.nav_radio, Icons.Filled.Radio, Icons.Outlined.Radio, "tab_radio"),
    PRESS(R.string.nav_press, Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "tab_press"),
    TV(R.string.nav_tv, Icons.Filled.LiveTv, Icons.Outlined.LiveTv, "tab_tv"),
    WEATHER(R.string.nav_weather, Icons.Filled.WbSunny, Icons.Outlined.WbSunny, "tab_weather")
}

@Composable
fun MainShellScreen() {
    val context = LocalContext.current

    val sessionVm: PulsoSessionViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                PulsoSessionViewModel(LocalUserDataStore.getInstance(context))
            }
        }
    )
    val pressVm: PressViewModel = viewModel()
    val weatherVm: WeatherViewModel = viewModel()
    val digestVm: DigestViewModel = viewModel()

    val prefs by sessionVm.preferences.collectAsStateWithLifecycle()
    val radioStations by sessionVm.radioStations.collectAsStateWithLifecycle()
    val tvChannels by sessionVm.tvChannels.collectAsStateWithLifecycle()
    val feedSources by sessionVm.feedSources.collectAsStateWithLifecycle()
    val customFeeds by sessionVm.customFeeds.collectAsStateWithLifecycle()
    val readIds by sessionVm.readArticleIds.collectAsStateWithLifecycle()
    val isLoadingTdt by sessionVm.isLoadingTdt.collectAsStateWithLifecycle()
    val userMessage by sessionVm.userMessage.collectAsStateWithLifecycle()

    val pressState by pressVm.uiState.collectAsStateWithLifecycle()
    val isPressRefreshing by pressVm.isRefreshing.collectAsStateWithLifecycle()
    val weatherState by weatherVm.uiState.collectAsStateWithLifecycle()
    val searchResults by weatherVm.searchResults.collectAsStateWithLifecycle()
    val isSearching by weatherVm.isSearching.collectAsStateWithLifecycle()
    val digestState by digestVm.uiState.collectAsStateWithLifecycle()
    val radioPlayback by PlaybackControllerHolder.state.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(PulsoTab.RADIO) }
    var showAddFeedDialog by remember { mutableStateOf(false) }
    var showManageSourcesSheet by remember { mutableStateOf(false) }
    var addChannelDialogType by remember { mutableStateOf<ChannelType?>(null) }
    var showDigestSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var hasAutoPlayedRadio by remember { mutableStateOf(false) }
    var userStoppedRadio by remember { mutableStateOf(false) }

    val activeFavoriteSources = remember(feedSources, prefs.favoriteFeedIds) {
        val byId = feedSources.associateBy { it.id }
        prefs.favoriteFeedIds.mapNotNull { byId[it] }
    }
    val digestSourcesSummary = remember(activeFavoriteSources) {
        if (activeFavoriteSources.isNotEmpty()) {
            val names = activeFavoriteSources.joinToString(", ") { it.name }
            "Basado en tus favoritas: $names"
        } else {
            "Sin favoritas marcadas · usando todas tus fuentes"
        }
    }
    fun digestArticles(): List<com.example.data.model.FeedArticle> {
        val all = (pressState as? PressUiState.Success)?.articles.orEmpty()
        return if (activeFavoriteSources.isNotEmpty()) {
            val favIds = activeFavoriteSources.map { it.id }.toSet()
            all.filter { it.sourceId in favIds }.ifEmpty { all }
        } else {
            all
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* If denied, audio still plays in foreground service; lock-screen controls may be hidden by OS. */ }

    fun ensureNotificationPermissionAndPlay(playAction: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        playAction()
    }

    LaunchedEffect(feedSources) {
        pressVm.loadFeedsIfChanged(feedSources)
    }

    LaunchedEffect(prefs.cityName, prefs.cityRegion, prefs.latitude, prefs.longitude) {
        weatherVm.loadForLocationIfChanged(
            prefs.cityName,
            prefs.cityRegion,
            prefs.latitude,
            prefs.longitude
        )
    }

    LaunchedEffect(userMessage) {
        userMessage?.let {
            snackbarHostState.showSnackbar(it)
            sessionVm.clearMessage()
        }
    }

    LaunchedEffect(currentTab, radioStations, prefs.favoriteRadioIds) {
        if (
            currentTab == PulsoTab.RADIO &&
            !hasAutoPlayedRadio &&
            !userStoppedRadio &&
            !radioPlayback.hasActiveSession &&
            radioStations.isNotEmpty()
        ) {
            val byId = radioStations.associateBy { it.id }
            val topStation = prefs.favoriteRadioIds.firstNotNullOfOrNull { byId[it] }
                ?: radioStations.firstOrNull()
            if (topStation != null) {
                hasAutoPlayedRadio = true
                PlaybackControllerHolder.playStation(context, topStation)
            }
        }
    }

    BackHandler(enabled = currentTab != PulsoTab.RADIO) {
        currentTab = PulsoTab.RADIO
    }

    val todayFormatted = remember {
        SimpleDateFormat("EEEE, d MMM", Locale("es", "ES"))
            .format(Date())
            .replaceFirstChar { it.uppercase() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_zapping_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = todayFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            showDigestSheet = true
                            if (digestState is DigestUiState.Idle) {
                                val weather = (weatherState as? WeatherUiState.Success)?.report
                                digestVm.generateDigest(digestArticles(), weather) { sessionVm.markDigestViewed() }
                            }
                        },
                        modifier = Modifier.testTag("topbar_digest_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = stringResource(R.string.press_digest_cta),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("topbar_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                PersistentMiniPlayer(
                    state = radioPlayback,
                    visible = currentTab != PulsoTab.RADIO,
                    onTogglePlayPause = {
                        userStoppedRadio = radioPlayback.isPlaying
                        PlaybackControllerHolder.togglePlayPause()
                    },
                    onStop = {
                        userStoppedRadio = true
                        PlaybackControllerHolder.stop()
                    },
                    onTapOpenRadio = { currentTab = PulsoTab.RADIO }
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 2.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    PulsoTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                when (tab) {
                    PulsoTab.RADIO -> RadioScreen(
                        stations = radioStations,
                        favoriteIds = prefs.favoriteRadioIds,
                        playbackState = radioPlayback,
                        onPlayStation = { station ->
                            userStoppedRadio = false
                            ensureNotificationPermissionAndPlay {
                                PlaybackControllerHolder.playStation(context, station)
                            }
                        },
                        onTogglePlayPause = {
                            userStoppedRadio = radioPlayback.isPlaying
                            PlaybackControllerHolder.togglePlayPause()
                        },
                        onStop = {
                            userStoppedRadio = true
                            PlaybackControllerHolder.stop()
                        },
                        onToggleFavorite = { sessionVm.toggleFavoriteRadio(it) },
                        onReorderFavorites = { sessionVm.setFavoriteRadioOrder(it) },
                        onAddCustomRadio = { addChannelDialogType = ChannelType.RADIO },
                        onDeleteCustomRadio = { sessionVm.deleteCustomChannel(it) }
                    )

                    PulsoTab.PRESS -> PressScreen(
                        sources = feedSources,
                        favoriteFeedIds = prefs.favoriteFeedIds,
                        uiState = pressState,
                        isRefreshing = isPressRefreshing,
                        readArticleIds = readIds,
                        dailyLimit = prefs.dailyLimit,
                        onRefresh = { pressVm.refreshFeeds(feedSources) },
                        onMarkRead = { article ->
                            sessionVm.markArticleRead(article.idHash)
                        },
                        onOpenDigest = {
                            showDigestSheet = true
                            if (digestState is DigestUiState.Idle) {
                                val weather = (weatherState as? WeatherUiState.Success)?.report
                                digestVm.generateDigest(digestArticles(), weather) { sessionVm.markDigestViewed() }
                            }
                        },
                        onAddSource = { showAddFeedDialog = true },
                        onManageSources = { showManageSourcesSheet = true }
                    )

                    PulsoTab.TV -> TvScreen(
                        channels = tvChannels,
                        favoriteIds = prefs.favoriteTvIds,
                        isLoadingList = isLoadingTdt,
                        onRefreshList = { sessionVm.refreshTdtChannels() },
                        onToggleFavorite = { sessionVm.toggleFavoriteTv(it) },
                        onReorderFavorites = { sessionVm.setFavoriteTvOrder(it) },
                        onAddCustomTv = { addChannelDialogType = ChannelType.TV },
                        onDeleteCustomTv = { sessionVm.deleteCustomChannel(it) }
                    )

                    PulsoTab.WEATHER -> WeatherScreen(
                        uiState = weatherState,
                        searchResults = searchResults,
                        isSearching = isSearching,
                        onSearchQueryChanged = { weatherVm.onSearchQueryChanged(it) },
                        onSelectCity = { city ->
                            weatherVm.clearSearch()
                            sessionVm.saveCity(city.name, city.region, city.latitude, city.longitude)
                        },
                        onRefresh = {
                            weatherVm.refreshWeather(
                                prefs.cityName,
                                prefs.cityRegion,
                                prefs.latitude,
                                prefs.longitude
                            )
                        }
                    )
                }
            }
        }
    }

    if (showAddFeedDialog) {
        AddCustomSourceDialog(
            onDismiss = { showAddFeedDialog = false },
            onSubmit = { name, url, isYt, cat, onDone ->
                sessionVm.addCustomFeed(name, url, isYt, cat, onDone)
            }
        )
    }

    addChannelDialogType?.let { type ->
        AddCustomChannelDialog(
            initialType = type,
            onDismiss = { addChannelDialogType = null },
            onSubmit = { name, url, chType, cat, onDone ->
                sessionVm.addCustomChannel(name, url, chType, cat, onDone)
            }
        )
    }

    if (showManageSourcesSheet) {
        ManageSourcesSheet(
            sources = feedSources,
            favoriteFeedIds = prefs.favoriteFeedIds,
            hiddenDefaultCount = prefs.hiddenDefaultFeedIds.size,
            onToggleFavorite = { sessionVm.toggleFavoriteFeed(it) },
            onRemoveSource = { sessionVm.removeFeedSource(it) },
            onAddSource = { showAddFeedDialog = true },
            onRestoreDefaults = { sessionVm.restoreDefaultFeeds() },
            onDismiss = { showManageSourcesSheet = false }
        )
    }

    if (showDigestSheet) {
        DailyDigestSheet(
            state = digestState,
            sourcesSummary = digestSourcesSummary,
            onGenerate = {
                val weather = (weatherState as? WeatherUiState.Success)?.report
                digestVm.generateDigest(digestArticles(), weather) { sessionVm.markDigestViewed() }
            },
            onDismiss = { showDigestSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            context = context,
            darkMode = prefs.darkMode,
            dailyLimit = prefs.dailyLimit,
            activeSourcesCount = feedSources.size,
            favoriteSourcesCount = activeFavoriteSources.size,
            onSelectDarkMode = { sessionVm.saveDarkMode(it) },
            onSelectDailyLimit = { sessionVm.saveDailyLimit(it) },
            onOpenManageSources = {
                showSettingsSheet = false
                showManageSourcesSheet = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
