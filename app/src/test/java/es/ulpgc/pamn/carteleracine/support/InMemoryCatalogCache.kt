package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.catalog.CachedCatalog
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogCache

class InMemoryCatalogCache(initial: CachedCatalog? = null) : CatalogCache {
    var saved: CachedCatalog? = initial
    override suspend fun load() = saved
    override suspend fun save(catalog: CachedCatalog) { saved = catalog }
}
