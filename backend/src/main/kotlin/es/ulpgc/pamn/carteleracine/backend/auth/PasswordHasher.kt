package es.ulpgc.pamn.carteleracine.backend.auth

import com.password4j.Argon2Function
import com.password4j.Password
import com.password4j.types.Argon2

/** Argon2id con los mínimos de OWASP (INF-08). El hash, en formato PHC, lleva sus parámetros dentro. */
object PasswordHasher {
    private const val MEMORY_KIB = 19_456   // 19 MiB
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private const val HASH_LENGTH_BYTES = 32
    private const val SALT_LENGTH_BYTES = 16

    private val argon2id = Argon2Function.getInstance(
        MEMORY_KIB, ITERATIONS, PARALLELISM, HASH_LENGTH_BYTES, Argon2.ID, Argon2Function.ARGON2_VERSION_13, // v=19
    )

    fun hash(password: String): String =
        Password.hash(password).addRandomSalt(SALT_LENGTH_BYTES).with(argon2id).result

    /** Verifica con los parámetros guardados en el hash: subirlos en el futuro no invalida las contraseñas antiguas. */
    fun verify(password: String, hash: String): Boolean =
        Argon2Function.getInstanceFromHash(hash).check(password, hash)
}
