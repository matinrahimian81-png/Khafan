package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.util.Calendar

fun String.toPersianDigits(): String {
    val persian = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return buildString(length) {
        for (ch in this@toPersianDigits) {
            if (ch in '0'..'9') append(persian[ch - '0']) else append(ch)
        }
    }
}

fun Int.toPersianDigits(): String = toString().toPersianDigits()

object JalaliDateHelper {
    private val monthNames = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )
    private val weekDayNames = arrayOf(
        "", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه"
    )

    fun todayFullFa(): String {
        val cal = Calendar.getInstance()
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val weekday = weekDayNames.getOrElse(cal.get(Calendar.DAY_OF_WEEK)) { "" }
        val month = monthNames.getOrElse(jm - 1) { "" }
        return "$weekday ${jd.toPersianDigits()} $month ${jy.toPersianDigits()}"
    }

    fun todayShortFa(): String {
        val cal = Calendar.getInstance()
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val mm = jm.toString().padStart(2, '0')
        val dd = jd.toString().padStart(2, '0')
        return "$jy/$mm/$dd".toPersianDigits()
    }

    private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + if (days < 186) (days % 31) else ((days - 186) % 30)
        return Triple(jy, jm, jd)
    }
}

fun dialPhone(context: Context, phone: String) {
    val cleaned = phone.trim().replace(" ", "")
    if (cleaned.isEmpty()) return
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "برنامه تماس در دسترس نیست", Toast.LENGTH_SHORT).show()
    }
}

fun sendSms(context: Context, phone: String, body: String = "") {
    val cleaned = phone.trim().replace(" ", "")
    if (cleaned.isEmpty()) return
    try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
            if (body.isNotEmpty()) putExtra("sms_body", body)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "برنامه پیامک در دسترس نیست", Toast.LENGTH_SHORT).show()
    }
}

fun shareText(context: Context, title: String, text: String) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "امکان اشتراک‌گذاری وجود ندارد", Toast.LENGTH_SHORT).show()
    }
}

fun initialsOf(fullName: String): String {
    val parts = fullName.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "ب"
        parts.size == 1 -> parts[0].take(1)
        else -> "${parts.first().take(1)} ${parts.last().take(1)}"
    }
}
