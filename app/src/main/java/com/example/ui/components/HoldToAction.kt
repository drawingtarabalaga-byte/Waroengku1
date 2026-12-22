package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Container that detects a tap as well as a true 2-second press-and-hold gesture,
 * displaying a sleek progress bar along the bottom edge while the user holds.
 * Also registers accessibility semantics for TalkBack long-click.
 */
@Composable
fun TwoSecondHoldContainer(
    key: Any,
    modifier: Modifier = Modifier,
    holdDurationMillis: Long = 2000L,
    clickLabel: String? = null,
    longClickLabel: String? = null,
    onClick: () -> Unit,
    onTwoSecondHold: () -> Unit,
    content: @Composable (isHolding: Boolean, progress: Float) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val progressAnim = remember(key) { Animatable(0f) }

    Box(
        modifier = modifier
            .semantics(mergeDescendants = false) {
                onClick(label = clickLabel) {
                    onClick()
                    true
                }
                onLongClick(label = longClickLabel) {
                    onTwoSecondHold()
                    true
                }
            }
            .pointerInput(key, onClick, onTwoSecondHold) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var holdTriggered = false
                    val progressJob: Job = scope.launch {
                        progressAnim.snapTo(0f)
                        progressAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = holdDurationMillis.toInt(),
                                easing = LinearEasing
                            )
                        )
                    }
                    val timerJob: Job = scope.launch {
                        delay(holdDurationMillis)
                        holdTriggered = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTwoSecondHold()
                        progressAnim.snapTo(0f)
                    }

                    val upOrCancel = waitForUpOrCancellation()
                    timerJob.cancel()
                    progressJob.cancel()
                    scope.launch { progressAnim.snapTo(0f) }

                    // Trigger normal tap only if finger lifted cleanly before 2 seconds
                    if (upOrCancel != null && !holdTriggered && down.id == upOrCancel.id) {
                        onClick()
                    }
                }
            }
    ) {
        val currentProgress = progressAnim.value
        val isHolding = currentProgress > 0.04f
        content(isHolding, currentProgress)
        if (isHolding) {
            LinearProgressIndicator(
                progress = { currentProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.secondaryContainer
            )
        }
    }
}
