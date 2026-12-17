package com.solumcrabro.justcalendar

data class Note(
    val id: Long,
    val date: String,
    val text: String,
    val done: Boolean = false,
    val category: String = "Личное"
)
