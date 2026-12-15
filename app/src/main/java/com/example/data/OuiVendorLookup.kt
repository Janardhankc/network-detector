package com.example.data

object OuiVendorLookup {

    // Normalized 6-char uppercase hex prefix (no colons) -> Manufacturer
    private val prefixMap: Map<String, String> = mapOf(
        // Apple
        "000393" to "Apple", "000A95" to "Apple", "001451" to "Apple",
        "001CB3" to "Apple", "002500" to "Apple", "0026BB" to "Apple",
        "28CFE9" to "Apple", "3C0754" to "Apple", "40B395" to "Apple",
        "5855CA" to "Apple", "600308" to "Apple", "68AB1E" to "Apple",
        "7831C1" to "Apple", "843835" to "Apple", "8C8590" to "Apple",
        "A45E60" to "Apple", "ACBC32" to "Apple", "B8E856" to "Apple",
        "C82A14" to "Apple", "D023DB" to "Apple", "DC2B2A" to "Apple",
        "E0ACCB" to "Apple", "F01898" to "Apple", "F4F15A" to "Apple",
        // Samsung
        "0007AB" to "Samsung", "0012FB" to "Samsung", "0015B9" to "Samsung",
        "001DF6" to "Samsung", "0023D6" to "Samsung", "002637" to "Samsung",
        "14F42A" to "Samsung", "244B81" to "Samsung", "3423BA" to "Samsung",
        "5001BB" to "Samsung", "5C0A5B" to "Samsung", "78471D" to "Samsung",
        "8425DB" to "Samsung", "A0821F" to "Samsung", "BC1485" to "Samsung",
        "C0BD D1".replace(" ", "") to "Samsung", "D022BE" to "Samsung", "E458B8" to "Samsung",
        // Google
        "001A11" to "Google", "3C5AB4" to "Google", "546009" to "Google",
        "94EB2C" to "Google", "A47733" to "Google", "D86C63" to "Google",
        "F4F5D8" to "Google", "F88FCA" to "Google",
        // TP-Link
        "003192" to "TP-Link", "10FEED" to "TP-Link", "14CC20" to "TP-Link",
        "18A6F7" to "TP-Link", "1C3BF3" to "TP-Link", "30B5C2" to "TP-Link",
        "50C7BF" to "TP-Link", "54AF97" to "TP-Link", "60E327" to "TP-Link",
        "6466B3" to "TP-Link", "704F57" to "TP-Link", "90F652" to "TP-Link",
        "A42BB0" to "TP-Link", "B04E26" to "TP-Link", "C025E9" to "TP-Link",
        "C4E984" to "TP-Link", "D80D17" to "TP-Link", "E4C32A" to "TP-Link",
        "EC086B" to "TP-Link", "F4EC38" to "TP-Link",
        // Netgear
        "00095B" to "Netgear", "00146C" to "Netgear", "001E2A" to "Netgear",
        "0024B2" to "Netgear", "204E7F" to "Netgear", "28C68E" to "Netgear",
        "4494FC" to "Netgear", "6CB0CE" to "Netgear", "841B5E" to "Netgear",
        "9C3DCF" to "Netgear", "A021B7" to "Netgear", "C03F0E" to "Netgear",
        "E0469A" to "Netgear", "E4F4C6" to "Netgear",
        // ASUS
        "000EA6" to "ASUS", "0015F2" to "ASUS", "001FC6" to "ASUS",
        "049226" to "ASUS", "08606E" to "ASUS", "10BF48" to "ASUS",
        "14DDA9" to "ASUS", "2C56DC" to "ASUS", "38D547" to "ASUS",
        "50465D" to "ASUS", "6045CB" to "ASUS", "74D02B" to "ASUS",
        "AC9E17" to "ASUS", "B06EBF" to "ASUS", "D45D64" to "ASUS",
        // Cisco / Linksys
        "00000C" to "Cisco", "000625" to "Linksys", "001217" to "Linksys",
        "001839" to "Cisco-Linksys", "001A70" to "Cisco-Linksys", "00259C" to "Cisco-Linksys",
        "20AA4B" to "Linksys", "586D8F" to "Cisco-Linksys", "C05627" to "Belkin / Linksys",
        // D-Link
        "00055D" to "D-Link", "0015E9" to "D-Link", "001CF0" to "D-Link",
        "1C7EE5" to "D-Link", "28107B" to "D-Link", "340804" to "D-Link",
        "78542E" to "D-Link", "9094E4" to "D-Link", "B8A386" to "D-Link",
        "C8BE19" to "D-Link", "F07D68" to "D-Link",
        // Ubiquiti
        "00156D" to "Ubiquiti", "002722" to "Ubiquiti", "0418D6" to "Ubiquiti",
        "18E829" to "Ubiquiti", "24A43C" to "Ubiquiti", "44D9E7" to "Ubiquiti",
        "687251" to "Ubiquiti", "7483C2" to "Ubiquiti", "788A20" to "Ubiquiti",
        "802AA8" to "Ubiquiti", "B4FBE4" to "Ubiquiti", "DC9FDB" to "Ubiquiti",
        "F09FC2" to "Ubiquiti", "FC ECDA".replace(" ", "") to "Ubiquiti",
        // Intel
        "0002B3" to "Intel", "001302" to "Intel", "001500" to "Intel",
        "001B21" to "Intel", "001E64" to "Intel", "00215C" to "Intel",
        "3413E8" to "Intel", "4851B7" to "Intel", "5C514F" to "Intel",
        "6805CA" to "Intel", "7C5CF8" to "Intel", "8C8D28" to "Intel",
        "A0A8CD" to "Intel", "B46BF6" to "Intel", "D43D7E" to "Intel",
        "E4A471" to "Intel", "F81654" to "Intel",
        // Raspberry Pi
        "28CDC1" to "Raspberry Pi", "B827EB" to "Raspberry Pi", "D83ADD" to "Raspberry Pi",
        "DCA632" to "Raspberry Pi", "E45F01" to "Raspberry Pi",
        // Espressif (ESP32/ESP8266 IoT)
        "18FE34" to "Espressif IoT", "240AC4" to "Espressif IoT", "246F28" to "Espressif IoT",
        "30AEA4" to "Espressif IoT", "3C71BF" to "Espressif IoT", "40F520" to "Espressif IoT",
        "5CCF7F" to "Espressif IoT", "68C63A" to "Espressif IoT", "84CCA8" to "Espressif IoT",
        "A4CF12" to "Espressif IoT", "AC67B2" to "Espressif IoT", "BCFF4D" to "Espressif IoT",
        "C44F33" to "Espressif IoT", "CC50E3" to "Espressif IoT", "DC4F22" to "Espressif IoT",
        "ECFAB C".replace(" ", "") to "Espressif IoT",
        // Amazon / Echo / Fire TV
        "0C47C9" to "Amazon", "18742E" to "Amazon", "34D270" to "Amazon",
        "40B4CD" to "Amazon", "44650D" to "Amazon", "50DCE7" to "Amazon",
        "6837E9" to "Amazon", "74C246" to "Amazon", "84D6D0" to "Amazon",
        "A002DC" to "Amazon", "B47C9C" to "Amazon", "F0272D" to "Amazon",
        "FC65DE" to "Amazon",
        // Xiaomi
        "04CF8C" to "Xiaomi", "14F65A" to "Xiaomi", "286C07" to "Xiaomi",
        "34CE00" to "Xiaomi", "50642B" to "Xiaomi", "640980" to "Xiaomi",
        "7811DC" to "Xiaomi", "8CBEBE" to "Xiaomi", "9CFAF3" to "Xiaomi",
        "AC233F" to "Xiaomi", "D4970B" to "Xiaomi", "F8A45F" to "Xiaomi",
        // Printers
        "000048" to "Epson", "001B78" to "HP", "001E0B" to "HP", "0025B3" to "HP",
        "101F74" to "HP", "2C44FD" to "HP", "3CD92B" to "HP", "645106" to "HP",
        "001E8F" to "Canon", "180CAC" to "Canon", "001BA9" to "Brother", "30055C" to "Brother",
        // Media & Gaming
        "000D4B" to "Roku", "B0A737" to "Roku", "D83134" to "Roku",
        "000E58" to "Sonos", "48A6B8" to "Sonos", "5CAAFD" to "Sonos", "949F3E" to "Sonos",
        "001F3A" to "Sony", "00248D" to "Sony", "00D9D1" to "Sony", "F8461C" to "Sony",
        "001C62" to "LG", "00E091" to "LG", "10683F" to "LG", "58A2B5" to "LG",
        "001132" to "Synology", "0050F2" to "Microsoft", "281878" to "Microsoft",
        "6045BD" to "Microsoft", "7CED8D" to "Microsoft",
        // Huawei / ZTE / Nokia / Realtek / Qualcomm / Philips
        "001882" to "Huawei", "00259E" to "Huawei", "283152" to "Huawei",
        "001788" to "Philips Hue", "ECB5FA" to "Philips Hue",
        "00E04C" to "Realtek", "001422" to "Dell", "002170" to "Dell",
        "0017F2" to "Apple", "64200C" to "Apple", "90B21F" to "Apple",
        // OnePlus / Oppo / Realme / Vivo / Motorola / Lenovo
        "C0EEFB" to "OnePlus", "94652D" to "OnePlus", "A0B4A5" to "OnePlus",
        "64A2F9" to "OnePlus", "AC3743" to "OnePlus",
        "0004BD" to "Motorola", "0012C9" to "Motorola", "1430C6" to "Motorola",
        "3880DF" to "Motorola", "9068C3" to "Motorola",
        "0016D3" to "Oppo", "1C77F6" to "Oppo", "2C5BB8" to "Oppo",
        "7451BA" to "Oppo", "A45046" to "Oppo",
        "046273" to "Vivo", "28E31F" to "Vivo", "58D9D5" to "Vivo",
        "8C7967" to "Realme", "D07AB5" to "Realme",
        "0012FE" to "Lenovo", "0021CC" to "Lenovo", "507B9D" to "Lenovo",
        "606C66" to "Lenovo", "C85B76" to "Lenovo"
    )

    fun lookup(macAddress: String?): String? {
        if (macAddress.isNullOrBlank()) return null
        val cleaned = macAddress.uppercase().replace(":", "").replace("-", "").trim()
        if (cleaned.length < 6 || !cleaned.take(6).all { it in '0'..'9' || it in 'A'..'F' }) {
            return null
        }
        val firstOctet = cleaned.substring(0, 2).toIntOrNull(16)
        val prefix = cleaned.substring(0, 6)
        prefixMap[prefix]?.let { return it }

        // Locally administered bit (bit 1 of first octet) indicates randomized/private MAC
        if (firstOctet != null && (firstOctet and 0x02) != 0) {
            return "Private / Randomized MAC"
        }
        return null
    }
}
