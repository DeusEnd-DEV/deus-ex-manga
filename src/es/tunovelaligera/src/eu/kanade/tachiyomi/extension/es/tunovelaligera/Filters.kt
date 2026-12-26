package eu.kanade.tachiyomi.extension.es.tunovelaligera

import eu.kanade.tachiyomi.source.model.Filter

class SortFilter : Filter.Select<String>("Ordenar por", sortOrders.map { it.first }.toTypedArray()) {
    val selected get() = sortOrders[state].second
}

class GenreFilter : Filter.Select<String>("Género", genres.map { it.first }.toTypedArray()) {
    val selected get() = genres[state].second
}

enum class SortOrder(val orderBy: String, val direction: String, val metaKey: String? = null) {
    VIEWS("meta_value_num", "DESC", "_wp_manga_views"),
    TRENDING("meta_value_num", "DESC", "_wp_manga_week_views_value"),
    RATING("meta_value_num", "DESC", "_manga_avarage_reviews"),
    UPDATED("meta_value_num", "DESC", "_latest_update"),
    NEW("date", "DESC"),
    TITLE("post_title", "ASC"),
}

private val sortOrders = listOf(
    "Predeterminado" to null,
    "Más vistas" to SortOrder.VIEWS,
    "Tendencia" to SortOrder.TRENDING,
    "Valoración" to SortOrder.RATING,
    "Última actualización" to SortOrder.UPDATED,
    "Más nuevas" to SortOrder.NEW,
    "A-Z" to SortOrder.TITLE,
)

private val genres = listOf(
    "Todos" to null,
    "Acción" to "accion",
    "Adulto" to "adulto",
    "Artes marciales" to "artes-marciales",
    "Aventura" to "aventura",
    "Ciencia ficción" to "ciencia-ficcion",
    "Comedia" to "comedia",
    "Deportes" to "deportes",
    "Drama" to "drama",
    "Eastern Fantasy" to "eastern-fantasy",
    "Ecchi" to "ecchi",
    "Fan Fiction" to "fan-fiction",
    "Fantasía" to "fantasia",
    "Fantasía oriental" to "fantasia-oriental",
    "Ficción romántica" to "ficcion-romantica",
    "Gender Bender" to "gender-bender",
    "Harem" to "harem",
    "Histórico" to "historico",
    "Horror" to "horror",
    "Josei" to "josei",
    "Maduro" to "maduro",
    "Mecha" to "mecha",
    "Misterio" to "misterio",
    "Novela china" to "novela-china",
    "Novela fanfiction" to "novela-fanfiction",
    "Novela japonesa" to "novela-japonesa",
    "Novela coreana" to "novela-koreana",
    "Novela ligera" to "novela-ligera",
    "Novela original" to "novela-original",
    "Novela web" to "web-novel",
    "Psicológico" to "psicologico",
    "Realismo mágico" to "realismo-magico",
    "Recuento de vida" to "recuento-de-vida",
    "Romance" to "romance",
    "Romance contemporáneo" to "romance-contemporaneo",
    "Romance moderno" to "romance-moderno",
    "Seinen" to "seinen",
    "Shoujo" to "shoujo",
    "Shounen" to "shounen",
    "Sobrenatural" to "sobrenatural",
    "Tragedia" to "tragedia",
    "Vampiros" to "vampiros",
    "Vida escolar" to "vida-escolar",
    "Western Fantasy" to "western-fantasy",
    "Wuxia" to "wuxia",
    "Xianxia" to "xianxia",
    "Xuanhuan" to "xuanhuan",
    "Yaoi" to "yaoi",
)
