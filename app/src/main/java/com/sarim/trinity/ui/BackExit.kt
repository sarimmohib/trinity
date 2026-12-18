package com.sarim.trinity.ui

/** How many milliseconds a second back press stays armed after the first. */
internal const val EXIT_BACK_WINDOW_MS = 2_000L

/** What the system back gesture should do at the current place in the app. */
internal enum class BackAction {
    /** Leave a nested screen exactly as an in-app Back button would. */
    Nested,

    /** Return from another top-level tab to the user's chosen start tab. */
    Home,

    /** Stay put and tell the user that one more back press exits. */
    Prompt,

    /** A second back press arrived in time: leave the app. */
    Exit,
}

/**
 * Decides what back means without touching Compose or timing APIs, so the
 * two-press exit rule can be tested deterministically. [tabIndex] is null for
 * every route above the tab bar. A non-positive [lastPromptAt] means no prompt
 * is armed; a clock that moved backwards also re-arms instead of exiting.
 */
internal fun backAction(
    tabIndex: Int?,
    startTab: Int,
    lastPromptAt: Long,
    now: Long,
    windowMs: Long = EXIT_BACK_WINDOW_MS,
): BackAction = when {
    tabIndex == null -> BackAction.Nested
    tabIndex != startTab -> BackAction.Home
    lastPromptAt > 0L && now - lastPromptAt in 0..windowMs -> BackAction.Exit
    else -> BackAction.Prompt
}
