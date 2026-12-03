package com.example.ui.screens

import kotlin.math.floor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProductEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatTaka
import com.example.ui.components.parseAmountInput
import com.example.ui.theme.GoldInk
import com.example.ui.theme.DueInk
import com.example.ui.theme.BrandInk
import com.example.ui.theme.ExpenseInk
import com.example.ui.theme.IncomeInk
import com.example.viewmodel.HisabViewModel
import com.example.ui.components.t

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductCatalogDialog(viewModel: HisabViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val products by viewModel.products.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeProductDialog() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = t("পণ্য ও ইনভেন্টরি স্টক", "Products & Inventory"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = t("মোট পণ্য: ${products.size}টি • স্টক মূল্য: ${formatTaka(products.sumOf { it.purchaseCost * it.currentStock })}", "Products: ${products.size} • Stock value: ${formatTaka(products.sumOf { it.purchaseCost * it.currentStock })}"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = { viewModel.closeProductDialog() }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Add Product Button
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add")
                Spacer(modifier = Modifier.width(6.dp))
                Text(t("নতুন পণ্য যোগ করুন", "Add new product"), fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Products List
            if (products.isEmpty()) {
                EmptyStateView(
                    iconEmoji = "📦",
                    title = t("কোনো পণ্য নেই", "No products"),
                    description = t("পণ্য যোগ করলে বিক্রির সময় স্টক স্বয়ংক্রিয়ভাবে হিসাব থাকবে।", "Add products and stock is updated automatically when you sell.")
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(products, key = { it.id }) { product ->
                        val isLowStock = product.currentStock <= product.lowStockThreshold

                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { editingProduct = product }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (isLowStock) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = ExpenseInk.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = t("স্বল্প স্টক!", "Low stock!"),
                                                    color = ExpenseInk,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = t("কেনা: ${formatTaka(product.purchaseCost)} • বিক্রি: ${formatTaka(product.sellingPrice)}", "Cost: ${formatTaka(product.purchaseCost)} • Price: ${formatTaka(product.sellingPrice)}"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = t("কোড/SKU: ", "SKU: ") + product.sku.ifEmpty { t("নেই", "—") } + t(" • ক্যাটাগরি: ", " • Category: ") + product.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${product.currentStock} ${product.unit}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLowStock) ExpenseInk else IncomeInk
                                        )
                                    )
                                    Text(
                                        text = t("লাভ/পিস: ${formatTaka(product.sellingPrice - product.purchaseCost)}", "Profit/pc: ${formatTaka(product.sellingPrice - product.purchaseCost)}"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandInk,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Product Dialog
    if (showAddDialog || editingProduct != null) {
        val prod = editingProduct
        var name by remember { mutableStateOf(prod?.name ?: "") }
        var sku by remember { mutableStateOf(prod?.sku ?: "") }
        var category by remember { mutableStateOf(prod?.category ?: "পোশাক") }
        var purchaseCost by remember { mutableStateOf(prod?.purchaseCost?.toString() ?: "") }
        var sellingPrice by remember { mutableStateOf(prod?.sellingPrice?.toString() ?: "") }
        var currentStock by remember { mutableStateOf(prod?.currentStock?.toString() ?: "10") }
        var unit by remember { mutableStateOf(prod?.unit ?: "পিস") }
        var formError by remember { mutableStateOf<String?>(null) }
        var confirmDelete by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingProduct = null
            },
            title = { Text(if (prod != null) t("পণ্য সম্পাদনা", "Edit product") else t("নতুন পণ্য যোগ", "Add product")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(t("পণ্যের নাম", "Product name")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text(t("SKU / কোড", "SKU / code")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(t("ক্যাটাগরি", "Category")) }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = purchaseCost, onValueChange = { purchaseCost = it }, label = { Text(t("কেনা মূল্য (৳)", "Cost price (৳)")) }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sellingPrice, onValueChange = { sellingPrice = it }, label = { Text(t("বিক্রয় মূল্য (৳)", "Selling price (৳)")) }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = currentStock, onValueChange = { currentStock = it }, label = { Text(t("বর্তমান স্টক", "Current stock")) }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text(t("একক (পিস/কেজি)", "Unit (pcs/kg)")) }, modifier = Modifier.weight(1f))
                    }
                    if (formError != null) {
                        Text(formError ?: "", color = ExpenseInk, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        // Accept Bangla digits ("১০") – toDoubleOrNull() silently turned them into 0.
                        val cost = if (purchaseCost.isBlank()) 0.0 else parseAmountInput(purchaseCost)
                        val price = if (sellingPrice.isBlank()) 0.0 else parseAmountInput(sellingPrice)
                        val stockD = if (currentStock.isBlank()) 0.0 else parseAmountInput(currentStock)
                        val cleanName = name.trim()
                        val duplicate = products.any { it.id != prod?.id && it.name.trim().equals(cleanName, ignoreCase = true) }
                        formError = when {
                            cleanName.isBlank() -> t("পণ্যের নাম দিন।", "Enter a product name.")
                            duplicate -> t("এই নামে আরেকটি পণ্য আছে — আলাদা নাম দিন (স্টক হিসাব গুলিয়ে যাবে)।", "A product with this name already exists — use a different name.")
                            cost == null || cost < 0 || price == null || price < 0 -> t("সঠিক দাম লিখুন।", "Enter valid prices.")
                            stockD == null || stockD < 0 || stockD != floor(stockD) -> t("স্টক একটি পূর্ণ সংখ্যা হতে হবে।", "Stock must be a whole number.")
                            else -> null
                        }
                        val stock = stockD?.toInt() ?: 0
                        if (formError == null && cost != null && price != null) {
                            if (prod != null) {
                                viewModel.updateProduct(
                                    prod.copy(
                                        name = cleanName,
                                        sku = sku,
                                        category = category,
                                        purchaseCost = cost,
                                        sellingPrice = price,
                                        currentStock = stock,
                                        unit = unit
                                    )
                                )
                            } else {
                                viewModel.addProduct(
                                    ProductEntity(
                                        name = cleanName,
                                        sku = sku,
                                        category = category,
                                        purchaseCost = cost,
                                        sellingPrice = price,
                                        currentStock = stock,
                                        unit = unit
                                    )
                                )
                            }
                            showAddDialog = false
                            editingProduct = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
                ) {
                    Text(t("সংরক্ষণ করুন", "Save"))
                }
            },
            dismissButton = {
                if (prod != null) {
                    // Two-step delete: first tap asks, second tap deletes.
                    TextButton(
                        onClick = {
                            if (confirmDelete) {
                                viewModel.deleteProduct(prod.id)
                                editingProduct = null
                            } else {
                                confirmDelete = true
                            }
                        }
                    ) {
                        Text(if (confirmDelete) t("নিশ্চিত? আবার চাপুন", "Sure? Tap again") else t("মুছুন", "Delete"), color = ExpenseInk)
                    }
                } else {
                    TextButton(
                        onClick = {
                            showAddDialog = false
                            editingProduct = null
                        }
                    ) {
                        Text(t("বাতিল", "Cancel"))
                    }
                }
            }
        )
    }
}
