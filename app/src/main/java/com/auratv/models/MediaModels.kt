package com.auratv.models

data class VodItem(
    val id: String,
    val title: String,
    val type: String,
    val url: String,
    val posterUrl: String
)

data class LiveChannel(
    val id: String,
    val name: String,
    val url: String,
    val category: String
)