package com.swynex.expensetracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.swynex.expensetracker.TransactionViewModel
import com.swynex.expensetracker.data.TransactionEntity
import com.swynex.expensetracker.data.TransactionType
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

private val navItems = listOf(
    NavItem("home", "Home", Icons.Filled.Home),
    NavItem("history", "History", Icons.Filled.ReceiptLong),
    NavItem("reports", "Reports", Icons.Filled.BarChart),
    NavItem("settings", "Settings", Icons.Filled.Settings)
)

private data class NavItem(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseTrackerApp(
    viewModel: TransactionViewModel,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route ?: "splash"
    val showBottomBar = navItems.any { it.route == currentRoute }
    val topTitle = when (currentRoute) {
        "home" -> "Expense Tracker"
        "history" -> "Transactions"
        "reports" -> "Spending reports"
        "settings" -> "Settings"
        "add?transactionId={transactionId}" -> "Transaction"
        else -> ""
    }

    Scaffold(
        topBar = {
            if (topTitle.isNotEmpty()) {
                TopAppBar(
                    title = { Text(topTitle, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        if (currentRoute == "add?transactionId={transactionId}") {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "splash",
            modifier = Modifier.padding(padding)
        ) {
            composable("splash") {
                SplashScreen {
                    navController.navigate("home") {
                        popUpTo("splash") { inclusive = true }
                    }
                }
            }
            composable("home") {
                val transactions by viewModel.transactions.collectAsState()
                val summary by viewModel.summary.collectAsState()
                DashboardScreen(
                    transactions = transactions.take(5),
                    income = summary.income,
                    expenses = summary.expenses,
                    balance = summary.balance,
                    onAdd = { navController.navigate("add?transactionId=0") },
                    onSeeAll = { navController.navigate("history") }
                )
            }
            composable("history") {
                val transactions by viewModel.transactions.collectAsState()
                HistoryScreen(
                    transactions = transactions,
                    onEdit = { navController.navigate("add?transactionId=$it") },
                    onDelete = viewModel::delete
                )
            }
            composable("reports") {
                val transactions by viewModel.transactions.collectAsState()
                ReportsScreen(transactions)
            }
            composable("settings") {
                SettingsScreen(
                    darkMode = darkMode,
                    onDarkModeChange = onDarkModeChange,
                    onClear = viewModel::clearAll
                )
            }
            composable(
                route = "add?transactionId={transactionId}",
                arguments = listOf(navArgument("transactionId") {
                    type = NavType.LongType
                    defaultValue = 0L
                })
            ) { backStackEntry ->
                AddTransactionScreen(
                    transactionId = backStackEntry.arguments?.getLong("transactionId") ?: 0L,
                    viewModel = viewModel,
                    onFinished = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun SplashScreen(onContinue: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(700)
        onContinue()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppMark(Modifier.size(92.dp))
            Spacer(Modifier.height(18.dp))
            Text("Expense Tracker", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Make every rupee count", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppMark(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.AccountBalanceWallet,
            contentDescription = "Expense Tracker logo",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(48.dp)
        )
    }
}

@Composable
private fun DashboardScreen(
    transactions: List<TransactionEntity>,
    income: Double,
    expenses: Double,
    balance: Double,
    onAdd: () -> Unit,
    onSeeAll: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(22.dp)) {
                Text("Total balance", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f))
                Spacer(Modifier.height(8.dp))
                Text(formatRupees(balance), color = MaterialTheme.colorScheme.onPrimary, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryTile("Income", income, true, Modifier.weight(1f))
                    SummaryTile("Expenses", expenses, false, Modifier.weight(1f))
                }
            }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add transaction")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Recent transactions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onSeeAll) { Text("See all") }
        }
        if (transactions.isEmpty()) {
            EmptyState("Nothing recorded yet", "Add your first income or expense to see it here.")
        } else {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column {
                    transactions.forEachIndexed { index, transaction ->
                        TransactionRow(transaction)
                        if (index != transactions.lastIndex) {
                            Divider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SummaryTile(title: String, amount: Double, positive: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .14f)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (positive) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(title, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .85f))
        }
        Spacer(Modifier.height(6.dp))
        Text(formatRupees(amount), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HistoryScreen(
    transactions: List<TransactionEntity>,
    onEdit: (Long) -> Unit,
    onDelete: (Long, (Result<Unit>) -> Unit) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("All") }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    val visible = transactions.filter {
        filter == "All" ||
            (filter == "Income" && it.type == TransactionType.INCOME) ||
            (filter == "Expenses" && it.type == TransactionType.EXPENSE)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (statusMessage != null) {
            Text(statusMessage!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 14.dp)) {
            listOf("All", "Income", "Expenses").forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
            }
        }
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(if (transactions.isEmpty()) "No transactions yet" else "No matching transactions", "Your saved activity will appear here.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)) {
                items(visible, key = { it.id }) { transaction ->
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column {
                            TransactionRow(transaction)
                            Row(
                                Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onEdit(transaction.id) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp)); Text("Edit")
                                }
                                TextButton(onClick = { deleteId = transaction.id }) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp)); Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (deleteId != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Delete transaction?") },
            text = { Text("This transaction will be permanently removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    val id = deleteId
                    deleteId = null
                    if (id != null) {
                        onDelete(id) { result ->
                            statusMessage = result.exceptionOrNull()?.let {
                                "Could not delete the transaction. Please try again."
                            }
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun TransactionRow(transaction: TransactionEntity) {
    val income = transaction.type == TransactionType.INCOME
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape)
                .background(if (income) Color(0xFFE6F4EC) else Color(0xFFFFECE8)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (income) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                contentDescription = null,
                tint = if (income) Color(0xFF167D55) else Color(0xFFB64D3B),
                modifier = Modifier.size(20.dp)
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(transaction.category, fontWeight = FontWeight.SemiBold)
            Text(
                transaction.description.ifBlank { formatDate(transaction.date) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(
            (if (income) "+" else "−") + formatRupees(transaction.amount),
            color = if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTransactionScreen(
    transactionId: Long,
    viewModel: TransactionViewModel,
    onFinished: () -> Unit
) {
    var original by remember(transactionId) { mutableStateOf<TransactionEntity?>(null) }
    var type by rememberSaveable(transactionId) { mutableStateOf(TransactionType.EXPENSE) }
    var amount by rememberSaveable(transactionId) { mutableStateOf("") }
    var category by rememberSaveable(transactionId) { mutableStateOf("") }
    var description by rememberSaveable(transactionId) { mutableStateOf("") }
    var date by rememberSaveable(transactionId) { mutableStateOf(System.currentTimeMillis()) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    val categories = if (type == TransactionType.INCOME) {
        listOf("Salary", "Business", "Investment", "Gift", "Other")
    } else {
        listOf("Food", "Transport", "Shopping", "Bills", "Health", "Entertainment", "Other")
    }

    LaunchedEffect(transactionId) {
        if (transactionId > 0) {
            runCatching { viewModel.getById(transactionId) }
                .onSuccess { loaded ->
                    original = loaded
                    if (loaded != null) {
                        type = loaded.type
                        amount = loaded.amount.toString()
                        category = loaded.category
                        description = loaded.description
                        date = loaded.date
                    } else {
                        error = "This transaction could not be found."
                    }
                }
                .onFailure {
                    error = "Could not load this transaction. Please try again."
                }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { option ->
                FilterChip(
                    selected = type == option,
                    onClick = {
                        type = option
                        category = ""
                    },
                    label = { Text(if (option == TransactionType.INCOME) "Income" else "Expense") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        OutlinedTextField(
            value = amount,
            onValueChange = { value -> amount = value.filter { it.isDigit() || it == '.' }.take(12); error = null },
            label = { Text("Amount (₹)") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        )
        Box {
            OutlinedButton(onClick = { showCategoryMenu = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(category.ifBlank { "Choose category" }, Modifier.weight(1f))
                Text("⌄")
            }
            DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                categories.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item) },
                        onClick = { category = item; showCategoryMenu = false }
                    )
                }
            }
        }
        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(formatDate(date))
        }
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(100) },
            label = { Text("Description (optional)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(16.dp)
        )
        if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
        Button(
            onClick = {
                val parsedAmount = amount.toDoubleOrNull()
                error = when {
                    parsedAmount == null || !parsedAmount.isFinite() || parsedAmount <= 0.0 ->
                        "Enter an amount greater than zero."
                    category.isBlank() -> "Choose a category."
                    else -> null
                }
                if (error == null) {
                    viewModel.save(
                        TransactionEntity(
                            id = original?.id ?: 0L,
                            amount = parsedAmount!!,
                            type = type,
                            category = category,
                            date = date,
                            description = description.trim()
                        )
                    ) { result ->
                        result.onSuccess { saved = true }
                            .onFailure { error = "Could not save this transaction. Please try again." }
                    }
                }
            },
            enabled = transactionId == 0L || original != null,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (transactionId == 0L) "Save transaction" else "Update transaction")
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = date)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    date = dateState.selectedDateMillis ?: date
                    showDatePicker = false
                }) { Text("Choose date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState) }
    }
    if (saved) {
        AlertDialog(
            onDismissRequest = onFinished,
            title = { Text("Transaction saved") },
            text = { Text("Your ${type.name.lowercase(Locale.getDefault())} has been saved on this device.") },
            confirmButton = { TextButton(onClick = onFinished) { Text("Done") } }
        )
    }
}

@Composable
private fun ReportsScreen(transactions: List<TransactionEntity>) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val zone = remember { ZoneId.systemDefault() }
    val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val monthItems = transactions.filter { it.date >= start && it.date < end }
    val income = monthItems.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    val expenses = monthItems.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    val byCategory = monthItems.filter { it.type == TransactionType.EXPENSE }
        .groupBy { it.category }.mapValues { entry -> entry.value.sumOf { it.amount } }
        .toList().sortedByDescending { it.second }
    val maxCategoryAmount = byCategory.maxOfOrNull { it.second } ?: 0.0
    val monthLabel = month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " ${month.year}"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Previous month") }
                Text(monthLabel, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Filled.ArrowForward, contentDescription = "Next month") }
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp)) {
                Text("Monthly overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Income", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatRupees(income), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Expenses", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatRupees(expenses), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                MonthlyChart(income, expenses, Modifier.fillMaxWidth().height(150.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot("Income", MaterialTheme.colorScheme.primary)
                    LegendDot("Expenses", Color(0xFFE68A65))
                }
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp)) {
                Text("Category spending", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                if (byCategory.isEmpty()) {
                    Text("No expenses for this month.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    byCategory.forEach { (name, value) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, fontWeight = FontWeight.Medium)
                                    Text(formatRupees(value), fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(7.dp))
                                Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                    Box(
                                        Modifier.fillMaxWidth(if (maxCategoryAmount == 0.0) 0f else (value / maxCategoryAmount).toFloat())
                                            .height(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Net savings this month", fontWeight = FontWeight.Medium)
                Text(formatRupees(income - expenses), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MonthlyChart(income: Double, expenses: Double, modifier: Modifier = Modifier) {
    val maxValue = maxOf(income, expenses, 1.0)
    val green = MaterialTheme.colorScheme.primary
    val orange = Color(0xFFE68A65)
    Canvas(modifier.padding(12.dp)) {
        val base = size.height - 20.dp.toPx()
        val available = size.height - 38.dp.toPx()
        val barWidth = 42.dp.toPx()
        val gap = 20.dp.toPx()
        val startX = size.width / 2f - barWidth - gap / 2f
        val incomeHeight = (income / maxValue).toFloat() * available
        val expenseHeight = (expenses / maxValue).toFloat() * available
        drawLine(Color.LightGray.copy(alpha = .55f), androidx.compose.ui.geometry.Offset(0f, base), androidx.compose.ui.geometry.Offset(size.width, base), 1.dp.toPx())
        drawRoundRect(green, androidx.compose.ui.geometry.Offset(startX, base - incomeHeight), androidx.compose.ui.geometry.Size(barWidth, incomeHeight.coerceAtLeast(2.dp.toPx())), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
        drawRoundRect(orange, androidx.compose.ui.geometry.Offset(startX + barWidth + gap, base - expenseHeight), androidx.compose.ui.geometry.Size(barWidth, expenseHeight.coerceAtLeast(2.dp.toPx())), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsScreen(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onClear: ((Result<Unit>) -> Unit) -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                AppMark(Modifier.size(50.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Text("Expense Tracker", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Swynex Technologies · Version 1.0", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Dark mode", fontWeight = FontWeight.SemiBold)
                    Text("Use a darker color theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
            }
        }
        OutlinedButton(
            onClick = { confirmClear = true },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text("Clear all transactions", color = MaterialTheme.colorScheme.error)
        }
        if (status != null) Text(status!!, color = MaterialTheme.colorScheme.primary)
        Text(
            "Your transaction data is stored locally on this device. The app does not require an internet connection.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear transaction data?") },
            text = { Text("This permanently removes all transactions stored on this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClear { result ->
                        status = result.fold(
                            onSuccess = { "All transactions cleared." },
                            onFailure = { "Could not clear transactions. Please try again." }
                        )
                    }
                }) { Text("Clear data", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatRupees(amount: Double): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(amount)

private fun formatDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
