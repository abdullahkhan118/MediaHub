package com.horux.mediahub.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.horux.mediahub.ui.shell.AppTab

/**
 * A tiny, hand-written navigator: ONE BACK STACK PER TAB, like Instagram or YouTube.
 * Switching tabs keeps each tab's stack, so Library → Detail → (Downloads) → back to Library
 * still shows Detail.
 *
 * Temporary: Navigation Compose replaces this (Day 6+), adding saveable routes, deep links
 * and transitions. Writing it by hand first shows what a nav library actually does: it's a
 * list of destinations per tab, plus rules for push, pop and tab switching.
 *
 * It's a ViewModel only so the stacks survive rotation (the Activity is recreated, but this
 * object isn't). It's UI state, so it lives in :shared:ui, not in presentation.
 * Its state is Compose `mutableStateOf`/`mutableStateMapOf`, so reads in composables
 * recompose automatically when it changes.
 */
class AppNavigator : ViewModel() {

    private val stacks = mutableStateMapOf<AppTab, List<Destination>>().apply {
        AppTab.entries.forEach { tab -> put(tab, listOf(tab.root)) }
    }

    var currentTab: AppTab by mutableStateOf(AppTab.LIBRARY)
        private set

    /** The screen on top of the current tab's stack: what App() draws. */
    val current: Destination
        get() = stacks.getValue(currentTab).last()

    /** Whether system back should be handled by us (otherwise the Activity finishes). */
    val canGoBack: Boolean
        get() = stacks.getValue(currentTab).size > 1 || currentTab != AppTab.LIBRARY

    /**
     * Tapping the tab you're already on pops it to its root (the standard Android behavior);
     * tapping another tab just shows that tab's stack as it was.
     */
    fun selectTab(tab: AppTab) {
        if (tab == currentTab) {
            stacks[tab] = listOf(tab.root)
        } else {
            currentTab = tab
        }
    }

    /** Push a screen onto the current tab. A new list each time, so Compose sees the change. */
    fun navigate(destination: Destination) {
        stacks[currentTab] = stacks.getValue(currentTab) + destination
    }

    /**
     * Pop one screen. At a tab's root, back returns to the Library tab first (Material's
     * guidance for bottom navigation), and only from Library's root does the app close.
     */
    fun back() {
        val stack = stacks.getValue(currentTab)
        when {
            stack.size > 1 -> stacks[currentTab] = stack.dropLast(1)
            currentTab != AppTab.LIBRARY -> currentTab = AppTab.LIBRARY
        }
    }
}
