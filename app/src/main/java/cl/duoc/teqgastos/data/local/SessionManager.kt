package cl.duoc.teqgastos.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Gestor de sesiones de usuario que mantiene la persistencia mediante SharedPreferences.
 */
class SessionManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "teqgastos_session_prefs"
        private const val KEY_USER_ID = "logged_user_id"
        private const val KEY_USER_EMAIL = "logged_user_email"
    }

    /**
     * Guarda la sesión activa del usuario.
     */
    fun saveSession(userId: String, email: String) {
        prefs.edit()
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USER_EMAIL, email)
            .apply()
    }

    /**
     * Obtiene el ID del usuario actualmente con sesión iniciada, o null si no hay sesión.
     */
    fun getSavedUserId(): String? {
        return prefs.getString(KEY_USER_ID, null)
    }

    /**
     * Elimina los datos de sesión activa (Cierre de sesión).
     */
    fun clearSession() {
        prefs.edit()
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .apply()
    }
}
