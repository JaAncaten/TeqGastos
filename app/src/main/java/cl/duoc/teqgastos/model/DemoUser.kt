package cl.duoc.teqgastos.model

/**
 * Representa un usuario del sistema para la simulación de perfiles.
 */
data class DemoUser(
    val id: String,
    val nombre: String,
    val rol: String,
    val equipo: String = "S1"
)

val demoUsers = listOf(
    DemoUser("tec1", "Técnico A", "TECNICO"),
    DemoUser("tec2", "Técnico B", "TECNICO"),
    DemoUser("jef1", "Jefatura", "JEFATURA"),
    DemoUser("fin1", "Finanzas", "FINANZAS")
)
