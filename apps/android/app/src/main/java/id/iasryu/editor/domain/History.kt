package id.iasryu.editor.domain

private const val HISTORY_LIMIT = 50

/** Riwayat untuk undo/redo. Setiap perubahan menghasilkan salinan baru. */
data class History(
    val present: Project,
    private val past: List<Project> = emptyList(),
    private val future: List<Project> = emptyList(),
) {
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    /** Mencatat keadaan baru. Riwayat redo dibuang. */
    fun push(next: Project) =
        if (next == present) this
        else History(next, (past + present).takeLast(HISTORY_LIMIT), emptyList())

    fun undo() =
        if (!canUndo) this else History(past.last(), past.dropLast(1), listOf(present) + future)

    fun redo() =
        if (!canRedo) this else History(future.first(), past + present, future.drop(1))
}
