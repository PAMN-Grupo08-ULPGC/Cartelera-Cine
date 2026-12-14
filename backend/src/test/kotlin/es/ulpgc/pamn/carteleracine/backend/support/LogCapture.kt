package es.ulpgc.pamn.carteleracine.backend.support

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory

/** Lo que se escribe en el logger [name] mientras se ejecuta [block] (mensajes y excepciones). */
fun captureLogs(name: String, block: () -> Unit): List<ILoggingEvent> {
    val logger = LoggerFactory.getLogger(name) as Logger
    val appender = ListAppender<ILoggingEvent>().apply { start() }
    logger.addAppender(appender)
    try { block() } finally { logger.detachAppender(appender) }
    return appender.list
}

/**
 * Transacciones que fallaron y Exposed reintentó mientras se ejecutaba [block]. Exposed solo lo registra en DEBUG,
 * así que sin esto un reintento que acaba bien no se nota en el test.
 */
fun failedTransactionAttempts(block: () -> Unit): List<String> {
    val logger = LoggerFactory.getLogger("Exposed") as Logger
    val previousLevel = logger.level
    logger.level = Level.DEBUG
    try {
        return captureLogs("Exposed", block).map { it.formattedMessage }.filter { it.startsWith("Transaction attempt") }
    } finally {
        logger.level = previousLevel
    }
}
