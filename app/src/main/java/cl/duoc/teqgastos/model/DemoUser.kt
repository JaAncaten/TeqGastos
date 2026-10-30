package cl.duoc.teqgastos.model

/**
 * Representa un usuario del sistema para autenticación y gestión de roles.
 */
data class User(
    val id: String,
    val nombre: String,
    val email: String,
    val rol: String,
    val equipo: String = "S1",
    val activo: Boolean = true
)

/**
 * Alias para mantener compatibilidad con referencias existentes a DemoUser.
 */
typealias DemoUser = User

/**
 * Resultado de la autenticación de usuarios.
 */
sealed class AuthResult {
    data class Success(val user: User) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

/**
 * Datos semilla de usuarios para la demostración con sus credenciales de prueba.
 *
 * Cuentas de prueba disponibles:
 * 1. Técnico A (TECNICO):  tecnico1@teqgastos.cl / Tecnico123!
 * 2. Técnico B (TECNICO):  tecnico2@teqgastos.cl / Tecnico123!
 * 3. Jefatura  (JEFATURA): jefatura@teqgastos.cl / Jefatura123!
 * 4. Finanzas  (FINANZAS): finanzas@teqgastos.cl / Finanzas123!
 */
data class DemoUserSeed(
    val id: String,
    val nombre: String,
    val email: String,
    val rawPassword: String,
    val rol: String,
    val equipo: String = "S1"
)

val demoUsersSeed = listOf(
    DemoUserSeed("tec1", "Técnico A", "tecnico1@teqgastos.cl", "Tecnico123!", "TECNICO"),
    DemoUserSeed("tec2", "Técnico B", "tecnico2@teqgastos.cl", "Tecnico123!", "TECNICO"),
    DemoUserSeed("jef1", "Jefatura", "jefatura@teqgastos.cl", "Jefatura123!", "JEFATURA"),
    DemoUserSeed("fin1", "Finanzas", "finanzas@teqgastos.cl", "Finanzas123!", "FINANZAS")
)

val demoUsers = listOf(
    User("tec1", "Técnico A", "tecnico1@teqgastos.cl", "TECNICO"),
    User("tec2", "Técnico B", "tecnico2@teqgastos.cl", "TECNICO"),
    User("jef1", "Jefatura", "jefatura@teqgastos.cl", "JEFATURA"),
    User("fin1", "Finanzas", "finanzas@teqgastos.cl", "FINANZAS")
)
