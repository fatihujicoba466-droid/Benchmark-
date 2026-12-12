package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.BenchmarkDetailDialog
import com.example.ui.screens.BenchmarkScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.StressTestScreen
import com.example.ui.theme.BenchLabTheme
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabDeepNavy
import com.example.ui.theme.LabObsidian
import com.example.ui.theme.LabOrange
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.viewmodel.BenchLabViewModel

enum class LabTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    BENCHMARK(
        titleRes = R.string.nav_benchmark,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_tab_benchmark"
    ),
    STRESS(
        titleRes = R.string.nav_stress,
        selectedIcon = Icons.Filled.LocalFireDepartment,
        unselectedIcon = Icons.Outlined.LocalFireDepartment,
        testTag = "nav_tab_stress"
    ),
    HISTORY(
        titleRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            BenchLabTheme {
                BenchLabRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BenchLabRoot(
    viewModel: BenchLabViewModel = viewModel()
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val latestResult by viewModel.latestResult.collectAsStateWithLifecycle()
    val historyRecords by viewModel.historyRecords.collectAsStateWithLifecycle()
    val selectedDurationSec by viewModel.selectedStressDurationSec.collectAsStateWithLifecycle()
    val isCompareMode by viewModel.isCompareMode.collectAsStateWithLifecycle()
    val compareSelectedIds by viewModel.compareSelectedIds.collectAsStateWithLifecycle()
    val detailRecord by viewModel.detailRecord.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(LabTab.BENCHMARK) }

    BackHandler(enabled = detailRecord != null || isCompareMode || currentTab != LabTab.BENCHMARK) {
        when {
            detailRecord != null -> viewModel.closeDetail()
            isCompareMode -> viewModel.toggleCompareMode()
            currentTab != LabTab.BENCHMARK && !liveState.isRunning -> currentTab = LabTab.BENCHMARK
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = LabObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = LabTextPrimary
                            )
                            Surface(
                                color = if (liveState.isRunning) LabOrange.copy(alpha = 0.2f) else LabCyanContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (liveState.isRunning) LabOrange.copy(alpha = 0.7f) else LabCyan.copy(alpha = 0.4f)
                                )
                            ) {
                                Text(
                                    text = if (liveState.isRunning) "LIVE" else "LAB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (liveState.isRunning) LabOrange else LabCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = LabDeepNavy
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = LabDeepNavy,
                        tonalElevation = 0.dp
                    ) {
                        LabTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!liveState.isRunning) {
                                        currentTab = tab
                                    }
                                },
                                enabled = !liveState.isRunning || selected,
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.titleRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LabCyan,
                                    selectedTextColor = LabCyan,
                                    indicatorColor = LabCyanContainer,
                                    unselectedIconColor = LabTextMuted,
                                    unselectedTextColor = LabTextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = LabDeepNavy,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.15f))
                        LabTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (!liveState.isRunning) {
                                        currentTab = tab
                                    }
                                },
                                enabled = !liveState.isRunning || selected,
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.titleRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = LabCyan,
                                    selectedTextColor = LabCyan,
                                    indicatorColor = LabCyanContainer,
                                    unselectedIconColor = LabTextMuted,
                                    unselectedTextColor = LabTextSecondary
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        LabTab.BENCHMARK -> {
                            BenchmarkScreen(
                                telemetry = telemetry,
                                liveState = liveState,
                                latestResult = latestResult,
                                lastHistoryRecord = historyRecords.firstOrNull(),
                                gpuRenderer = viewModel.gpuRenderer,
                                onStartBenchmark = { mode -> viewModel.startBenchmark(mode) },
                                onStopBenchmark = { viewModel.stopBenchmark() },
                                onDismissResult = { viewModel.dismissLatestResult() },
                                onOpenRecordDetail = { rec -> viewModel.openDetail(rec) },
                                onNavigateToHistory = {
                                    viewModel.dismissLatestResult()
                                    currentTab = LabTab.HISTORY
                                }
                            )
                        }

                        LabTab.STRESS -> {
                            StressTestScreen(
                                telemetry = telemetry,
                                liveState = liveState,
                                selectedDurationSec = selectedDurationSec,
                                latestStressResult = latestResult?.takeIf {
                                    it.mode == com.example.model.BenchmarkMode.STRESS
                                } ?: historyRecords.firstOrNull {
                                    it.mode == com.example.model.BenchmarkMode.STRESS
                                },
                                gpuRenderer = viewModel.gpuRenderer,
                                onSelectDuration = { sec -> viewModel.selectStressDuration(sec) },
                                onStartStressTest = {
                                    viewModel.startBenchmark(com.example.model.BenchmarkMode.STRESS)
                                },
                                onStopStressTest = { viewModel.stopBenchmark() }
                            )
                        }

                        LabTab.HISTORY -> {
                            HistoryScreen(
                                records = historyRecords,
                                isCompareMode = isCompareMode,
                                compareSelectedIds = compareSelectedIds,
                                detailRecord = detailRecord,
                                onToggleCompareMode = { viewModel.toggleCompareMode() },
                                onToggleSelectForCompare = { id -> viewModel.toggleCompareSelection(id) },
                                onOpenDetail = { rec -> viewModel.openDetail(rec) },
                                onCloseDetail = { viewModel.closeDetail() },
                                onDeleteRecord = { id -> viewModel.deleteRecord(id) }
                            )
                        }
                    }

                    if (detailRecord != null && currentTab != LabTab.HISTORY) {
                        BenchmarkDetailDialog(
                            record = detailRecord!!,
                            onDismiss = { viewModel.closeDetail() },
                            onDelete = { viewModel.deleteRecord(detailRecord!!.id) }
                        )
                    }
                }
            }
        }
    }
}
