package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.screens.CameraScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.EditorScreen
import com.example.viewmodel.PhotoViewModel
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.SlateGreyDark
import com.example.ui.theme.ClearWhite

enum class ActiveScreen {
    LIBRARY, CAMERA, COMMUNITY, PROFILE, EDITOR
}

class MainActivity : ComponentActivity() {
    private val viewModel: PhotoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                var currentScreen by remember { mutableStateOf(ActiveScreen.LIBRARY) }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (currentScreen != ActiveScreen.EDITOR) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.background,
                                contentColor = Color.Gray,
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .testTag("app_bottom_bar")
                            ) {
                                NavigationBarItem(
                                    selected = currentScreen == ActiveScreen.LIBRARY,
                                    onClick = { currentScreen = ActiveScreen.LIBRARY },
                                    icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = "Library") },
                                    label = { Text("Studio", style = MaterialTheme.typography.bodySmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeonSkyBlue,
                                        selectedTextColor = NeonSkyBlue,
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray,
                                        indicatorColor = Color.Transparent
                                    ),
                                    modifier = Modifier.testTag("nav_library_tab")
                                )
                                NavigationBarItem(
                                    selected = currentScreen == ActiveScreen.CAMERA,
                                    onClick = { currentScreen = ActiveScreen.CAMERA },
                                    icon = { Icon(Icons.Default.PhotoCamera, contentDescription = "Pro Camera") },
                                    label = { Text("RAW Cam", style = MaterialTheme.typography.bodySmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeonSkyBlue,
                                        selectedTextColor = NeonSkyBlue,
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray,
                                        indicatorColor = Color.Transparent
                                    ),
                                    modifier = Modifier.testTag("nav_camera_tab")
                                )
                                NavigationBarItem(
                                    selected = currentScreen == ActiveScreen.COMMUNITY,
                                    onClick = { currentScreen = ActiveScreen.COMMUNITY },
                                    icon = { Icon(Icons.Default.Explore, contentDescription = "Discover Feed") },
                                    label = { Text("Discovery", style = MaterialTheme.typography.bodySmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeonSkyBlue,
                                        selectedTextColor = NeonSkyBlue,
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray,
                                        indicatorColor = Color.Transparent
                                    ),
                                    modifier = Modifier.testTag("nav_community_tab")
                                )
                                NavigationBarItem(
                                    selected = currentScreen == ActiveScreen.PROFILE,
                                    onClick = { currentScreen = ActiveScreen.PROFILE },
                                    icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Profile") },
                                    label = { Text("Profile", style = MaterialTheme.typography.bodySmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeonSkyBlue,
                                        selectedTextColor = NeonSkyBlue,
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray,
                                        indicatorColor = Color.Transparent
                                    ),
                                    modifier = Modifier.testTag("nav_profile_tab")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (currentScreen == ActiveScreen.EDITOR) 0.dp else innerPadding.calculateBottomPadding())
                    ) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                fadeIn() togetherWith fadeOut()
                            },
                            label = "MainScreenNavigation"
                        ) { screen ->
                            when (screen) {
                                ActiveScreen.LIBRARY -> LibraryScreen(
                                    viewModel = viewModel,
                                    onProjectClicked = { proj ->
                                        viewModel.loadSelectedProject(proj)
                                        currentScreen = ActiveScreen.EDITOR
                                    },
                                    onNavigateToEditor = {
                                        currentScreen = ActiveScreen.EDITOR
                                    }
                                )
                                ActiveScreen.CAMERA -> CameraScreen(
                                    viewModel = viewModel,
                                    onPhotoCaptured = { bitmap ->
                                        // Captured photo enters editor workspace immediately in a simulated project
                                        viewModel.startEditingWithSample(PhotoViewModel.SAMPLE_2, "Shot_${System.currentTimeMillis() % 1000}")
                                        currentScreen = ActiveScreen.EDITOR
                                    }
                                )
                                ActiveScreen.COMMUNITY -> CommunityScreen(
                                    viewModel = viewModel,
                                    onUsePreset = { recipeName ->
                                        // Copy recipe settings over to base editing workspace in editor
                                        viewModel.startEditingWithSample(PhotoViewModel.SAMPLE_1, "Recipe Practice")
                                        currentScreen = ActiveScreen.EDITOR
                                    }
                                )
                                ActiveScreen.PROFILE -> ProfileScreen(
                                    viewModel = viewModel
                                )
                                ActiveScreen.EDITOR -> EditorScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = {
                                        currentScreen = ActiveScreen.LIBRARY
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
