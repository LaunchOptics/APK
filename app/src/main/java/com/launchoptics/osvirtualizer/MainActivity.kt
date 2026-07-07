package com.launchoptics.osvirtualizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.launchoptics.osvirtualizer.ui.VmViewModel
import com.launchoptics.osvirtualizer.ui.screens.SettingsScreen
import com.launchoptics.osvirtualizer.ui.screens.VmConsoleScreen
import com.launchoptics.osvirtualizer.ui.screens.VmEditorScreen
import com.launchoptics.osvirtualizer.ui.screens.VmListScreen
import com.launchoptics.osvirtualizer.ui.theme.OsVirtualizerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: VmViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OsVirtualizerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(viewModel)
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(viewModel: VmViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "list") {
        composable("list") {
            VmListScreen(
                viewModel = viewModel,
                onOpenVm = { vmId -> navController.navigate("console/$vmId") },
                onEditVm = { vmId -> navController.navigate("editor/$vmId") },
                onNewVm = { navController.navigate("editor/-1") },
                onOpenSettings = { navController.navigate("settings") },
            )
        }
        composable(
            "editor/{vmId}",
            arguments = listOf(navArgument("vmId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val vmId = backStackEntry.arguments?.getLong("vmId") ?: -1L
            VmEditorScreen(
                viewModel = viewModel,
                vmId = if (vmId == -1L) null else vmId,
                onDone = { navController.popBackStack() },
            )
        }
        composable(
            "console/{vmId}",
            arguments = listOf(navArgument("vmId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val vmId = backStackEntry.arguments?.getLong("vmId") ?: return@composable
            VmConsoleScreen(
                viewModel = viewModel,
                vmId = vmId,
                onBack = { navController.popBackStack() },
            )
        }
        composable("settings") {
            SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
