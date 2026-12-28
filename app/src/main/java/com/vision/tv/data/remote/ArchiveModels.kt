package com.vision.tv.data.remote

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import java.net.URLEncoder

data class ArchiveSearchResponse(
    @SerializedName("response")
    val response: ArchiveSearchDocs? = null
)

data class ArchiveSearchDocs(
    @SerializedName("numFound")
    val numFound: Int = 0,
    @SerializedName("docs")
    val docs: List<ArchiveItem> = emptyList()
)

/**
 * Internet Archive devuelve `title`, `year`, `description` y `creator` como
 * String, Number o JsonArray según el ítem. Usar JsonElement evita excepciones
 * de Gson (`Expected a STRING but was BEGIN_ARRAY`).
 */
data class ArchiveItem(
    @SerializedName("identifier")
    val identifier: String = "",
    @SerializedName("title")
    val title: JsonElement? = null,
    @SerializedName("year")
    val year: JsonElement? = null,
    @SerializedName("description")
    val description: JsonElement? = null,
    @SerializedName("creator")
    val creator: JsonElement? = null
) {
    val displayTitle: String
        get() = title.asReadableText().ifBlank { identifier }

    val displayYear: String?
        get() = year.asReadableText().takeIf { it.isNotBlank() }

    val displayDescription: String
        get() = description.asReadableText()
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    val displayCreator: String?
        get() = creator.asReadableText().takeIf { it.isNotBlank() }

    val posterUrl: String
        get() = "https://archive.org/services/img/$identifier"
}

data class ArchiveMetadataResponse(
    @SerializedName("files")
    val files: List<ArchiveFile> = emptyList()
) {
    /**
     * Devuelve la URL del primer archivo MP4 reproducible con Media3:
     * prioriza format == "MPEG4", luego h.264/MP4 estándar y evita miniaturas `_512kb.mp4`
     * si existe una versión de mayor calidad.
     */
    fun resolveMp4Url(identifier: String): String? {
        if (identifier.isBlank() || files.isEmpty()) return null
        val candidate = findBestMp4File() ?: return null
        return buildDownloadUrl(identifier, candidate.name)
    }

    fun findBestMp4File(): ArchiveFile? {
        val valid = files.filter { file ->
            file.name.isNotBlank() && (
                file.format.equals("MPEG4", ignoreCase = true) ||
                    file.name.endsWith(".mp4", ignoreCase = true)
                )
        }
        if (valid.isEmpty()) return null
        return valid.firstOrNull {
            it.format.equals("MPEG4", ignoreCase = true) &&
                !it.name.endsWith("_512kb.mp4", ignoreCase = true)
        } ?: valid.firstOrNull {
            it.name.endsWith(".mp4", ignoreCase = true) &&
                it.format.orEmpty().contains("h.264", ignoreCase = true) &&
                !it.name.endsWith("_512kb.mp4", ignoreCase = true)
        } ?: valid.firstOrNull {
            it.name.endsWith(".mp4", ignoreCase = true) &&
                !it.name.endsWith("_512kb.mp4", ignoreCase = true)
        } ?: valid.firstOrNull()
    }

    companion object {
        fun buildDownloadUrl(identifier: String, fileName: String): String {
            val encodedPath = fileName.trimStart('/').split("/")
                .joinToString("/") { segment ->
                    URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                }
            return "https://archive.org/download/$identifier/$encodedPath"
        }
    }
}

data class ArchiveFile(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("format")
    val format: String? = null,
    @SerializedName("size")
    val size: String? = null
)

private fun JsonElement?.asReadableText(): String {
    if (this == null || isJsonNull) return ""
    return when {
        isJsonPrimitive -> runCatching { asString }.getOrDefault("")
        isJsonArray -> asJsonArray.mapNotNull { el ->
            if (el != null && el.isJsonPrimitive) {
                runCatching { el.asString }.getOrNull()?.trim()
            } else null
        }.filter { it.isNotBlank() }.joinToString(", ")
        else -> ""
    }
}
