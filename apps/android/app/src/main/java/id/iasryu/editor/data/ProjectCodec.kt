package id.iasryu.editor.data

import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.Music
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Transition
import org.json.JSONArray
import org.json.JSONObject

data class SavedProject(val id: String, val name: String, val updatedAt: Long, val project: Project)

/** Format berkas proyek. Kolom yang tidak ada diisi nilai bawaan agar berkas lama tetap terbaca. */
object ProjectCodec {
    private const val VERSION = 1

    fun encode(saved: SavedProject): String {
        val p = saved.project
        val clips = JSONArray()
        p.clips.forEach { c ->
            clips.put(
                JSONObject()
                    .put("uri", c.uri).put("sourceMs", c.sourceMs)
                    .put("startMs", c.startMs).put("endMs", c.endMs)
                    .put("volume", c.volume.toDouble()).put("crop", c.crop).put("text", c.text)
                    .put("intro", c.intro.name).put("outro", c.outro.name)
                    .put("isImage", c.isImage).put("mime", c.mime)
            )
        }
        val json = JSONObject()
            .put("version", VERSION).put("id", saved.id).put("name", saved.name)
            .put("updatedAt", saved.updatedAt).put("ratio", p.ratio.name).put("clips", clips)
        p.music?.let { m ->
            json.put(
                "music",
                JSONObject()
                    .put("uri", m.uri).put("sourceMs", m.sourceMs).put("startMs", m.startMs)
                    .put("volume", m.volume.toDouble()).put("fadeIn", m.fadeIn).put("fadeOut", m.fadeOut)
            )
        }
        return json.toString()
    }

    fun decode(text: String): SavedProject {
        val json = JSONObject(text)
        val array = json.getJSONArray("clips")
        val clips = (0 until array.length()).map { i ->
            val c = array.getJSONObject(i)
            Clip(
                uri = c.getString("uri"),
                sourceMs = c.getLong("sourceMs"),
                startMs = c.getLong("startMs"),
                endMs = c.getLong("endMs"),
                volume = c.optDouble("volume", 1.0).toFloat(),
                crop = c.optBoolean("crop"),
                text = c.optString("text"),
                intro = transition(c.optString("intro")),
                outro = transition(c.optString("outro")),
                isImage = c.optBoolean("isImage"),
                mime = c.optString("mime"),
            )
        }
        val music = json.optJSONObject("music")?.let { m ->
            Music(
                uri = m.getString("uri"),
                sourceMs = m.getLong("sourceMs"),
                startMs = m.optLong("startMs"),
                volume = m.optDouble("volume", 0.8).toFloat(),
                fadeIn = m.optBoolean("fadeIn"),
                fadeOut = m.optBoolean("fadeOut"),
            )
        }
        val ratio = AspectRatio.entries.firstOrNull { it.name == json.optString("ratio") } ?: AspectRatio.PORTRAIT
        return SavedProject(
            json.getString("id"),
            json.optString("name", "Proyek"),
            json.optLong("updatedAt"),
            Project(clips = clips, ratio = ratio, music = music),
        )
    }

    private fun transition(name: String) = Transition.entries.firstOrNull { it.name == name } ?: Transition.NONE
}
