package com.auratv.premium.data

object CuratedCatalog {
    val defaultChannels = listOf(
        com.auratv.premium.data.model.ChannelEntity(
            id = "telefe",
            name = "Telefe HD",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1b/Telefe_2018.svg/512px-Telefe_2018.svg.png",
            streamUrl = "https://edge-hls.telefe.com/telefe/live/index.m3u8",
            category = "Televisión Abierta"
        ),
        com.auratv.premium.data.model.ChannelEntity(
            id = "eltrece",
            name = "El Trece TV",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/6/6f/El_Trece_2019.svg/512px-El_Trece_2019.svg.png",
            streamUrl = "https://live-hls.eltrecetv.com.ar/hls/live.m3u8",
            category = "Televisión Abierta"
        ),
        com.auratv.premium.data.model.ChannelEntity(
            id = "tn",
            name = "TN (Todo Noticias)",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/9/91/Todo_Noticias_logo_2022.svg/512px-Todo_Noticias_logo_2022.svg.png",
            streamUrl = "https://live-hls.tn.com.ar/hls/live.m3u8",
            category = "Noticias"
        ),
        com.auratv.premium.data.model.ChannelEntity(
            id = "c5n",
            name = "C5N",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/8c/C5N_logo_2020.svg/512px-C5N_logo_2020.svg.png",
            streamUrl = "https://stream.c5n.com/live/c5n_720p/index.m3u8",
            category = "Noticias"
        ),
        com.auratv.premium.data.model.ChannelEntity(
            id = "lnmas",
            name = "LN+",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/5/5e/La_Nacion%2B_logo.svg/512px-La_Nacion%2B_logo.svg.png",
            streamUrl = "https://lnmas.edge-hls.clarin.com/lnmas/live/index.m3u8",
            category = "Noticias"
        ),
        com.auratv.premium.data.model.ChannelEntity(
            id = "tycsports",
            name = "TyC Sports",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/6/67/TyC_Sports_2021.svg/512px-TyC_Sports_2021.svg.png",
            streamUrl = "https://live-hls.tycsports.com/hls/live.m3u8",
            category = "Deportes"
        )
    )
}
