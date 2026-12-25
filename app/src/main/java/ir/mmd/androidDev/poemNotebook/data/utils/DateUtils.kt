package ir.mmd.androidDev.poemNotebook.data.utils

import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {

	private val persianMonths = listOf(
		"فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
	)
	private val gregorianMonthsFa = listOf(
		"ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
	)
	private val persianMonthsEn = listOf(
		"Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar", "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
	)
	private val gregorianMonthsEn = listOf(
		"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
	)

	/** A date for reading, such as "۲۴ آبان ۱۴۰۲" or "15 Nov 2023". */
	fun formatNoteDate(timestamp: Long, dateFormatSetting: String, isFarsi: Boolean): String {
		val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
		val gregorian = Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
		val persian = dateFormatSetting == "persian"
		val (year, month, day) = if (persian) gregorianToJalali(gregorian.first, gregorian.second, gregorian.third) else gregorian
		val months = when {
			persian -> if (isFarsi) persianMonths else persianMonthsEn
			else -> if (isFarsi) gregorianMonthsFa else gregorianMonthsEn
		}
		return localizeDigits("$day ${months[month - 1]} $year", isFarsi)
	}

	fun localizeDigits(text: String, isFarsi: Boolean): String =
		if (isFarsi) text.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("") else text

	fun formatNoteDate(timestamp: Long, dateFormatSetting: String): String {
		val date = Date(timestamp)
		val cal = Calendar.getInstance()
		cal.time = date
		val year = cal.get(Calendar.YEAR)
		val month = cal.get(Calendar.MONTH) + 1
		val day = cal.get(Calendar.DAY_OF_MONTH)
		val hour = cal.get(Calendar.HOUR_OF_DAY)
		val minute = cal.get(Calendar.MINUTE)

		val timeString = String.format(Locale.US, "%02d:%02d", hour, minute)

		return if (dateFormatSetting == "persian") {
			val (jy, jm, jd) = gregorianToJalali(year, month, day)
			String.format(Locale.US, "%04d/%02d/%02d %s", jy, jm, jd, timeString)
		} else {
			String.format(Locale.US, "%04d/%02d/%02d %s", year, month, day, timeString)
		}
	}

	private val daysBeforeMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)

	/** Counts days in the 33-year leap cycle that the official calendar follows. */
	private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
		val leapYear = if (gm > 2) gy + 1 else gy
		var days = 355666 + 365 * gy + (leapYear + 3) / 4 - (leapYear + 99) / 100 + (leapYear + 399) / 400 + gd + daysBeforeMonth[gm - 1]
		var jy = -1595 + 33 * (days / 12053)
		days %= 12053
		jy += 4 * (days / 1461)
		days %= 1461
		if (days > 365) {
			jy += (days - 1) / 365
			days = (days - 1) % 365
		}
		return if (days < 186) Triple(jy, 1 + days / 31, 1 + days % 31)
		else Triple(jy, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
	}
}
