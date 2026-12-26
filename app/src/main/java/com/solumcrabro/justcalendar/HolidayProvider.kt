package com.solumcrabro.justcalendar

import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.TimeZone

object HolidayProvider {

    fun detectRegion(): HolidayRegion {
        val country = Locale.getDefault().country.uppercase(Locale.US)
        if (country == "BY") return HolidayRegion.BY
        if (country == "RU") return HolidayRegion.RU

        val tz = TimeZone.getDefault().id
        return when {
            tz.equals("Europe/Minsk", ignoreCase = true) -> HolidayRegion.BY
            tz.startsWith("Europe/Moscow", ignoreCase = true) ||
                tz.startsWith("Europe/Samara", ignoreCase = true) ||
                tz.startsWith("Europe/Kaliningrad", ignoreCase = true) ||
                tz.startsWith("Asia/Yekaterinburg", ignoreCase = true) ||
                tz.startsWith("Asia/Novosibirsk", ignoreCase = true) ||
                tz.startsWith("Asia/Krasnoyarsk", ignoreCase = true) ||
                tz.startsWith("Asia/Irkutsk", ignoreCase = true) ||
                tz.startsWith("Asia/Yakutsk", ignoreCase = true) ||
                tz.startsWith("Asia/Vladivostok", ignoreCase = true) -> HolidayRegion.RU
            else -> HolidayRegion.BY
        }
    }

    fun resolveRegion(region: HolidayRegion): HolidayRegion =
        if (region == HolidayRegion.AUTO) detectRegion() else region

    fun holidaysForYear(year: Int, region: HolidayRegion): Map<LocalDate, List<String>> {
        val effective = resolveRegion(region)
        val result = linkedMapOf<LocalDate, MutableList<String>>()
        fun add(month: Int, day: Int, name: String) {
            val date = LocalDate.of(year, month, day)
            result.getOrPut(date) { mutableListOf() }.add(name)
        }

        when (effective) {
            HolidayRegion.BY, HolidayRegion.AUTO -> {
                add(1, 1, "Новый год")
                add(1, 2, "Новый год")
                add(1, 7, "Рождество Христово (православное)")
                add(3, 8, "День женщин")
                add(5, 1, "Праздник труда")
                add(5, 9, "День Победы")
                val radunitsa = orthodoxEaster(year).plusDays(9)
                result.getOrPut(radunitsa) { mutableListOf() }.add("Радуница")
                add(7, 3, "День Независимости Республики Беларусь")
                add(11, 7, "День Октябрьской революции")
                add(12, 25, "Рождество Христово (католическое)")
            }

            HolidayRegion.RU -> {
                add(1, 1, "Новый год")
                for (d in 2..6) add(1, d, "Новогодние каникулы")
                add(1, 7, "Рождество Христово")
                add(1, 8, "Новогодние каникулы")
                add(2, 23, "День защитника Отечества")
                add(3, 8, "Международный женский день")
                add(5, 1, "Праздник Весны и Труда")
                add(5, 9, "День Победы")
                add(6, 12, "День России")
                add(11, 4, "День народного единства")
            }
        }
        return result
    }

    fun holidaysForMonth(yearMonth: YearMonth, region: HolidayRegion): Map<LocalDate, List<String>> =
        holidaysForYear(yearMonth.year, region).filterKeys {
            it.year == yearMonth.year && it.month == yearMonth.month
        }

    fun holidaysForDate(date: LocalDate, region: HolidayRegion): List<String> =
        holidaysForYear(date.year, region)[date].orEmpty()

    private fun orthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = ((d + e + 114) % 31) + 1
        // Julian to Gregorian offset for 1900..2099 is +13 days
        val offsetDays = (year / 100) - (year / 400) - 2
        return LocalDate.of(year, month, day).plusDays(offsetDays.toLong())
    }
}
