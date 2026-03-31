package androidx.core.content

import android.content.SharedPreferences
import kotlin.apply

/**
 * Extension function stub for SharedPreferences.edit
 */
inline fun SharedPreferences.edit(
    commit: Boolean = false,
    action: SharedPreferences.Editor.() -> Unit
) {
    val editor = edit()
    action(editor)
    if (commit) {
        editor.commit()
    } else {
        editor.apply()
    }
}