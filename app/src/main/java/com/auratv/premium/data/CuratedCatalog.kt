package com.auratv.premium.data

/**
 * Eliminadas todas las URLs inventadas (telefe-live, tn-live, edge-hls.telefe, etc.).
 * Los canales reales de Argentina se cargan desde app/src/main/assets/sources.json
 * y desde IptvApi / CatalogRepository.syncLiveChannels().
 */
object CuratedCatalog {
    val defaultChannels: List<com.auratv.premium.data.model.ChannelEntity> = emptyList()
}
