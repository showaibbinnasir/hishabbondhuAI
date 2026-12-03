package com.example.ai

import kotlin.math.floor

import com.example.data.model.TransactionType
import com.example.platform.normalizeNfc

data class ExtractedTransactionDraft(
    val type: TransactionType,
    val amount: Double,
    val costOfGoodsSold: Double = 0.0,
    val paidAmount: Double = amount,
    val productName: String = "",
    val quantity: Int = 1,
    val customerOrSupplierName: String = "",
    val category: String = "সাধারণ",
    val paymentMethod: String = "নগদ (Cash)",
    val description: String = "",
    val confidence: Float = 0.95f,
    val notes: String = "",
    val needsClarification: Boolean = false,
    val clarificationPrompt: String? = null
)

/**
 * Rule-based parser for spoken/typed bookkeeping sentences in **Bangla and English**
 * (and a mix of both, e.g. "রহিম ভাই 500 taka paid by bKash").
 *
 * Works on whole words (tokens), never on raw substrings, so that e.g. "দিল" (they gave)
 * is not found inside "দিলাম" (I gave), "চা" (tea) is not found inside "চাবি", the number
 * "আট" is not found inside "আটা" (flour), and "ad" is not found inside "advance".
 *
 * English examples it understands:
 *   "Sold 3 shirts to Rahim for 1500 taka"           → SALE, qty 3, 1500
 *   "Sold 2 panjabi at 1200 each, paid 1000, rest due" → SALE, 2400, paid 1000, due
 *   "Karim bhai paid 2000 due by bKash"                → CUSTOMER_PAYMENT
 *   "Received 1500 from Rahim"                         → CUSTOMER_PAYMENT
 *   "Paid supplier Jamal 5000"                         → SUPPLIER_PAYMENT
 *   "Bought 20 shirts for 8000"                        → PURCHASE
 *   "Spent 200 taka on tea" / "Shop rent fifteen thousand" → EXPENSE
 *
 * Category and product names are always returned in Bangla (the app's canonical values),
 * whatever language was spoken, so ledger reports stay consistent.
 */
object BanglaVoiceParser {

    const val METHOD_CASH = "নগদ (Cash)"
    const val METHOD_BKASH = "বিকাশ (bKash)"
    const val METHOD_NAGAD = "নগদ ওয়ালেট (Nagad)"
    const val METHOD_ROCKET = "রকেট (Rocket)"
    const val METHOD_CARD = "কার্ড (Card)"
    const val METHOD_BANK = "ব্যাংক (Bank)"
    const val METHOD_DUE = "বাকি (Credit/Due)"

    // ---------------------------------------------------------------- vocabulary

    /** Money we paid out (first person): "I gave / I paid". */
    private val outgoingVerbs = setOf(
        "দিলাম", "দিয়েছি", "দিয়েছি", "দিছি", "দিচ্ছি", "দিয়ে", "দেই", "দিলাম।",
        "পরিশোধ", "শোধ", "মিটিয়েছি", "মিটালাম", "মেটালাম", "পাঠালাম", "পাঠিয়েছি", "পাঠিয়েছি",
        "spent", "spend"
    )

    /** Money someone paid us (third person) or we received. */
    private val incomingVerbs = setOf(
        "দিল", "দিলো", "দিলেন", "দিয়েছে", "দিয়েছে", "দিয়েছেন", "দিয়েছেন", "দিছে", "দিসে",
        "পেলাম", "পেয়েছি", "পেয়েছি", "পাইলাম", "পাইছি", "পেলাম।", "আদায়", "আদায়", "আসলো", "এসেছে",
        "received", "receive", "recieved", "got", "collected", "collect"
    )

    /**
     * English "pay" verbs have no first/third person form ("I paid" vs "Rahim paid"),
     * so their direction is decided from the word before them — see [englishPayDirection].
     */
    private val englishPayVerbs = setOf(
        "paid", "pay", "pays", "paying", "gave", "give", "sent", "send", "transferred",
        "cleared", "settled", "deposited"
    )
    private val firstPerson = setOf("i", "we", "i've", "ive", "we've", "i'm", "me")
    private val thirdPerson = setOf("he", "she", "they", "customer", "client", "buyer", "someone")

    private val dueWords = setOf(
        "বাকি", "বাকির", "বকেয়া", "বকেয়া", "বকেয়ার", "বকেয়ার", "পাওনা", "পাওনার",
        "due", "dues", "baki", "owed", "owes", "outstanding"
    )
    private val payableWords = setOf("দেনা", "দেনার", "payable")
    private val creditWords = setOf("বাকিতে", "বাকি", "ধারে", "ধার", "credit", "due", "baki")
    private val supplierWords = listOf(
        "সাপ্লায়ার", "সাপ্লাইয়ার", "সাপ্লায়ার", "মহাজন", "পাইকার",
        "supplier", "wholesaler", "vendor", "distributor", "mohajon"
    )

    private val saleWords = setOf(
        "বিক্রি", "বিক্রয়", "বিক্রয়", "বেচলাম", "বেচেছি", "বেচা", "সেল",
        "sold", "sale", "sales", "sell", "selling", "অর্ডার", "order"
    )
    private val purchaseWords = setOf(
        "কিনলাম", "কিনেছি", "কিনছি", "কিনে", "কেনা", "ক্রয়", "ক্রয়", "আনলাম", "এনেছি",
        "purchase", "purchased", "bought", "buy", "restock", "restocked"
    )
    private val explicitPurchaseVerbs = setOf("কিনলাম", "কিনেছি", "আনলাম", "এনেছি", "bought", "purchased", "restocked")

    /** Expense keywords. Bangla: word or word start ("ভাড়া" / "ভাড়ার"). English: see [hasStem]. */
    private val expenseStems = listOf(
        "খরচ", "ভাড়া", "ভাড়া", "বিল", "বেতন", "নাস্তা", "ডেলিভারি", "কুরিয়ার", "বিজ্ঞাপন", "বুস্ট",
        "কার্টুন", "বিদ্যুৎ", "বিদ্যুৎ", "কারেন্ট", "ওয়াইফাই", "ইন্টারনেট", "গাড়ি", "রিকশা", "যাতায়াত",
        "expense", "rent", "salary", "wage", "bill", "electricity", "electric", "internet", "wifi",
        "delivery", "courier", "transport", "fare", "rickshaw", "cng", "uber", "ad", "ads", "advertising",
        "advertisement", "boost", "marketing", "packaging", "carton", "utility", "utilities",
        "spent", "snack", "lunch", "breakfast", "food"
    )
    private val teaWords = setOf("চা", "চায়ের", "চায়ের", "চা-নাস্তা", "tea", "coffee")

    private val classifierSuffixes = listOf("টা", "টি", "টো", "খানা", "খান")
    private val quantityUnits = setOf(
        "পিস", "পিছ", "জোড়া", "জোড়া", "সেট", "কেজি", "ডজন",
        "pcs", "pc", "piece", "pieces", "kg", "pair", "pairs", "set", "sets", "dozen",
        "unit", "units", "item", "items", "packet", "packets", "box", "boxes"
    )
    private val moneyWords = setOf("টাকা", "টাকায়", "টাকায়", "টাকার", "৳", "tk", "taka", "takas", "bdt", "rs")
    /** A number right after one of these is money: "for 1500", "tk 500". */
    private val moneyPrefixes = setOf("৳", "tk", "taka", "bdt", "rs", "for")

    private val honorifics = setOf(
        "ভাই", "ভাইয়া", "সাহেব", "আপা", "আপু", "ভাবী", "ভাবি", "মামা", "চাচা", "খালা", "দাদা", "দিদি", "বাবু",
        "আক্তার", "বেগম", "হোসেন", "উদ্দিন", "খান",
        // romanised forms, as an English recogniser writes them
        "bhai", "bhaiya", "vai", "shaheb", "saheb", "apa", "apu", "bhabi", "mama", "chacha", "khala",
        "dada", "didi", "uddin", "hossain", "hosen", "khan", "begum", "akter", "akhter", "ahmed", "miah", "mia"
    )
    private val caseSuffixes = listOf("য়ের", "য়ের", "ের", "কে", "র", "এর")

    /** English words that come before a name: "Mr Karim", "customer Rahim", "supplier Jamal". */
    private val englishTitles = setOf("mr", "mrs", "ms", "miss", "dr", "sir", "madam")
    private val englishRoles = setOf("customer", "client", "buyer", "supplier", "vendor", "wholesaler", "distributor")

    /** Common English words that are never a person's name. */
    private val englishNonNames = setOf(
        "the", "a", "an", "my", "our", "his", "her", "their", "your", "me", "us", "him", "them", "it", "this", "that",
        "i", "we", "he", "she", "they", "you", "and", "or", "then", "also", "just", "already", "today", "yesterday",
        "tomorrow", "morning", "evening", "night", "shop", "store", "market", "office", "home", "house", "landlord",
        "owner", "staff", "worker", "account", "wallet", "number", "bank", "bkash", "nagad", "rocket", "cash", "card",
        "due", "dues", "credit", "rent", "salary", "bill", "delivery", "courier", "each", "per", "for", "from", "to",
        "on", "in", "at", "with", "by", "of", "as", "via", "through", "total", "rest", "remaining", "advance",
        "payment", "electricity", "internet", "wifi", "tea", "coffee", "goods", "product", "products", "stock",
        "have", "has", "had", "was", "is", "are", "be", "been", "will", "later", "now", "some", "all", "half", "full",
        "paid", "pay", "gave", "sent", "received", "got", "collected", "sold", "bought", "buy", "sale", "sell",
        "spent", "cleared", "settled", "deposited", "transferred", "money", "amount", "price", "cost", "new", "old"
    ) + englishRoles + englishTitles + quantityUnits + moneyWords

    // Spoken numbers --------------------------------------------------------------
    private val unitWords = mapOf(
        "এক" to 1.0, "দুই" to 2.0, "দু" to 2.0, "তিন" to 3.0, "চার" to 4.0, "পাঁচ" to 5.0,
        "ছয়" to 6.0, "ছয়" to 6.0, "ছ" to 6.0, "সাত" to 7.0, "আট" to 8.0, "নয়" to 9.0, "নয়" to 9.0, "দশ" to 10.0,
        "এগারো" to 11.0, "বারো" to 12.0, "তেরো" to 13.0, "চৌদ্দ" to 14.0, "পনেরো" to 15.0, "ষোল" to 16.0,
        "ষোলো" to 16.0, "সতেরো" to 17.0, "আঠারো" to 18.0, "উনিশ" to 19.0, "বিশ" to 20.0, "কুড়ি" to 20.0,
        "পঁচিশ" to 25.0, "ত্রিশ" to 30.0, "পঁয়ত্রিশ" to 35.0, "চল্লিশ" to 40.0, "পঁয়তাল্লিশ" to 45.0,
        "পঞ্চাশ" to 50.0, "ষাট" to 60.0, "সত্তর" to 70.0, "পঁচাত্তর" to 75.0, "আশি" to 80.0, "নব্বই" to 90.0,
        "দেড়" to 1.5, "দেড়" to 1.5, "আড়াই" to 2.5, "আড়াই" to 2.5
    )
    private val englishUnitWords = mapOf(
        "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "six" to 6.0,
        "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0, "twelve" to 12.0,
        "thirteen" to 13.0, "fourteen" to 14.0, "fifteen" to 15.0, "sixteen" to 16.0, "seventeen" to 17.0,
        "eighteen" to 18.0, "nineteen" to 19.0, "twenty" to 20.0, "thirty" to 30.0, "forty" to 40.0,
        "fourty" to 40.0, "fifty" to 50.0, "sixty" to 60.0, "seventy" to 70.0, "eighty" to 80.0, "ninety" to 90.0
    )
    private val hundredSuffixes = listOf("শো", "শত", "শ")
    private val hundredWords = setOf("শ", "শো", "শত", "hundred", "hundreds")
    private val thousandWords = setOf("হাজার", "thousand", "thousands")
    private val lakhWords = setOf("লাখ", "লক্ষ", "lakh", "lakhs", "lac", "lacs")
    private val croreWords = setOf("কোটি", "crore", "crores")
    private val millionWords = setOf("million", "millions")
    private val halfMore = setOf("সাড়ে", "সাড়ে")

    // Products: canonical (Bangla) name → aliases in Bangla and English ------------
    private val commonProducts = listOf(
        "টি-শার্ট" to listOf("টি-শার্ট", "টি শার্ট", "টিশার্ট", "t-shirt", "t shirt", "tshirt", "tee"),
        "পাঞ্জাবি" to listOf("পাঞ্জাবি", "panjabi", "punjabi"),
        "শাড়ি" to listOf("শাড়ি", "শাড়ি", "শাড়ী", "শাড়ী", "saree", "sari", "sharee"),
        "থ্রি-পিস" to listOf("থ্রি-পিস", "থ্রি পিস", "three-piece", "three piece", "3-piece"),
        "শার্ট" to listOf("শার্ট", "shirt"),
        "বোরকা" to listOf("বোরকা", "borka", "burqa", "burka", "borkha"),
        "হিজাব" to listOf("হিজাব", "hijab"),
        "মানিব্যাগ" to listOf("মানিব্যাগ", "wallet", "money bag", "manibag"),
        "বেল্ট" to listOf("বেল্ট", "belt"),
        "জুতা" to listOf("জুতো", "জুতা", "shoe", "shoes", "sandal", "sneaker"),
        "ঘড়ি" to listOf("ঘড়ি", "ঘড়ি", "watch", "watches"),
        "জিন্স" to listOf("জিন্স", "jeans"),
        "প্যান্ট" to listOf("প্যান্ট", "pant", "pants", "trouser", "trousers"),
        "কসমেটিক্স" to listOf("কসমেটিক্স", "cosmetic", "cosmetics"),
        "লিপস্টিক" to listOf("লিপস্টিক", "lipstick"),
        "সুতি কাপড়" to listOf("সুতি কাপড়", "সুতি কাপড়", "cotton fabric", "cotton cloth")
    )
    private val productFirstWords: Set<String> =
        commonProducts.flatMap { it.second }.map { it.split(" ", "-").first() }.toSet()

    // ---------------------------------------------------------------- tokens

    private data class Token(val text: String, val number: Double? = null, val isQuantity: Boolean = false)

    private val latinWord = Regex("^[a-z][a-z']*$")
    private fun isLatin(s: String) = s.any { it in 'a'..'z' }
    private fun isLatinWord(s: String) = latinWord.matches(s)

    private fun normalizeDigits(s: String): String = buildString(s.length) {
        for (c in s) append(if (c in '০'..'৯') '0' + (c - '০') else c)
    }

    private fun tokenize(input: String): List<String> {
        val text = normalizeDigits(input.lowercase())
            .replace(Regex("(?<=\\d),(?=\\d)"), "")        // 1,500 → 1500
            .replace("৳", " ৳ ")
            .replace("@", " @ ")
            .replace(Regex("(?<=[a-z])(?=\\d)"), " ")      // tk500 → tk 500
            .replace(Regex("three[\\s-]+piece(?!s)"), "three-piece") // a product, not "3 pieces"
        return text.split(Regex("[\\s,।!?;:()\"'“”‘’&/]+|\\.(?!\\d)"))
            .map { it.trim('-', '.') }
            .filter { it.isNotBlank() }
    }

    /** Strips a trailing Bangla classifier ("পাঁচটা" → "পাঁচ") and reports whether one was there. */
    private fun stripClassifier(word: String): Pair<String, Boolean> {
        if (isLatin(word)) return word to false
        for (suf in classifierSuffixes) {
            if (word.length > suf.length && word.endsWith(suf)) return word.dropLast(suf.length) to true
        }
        return word to false
    }

    /** Value of a single number word such as "পাঁচ", "বারোশো", "পাঁচশ", "five", "twenty-five", or null. */
    private fun wordValue(word: String): Double? {
        unitWords[word]?.let { return it }
        englishUnitWords[word]?.let { return it }
        if ('-' in word && isLatin(word)) {                 // "twenty-five"
            val parts = word.split('-')
            if (parts.size == 2) {
                val a = englishUnitWords[parts[0]]
                val b = englishUnitWords[parts[1]]
                if (a != null && b != null && a >= 20 && b < 10) return a + b
            }
            return null
        }
        for (suf in hundredSuffixes) {
            if (word.length > suf.length && word.endsWith(suf)) {
                val base = word.dropLast(suf.length)
                unitWords[base]?.let { return it * 100 }
            }
        }
        return null
    }

    /**
     * Converts words into tokens with numbers: digits ("1500", "৩টা", "5k") and spoken numbers
     * ("পাঁচ হাজার পাঁচশ", "দেড় হাজার", "সাড়ে তিন হাজার", "two thousand five hundred and fifty",
     * "fifteen hundred", "one and a half lakh") are merged into one number token.
     */
    private fun numberTokens(words: List<String>): List<Token> {
        val out = mutableListOf<Token>()
        var total = 0.0
        var chunk = 0.0
        var inNumber = false
        var pendingHalf = false
        var numberIsQty = false

        fun flush() {
            if (inNumber) {
                val v = total + chunk
                if (v > 0) out += Token(text = v.toString(), number = v, isQuantity = numberIsQty)
            }
            total = 0.0; chunk = 0.0; inNumber = false; pendingHalf = false; numberIsQty = false
        }

        var i = 0
        while (i < words.size) {
            val raw = words[i]
            i++

            // Digits, possibly glued to a suffix: "1500", "1500টাকা", "3টা", "1.5", "5k", "3pcs"
            val digitMatch = Regex("^(\\d+(?:\\.\\d+)?)(.*)$").find(raw)
            if (digitMatch != null) {
                flush()
                var value = digitMatch.groupValues[1].toDouble()
                var rest = digitMatch.groupValues[2]
                if (rest == "k") { value *= 1000; rest = "" }
                val (_, hadClassifier) = stripClassifier("x$rest")
                val isQty = rest in classifierSuffixes || rest in quantityUnits || (hadClassifier && rest.length <= 4)
                inNumber = true; chunk = value; numberIsQty = isQty
                if (rest.isNotEmpty() && rest !in classifierSuffixes && rest !in quantityUnits) {
                    flush()
                    out += Token(rest)
                }
                continue
            }

            // English connectors inside a number: "five hundred and fifty", "one and a half thousand"
            if (inNumber && raw == "and") {
                if (words.getOrNull(i) == "a" && words.getOrNull(i + 1) == "half") {
                    chunk += 0.5; i += 2; continue
                }
                val nextWord = words.getOrNull(i)
                if ((chunk >= 100 || total > 0) && nextWord != null && wordValue(nextWord) != null) continue
            }

            val (word, hadClassifier) = stripClassifier(raw)
            val value = wordValue(word)
            when {
                word in halfMore -> { flush(); inNumber = true; pendingHalf = true }
                value != null -> {
                    val v = value + if (pendingHalf) 0.5 else 0.0
                    pendingHalf = false
                    // "twenty five" → 25 (tens followed by a unit)
                    val tensThenUnit = chunk >= 20 && chunk < 100 && chunk % 10 == 0.0 && v < 10
                    // A unit word right after another unit starts a new number ("২ ৫০০").
                    if (inNumber && chunk > 0 && chunk < 100 && v < 100 && !tensThenUnit) flush()
                    inNumber = true
                    chunk += v
                    if (hadClassifier) { numberIsQty = true; flush() }
                }
                word in hundredWords && (inNumber || word.startsWith("hundred")) -> {
                    inNumber = true
                    chunk = (if (chunk == 0.0) 1.0 else chunk) * 100
                }
                word in thousandWords -> {
                    inNumber = true
                    total += (if (chunk == 0.0) 1.0 else chunk) * 1000; chunk = 0.0
                }
                word in lakhWords -> {
                    inNumber = true
                    total += (if (chunk == 0.0) 1.0 else chunk) * 100_000; chunk = 0.0
                }
                word in millionWords -> {
                    inNumber = true
                    total += (if (chunk == 0.0) 1.0 else chunk) * 1_000_000; chunk = 0.0
                }
                word in croreWords -> {
                    inNumber = true
                    total += (if (chunk == 0.0) 1.0 else chunk) * 10_000_000; chunk = 0.0
                }
                else -> {
                    if (inNumber && (word in quantityUnits)) numberIsQty = true
                    flush()
                    out += Token(raw)
                }
            }
        }
        flush()
        return out
    }

    // ---------------------------------------------------------------- parsing

    /**
     * @param knownProducts product names from the shop's catalogue (matched first).
     * @param knownParties customer and supplier names from the ledger (matched first).
     */
    fun parseSpokenText(
        rawInput: String,
        knownProducts: List<String> = emptyList(),
        knownParties: List<String> = emptyList()
    ): ExtractedTransactionDraft {
        // Bangla letters like "য়"/"ড়" can arrive precomposed or decomposed; NFC makes them identical.
        val input = nfc(rawInput.trim())
        val lower = normalizeDigits(input.lowercase())
        val words = tokenize(input)
        val tokens = numberTokens(words)
        val english = isMostlyEnglish(input)

        fun hasAny(set: Collection<String>) = words.any { it in set }
        /**
         * Bangla stems match a word start ("ভাড়ার"). English stems of 4+ letters match a word
         * start too ("electricity"), shorter ones only the word or its plural ("ad"/"ads", not "advance").
         */
        fun hasStem(stems: Collection<String>) = words.any { w ->
            stems.any { s ->
                when {
                    w == s -> true
                    !isLatin(s) -> w.startsWith(s)
                    s.length >= 4 -> w.startsWith(s)
                    else -> w == s + "s" || w == s + "es"
                }
            }
        }
        fun hasPhrase(vararg phrases: String) = phrases.any { lower.contains(it) }

        // ---- 0. English "paid/gave/sent": who paid whom?
        val direction = englishPayDirection(words)
        val englishFromParty = englishReceivedFrom(words)

        val saysSale = hasAny(saleWords) || hasPhrase("বিক্রি করলাম", "বিক্রি করেছি", "বিক্রি হয়েছে", "বিক্রি হলো")
        val saysPurchase = hasAny(purchaseWords) || hasPhrase("মাল কিনলাম", "কেনা হয়েছে")
        val saysOutgoing = hasAny(outgoingVerbs) || direction.outgoing ||
                hasPhrase("পরিশোধ করলাম", "পরিশোধ করেছি", "শোধ করলাম", "শোধ করেছি")
        val saysIncoming = hasAny(incomingVerbs) || direction.incoming ||
                hasPhrase("জমা দিল", "জমা দিয়েছে", "জমা দিলেন", "customer payment")
        val mentionsDue = hasAny(dueWords)
        val mentionsPayable = hasAny(payableWords)
        val mentionsSupplier = words.any { w -> supplierWords.any { w.startsWith(it) } }
        val mentionsDeposit = words.any { it == "জমা" || it == "deposit" || it == "deposited" }
        val onCredit = hasAny(setOf("বাকিতে", "ধারে")) ||
                hasPhrase("বাকি রইল", "বাকি থাকল", "বাকি আছে", "on credit", "on due", "as due", "rest due",
                    "remaining due", "pay later", "will pay", "on baki", "in baki")
        val isTea = hasAny(teaWords)
        val saysExpense = hasStem(expenseStems) || isTea
        val hasCogsPhrase = hasPhrase("কেনা দাম", "ক্রয়মূল্য", "ক্রয়মূল্য", "কেনা খরচ", "খরচ ছিল") ||
                hasAny(setOf("cost", "costs"))

        // ---- 1. Product name: shop catalogue first, then common items.
        // Returned names keep the catalogue's original spelling so database lookups match.
        var productName = knownProducts
            .filter { it.isNotBlank() && containsTerm(lower, nfc(it).lowercase()) }
            .maxByOrNull { it.length } ?: ""
        if (productName.isEmpty()) {
            productName = commonProducts.firstOrNull { (_, aliases) -> aliases.any { containsTerm(lower, it) } }?.first ?: ""
        }

        // ---- 2. Transaction type (most specific rule first)
        var typeIsGuess = false
        val type: TransactionType = when {
            // Paying our supplier / clearing our payable
            (mentionsSupplier || mentionsPayable) && saysOutgoing && !saysSale -> TransactionType.SUPPLIER_PAYMENT
            // Goods handed over on credit, even if part was paid: "রহিম ভাইকে ৩টা শার্ট বাকিতে দিলাম, ৫০০ টাকা জমা দিয়েছে"
            onCredit && saysOutgoing && productName.isNotEmpty() && !saysPurchase -> TransactionType.SALE
            // A customer paying their due to us
            !saysSale && (mentionsDue || mentionsDeposit) && saysIncoming -> TransactionType.CUSTOMER_PAYMENT
            hasPhrase("customer payment") -> TransactionType.CUSTOMER_PAYMENT
            saysSale -> TransactionType.SALE
            // "কেনা দাম" / "cost price" inside a sale sentence is not a purchase
            saysPurchase && !(hasCogsPhrase && !hasAny(explicitPurchaseVerbs)) -> TransactionType.PURCHASE
            // Goods given on credit: "রহিম ভাইকে ৩টা শার্ট বাকিতে দিলাম" / "gave 3 shirts to Rahim on credit"
            onCredit && saysOutgoing -> TransactionType.SALE
            // "Rahim paid 500" / "received 1500 from Karim" — a named person paying us, no goods
            (direction.incomingFromPerson || englishFromParty != null) && productName.isEmpty() && !saysExpense ->
                TransactionType.CUSTOMER_PAYMENT
            saysExpense -> TransactionType.EXPENSE
            saysOutgoing -> TransactionType.EXPENSE
            saysIncoming -> { typeIsGuess = true; TransactionType.SALE }
            else -> { typeIsGuess = true; TransactionType.EXPENSE }
        }

        val category = when (type) {
            TransactionType.CUSTOMER_PAYMENT -> "কাস্টমার বকেয়া পরিশোধ"
            TransactionType.SUPPLIER_PAYMENT -> "দেনা পরিশোধ"
            TransactionType.SALE -> "পণ্য বিক্রয়"
            TransactionType.PURCHASE -> "মাল ক্রয়"
            TransactionType.EXPENSE -> when {
                hasStem(listOf("ভাড়া", "ভাড়া", "rent")) -> "দোকান ভাড়া"
                hasStem(listOf("বেতন", "salary", "wage")) -> "কর্মচারীর বেতন"
                hasStem(listOf("ডেলিভারি", "কুরিয়ার", "delivery", "courier")) -> "ডেলিভারি চার্জ"
                hasStem(listOf("বিজ্ঞাপন", "বুস্ট", "marketing", "ad", "advertising", "advertisement", "boost")) -> "বিজ্ঞাপন/মার্কেটিং"
                hasStem(listOf("বিদ্যুৎ", "বিদ্যুৎ", "কারেন্ট", "ওয়াইফাই", "ইন্টারনেট", "বিল", "bill",
                    "electricity", "electric", "internet", "wifi", "utility", "utilities")) -> "বিদ্যুৎ ও বিল"
                isTea || hasStem(listOf("নাস্তা", "খাবার", "snack", "food", "lunch", "breakfast")) -> "চা ও নাস্তা"
                hasStem(listOf("গাড়ি", "রিকশা", "যাতায়াত", "transport", "fare", "rickshaw", "cng", "uber")) -> "যাতায়াত"
                else -> "অন্যান্য খরচ"
            }
            else -> "সাধারণ"
        }

        // ---- 3. Payment method
        var paymentMethod = when {
            // English recognisers often write bKash as "bikash" or "b kash"
            hasStem(listOf("বিকাশ", "bkash", "bikash")) || hasPhrase("b kash", "bi kash", "bee cash") -> METHOD_BKASH
            hasPhrase("নগদ একাউন্ট", "নগদ অ্যাকাউন্ট", "নগদ ওয়ালেট", "নগদ নম্বর", "নগদ নাম্বার", "nagad", "nogod") -> METHOD_NAGAD
            hasStem(listOf("রকেট", "rocket")) -> METHOD_ROCKET
            hasStem(listOf("ব্যাংক", "ব্যাংক", "bank")) -> METHOD_BANK
            hasStem(listOf("কার্ড", "card", "ডেবিট", "ক্রেডিট", "debit")) && !onCredit -> METHOD_CARD
            // "নগদে"/"নগদ"/"ক্যাশ"/"cash" alone mean CASH in everyday Bangla.
            hasAny(setOf("নগদে", "নগদ", "ক্যাশে", "ক্যাশ", "cash")) -> METHOD_CASH
            (type == TransactionType.SALE || type == TransactionType.PURCHASE) && (onCredit || hasAny(creditWords)) -> METHOD_DUE
            else -> METHOD_CASH
        }
        if ((type == TransactionType.CUSTOMER_PAYMENT || type == TransactionType.SUPPLIER_PAYMENT) && paymentMethod == METHOD_DUE) {
            paymentMethod = METHOD_CASH
        }

        // ---- 4. Numbers: quantity, cost, unit price, amount
        val numberIdx = tokens.indices.filter { tokens[it].number != null }
        fun text(i: Int) = tokens.getOrNull(i)?.text
        fun next(i: Int) = text(i + 1)
        fun isMoneyAt(i: Int) = next(i) in moneyWords || text(i - 1) in moneyPrefixes

        var quantity = 1
        var qtyIndex = numberIdx.firstOrNull { tokens[it].isQuantity || next(it) in quantityUnits }
        // English: "sold 3 shirts for 1500" — a small whole number right before a product word
        if (qtyIndex == null && numberIdx.isNotEmpty()) {
            val productTokens = productFirstWords + commonProducts.flatMap { it.second } +
                    knownProducts.mapNotNull { nfc(it).lowercase().split(" ").firstOrNull() }
            qtyIndex = numberIdx.firstOrNull { i ->
                val n = tokens[i].number!!
                val after = next(i) ?: return@firstOrNull false
                n >= 1 && n <= 999 && n == floor(n) && !isMoneyAt(i) &&
                        (after in productTokens || after.removeSuffix("s") in productTokens ||
                                (isLatinWord(after) && after.length >= 4 && after.endsWith("s") && after !in englishNonNames))
            }
        }
        if (qtyIndex != null) {
            val q = tokens[qtyIndex].number!!
            if (q >= 1 && q <= 9999 && q == floor(q)) quantity = q.toInt()
        }

        // Cost of goods (sales only): first number after a cost phrase
        var cogs = 0.0
        var cogsIndex: Int? = null
        if (hasCogsPhrase && type == TransactionType.SALE) {
            val start = tokens.indices.firstOrNull { i ->
                val t = tokens[i].text
                when (t) {
                    "ক্রয়মূল্য", "ক্রয়মূল্য", "cost", "costs" -> true
                    "দাম" -> text(i - 1) == "কেনা"
                    "খরচ" -> hasPhrase("কেনা খরচ", "খরচ ছিল")
                    "price" -> text(i - 1) in setOf("buying", "purchase", "purchasing")
                    else -> false
                }
            }
            if (start != null) {
                cogsIndex = numberIdx.firstOrNull { it > start && it <= start + 4 && it != qtyIndex }
                cogsIndex?.let { cogs = tokens[it].number!! }
            }
        }

        // Unit price: "৫০০ টাকা করে", "প্রতিটা ৫০০", "প্রতি পিস ৫০০", "500 each", "at 500", "500 per piece", "@500"
        var unitPrice: Double? = null
        val unitAfter = setOf("করে", "each", "apiece", "per")
        val unitBefore = setOf("প্রতিটা", "প্রতিটি", "প্রতি", "each", "per", "@", "at")
        for (i in numberIdx) {
            if (i == qtyIndex || i == cogsIndex) continue
            val after = next(i)
            val after2 = text(i + 2)
            val before = text(i - 1)
            val before2 = text(i - 2)
            if (after in unitAfter || (after in moneyWords && after2 in unitAfter) ||
                (before in unitBefore && after != "total") ||
                (before in moneyWords && before2 in unitBefore) ||          // "at tk 500"
                before2 in setOf("প্রতি", "per", "each")                      // "per piece 500"
            ) {
                unitPrice = tokens[i].number
                break
            }
        }

        val candidates = numberIdx.filter { it != qtyIndex && it != cogsIndex }
        // A number right after "মোট"/"total" wins; then numbers marked as money; then the largest.
        val totalFillers = setOf("of", "is", "was", "amount", "bill") + moneyWords
        val totalIdx = candidates.firstOrNull { i ->
            (1..3).any { back ->
                text(i - back) in setOf("মোট", "total") && (1 until back).all { text(i - it) in totalFillers }
            }
        }
        var amount = when {
            totalIdx != null -> tokens[totalIdx].number!!
            unitPrice != null -> unitPrice * quantity
            candidates.any { isMoneyAt(it) } -> candidates.filter { isMoneyAt(it) }.maxOf { tokens[it].number!! }
            candidates.isNotEmpty() -> candidates.maxOf { tokens[it].number!! }
            else -> 0.0
        }
        // If the only number was taken as quantity ("৫০০ টাকা" can't be a quantity, but "৩টা" can).
        if (amount <= 0.0 && qtyIndex != null && isMoneyAt(qtyIndex)) {
            amount = tokens[qtyIndex].number!!; quantity = 1
        }

        // ---- 5. Paid now (for credit sales / purchases)
        var paidAmount = amount
        val isCreditTrade = (type == TransactionType.SALE || type == TransactionType.PURCHASE) &&
                (paymentMethod == METHOD_DUE || onCredit || mentionsDue)
        if (isCreditTrade) {
            // Partial payment: "৫০০ টাকা জমা", "৫০০ দিয়েছে", "৫০০ নগদ", "paid 500", "500 advance", "500 in cash"
            val markersAfter = setOf(
                "জমা", "নগদ", "নগদে", "দিয়েছে", "দিয়েছে", "দিল", "দিলেন", "পেয়েছি", "পেয়েছি", "দিলাম", "দিয়েছি", "দিয়েছি", "পরিশোধ",
                "paid", "received", "advance", "deposited", "cash"
            )
            val markersBefore = setOf("paid", "pay", "received", "got", "advance", "deposit", "deposited", "gave", "cash")
            val partial = numberIdx.firstOrNull { i ->
                i != qtyIndex && tokens[i].number!! < amount && (
                        next(i) in markersAfter ||
                                (next(i) in moneyWords && text(i + 2) in markersAfter) ||
                                (next(i) in setOf("in", "as") && text(i + 2) in setOf("cash", "advance")) ||
                                text(i - 1) in markersBefore ||
                                (text(i - 1) in moneyWords && text(i - 2) in markersBefore)
                        )
            }
            paidAmount = partial?.let { tokens[it].number!! } ?: 0.0
        }

        // ---- 6. Customer / supplier name: ledger names first, then "<name> ভাই" / "Mr X" / "from X" patterns
        var partyName = knownParties
            .filter { it.isNotBlank() }
            .filter { name ->
                val key = nfc(name).lowercase()
                containsTerm(lower, key) || run {
                    // Match the ledger name without its honorific ("করিম ভাই" ↔ "করিম", "Karim Bhai" ↔ "karim").
                    val core = key.split(" ").filter { it !in honorifics }.joinToString(" ")
                    core.isNotBlank() && core.length >= 2 &&
                            (words.any { w -> w == core || cleanCase(w) == core } || (isLatin(core) && containsTerm(lower, core)))
                }
            }
            .maxByOrNull { it.length } ?: ""
        if (partyName.isEmpty()) {
            val skip = setOf("আজ", "থেকে", "কাছে", "কাছ", "আমি", "আমার")
            for (i in words.indices) {
                val w = cleanCase(words[i])
                if (w in honorifics) {
                    val prev = words.getOrNull(i - 1)
                    val ok = prev != null && prev !in skip && wordValue(prev) == null && prev.none { it.isDigit() } &&
                            !(isLatin(prev) && (prev in englishNonNames || prev in honorifics || !isLatinWord(prev)))
                    partyName = if (ok) "${cleanCase(prev!!)} $w" else ""
                    if (partyName.isNotEmpty()) break
                }
            }
        }
        if (partyName.isEmpty()) {
            partyName = englishPartyName(words, direction.subject ?: englishFromParty) ?: ""
        }
        partyName = titleCaseLatin(partyName)

        // ---- 7. Confidence & clarification
        val problems = mutableListOf<String>()
        if (amount <= 0.0) problems += if (english)
            "The amount is not clear. Please say how much money (e.g. \"500 taka\")."
        else "লেনদেনের টাকার পরিমাণ স্পষ্টভাবে বোঝা যায়নি। দয়া করে টাকার পরিমাণ উল্লেখ করুন।"
        if (typeIsGuess) problems += if (english)
            "Not sure if this is a sale, expense, purchase or payment — please correct it below."
        else "লেনদেনের ধরন (বিক্রি/খরচ/ক্রয়/জমা) নিশ্চিত নয় — নিচে ঠিক করে নিন।"
        if ((type == TransactionType.CUSTOMER_PAYMENT || type == TransactionType.SUPPLIER_PAYMENT) && partyName.isBlank()) {
            problems += if (english)
                "Couldn't tell who paid / who was paid. Add the name, otherwise the ledger due won't change."
            else "কার কাছ থেকে/কাকে টাকা — নামটি বোঝা যায়নি। নাম যোগ করুন, না হলে খাতায় বকেয়া কমবে না।"
        }
        var confidence = 0.92f
        if (amount <= 0.0) confidence -= 0.45f
        if (typeIsGuess) confidence -= 0.35f
        if (problems.size == 1 && amount > 0.0 && !typeIsGuess) confidence -= 0.25f
        if (type == TransactionType.SALE && productName.isBlank() && quantity == 1) confidence -= 0.05f
        confidence = confidence.coerceIn(0.1f, 0.98f)

        val qtyNote = if (quantity > 1) "$quantity পিস " else ""
        return ExtractedTransactionDraft(
            type = type,
            amount = amount,
            costOfGoodsSold = if (type == TransactionType.SALE) cogs else 0.0,
            paidAmount = paidAmount.coerceIn(0.0, amount),
            productName = productName,
            quantity = quantity,
            customerOrSupplierName = partyName,
            category = category,
            paymentMethod = paymentMethod,
            description = input,
            confidence = confidence,
            notes = if (english) "Auto AI draft (" + (if (quantity > 1) "$quantity pcs " else "") + productName + ")"
            else "স্বয়ংক্রিয় এআই ড্রাফট ($qtyNote$productName)",
            needsClarification = problems.isNotEmpty(),
            clarificationPrompt = problems.joinToString("\n").ifEmpty { null }
        )
    }

    // ---------------------------------------------------------------- English helpers

    private data class PayDirection(
        val outgoing: Boolean = false,
        val incoming: Boolean = false,
        /** The person who paid us, when said as "<name> paid". */
        val subject: String? = null
    ) {
        val incomingFromPerson get() = subject != null
    }

    /**
     * "I paid 500" / "paid rent 5000" / "500 paid to supplier" → outgoing.
     * "Rahim paid 500" / "customer paid me 500" / "he gave 300" → incoming.
     */
    private fun englishPayDirection(words: List<String>): PayDirection {
        var out = false
        var inc = false
        var subject: String? = null
        for (i in words.indices) {
            if (words[i] !in englishPayVerbs) continue
            val next = words.getOrNull(i + 1)
            // Walk back over "already", amounts and "taka" to find who did the paying:
            // "Rahim already paid", "রহিম ভাই 500 taka paid"
            val fillers = setOf("have", "has", "had", "already", "just", "also", "will", "did", "then")
            var w = i - 1
            while (w >= 0 && (words[w] in fillers || words[w] in moneyWords ||
                        words[w].first().isDigit() || wordValue(words[w]) != null ||
                        words[w] in hundredWords || words[w] in thousandWords || words[w] in lakhWords)) w--
            val who = words.getOrNull(w)
            when {
                next in setOf("me", "us") -> { inc = true; nameOrNull(who)?.let { subject = subject ?: it } }
                who in firstPerson -> out = true
                who in thirdPerson -> inc = true
                who != null && who in honorifics -> {
                    inc = true
                    val name = words.getOrNull(w - 1)
                    if (name != null && isLatin(name)) subject = subject ?: nameOrNull(name)?.let { "$it $who" }
                }
                nameOrNull(who) != null -> { inc = true; subject = subject ?: who }
                else -> out = true          // no subject: "paid rent 5000", "5000 paid"
            }
        }
        return PayDirection(out, inc, subject)
    }

    /** "received 1500 from Rahim" / "got 500 from Karim bhai" → "rahim" / "karim bhai". */
    private fun englishReceivedFrom(words: List<String>): String? {
        if (words.none { it in setOf("received", "receive", "recieved", "got", "collected", "collect") }) return null
        val i = words.indexOf("from")
        if (i < 0) return null
        var j = i + 1
        if (words.getOrNull(j) in englishRoles || words.getOrNull(j) in englishTitles) j++
        if (words.getOrNull(j) in englishRoles) return null   // "from supplier" — not a customer payment
        return nameOrNull(words.getOrNull(j))
    }

    /** A Latin word that can be a person's name, or null. */
    private fun nameOrNull(w: String?): String? =
        w?.takeIf { isLatinWord(it) && it.length >= 3 && it !in englishNonNames && it !in honorifics &&
                it !in productFirstWords && wordValue(it) == null && it.removeSuffix("s") !in productFirstWords &&
                it !in englishPayVerbs && it !in incomingVerbs && it !in saleWords && it !in purchaseWords }

    /** "Mr Karim", "customer Rahim", "supplier Jamal", "to Rahim", "from Karim Uddin". */
    private fun englishPartyName(words: List<String>, subject: String?): String? {
        fun withSurname(i: Int): String? {
            val name = nameOrNull(words.getOrNull(i)) ?: return null
            val nextW = words.getOrNull(i + 1)
            return if (nextW != null && nextW in honorifics && isLatin(nextW)) "$name $nextW" else name
        }
        for (i in words.indices) {
            if (words[i] in englishTitles || words[i] in englishRoles) withSurname(i + 1)?.let { return it }
        }
        subject?.let { return it }
        for (i in words.indices) {
            if (words[i] in setOf("to", "from")) {
                val j = if (words.getOrNull(i + 1) in setOf("customer", "client", "mr", "mrs", "ms")) i + 2 else i + 1
                withSurname(j)?.let { return it }
            }
        }
        return null
    }

    private fun isMostlyEnglish(s: String): Boolean {
        var latin = 0
        var bangla = 0
        for (c in s) {
            if (c in 'a'..'z' || c in 'A'..'Z') latin++
            else if (c in 'ঀ'..'৿') bangla++
        }
        return latin > bangla
    }

    /** "rahim bhai" → "Rahim Bhai"; Bangla text is left as is. */
    private fun titleCaseLatin(s: String): String =
        s.split(" ").joinToString(" ") { w ->
            if (w.isNotEmpty() && w[0] in 'a'..'z') w.replaceFirstChar { it.titlecase() } else w
        }

    /**
     * Bangla keys: plain substring (so "রহিম" also finds "রহিমকে").
     * Latin keys: whole word, optional plural, so "ali" is not found in "salary" but "shirt" finds "shirts".
     */
    private fun containsTerm(lowerText: String, key: String): Boolean {
        if (key.isBlank()) return false
        if (!isLatin(key)) return lowerText.contains(key)
        val pattern = "(?<![\\p{L}\\p{M}\\p{N}])" + Regex.escape(key) + "(?:s|es)?(?![\\p{L}\\p{M}\\p{N}])"
        return Regex(pattern).containsMatchIn(lowerText)
    }

    private fun nfc(s: String): String = normalizeNfc(s)

    /** "ভাইকে" → "ভাই", "সাহেবের" → "সাহেব", "রহিমের" → "রহিম" (only when the base is a real word). */
    private fun cleanCase(word: String): String {
        if (isLatin(word)) return word
        for (suf in caseSuffixes) {
            if (word.length > suf.length + 1 && word.endsWith(suf)) {
                val base = word.dropLast(suf.length)
                if (base in honorifics || suf != "র") return base
            }
        }
        return word
    }
}
