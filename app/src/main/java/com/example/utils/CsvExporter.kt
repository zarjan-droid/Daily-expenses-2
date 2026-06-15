package com.example.utils

import com.example.data.Expense
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.*

object CsvExporter {

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    fun exportExpensesToCsv(expenses: List<Expense>, outputStream: OutputStream) {
        val writer = OutputStreamWriter(outputStream)
        writer.use { w ->
            // Draw CSV Header
            w.write("ID,Date,Category,Description,Amount\n")

            // Draw CSV Records
            for (expense in expenses) {
                val idStr = expense.id.toString()
                val dateStr = dateFormatter.format(Date(expense.timestamp))
                val categoryStr = escapeCsvField(expense.category)
                val descriptionStr = escapeCsvField(expense.description)
                val amountStr = expense.amount.toString()

                w.write("$idStr,$dateStr,$categoryStr,$descriptionStr,$amountStr\n")
            }
            w.flush()
        }
    }

    private fun escapeCsvField(field: String): String {
        // Handle fields containing commas, double quotes, or newlines
        val clean = field.replace("\r", " ").replace("\n", " ")
        if (clean.contains(",") || clean.contains("\"") || clean.contains("'")) {
            val doubledQuotes = clean.replace("\"", "\"\"")
            return "\"$doubledQuotes\""
        }
        return clean
    }
}
