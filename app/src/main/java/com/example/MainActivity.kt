package com.example

import android.app.DatePickerDialog
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Expense
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ExpenseViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val viewModel: ExpenseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                val context = LocalContext.current
                
                // Collect state-driven system events to trigger Toast feedbacks
                LaunchedEffect(Unit) {
                    viewModel.uiEventMessage.collect { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }

                MainScreen(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(viewModel: ExpenseViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Launchers for Native Storage Access Framework (SAF) Document Creators / Openers
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it)?.use { stream ->
                    viewModel.exportToCsv(stream)
                }
            } catch (e: Exception) {
                viewModel.showToastMessage("Failed to write CSV: ${e.localizedMessage}")
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it)?.use { stream ->
                    viewModel.exportToPdf(context, stream)
                }
            } catch (e: Exception) {
                viewModel.showToastMessage("Failed to write PDF: ${e.localizedMessage}")
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it)?.use { stream ->
                    viewModel.exportBackup(stream)
                }
            } catch (e: Exception) {
                viewModel.showToastMessage("Failed to write backup: ${e.localizedMessage}")
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    viewModel.importBackup(stream)
                }
            } catch (e: Exception) {
                viewModel.showToastMessage("Failed to read backup: ${e.localizedMessage}")
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("bottom_nav_bar"),
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { viewModel.setCurrentTab(0) },
                    icon = { Icon(Icons.Default.TrendingDown, contentDescription = "Expenses") },
                    label = { Text("Expenses") },
                    modifier = Modifier.testTag("nav_tab_expenses")
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { viewModel.setCurrentTab(1) },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Budgets") },
                    label = { Text("Budgets") },
                    modifier = Modifier.testTag("nav_tab_budgets")
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { viewModel.setCurrentTab(2) },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Reports") },
                    label = { Text("Reports") },
                    modifier = Modifier.testTag("nav_tab_reports")
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { viewModel.setCurrentTab(3) },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Vault & Backup") },
                    label = { Text("Vault") },
                    modifier = Modifier.testTag("nav_tab_backup")
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (currentTab) {
                0 -> ExpensesTab(viewModel = viewModel)
                1 -> BudgetsTab(viewModel = viewModel)
                2 -> ReportsTab(
                    viewModel = viewModel,
                    onExportPdf = {
                        val simpleDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        createPdfLauncher.launch("expenses_report_$simpleDate.pdf")
                    },
                    onExportCsv = {
                        val simpleDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        createCsvLauncher.launch("expenses_record_$simpleDate.csv")
                    }
                )
                3 -> VaultTab(
                    viewModel = viewModel,
                    onExportBackup = {
                        val simpleDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        createBackupLauncher.launch("expense_db_backup_$simpleDate.json")
                    },
                    onImportBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "application/octet-stream"))
                    }
                )
            }
        }
    }
}

// ---------------------- EXPENSES LIST TAB (WITH DYNAMIC FILTERS & SORT) ----------------------

@Composable
fun ExpensesTab(viewModel: ExpenseViewModel) {
    val search by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filteredList by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val selectedCat by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val dateFilterType by viewModel.dateFilterType.collectAsStateWithLifecycle()
    val customStart by viewModel.customStartDate.collectAsStateWithLifecycle()
    val customEnd by viewModel.customEndDate.collectAsStateWithLifecycle()
    val minAmt by viewModel.minAmount.collectAsStateWithLifecycle()
    val maxAmt by viewModel.maxAmount.collectAsStateWithLifecycle()
    val sortBy by viewModel.sortBy.collectAsStateWithLifecycle()
    val sortAscending by viewModel.sortAscending.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var filtersExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val currencyFormatter = remember { NumberFormat.getCurrencyInstance(Locale.US) }
    val totalSum = remember(filteredList) { filteredList.sumOf { it.amount } }

    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .padding(16.dp)
        ) {
            // Elegant Header Block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Daily Expenses",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Secure local offline tracker",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Filter Expand Button
                    FilledIconButton(
                        onClick = { filtersExpanded = !filtersExpanded },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (filtersExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("toggle_filters_btn")
                    ) {
                        Icon(
                            imageVector = if (filtersExpanded) Icons.Default.FilterListOff else Icons.Default.FilterList,
                            contentDescription = "Expand Advanced Filters"
                        )
                    }

                    // Add Button (FAB Style but top row accent)
                    FilledTonalButton(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_expense_top_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Dynamic Live Metric Spending Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "FILTERED SPENT TOTAL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currencyFormatter.format(totalSum),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Showing ${filteredList.size} item(s)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // Quick Search Query Input
            OutlinedTextField(
                value = search,
                onValueChange = { viewModel.setSearchQuery(it) },
                label = { Text("Search description...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Icon") },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_field"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Advanced Expanding Filter and Sorting Options
            AnimatedVisibility(
                visible = filtersExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("advanced_filters_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Title row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Advanced Filter Matrix",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = { viewModel.resetAllFilters() },
                                modifier = Modifier.testTag("reset_filters_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset All", fontSize = 11.sp)
                            }
                        }

                        // Date Range Row Selection
                        Text("1. Timeline Allocations", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val dates = listOf("All", "Daily", "Weekly", "Monthly", "Custom")
                            dates.forEach { type ->
                                FilterChip(
                                    selected = dateFilterType == type,
                                    onClick = { viewModel.setDateFilterType(type) },
                                    label = { Text(type) },
                                    modifier = Modifier.testTag("chip_date_$type")
                                )
                            }
                        }

                        // Custom Date Pickers Area (visible only when custom is selected)
                        if (dateFilterType == "Custom") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Start bound
                                OutlinedButton(
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { if (customStart != null) timeInMillis = customStart!! }
                                        DatePickerDialog(context, { _, y, m, d ->
                                            val sel = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }
                                            viewModel.setCustomDateRange(sel.timeInMillis, customEnd)
                                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (customStart != null) "From: " + dateFormatter.format(Date(customStart!!)) else "Choose Start Date",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // End bound
                                OutlinedButton(
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { if (customEnd != null) timeInMillis = customEnd!! }
                                        DatePickerDialog(context, { _, y, m, d ->
                                            val sel = Calendar.getInstance().apply { set(y, m, d, 23, 59, 59) }
                                            viewModel.setCustomDateRange(customStart, sel.timeInMillis)
                                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (customEnd != null) "To: " + dateFormatter.format(Date(customEnd!!)) else "Choose End Date",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Categories selections
                        Text("2. Category Targets", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedCat == "All",
                                onClick = { viewModel.setSelectedCategoryFilter("All") },
                                label = { Text("All Categories") }
                            )
                            viewModel.standardCategories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCat == cat,
                                    onClick = { viewModel.setSelectedCategoryFilter(cat) },
                                    label = { Text(cat) },
                                    modifier = Modifier.testTag("filter_chip_$cat")
                                )
                            }
                        }

                        // Amount Limit Box Bounds (Min and Max Amount inputs)
                        Text("3. Amount Threshold Bounds ($)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = if (minAmt != null) minAmt.toString() else "",
                                onValueChange = {
                                    val d = it.toDoubleOrNull()
                                    viewModel.setMinAmount(d)
                                },
                                label = { Text("Min ($)", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = if (maxAmt != null) maxAmt.toString() else "",
                                onValueChange = {
                                    val d = it.toDoubleOrNull()
                                    viewModel.setMaxAmount(d)
                                },
                                label = { Text("Max ($)", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }

                        // Sorting Options Direction & Criterion
                        Text("4. Sort Arrangement Engine", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val opts = listOf("Date", "Amount", "Description")
                                opts.forEach { opt ->
                                    FilterChip(
                                        selected = sortBy == opt,
                                        onClick = { viewModel.setSorting(opt, sortAscending) },
                                        label = { Text(opt) },
                                        modifier = Modifier.testTag("sort_chip_$opt")
                                    )
                                }
                            }

                            // Inverse Toggle (Ascending or Descending)
                            IconButton(
                                onClick = { viewModel.setSorting(sortBy, !sortAscending) },
                                modifier = Modifier.testTag("toggle_ascending_btn")
                            ) {
                                Icon(
                                    imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = "Toggle Ascending Descending Order",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Main List or Empty State
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "No Expenses Icon",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No recorded expenses matched criteria.",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap 'Add' on top right to record items or relax filter restrictions!",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("expenses_lazy_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList) { expense ->
                        ExpenseItemRow(
                            expense = expense,
                            currencyFormatter = currencyFormatter,
                            onEdit = { editingExpense = expense },
                            onDelete = { viewModel.deleteExpense(expense) }
                        )
                    }
                }
            }
        }

        // Floating Action Button as a secondary convenient trigger
        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("add_expense_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Expense")
        }
    }

    // Add dialog
    if (showAddDialog) {
        ExpenseAddEditDialog(
            categories = viewModel.standardCategories,
            onDismiss = { showAddDialog = false },
            onSave = { amount, category, desc, timestamp ->
                viewModel.addExpense(amount, category, desc, timestamp)
                showAddDialog = false
            }
        )
    }

    // Edit dialog
    if (editingExpense != null) {
        ExpenseAddEditDialog(
            categories = viewModel.standardCategories,
            editingExpense = editingExpense,
            onDismiss = { editingExpense = null },
            onSave = { amount, category, desc, timestamp ->
                editingExpense?.let {
                    viewModel.updateExpense(it.id, amount, category, desc, timestamp)
                }
                editingExpense = null
            }
        )
    }
}

@Composable
fun ExpenseItemRow(
    expense: Expense,
    currencyFormatter: NumberFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateString = remember(expense.timestamp) {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        sdf.format(Date(expense.timestamp))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_card_${expense.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Category graphic and descriptive header
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Large circular visual icon representation
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val firstChar = expense.category.lastOrNull()?.toString() ?: ""
                    Text(
                        text = firstChar,
                        fontSize = 18.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = expense.description.ifEmpty { "no description" },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cleanedCategoryString(expense.category),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "•  $dateString",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // Edit Actions and Amount Text
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = currencyFormatter.format(expense.amount),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_button_${expense.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Action",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_button_${expense.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Action",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// ---------------------- BUDGETS FEATURES TAB (NEW!) ----------------------

@Composable
fun BudgetsTab(viewModel: ExpenseViewModel) {
    val budgetProgressList by viewModel.budgetProgressList.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedCategory by remember { mutableStateOf(viewModel.standardCategories.first()) }
    var limitStr by remember { mutableStateOf("") }

    val currencyFormatter = remember { NumberFormat.getCurrencyInstance(Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Title block
        Column {
            Text(
                text = "Monthly Spending Budgets",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Set limits per category to keep your spendings secure & private Offline",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Budget Setup Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("budget_setup_card"),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Configure Budget Target",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                // Select category chip row
                Text(
                    text = "Select Category",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    viewModel.standardCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("budget_setup_chip_$cat")
                        )
                    }
                }

                // Limit amount field
                OutlinedTextField(
                    value = limitStr,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                            limitStr = input
                        }
                    },
                    label = { Text("Monthly Budget limitAmount ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("budget_limit_input"),
                    shape = RoundedCornerShape(10.dp)
                )

                Button(
                    onClick = {
                        val limit = limitStr.toDoubleOrNull()
                        if (limit == null || limit <= 0.0) {
                            Toast.makeText(context, "Please enter a valid positive budget amount.", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.setBudget(selectedCategory, limit)
                            limitStr = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_budget_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Budget")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Target Limit")
                }
            }
        }

        // Budget list title
        Text(
            text = "Categories Progress Overview",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (budgetProgressList.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.AccountBalanceWallet,
                            contentDescription = "No budgets set",
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "No budget limits set yet.",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Define some target category brackets on top to track real-time allocations.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                budgetProgressList.forEach { p ->
                    BudgetProgressCard(
                        p = p,
                        currencyFormatter = currencyFormatter,
                        onDeleteBudget = { viewModel.deleteBudget(p.category) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun BudgetProgressCard(
    p: ExpenseViewModel.CategoryBudgetProgress,
    currencyFormatter: NumberFormat,
    onDeleteBudget: () -> Unit
) {
    val progressFraction = (p.percent / 100.0).coerceIn(0.0, 1.0).toFloat()

    val progressColor = when {
        p.isExceeded -> Color(0xFFEF4444) // Intense Custom Red
        p.isNearLimit -> Color(0xFFF59E0B) // Amber Warning Orange
        else -> Color(0xFF10B981) // Safe Emerald Green
    }

    val containerColor = when {
        p.isExceeded -> Color(0xFFEF4444).copy(alpha = 0.08f)
        p.isNearLimit -> Color(0xFFF59E0B).copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    }

    val outlineColor = when {
        p.isExceeded -> Color(0xFFEF4444).copy(alpha = 0.3f)
        p.isNearLimit -> Color(0xFFF59E0B).copy(alpha = 0.3f)
        else -> Color.Transparent
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_progress_card_${p.category}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (outlineColor != Color.Transparent) BorderStroke(1.dp, outlineColor) else null
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(progressColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = p.category.lastOrNull()?.toString() ?: "🏷️",
                            fontSize = 16.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = p.category,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Delete Budget Icon
                IconButton(
                    onClick = onDeleteBudget,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("delete_budget_btn_${p.category}")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Remove Budget Limit",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Spending breakdown and details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${currencyFormatter.format(p.currentSpend)} Spent",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = if (p.isExceeded) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "allocated out of ${currencyFormatter.format(p.budgetLimit)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Percentage Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(progressColor.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${String.format(Locale.getDefault(), "%.1f", p.percent)}%",
                        color = progressColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Progress Bar Graphic representation
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = progressColor,
                trackColor = progressColor.copy(alpha = 0.15f)
            )

            // Dynamic warnings inside progress cards
            if (p.isExceeded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Alert Warning limit exceeded",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Exceeded by ${currencyFormatter.format(p.currentSpend - p.budgetLimit)} this month!",
                        color = Color(0xFFEF4444),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
            } else if (p.isNearLimit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Warning near limit",
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Threshold Limit Exceeded >= 80% with caution!",
                        color = Color(0xFFF59E0B),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

// ---------------------- REPORTS TAB WITH CUSTOM VISUAL CANVAS ----------------------

@Composable
fun ReportsTab(
    viewModel: ExpenseViewModel,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    val filteredList by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val allExpensesList by viewModel.allExpenses.collectAsStateWithLifecycle()
    val dateFilterType by viewModel.dateFilterType.collectAsStateWithLifecycle()
    val customStart by viewModel.customStartDate.collectAsStateWithLifecycle()
    val customEnd by viewModel.customEndDate.collectAsStateWithLifecycle()
    val minAmt by viewModel.minAmount.collectAsStateWithLifecycle()
    val maxAmt by viewModel.maxAmount.collectAsStateWithLifecycle()
    val sortBy by viewModel.sortBy.collectAsStateWithLifecycle()
    val selectedCat by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()

    val currencyFormatter = remember { NumberFormat.getCurrencyInstance(Locale.US) }
    val totalSum = remember(filteredList) { filteredList.sumOf { it.amount } }

    val categoryAggregates = remember(filteredList) {
        filteredList.groupBy { it.category }
            .mapValues { group -> group.value.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Reports & Summaries",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Analyze allocations and generate premium offline document exports",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "FILTERED LEDGER SPEND",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = currencyFormatter.format(totalSum),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Representing ${filteredList.size} itemized and active filter ledger entries",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }

        // GRAPHICAL VISUAL STATE - Custom drawn Pie/Donut Chart using Canvas!
        if (filteredList.isNotEmpty() && totalSum > 0) {
            Text(
                text = "Allocation Chart breakdown",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Custom Donut Canvas
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            var startAngle = -90f
                            // Group colors representation
                            val segmentColors = listOf(
                                Color(0xFF3B82F6), // Blue
                                Color(0xFF10B981), // Green
                                Color(0xFFEF4444), // Red
                                Color(0xFFF59E0B), // Yellow
                                Color(0xFF8B5CF6), // Purple
                                Color(0xFFEC4899), // Pink
                                Color(0xFF14B8A6), // Teal
                                Color(0xFFF97316), // Orange
                                Color(0xFF64748B)  // Slate/Gray
                            )

                            categoryAggregates.forEachIndexed { idx, pair ->
                                val sweepAmount = ((pair.second / totalSum) * 360f).toFloat()
                                val color = segmentColors[idx % segmentColors.size]

                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweepAmount,
                                    useCenter = false,
                                    style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round),
                                    size = Size(size.width, size.height)
                                )
                                startAngle += sweepAmount
                            }
                        }

                        // Inside text
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Filtered Total", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = currencyFormatter.format(totalSum),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Legends / List view of category breakdown percentage
                    categoryAggregates.forEachIndexed { idx, pair ->
                        val pct = ((pair.second / totalSum) * 100f)
                        val segmentColors = listOf(
                            Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFEF4444),
                            Color(0xFFF59E0B), Color(0xFF8B5CF6), Color(0xFFEC4899),
                            Color(0xFF14B8A6), Color(0xFFF97316), Color(0xFF64748B)
                        )
                        val color = segmentColors[idx % segmentColors.size]

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = pair.first,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row {
                                Text(
                                    text = "${String.format(Locale.getDefault(), "%.1f", pct)}%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = currencyFormatter.format(pair.second),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // DOCUMENT FILE EXPORT SECTION
        Text(
            text = "Generate Reports & Documents",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Export the current filtered / sorted view as standard CSV tables or elegant ledger PDFs safely onto your device storage",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onExportPdf,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_pdf_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = "PDF Icon")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export PDF")
            }

            OutlinedButton(
                onClick = onExportCsv,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_csv_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = "CSV Icon")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export CSV")
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}

// ---------------------- SECURE CONFIG & LOCAL VAULT TAB ----------------------

@Composable
fun VaultTab(
    viewModel: ExpenseViewModel,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val allExpenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Vault & Local Backup",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "100% offline, zero-network security paradigm for absolute financial privacy",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Privacy badge card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Shield Verified",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Zero Data Shared",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "All database files are stored inside secure, encrypted sandboxed storage on Android where external apps cannot access them.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Backup and Restore Management block
        Text(
            text = "Offline JSON Backup",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Export regular ledger backups to your local directories or Google Drive (Cloud Backup). Import at any time to recover full data safely.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Active Local Database Size", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${allExpenses.size} items recorded", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Icon(Icons.Default.Settings, contentDescription = "Database Icon", tint = MaterialTheme.colorScheme.primary)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Export trigger
                    Button(
                        onClick = onExportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_export_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        enabled = allExpenses.isNotEmpty()
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Backup Export")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Backup", fontSize = 12.sp)
                    }

                    // Import trigger
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_import_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = "Backup Import")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load Backup", fontSize = 12.sp)
                    }
                }
            }
        }

        // Dangerous Zone (destructive acts)
        Text(
            text = "Destructive Zone",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.error
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Factory Reset Storage",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "This operation will completely wipe clean the secure local SQLite database cache. This action is fully irreversible.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.testTag("reset_data_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Hard Reset All Expenses")
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))
    }

    // Hard reset confirmation dialog
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Hard Reset Ledger Database?") },
            text = { Text("Are you absolutely sure you want to clear all ${allExpenses.size} expenses? You cannot undo this without a backup.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllData()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("reset_confirm_yes")
                ) {
                    Text("Yes, Wipe Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ---------------------- GENERIC UTILITIES & DIALOGS ----------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseAddEditDialog(
    categories: List<String>,
    editingExpense: Expense? = null,
    onDismiss: () -> Unit,
    onSave: (amount: Double, category: String, description: String, timestamp: Long) -> Unit
) {
    val context = LocalContext.current
    val isEditing = editingExpense != null

    var amountStr by remember { mutableStateOf(editingExpense?.amount?.toString() ?: "") }
    var description by remember { mutableStateOf(editingExpense?.description ?: "") }
    var selectedCategory by remember { mutableStateOf(editingExpense?.category ?: categories.first()) }
    var timestamp by remember { mutableStateOf(editingExpense?.timestamp ?: System.currentTimeMillis()) }

    val formattedDateString = remember(timestamp) {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_edit_dialog_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (isEditing) "Edit Record" else "New Expense Record",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                // Amount Text Field (Numeric Keypad)
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { input ->
                        // Validate inputs to only allow decimals
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                            amountStr = input
                        }
                    },
                    label = { Text("Amount ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_amount_field"),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                // Category selection list headers
                Text(
                    text = "Category Allocations",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Flow row of horizontal selection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("dialog_chip_$cat")
                        )
                    }
                }

                // Description details Optional
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (e.g., Groceries, Transport...)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_description_field"),
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )

                // Simple date selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Record Date", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formattedDateString, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val calendar = Calendar.getInstance().apply { timeInMillis = timestamp }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val selCal = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, day)
                                    }
                                    timestamp = selCal.timeInMillis
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                             ).show()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Change Date")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                // Action controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = {
                            val amount = amountStr.toDoubleOrNull()
                            if (amount == null || amount <= 0.0) {
                                Toast.makeText(context, "Please enter a valid amount.", Toast.LENGTH_SHORT).show()
                            } else {
                                onSave(amount, selectedCategory, description, timestamp)
                            }
                        },
                        modifier = Modifier.testTag("dialog_save_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (isEditing) "Save Changes" else "Add Item")
                    }
                }
            }
        }
    }
}

private fun cleanedCategoryString(categoryWithEmoji: String): String {
    return categoryWithEmoji
}
