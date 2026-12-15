package uz.gapir.data

import android.content.Context
import org.json.JSONObject
import uz.gapir.core.Catalog
import uz.gapir.core.ModelInfo
import uz.gapir.core.RemoteFile

/** The downloadable models listed in assets/models.json. */
object CatalogAssets {
    fun load(context: Context): Catalog {
        val json = JSONObject(context.assets.open("models.json").bufferedReader().use { it.readText() })
        fun file(o: JSONObject) =
            RemoteFile(o.getString("gz"), o.getString("sha256"), o.getLong("download"), o.getLong("size"))
        val support = json.getJSONObject("support")
        val models = json.getJSONArray("models")
        return Catalog(
            baseUrl = json.getString("baseUrl"),
            models = List(models.length()) { i ->
                val model = models.getJSONObject(i)
                val languages = model.getJSONArray("languages")
                ModelInfo(model.getString("id"), List(languages.length()) { languages.getString(it) }, file(model))
            },
            vad = file(support.getJSONObject("vad")),
            paragraphs = file(support.getJSONObject("paragraphs")),
            languageId = file(support.getJSONObject("languageId")),
        )
    }
}
