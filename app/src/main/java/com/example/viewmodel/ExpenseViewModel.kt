package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.utils.CsvExporter
import com.example.utils.PdfExporter
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ExpenseDatabase.getDatabase(application)
    private val repository = ExpenseRepository(db.expenseDao, db.budgetDao)

    // Current screen/tab: 0 = Expenses List, 1 = Reports, 2 = Vault & Backup, 3 = Budgets
    private val _currentTab = MutableStateFlow(0)
    val currentTab: StateFlow<Int> = _currentTab.asStateFlow()

    fun setCurrentTab(tab: Int) {
        _currentTab.value = tab
    }

    // List of standard categories
    val standardCategories = listOf(
        "Food & Dining 🍔",
        "Transport 🚗",
        "Groceries 🛒",
        "Bills & Utilities ⚡",
        "Entertainment 🎬",
        "Medical & Health 🏥",
        "Education 📚",
        "Salary & Income 💰",
        "Other 🏷️"
    )

    // Observed collections
    val allExpenses: StateFlow<List<Expense>> = repository.allExpenses
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allBudgets: StateFlow<List<Budget>> = repository.allBudgets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Search query & category filter
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow("All")
    val selectedCategoryFilter = _selectedCategoryFilter.asStateFlow()

    // Advanced filtering state
    private val _dateFilterType = MutableStateFlow("All") // All, Daily, Weekly, Monthly, Custom
    val dateFilterType = _dateFilterType.asStateFlow()

    private val _customStartDate = MutableStateFlow<Long?>(null)
    val customStartDate = _customStartDate.asStateFlow()

    private val _customEndDate = MutableStateFlow<Long?>(null)
    val customEndDate = _customEndDate.asStateFlow()

    private val _minAmount = MutableStateFlow<Double?>(null)
    val minAmount = _minAmount.asStateFlow()

    private val _maxAmount = MutableStateFlow<Double?>(null)
    val maxAmount = _maxAmount.asStateFlow()

    // Sorting State
    private val _sortBy = MutableStateFlow("Date") // Date, Amount, Description
    val sortBy = _sortBy.asStateFlow()

    private val _sortAscending = MutableStateFlow(false)
    val sortAscending = _sortAscending.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategoryFilter(category: String) {
        _selectedCategoryFilter.value = category
    }

    fun setDateFilterType(type: String) {
        _dateFilterType.value = type
    }

    fun setCustomDateRange(start: Long?, end: Long?) {
        _customStartDate.value = start
        _customEndDate.value = end
    }

    fun setMinAmount(amount: Double?) {
        _minAmount.value = amount
    }

    fun setMaxAmount(amount: Double?) {
        _maxAmount.value = amount
    }

    fun setSorting(field: String, ascending: Boolean) {
        _sortBy.value = field
        _sortAscending.value = ascending
    }

    fun resetAllFilters() {
        _searchQuery.value = ""
        _selectedCategoryFilter.value = "All"
        _dateFilterType.value = "All"
        _customStartDate.value = null
        _customEndDate.value = null
        _minAmount.value = null
        _maxAmount.value = null
        _sortBy.value = "Date"
        _sortAscending.value = false
    }

    // Dynamic Filtered Expenses combinator
    val filteredExpenses: StateFlow<List<Expense>> = combine(
        allExpenses,
        _searchQuery,
        _selectedCategoryFilter,
        _dateFilterType,
        _customStartDate,
        _customEndDate,
        _minAmount,
        _maxAmount,
        _sortBy,
        _sortAscending
    ) { params ->
        val list = params[0] as List<Expense>
        val search = params[1] as String
        val cat = params[2] as String
        val dateType = params[3] as String
        val startD = params[4] as Long?
        val endD = params[5] as Long?
        val minA = params[6] as Double?
        val maxA = params[7] as Double?
        val sortB = params[8] as String
        val ascend = params[9] as Boolean

        val now = System.currentTimeMillis()

        list.filter { expense ->
            val matchesSearch = search.isEmpty() ||
                    expense.description.contains(search, ignoreCase = true) ||
                    expense.category.contains(search, ignoreCase = true)

            val matchesCategory = cat == "All" || expense.category == cat

            val matchesDate = when (dateType) {
                "Daily" -> {
                    val expCal = Calendar.getInstance().apply { timeInMillis = expense.timestamp }
                    val nowCal = Calendar.getInstance().apply { timeInMillis = now }
                    expCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                            expCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
                }
                "Weekly" -> {
                    val weekAgo = now - (7L * 24 * 60 * 60 * 1000)
                    expense.timestamp in weekAgo..now
                }
                "Monthly" -> {
                    val expCal = Calendar.getInstance().apply { timeInMillis = expense.timestamp }
                    val nowCal = Calendar.getInstance().apply { timeInMillis = now }
                    expCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                            expCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH)
                }
                "Custom" -> {
                    val start = startD ?: 0L
                    val end = endD ?: Long.MAX_VALUE
                    expense.timestamp in start..end
                }
                else -> true
            }

            val matchesMin = minA == null || expense.amount >= minA
            val matchesMax = maxA == null || expense.amount <= maxA

            matchesSearch && matchesCategory && matchesDate && matchesMin && matchesMax
        }.sortedWith { a, b ->
            val result = when (sortB) {
                "Amount" -> a.amount.compareTo(b.amount)
                "Description" -> a.description.compareTo(b.description, ignoreCase = true)
                else -> a.timestamp.compareTo(b.timestamp)
            }
            if (ascend) result else -result
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Helper: Category-wise Budget Progress
    data class CategoryBudgetProgress(
        val category: String,
        val budgetLimit: Double,
        val currentSpend: Double,
        val percent: Double,
        val isExceeded: Boolean,
        val isNearLimit: Boolean // >= 80%
    )

    val budgetProgressList: StateFlow<List<CategoryBudgetProgress>> = combine(
        allExpenses,
        allBudgets
    ) { expenses, budgets ->
        val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
        val currentMonthExpenses = expenses.filter {
            val expenseMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp))
            expenseMonth == currentMonth
        }

        budgets.map { budget ->
            val spendForCat = currentMonthExpenses.filter { it.category == budget.category }.sumOf { it.amount }
            val pct = if (budget.limitAmount > 0) (spendForCat / budget.limitAmount) * 100.0 else 0.0
            CategoryBudgetProgress(
                category = budget.category,
                budgetLimit = budget.limitAmount,
                currentSpend = spendForCat,
                percent = pct,
                isExceeded = spendForCat > budget.limitAmount,
                isNearLimit = budget.limitAmount > 0 && (spendForCat >= budget.limitAmount * 0.8)
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Helper: list of unique months present in expenses to populate dropdown filters if desired
    val availableMonths: StateFlow<List<String>> = allExpenses.map { expenses ->
        val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        expenses.map { sdf.format(Date(it.timestamp)) }
            .distinct()
            .sortedDescending()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // UI Feedback Event Channel
    private val _uiEventMessage = MutableSharedFlow<String>()
    val uiEventMessage = _uiEventMessage.asSharedFlow()

    fun showToastMessage(msg: String) {
        viewModelScope.launch {
            _uiEventMessage.emit(msg)
        }
    }

    // Budget check logic
    private fun checkBudgetAlert(category: String, addedAmount: Double) {
        viewModelScope.launch {
            val budgetsList = repository.allBudgets.firstOrNull() ?: emptyList()
            val valBudget = budgetsList.find { it.category == category } ?: return@launch
            val limit = valBudget.limitAmount
            if (limit <= 0) return@launch

            val expensesList = repository.allExpenses.firstOrNull() ?: emptyList()
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            val spendForCat = expensesList.filter {
                it.category == category &&
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == currentMonth
            }.sumOf { it.amount }

            val totalNow = spendForCat + addedAmount
            if (totalNow > limit) {
                _uiEventMessage.emit("⚠️ BUDGET EXCEEDED: Expense category '$category' has exceeded its limit of \$${String.format(Locale.getDefault(), "%.2f", limit)} by \$${String.format(Locale.getDefault(), "%.2f", totalNow - limit)}!")
            } else if (totalNow >= limit * 0.8) {
                _uiEventMessage.emit("⚠️ BUDGET WARNING: Category '$category' is close to its limit: \$${String.format(Locale.getDefault(), "%.2f", totalNow)} of \$${String.format(Locale.getDefault(), "%.2f", limit)} (>=80%)!")
            }
        }
    }

    // Database Actions: Expenses
    fun addExpense(amount: Double, category: String, description: String, timestamp: Long) {
        viewModelScope.launch {
            val expense = Expense(
                amount = amount,
                category = category,
                description = description,
                timestamp = timestamp
            )
            val id = repository.insert(expense)
            if (id > 0) {
                _uiEventMessage.emit("Expense added successfully")
                checkBudgetAlert(category, amount)
            } else {
                _uiEventMessage.emit("Failed to add expense")
            }
        }
    }

    fun updateExpense(id: Long, amount: Double, category: String, description: String, timestamp: Long) {
        viewModelScope.launch {
            val expense = Expense(
                id = id,
                amount = amount,
                category = category,
                description = description,
                timestamp = timestamp
            )
            repository.update(expense)
            _uiEventMessage.emit("Expense updated successfully")
            checkBudgetAlert(category, amount)
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.delete(expense)
            _uiEventMessage.emit("Expense deleted")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAll()
            _uiEventMessage.emit("All expenses data cleared")
        }
    }

    // Database Actions: Budget limits (Monthly spending target)
    fun setBudget(category: String, limit: Double) {
        viewModelScope.launch {
            repository.setBudget(Budget(category, limit))
            _uiEventMessage.emit("Budget set for $category")
            // Immediate check feedback
            checkBudgetAlert(category, 0.0)
        }
    }

    fun deleteBudget(category: String) {
        viewModelScope.launch {
            repository.deleteBudget(Budget(category, 0.0))
            _uiEventMessage.emit("Budget removed for $category")
        }
    }

    fun clearAllBudgets() {
        viewModelScope.launch {
            repository.clearAllBudgets()
            _uiEventMessage.emit("All budgets cleared")
        }
    }

    // Export Utilities
    fun exportToPdf(context: Context, outputStream: OutputStream) {
        viewModelScope.launch {
            try {
                val list = filteredExpenses.value
                val filterDesc = "Filters - Date Type: ${dateFilterType.value}, Category: ${selectedCategoryFilter.value}, Sort: ${sortBy.value}"
                PdfExporter.exportExpensesToPdf(context, list, filterDesc, outputStream)
                _uiEventMessage.emit("PDF report exported successfully")
            } catch (e: Exception) {
                e.printStackTrace()
                _uiEventMessage.emit("Failed to export PDF: ${e.localizedMessage}")
            }
        }
    }

    fun exportToCsv(outputStream: OutputStream) {
        viewModelScope.launch {
            try {
                val list = filteredExpenses.value
                CsvExporter.exportExpensesToCsv(list, outputStream)
                _uiEventMessage.emit("CSV report exported successfully")
            } catch (e: Exception) {
                e.printStackTrace()
                _uiEventMessage.emit("Failed to export CSV: ${e.localizedMessage}")
            }
        }
    }

    // Backup Utilities
    fun exportBackup(outputStream: OutputStream) {
        viewModelScope.launch {
            try {
                val list = allExpenses.value
                BackupHelper.exportBackup(list, outputStream)
                _uiEventMessage.emit("Local backup file exported successfully")
            } catch (e: Exception) {
                e.printStackTrace()
                _uiEventMessage.emit("Failed to export backup: ${e.localizedMessage}")
            }
        }
    }

    fun importBackup(inputStream: InputStream) {
        viewModelScope.launch {
            try {
                val list = BackupHelper.importBackup(inputStream)
                if (list != null) {
                    for (expense in list) {
                        repository.insert(expense)
                    }
                    _uiEventMessage.emit("Backup imported successfully. Loaded ${list.size} transactions.")
                } else {
                    _uiEventMessage.emit("Failed to parse backup file")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _uiEventMessage.emit("Failed to import backup: ${e.localizedMessage}")
            }
        }
    }
}
