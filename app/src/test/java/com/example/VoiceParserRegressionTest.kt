package com.example

import com.example.ai.BanglaVoiceParser
import com.example.data.model.TransactionType
import com.example.data.model.TransactionType.*
import com.example.data.repository.NameMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the voice/text parser. Includes every misclassification found in the
 * v1.0.1 bug report (e.g. "দোকান ভাড়া ৫০০০ টাকা দিলাম" was booked as a customer payment).
 */
class VoiceParserRegressionTest {

    private data class Case(
        val text: String, val type: TransactionType, val amount: Double,
        val paid: Double? = null, val qty: Int? = null, val cogs: Double? = null,
        val method: String? = null, val party: String? = null, val product: String? = null,
        val parties: List<String> = emptyList(), val products: List<String> = emptyList()
    )

    @Test
    fun parsesRealShopSentences() {
        val C = BanglaVoiceParser.METHOD_CASH
        val cases = listOf(
        // From the bug report
            Case("দোকান ভাড়া ৫০০০ টাকা দিলাম", EXPENSE, 5000.0, method = C),
            Case("কর্মচারীর বেতন ৮০০০ টাকা দিলাম", EXPENSE, 8000.0),
            Case("সাপ্লায়ারকে বকেয়া ২০০০ টাকা দিলাম", SUPPLIER_PAYMENT, 2000.0, method = C),
            Case("রহিম ভাইকে ৩টা শার্ট বাকিতে দিলাম ১৫০০ টাকা", SALE, 1500.0, paid = 0.0, qty = 3, party = "রহিম ভাই", method = BanglaVoiceParser.METHOD_DUE, product = "শার্ট"),
            Case("নগদে ৫০০ টাকার শার্ট বিক্রি করলাম", SALE, 500.0, paid = 500.0, method = C),
            Case("১০ কেজি চাল কিনলাম ৬০০ টাকায়", PURCHASE, 600.0, qty = 10),
        // The app's own sample sentences
            Case("আজ পাঁচটা টি-শার্ট বিক্রি করেছি দুই হাজার টাকায়। কেনা দাম বারোশো টাকা ছিল।", SALE, 2000.0, qty = 5, cogs = 1200.0, product = "টি-শার্ট"),
            Case("ইসলামপুর থেকে দশটা শাড়ি কিনেছি আট হাজার টাকায় পাইকারি।", PURCHASE, 8000.0, qty = 10, product = "শাড়ি"),
            Case("করিম ভাই বাকির ১৫০০ টাকা জমা দিয়েছে।", CUSTOMER_PAYMENT, 1500.0, party = "করিম ভাই", method = C),
            Case("আজ দোকান ভাড়া পাঁচ হাজার টাকা দিয়েছি।", EXPENSE, 5000.0),
            Case("বিকাশে ডেলিভারি চার্জ ১৫০ টাকা খরচ।", EXPENSE, 150.0, method = BanglaVoiceParser.METHOD_BKASH),
        // More real-life phrasing
            Case("৩টা শার্ট ৫০০ টাকা করে বিক্রি করলাম", SALE, 1500.0, qty = 3),
            Case("পাঁচ হাজার পাঁচশ টাকার মাল বিক্রি করলাম", SALE, 5500.0),
            Case("সাড়ে তিন হাজার টাকা বিদ্যুৎ বিল দিলাম", EXPENSE, 3500.0),
            Case("দেড় হাজার টাকার পাঞ্জাবি বিক্রি করলাম বিকাশে", SALE, 1500.0, method = BanglaVoiceParser.METHOD_BKASH, product = "পাঞ্জাবি"),
            Case("২ কেজি আটা ১২০ টাকায় বিক্রি করলাম", SALE, 120.0, qty = 2),
            Case("দোকানের চাবি বানাতে ২০০ টাকা খরচ হলো", EXPENSE, 200.0),
            Case("চা নাস্তা ৮০ টাকা", EXPENSE, 80.0),
            Case("রফিক সাহেব ২০০০ টাকা বাকি দিলেন", CUSTOMER_PAYMENT, 2000.0, party = "রফিক সাহেব"),
            Case("করিম বাকির ৭০০ টাকা দিল", CUSTOMER_PAYMENT, 700.0, party = "করিম ভাই", parties = listOf("করিম ভাই", "রহিম")),
            Case("মহাজনকে ১০০০০ টাকা পরিশোধ করলাম", SUPPLIER_PAYMENT, 10000.0),
            Case("৫টা জিন্স ৪০০০ টাকায় বিক্রি, ১০০০ টাকা জমা, বাকি রইল", SALE, 4000.0, paid = 1000.0, qty = 5),
            Case("1,500 টাকার শাড়ি বিক্রি করলাম নগদ অ্যাকাউন্টে", SALE, 1500.0, method = BanglaVoiceParser.METHOD_NAGAD),
            Case("নীল ব্যাগ ২টা ১২০০ টাকা বিক্রি", SALE, 1200.0, qty = 2, product = "নীল ব্যাগ", products = listOf("নীল ব্যাগ", "ব্যাগ")),
            Case("আজকের বিক্রি মোট ৭৫০০ টাকা", SALE, 7500.0),
        // Existing project unit tests (ExampleUnitTest)
            Case("আজ পাঁচটা টি-শার্ট বিক্রি করেছি দুই হাজার টাকায়। এগুলোর কেনা দাম বারোশো টাকা ছিল।", SALE, 2000.0, qty = 5, cogs = 1200.0, product = "টি-শার্ট"),
            Case("করিম ভাই এর কাছ থেকে পনেরো শত টাকা পেয়েছি বাকির।", CUSTOMER_PAYMENT, 1500.0, party = "করিম ভাই"),
        // Should NOT be fooled by look-alike words
            Case("তিনি ৩০০ টাকার চাল কিনলেন আমার দোকান থেকে, বিক্রি করলাম", SALE, 300.0),
            Case("আটা বিক্রি ২৫০ টাকা", SALE, 250.0),
        )
        val failures = mutableListOf<String>()
        for (c in cases) {
            val d = BanglaVoiceParser.parseSpokenText(c.text, c.products, c.parties)
            val errs = mutableListOf<String>()
            if (d.type != c.type) errs += "type=${d.type}"
            if (d.amount != c.amount) errs += "amount=${d.amount}"
            c.paid?.let { if (d.paidAmount != it) errs += "paid=${d.paidAmount}" }
            c.qty?.let { if (d.quantity != it) errs += "qty=${d.quantity}" }
            c.cogs?.let { if (d.costOfGoodsSold != it) errs += "cogs=${d.costOfGoodsSold}" }
            c.method?.let { if (d.paymentMethod != it) errs += "method=${d.paymentMethod}" }
            c.party?.let { if (d.customerOrSupplierName != it) errs += "party='${d.customerOrSupplierName}'" }
            c.product?.let { if (d.productName != it) errs += "product='${d.productName}'" }
            if (errs.isNotEmpty()) failures += "${c.text} -> ${errs.joinToString()}"
        }
        assertTrue("Parser failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun unknownSentenceAsksForClarification() {
        val d = BanglaVoiceParser.parseSpokenText("আজকে অনেক ভিড় ছিল")
        assertTrue(d.needsClarification)
        assertTrue(d.confidence < 0.6f)
    }

    @Test
    fun customerPaymentWithoutNameAsksForName() {
        val d = BanglaVoiceParser.parseSpokenText("বাকির ৫০০ টাকা জমা দিয়েছে")
        assertEquals(TransactionType.CUSTOMER_PAYMENT, d.type)
        assertTrue(d.needsClarification)
    }

    @Test
    fun handlesPrecomposedBanglaLetters() {
        // "দিয়েছে"/"ভাড়া" typed with precomposed য় (U+09DF) / ড় (U+09DC)
        val p1 = BanglaVoiceParser.parseSpokenText("করিম ভাই বাকির ১৫০০ টাকা জমা দি\u09DFেছে")
        assertEquals(TransactionType.CUSTOMER_PAYMENT, p1.type)
        assertEquals(1500.0, p1.amount, 0.0)
        val p2 = BanglaVoiceParser.parseSpokenText("আজ দোকান ভা\u09DCা পাঁচ হাজার টাকা দি\u09DFেছি")
        assertEquals(TransactionType.EXPENSE, p2.type)
        assertEquals("দোকান ভাড়া", p2.category)
    }

    @Test
    fun nameMatcherIgnoresHonorifics() {
        assertEquals(NameMatcher.normalize("করিম"), NameMatcher.normalize("করিম ভাই"))
        assertEquals("রহিম", NameMatcher.normalize("মো. রহিম"))
    }
}
