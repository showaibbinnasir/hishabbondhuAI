package com.example.data.repository

import com.example.data.model.BusinessProfileEntity
import com.example.platform.currentTimeMillis
import com.example.platform.randomUuid
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SupplierEntity
import com.example.data.model.TransactionEntity

object SampleDataProvider {
    fun getSampleProfile(): BusinessProfileEntity {
        return BusinessProfileEntity(
            id = "default_business",
            businessName = "নকশী ফ্যাশন ও লাইফস্টাইল",
            businessType = "পোশাক ও ফেসবুক শপ (Fashion & Retail)",
            ownerName = "তানভীর আহমেদ",
            phone = "01712345678",
            currencySymbol = "৳/$",
            language = "BN",
            monthlyBudget = 45000.0,
            isDemoDataEnabled = true
        )
    }

    fun getSampleProducts(): List<ProductEntity> {
        return listOf(
            ProductEntity(
                id = randomUuid(),
                name = "প্রিমিয়াম সুতি টি-শার্ট (Cotton T-Shirt)",
                sku = "TS-001",
                category = "টি-শার্ট",
                purchaseCost = 240.0,
                sellingPrice = 400.0,
                currentStock = 35,
                lowStockThreshold = 10,
                unit = "পিস"
            ),
            ProductEntity(
                id = randomUuid(),
                name = "ডিজাইনার সেমি-লং পাঞ্জাবি (Punjabi)",
                sku = "PJ-102",
                category = "পাঞ্জাবি",
                purchaseCost = 750.0,
                sellingPrice = 1350.0,
                currentStock = 18,
                lowStockThreshold = 5,
                unit = "পিস"
            ),
            ProductEntity(
                id = randomUuid(),
                name = "ঢাকাই সুতি জামদানি শাড়ি (Jamdani Saree)",
                sku = "SR-201",
                category = "শাড়ি",
                purchaseCost = 1800.0,
                sellingPrice = 3200.0,
                currentStock = 8,
                lowStockThreshold = 3,
                unit = "পিস"
            ),
            ProductEntity(
                id = randomUuid(),
                name = "লেদার মানিব্যাগ ও বেল্ট কম্বো (Wallet & Belt)",
                sku = "AC-055",
                category = "এক্সেসরিজ",
                purchaseCost = 450.0,
                sellingPrice = 850.0,
                currentStock = 4, // Low stock trigger
                lowStockThreshold = 5,
                unit = "সেট"
            ),
            ProductEntity(
                id = randomUuid(),
                name = "সুতি প্রিন্টেড থ্রি-পিস (Three Piece)",
                sku = "TP-301",
                category = "লেডিস পোশাক",
                purchaseCost = 850.0,
                sellingPrice = 1500.0,
                currentStock = 22,
                lowStockThreshold = 5,
                unit = "পিস"
            )
        )
    }

    fun getSampleCustomers(): List<CustomerEntity> {
        return listOf(
            CustomerEntity(
                id = randomUuid(),
                name = "করিম উদ্দিন",
                phone = "01819234567",
                address = "ধানমন্ডি, ঢাকা",
                totalSales = 6500.0,
                totalPaid = 4500.0,
                outstandingBalance = 2000.0, // ৳2,000 due
                notes = "নিয়মিত কাস্টমার, মাসের ১০ তারিখে বাকি দেয়"
            ),
            CustomerEntity(
                id = randomUuid(),
                name = "রাহিম উল্লাহ",
                phone = "01912889900",
                address = "মিরপুর-১০, ঢাকা",
                totalSales = 4800.0,
                totalPaid = 3300.0,
                outstandingBalance = 1500.0,
                notes = "অনলাইন ফেসবুক অর্ডার গ্রাহক"
            ),
            CustomerEntity(
                id = randomUuid(),
                name = "তানিয়া সুলতানা",
                phone = "01755112233",
                address = "উত্তরা সেক্টর ৭, ঢাকা",
                totalSales = 8200.0,
                totalPaid = 8200.0,
                outstandingBalance = 0.0,
                notes = "সবসময় বিকাশে পরিশোধ করেন"
            ),
            CustomerEntity(
                id = randomUuid(),
                name = "শাহেদ আলম",
                phone = "01677334455",
                address = "চট্টগ্রাম সদর",
                totalSales = 5500.0,
                totalPaid = 3000.0,
                outstandingBalance = 2500.0,
                notes = "কুরিয়ার ডেলিভারি বাকি"
            )
        )
    }

    fun getSampleSuppliers(): List<SupplierEntity> {
        return listOf(
            SupplierEntity(
                id = randomUuid(),
                name = "ইসলামপুর পাইকারি ক্লথ হাউস",
                phone = "01711223344",
                address = "ইসলামপুর, পুরান ঢাকা",
                totalPurchases = 45000.0,
                totalPaid = 35000.0,
                outstandingPayable = 10000.0,
                notes = "কাপড় ও শাড়ির প্রধান মহাজন"
            ),
            SupplierEntity(
                id = randomUuid(),
                name = "আমান টেক্সটাইল ও ফ্যাব্রিক মিলস",
                phone = "01822334455",
                address = "নারায়ণগঞ্জ",
                totalPurchases = 28000.0,
                totalPaid = 24000.0,
                outstandingPayable = 4000.0,
                notes = "টি-শার্ট ও সুতি কাপড় সরবরাহকারী"
            )
        )
    }

    fun getSampleTransactions(): List<TransactionEntity> {
        val now = currentTimeMillis()
        val dayMillis = 24 * 60 * 60 * 1000L

        return listOf(
            // Today transactions
            TransactionEntity(
                id = randomUuid(),
                type = "SALE",
                amount = 2000.0,
                costOfGoodsSold = 1200.0,
                paidAmount = 2000.0,
                customerOrSupplierName = "তানিয়া সুলতানা",
                productName = "প্রিমিয়াম সুতি টি-শার্ট (৫ পিস)",
                quantity = 5,
                category = "টি-শার্ট",
                paymentMethod = "বিকাশ (bKash)",
                description = "৫টা টি-শার্ট বিক্রি",
                notes = "কাস্টমার ক্যাশ মেমো নং #1042",
                timestamp = now - (2 * 60 * 60 * 1000L)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "SALE",
                amount = 2700.0,
                costOfGoodsSold = 1500.0,
                paidAmount = 1500.0, // 1200 due
                customerOrSupplierName = "করিম উদ্দিন",
                productName = "ডিজাইনার সেমি-লং পাঞ্জাবি (২ পিস)",
                quantity = 2,
                category = "পাঞ্জাবি",
                paymentMethod = "নগদ (Cash)",
                description = "২টি পাঞ্জাবি বিক্রি, নগদ ১৫০০ জমা বাকি ১২০০",
                notes = "বাকি খাতা লিপিবদ্ধ",
                timestamp = now - (4 * 60 * 60 * 1000L)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "EXPENSE",
                amount = 350.0,
                costOfGoodsSold = 0.0,
                paidAmount = 350.0,
                category = "ডেলিভারি চার্জ",
                paymentMethod = "নগদ (Cash)",
                description = "স্টেডফাস্ট কুরিয়ার চার্জ ৩টি পার্সেল",
                timestamp = now - (5 * 60 * 60 * 1000L)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "EXPENSE",
                amount = 120.0,
                costOfGoodsSold = 0.0,
                paidAmount = 120.0,
                category = "চা ও নাস্তা",
                paymentMethod = "নগদ (Cash)",
                description = "দোকানের চা নাস্তা খরচ",
                timestamp = now - (6 * 60 * 60 * 1000L)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "CUSTOMER_PAYMENT",
                amount = 1500.0,
                costOfGoodsSold = 0.0,
                paidAmount = 1500.0,
                customerOrSupplierName = "রাহিম উল্লাহ",
                paymentMethod = "নগদ ওয়ালেট (Nagad)",
                description = "রাহিম উল্লাহর পূর্বের বকেয়া জমা",
                notes = "নগদ ট্রানজেকশন আইডি: 77123A",
                timestamp = now - (8 * 60 * 60 * 1000L)
            ),

            // Yesterday
            TransactionEntity(
                id = randomUuid(),
                type = "SALE",
                amount = 3200.0,
                costOfGoodsSold = 1800.0,
                paidAmount = 3200.0,
                customerOrSupplierName = "ওয়াক-ইন কাস্টমার",
                productName = "ঢাকাই সুতি জামদানি শাড়ি",
                quantity = 1,
                category = "শাড়ি",
                paymentMethod = "নগদ (Cash)",
                description = "১টি জামদানি শাড়ি বিক্রয়",
                timestamp = now - dayMillis - (3 * 60 * 60 * 1000L)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "EXPENSE",
                amount = 5000.0,
                costOfGoodsSold = 0.0,
                paidAmount = 5000.0,
                category = "দোকান ভাড়া",
                paymentMethod = "ব্যাংক (Bank)",
                description = "চলতি মাসের দোকান ভাড়ার অগ্রিম",
                timestamp = now - dayMillis - (5 * 60 * 60 * 1000L)
            ),

            // 2 days ago
            TransactionEntity(
                id = randomUuid(),
                type = "PURCHASE",
                amount = 8000.0,
                costOfGoodsSold = 0.0,
                paidAmount = 5000.0, // 3000 payable
                customerOrSupplierName = "ইসলামপুর পাইকারি ক্লথ হাউস",
                productName = "নতুন ডিজাইনের শাড়ি স্টক লট",
                quantity = 5,
                category = "কাঁচামাল ও স্টক",
                paymentMethod = "ব্যাংক (Bank)",
                description = "৫টি শাড়ি পাইকারি ক্রয়",
                timestamp = now - (2 * dayMillis)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "SALE",
                amount = 4500.0,
                costOfGoodsSold = 2550.0,
                paidAmount = 4500.0,
                customerOrSupplierName = "অনলাইন কাস্টমার",
                productName = "সুতি প্রিন্টেড থ্রি-পিস (৩ সেট)",
                quantity = 3,
                category = "লেডিস পোশাক",
                paymentMethod = "বিকাশ (bKash)",
                description = "৩ সেট থ্রি-পিস অনলাইন বিক্রয়",
                timestamp = now - (2 * dayMillis) + (2 * 60 * 60 * 1000L)
            ),

            // 3-5 days ago
            TransactionEntity(
                id = randomUuid(),
                type = "SALE",
                amount = 3400.0,
                costOfGoodsSold = 1800.0,
                paidAmount = 3400.0,
                productName = "মানিব্যাগ ও বেল্ট কম্বো (৪ সেট)",
                quantity = 4,
                category = "এক্সেসরিজ",
                paymentMethod = "নগদ (Cash)",
                description = "৪ সেট লেদার কম্বো বিক্রয়",
                timestamp = now - (3 * dayMillis)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "EXPENSE",
                amount = 1500.0,
                costOfGoodsSold = 0.0,
                paidAmount = 1500.0,
                category = "বিজ্ঞাপন/মার্কেটিং",
                paymentMethod = "বিকাশ (bKash)",
                description = "ফেসবুক পেজ বুস্টিং চার্জ",
                timestamp = now - (4 * dayMillis)
            ),
            TransactionEntity(
                id = randomUuid(),
                type = "SUPPLIER_PAYMENT",
                amount = 4000.0,
                costOfGoodsSold = 0.0,
                paidAmount = 4000.0,
                customerOrSupplierName = "আমান টেক্সটাইল",
                paymentMethod = "ব্যাংক (Bank)",
                description = "আমান টেক্সটাইলের বকেয়া পরিশোধ",
                timestamp = now - (5 * dayMillis)
            )
        )
    }
}
