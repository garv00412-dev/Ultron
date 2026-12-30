package com.ultron.agent

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityEvent
import java.util.IdentityHashMap

class UltronAccessibilityService : AccessibilityService() {
    companion object {
        var instance: UltronAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun tapByText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val recycled = IdentityHashMap<AccessibilityNodeInfo, Boolean>()
        try {
            val nodes = root.findAccessibilityNodeInfosByText(text)
            try {
                val match = nodes.firstNotNullOfOrNull { candidate ->
                    if (candidate.isClickable) {
                        candidate to candidate
                    } else {
                        val parent = candidate.parent
                        if (parent?.isClickable == true) {
                            candidate to parent
                        } else {
                            recycleNode(parent, recycled)
                            null
                        }
                    }
                } ?: return false

                val (_, target) = match
                return try {
                    target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } finally {
                    recycleNode(target, recycled)
                }
            } finally {
                nodes.forEach { recycleNode(it, recycled) }
            }
        } finally {
            recycleNode(root, recycled)
        }
    }

    fun scrollCurrentScreen(down: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val visited = IdentityHashMap<AccessibilityNodeInfo, Boolean>()
        val recycled = IdentityHashMap<AccessibilityNodeInfo, Boolean>()
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        try {
            while (stack.isNotEmpty()) {
                val current = stack.removeFirst()
                visited[current] = true
                if (current.isScrollable) {
                    val action = if (down) {
                        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    } else {
                        AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                    }
                    return current.performAction(action)
                }
                for (index in 0 until current.childCount) {
                    val child = current.getChild(index)
                    if (child != null && !visited.containsKey(child)) {
                        stack.add(child)
                        visited[child] = true
                    }
                }
            }
            return false
        } finally {
            visited.keys.forEach { recycleNode(it, recycled) }
        }
    }

    private fun recycleNode(
        node: AccessibilityNodeInfo?,
        recycled: IdentityHashMap<AccessibilityNodeInfo, Boolean>
    ) {
        if (node == null || recycled.containsKey(node)) return
        recycled[node] = true
        node.recycle()
    }
}
