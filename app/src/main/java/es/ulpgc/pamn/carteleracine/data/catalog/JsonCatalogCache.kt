package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Caché en un fichero JSON del almacenamiento interno de la app (plan §2). */
class JsonCatalogCache(private val file: File) : CatalogCache {
    override suspend fun load(): CachedCatalog? = withContext(Dispatchers.IO) {
        runCatching { ApiJson.decodeFromString<CachedCatalog>(file.readText()) }.getOrNull()
    }

    override suspend fun save(catalog: CachedCatalog) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.writeText(ApiJson.encodeToString(catalog))
    }
}
