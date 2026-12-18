package ir.sahebzaman.autoservice.test

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

const val WELCOME_TEXT =
    "مشتری عزیز، سرویس خودروی شما در اتوسرویس صاحب الزمان ثبت شد. از اعتماد شما سپاسگزاریم."
const val REMINDER_TEXT =
    "مشتری عزیز، زمان سرویس دوره‌ای خودروی شما نزدیک است. برای انجام سرویس به اتوسرویس صاحب الزمان مراجعه فرمایید."
const val TEST_TEXT = "این یک پیامک آزمایشی از اتوسرویس صاحب الزمان است."

fun toLatin(s: String): String {
    val sb = StringBuilder()
    for (ch in s) {
        if (ch in '۰'..'۹') sb.append('0' + (ch - '۰'))
        else if (ch in '٠'..'٩') sb.append('0' + (ch - '٠'))
        else sb.append(ch)
    }
    return sb.toString()
}

fun fa(s: String): String {
    val sb = StringBuilder()
    for (ch in s) {
        if (ch in '0'..'9') sb.append('۰' + (ch - '0')) else sb.append(ch)
    }
    return sb.toString()
}

fun gregorianToJalali(gy: Int, gm: Int, gd: Int): IntArray {
    val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
        ((gy2 + 399) / 400) + gd + gdm[gm - 1]
    var jy = -1595 + 33 * (days / 12053)
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
        jy += (days - 1) / 365
        days = (days - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (days < 186) {
        jm = 1 + days / 31
        jd = 1 + days % 31
    } else {
        jm = 7 + (days - 186) / 30
        jd = 1 + (days - 186) % 30
    }
    return intArrayOf(jy, jm, jd)
}

fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): IntArray {
    val jy2 = jy + 1595
    var days = -355668 + (365 * jy2) + (jy2 / 33) * 8 + (((jy2 % 33) + 3) / 4) + jd +
        (if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186)
    var gy = 400 * (days / 146097)
    days %= 146097
    if (days > 36524) {
        days--
        gy += 100 * (days / 36524)
        days %= 36524
        if (days >= 365) days++
    }
    gy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
        gy += (days - 1) / 365
        days = (days - 1) % 365
    }
    var gd = days + 1
    val leap = (gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0
    val sal = intArrayOf(0, 31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    var gm = 0
    while (gm < 13 && gd > sal[gm]) {
        gd -= sal[gm]
        gm++
    }
    return intArrayOf(gy, gm, gd)
}

fun shamsiOf(date: LocalDate): String {
    val j = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
    return String.format(Locale.US, "%04d/%02d/%02d", j[0], j[1], j[2])
}

fun todayShamsi(): String = shamsiOf(LocalDate.now())

fun shamsiAfterDays(n: Long): String = shamsiOf(LocalDate.now().plusDays(n))

fun normalizeDate(s: String): String? {
    val t = toLatin(s).trim()
    val m = Regex("^(\\d{4})/(\\d{1,2})/(\\d{1,2})$").matchEntire(t) ?: return null
    val y = m.groupValues[1].toInt()
    val mo = m.groupValues[2].toInt()
    val d = m.groupValues[3].toInt()
    if (mo < 1 || mo > 12 || d < 1 || d > 31) return null
    return String.format(Locale.US, "%04d/%02d/%02d", y, mo, d)
}

fun daysUntil(shamsi: String): Int? {
    val n = normalizeDate(shamsi) ?: return null
    val p = n.split("/")
    return try {
        val g = jalaliToGregorian(p[0].toInt(), p[1].toInt(), p[2].toInt())
        val target = LocalDate.of(g[0], g[1], g[2])
        ChronoUnit.DAYS.between(LocalDate.now(), target).toInt()
    } catch (e: Exception) {
        null
    }
}

fun money(v: Long): String {
    val s = String.format(Locale.US, "%,d", v).replace(",", "٬")
    return fa(s) + " تومان"
}

fun parseMoney(s: String): Long {
    val d = toLatin(s).filter { it in '0'..'9' }
    if (d.isEmpty()) return 0L
    return d.take(12).toLongOrNull() ?: 0L
}

fun digitsOnly(s: String): String = toLatin(s).filter { it in '0'..'9' }

/** متن پیامک اطلاع‌رسانی سرویس، از روی خدمات تیک‌خورده فاکتور */
fun buildServiceSms(inv: Invoice): String {
    val names = inv.items.filter { it.smsShow }.map { it.name }
    val sb = StringBuilder()
    if (inv.km.isNotEmpty()) {
        sb.append("سرویس خودروی شما در کیلومتر ").append(fa(inv.km)).append(" انجام شد.")
    } else {
        sb.append("سرویس خودروی شما انجام شد.")
    }
    if (names.isNotEmpty()) {
        sb.append("\nخدمات انجام‌شده: ").append(names.joinToString("، "))
    }
    if (inv.nextKm.isNotEmpty()) {
        sb.append("\nکیلومتر سرویس بعدی: ").append(fa(inv.nextKm))
    }
    sb.append("\nاتوسرویس صاحب الزمان ").append(fa("09130759970"))
    return sb.toString()
}

fun num(v: Long): String = fa(String.format(Locale.US, "%,d", v).replace(",", "٬"))
