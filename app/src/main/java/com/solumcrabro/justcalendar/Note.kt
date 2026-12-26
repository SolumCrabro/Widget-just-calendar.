package com.solumcrabro.justcalendar

enum class ThemeMode(val key: String, val label: String) {
    DARK("dark", "Тёмная"),
    LIGHT("light", "Светлая"),
    SYSTEM("system", "Системная");

    fun next(): ThemeMode = when (this) {
        DARK -> LIGHT
        LIGHT -> SYSTEM
        SYSTEM -> DARK
    }

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

data class Note(
    val id: Long,
    val date: String,
    val text: String,
    val done: Boolean = false,
    val category: String = CATEGORY_PERSONAL,
    val time: String? = null,
    val isImportant: Boolean = false,
    val reminderEnabled: Boolean = false,
    val calendarEventId: Long? = null
) {
    fun displayText(): String {
        val t = time?.takeIf { it.isNotBlank() } ?: return text
        return if (text.contains(t)) text else "$text ($t)"
    }

    companion object {
        const val CATEGORY_ALL = "Все"
        const val CATEGORY_WORK = "Работа"
        const val CATEGORY_PERSONAL = "Личное"

        fun sortForDisplay(notes: List<Note>): List<Note> =
            notes.sortedWith(
                compareBy<Note>(
                    { it.done },
                    { !it.isImportant },
                    { it.time.isNullOrBlank() },
                    { it.time ?: "" },
                    { it.id }
                )
            )
    }
}
