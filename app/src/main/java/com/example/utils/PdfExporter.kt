package com.example.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.data.Expense
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

object PdfExporter {

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private val onlyDateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val currencyFormatter = NumberFormat.getCurrencyInstance(Locale.US)

    fun exportExpensesToPdf(
        context: Context,
        expenses: List<Expense>,
        title: String,
        outputStream: OutputStream
    ) {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 Width in points (1/72 inch)
        val pageHeight = 842 // A4 Height in points

        // Setup paints
        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42) // Slate-900 (Primary)
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val subtitlePaint = Paint().apply {
            color = Color.rgb(71, 85, 105) // Slate-600
            textSize = 10f
            isAntiAlias = true
        }

        val headerPaint = Paint().apply {
            color = Color.rgb(30, 41, 59) // Slate-800
            textSize = 12f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.rgb(30, 41, 59) // Slate-800
            textSize = 10f
            isAntiAlias = true
        }

        val boldTextPaint = Paint().apply {
            color = Color.rgb(15, 23, 42) // Slate-900
            textSize = 10f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(226, 232, 240) // Slate-200
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }

        val primaryFillPaint = Paint().apply {
            color = Color.rgb(241, 245, 249) // Slate-100 for table header background
            style = Paint.Style.FILL
        }

        val greenFillPaint = Paint().apply {
            color = Color.rgb(220, 252, 231) // Green-100 for stats panel
            style = Paint.Style.FILL
        }

        val greenTextPaint = Paint().apply {
            color = Color.rgb(21, 128, 61) // Green-700
            textSize = 14f
            isFakeBoldText = true
            isAntiAlias = true
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        // Coordinate counters
        var currentY = 50f
        val marginX = 40f
        val rightMarginX = pageWidth - 40f

        // Draw header
        canvas.drawText("Expense Summary Report", marginX, currentY, titlePaint)
        currentY += 15f
        canvas.drawText("Report Type: $title", marginX, currentY, subtitlePaint)
        currentY += 12f
        canvas.drawText("Generated on: ${dateFormatter.format(Date())}", marginX, currentY, subtitlePaint)
        currentY += 25f

        // Draw Stats Box
        val totalSpent = expenses.sumOf { it.amount }
        val statsBoxHeight = 55f
        canvas.drawRect(marginX, currentY, rightMarginX, currentY + statsBoxHeight, greenFillPaint)
        
        // Stats text
        val statsY = currentY + 22f
        canvas.drawText("Total Sum of Expenses:", marginX + 15f, statsY, textPaint.apply { textSize = 9f })
        canvas.drawText(currencyFormatter.format(totalSpent), marginX + 15f, statsY + 20f, greenTextPaint)

        canvas.drawText("Total Transactions:", marginX + 220f, statsY, textPaint.apply { textSize = 9f })
        canvas.drawText(expenses.size.toString(), marginX + 220f, statsY + 18f, boldTextPaint.apply { textSize = 11f })

        val maxExpense = expenses.maxByOrNull { it.amount }
        canvas.drawText("Highest Expense:", marginX + 350f, statsY, textPaint.apply { textSize = 9f })
        val highText = if (maxExpense != null) "${currencyFormatter.format(maxExpense.amount)} (${maxExpense.category})" else "N/A"
        canvas.drawText(highText, marginX + 350f, statsY + 18f, boldTextPaint.apply { textSize = 10f })

        currentY += statsBoxHeight + 30f

        // Draw Table Header Background
        val rowHeight = 22f
        canvas.drawRect(marginX, currentY - 14f, rightMarginX, currentY + 8f, primaryFillPaint)
        
        // Column positions
        val colDate = marginX + 10f
        val colCategory = marginX + 100f
        val colDesc = marginX + 200f
        val colAmount = rightMarginX - 10f

        textPaint.textSize = 10f // Reset size
        canvas.drawText("Date", colDate, currentY, headerPaint)
        canvas.drawText("Category", colCategory, currentY, headerPaint)
        canvas.drawText("Description", colDesc, currentY, headerPaint)
        
        val rPaint = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Amount", colAmount, currentY, rPaint)
        
        canvas.drawLine(marginX, currentY + 8f, rightMarginX, currentY + 8f, linePaint)
        currentY += rowHeight

        val rightTextPaint = Paint(textPaint).apply { textAlign = Paint.Align.RIGHT }

        // Draw rows
        for (expense in expenses) {
            // Check if current page is full
            if (currentY > pageHeight - 60f) {
                // Draw page footer before closing
                canvas.drawText("Page $pageNumber", rightMarginX - 20f, pageHeight - 30f, subtitlePaint)
                pdfDocument.finishPage(page)

                // Start new page
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                currentY = 50f

                // Draw continuing header
                canvas.drawText("Expense Summary Report (Continued)", marginX, currentY, titlePaint.apply { textSize = 14f })
                currentY += 25f

                // Table Header again
                canvas.drawRect(marginX, currentY - 14f, rightMarginX, currentY + 8f, primaryFillPaint)
                canvas.drawText("Date", colDate, currentY, headerPaint)
                canvas.drawText("Category", colCategory, currentY, headerPaint)
                canvas.drawText("Description", colDesc, currentY, headerPaint)
                canvas.drawText("Amount", colAmount, currentY, rPaint)
                canvas.drawLine(marginX, currentY + 8f, rightMarginX, currentY + 8f, linePaint)
                currentY += rowHeight
            }

            // Draw transaction values
            val dateStr = onlyDateFormatter.format(Date(expense.timestamp))
            canvas.drawText(dateStr, colDate, currentY, textPaint)
            
            // Truncate category if too long
            var catStr = expense.category
            if (catStr.length > 15) catStr = catStr.substring(0, 12) + "..."
            canvas.drawText(catStr, colCategory, currentY, textPaint)

            // Truncate description if too long
            var descStr = expense.description.ifEmpty { "no details" }
            if (descStr.length > 25) descStr = descStr.substring(0, 22) + "..."
            canvas.drawText(descStr, colDesc, currentY, textPaint)

            canvas.drawText(currencyFormatter.format(expense.amount), colAmount, currentY, rightTextPaint)

            canvas.drawLine(marginX, currentY + 8f, rightMarginX, currentY + 8f, linePaint)
            currentY += rowHeight
        }

        // Draw final page footer of active page
        canvas.drawText("Page $pageNumber", rightMarginX - 20f, pageHeight - 30f, subtitlePaint)
        pdfDocument.finishPage(page)

        // Write to stream
        pdfDocument.writeTo(outputStream)
        pdfDocument.close()
    }
}
