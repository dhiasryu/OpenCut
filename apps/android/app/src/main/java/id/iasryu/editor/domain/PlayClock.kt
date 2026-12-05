package id.iasryu.editor.domain

/**
 * Posisi tampilan saat pratinjau. Untuk foto, waktu dihitung dari jarak antar bingkai layar
 * karena laporan posisi pemutar bisa melompat-lompat. Untuk video, laporan pemutar dipakai.
 */
class PlayClock {
    private var key: Any? = null
    private var position = 0L

    /** key berubah bila pindah klip atau pengguna melompat, sehingga jam diselaraskan ulang. */
    fun tick(key: Any, reportedMs: Long, elapsedMs: Long, running: Boolean, isImage: Boolean, endMs: Long): Long {
        position = if (!isImage || !running || key != this.key) {
            reportedMs
        } else {
            (position + elapsedMs).coerceAtMost(endMs)
        }
        this.key = key
        return position
    }
}
