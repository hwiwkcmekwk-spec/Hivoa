package com.example.util

import androidx.compose.ui.graphics.Color
import com.example.model.IpLocationInfo

data class OperatorDisplayInfo(
    val persianName: String,
    val brandName: String,
    val isIranianOperator: Boolean,
    val isVpnActive: Boolean,
    val operatorColor: Color,
    val guidanceText: String,
    val tipForOperator: String
)

object OperatorUtils {

    fun parseOperator(ipInfo: IpLocationInfo?): OperatorDisplayInfo {
        if (ipInfo == null) {
            return OperatorDisplayInfo(
                persianName = "در حال شناسایی اینترنت شما...",
                brandName = "در حال بررسی",
                isIranianOperator = false,
                isVpnActive = false,
                operatorColor = Color(0xFF00E5FF),
                guidanceText = "لطفاً چند لحظه صبر کنید تا وضعیت شبکه مشخص شود.",
                tipForOperator = "کانفیگ‌های زیر بدون نیاز به فیلترشکن آماده استفاده هستند."
            )
        }

        val ispLower = ipInfo.isp.lowercase()
        val countryLower = ipInfo.countryName.lowercase()
        val countryCode = ipInfo.countryCode.uppercase()

        val isIran = countryCode == "IR" || countryLower.contains("iran") ||
                ispLower.contains("iran") || ispLower.contains("mtn") ||
                ispLower.contains("mci") || ispLower.contains("telecommunication") ||
                ispLower.contains("shatel") || ispLower.contains("asiatech") ||
                ispLower.contains("rightel") || ispLower.contains("mobinnet")

        if (!isIran) {
            // User is on VPN or outside Iran
            return OperatorDisplayInfo(
                persianName = "فیلترشکن روشن است (${ipInfo.countryName} ${ipInfo.flagEmoji})",
                brandName = ipInfo.isp.ifBlank { "سرور خارجی" },
                isIranianOperator = false,
                isVpnActive = true,
                operatorColor = Color(0xFF00E676), // Green
                guidanceText = "شما به فیلترشکن خارجی متصل هستید و اینترنت شما آزاد است.",
                tipForOperator = "در این حالت می‌توانید تمام کانفیگ‌های بین‌المللی را به روزرسانی و تست کنید."
            )
        }

        // Inside Iran - Detect specific ISP
        return when {
            ispLower.contains("irancell") || ispLower.contains("mtn") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت ایرانسل (MTN Irancell)",
                    brandName = "ایرانسل",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFFFFD600), // Irancell Yellow
                    guidanceText = "فیلترشکن شما خاموش است و با سیم‌کارت ایرانسل متصل هستید.",
                    tipForOperator = "برای ایرانسل، کانفیگ‌های با پورت ۴۴۳ و کلادفلر (VLESS و Trojan) بالاترین سرعت را دارند."
                )
            }
            ispLower.contains("mci") || ispLower.contains("mobile communication") || ispLower.contains("hamrah") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت همراه اول (MCI)",
                    brandName = "همراه اول",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFF00B0FF), // MCI Cyan/Blue
                    guidanceText = "فیلترشکن شما خاموش است و با سیم‌کارت همراه اول متصل هستید.",
                    tipForOperator = "کانفیگ‌های Reality و پروتکل‌های VLESS بهترین پایداری را روی همراه اول دارند."
                )
            }
            ispLower.contains("rightel") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت رایتل (Rightel)",
                    brandName = "رایتل",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFF9C27B0), // Purple
                    guidanceText = "فیلترشکن شما خاموش است و با اینترنت رایتل متصل هستید.",
                    tipForOperator = "کانفیگ‌های Hysteria2 و Shadowsocks عملکرد بسیار روانی روی رایتل دارند."
                )
            }
            ispLower.contains("shatel") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت شاتل (Shatel)",
                    brandName = "شاتل",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFF00E5FF),
                    guidanceText = "فیلترشکن خاموش است - متصل به ADSL/فیبر شاتل",
                    tipForOperator = "پروتکل‌های WebSocket و TLS روی شاتل پایداری بالایی دارند."
                )
            }
            ispLower.contains("asiatech") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت آسیاتک (Asiatech)",
                    brandName = "آسیاتک",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFFFF9100),
                    guidanceText = "فیلترشکن خاموش است - متصل به اینترنت آسیاتک",
                    tipForOperator = "تمام کانفیگ‌های لیست پایین برای آسیاتک تست‌شده و فعال هستند."
                )
            }
            ispLower.contains("telecommunication") || ispLower.contains("tci") || ispLower.contains("mokhaberat") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت مخابرات ایران (TCI)",
                    brandName = "مخابرات",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFF2979FF),
                    guidanceText = "فیلترشکن خاموش است - متصل به اینترنت مخابرات",
                    tipForOperator = "کانفیگ‌های با پورت‌های استاندارد HTTPS (443) توصیه می‌شوند."
                )
            }
            ispLower.contains("mobinnet") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت مبین‌نت (Mobinnet)",
                    brandName = "مبین‌نت",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFFFFAB00),
                    guidanceText = "فیلترشکن خاموش است - متصل به TD-LTE مبین‌نت",
                    tipForOperator = "کانفیگ‌های کلادفلر برای مبین‌نت بسیار پرسرعت هستند."
                )
            }
            ispLower.contains("hiweb") || ispLower.contains("dadeh gostar") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت های‌وب (HiWeb)",
                    brandName = "های‌وب",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFFFF5252),
                    guidanceText = "فیلترشکن خاموش است - متصل به های‌وب",
                    tipForOperator = "کانفیگ‌های Shadowsocks و VLESS مناسب هستند."
                )
            }
            ispLower.contains("zitel") -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت زیتل (Zitel)",
                    brandName = "زیتل",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFF00E676),
                    guidanceText = "فیلترشکن خاموش است - متصل به اینترنت زیتل",
                    tipForOperator = "کانفیگ‌های زیر با اینترنت زیتل هماهنگ هستند."
                )
            }
            else -> {
                OperatorDisplayInfo(
                    persianName = "اینترنت ملی ایران (${ipInfo.isp.ifBlank { "اپراتور داخلی" }})",
                    brandName = "اینترنت ایران",
                    isIranianOperator = true,
                    isVpnActive = false,
                    operatorColor = Color(0xFFFFD600),
                    guidanceText = "فیلترشکن شما خاموش است. دسترسی به سایت‌های خارجی فیلتر است.",
                    tipForOperator = "یکی از کانفیگ‌های زیر را کپی کرده و به v2rayNG متصل کنید تا اینترنت آزاد شود."
                )
            }
        }
    }
}
