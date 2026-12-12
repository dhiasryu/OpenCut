package id.iasryu.editor.data

import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Curve
import id.iasryu.editor.domain.Keyframe
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.domain.VideoItem
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.TEXT_OUTLINE_DEFAULT
import id.iasryu.editor.domain.TEXT_SHADOW_DEFAULT
import id.iasryu.editor.domain.TEXT_WHITE
import id.iasryu.editor.domain.TextFont
import id.iasryu.editor.domain.Tracks
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.Track
import org.json.JSONArray
import org.json.JSONObject

data class SavedProject(val id: String, val name: String, val updatedAt: Long, val project: Project)

/** Format berkas proyek. Kolom yang tidak ada diisi nilai bawaan agar berkas lama tetap terbaca. */
object ProjectCodec {
    private const val VERSION = 18

    fun encode(saved: SavedProject): String {
        val p = saved.project
        val json = JSONObject()
            .put("version", VERSION).put("id", saved.id).put("name", saved.name)
            .put("updatedAt", saved.updatedAt).put("ratio", p.ratio.name)
            // kunci lama dipertahankan agar berkas ini tetap terbaca versi sebelumnya
            .put("clips", JSONArray())
            .put("lengthMs", p.lengthMs)
            .put("resolution", p.resolution)
            .put("fps", p.fps)
        val texts = JSONArray()
        p.texts.forEach { t ->
            texts.put(
                JSONObject()
                    .put("id", t.id).put("content", t.content)
                    .put("startMs", t.startMs).put("endMs", t.endMs)
                    .put("color", t.color).put("size", t.size.toDouble())
                    .put("x", t.x.toDouble()).put("y", t.y.toDouble()).put("lane", t.lane).put("locked", t.locked).put("hidden", t.hidden).put("rotation", t.rotation.toDouble())
                    .put("font", t.font.name).put("fontPath", t.fontPath ?: "")
                    .put("bold", t.bold).put("italic", t.italic).put("underline", t.underline)
                    .put("outline", t.outline.toDouble()).put("outlineColor", t.outlineColor)
                    .put("shadow", t.shadow.toDouble()).put("shadowColor", t.shadowColor).put("tracks", tracksToJson(t.tracks))
            )
        }
        json.put("texts", texts)
        val audios = JSONArray()
        p.audios.forEach { a ->
            audios.put(
                JSONObject()
                    .put("id", a.id).put("uri", a.uri).put("sourceMs", a.sourceMs)
                    .put("startMs", a.startMs).put("endMs", a.endMs).put("offsetMs", a.offsetMs)
                    .put("volume", a.volume.toDouble()).put("volumeKeys", keysToJson(a.volumeKeys)).put("fadeIn", a.fadeIn).put("fadeOut", a.fadeOut).put("lane", a.lane).put("locked", a.locked).put("hidden", a.hidden)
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
                    .put("stretch", g.stretch.toDouble()).put("skewX", g.skewX.toDouble()).put("skewY", g.skewY.toDouble())
                    .put("lane", g.lane).put("locked", g.locked).put("hidden", g.hidden).put("tracks", tracksToJson(g.tracks)).put("fx", fxToJson(g.fx))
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
                    .put("stretch", v.stretch.toDouble()).put("skewX", v.skewX.toDouble()).put("skewY", v.skewY.toDouble())
                    .put("lane", v.lane).put("locked", v.locked).put("hidden", v.hidden).put("tracks", tracksToJson(v.tracks)).put("fx", fxToJson(v.fx))
            )
        }
        json.put("videos", videos)
        json.put("hidden", JSONArray(p.hidden.map { it.name }))
        json.put(
            "background",
            JSONObject()
                .put("color", p.background.color)
                .put("uri", p.background.uri),
        )
        return json.toString()
    }

    fun decode(text: String): SavedProject {
        val json = JSONObject(text)
        val rawClips = json.optJSONArray("clips") ?: JSONArray()
        val ratio = AspectRatio.entries.firstOrNull { it.name == json.optString("ratio") } ?: AspectRatio.PORTRAIT
        val base = Project(
            ratio = ratio,
            texts = texts(json, rawClips),
            audios = audios(json),
            images = images(json),
            videos = videos(json),
            hidden = hidden(json),
            background = background(json),
            lengthMs = json.optLong("lengthMs", 0L),
            resolution = json.optInt("resolution", 1080),
            fps = json.optInt("fps", 30),
        )
        // berkas lama menyimpan video utama sebagai klip; diubah menjadi objek video/foto
        val migrated = migrateClips(base, rawClips)
        return SavedProject(
            json.getString("id"),
            json.optString("name", "Proyek"),
            json.optLong("updatedAt"),
            migrated,
        )
    }

    /**
     * Berkas sebelum versi 11 punya daftar klip sebagai video utama. Tiap klip menjadi objek
     * foto atau video sepanjang durasinya, sehingga isi proyek lama tidak hilang.
     */
    private fun migrateClips(project: Project, rawClips: JSONArray): Project {
        if (rawClips.length() == 0) return project
        var images = project.images
        var videos = project.videos
        var nextImage = (images.maxOfOrNull { it.id } ?: 0L) + 1
        var nextVideo = (videos.maxOfOrNull { it.id } ?: 0L) + 1
        var offset = 0L
        for (i in 0 until rawClips.length()) {
            val clip = rawClips.getJSONObject(i)
            val start = clip.optLong("startMs")
            val end = clip.optLong("endMs")
            val length = (end - start).coerceAtLeast(0L)
            if (length <= 0L) continue
            val uri = clip.optString("uri")
            val hidden = clip.optBoolean("hidden")
            if (clip.optBoolean("isImage")) {
                images = images + ImageItem(
                    id = nextImage++,
                    uri = uri,
                    startMs = offset,
                    endMs = offset + length,
                    scale = 1f,
                    hidden = hidden,
                )
            } else {
                videos = videos + VideoItem(
                    id = nextVideo++,
                    uri = uri,
                    sourceMs = clip.optLong("sourceMs"),
                    startMs = offset,
                    endMs = offset + length,
                    offsetMs = start,
                    scale = 1f,
                    hidden = hidden,
                )
            }
            offset += length
        }
        return project.copy(images = images, videos = videos)
    }

    /** Berkas versi 1 menyimpan teks di dalam klip; diubah menjadi teks bebas selama klip itu. */
    private fun texts(json: JSONObject, rawClips: JSONArray): List<TextItem> {
        val array = json.optJSONArray("texts")
        if (array == null) {
            var offset = 0L
            var id = 0L
            return (0 until rawClips.length()).mapNotNull { i ->
                val start = offset
                val clip = rawClips.getJSONObject(i)
                offset += (clip.optLong("endMs") - clip.optLong("startMs")).coerceAtLeast(0L)
                val content = clip.optString("text")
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
                font = TextFont.entries.firstOrNull { it.name == t.optString("font") } ?: TextFont.SANS,
                fontPath = t.optString("fontPath").takeIf { it.isNotBlank() },
                bold = t.optBoolean("bold"),
                italic = t.optBoolean("italic"),
                underline = t.optBoolean("underline"),
                outline = t.optDouble("outline", 0.0).toFloat(),
                outlineColor = t.optInt("outlineColor", TEXT_OUTLINE_DEFAULT),
                shadow = t.optDouble("shadow", 0.0).toFloat(),
                shadowColor = t.optInt("shadowColor", TEXT_SHADOW_DEFAULT),
                tracks = tracksFromJson(t.optJSONObject("tracks")),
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
                volumeKeys = keysFromJson(a.optJSONArray("volumeKeys")),
                fadeIn = a.optBoolean("fadeIn"), fadeOut = a.optBoolean("fadeOut"),
                lane = a.optInt("lane"), locked = a.optBoolean("locked"), hidden = a.optBoolean("hidden"),
            )
        }
    }

    private fun keysToJson(keys: List<Keyframe>): JSONArray {
        val array = JSONArray()
        keys.forEach {
            array.put(
                JSONObject().put("t", it.timeMs).put("v", it.value.toDouble())
                    .put("x1", it.curve.x1.toDouble()).put("y1", it.curve.y1.toDouble())
                    .put("x2", it.curve.x2.toDouble()).put("y2", it.curve.y2.toDouble()),
            )
        }
        return array
    }

    private fun fxToJson(fx: Map<String, Float>): JSONObject {
        val obj = JSONObject()
        fx.forEach { (k, v) -> obj.put(k, v.toDouble()) }
        return obj
    }

    /** Berkas sebelum versi 18 belum punya efek; objek berarti tanpa efek. */
    private fun fxFromJson(obj: JSONObject?): Map<String, Float> {
        if (obj == null) return emptyMap()
        return obj.keys().asSequence().associateWith { obj.optDouble(it).toFloat() }
    }

    private fun tracksToJson(tracks: Tracks): JSONObject {
        val obj = JSONObject()
        tracks.forEach { (prop, keys) -> if (keys.isNotEmpty()) obj.put(prop, keysToJson(keys)) }
        return obj
    }

    /** Berkas sebelum versi 17 belum punya jalur keyframe objek; objek berarti tanpa animasi. */
    private fun tracksFromJson(obj: JSONObject?): Tracks {
        if (obj == null) return emptyMap()
        return obj.keys().asSequence().associateWith { keysFromJson(obj.optJSONArray(it)) }
            .filterValues { it.isNotEmpty() }
    }

    /** Berkas sebelum versi 16 belum punya keyframe; array tidak ada berarti tanpa keyframe. */
    private fun keysFromJson(array: JSONArray?): List<Keyframe> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { i ->
            val k = array.getJSONObject(i)
            Keyframe(
                k.optLong("t"), k.optDouble("v", 1.0).toFloat(),
                Curve(
                    k.optDouble("x1", 0.0).toFloat(), k.optDouble("y1", 0.0).toFloat(),
                    k.optDouble("x2", 1.0).toFloat(), k.optDouble("y2", 1.0).toFloat(),
                ).normalized(),
            )
        }.sortedBy { it.timeMs }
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
                stretch = g.optDouble("stretch", 1.0).toFloat(),
                skewX = g.optDouble("skewX", 0.0).toFloat(), skewY = g.optDouble("skewY", 0.0).toFloat(),
                lane = g.optInt("lane"), locked = g.optBoolean("locked"), hidden = g.optBoolean("hidden"),
                tracks = tracksFromJson(g.optJSONObject("tracks")),
                fx = fxFromJson(g.optJSONObject("fx")),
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
                stretch = v.optDouble("stretch", 1.0).toFloat(),
                skewX = v.optDouble("skewX", 0.0).toFloat(), skewY = v.optDouble("skewY", 0.0).toFloat(),
                lane = v.optInt("lane"), locked = v.optBoolean("locked"), hidden = v.optBoolean("hidden"),
                tracks = tracksFromJson(v.optJSONObject("tracks")),
                fx = fxFromJson(v.optJSONObject("fx")),
            )
        }
    }

    /** Berkas sebelum versi 10 belum punya latar kanvas; dianggap hitam penuh. */
    private fun background(json: JSONObject): Background {
        val bg = json.optJSONObject("background") ?: return Background()
        return Background(
            color = bg.optInt("color", 0xFF000000.toInt()),
            uri = bg.optString("uri"),
        )
    }

    private fun hidden(json: JSONObject): Set<Track> {
        val array = json.optJSONArray("hidden") ?: return emptySet()
        val names = (0 until array.length()).map { array.optString(it) }
        return Track.entries.filter { it.name in names }.toSet()
    }
}
