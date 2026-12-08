package slothstream.tv.nav

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.SaveableStateHolder
import slothstream.tv.detail.DetailViewModel

/**
 * The back stack. [screenStates] keeps each screen's saveable state (scroll positions, last focused item) while it
 * is under another, and is cleared for a screen once it is popped.
 */
class Navigator(private val screenStates: SaveableStateHolder) {
    private val backStack = mutableStateListOf<Screen>(Screen.Home)

    // Detail view models outlive their screen while it sits under another (the sources list), so Back returns to
    // the same page and a picked source plays through it.
    private val detailViewModels = mutableMapOf<Screen.Detail, DetailViewModel>()

    /** The screen in front. */
    val current: Screen get() = backStack.last()

    fun goTo(screen: Screen) {
        backStack += screen
    }

    /** Opens [section] from the side menu: it replaces the stack, over Home, so Back from any section is Home. */
    fun switchTo(section: Screen) {
        while (backStack.size > 1) goBack()
        if (section != Screen.Home) goTo(section)
    }

    fun goBack() {
        if (backStack.size <= 1) return

        val leaving = backStack.removeLast()
        screenStates.removeState(leaving.stateKey)
        if (leaving is Screen.Detail && leaving !in backStack) detailViewModels.remove(leaving)
    }

    fun detailViewModel(
        screen: Screen.Detail,
        create: () -> DetailViewModel,
    ): DetailViewModel = detailViewModels.getOrPut(screen, create)

    /** The view model of a detail page still on the stack, if any. */
    fun existingDetailViewModel(screen: Screen.Detail): DetailViewModel? = detailViewModels[screen]
}
