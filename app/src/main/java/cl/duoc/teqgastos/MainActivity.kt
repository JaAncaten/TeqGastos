package cl.duoc.teqgastos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import cl.duoc.teqgastos.ui.navigation.AppNavigation
import cl.duoc.teqgastos.viewmodel.MainViewModel

import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import cl.duoc.teqgastos.data.remote.BackendConnectionTest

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

        // Prueba temporal de conexión con Spring Boot
        lifecycleScope.launch {
            val resultado = BackendConnectionTest.checkConnection()

            Toast.makeText(
                this@MainActivity,
                resultado,
                Toast.LENGTH_LONG
            ).show()
        }

        setContent {
            AppNavigation(viewModel = mainViewModel)
        }
    }

}
