package com.looker.droidify.widget

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class FocusSearchView : SearchView {
    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr,
    )

    override fun dispatchKeyEventPreIme(event: KeyEvent): Boolean {
        if (!hasFocus() || event.keyCode != KeyEvent.KEYCODE_BACK) {
            return super.dispatchKeyEventPreIme(event)
        }
        // Once the keyboard is hidden, let the panel handle Back instead of the editor.
        if (ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == false) {
            return false
        }
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) clearFocus()
        return true
    }
}
