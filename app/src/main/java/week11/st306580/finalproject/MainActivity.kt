package week11.st306580.finalproject

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import week11.st306580.finalproject.ui.auth.AuthScreen
import week11.st306580.finalproject.ui.main.MainScreen
import week11.st306580.finalproject.ui.theme.MASCOTTheme
import week11.st306580.finalproject.viewmodel.AuthViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MASCOTTheme {
                val authViewModel: AuthViewModel = viewModel()
                val uiState by authViewModel.uiState.collectAsState()

                if (uiState.isLoggedIn) {
                    MainScreen(
                        onLogout = { authViewModel.logout() }
                    )
                } else {
                    AuthScreen(
                        viewModel = authViewModel
                    )
                }
            }
        }
    }
}
