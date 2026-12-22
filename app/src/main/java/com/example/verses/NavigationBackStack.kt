package com.example.verses

class NavigationBackStack(private val primaryDefault: String = "home") {
    private val stack = ArrayDeque<String>()

    init {
        stack.addLast(primaryDefault)
    }

    fun current(): String = stack.last()

    fun push(route: String, isPrimary: Boolean = false) {
        if (isPrimary) {
            resetToPrimary(route)
            return
        }
        if (stack.lastOrNull() == route) return
        stack.addLast(route)
    }

    fun pop(): String? {
        if (stack.size <= 1) return null
        stack.removeLast()
        return stack.last()
    }

    fun resetToPrimary(route: String) {
        stack.clear()
        if (route != primaryDefault) {
            stack.addLast(primaryDefault)
        }
        stack.addLast(route)
    }

    fun canGoBack(): Boolean = stack.size > 1

    fun snapshot(): List<String> = stack.toList()

    fun restore(entries: List<String>) {
        stack.clear()
        val cleaned = entries.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) {
            stack.addLast(primaryDefault)
        } else {
            cleaned.forEach { stack.addLast(it) }
        }
    }
}
