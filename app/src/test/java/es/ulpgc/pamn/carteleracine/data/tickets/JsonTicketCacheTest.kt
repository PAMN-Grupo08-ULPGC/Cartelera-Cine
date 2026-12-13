package es.ulpgc.pamn.carteleracine.data.tickets

import es.ulpgc.pamn.carteleracine.support.ticket
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class JsonTicketCacheTest {
    private val file = File.createTempFile("tickets", ".json").apply { deleteOnExit() }
    private val cache = JsonTicketCache(file)

    @Test fun `guarda y recupera las entradas`() = runTest {
        cache.save(CachedTickets(upcoming = listOf(ticket("t1"))))
        assertEquals(listOf("t1"), cache.load()?.upcoming?.map { it.id })
    }

    @Test fun `un fichero ilegible devuelve null`() = runTest {
        file.writeText("no es json")
        assertNull(cache.load())
    }

    @Test fun `un fichero sin avisos sigue cargando`() = runTest {
        file.writeText("""{"upcoming":[],"seen":[]}""")
        assertEquals(emptyMap<String, Boolean>(), cache.load()?.reminders)
    }

    @Test fun `guarda los avisos desactivados`() = runTest {
        cache.save(CachedTickets(reminders = mapOf("t1" to false)))
        assertEquals(mapOf("t1" to false), cache.load()?.reminders)
    }
}
