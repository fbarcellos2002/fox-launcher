package com.fbarcellos.foxlauncher

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.ui.components.AppActionSheet
import com.fbarcellos.foxlauncher.ui.components.FolderDialog
import com.fbarcellos.foxlauncher.ui.components.UpdateBannerDialog
import com.fbarcellos.foxlauncher.ui.components.WidgetPickerSheet
import com.fbarcellos.foxlauncher.ui.drawer.AppDrawerSheet
import com.fbarcellos.foxlauncher.ui.home.HomeScreen
import com.fbarcellos.foxlauncher.ui.home.LauncherViewModel
import com.fbarcellos.foxlauncher.ui.settings.SettingsSheet
import com.fbarcellos.foxlauncher.ui.theme.FoxLauncherTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetProvider: AppWidgetProviderInfo? = null

    private var homeReturnSignal by mutableIntStateOf(0)

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val widgetId = pendingWidgetId
        val provider = pendingWidgetProvider
        if (result.resultCode == RESULT_OK &&
            widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            provider != null
        ) {
            configureOrFinishWidget(widgetId, provider)
        } else {
            cancelPendingWidget()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        appWidgetHost = AppWidgetHost(applicationContext, APPWIDGET_HOST_ID)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            var isDrawerOpen by remember { mutableStateOf(false) }
            var isSettingsOpen by remember { mutableStateOf(false) }
            var openFolderId by remember { mutableStateOf<String?>(null) }
            var selectedAppForAction by remember { mutableStateOf<AppInfo?>(null) }
            var showHomeQuickMenu by remember { mutableStateOf(false) }
            var showWidgetPicker by remember { mutableStateOf(false) }
            var widgetEditMode by remember { mutableStateOf(false) }
            var showUpdateDialog by remember { mutableStateOf(false) }

            val openFolder = remember(uiState.layout.folders, openFolderId) {
                uiState.layout.folders.firstOrNull { it.id == openFolderId }
            }

            val availableUpdate = (uiState.updateState as? UpdateCheckResult.Available)?.release
            val hasOverlay = isDrawerOpen || isSettingsOpen || openFolder != null

            // Ao apertar o botão Home do Android, fecha overlays e volta à tela inicial
            LaunchedEffect(homeReturnSignal) {
                if (homeReturnSignal > 0) {
                    isDrawerOpen = false
                    isSettingsOpen = false
                    openFolderId = null
                    selectedAppForAction = null
                    showHomeQuickMenu = false
                    showWidgetPicker = false
                    widgetEditMode = false
                }
            }

            // Blur nativo acelerado por GPU sobre o papel de parede do sistema (Android 12+)
            LaunchedEffect(hasOverlay, uiState.settings.enableBlur) {
                applyWindowBackgroundBlur(hasOverlay && uiState.settings.enableBlur)
            }

            // Bloqueia o botão Voltar na Home e fecha overlays na ordem correta
            BackHandler(enabled = true) {
                when {
                    showUpdateDialog -> showUpdateDialog = false
                    selectedAppForAction != null -> selectedAppForAction = null
                    showWidgetPicker -> showWidgetPicker = false
                    showHomeQuickMenu -> showHomeQuickMenu = false
                    openFolderId != null -> openFolderId = null
                    isSettingsOpen -> isSettingsOpen = false
                    isDrawerOpen -> isDrawerOpen = false
                    widgetEditMode -> widgetEditMode = false
                    else -> {
                        // Na Home principal: ignora o botão Voltar, como todo launcher padrão
                    }
                }
            }

            FoxLauncherTheme(
                themeMode = uiState.settings.themeMode,
                colorSource = uiState.settings.colorSource,
            ) {
                val homeBlurModifier = if (hasOverlay && uiState.settings.enableBlur) {
                    Modifier.blur(18.dp)
                } else {
                    Modifier
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(
                        uiState = uiState,
                        iconCache = viewModel.iconCache,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        widgetEditMode = widgetEditMode,
                        hasUpdateAvailable = availableUpdate != null,
                        onOpenDrawer = {
                            widgetEditMode = false
                            isDrawerOpen = true
                        },
                        onExpandNotifications = { expandNotificationShade() },
                        onOpenHomeMenu = { showHomeQuickMenu = true },
                        onOpenClock = { openClockApp() },
                        onAppClick = { launchApp(it) },
                        onAppLongClick = { selectedAppForAction = it },
                        onFolderClick = { openFolderId = it.id },
                        onFolderLongClick = { openFolderId = it.id },
                        onWidgetHeightChange = { widgetId, delta ->
                            viewModel.adjustWidgetHeight(widgetId, delta)
                        },
                        onRemoveWidget = { widgetId ->
                            removeAppWidget(widgetId)
                        },
                        onExitWidgetEditMode = { widgetEditMode = false },
                        onUpdateBadgeClick = { showUpdateDialog = true },
                        modifier = homeBlurModifier,
                    )

                    // Gaveta de aplicativos (Vertical ou Horizontal Paginada One UI)
                    AnimatedVisibility(
                        visible = isDrawerOpen && !isSettingsOpen,
                        enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
                    ) {
                        AppDrawerSheet(
                            apps = uiState.visibleDrawerApps,
                            settings = uiState.settings,
                            iconCache = viewModel.iconCache,
                            hasUpdateAvailable = availableUpdate != null,
                            onAppClick = { app ->
                                isDrawerOpen = false
                                launchApp(app)
                            },
                            onAppLongClick = { app -> selectedAppForAction = app },
                            onSettingsClick = { isSettingsOpen = true },
                            onDismiss = { isDrawerOpen = false },
                        )
                    }

                    // Pasta centralizada estilo One UI
                    AnimatedVisibility(
                        visible = openFolder != null && !isSettingsOpen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        openFolder?.let { folder ->
                            val folderApps = remember(folder.appKeys, uiState.appsByKey) {
                                folder.appKeys.mapNotNull { uiState.appsByKey[it] }
                            }
                            FolderDialog(
                                folder = folder,
                                folderApps = folderApps,
                                allInstalledApps = uiState.installedApps,
                                iconCache = viewModel.iconCache,
                                onDismiss = { openFolderId = null },
                                onAppClick = { launchApp(it) },
                                onRemoveAppFromFolder = { app ->
                                    viewModel.removeAppFromFolder(folder.id, app)
                                },
                                onAddAppToFolder = { app ->
                                    viewModel.addAppToFolder(folder.id, app)
                                },
                                onRenameFolder = { newName ->
                                    viewModel.renameFolder(folder.id, newName)
                                },
                                onDeleteFolder = {
                                    viewModel.deleteFolder(folder.id)
                                    openFolderId = null
                                },
                            )
                        }
                    }

                    // Configurações do Fox Launcher
                    AnimatedVisibility(
                        visible = isSettingsOpen,
                        enter = slideInVertically(initialOffsetY = { it / 5 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 5 }) + fadeOut(),
                    ) {
                        SettingsSheet(
                            settings = uiState.settings,
                            hiddenApps = uiState.hiddenApps,
                            updateState = uiState.updateState,
                            iconCache = viewModel.iconCache,
                            onDrawerModeChange = viewModel::setDrawerMode,
                            onThemeModeChange = viewModel::setThemeMode,
                            onColorSourceChange = viewModel::setColorSource,
                            onGridColumnsChange = viewModel::setGridColumns,
                            onDrawerRowsChange = viewModel::setDrawerRows,
                            onShowClockChange = viewModel::setShowClock,
                            onEnableBlurChange = viewModel::setEnableBlur,
                            onShowHomeLabelsChange = viewModel::setShowAppLabelsOnHome,
                            onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                            onUnhideApp = { viewModel.setAppHidden(it, hidden = false) },
                            onCheckUpdatesNow = { viewModel.checkForUpdates(silent = false) },
                            onDownloadUpdate = { openUrl(it) },
                            onOpenWidgetPicker = { showWidgetPicker = true },
                            onToggleWidgetEditMode = { widgetEditMode = true },
                            onOpenDefaultLauncherSettings = { openDefaultLauncherSettings() },
                            onOpenWallpaperPicker = { openWallpaperPicker() },
                            onOpenGitHubRepo = {
                                openUrl("https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}")
                            },
                            onClose = { isSettingsOpen = false },
                        )
                    }

                    // Menu contextual ao segurar qualquer ícone
                    selectedAppForAction?.let { app ->
                        AppActionSheet(
                            app = app,
                            iconCache = viewModel.iconCache,
                            isInHome = uiState.layout.homeAppKeys.contains(app.componentKey),
                            isInDock = uiState.layout.dockKeys.contains(app.componentKey),
                            isHidden = uiState.layout.hiddenKeys.contains(app.componentKey),
                            folders = uiState.layout.folders,
                            onDismiss = { selectedAppForAction = null },
                            onToggleHome = { viewModel.toggleAppOnHome(app) },
                            onMoveHomeLeft = { viewModel.moveHomeApp(app, -1) },
                            onMoveHomeRight = { viewModel.moveHomeApp(app, 1) },
                            onToggleDock = { viewModel.toggleAppInDock(app) },
                            onAddToExistingFolder = { folderId ->
                                viewModel.addAppToFolder(folderId, app)
                            },
                            onCreateFolderWithApp = { folderName ->
                                viewModel.createFolder(folderName, app)
                            },
                            onToggleHidden = {
                                val currentlyHidden = uiState.layout.hiddenKeys.contains(app.componentKey)
                                viewModel.setAppHidden(app, !currentlyHidden)
                            },
                            onAppInfo = { openAppInfo(app.packageName) },
                            onUninstall = { requestUninstall(app.packageName) },
                        )
                    }

                    // Menu rápido estilo One UI ao segurar na Home
                    if (showHomeQuickMenu) {
                        HomeQuickMenuSheet(
                            hasWidgets = uiState.layout.widgets.isNotEmpty(),
                            onAddWidget = {
                                showHomeQuickMenu = false
                                showWidgetPicker = true
                            },
                            onEditWidgets = {
                                showHomeQuickMenu = false
                                widgetEditMode = true
                            },
                            onWallpaper = {
                                showHomeQuickMenu = false
                                openWallpaperPicker()
                            },
                            onSettings = {
                                showHomeQuickMenu = false
                                isSettingsOpen = true
                            },
                            onDismiss = { showHomeQuickMenu = false },
                        )
                    }

                    // Seletor de Widgets instalados
                    if (showWidgetPicker) {
                        WidgetPickerSheet(
                            appWidgetManager = appWidgetManager,
                            onSelectProvider = { provider -> startWidgetBinding(provider) },
                            onDismiss = { showWidgetPicker = false },
                        )
                    }

                    // Diálogo de nova atualização encontrada nas GitHub Releases
                    if (showUpdateDialog && availableUpdate != null) {
                        UpdateBannerDialog(
                            release = availableUpdate,
                            onDownloadClick = { url -> openUrl(url) },
                            onDismiss = { showUpdateDialog = false },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeReturnSignal++
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
    }

    @Deprecated("Necessário para retorno de startAppWidgetConfigureActivityForResult do AppWidgetHost")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = pendingWidgetId
            val provider = pendingWidgetProvider
            if (resultCode == RESULT_OK &&
                widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                provider != null
            ) {
                finalizeWidget(widgetId, provider)
            } else {
                cancelPendingWidget()
            }
        }
    }

    private fun startWidgetBinding(provider: AppWidgetProviderInfo) {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingWidgetProvider = provider

        val allowed = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, provider.provider)
        }.getOrDefault(false)

        if (allowed) {
            configureOrFinishWidget(widgetId, provider)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            }
            runCatching {
                bindWidgetLauncher.launch(bindIntent)
            }.onFailure {
                cancelPendingWidget()
                Toast.makeText(this, "Não foi possível vincular este widget.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configureOrFinishWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        if (provider.configure != null) {
            runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    widgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null,
                )
            }.onFailure {
                // Alguns widgets permitem uso direto mesmo se a configuração falhar
                finalizeWidget(widgetId, provider)
            }
        } else {
            finalizeWidget(widgetId, provider)
        }
    }

    private fun finalizeWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val initialHeight = when {
            provider.targetCellHeight > 0 -> (provider.targetCellHeight * 88).coerceIn(110, 360)
            provider.minHeight > 0 -> (provider.minHeight / density).toInt().coerceIn(110, 360)
            else -> 180
        }
        viewModel.addWidget(widgetId, initialHeight)
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetProvider = null
    }

    private fun cancelPendingWidget() {
        if (pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(pendingWidgetId) }
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetProvider = null
    }

    private fun removeAppWidget(appWidgetId: Int) {
        viewModel.removeWidget(appWidgetId)
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }

    private fun applyWindowBackgroundBlur(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val canBlur = windowManager.isCrossWindowBlurEnabled
                window.setBackgroundBlurRadius(if (enabled && canBlur) 44 else 0)
            }
        }
    }

    private fun launchApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        runCatching { startActivity(intent) }.onFailure {
            packageManager.getLaunchIntentForPackage(app.packageName)?.let { fallback ->
                runCatching { startActivity(fallback) }
            } ?: Toast.makeText(this, "Não foi possível abrir ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }
    }

    private fun openClockApp() {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openWallpaperPicker() {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        runCatching {
            startActivity(Intent.createChooser(intent, "Escolher papel de parede"))
        }
    }

    private fun openDefaultLauncherSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    private fun expandNotificationShade() {
        runCatching {
            val statusBarService = getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(statusBarService)
        }
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
        private const val REQUEST_CONFIGURE_WIDGET = 2048
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeQuickMenuSheet(
    hasWidgets: Boolean,
    onAddWidget: () -> Unit,
    onEditWidgets: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
        ) {
            Text(
                text = "Personalizar Tela Inicial",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 14.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickMenuTile(
                    iconRes = R.drawable.ic_widgets,
                    label = "Widgets",
                    onClick = onAddWidget,
                    modifier = Modifier.weight(1f),
                )
                if (hasWidgets) {
                    QuickMenuTile(
                        iconRes = R.drawable.ic_edit,
                        label = "Ajustar",
                        onClick = onEditWidgets,
                        modifier = Modifier.weight(1f),
                    )
                }
                QuickMenuTile(
                    iconRes = R.drawable.ic_wallpaper,
                    label = "Papel",
                    onClick = onWallpaper,
                    modifier = Modifier.weight(1f),
                )
                QuickMenuTile(
                    iconRes = R.drawable.ic_settings,
                    label = "Config.",
                    onClick = onSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuickMenuTile(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
