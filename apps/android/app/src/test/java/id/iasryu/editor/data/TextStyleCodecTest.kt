package id.iasryu.editor.data

import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.TEXT_OUTLINE_DEFAULT
import id.iasryu.editor.domain.TEXT_SHADOW_DEFAULT
import id.iasryu.editor.domain.TextFont
import id.iasryu.editor.domain.TextItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pengaturan huruf, gaya, garis tepi, dan bayangan teks harus ikut tersimpan. */
class TextStyleCodecTest {
    @Test fun gayaTeksTersimpanDanTerbaca() {
        val saved = SavedProject(
            "gaya", "Gaya teks", 77L,
            Project(
                texts = listOf(
                    TextItem(
                        1, "Halo", 0, 2000,
                        font = TextFont.SERIF, bold = true, italic = true, underline = true,
                        outline = 0.05f, outlineColor = -65536,
                        shadow = 0.12f, shadowColor = -16777216,
                    ),
                    TextItem(2, "Dunia", 0, 2000, font = TextFont.MONO),
                ),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    @Test fun hurufDariPenyimpananTersimpanDanTerbaca() {
        val saved = SavedProject(
            "huruf", "Huruf ponsel", 88L,
            Project(
                texts = listOf(
                    TextItem(
                        1, "Halo", 0, 2000,
                        font = TextFont.SERIF, fontPath = "/system/fonts/NotoSerif-Regular.ttf",
                    ),
                    TextItem(2, "Dunia", 0, 2000, font = TextFont.CURSIVE),
                ),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    // Berkas sebelum versi 14 belum punya kunci huruf dari penyimpanan; dianggap tanpa berkas.
    @Test fun teksTanpaKunciHurufPonselMemakaiBawaan() {
        val old = """{"version":13,"id":"y","name":"P","updatedAt":5,"ratio":"SQUARE","clips":[],
            "texts":[{"id":1,"content":"halo","startMs":0,"endMs":1000,"font":"MONO"}]}"""
        val item = ProjectCodec.decode(old).project.texts.single()
        assertEquals(TextFont.MONO, item.font)
        assertEquals(null, item.fontPath)
    }

    // Berkas sebelum versi 13 belum punya kunci gaya; harus memakai nilai bawaan.
    @Test fun teksTanpaKunciGayaMemakaiBawaan() {
        val old = """{"version":12,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE","clips":[],
            "texts":[{"id":1,"content":"halo","startMs":0,"endMs":1000}]}"""
        val item = ProjectCodec.decode(old).project.texts.single()
        assertEquals(TextFont.SANS, item.font)
        assertEquals(false, item.bold)
        assertEquals(false, item.italic)
        assertEquals(false, item.underline)
        assertEquals(0.0, item.outline.toDouble(), 0.0)
        assertEquals(TEXT_OUTLINE_DEFAULT, item.outlineColor)
        assertEquals(0.0, item.shadow.toDouble(), 0.0)
        assertEquals(TEXT_SHADOW_DEFAULT, item.shadowColor)
    }
}
