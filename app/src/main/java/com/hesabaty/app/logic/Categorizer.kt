package com.hesabaty.app.logic

object Categorizer {
    private val MERCHANT_KEYWORDS: Map<String, List<String>> = mapOf(
        "مطاعم" to listOf(
            "hunger", "هنقر", "jahez", "جاهز", "mrsool", "مرسول", "toyou", "chefz", "ذا شفز", "keeta", "كيتا",
            "mcdonald", "ماكدونالدز", "kfc", "albaik", "البيك", "starbucks", "ستاربكس", "cafe", "كافيه",
            "coffee", "كوفي", "restaurant", "مطعم", "burger", "برجر", "pizza", "بيتزا", "shawarma", "شاورما",
            "dunkin", "barns", "بارنز", "kudu", "كودو", "herfy", "هرفي", "tim hortons", "dr.cafe", "half million"
        ),
        "سوبرماركت" to listOf(
            "panda", "بنده", "danube", "الدانوب", "tamimi", "التميمي", "othaim", "العثيم", "carrefour",
            "كارفور", "lulu", "لولو", "nesto", "نستو", "farm", "المزرعة", "nana", "نعناع", "supermarket",
            "سوبرماركت", "market", "ماركت", "بقالة", "hypermarket", "هايبر"
        ),
        "مواصلات" to listOf(
            "uber", "أوبر", "اوبر", "careem", "كريم", "sasco", "ساسكو", "aldrees", "الدريس", "petromin",
            "بترومين", "naft", "نفط", "fuel", "وقود", "petrol", "محطة", "station", "jeeny", "جيني",
            "parking", "مواقف", "bolt", "بولت", "saptco", "سابتكو", "flynas", "طيران", "saudia", "السعودية للطيران"
        ),
        "تسوق" to listOf(
            "noon", "نون", "amazon", "أمازون", "امازون", "shein", "شي ان", "namshi", "نمشي", "extra",
            "اكسترا", "jarir", "جرير", "ikea", "ايكيا", "centrepoint", "سنتربوينت", "h&m", "zara", "زارا",
            "mall", "مول", "aliexpress", "trendyol", "ترينديول", "max fashion", "redtag", "ريدتاغ"
        ),
        "فواتير" to listOf(
            "stc", "mobily", "موبايلي", "zain", "زين", "الكهرباء", "electricity", "المياه", "nwc",
            "sadad", "سداد", "فاتورة", "bill", "salam", "سلام"
        ),
        "اشتراكات" to listOf(
            "netflix", "نتفلكس", "shahid", "شاهد", "spotify", "سبوتيفاي", "apple.com", "itunes",
            "google", "youtube", "osn", "starzplay", "anghami", "أنغامي", "chatgpt", "openai",
            "anthropic", "claude", "disney", "microsoft", "adobe", "canva"
        ),
        "صحة" to listOf(
            "pharmacy", "صيدلية", "صيدليات", "nahdi", "النهدي", "aldawaa", "الدواء", "hospital",
            "مستشفى", "clinic", "عيادة", "عيادات", "medical", "طبي", "dental", "أسنان"
        ),
        "تعليم" to listOf(
            "school", "مدرسة", "مدارس", "university", "جامعة", "udemy", "coursera", "academy",
            "أكاديمية", "اكاديمية", "training", "تدريب", "معهد"
        ),
        "ترفيه" to listOf(
            "cinema", "سينما", "vox", "muvi", "موفي", "amc", "playstation", "steam", "boulevard",
            "بوليفارد", "webook", "ويبوك", "gym", "جيم", "fitness"
        ),
        "سحب نقدي" to listOf("سحب نقدي", "atm", "صراف"),
        "سكن" to listOf("إيجار", "ايجار", "ejar", "rent", "عقار")
    )

    fun merchantKey(m: String): String =
        m.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "").take(30)

    fun categorize(merchant: String, isIncome: Boolean, rules: Map<String, String>): String? {
        if (isIncome) return INCOME
        val key = merchantKey(merchant)
        if (key.isNotEmpty()) rules[key]?.let { return it }
        val text = merchant.lowercase()
        for ((cat, kws) in MERCHANT_KEYWORDS) {
            if (kws.any { text.contains(it) }) return cat
        }
        return null
    }
}
