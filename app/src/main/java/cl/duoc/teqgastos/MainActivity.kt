package cl.duoc.teqgastos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import cl.duoc.teqgastos.ui.navigation.AppNavigation
import cl.duoc.teqgastos.viewmodel.MainViewModel

/**
 * Actividad principal que actúa como punto de entrada de la aplicación.
 * Inicializa el MainViewModel y delega la navegación a AppNavigation.
 */
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppNavigation(viewModel = mainViewModel)
        }
    }
}
