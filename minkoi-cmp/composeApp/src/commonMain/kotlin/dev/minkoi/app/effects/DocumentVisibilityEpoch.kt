package dev.minkoi.app.effects

import androidx.compose.runtime.Composable

/**
 * Shared Compose-state-backed document visibility signal. The returned epoch increments on every
 * `visibilitychange` (hidden or visible), so using it as a `LaunchedEffect` key guarantees the
 * frame loop is re-launched (and re-evaluates its own hidden check) after a tab switch.
 * A single ref-counted `visibilitychange` listener is attached while any consumer is mounted and
 * removed when the last consumer disposes.
 */
@Composable
expect fun rememberDocumentVisibilityEpoch(): Int
