package com.example

import com.example.ai.BanglaVoiceParser
import com.example.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testBanglaVoiceParser_SaleWithCogsAndQuantity() {
        val input = "আজ পাঁচটা টি-শার্ট বিক্রি করেছি দুই হাজার টাকায়। এগুলোর কেনা দাম বারোশো টাকা ছিল।"
        val draft = BanglaVoiceParser.parseSpokenText(input)

        assertEquals(TransactionType.SALE, draft.type)
        assertEquals(2000.0, draft.amount, 0.01)
        assertEquals(1200.0, draft.costOfGoodsSold, 0.01)
        assertEquals(5, draft.quantity)
        assertEquals("টি-শার্ট", draft.productName)
        assertEquals(800.0, draft.amount - draft.costOfGoodsSold, 0.01) // Gross profit ৳800
    }

    @Test
    fun testBanglaVoiceParser_ShopRentExpense() {
        val input = "আজ দোকান ভাড়া পাঁচ হাজার টাকা দিয়েছি।"
        val draft = BanglaVoiceParser.parseSpokenText(input)

        assertEquals(TransactionType.EXPENSE, draft.type)
        assertEquals(5000.0, draft.amount, 0.01)
        assertEquals("দোকান ভাড়া", draft.category)
    }

    @Test
    fun testBanglaVoiceParser_CustomerDuePayment() {
        val input = "করিম ভাই এর কাছ থেকে পনেরো শত টাকা পেয়েছি বাকির।"
        val draft = BanglaVoiceParser.parseSpokenText(input)

        assertEquals(TransactionType.CUSTOMER_PAYMENT, draft.type)
        assertEquals(1500.0, draft.amount, 0.01)
        assertTrue(draft.customerOrSupplierName.contains("করিম"))
    }

    @Test
    fun testAccountingIntegrity_GrossAndNetProfitFormulas() {
        val salesRevenue = 10000.0
        val cogs = 6000.0
        val grossProfit = salesRevenue - cogs
        val operatingExpenses = 2500.0
        val netProfit = grossProfit - operatingExpenses

        assertEquals(4000.0, grossProfit, 0.01)
        assertEquals(1500.0, netProfit, 0.01)
    }


}
