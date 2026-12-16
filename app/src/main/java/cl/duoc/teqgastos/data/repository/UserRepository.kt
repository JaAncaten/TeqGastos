package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.AuthResult
import cl.duoc.teqgastos.model.User

/**
 * Repositorio para la autenticación y consulta de usuarios en la base de datos local.
 */
class UserRepository(private val db: TeqDatabase) {

    fun authenticate(email: String, password: String): AuthResult {
        return db.authenticateUser(email, password)
    }

    fun getUserById(id: String): User? {
        return db.getUserById(id)
    }
}
