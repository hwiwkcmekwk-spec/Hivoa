package com.example.network

/**
 * Accurate helper for identifying CDN / Anycast edges and unambiguous single-country subnets.
 * Multi-country cloud ranges (Vultr, Linode, DigitalOcean, Contabo) and duplicates are intentionally
 * excluded so live batch GeoIP (ip-api.com / ipwho.is / country.is) always determines the real flag.
 */
object OfflineGeoDatabase {

    /**
     * Returns true if the IP belongs to a global CDN / Anycast network where the edge IP
     * location does not necessarily represent the origin server's real country.
     */
    fun isCdnOrAnycast(ip: String): Boolean {
        val p = ip.trim().split(".")
        if (p.size != 4) return false
        val a = p[0].toIntOrNull() ?: return false
        val b = p[1].toIntOrNull() ?: return false
        return when {
            // Cloudflare Anycast IPv4 ranges
            a == 104 && b in 16..31 -> true
            a == 172 && b in 64..71 -> true
            a == 162 && b == 159 -> true
            a == 162 && b == 158 -> true
            a == 198 && b == 41 -> true
            a == 188 && b == 114 -> true
            a == 108 && b == 162 -> true
            a == 141 && b == 101 -> true
            a == 103 && b in listOf(21, 22, 31) -> true
            a == 190 && b == 93 -> true
            a == 197 && b == 234 -> true
            // Fastly Anycast core
            a == 151 && b == 101 -> true
            // Gcore / Akamai / AWS CloudFront common ranges (broad, only check clear Anycast)
            a == 199 && b == 232 -> true
            else -> false
        }
    }

    /**
     * Returns true for private, loopback, link-local, or reserved IPv4 addresses that
     * cannot be geolocated.
     */
    fun isPrivateOrReserved(ip: String): Boolean {
        val p = ip.trim().split(".")
        if (p.size != 4) return false
        val a = p[0].toIntOrNull() ?: return true
        val b = p[1].toIntOrNull() ?: return true
        return when {
            a == 0 || a == 10 || a == 127 -> true
            a == 100 && b in 64..127 -> true
            a == 169 && b == 254 -> true
            a == 172 && b in 16..31 -> true
            a == 192 && b == 168 -> true
            a >= 224 -> true
            else -> false
        }
    }

    /**
     * Conservative offline fallback containing ONLY well-known unambiguous single-country subnets.
     * Used strictly when all live GeoIP APIs are unreachable.
     */
    private val verifiedSubnets = mapOf(
        // Hetzner Germany (Falkenstein / Nuremberg) — verified DE
        "188.245" to "DE",
        "159.69" to "DE",
        "168.119" to "DE",
        "116.202" to "DE",
        "116.203" to "DE",
        "49.12" to "DE",
        "49.13" to "DE",
        "78.46" to "DE",
        "78.47" to "DE",
        "88.99" to "DE",
        "88.198" to "DE",
        "94.130" to "DE",
        "136.243" to "DE",
        "138.201" to "DE",
        "144.76" to "DE",
        "148.251" to "DE",
        "157.90" to "DE",
        "162.55" to "DE",
        "167.235" to "DE",
        "195.201" to "DE",
        "213.133" to "DE",
        "213.239" to "DE",
        "5.9" to "DE",
        "5.75" to "DE",
        "23.88" to "DE",
        "128.140" to "DE",
        // Hetzner Finland (Helsinki) — verified FI
        "65.21" to "FI",
        "65.108" to "FI",
        "65.109" to "FI",
        "95.216" to "FI",
        "95.217" to "FI",
        "135.181" to "FI",
        "37.27" to "FI",
        // Hetzner US — verified US
        "5.161" to "US",
        "5.78" to "US",
        "178.156" to "US",
        // OVH France core (Roubaix / Gravelines / Strasbourg)
        "51.15" to "FR",
        "51.38" to "FR",
        "51.75" to "FR",
        "51.91" to "FR",
        "54.36" to "FR",
        "54.37" to "FR",
        "54.38" to "FR",
        "141.94" to "FR",
        "141.95" to "FR",
        "151.80" to "FR",
        "164.132" to "FR",
        "176.31" to "FR",
        "178.32" to "FR",
        "178.33" to "FR",
        "188.165" to "FR",
        "193.70" to "FR",
        "195.154" to "FR",
        "212.83" to "FR",
        "212.129" to "FR",
        "213.186" to "FR",
        "213.251" to "FR",
        // Leaseweb / WorldStream / DO-AMS Netherlands core
        "188.166" to "NL",
        "194.36" to "NL",
        "185.107" to "NL",
        "185.183" to "NL",
        "185.220" to "NL",
        "85.17" to "NL",
        "94.75" to "NL",
        "95.211" to "NL",
        "178.21" to "NL",
        // Turkey verified core
        "185.93" to "TR",
        // Iran national / major ISPs
        "2.144" to "IR",
        "2.147" to "IR",
        "2.176" to "IR",
        "2.180" to "IR",
        "2.184" to "IR",
        "5.22" to "IR",
        "5.52" to "IR",
        "5.74" to "IR",
        "5.112" to "IR",
        "5.113" to "IR",
        "5.114" to "IR",
        "5.115" to "IR",
        "5.116" to "IR",
        "5.117" to "IR",
        "5.118" to "IR",
        "5.119" to "IR",
        "5.120" to "IR",
        "5.121" to "IR",
        "5.122" to "IR",
        "5.123" to "IR",
        "5.124" to "IR",
        "5.125" to "IR",
        "5.126" to "IR",
        "5.127" to "IR",
        "5.160" to "IR",
        "5.200" to "IR",
        "5.201" to "IR",
        "5.202" to "IR",
        "5.208" to "IR",
        "5.209" to "IR",
        "5.210" to "IR",
        "5.211" to "IR",
        "5.212" to "IR",
        "5.213" to "IR",
        "5.214" to "IR",
        "5.215" to "IR",
        "5.216" to "IR",
        "5.217" to "IR",
        "5.218" to "IR",
        "5.219" to "IR",
        "5.232" to "IR",
        "5.233" to "IR",
        "5.234" to "IR",
        "5.235" to "IR",
        "5.236" to "IR",
        "5.237" to "IR",
        "5.238" to "IR",
        "5.239" to "IR",
        "37.98" to "IR",
        "37.137" to "IR",
        "37.152" to "IR",
        "37.202" to "IR",
        "37.254" to "IR",
        "37.255" to "IR",
        "78.38" to "IR",
        "78.39" to "IR",
        "79.127" to "IR",
        "80.191" to "IR",
        "81.91" to "IR",
        "82.99" to "IR",
        "83.120" to "IR",
        "85.15" to "IR",
        "85.185" to "IR",
        "86.55" to "IR",
        "86.57" to "IR",
        "87.107" to "IR",
        "89.165" to "IR",
        "91.98" to "IR",
        "91.99" to "IR",
        "92.242" to "IR",
        "93.110" to "IR",
        "93.113" to "IR",
        "93.118" to "IR",
        "94.182" to "IR",
        "94.183" to "IR",
        "94.184" to "IR",
        "109.122" to "IR",
        "109.125" to "IR",
        "109.162" to "IR",
        "130.185" to "IR",
        "151.232" to "IR",
        "151.233" to "IR",
        "151.234" to "IR",
        "151.235" to "IR",
        "151.236" to "IR",
        "151.237" to "IR",
        "151.238" to "IR",
        "151.239" to "IR",
        "151.240" to "IR",
        "151.241" to "IR",
        "151.242" to "IR",
        "151.243" to "IR",
        "151.244" to "IR",
        "151.245" to "IR",
        "151.246" to "IR",
        "151.247" to "IR",
        "164.138" to "IR",
        "164.215" to "IR",
        "178.131" to "IR",
        "185.8" to "IR",
        "185.53" to "IR",
        "185.88" to "IR",
        "185.105" to "IR",
        "185.110" to "IR",
        "185.126" to "IR",
        "185.141" to "IR",
        "185.143" to "IR",
        "185.147" to "IR",
        "185.173" to "IR",
        "185.204" to "IR",
        "185.208" to "IR",
        "185.235" to "IR",
        "188.121" to "IR",
        "188.136" to "IR",
        "188.158" to "IR",
        "188.159" to "IR",
        "188.208" to "IR",
        "188.209" to "IR",
        "188.210" to "IR",
        "188.211" to "IR",
        "188.212" to "IR",
        "188.213" to "IR",
        "188.214" to "IR",
        "188.215" to "IR",
        "188.253" to "IR",
        "194.225" to "IR",
        "213.176" to "IR",
        "213.207" to "IR",
        "213.217" to "IR",
        "213.233" to "IR",
        "217.218" to "IR",
        "217.219" to "IR"
    )

    fun lookupSubnetCountry(ip: String): String? {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return null
        val prefix = "${parts[0]}.${parts[1]}"
        return verifiedSubnets[prefix]
    }
}
