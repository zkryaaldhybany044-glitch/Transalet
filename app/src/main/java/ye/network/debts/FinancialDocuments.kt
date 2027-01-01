package ye.network.debts

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FinancialDocuments {
    fun invoiceNumber(sale: Sale) = "INV-" + sale.id.toString().padStart(7, '0')
    fun receiptNumber(payment: Payment) = "RCP-" + payment.id.toString().padStart(7, '0')

    fun invoiceLines(sale: Sale, customer: Customer?): List<String> = listOf(
        "رقم الفاتورة: ${invoiceNumber(sale)}",
        "العميل: ${customer?.name ?: "عميل غير معروف"}",
        "رقم الهاتف: ${customer?.phone?.ifBlank { "—" } ?: "—"}",
        "تاريخ البيع: ${dateTime(sale.createdAt)}",
        "----------------------------------------",
        "وصف البيع: ${sale.categoryName}",
        "الكمية: ${sale.quantity}",
        "سعر الوحدة: ${money(sale.unitPrice)}",
        "إجمالي الفاتورة: ${money(sale.total)}",
        "المدفوع عند البيع: ${money(sale.paid)}",
        "المتبقي عند البيع: ${money((sale.total - sale.paid).coerceAtLeast(0.0))}",
        if (sale.note.isNotBlank()) "ملاحظات: ${sale.note}" else "ملاحظات: —",
        "هذه الفاتورة تثبت عملية البيع والمبلغ المدفوع وقت تسجيلها."
    )

    fun receiptLines(payment: Payment, customer: Customer?): List<String> = listOf(
        "رقم الإيصال: ${receiptNumber(payment)}",
        "استلمنا من العميل: ${customer?.name ?: "عميل غير معروف"}",
        "رقم الهاتف: ${customer?.phone?.ifBlank { "—" } ?: "—"}",
        "تاريخ الاستلام: ${dateTime(payment.createdAt)}",
        "المبلغ المستلم: ${money(payment.amount)}",
        "طريقة الدفع: ${payment.method}",
        if (payment.note.isNotBlank()) "البيان / المرجع: ${payment.note}" else "البيان / المرجع: —",
        "هذا الإيصال يثبت استلام المبلغ الموضح أعلاه."
    )

    fun reportLines(
        from: Long,
        to: Long,
        sales: List<Sale>,
        payments: List<Payment>,
        currentDebt: Double,
        currentInventoryValue: Double = 0.0
    ): List<String> {
        val totalSales = sales.sumOf { it.total }
        val trackedSales = sales.filter { it.inventoryTracked }
        val costOfGoods = InventoryAccounting.trackedCostOfGoods(trackedSales)
        val grossProfit = InventoryAccounting.grossProfit(trackedSales)
        val salePayments = sales.sumOf { it.paid }
        val collections = payments.sumOf { it.amount }
        val categories = sales.groupBy { it.categoryName }
            .mapValues { entry -> entry.value.sumOf { it.total } }
            .toList()
            .sortedByDescending { it.second }
        return buildList {
            add("الفترة: ${dateOnly(from)} — ${dateOnly(to)}")
            add("عدد عمليات البيع: ${sales.size}")
            add("إجمالي المبيعات: ${money(totalSales)}")
            add("المدفوع وقت البيع: ${money(salePayments)}")
            add("عدد إيصالات التسديد: ${payments.size}")
            add("التسديدات المستلمة خلال الفترة: ${money(collections)}")
            add("إجمالي التحصيل خلال الفترة: ${money(salePayments + collections)}")
            add("تكلفة البضاعة المباعة (بعد تفعيل المخزون): ${money(costOfGoods)}")
            add("الربح الإجمالي المحتسب: ${money(grossProfit)}")
            add("المبيعات القديمة غير المحسوبة التكلفة: ${sales.count { !it.inventoryTracked }}")
            add("إجمالي الديون الحالية على العملاء: ${money(currentDebt)}")
            add("قيمة المخزون الحالي: ${money(currentInventoryValue)}")
            add("----------------------------------------")
            add("المبيعات حسب فئة الكرت:")
            if (categories.isEmpty()) add("لا توجد مبيعات في الفترة المحددة.")
            else categories.forEach { (name, amount) -> add("$name: ${money(amount)}") }
            add("----------------------------------------")
            add("تنويه: التحصيل يجمع المدفوع عند البيع والتسديدات المسجلة في نفس الفترة.")
        }
    }

    fun createPdf(title: String, reference: String, lines: List<String>, arabicTypeface: Typeface? = null): ByteArray {
        val regularTypeface = arabicTypeface ?: Typeface.create("sans-serif", Typeface.NORMAL)
        val boldTypeface = Typeface.create(regularTypeface, Typeface.BOLD)
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val contentWidth = (pageWidth - margin * 2).toInt()
        var pageNumber = 0
        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(12, 39, 55)
            textSize = 24f
            typeface = boldTypeface
        }
        val referencePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.DKGRAY
            textSize = 13f
            typeface = regularTypeface
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = 16f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = 17f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

        fun layoutFor(text: String, paint: TextPaint): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .setLineSpacing(4f, 1f)
                .build()

        fun startPage() {
            currentPage?.let { document.finishPage(it) }
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val nextPage = document.startPage(info)
            currentPage = nextPage
            canvas = nextPage.canvas
            canvas?.drawColor(android.graphics.Color.WHITE)
            var top = 48f
            val titleLayout = layoutFor(title, titlePaint)
            canvas?.let { activeCanvas ->
                activeCanvas.save()
                activeCanvas.translate(margin, top)
                titleLayout.draw(activeCanvas)
                activeCanvas.restore()
            }
            top += titleLayout.height + 12f

            val refLayout = layoutFor(reference, referencePaint)
            canvas?.let { activeCanvas ->
                activeCanvas.save()
                activeCanvas.translate(margin, top)
                refLayout.draw(activeCanvas)
                activeCanvas.restore()
            }
            top += refLayout.height + 15f

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.LTGRAY
                strokeWidth = 1.2f
            }
            canvas?.drawLine(margin, top, pageWidth - margin, top, linePaint)
            y = top + 22f
        }

        try {
            startPage()
            lines.forEachIndexed { index, line ->
                val isSection = line.startsWith("-----") || line.endsWith(":")
                val text = if (line.startsWith("-----")) " " else line
                val paint = if (isSection) boldPaint else bodyPaint
                val layout = layoutFor(text, paint)
                if (y + layout.height > pageHeight - margin) startPage()
                canvas?.let { activeCanvas ->
                    activeCanvas.save()
                    activeCanvas.translate(margin, y)
                    layout.draw(activeCanvas)
                    activeCanvas.restore()
                }
                y += layout.height + if (isSection) 8f else 12f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.GRAY
                textSize = 10f
            }
            canvas?.drawText("Hisab Al-Shabaka  •  $pageNumber", margin, pageHeight - 18f, footerPaint)
            currentPage?.let { document.finishPage(it) }
            val output = ByteArrayOutputStream()
            document.writeTo(output)
            return output.toByteArray()
        } finally {
            document.close()
        }
    }

    private fun money(value: Double) = String.format(Locale.US, "%,.0f ر.ي", value)
    private fun dateOnly(value: Long) = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(value))
    private fun dateTime(value: Long) = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.US).format(Date(value))
}
