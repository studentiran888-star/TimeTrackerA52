package ir.a52.timetracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import ir.a52.timetracker.ui.MainViewModel
import ir.a52.timetracker.ui.screens.HomeScreen
import ir.a52.timetracker.ui.screens.ReportScreen
import ir.a52.timetracker.ui.screens.SettingsScreen
import ir.a52.timetracker.ui.theme.AccentBlue
import ir.a52.timetracker.ui.theme.AmoledBlack
import ir.a52.timetracker.ui.theme.SurfaceCard
import ir.a52.timetracker.ui.theme.TextPrimary
import ir.a52.timetracker.ui.theme.TextSecondary
import ir.a52.timetracker.ui.theme.TimeTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TimeTrackerTheme {
                // راست‌به‌چپ کردن کل رابط کاربری برای زبان فارسی
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MainAppScreen(viewModel)
                }
            }
        }
    }
}

@Composable
private fun MainAppScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // درخواست مجوز نوتیفیکیشن در اندروید ۱۳ و ۱۴
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val activeTimers by viewModel.activeTimers.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val titleSuggestions by viewModel.titleSuggestions.collectAsState()
    val subSuggestions by viewModel.subCategorySuggestions.collectAsState()
    val selectedDayStartMs by viewModel.selectedDayStartMs.collectAsState()
    val daySessions by viewModel.daySessions.collectAsState()
    val silentMode by viewModel.silentMode.collectAsState()
    val alarmSeconds by viewModel.alarmSeconds.collectAsState()
    val similarityCandidates by viewModel.similarityCandidates.collectAsState()
    val toastMsg by viewModel.toastMessage.collectAsState()

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val json = viewModel.exportJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "پشتیبان JSON ذخیره شد", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val csv = "\uFEFF" + viewModel.exportCsv()
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "پشتیبان CSV ذخیره شد", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var currentTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = AmoledBlack,
        bottomBar = {
            NavigationBar(containerColor = SurfaceCard) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.Timer, contentDescription = null) },
                    label = { Text("تایمرها") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmoledBlack,
                        selectedTextColor = AccentBlue,
                        indicatorColor = AccentBlue,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.PieChart, contentDescription = null) },
                    label = { Text("گزارش شب") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmoledBlack,
                        selectedTextColor = AccentBlue,
                        indicatorColor = AccentBlue,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("تنظیمات") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmoledBlack,
                        selectedTextColor = AccentBlue,
                        indicatorColor = AccentBlue,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (currentTab) {
                0 -> HomeScreen(
                    activeTimers = activeTimers,
                    presets = presets,
                    titleSuggestions = titleSuggestions,
                    subCategorySuggestions = subSuggestions,
                    silentMode = silentMode,
                    onToggleSilentMode = viewModel::toggleSilentMode,
                    onTitleChanged = viewModel::updateTitleForSubSuggestions,
                    onStartTimer = viewModel::startTimer,
                    onPauseResume = viewModel::pauseOrResume,
                    onStopAndSave = viewModel::stopAndSave,
                    onDiscard = viewModel::discardTimer
                )

                1 -> ReportScreen(
                    dayStartMs = selectedDayStartMs,
                    sessions = daySessions,
                    onPrevDay = { viewModel.shiftSelectedDay(-1) },
                    onNextDay = { viewModel.shiftSelectedDay(1) },
                    onBuildReportText = { viewModel.buildNightlyReportText(daySessions) },
                    onAddManualSession = viewModel::addManualSession,
                    onDeleteSession = viewModel::deleteSession,
                    onCopiedToast = {
                        Toast.makeText(context, "متن گزارش شب کپی شد", Toast.LENGTH_SHORT).show()
                    }
                )

                2 -> SettingsScreen(
                    silentMode = silentMode,
                    alarmSeconds = alarmSeconds,
                    presets = presets,
                    similarityCandidates = similarityCandidates,
                    onToggleSilentMode = viewModel::toggleSilentMode,
                    onAlarmSecondsChange = viewModel::setAlarmSeconds,
                    onAddPreset = viewModel::addPreset,
                    onDeletePreset = viewModel::deletePreset,
                    onRefreshSimilarity = viewModel::refreshSimilarityCandidates,
                    onMergeSimilar = viewModel::mergeSimilar,
                    onExportJson = { exportJsonLauncher.launch("timetracker-backup.json") },
                    onExportCsv = { exportCsvLauncher.launch("timetracker-backup.csv") }
                )
            }
        }
    }
}
