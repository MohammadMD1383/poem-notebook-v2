package ir.mmd.androidDev.poemNotebook.data.utils

import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {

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

	private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
		val gDaysInMonth = intArrayOf(0, 31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
		val gy2 = gy
		val isLeapGregorian = (gy2 % 4 == 0 && gy2 % 100 != 0) || (gy2 % 400 == 0)
		if (isLeapGregorian) {
			gDaysInMonth[2] = 29
		}

		var gDayNo = 0
		for (i in 1 until gm) {
			gDayNo += gDaysInMonth[i]
		}
		gDayNo += gd

		var jDayNo = gDayNo - 79
		var jy = gy2 - 621

		if (jDayNo <= 0) {
			val prevGyLeap = ((gy2 - 1) % 4 == 0 && (gy2 - 1) % 100 != 0) || ((gy2 - 1) % 400 == 0)
			jDayNo += if (prevGyLeap) 366 else 365
			jy--
		}

		var jm = 1
		for (i in 1..12) {
			val days = if (i <= 6) 31 else if (i <= 11) 30 else {
				val r = (jy - 474) % 2820
				val leapCode = (r + 474 + 38) * 682 % 2816
				val isLeapJalali = leapCode < 682
				if (isLeapJalali) 30 else 29
			}
			if (jDayNo <= days) {
				jm = i
				break
			}
			jDayNo -= days
		}
		val jd = jDayNo

		return Triple(jy, jm, jd)
	}
}
