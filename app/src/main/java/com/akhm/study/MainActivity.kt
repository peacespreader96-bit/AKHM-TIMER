package com.akhm.study

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.akhm.study.domain.AppThemeMode
import com.akhm.study.domain.StudyStatsEngine
import com.akhm.study.domain.StudyTime
import com.akhm.study.ui.AkhmRoute
import com.akhm.study.ui.AkhmViewModel
import com.akhm.study.ui.ToastMessage
import com.akhm.study.ui.components.AboutDialog
import com.akhm.study.ui.components.FloatingNavBar
import com.akhm.study.ui.screens.FocusModeScreen
import com.akhm.study.ui.screens.HistoryScreen
import com.akhm.study.ui.screens.SetupScreen
import com.akhm.study.ui.screens.StatsScreen
import com.akhm.study.ui.screens.TimerScreen
import com.akhm.study.ui.theme.AkhmTheme
import com.akhm.study.ui.theme.IconGlassButton
import com.akhm.study.ui.theme.LocalAkhmColors
import com.akhm.study.ui.theme.NeonGlassBackdrop
import com.akhm.study.ui.theme.NeonPill
import com.akhm.study.ui.theme.PillTone
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: AkhmViewModel by viewModels {
        AkhmViewModel.Factory(applicationContext, (application as AkhmApp).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
            val route by viewModel.route.collectAsStateWithLifecycle()
            val showAbout by viewModel.showAboutDialog.collectAsStateWithLifecycle()
            val photoBitmaps by viewModel.photoBitmaps.collectAsStateWithLifecycle()

            AkhmTheme(themeMode = vaultState.themeMode) {
                ImmersiveBarController(isFocusMode = route == AkhmRoute.FOCUS)
                AkhmRootScaffold(
                    viewModel = viewModel,
                    vaultState = vaultState,
                    route = route,
                    showAbout = showAbout,
                    photoBitmaps = photoBitmaps
                )
            }
        }
    }

    @Composable
    private fun ImmersiveBarController(isFocusMode: Boolean) {
        DisposableEffect(isFocusMode) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFocusMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            onDispose {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

@Composable
private fun AkhmRootScaffold(
    viewModel: AkhmViewModel,
    vaultState: com.akhm.study.data.VaultState,
    route: AkhmRoute,
    showAbout: Boolean,
    photoBitmaps: List<android.graphics.Bitmap>
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalAkhmColors.current

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activeToast by remember { mutableStateOf<ToastMessage?>(null) }

    // Tick at 500ms only while Activity is RESUMED
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(500L)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toasts.collect { msg ->
            activeToast = msg
            delay(5000L)
            if (activeToast == msg) activeToast = null
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Timer runs accurately regardless of notification permission */ }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(StudyTime.MAX_PHOTOS)
    ) { uris ->
        viewModel.addPhotos(context.contentResolver, uris)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(context.contentResolver, uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreBackup(context.contentResolver, uri)
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportPdf(context.contentResolver, uri)
    }

    val stats = remember(vaultState.archive, nowMs / 1000L) {
        StudyStatsEngine.compute(vaultState.archive, nowMs)
    }

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NeonGlassBackdrop()

        if (route == AkhmRoute.FOCUS) {
            FocusModeScreen(
                archive = vaultState.archive,
                nowMs = nowMs,
                onToggleSession = { subject ->
                    requestNotifPermissionIfNeeded()
                    viewModel.toggleSession(subject)
                },
                onFinishSession = { subject -> viewModel.finishSession(subject) },
                onExitFocus = { viewModel.navigateTo(AkhmRoute.TIMER) }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 900.dp)
                ) {
                    TopBar(
                        themeMode = vaultState.themeMode,
                        hasStorageError = vaultState.storageError != null,
                        showFocusButton = route != AkhmRoute.SETUP,
                        onToggleTheme = { viewModel.toggleTheme() },
                        onEnterFocus = { viewModel.navigateTo(AkhmRoute.FOCUS) },
                        onOpenAbout = { viewModel.openAboutDialog() }
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    when (route) {
                        AkhmRoute.SETUP -> SetupScreen(
                            existingProfile = vaultState.archive.profile,
                            onSaveProfile = { name, timer -> viewModel.saveProfile(name, timer) },
                            onOpenLinkError = { viewModel.showNotice(it, isError = true) }
                        )
                        AkhmRoute.TIMER -> TimerScreen(
                            archive = vaultState.archive,
                            stats = stats,
                            nowMs = nowMs,
                            recoveredAtBoot = vaultState.recoveredAtBoot,
                            photoBitmaps = photoBitmaps,
                            onToggleSession = { subject ->
                                requestNotifPermissionIfNeeded()
                                viewModel.toggleSession(subject)
                            },
                            onFinishSession = { subject -> viewModel.finishSession(subject) },
                            onSubjectChanged = { subject -> viewModel.updateActiveSubject(subject) },
                            onPickPhotos = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        AkhmRoute.HISTORY -> HistoryScreen(
                            archive = vaultState.archive,
                            nowMs = nowMs,
                            onAddMissedBlock = { start, end, sub, done ->
                                viewModel.addMissedBlock(start, end, sub, done)
                            },
                            onSoftDeleteBlock = { id -> viewModel.softDeleteBlock(id) },
                            onRestoreBlock = { id -> viewModel.restoreBlock(id) },
                            onShowError = { msg -> viewModel.showNotice(msg, isError = true) }
                        )
                        AkhmRoute.STATS -> StatsScreen(
                            stats = stats,
                            walActive = vaultState.walActive,
                            storageError = vaultState.storageError,
                            hasPhotos = photoBitmaps.isNotEmpty(),
                            onExportPdf = {
                                val today = StudyTime.dayKey(nowMs).toString()
                                exportPdfLauncher.launch("akhm-study-report-$today.pdf")
                            },
                            onExportBackup = {
                                val today = StudyTime.dayKey(nowMs).toString()
                                exportBackupLauncher.launch("study-flow-backup-$today.json")
                            },
                            onRestoreBackup = {
                                restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onEditProfile = { viewModel.navigateTo(AkhmRoute.SETUP) },
                            onRemovePhotos = { viewModel.removePhotos() },
                            onOpenAbout = { viewModel.openAboutDialog() },
                            onEraseArchive = { viewModel.eraseArchive() }
                        )
                        AkhmRoute.FOCUS -> Unit
                    }

                    // Bottom clearance for floating navigation pill
                    Spacer(modifier = Modifier.height(108.dp))
                }
            }

            if (route != AkhmRoute.SETUP) {
                FloatingNavBar(
                    currentRoute = route,
                    onSelect = { viewModel.navigateTo(it) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        activeToast?.let { toast ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (route == AkhmRoute.FOCUS) 28.dp else 94.dp)
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 540.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.glass2)
                    .border(
                        1.dp,
                        if (toast.isError) colors.red.copy(alpha = 0.55f) else colors.line2,
                        RoundedCornerShape(15.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = toast.text,
                    color = colors.ink,
                    fontSize = 13.sp
                )
            }
        }

        if (showAbout) {
            AboutDialog(
                onDismiss = { viewModel.dismissAboutDialog() },
                onOpenLinkError = { viewModel.showNotice(it, isError = true) }
            )
        }
    }
}

@Composable
private fun TopBar(
    themeMode: AppThemeMode,
    hasStorageError: Boolean,
    showFocusButton: Boolean,
    onToggleTheme: () -> Unit,
    onEnterFocus: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val colors = LocalAkhmColors.current
    val markBrush = remember(colors.cyan, colors.violet) {
        Brush.linearGradient(
            listOf(colors.cyan.copy(alpha = 0.18f), colors.violet.copy(alpha = 0.14f))
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(markBrush)
                    .border(1.dp, colors.line2, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("⌁", color = colors.cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(
                    text = "AKHM",
                    color = colors.ink,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                    fontSize = 15.sp
                )
                Text(
                    text = "OFFLINE STUDY ARCHIVE",
                    color = colors.muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeonPill(
                text = if (hasStorageError) "VAULT ERR" else "VAULT",
                tone = if (hasStorageError) PillTone.WARN else PillTone.NEUTRAL,
                showPulseDot = true
            )
            IconGlassButton(
                symbol = if (themeMode == AppThemeMode.DARK) "☼" else "☾",
                contentDescription = "Switch color theme",
                onClick = onToggleTheme
            )
            if (showFocusButton) {
                IconGlassButton(
                    symbol = "⛶",
                    contentDescription = "Enter focus mode",
                    onClick = onEnterFocus
                )
            }
            IconGlassButton(
                symbol = "ⓘ",
                contentDescription = "About AKHM",
                onClick = onOpenAbout
            )
        }
    }
}
