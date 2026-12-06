package week11.st306580.finalproject.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import week11.st306580.finalproject.ui.ai.AiAssistantScreen
import week11.st306580.finalproject.ui.home.HomeScreen
import week11.st306580.finalproject.ui.planner.PlannerScreen
import week11.st306580.finalproject.ui.profile.ProfileScreen
import week11.st306580.finalproject.ui.progress.ProgressScreen
import week11.st306580.finalproject.ui.quiz.QuizScreen

sealed class BottomNavItem(val route: String, val title: String, val icon: ImageVector) {
    object Home : BottomNavItem("home", "Home", Icons.Default.Home)
    object Planner : BottomNavItem("planner", "Planner", Icons.Default.DateRange)
    object AiAssistant : BottomNavItem("ai_assistant", "AI Assistant", Icons.Default.Star)
    object Progress : BottomNavItem("progress", "Progress", Icons.Default.CheckCircle)
}

@Composable
fun MainScreen(
    onLogout: () -> Unit
) {
    val navController = rememberNavController()
    val items = listOf(
        BottomNavItem.Home,
        BottomNavItem.Planner,
        BottomNavItem.AiAssistant,
        BottomNavItem.Progress
    )

    Scaffold(
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            if (currentRoute == "home" || currentRoute == "planner" || currentRoute == "ai_assistant" || currentRoute == "progress") {
                NavigationBar {
                    items.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.title) },
                            label = { Text(item.title) },
                            selected = currentRoute == item.route,
                            onClick = {
                                if (currentRoute != item.route) {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(BottomNavItem.Home.route) {
                HomeScreen(
                    onNavigateToProfile = { navController.navigate("profile") },
                    onNavigateToPlanner = { navController.navigate("planner") },
                    onNavigateToAiAssistant = { navController.navigate("ai_assistant") },
                    onNavigateToQuiz = { navController.navigate("quiz") }
                )
            }
            composable(BottomNavItem.Planner.route) {
                PlannerScreen()
            }
            composable(BottomNavItem.AiAssistant.route) {
                AiAssistantScreen(
                    onNavigateToQuiz = { navController.navigate("quiz") }
                )
            }
            composable(BottomNavItem.Progress.route) {
                ProgressScreen(
                    onNavigateToQuiz = { subject, topic ->
                        navController.navigate("quiz?subject=$subject&topic=$topic")
                    }
                )
            }
            composable("profile") {
                ProfileScreen(
                    onLogout = onLogout
                )
            }
            composable(
                route = "quiz?subject={subject}&topic={topic}",
                arguments = listOf(
                    navArgument("subject") { nullable = true; defaultValue = null },
                    navArgument("topic") { nullable = true; defaultValue = null }
                )
            ) { backStackEntry ->
                val subject = backStackEntry.arguments?.getString("subject")
                val topic = backStackEntry.arguments?.getString("topic")
                QuizScreen(
                    initialSubject = subject,
                    initialTopic = topic,
                    onBackToHome = { navController.popBackStack() }
                )
            }
        }
    }
}
