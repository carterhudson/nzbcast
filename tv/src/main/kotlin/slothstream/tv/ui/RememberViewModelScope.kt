package slothstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * A scope for view models, cancelled when the caller leaves composition. It runs on Swing's event thread rather than
 * the composition's own dispatcher: view models start work in init, while the screen is being composed, and a
 * coroutine dispatched to the frame dispatcher during its flush crashed it (ConcurrentModificationException in
 * FlushCoroutineDispatcher), which stopped all drawing.
 */
@Composable
fun rememberViewModelScope(): CoroutineScope = rememberCoroutineScope { Dispatchers.Main }
