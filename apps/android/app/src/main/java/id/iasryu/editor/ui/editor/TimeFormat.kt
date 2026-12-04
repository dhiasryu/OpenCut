package id.iasryu.editor.ui.editor

internal fun time(ms: Long): String = "%02d:%04.1f".format(ms / 60000, (ms % 60000) / 1000f)
