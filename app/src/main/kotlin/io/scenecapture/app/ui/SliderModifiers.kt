package io.scenecapture.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Keeps horizontal sliders clear of Android's left/right system edge-back gesture
 * zone (~24–32 dp) and registers explicit gesture exclusion rects (API 29+) so
 * dragging from min/max never exits the app.
 */
internal fun Modifier.edgeSafeSlider(): Modifier =
    this.systemGestureExclusion().padding(horizontal = 16.dp)
