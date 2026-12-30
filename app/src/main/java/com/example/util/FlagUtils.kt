package com.example.util

object FlagUtils {

    /**
     * Converts a 2-letter ISO country code to its Unicode flag emoji.
     */
    fun countryCodeToEmoji(countryCode: String?): String {
        if (countryCode.isNullOrBlank() || countryCode.length != 2) return "🌐"
        val upper = countryCode.uppercase()
        val firstChar = upper[0]
        val secondChar = upper[1]
        if (firstChar !in 'A'..'Z' || secondChar !in 'A'..'Z') return "🌐"

        val firstCodePoint = 0x1F1E6 + (firstChar - 'A')
        val secondCodePoint = 0x1F1E6 + (secondChar - 'A')
        return String(Character.toChars(firstCodePoint)) + String(Character.toChars(secondCodePoint))
    }

    /**
     * Mathematically extracts the 2-letter country code from ANY flag emoji in text.
     * Works for all 250+ countries in the world without any hardcoding!
     */
    fun extractCountryCodeFromEmoji(text: String): String? {
        if (text.isBlank()) return null
        val codePoints = text.codePoints().toArray()
        for (i in 0 until codePoints.size - 1) {
            val cp1 = codePoints[i]
            val cp2 = codePoints[i + 1]
            if (cp1 in 0x1F1E6..0x1F1FF && cp2 in 0x1F1E6..0x1F1FF) {
                val char1 = ('A'.code + (cp1 - 0x1F1E6)).toChar()
                val char2 = ('A'.code + (cp2 - 0x1F1E6)).toChar()
                val code = "$char1$char2".uppercase()
                if (code.length == 2 && code[0] in 'A'..'Z' && code[1] in 'A'..'Z') {
                    return code
                }
            }
        }
        return null
    }

    fun getCountryDisplayName(countryCode: String?, englishName: String? = null): String {
        val code = countryCode?.uppercase()?.trim().orEmpty()
        val directPersian = when (code) {
            "DE" -> "آلمان"
            "FI" -> "فنلاند"
            "NL" -> "هلند"
            "US" -> "آمریکا"
            "FR" -> "فرانسه"
            "GB", "UK" -> "انگلستان"
            "TR" -> "ترکیه"
            "IR" -> "ایران"
            "CA" -> "کانادا"
            "SG" -> "سنگاپور"
            "JP" -> "ژاپن"
            "AE" -> "امارات"
            "RU" -> "روسیه"
            "CH" -> "سوئیس"
            "SE" -> "سوئد"
            "PL" -> "لهستان"
            "IT" -> "ایتالیا"
            "ES" -> "اسپانیا"
            "AT" -> "اتریش"
            "AU" -> "استرالیا"
            "KR" -> "کره جنوبی"
            "HK" -> "هنگ کنگ"
            "TW" -> "تایوان"
            "IN" -> "هند"
            "NO" -> "نروژ"
            "DK" -> "دانمارک"
            "BE" -> "بلژیک"
            "RO" -> "رومانی"
            "UA" -> "اوکراین"
            "CZ" -> "جمهوری چک"
            "BR" -> "برزیل"
            "ZA" -> "آفریقای جنوبی"
            "GE" -> "گرجستان"
            "AM" -> "ارمنستان"
            "AZ" -> "آذربایجان"
            "KZ" -> "قزاقستان"
            "BG" -> "بلغارستان"
            "GR" -> "یونان"
            "PT" -> "پرتغال"
            "HU" -> "مجارستان"
            "IE" -> "ایرلند"
            "LT" -> "لیتوانی"
            "LV" -> "لتونی"
            "EE" -> "استونی"
            "LU" -> "لوکزامبورگ"
            "CY" -> "قبرس"
            "MY" -> "مالزی"
            "TH" -> "تایلند"
            "ID" -> "اندونزی"
            "NZ" -> "نیوزیلند"
            "IL" -> "اسرائیل"
            "MX" -> "مکزیک"
            "AR" -> "آرژانتین"
            "CL" -> "شیلی"
            "CO" -> "کلمبیا"
            "RS" -> "صربستان"
            "SK" -> "اسلواکی"
            "SI" -> "اسلوونی"
            "HR" -> "کرواسی"
            "MD" -> "مولداوی"
            "IS" -> "ایسلند"
            else -> null
        }

        if (directPersian != null) return directPersian
        if (!englishName.isNullOrBlank()) return englishName
        if (code.isNotBlank()) return code
        return "نامشخص"
    }
}

