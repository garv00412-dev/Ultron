package com.ultron.agent

import android.accessibilityservice.AccessibilityService

fun processCommand(
    message: String,
    launchApp: (String) -> Boolean,
    systemAction: (Int) -> Boolean
): String {
    val command = message.trim().lowercase()
    val accessibility = UltronAccessibilityService.instance

    if (command.contains("notifications")) {
        val performed = systemAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        return if (performed) "Opening notifications." else "Enable Accessibility first, then try again."
    }
    if (command.contains("quick settings") || command.contains("quick panel")) {
        val performed = systemAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        return if (performed) "Opening Quick Settings." else "Enable Accessibility first, then try again."
    }
    if (command == "go home" || command.contains("home screen")) {
        val performed = systemAction(AccessibilityService.GLOBAL_ACTION_HOME)
        return if (performed) "Going Home." else "Enable Accessibility first, then try again."
    }
    if (command == "go back" || command == "back") {
        val performed = systemAction(AccessibilityService.GLOBAL_ACTION_BACK)
        return if (performed) "Going back." else "Enable Accessibility first, then try again."
    }
    if (command.contains("open ")) {
        val appName = command.substringAfter("open ").trim()
        if (appName.isNotEmpty()) {
            return if (launchApp(appName)) "Opening $appName." else "I couldn’t find an app named $appName."
        }
    }
    if (command.contains("tap ") && accessibility != null) {
        val label = command.substringAfter("tap ").trim()
        if (accessibility.tapByText(label)) return "Tapped $label."
        return "I could not find an on-screen control named $label."
    }
    if (command.contains("scroll down") && accessibility != null) {
        accessibility.scrollCurrentScreen(true)
        return "Scrolling down."
    }
    if (command.contains("scroll up") && accessibility != null) {
        accessibility.scrollCurrentScreen(false)
        return "Scrolling up."
    }

    return "I understand commands like “open Chrome”, “go home”, “go back”, “open notifications”, or “tap Settings”."
}
