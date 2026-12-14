package es.ulpgc.pamn.carteleracine.backend.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Ejecuta [block] en una transacción en un hilo de E/S, sin bloquear el que atiende la petición (RNF-02). */
suspend fun <T> Database.dbQuery(block: JdbcTransaction.() -> T): T =
    withContext(Dispatchers.IO) { transaction(this@dbQuery) { block() } }
