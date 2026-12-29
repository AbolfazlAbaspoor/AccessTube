package com.abolfazl.accesstube

/** Where one action is offered. */
enum class Placement(val code: String) {
    /** In TalkBack's actions menu (the local context menu of the focused item). */
    MENU("menu"),

    /** As a visible button next to the video. */
    BUTTON("button"),

    HIDDEN("hidden");

    companion object {
        fun fromCode(code: String?): Placement? = entries.firstOrNull { it.code == code }
    }
}

data class ActionEntry(val id: String, val placement: Placement)

/**
 * The person's own list of actions: its order and where each one is shown.
 * Pure logic (no Android classes) so it can be tested on its own.
 */
data class ActionConfig(val entries: List<ActionEntry>) {

    fun encode(): String = entries.joinToString(",") { "${it.id}:${it.placement.code}" }

    fun setPlacement(id: String, placement: Placement): ActionConfig =
        ActionConfig(entries.map { if (it.id == id) it.copy(placement = placement) else it })

    fun moveUp(id: String): ActionConfig = move(id, -1)

    fun moveDown(id: String): ActionConfig = move(id, +1)

    private fun move(id: String, delta: Int): ActionConfig {
        val index = entries.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target !in entries.indices) return this
        val list = entries.toMutableList()
        list[index] = list[target].also { list[target] = list[index] }
        return ActionConfig(list)
    }

    fun canMoveUp(id: String): Boolean = entries.indexOfFirst { it.id == id } > 0

    fun canMoveDown(id: String): Boolean = entries.indexOfFirst { it.id == id }.let { it >= 0 && it < entries.lastIndex }

    fun placementOf(id: String): Placement = entries.firstOrNull { it.id == id }?.placement ?: Placement.HIDDEN

    fun ids(placement: Placement): List<String> = entries.filter { it.placement == placement }.map { it.id }

    /**
     * What is really shown. [reader] = a screen reader is on. When it is off, nobody can open a
     * TalkBack menu, so (if [buttonsWithoutReader]) the menu actions become buttons instead.
     */
    fun resolve(reader: Boolean, buttonsWithoutReader: Boolean): Resolved {
        val menu = ids(Placement.MENU)
        val buttons = ids(Placement.BUTTON)
        return if (!reader && buttonsWithoutReader) {
            // Keep the person's own order.
            Resolved(emptyList(), entries.filter { it.placement != Placement.HIDDEN }.map { it.id })
        } else {
            Resolved(menu, buttons)
        }
    }

    data class Resolved(val menu: List<String>, val buttons: List<String>)

    companion object {
        /**
         * Reads a saved text like "copy:menu,share:button". Unknown ids are dropped, new actions that
         * the text does not mention are added at the end with their default place, and a broken
         * piece of text falls back to the defaults.
         */
        fun decode(text: String?, defaults: List<ActionEntry>): ActionConfig {
            val known = defaults.associateBy { it.id }
            val result = LinkedHashMap<String, ActionEntry>()
            text?.split(',')?.forEach { part ->
                val pieces = part.split(':')
                if (pieces.size == 2) {
                    val id = pieces[0].trim()
                    val placement = Placement.fromCode(pieces[1].trim())
                    if (id in known && placement != null && id !in result) result[id] = ActionEntry(id, placement)
                }
            }
            defaults.forEach { if (it.id !in result) result[it.id] = it }
            return ActionConfig(result.values.toList())
        }
    }
}
