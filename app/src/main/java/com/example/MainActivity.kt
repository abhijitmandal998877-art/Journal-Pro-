package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.JournalViewModel

enum class Screen {
    Splash,
    Login,
    Register,
    Dashboard,
    AddCustomer,
    CustomerDetail,
    Settings,
    Developer
}

class MainActivity : ComponentActivity() {

    private val viewModel: JournalViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            val useDarkMode by viewModel.isDarkTheme.collectAsState()

            MyApplicationTheme(darkTheme = useDarkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    var currentScreen by remember { mutableStateOf(Screen.Splash) }

                    // Standard custom back handler logic for native navigation feel
                    BackHandler(enabled = currentScreen != Screen.Dashboard && currentScreen != Screen.Login) {
                        when (currentScreen) {
                            Screen.Register -> currentScreen = Screen.Login
                            Screen.AddCustomer -> currentScreen = Screen.Dashboard
                            Screen.CustomerDetail -> currentScreen = Screen.Dashboard
                            Screen.Settings -> currentScreen = Screen.Dashboard
                            Screen.Developer -> currentScreen = Screen.Dashboard
                            else -> finish() // Close activity otherwise
                        }
                    }

                    // Elegant single-activity cross-fading screen transition
                    Crossfade(
                        targetState = currentScreen,
                        animationSpec = tween(durationMillis = 350),
                        label = "screen_routing"
                    ) { screen ->
                        when (screen) {
                            Screen.Splash -> {
                                SplashScreen(
                                    onNavigate = { isLoggedIn ->
                                        currentScreen = if (isLoggedIn) Screen.Dashboard else Screen.Login
                                    },
                                    viewModel = viewModel
                                )
                            }
                            
                            Screen.Login -> {
                                LoginScreen(
                                    viewModel = viewModel,
                                    onLoginSuccess = {
                                        currentScreen = Screen.Dashboard
                                    },
                                    onNavigateToRegister = {
                                        currentScreen = Screen.Register
                                    }
                                )
                            }
                            
                            Screen.Register -> {
                                RegisterScreen(
                                    viewModel = viewModel,
                                    onRegisterSuccess = {
                                        currentScreen = Screen.Dashboard
                                    },
                                    onNavigateToLogin = {
                                        currentScreen = Screen.Login
                                    }
                                )
                            }
                            
                            Screen.Dashboard -> {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    onCustomerSelected = { customer ->
                                        viewModel.loadCustomerDetails(customer)
                                        currentScreen = Screen.CustomerDetail
                                    },
                                    onNavigateToAddCustomer = {
                                        currentScreen = Screen.AddCustomer
                                    },
                                    onNavigateToSettings = {
                                        currentScreen = Screen.Settings
                                    },
                                    onNavigateToDeveloper = {
                                        currentScreen = Screen.Developer
                                    }
                                )
                            }
                            
                            Screen.AddCustomer -> {
                                AddCustomerScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = {
                                        currentScreen = Screen.Dashboard
                                    }
                                )
                            }
                            
                            Screen.CustomerDetail -> {
                                CustomerDetailScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = {
                                        viewModel.refreshCustomers()
                                        currentScreen = Screen.Dashboard
                                    }
                                )
                            }
                            
                            Screen.Settings -> {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = {
                                        currentScreen = Screen.Dashboard
                                    },
                                    onLogout = {
                                        currentScreen = Screen.Login
                                    }
                                )
                            }
                            
                            Screen.Developer -> {
                                DeveloperScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = {
                                        currentScreen = Screen.Dashboard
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
