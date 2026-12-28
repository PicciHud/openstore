package com.looker.droidify.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.core.view.children
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.looker.droidify.R
import com.looker.droidify.databinding.FragmentBinding
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.google.android.material.R as MaterialR

open class ScreenFragment : Fragment() {
    private var _fragmentBinding: FragmentBinding? = null
    val fragmentBinding get() = _fragmentBinding!!
    val toolbar: MaterialToolbar get() = fragmentBinding.toolbar

    protected fun showCircularBackButton() {
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        if (toolbar.navigationContentDescription.isNullOrEmpty()) {
            toolbar.setNavigationContentDescription(R.string.navigate_back)
        }
        val button = toolbar.children.filterIsInstance<ImageButton>()
            .firstOrNull { it.drawable === toolbar.navigationIcon } ?: return
        // Keep the toolbar's navigation handler and match the theme toggle's touch target.
        with(button) {
            val size = 48.dp
            updateLayoutParams {
                width = size
                height = size
            }
            setBackgroundResource(R.drawable.background_theme_button)
            imageTintList = context.getColorFromAttr(MaterialR.attr.colorOnSurfaceVariant)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _fragmentBinding = FragmentBinding.inflate(layoutInflater)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = fragmentBinding.root

    override fun onDestroyView() {
        super.onDestroyView()
        _fragmentBinding = null
    }
}
