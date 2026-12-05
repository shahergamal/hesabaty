package com.hesabaty.app.sms

/** بيتعرف على البنك من اسم مرسل الرسالة */
object Banks {
    private val known: List<Pair<List<String>, String>> = listOf(
        listOf("alrajhi", "rajhi", "الراجحي") to "الراجحي",
        listOf("alahli", "ahlibank", "snb", "ncb", "الأهلي", "الاهلي") to "الأهلي",
        listOf("stcbank", "stcpay", "stc_bank") to "STC Bank",
        listOf("riyadbank", "riyad", "بنكالرياض") to "بنك الرياض",
        listOf("alinma", "inma", "الإنماء", "الانماء") to "الإنماء",
        listOf("albilad", "bilad", "البلاد") to "البلاد",
        listOf("sabb", "sab", "ساب") to "ساب",
        listOf("anb", "arabnational", "العربي") to "العربي الوطني",
        listOf("bsf", "fransi", "الفرنسي") to "الفرنسي",
        listOf("aljazira", "bankaljazira", "الجزيرة") to "الجزيرة",
        listOf("saib", "الاستثمار") to "الاستثمار",
        listOf("d360") to "D360",
        listOf("urpay") to "urpay",
        listOf("tiqmo") to "tiqmo"
    )

    private fun norm(s: String) = s.lowercase().replace(Regex("[\\s\\-_.]"), "")

    fun detect(sender: String, custom: Map<String, String>): String? {
        custom[sender.trim().lowercase()]?.let { return it }
        val s = norm(sender)
        if (s.isEmpty()) return null
        for ((keys, name) in known) {
            for (k in keys) {
                val nk = norm(k)
                // المفاتيح القصيرة لازم تطابق بداية الاسم عشان ما تلقطش أسماء تانية
                val hit = if (nk.length <= 4) (s == nk || s.startsWith(nk)) else s.contains(nk)
                if (hit) return name
            }
        }
        return null
    }

    val NAMES: List<String> get() = known.map { it.second }
}

object SmsParser {
    data class Parsed(
        val bank: String,
        val amount: Double,
        val isIncome: Boolean,
        val merchant: String,
        val balance: Double?,
        val card: String?,
        val internalHint: Boolean
    )

    private const val NUM = "([0-9][0-9,]*(?:\\.[0-9]+)?)"
    private const val CUR = "(?:SAR|SR|ر\\.?\\s?س\\.?|ريال)"
    private val I = RegexOption.IGNORE_CASE

    private val otpRe = Regex("(رمز|كود|OTP|One[- ]?Time|verification|التحقق|كلمة المرور|password|passcode|لا تشارك)", I)
    private val balanceRe = Regex(
        "(?:الرصيد|رصيد|Balance|Bal\\.?|Avl)\\s*(?:المتاح|المتوفر|الحالي|المتبقي|available)?\\s*[\\:：]?\\s*(?:$CUR)?\\s*$NUM\\s*(?:$CUR)?", I
    )
    private val amountRes = listOf(
        Regex("(?:مبلغ|المبلغ|بمبلغ|بقيمة|قيمة|بـ|Amount|Amt)[ \\t]*[\\:：]?[ \\t]*(?:$CUR)?[ \\t]*$NUM", I),
        Regex("$NUM[ \\t]*$CUR", I),
        Regex("$CUR[ \\t]*$NUM", I)
    )
    private val incomeRe = Regex("(إيداع|ايداع|أودع|اودع|واردة|وارد|راتب|استرداد|مسترد|استلام|Credit|Credited|Deposit|Received|Refund|Incoming|Salary)", I)
    private val expenseRe = Regex("(شراء|مشتريات|خصم|سحب|صادرة|صادر|دفع|سداد|مدفوعات|تحويل|حوالة|Purchase|Debit|Debited|Withdraw|POS|Payment|Paid|Outgoing|Transfer|Spent)", I)
    private val outRe = Regex("(صادرة|صادر|Outgoing|Debited|خصم)", I)
    private val merchantRe = Regex(
        "(?:لدى|عند|من|إلى|الى|للمستفيد|المستفيد|التاجر|at|from|to|Merchant|Beneficiary)\\s*[\\:：]\\s*([^\\n\\r;]{2,40})|(?:لدى|عند|\\bat)\\s+([^\\n\\r;]{2,40})", I
    )
    private val merchantCutRe = Regex("(بمبلغ|مبلغ|بقيمة|بتاريخ|في\\s*[\\:：]|\\son\\s|\\d{1,4}[/\\-:]\\d{1,2}|SAR|ر\\.س)", I)
    private val internalRe = Regex("(بين حساباتك|حساباتك الخاصة|own account|between your accounts)", I)
    private val cardRe = Regex("(?:بطاقة|البطاقة|card|مدى|ائتمانية)[^0-9\\n]{0,12}([0-9]{4})", I)

    fun normalizeDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            sb.append(
                when (c) {
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    '٫' -> '.'
                    '٬' -> ','
                    else -> c
                }
            )
        }
        return sb.toString()
    }

    private fun String.toMoney(): Double? = replace(",", "").toDoubleOrNull()

    fun parse(sender: String, body0: String, custom: Map<String, String>): Parsed? {
        val bank = Banks.detect(sender, custom) ?: return null
        val body = normalizeDigits(body0)
        if (otpRe.containsMatchIn(body)) return null

        val balMatch = balanceRe.find(body)
        val balance = balMatch?.groupValues?.get(1)?.toMoney()
        val rest = if (balMatch != null) body.removeRange(balMatch.range) else body

        var amount: Double? = null
        for (re in amountRes) {
            val v = re.find(rest)?.groupValues?.get(1)?.toMoney()
            if (v != null && v > 0) { amount = v; break }
        }
        if (amount == null) return null

        val inc = incomeRe.containsMatchIn(body)
        val exp = expenseRe.containsMatchIn(body)
        val isIncome = when {
            inc && !outRe.containsMatchIn(body) -> true
            exp -> false
            else -> return null
        }

        val m = merchantRe.find(body)
        var merchant = m?.let { it.groupValues[1].ifBlank { it.groupValues[2] } } ?: ""
        merchantCutRe.find(merchant)?.let { merchant = merchant.substring(0, it.range.first) }
        merchant = merchant.trim().trim(':', '-', '،', ',', '.', '*', ' ')
        if (merchant.count { it.isLetter() } < 2) merchant = ""
        if (merchant.isBlank()) {
            merchant = when {
                Regex("راتب|Salary", I).containsMatchIn(body) -> "راتب"
                isIncome -> "إيداع"
                Regex("سحب|Withdraw|ATM|صراف", I).containsMatchIn(body) -> "سحب نقدي"
                Regex("تحويل|حوالة|Transfer", I).containsMatchIn(body) -> "تحويل"
                Regex("سداد|فاتورة|bill", I).containsMatchIn(body) -> "سداد فاتورة"
                Regex("قسط|تمويل|installment", I).containsMatchIn(body) -> "قسط تمويل"
                else -> "عملية شراء"
            }
        }

        return Parsed(
            bank = bank,
            amount = amount,
            isIncome = isIncome,
            merchant = merchant.take(40),
            balance = balance,
            card = cardRe.find(body)?.groupValues?.get(1),
            internalHint = internalRe.containsMatchIn(body)
        )
    }
}
