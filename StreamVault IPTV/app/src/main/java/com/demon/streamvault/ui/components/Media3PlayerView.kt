package com.demon.streamvault.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.R as Media3R
import android.view.View

enum class PlayerViewMode {
    FULL,
    PREVIEW
}

@Composable
fun Media3PlayerView(
    player: Player,
    modifier: Modifier = Modifier,
    mode: PlayerViewMode = PlayerViewMode.FULL,
    isTv: Boolean = false,
    controllerTimeoutMs: Int = 8000,
    showNextButton: Boolean = true,
    showPreviousButton: Boolean = true,
    showSubtitleButton: Boolean = false,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    onControllerVisibilityChanged: (Boolean) -> Unit = {},
    onNextClick: (() -> Unit)? = null,
    onPreviousClick: (() -> Unit)? = null,
    onViewReady: (PlayerView) -> Unit = {},
    onViewUpdated: (PlayerView) -> Unit = {}
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PlayerView(context).apply {
                applyPlayerViewConfig(
                    player = player,
                    mode = mode,
                    isTv = isTv,
                    controllerTimeoutMs = controllerTimeoutMs,
                    showNextButton = showNextButton,
                    showPreviousButton = showPreviousButton,
                    showSubtitleButton = showSubtitleButton,
                    resizeMode = resizeMode
                )
                setControllerVisibilityListener(
                    PlayerView.ControllerVisibilityListener { visibility ->
                        onControllerVisibilityChanged(visibility == View.VISIBLE)
                    }
                )
                onViewReady(this)
            }
        },
        update = { view ->
            view.applyPlayerViewConfig(
                player = player,
                mode = mode,
                isTv = isTv,
                controllerTimeoutMs = controllerTimeoutMs,
                showNextButton = showNextButton,
                showPreviousButton = showPreviousButton,
                showSubtitleButton = showSubtitleButton,
                resizeMode = resizeMode
            )
            view.setControllerVisibilityListener(
                PlayerView.ControllerVisibilityListener { visibility ->
                    onControllerVisibilityChanged(visibility == View.VISIBLE)
                }
            )
            onViewUpdated(view)
        }
    )
}

private fun PlayerView.applyPlayerViewConfig(
    player: Player,
    mode: PlayerViewMode,
    isTv: Boolean,
    controllerTimeoutMs: Int,
    showNextButton: Boolean,
    showPreviousButton: Boolean,
    showSubtitleButton: Boolean,
    resizeMode: Int
) {
    if (this.player !== player) {
        this.player = player
    }
    this.resizeMode = resizeMode
    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)

    when (mode) {
        PlayerViewMode.FULL -> {
            useController = true
            this.controllerShowTimeoutMs = controllerTimeoutMs
            setControllerAutoShow(true)
            setControllerHideOnTouch(true)
            setShowNextButton(showNextButton)
            setShowPreviousButton(showPreviousButton)
            setShowSubtitleButton(showSubtitleButton)
            keepScreenOn = true
        }
        PlayerViewMode.PREVIEW -> {
            useController = false
            this.controllerShowTimeoutMs = 0
            setControllerAutoShow(false)
            setControllerHideOnTouch(false)
            setShowNextButton(false)
            setShowPreviousButton(false)
            setShowSubtitleButton(false)
            keepScreenOn = false
            hideController()
        }
    }

    // Hide the settings/overflow buttons in the default controller if present.
    listOf(
        Media3R.id.exo_settings,
        Media3R.id.exo_overflow_show,
        Media3R.id.exo_overflow_hide
    ).forEach { id ->
        findViewById<View?>(id)?.visibility = View.GONE
    }
}
