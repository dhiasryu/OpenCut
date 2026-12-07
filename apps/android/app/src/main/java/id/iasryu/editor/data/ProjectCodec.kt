package id.iasryu.editor.data

import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.domain.VideoItem
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.TEXT_WHITE
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.Transition
import org.json.JSONArray
import org.json.JSONObject

data class SavedProject(val id: String, val name: String, val updatedAt: Long, val project: Project)

/** Format berkas proyek. Kolom yang tidak ada diisi nilai bawaan agar berkas lama tetap terbaca. */
object ProjectCodec {
    private const val VERSION = 10

    fun encode(saved: SavedProject): String {
        val p = saved.project
        val clips = JSONArray()
        p.clips.forEach { c ->
            clips.put(
                JSONObject()
                    .put("uri", c.uri).put("sourceMs", c.sourceMs)
                    .put("startMs", c.startMs).put("endMs", c.endMs)
                    .put("volume", c.volume.toDouble()).put("crop", c.crop)
                    .put("intro", c.intro.name).put("outro", c.outro.name)
                    .put("isImage", c.isImage).put("mime", c.mime).put("locked", c.locked).put("hidden", c.hidden)
            )
        }
        val json = JSONObject()
            .put("version", VERSION).put("id", saved.id).put("name", saved.name)
            .put("updatedAt", saved.updatedAt).put("ratio", p.ratio.name).put("clips", clips)
        val texts = JSONArray()
        p.texts.forEach { t ->
            texts.put(
                JSONObject()
                    .put("id", t.id).put("content", t.content)
                    .put("startMs", t.startMs).put("endMs", t.endMs)
                    .put("color", t.color).put("size", t.size.toDouble())
                    .put("x", t.x.toDouble()).put("y", t.y.toDouble()).put("lane", t.lane).put("locked", t.locked).put("hidden", t.hidden).put("rotation", t.rotation.toDouble())
            )
        }
        json.put("texts", texts)
        val audios = JSONArray()
        p.audios.forEach { a ->
            audios.put(
                JSONObject()
                    .put("id", a.id).put("uri", a.uri).put("sourceMs", a.sourceMs)
                    .put("startMs", a.startMs).put("endMs", a.endMs).put("offsetMs", a.offsetMs)
                    .put("volume", a.volume.toDouble()).put("fadeIn", a.fadeIn).put("fadeOut", a.fadeOut).put("lane", a.lane).put("locked", a.locked).put("hidden", a.hidden)
            )
        }
        json.put("audios", audios)
        val images = JSONArray()
        p.images.forEach { g ->
            images.put(
                JSONObject()
                    .put("id", g.id).put("uri", g.uri)
                    .put("startMs", g.startMs).put("endMs", g.endMs)
                    .put("x", g.x.toDouble()).put("y", g.y.toDouble())
                    .put("scale", g.scale.toDouble()).put("alpha", g.alpha.toDouble())
                    .put("rotation", g.rotation.toDouble()).put("shape", g.shape.name)
                    .put("lane", g.lane).put("locked", g.locked).put("hidden", g.hidden)
            )
        }
        json.put("images", images)
        val videos = JSONArray()
        p.videos.forEach { v ->
            videos.put(
                JSONObject()
                    .put("id", v.id).put("uri", v.uri).put("sourceMs", v.sourceMs)
                    .put("startMs", v.startMs).put("endMs", v.endMs).put("offsetMs", v.offsetMs)
                    .put("x", v.x.toDouble()).put("y", v.y.toDouble())
                    .put("scale", v.scale.toDouble()).put("alpha", v.alpha.toDouble())
                    .put("rotation", v.rotation.toDouble())
                    .put("lane", v.lane).put("locked", v.locked).put("hidden", v.hidden)
            )
        }
        json.put("videos", videos)
        json.put("hidden", JSONArray(p.hidden.map { it.name }))
        json.put(
            "background",
            JSONObject()
                .put("color", p.background.color)
                .put("alpha", p.background.alpha.toDouble())
                .put("uri", p.background.uri),
        )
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
                intro = transition(c.optString("intro")),
                outro = transition(c.optString("outro")),
                isImage = c.optBoolean("isImage"),
                mime = c.optString("mime"),
                locked = c.optBoolean("locked"),
                hidden = c.optBoolean("hidden"),
            )
        }
        val ratio = AspectRatio.entries.firstOrNull { it.name == json.optString("ratio") } ?: AspectRatio.PORTRAIT
        return SavedProject(
            json.getString("id"),
            json.optString("name", "Proyek"),
            json.optLong("updatedAt"),
            Project(
                clips = clips, ratio = ratio, texts = texts(json, array, clips),
                audios = audios(json), images = images(json), videos = videos(json), hidden = hidden(json),
                background = background(json),
            ),
        )
    }

    /** Berkas versi 1 menyimpan teks di dalam klip; diubah menjadi teks bebas selama klip itu. */
    private fun texts(json: JSONObject, rawClips: JSONArray, clips: List<Clip>): List<TextItem> {
        val array = json.optJSONArray("texts")
        if (array == null) {
            var offset = 0L
            var id = 0L
            return clips.mapIndexedNotNull { i, clip ->
                val start = offset
                offset += clip.lengthMs
                val content = rawClips.getJSONObject(i).optString("text")
                if (content.isBlank()) null else TextItem(++id, content, start, offset)
            }
        }
        return (0 until array.length()).map { i ->
            val t = array.getJSONObject(i)
            TextItem(
                id = t.getLong("id"),
                content = t.optString("content"),
                startMs = t.getLong("startMs"),
                endMs = t.getLong("endMs"),
                color = t.optInt("color", TEXT_WHITE),
                size = t.optDouble("size", 1.0).toFloat(),
                x = t.optDouble("x", 0.5).toFloat(),
                y = t.optDouble("y", 0.5).toFloat(),
                lane = t.optInt("lane"),
                locked = t.optBoolean("locked"),
                hidden = t.optBoolean("hidden"),
                rotation = t.optDouble("rotation", 0.0).toFloat(),
            )
        }
    }

    /** Berkas versi 1 dan 2 hanya punya satu musik, mulai dari awal video. */
    private fun audios(json: JSONObject): List<AudioItem> {
        val array = json.optJSONArray("audios")
        if (array == null) {
            val m = json.optJSONObject("music") ?: return emptyList()
            val source = m.getLong("sourceMs")
            val offset = m.optLong("startMs")
            return listOf(
                AudioItem(
                    id = 1, uri = m.getString("uri"), sourceMs = source,
                    startMs = 0L, endMs = source - offset, offsetMs = offset,
                    volume = m.optDouble("volume", 0.8).toFloat(),
                    fadeIn = m.optBoolean("fadeIn"), fadeOut = m.optBoolean("fadeOut"),
                )
            )
        }
        return (0 until array.length()).map { i ->
            val a = array.getJSONObject(i)
            AudioItem(
                id = a.getLong("id"), uri = a.getString("uri"), sourceMs = a.getLong("sourceMs"),
                startMs = a.getLong("startMs"), endMs = a.getLong("endMs"), offsetMs = a.optLong("offsetMs"),
                volume = a.optDouble("volume", 0.8).toFloat(),
                fadeIn = a.optBoolean("fadeIn"), fadeOut = a.optBoolean("fadeOut"),
                lane = a.optInt("lane"), locked = a.optBoolean("locked"), hidden = a.optBoolean("hidden"),
            )
        }
    }

    /** Berkas sebelum versi 5 belum punya lapisan foto. */
    private fun images(json: JSONObject): List<ImageItem> {
        val array = json.optJSONArray("images") ?: return emptyList()
        return (0 until array.length()).map { i ->
            val g = array.getJSONObject(i)
            ImageItem(
                id = g.getLong("id"), uri = g.getString("uri"),
                startMs = g.getLong("startMs"), endMs = g.getLong("endMs"),
                x = g.optDouble("x", 0.5).toFloat(), y = g.optDouble("y", 0.5).toFloat(),
                scale = g.optDouble("scale", 0.5).toFloat(), alpha = g.optDouble("alpha", 1.0).toFloat(),
                rotation = g.optDouble("rotation", 0.0).toFloat(),
                shape = PhotoShape.entries.firstOrNull { it.name == g.optString("shape") } ?: PhotoShape.RECT,
                lane = g.optInt("lane"), locked = g.optBoolean("locked"), hidden = g.optBoolean("hidden"),
            )
        }
    }

    /** Berkas sebelum versi 8 belum punya lapisan video. */
    private fun videos(json: JSONObject): List<VideoItem> {
        val array = json.optJSONArray("videos") ?: return emptyList()
        return (0 until array.length()).map { i ->
            val v = array.getJSONObject(i)
            VideoItem(
                id = v.getLong("id"), uri = v.getString("uri"), sourceMs = v.optLong("sourceMs", 0L),
                startMs = v.getLong("startMs"), endMs = v.getLong("endMs"), offsetMs = v.optLong("offsetMs"),
                x = v.optDouble("x", 0.5).toFloat(), y = v.optDouble("y", 0.5).toFloat(),
                scale = v.optDouble("scale", 0.5).toFloat(), alpha = v.optDouble("alpha", 1.0).toFloat(),
                rotation = v.optDouble("rotation", 0.0).toFloat(),
                lane = v.optInt("lane"), locked = v.optBoolean("locked"), hidden = v.optBoolean("hidden"),
            )
        }
    }

    /** Berkas sebelum versi 10 belum punya latar kanvas; dianggap hitam penuh. */
    private fun background(json: JSONObject): Background {
        val bg = json.optJSONObject("background") ?: return Background()
        return Background(
            color = bg.optInt("color", 0xFF000000.toInt()),
            alpha = bg.optDouble("alpha", 1.0).toFloat(),
            uri = bg.optString("uri"),
        )
    }

    private fun hidden(json: JSONObject): Set<Track> {
        val array = json.optJSONArray("hidden") ?: return emptySet()
        val names = (0 until array.length()).map { array.optString(it) }
        return Track.entries.filter { it.name in names }.toSet()
    }

    private fun transition(name: String) = Transition.entries.firstOrNull { it.name == name } ?: Transition.NONE
}
