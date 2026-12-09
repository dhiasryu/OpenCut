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
import kotlin.math.roundToInt

/**
 * Menu bar Suara untuk audio: slider volume 0-100 dengan kotak angka. Tata letak mengikuti
 * referensi pemilik; keyframe dan kurva nonaktif (belum ada fungsinya).
 */
@Composable
internal fun VolumePanel(editor: EditorViewModel, onBack: () -> Unit) {
    val audio = editor.project.audio(editor.selectedAudio)
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().background(PanelColor).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // pita atas: kembali, fade, dan ikon suara aktif
        Row(
            Modifier.fillMaxWidth().height(MenuChipHeight).clip(RoundedCornerShape(MenuCorner)).background(Color(0xFF23263A)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(MenuSideWidth).height(MenuChipHeight).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_back), "Kembali", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            if (audio != null) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(audio.fadeIn, { editor.updateAudio { it.copy(fadeIn = !it.fadeIn) } }, label = { Text("Fade in", fontSize = 11.sp) })
                    FilterChip(audio.fadeOut, { editor.updateAudio { it.copy(fadeOut = !it.fadeOut) } }, label = { Text("Fade out", fontSize = 11.sp) })
                }
            } else {
                Box(Modifier.weight(1f))
            }
            Icon(painterResource(R.drawable.ic_volume), "Suara", tint = accent, modifier = Modifier.padding(end = 20.dp).size(24.dp))
        }
        if (audio == null) {
            Text(
                "Suara klip video belum bisa diatur di sini.",
                Modifier.padding(12.dp), fontSize = 12.sp, color = MenuDisabledColor,
            )
            return@Column
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(MenuSideWidth), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.ic_keyframe), "Keyframe", tint = MenuDisabledColor, modifier = Modifier.size(22.dp))
                Icon(painterResource(R.drawable.ic_curve), "Kurva", tint = MenuDisabledColor, modifier = Modifier.size(22.dp))
            }
            Icon(painterResource(R.drawable.ic_volume), null, tint = Color(0xFF8A8A92), modifier = Modifier.size(18.dp))
            Slider(
                value = audio.volume.coerceIn(0f, 1f),
                onValueChange = { v -> editor.updateAudio { it.copy(volume = v) } },
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color(0xFF14151F),
                ),
            )
            NumberField("", (audio.volume * 100f).roundToInt().toFloat(), 0, Modifier.width(76.dp).padding(end = 6.dp)) {
                editor.updateAudio { old -> old.copy(volume = (it / 100f).coerceIn(0f, 1f)) }
            }
        }
        // titik mulai pada berkas tetap bisa diatur (sebelumnya ada di panel lama)
        Column(Modifier.padding(horizontal = 8.dp)) {
            Text("Mulai dari ${time(audio.offsetMs)} pada berkas", fontSize = 11.sp, color = Color(0xFF8A8A92))
            Slider(
                value = audio.offsetMs.toFloat(),
                onValueChange = { editor.setAudioOffset(it.toLong()) },
                valueRange = 0f..(audio.sourceMs - MIN_CLIP_MS).coerceAtLeast(1L).toFloat(),
            )
        }
    }
}
