package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.MIN_CLIP_MS
import id.iasryu.editor.domain.audio
import id.iasryu.editor.domain.indexAt
import id.iasryu.editor.domain.valueAt
import id.iasryu.editor.domain.withCurve
import id.iasryu.editor.domain.withKey
import id.iasryu.editor.domain.withoutKey
import kotlin.math.roundToInt

private enum class VolumeTab { START, FADE, VOLUME }

private val CardColor = Color(0xFF1A1B26)
private val HeaderColor = Color(0xFF262A3E)
private val MutedColor = Color(0xFF8A8A92)

/**
 * Menu bar Suara untuk audio, mengikuti referensi pemilik: kartu gelap dengan pita tab di atas
 * (ikon speaker di kanan = tab Volume), ikon keyframe dan kurva di kiri, lalu slider hijau
 * dan kotak angka 0-100. Mengetuk ikon speaker saat tab Volume aktif menutup panel.
 * Ikon keyframe menambah/menghapus keyframe volume di posisi pemutar; ikon kurva membuka CurvePanel.
 */
@Composable
internal fun VolumePanel(editor: EditorViewModel, position: () -> Long, onBack: () -> Unit) {
    val audio = editor.project.audio(editor.selectedAudio)
    var showCurve by remember { mutableStateOf(false) }
    if (showCurve && audio != null) {
        val now = position() - audio.startMs
        CurvePanel(
            keys = audio.volumeKeys,
            startIndex = audio.volumeKeys.indexOfLast { it.timeMs <= now },
            onCurve = { index, curve -> editor.updateAudio { it.copy(volumeKeys = it.volumeKeys.withCurve(index, curve)) } },
            onBack = { showCurve = false },
        )
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    var tab by remember { mutableStateOf(VolumeTab.VOLUME) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp)).background(CardColor),
    ) {
        // pita tab: Mulai, Fade, lalu ikon speaker (Volume) paling kanan
        Row(
            Modifier.fillMaxWidth().height(44.dp).background(HeaderColor).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (audio != null) {
                TabText("Mulai", tab == VolumeTab.START) { tab = VolumeTab.START }
                TabText("Fade", tab == VolumeTab.FADE) { tab = VolumeTab.FADE }
            }
            Icon(
                painterResource(R.drawable.ic_volume), "Suara",
                tint = if (tab == VolumeTab.VOLUME) accent else MutedColor,
                modifier = Modifier.size(26.dp).clickable {
                    if (tab == VolumeTab.VOLUME) onBack() else tab = VolumeTab.VOLUME
                },
            )
        }
        if (audio == null) {
            Text(
                "Suara klip video belum bisa diatur di sini.",
                Modifier.padding(16.dp), fontSize = 12.sp, color = MutedColor,
            )
            return@Column
        }
        when (tab) {
            VolumeTab.VOLUME -> {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val rel = position() - audio.startMs
                    val inside = rel in 0..(audio.endMs - audio.startMs)
                    val hasKey = audio.volumeKeys.indexAt(rel) >= 0
                    val current = if (audio.volumeKeys.isEmpty()) audio.volume else audio.volumeKeys.valueAt(rel, audio.volume).coerceIn(0f, 1f)
                    Icon(
                        painterResource(if (hasKey) R.drawable.ic_keyframe_filled else R.drawable.ic_keyframe), if (hasKey) "Hapus keyframe" else "Tambah keyframe",
                        tint = when {
                            hasKey -> accent
                            inside -> Color.White
                            else -> MenuDisabledColor
                        },
                        modifier = Modifier.size(24.dp).clickable(enabled = inside) {
                            editor.updateAudio {
                                it.copy(volumeKeys = if (hasKey) it.volumeKeys.withoutKey(rel) else it.volumeKeys.withKey(rel, current))
                            }
                        },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_curve), "Kurva", tint = Color.White,
                            modifier = Modifier.size(24.dp).clickable { showCurve = true },
                        )
                        Icon(painterResource(R.drawable.ic_volume), null, tint = MutedColor, modifier = Modifier.padding(start = 26.dp).size(18.dp))
                        Slider(
                            value = current,
                            // dengan keyframe, slider mengubah keyframe di posisi pemutar (atau menambahkannya)
                            onValueChange = { v ->
                                editor.updateAudio {
                                    if (it.volumeKeys.isEmpty()) it.copy(volume = v)
                                    else if (inside) it.copy(volumeKeys = it.volumeKeys.withKey(rel, v))
                                    else it
                                }
                            },
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = Color(0xFF12131B),
                            ),
                        )
                        NumberField("", (current * 100f).roundToInt().toFloat(), 0, Modifier.width(76.dp)) { typed ->
                            val v = (typed / 100f).coerceIn(0f, 1f)
                            editor.updateAudio {
                                if (it.volumeKeys.isEmpty()) it.copy(volume = v)
                                else if (inside) it.copy(volumeKeys = it.volumeKeys.withKey(rel, v))
                                else it
                            }
                        }
                    }
                }
            }
            VolumeTab.FADE -> Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(audio.fadeIn, { editor.updateAudio { it.copy(fadeIn = !it.fadeIn) } }, label = { Text("Fade in") })
                FilterChip(audio.fadeOut, { editor.updateAudio { it.copy(fadeOut = !it.fadeOut) } }, label = { Text("Fade out") })
            }
            VolumeTab.START -> Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Mulai dari ${time(audio.offsetMs)} pada berkas", fontSize = 12.sp, color = MutedColor)
                Slider(
                    value = audio.offsetMs.toFloat(),
                    onValueChange = { editor.setAudioOffset(it.toLong()) },
                    valueRange = 0f..(audio.sourceMs - MIN_CLIP_MS).coerceAtLeast(1L).toFloat(),
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color(0xFF12131B)),
                )
            }
        }
    }
}

@Composable
private fun TabText(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        label, fontSize = 13.sp,
        color = if (active) MaterialTheme.colorScheme.primary else MutedColor,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 8.dp),
    )
}
