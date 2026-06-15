package com.example.data

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.InputStream
import java.io.OutputStream

@JsonClass(generateAdapter = true)
data class ExpenseBackupItem(
    val amount: Double,
    val category: String,
    val description: String,
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val version: Int,
    val backupDate: Long,
    val expenses: List<ExpenseBackupItem>
)

object BackupHelper {

    private val moshi: Moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter(BackupPayload::class.java)

    fun exportBackup(expenses: List<Expense>, outputStream: OutputStream) {
        val backupItems = expenses.map {
            ExpenseBackupItem(
                amount = it.amount,
                category = it.category,
                description = it.description,
                timestamp = it.timestamp
            )
        }
        val payload = BackupPayload(
            version = 1,
            backupDate = System.currentTimeMillis(),
            expenses = backupItems
        )
        val jsonString = adapter.toJson(payload)
        outputStream.write(jsonString.toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun importBackup(inputStream: InputStream): List<Expense>? {
        return try {
            val jsonString = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val payload = adapter.fromJson(jsonString) ?: return null
            payload.expenses.map {
                Expense(
                    amount = it.amount,
                    category = it.category,
                    description = it.description,
                    timestamp = it.timestamp
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
