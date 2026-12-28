package com.looker.droidify.ui.appDetail

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.databinding.InstallButtonBinding
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DetailPressFeedbackTest {
    private val context = ContextThemeWrapper(
        ApplicationProvider.getApplicationContext<Context>(),
        R.style.Theme_Main_Light,
    )

    @Test
    fun `pausing releases the nested action and allows another press after return`() {
        val binding = InstallButtonBinding.inflate(LayoutInflater.from(context))
        binding.installedActions.visibility = View.VISIBLE
        val launch = binding.installedAction
        var clicked = false
        launch.setOnClickListener { clicked = true }
        launch.isPressed = true
        assertTrue(launch.isPressed)

        binding.root.finishDetailPressFeedback()

        assertFalse(launch.isPressed)
        assertFalse(clicked)
        launch.isPressed = true
        assertTrue(launch.isPressed)
        launch.performClick()
        assertTrue(clicked)
    }

    @Test
    fun `a released button still finishes its drawable transition`() {
        val binding = InstallButtonBinding.inflate(LayoutInflater.from(context))
        val action = object : ImageButton(context) {
            var finished = false

            override fun jumpDrawablesToCurrentState() {
                super.jumpDrawablesToCurrentState()
                finished = true
            }
        }
        binding.root.addView(action)
        action.isClickable = true
        action.isPressed = true
        action.isPressed = false
        action.finished = false

        binding.root.finishDetailPressFeedback()

        assertTrue(action.finished)
    }
}
