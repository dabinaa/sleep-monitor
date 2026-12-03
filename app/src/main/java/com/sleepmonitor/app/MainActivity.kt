package com.sleepmonitor.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sleepmonitor.app.ui.screens.HistoryScreen
import com.sleepmonitor.app.ui.screens.HomeScreen
import com.sleepmonitor.app.ui.screens.ReportDetailScreen
import com.sleepmonitor.app.ui.screens.SettingsAndKeepAliveScreen
import com.sleepmonitor.app.ui.theme.NightBackground
import com.sleepmonitor.app.ui.theme.NightSurface
import com.sleepmonitor.app.ui.theme.SleepMonitorTheme
import com.sleepmonitor.app.ui.viewmodel.SleepViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SleepMonitorTheme {
                SleepMonitorRoot()
            }
        }
    }
}

@Composable
private fun SleepMonitorRoot(vm: SleepViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()

    val liveState by vm.liveState.collectAsState()
    val settings by vm.settings.collectAsState()
    val sessions by vm.sessions.collectAsState()

    val requiredPermissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    val startAfterPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (micOk) {
            vm.startMonitoring()
        } else {
            Toast.makeText(context, "需要麦克风权限才能进行夜间声音与睡眠监测", Toast.LENGTH_LONG).show()
        }
    }

    val requestOnlyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* 设置页 ON_RESUME 会自动刷新状态 */ }

    // 监测结束生成报告后自动跳转报告详情页
    LaunchedEffect(liveState.lastCompletedSessionId) {
        val completedId = liveState.lastCompletedSessionId
        if (completedId != null) {
            vm.clearCompletedSessionFlag()
            navController.navigate("report/$completedId")
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val showBottomBar = !currentRoute.startsWith("report/")

    Scaffold(
        containerColor = NightBackground,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = NightSurface) {
                    NavigationBarItem(
                        selected = currentRoute == "home",
                        onClick = {
                            navController.navigate("home") {
                                popUpTo("home") { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                        label = { Text("监测") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "history",
                        onClick = {
                            navController.navigate("history") {
                                popUpTo("home") { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                        label = { Text("报告") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "settings",
                        onClick = {
                            navController.navigate("settings") {
                                popUpTo("home") { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                        label = { Text("设置与保活") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") {
                HomeScreen(
                    liveState = liveState,
                    settings = settings,
                    onRequestStartMonitoring = {
                        val micOk = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (micOk) {
                            vm.startMonitoring()
                        } else {
                            startAfterPermissionLauncher.launch(requiredPermissions)
                        }
                    },
                    onStopMonitoring = { vm.stopMonitoring() },
                    onDismissAlarm = { vm.dismissAlarm() },
                    onToggleAlarm = { enabled ->
                        vm.updateSettings { it.copy(smartAlarmEnabled = enabled) }
                    },
                    onToggleRecording = { enabled ->
                        vm.updateSettings { it.copy(recordingEnabled = enabled) }
                    },
                    onGoToSettings = { navController.navigate("settings") }
                )
            }

            composable("history") {
                HistoryScreen(
                    sessions = sessions,
                    onOpenReport = { id -> navController.navigate("report/$id") },
                    onDeleteSession = { id -> vm.deleteSession(id) }
                )
            }

            composable("settings") {
                SettingsAndKeepAliveScreen(
                    settings = settings,
                    onUpdateSettings = { vm.updateSettings(it) },
                    onRequestRuntimePermissions = {
                        requestOnlyLauncher.launch(requiredPermissions)
                    }
                )
            }

            composable(
                route = "report/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: 0L
                val session by vm.observeSession(sessionId).collectAsState(initial = null)
                val epochs by vm.observeEpochs(sessionId).collectAsState(initial = emptyList())
                val clips by vm.observeAudioClips(sessionId).collectAsState(initial = emptyList())

                ReportDetailScreen(
                    session = session,
                    epochs = epochs,
                    clips = clips,
                    onBack = { navController.popBackStack() },
                    onDeleteClip = { clip -> vm.deleteAudioClip(clip) }
                )
            }
        }
    }
}
