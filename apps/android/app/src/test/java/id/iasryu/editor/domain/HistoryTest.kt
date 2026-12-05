package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HistoryTest {
    private val a = Project()
    private val b = Project(ratio = AspectRatio.SQUARE)
    private val c = Project(ratio = AspectRatio.FEED)

    @Test fun undoLaluRedo() {
        val history = History(a).push(b).push(c)
        assertEquals(b, history.undo().present)
        assertEquals(a, history.undo().undo().undo().present)
        assertEquals(c, history.undo().redo().present)
    }

    @Test fun perubahanBaruMembuangRedo() {
        assertFalse(History(a).push(b).undo().push(c).canRedo)
        assertFalse(History(a).push(a).canUndo)
    }
}
