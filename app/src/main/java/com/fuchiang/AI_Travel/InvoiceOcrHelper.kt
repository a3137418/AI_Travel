package com.fuchiang.AI_Travel

/**
 * 離線 OCR 文字解析工具
 * 將 ML Kit 辨識出的原始文字，透過規則與正則表達式解析成結構化的 InvoiceResult
 *
 * 設計原則：寧可留空讓使用者手動填入，也不猜錯。
 */
object InvoiceOcrHelper {

    // ===== 公開入口 =====

    fun parseInvoiceText(rawText: String): InvoiceResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val currency = detectCurrency(rawText)
        return InvoiceResult(
            storeName   = extractStoreName(lines),
            date        = extractDate(lines),
            totalAmount = extractTotal(lines),
            currency    = currency,
            items       = extractItems(lines),
            taxAmount   = extractTax(lines)
        )
    }

    // ===== 幣別偵測 =====

    fun detectCurrency(text: String): String = when {
        text.contains(Regex("""NT\$|NT＄|NTD|台幣|臺幣|新台幣"""))             -> "TWD"
        text.contains(Regex("""€|EUR"""))                                       -> "EUR"
        text.contains(Regex("""₩|KRW|원"""))                                    -> "KRW"
        text.contains(Regex("""人民幣|CNY|RMB"""))                               -> "CNY"
        text.contains(Regex("""¥|円|圓|JPY|日幣|日元|日圓|税込|レシート|様""")) -> "JPY"
        text.contains(Regex("""\$"""))                                          -> "USD"
        else                                                                    -> "TWD"
    }

    // ===== 日期解析 =====

    private data class DatePattern(
        val regex: Regex,
        val calType: String,
        val order: String
    )

    private val DATE_PATTERNS = listOf(
        // yyyy/MM/dd 或 yyyy-MM-dd 或 yyyy.MM.dd
        DatePattern(Regex("""(\d{4})[/\-\.](\d{1,2})[/\-\.](\d{1,2})"""), "gregorian", "ymd"),
        // yyyy年MM月dd日
        DatePattern(Regex("""(\d{4})年(\d{1,2})月(\d{1,2})日"""),          "gregorian", "ymd"),
        // 民國 YYY年MM月dd日
        DatePattern(Regex("""民國\s*(\d{2,3})\s*年\s*(\d{1,2})\s*月\s*(\d{1,2})\s*日"""), "roc", "ymd"),
        // MM/dd/yyyy（美式）
        DatePattern(Regex("""(\d{1,2})/(\d{1,2})/(\d{4})"""),              "gregorian", "mdy"),
        // yyyyMMdd（緊湊，最後才試）
        DatePattern(Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})(?!\d)"""),       "gregorian", "ymd"),
    )

    private fun extractDate(lines: List<String>): String {
        val joined = lines.joinToString(" ")
        for (dp in DATE_PATTERNS) {
            val m = dp.regex.find(joined) ?: continue
            try {
                val g1 = m.groupValues[1]; val g2 = m.groupValues[2]; val g3 = m.groupValues[3]
                val (year, month, day) = when {
                    dp.calType == "roc" -> Triple(g1.toInt() + 1911, g2.toInt(), g3.toInt())
                    dp.order == "mdy"   -> Triple(g3.toInt(), g1.toInt(), g2.toInt())
                    else                -> Triple(g1.toInt(), g2.toInt(), g3.toInt())
                }
                if (year in 2000..2099 && month in 1..12 && day in 1..31) {
                    return "%04d/%02d/%02d".format(year, month, day)
                }
            } catch (_: Exception) { continue }
        }
        return ""
    }

    // ===== 總金額解析 =====
    // 原則：只在找到明確合計關鍵字時才填入，否則留空讓使用者手動填

    private val TOTAL_KEYWORDS = listOf(
        "合計", "總計", "合 計", "合　計",
        "total", "TOTAL", "Total", "Grand Total", "Amount Due",
        "お会計", "應收", "實收", "應付",
        "合計金額", "請款金額", "消費金額", "應繳金額",
        "應付金額", "收費", "費用合計"
    )

    private fun extractTotal(lines: List<String>): Double {
        for (line in lines) {
            if (TOTAL_KEYWORDS.any { line.contains(it, ignoreCase = true) }) {
                // 取該行最大的純數字（排除統編、電話等 8 位數以上的長整數）
                val candidates = Regex("""[\d,]+\.?\d*""")
                    .findAll(line)
                    .mapNotNull { it.value.replace(",", "").toDoubleOrNull() }
                    .filter { it in 1.0..99999.0 }   // 合理金額範圍
                    .toList()
                candidates.maxOrNull()?.let { return it }
            }
        }
        // ⚠️ 不做「最大數字」退路，避免把統編/電話誤認為金額，留空讓使用者填
        return 0.0
    }

    // ===== 稅額解析 =====

    private val TAX_KEYWORDS = listOf(
        "稅額", "稅", "TAX", "Tax", "税", "消費税", "内税", "外税", "tax", "税額"
    )

    private fun extractTax(lines: List<String>): Double {
        for (line in lines) {
            if (TAX_KEYWORDS.any { line.contains(it, ignoreCase = true) } &&
                !TOTAL_KEYWORDS.any { line.contains(it, ignoreCase = true) }) {
                val candidates = Regex("""[\d,]+\.?\d*""")
                    .findAll(line)
                    .mapNotNull { it.value.replace(",", "").toDoubleOrNull() }
                    .filter { it in 1.0..9999.0 }
                    .toList()
                candidates.maxOrNull()?.let { return it }
            }
        }
        return 0.0
    }

    // ===== 商店名稱解析 =====

    private val STORE_SKIP_PATTERNS = listOf(
        Regex("""^\d+$"""),
        Regex("""^[\d\s\-\+\(\)\#\.\/：:]+$"""),
        Regex("""統一編號|電話|TEL|FAX|地址|ADD|統編|發票|No\.|NO\.|編號""",
            RegexOption.IGNORE_CASE),
    )
    // 日期型態的行也跳過
    private val DATE_LINE_PATTERN = Regex("""\d{4}[/\-\.年]\d{1,2}""")

    private fun extractStoreName(lines: List<String>): String {
        for (line in lines.take(5)) {  // 只看前 5 行
            if (line.length < 2) continue
            if (STORE_SKIP_PATTERNS.any { it.containsMatchIn(line) }) continue
            if (DATE_LINE_PATTERN.containsMatchIn(line)) continue
            // 必須以文字（非數字）開頭
            if (line.trimStart().firstOrNull()?.isDigit() == true) continue
            // 必須含有至少一個字母或 CJK 文字
            if (!line.any { it.isLetter() }) continue
            return line.take(40)
        }
        return ""
    }

    // ===== 品項列表解析 =====

    private val ITEM_SKIP_KEYWORDS = listOf(
        "合計", "總計", "total", "小計", "稅", "TAX",
        "找零", "change", "電話", "地址", "統一", "發票",
        "謝謝", "歡迎", "お会計", "消費税", "お釣り", "ありがとう",
        "應收", "實收", "收據", "發票", "門市", "服務費"
    )

    // 品名 x數量 單價
    private val ITEM_WITH_QTY = Regex("""^([^\d].{1,24}?)\s*[xX×\*＊]\s*(\d+)\s+(\d[\d,]*\.?\d*)$""")
    // 品名（不以數字開頭）+ 空白 + 價格（數字結尾）
    private val ITEM_SIMPLE   = Regex("""^([^\d].{1,24}?)\s+(\d[\d,]*\.?\d*)$""")

    private fun extractItems(lines: List<String>): List<InvoiceItem> {
        val items = mutableListOf<InvoiceItem>()
        for (line in lines) {
            if (ITEM_SKIP_KEYWORDS.any { line.contains(it, ignoreCase = true) }) continue
            if (line.length < 3) continue
            if (DATE_LINE_PATTERN.containsMatchIn(line)) continue  // 跳過含日期的行

            val trimmed = line.trim()

            val qm = ITEM_WITH_QTY.find(trimmed)
            if (qm != null) {
                val name  = qm.groupValues[1].trim()
                val qty   = qm.groupValues[2].toIntOrNull() ?: 1
                val price = qm.groupValues[3].replace(",", "").toDoubleOrNull() ?: 0.0
                if (isValidItemName(name) && price > 0) {
                    items += InvoiceItem(name, price, qty); continue
                }
            }

            val sm = ITEM_SIMPLE.find(trimmed)
            if (sm != null) {
                val name  = sm.groupValues[1].trim()
                val price = sm.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0
                if (isValidItemName(name) && price in 1.0..99999.0) {
                    items += InvoiceItem(name, price, 1)
                }
            }
        }
        return items.take(20)
    }

    /**
     * 判斷字串是否像一個合理的品項名稱：
     * - 長度 2~25
     * - 含至少一個字母（CJK 或英文）
     * - 不是純數字/符號
     */
    private fun isValidItemName(name: String): Boolean {
        if (name.length < 2 || name.length > 25) return false
        if (!name.any { it.isLetter() }) return false
        return true
    }

    // ===== 公開輔助：根據商店名稱/品項猜測費用分類 =====

    fun guessCategory(storeName: String, items: List<InvoiceItem>): String {
        val text = (storeName + " " + items.joinToString(" ") { it.name }).lowercase()
        return when {
            text.contains(Regex("餐|食|咖啡|飲|料|廚|拉麵|壽司|燒肉|炒|鍋|cafe|restaurant|food|sushi|ramen|bbq")) -> "餐飲"
            text.contains(Regex("交通|捷運|計程|巴士|電車|鐵|ferry|metro|taxi|bus|train|transport|mrt")) -> "交通"
            text.contains(Regex("飯店|旅館|hotel|hostel|民宿|住宿|inn|resort")) -> "住宿"
            text.contains(Regex("超市|便利|百貨|購物|shop|mart|store|mall|買|family|seven|ok")) -> "購物"
            text.contains(Regex("景點|博物|門票|park|museum|ticket|觀光|attraction")) -> "景點"
            else -> "其他"
        }
    }

    // ===== 公開輔助：格式化金額（移除不必要小數）=====

    fun formatAmount(amount: Double): String =
        if (amount == amount.toLong().toDouble()) amount.toLong().toString()
        else "%.2f".format(amount)
}
