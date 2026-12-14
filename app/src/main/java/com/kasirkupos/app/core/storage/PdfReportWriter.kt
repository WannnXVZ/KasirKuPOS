package com.kasirkupos.app.core.storage

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.domain.model.OrderRecord
import com.kasirkupos.app.domain.model.ReportSummary
import com.kasirkupos.app.domain.model.StoreSettings
import com.kasirkupos.app.ui.history.paymentMethodLabel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfReportWriter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun saveToUri(
        uri: Uri,
        settings: StoreSettings,
        startDate: LocalDate,
        endDate: LocalDate,
        cashierScopeLabel: String,
        summary: ReportSummary,
        orders: List<OrderRecord>,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Tidak dapat membuka lokasi penyimpanan PDF.")
            out.use { stream ->
                renderPdf(stream, settings, startDate, endDate, cashierScopeLabel, summary, orders)
            }
        }
    }

    suspend fun createShareablePdfUri(
        settings: StoreSettings,
        startDate: LocalDate,
        endDate: LocalDate,
        cashierScopeLabel: String,
        summary: ReportSummary,
        orders: List<OrderRecord>,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            reportsDir.listFiles()?.forEach { old -> if (old.isFile) old.delete() }
            val safeScope = cashierScopeLabel
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "semua" }
            val file = File(reportsDir, "laporan_kasirkupos_${safeScope}_${startDate}_${endDate}.pdf")
            FileOutputStream(file).use { stream ->
                renderPdf(stream, settings, startDate, endDate, cashierScopeLabel, summary, orders)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    private fun renderPdf(
        outputStream: OutputStream,
        settings: StoreSettings,
        startDate: LocalDate,
        endDate: LocalDate,
        cashierScopeLabel: String,
        summary: ReportSummary,
        orders: List<OrderRecord>,
    ) {
        val doc = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3E2522")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8C6E63")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3E2522")
                textSize = 10f
            }
            val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3E2522")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6E5248")
                textSize = 9.5f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E5D2BF")
                strokeWidth = 1f
            }

            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas
            var y = margin + 12f

            fun ensureSpace(requiredHeight: Float) {
                if (y + requiredHeight > pageHeight - margin) {
                    doc.finishPage(page)
                    pageNumber += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = margin + 12f
                }
            }

            // Header Toko
            canvas.drawText(settings.storeName.ifBlank { "KasirKuPOS" }, margin, y, titlePaint)
            y += 16f
            if (settings.storeAddress.isNotBlank()) {
                canvas.drawText(settings.storeAddress, margin, y, mutedPaint)
                y += 14f
            }
            val periodLabel = "${DateRangeHelper.formatDate(startDate)} s.d. ${DateRangeHelper.formatDate(endDate)}"
            canvas.drawText("Laporan Omzet · Kasir: $cashierScopeLabel · Periode: $periodLabel", margin, y, boldBodyPaint)
            y += 13f
            canvas.drawText("Dicetak: ${DateRangeHelper.formatDateTime(System.currentTimeMillis())} (Offline)", margin, y, mutedPaint)
            y += 10f
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 20f

            // Ringkasan KPI
            canvas.drawText("RINGKASAN KPI (TRANSAKSI LUNAS)", margin, y, sectionPaint)
            y += 16f
            canvas.drawText("Total Omzet: ${RupiahFormatter.format(summary.totalRevenue)}", margin, y, boldBodyPaint)
            y += 14f
            canvas.drawText("Jumlah Transaksi: ${summary.transactionCount}", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Rata-rata Nilai Pesanan: ${RupiahFormatter.format(summary.averageOrderValue)}", margin, y, bodyPaint)
            y += 18f

            // Rincian Metode Pembayaran
            ensureSpace(60f)
            canvas.drawText("RINCIAN PER METODE PEMBAYARAN", margin, y, sectionPaint)
            y += 16f
            if (summary.paymentBreakdown.isEmpty()) {
                canvas.drawText("Tidak ada transaksi pada periode ini.", margin, y, mutedPaint)
                y += 14f
            } else {
                summary.paymentBreakdown.forEach { row ->
                    ensureSpace(16f)
                    canvas.drawText(
                        "${paymentMethodLabel(row.method)} (${row.transactionCount} transaksi)",
                        margin,
                        y,
                        bodyPaint,
                    )
                    canvas.drawText(
                        RupiahFormatter.format(row.totalRevenue),
                        margin + 320f,
                        y,
                        boldBodyPaint,
                    )
                    y += 15f
                }
            }
            y += 10f

            // Tabel Menu Terlaris
            ensureSpace(60f)
            canvas.drawText("MENU TERLARIS", margin, y, sectionPaint)
            y += 16f
            if (summary.topProducts.isEmpty()) {
                canvas.drawText("Belum ada data penjualan menu.", margin, y, mutedPaint)
                y += 14f
            } else {
                summary.topProducts.take(15).forEachIndexed { idx, item ->
                    ensureSpace(16f)
                    canvas.drawText("${idx + 1}. ${item.productName}", margin, y, bodyPaint)
                    canvas.drawText("${item.totalQty} qty", margin + 270f, y, mutedPaint)
                    canvas.drawText(RupiahFormatter.format(item.totalRevenue), margin + 360f, y, boldBodyPaint)
                    y += 15f
                }
            }
            y += 12f

            // Ringkasan Daftar Transaksi
            ensureSpace(50f)
            canvas.drawText("RINGKASAN DAFTAR TRANSAKSI (${orders.size})", margin, y, sectionPaint)
            y += 16f
            canvas.drawText("No. Transaksi", margin, y, boldBodyPaint)
            canvas.drawText("Waktu", margin + 135f, y, boldBodyPaint)
            canvas.drawText("Pembeli", margin + 235f, y, boldBodyPaint)
            canvas.drawText("Metode", margin + 325f, y, boldBodyPaint)
            canvas.drawText("Kasir", margin + 390f, y, boldBodyPaint)
            canvas.drawText("Total", margin + 455f, y, boldBodyPaint)
            y += 6f
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 14f

            orders.forEach { order ->
                ensureSpace(16f)
                canvas.drawText(order.orderNumber, margin, y, bodyPaint)
                canvas.drawText(DateRangeHelper.formatDateTime(order.createdAt), margin + 135f, y, mutedPaint)
                canvas.drawText(order.customerName.ifBlank { "-" }.take(13), margin + 235f, y, bodyPaint)
                canvas.drawText(paymentMethodLabel(order.payment?.method), margin + 325f, y, bodyPaint)
                canvas.drawText(order.cashierName.take(10), margin + 390f, y, mutedPaint)
                canvas.drawText(RupiahFormatter.format(order.totalAmount), margin + 455f, y, boldBodyPaint)
                y += 15f
            }

            doc.finishPage(page)
            doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }
}
