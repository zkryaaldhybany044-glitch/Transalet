package ye.network.debts

import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date

data class CategoryInventorySummary(
    val categoryId: Long,
    val categoryName: String,
    val unitsReceived: Int,
    val unitsSold: Int,
    val availableUnits: Int,
    val averageUnitCost: Double,
    val inventoryValue: Double
)

object InventoryAccounting {
    fun summarize(categories: List<CardCategory>, entries: List<StockEntry>, sales: List<Sale>): List<CategoryInventorySummary> =
        categories.map { category ->
            val incoming = entries.filter { it.categoryId == category.id }
            val trackedSales = sales.filter { it.categoryId == category.id && it.inventoryTracked }
            val received = incoming.sumOf { it.quantity }
            val sold = trackedSales.sumOf { it.quantity }
            val available = received - sold
            val remainingValue = incoming.sumOf { it.totalCost } - trackedSales.sumOf { it.quantity * it.unitCostAtSale }
            val averageCost = if (available > 0) (remainingValue / available).coerceAtLeast(0.0) else 0.0
            CategoryInventorySummary(
                categoryId = category.id,
                categoryName = category.name,
                unitsReceived = received,
                unitsSold = sold,
                availableUnits = available,
                averageUnitCost = averageCost,
                inventoryValue = available.coerceAtLeast(0) * averageCost
            )
        }

    fun trackedCostOfGoods(sales: List<Sale>): Double =
        sales.filter { it.inventoryTracked }.sumOf { it.quantity * it.unitCostAtSale }

    fun trackedRevenue(sales: List<Sale>): Double =
        sales.filter { it.inventoryTracked }.sumOf { it.total }

    fun grossProfit(sales: List<Sale>): Double =
        sales.filter { it.inventoryTracked }.sumOf { it.total - (it.quantity * it.unitCostAtSale) }

    fun inventoryCsv(summaries: List<CategoryInventorySummary>): String = buildString {
        append('\uFEFF')
        appendLine(csvRow(listOf("الفئة", "الكمية الواردة", "المباع", "المتاح", "متوسط تكلفة الوحدة", "قيمة المخزون")))
        summaries.forEach { item ->
            appendLine(csvRow(listOf(
                item.categoryName, item.unitsReceived, item.unitsSold, item.availableUnits,
                decimal(item.averageUnitCost), decimal(item.inventoryValue)
            )))
        }
    }

    fun stockEntriesCsv(entries: List<StockEntry>): String = buildString {
        append('\uFEFF')
        appendLine(csvRow(listOf("رقم القيد", "التاريخ", "النوع", "الفئة", "الكمية", "تكلفة الوحدة", "إجمالي التكلفة", "المورد", "ملاحظات")))
        entries.sortedBy { it.createdAt }.forEach { entry ->
            appendLine(csvRow(listOf(
                "STK-" + entry.id.toString().padStart(7, '0'),
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(entry.createdAt)),
                if (entry.entryType == "OPENING") "رصيد افتتاحي" else "توريد",
                entry.categoryName,
                entry.quantity,
                decimal(entry.unitCost),
                decimal(entry.totalCost),
                entry.supplier,
                entry.note
            )))
        }
    }

    fun salesProfitCsv(sales: List<Sale>): String = buildString {
        append('\uFEFF')
        appendLine(csvRow(listOf("رقم البيع", "التاريخ", "الفئة", "الكمية", "الإيراد", "تكلفة الوحدة وقت البيع", "تكلفة البضاعة", "الربح الإجمالي", "تم احتساب التكلفة")))
        sales.sortedBy { it.createdAt }.forEach { sale ->
            val cost = if (sale.inventoryTracked) sale.quantity * sale.unitCostAtSale else null
            val profit = if (sale.inventoryTracked) sale.total - (cost ?: 0.0) else null
            appendLine(csvRow(listOf(
                "SAL-" + sale.id.toString().padStart(7, '0'),
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(sale.createdAt)),
                sale.categoryName,
                sale.quantity,
                decimal(sale.total),
                if (sale.inventoryTracked) decimal(sale.unitCostAtSale) else "غير متاح",
                cost?.let(::decimal) ?: "غير محسوب",
                profit?.let(::decimal) ?: "بيع سابق لتفعيل المخزون",
                if (sale.inventoryTracked) "نعم" else "لا"
            )))
        }
    }

    private fun decimal(value: Double) = String.format(Locale.US, "%.2f", value)

    private fun csvRow(values: List<Any?>): String = values.joinToString(",") { raw ->
        val value = raw?.toString().orEmpty()
        val guarded = if (value.toDoubleOrNull() == null && (value.startsWith("=") || value.startsWith("+") || value.startsWith("-") || value.startsWith("@"))) "'$value" else value
        "\"" + guarded.replace("\"", "\"\"") + "\""
    }
}
