package com.forsakenblank.atlas.ui.money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.MoneyAccount
import com.forsakenblank.atlas.data.MoneyBill
import com.forsakenblank.atlas.data.MoneyBudget
import com.forsakenblank.atlas.data.MoneyEntry
import com.forsakenblank.atlas.data.Repeat
import com.forsakenblank.atlas.data.SavingsGoal
import com.forsakenblank.atlas.platform.platform
import com.forsakenblank.atlas.ui.LocalSnackbar
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.ColorRow
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.MenuHeader
import com.forsakenblank.atlas.ui.common.OutlinedButton
import com.forsakenblank.atlas.ui.common.SectionTitle
import com.forsakenblank.atlas.ui.common.TextButton
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.menu
import com.forsakenblank.atlas.ui.common.toItemColor
import com.forsakenblank.atlas.util.BankRow
import com.forsakenblank.atlas.util.label
import com.forsakenblank.atlas.util.parseBankCsv
import com.forsakenblank.atlas.util.parsePence
import com.forsakenblank.atlas.util.penceInput
import com.forsakenblank.atlas.util.pounds
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val shortDate = DateTimeFormatter.ofPattern("EEE d MMM")

// budgets for this month, bills coming up, savings goals and importing a bank export
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyPlan(accounts: List<MoneyAccount>, balances: Map<Long, Long>, entries: List<MoneyEntry>) {
    val app = atlasApp()
    val repo = app.repository
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val budgets by repo.budgets().collectAsState(initial = emptyList())
    val bills by repo.bills().collectAsState(initial = emptyList())
    val goals by repo.savingsGoals().collectAsState(initial = emptyList())
    var budgetDraft by remember { mutableStateOf<MoneyBudget?>(null) }
    var billDraft by remember { mutableStateOf<MoneyBill?>(null) }
    var goalDraft by remember { mutableStateOf<SavingsGoal?>(null) }
    var importing by remember { mutableStateOf<List<BankRow>?>(null) }
    val month = YearMonth.now()
    val spentByCategory = remember(entries) {
        entries.filter { it.transferId == null && it.amountPence < 0 && YearMonth.from(LocalDate.ofEpochDay(it.day)) == month }
            .groupBy { it.category?.trim()?.lowercase().orEmpty() }
            .mapValues { (_, list) -> -list.sumOf { it.amountPence } }
    }
    val categories = remember(entries) { entries.mapNotNull { it.category?.takeIf { c -> c.isNotBlank() && c != "Transfer" } }.distinct().take(12) }
    val pickFile = platform().rememberOpenBytes(listOf("csv", "txt")) { bytes, _ ->
        if (bytes == null) return@rememberOpenBytes
        val result = parseBankCsv(bytes.toString(Charsets.UTF_8))
        if (result.problem != null) {
            scope.launch { snackbar.showSnackbar(result.problem) }
        } else {
            importing = result.rows
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Budgets for ${month.month.name.lowercase().replaceFirstChar { it.uppercase() }}", Modifier.weight(1f))
                TextButton(onClick = { budgetDraft = MoneyBudget(category = "", limitPence = 0) }) { Text("Add") }
            }
        }
        if (budgets.isEmpty()) {
            item { Hint("Set how much a category like Food or Fun can spend each month. Entries with that category count towards it.") }
        }
        items(budgets, key = { "budget-${it.id}" }) { budget ->
            val spent = spentByCategory[budget.category.trim().lowercase()] ?: 0L
            val share = if (budget.limitPence > 0) spent / budget.limitPence.toFloat() else 0f
            val over = spent > budget.limitPence
            AtlasCard(
                Modifier.fillMaxWidth(),
                onClick = { budgetDraft = budget },
                menu = {
                    menu(MenuHeader(budget.category, "Budget")) {
                        item("Edit") { budgetDraft = budget }
                        item("Delete", danger = true) { scope.launch { repo.deleteBudget(budget.id) } }
                    }
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row {
                        Text(budget.category, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${pounds(spent)} of ${pounds(budget.limitPence)}", color = if (over) Spent else MaterialTheme.colorScheme.onSurface)
                    }
                    LinearProgressIndicator(
                        progress = { share.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (over) Spent else if (share > 0.8f) Color(0xFFF59E0B) else MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        if (over) "${pounds(spent - budget.limitPence)} over" else "${pounds(budget.limitPence - spent)} left this month",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Bills and subscriptions", Modifier.weight(1f))
                TextButton(onClick = { billDraft = MoneyBill(name = "", amountPence = 0, accountId = accounts.firstOrNull()?.id, nextDay = LocalDate.now().toEpochDay()) }) { Text("Add") }
            }
        }
        if (bills.isEmpty()) {
            item { Hint("Rent, phone, Netflix. Atlas reminds you on the day and Pay adds the spending and moves it to the next time.") }
        } else {
            val monthly = bills.sumOf { b ->
                when (b.repeatRule) {
                    Repeat.WEEKLY -> b.amountPence * 52 / 12
                    Repeat.FORTNIGHTLY -> b.amountPence * 26 / 12
                    Repeat.YEARLY -> b.amountPence / 12
                    Repeat.DAILY -> b.amountPence * 365 / 12
                    Repeat.WEEKDAYS -> b.amountPence * 261 / 12
                    else -> b.amountPence
                }
            }
            item { Hint("About ${pounds(monthly)} a month in total") }
        }
        items(bills.sortedBy { it.nextDay }, key = { "bill-${it.id}" }) { bill ->
            val due = LocalDate.ofEpochDay(bill.nextDay)
            val late = due < LocalDate.now()
            AtlasCard(
                Modifier.fillMaxWidth(),
                onClick = { billDraft = bill },
                menu = {
                    menu(MenuHeader(bill.name, pounds(bill.amountPence))) {
                        item("Pay now") { scope.launch { repo.payBill(bill, bill.accountId ?: accounts.first().id) } }
                        item("Skip this one") { scope.launch { repo.skipBill(bill) } }
                        item("Edit") { billDraft = bill }
                        separator()
                        item("Delete", danger = true) { scope.launch { repo.deleteBill(bill.id) } }
                    }
                },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(bill.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            (if (late) "Was due " else "Next ") + due.format(shortDate) + " · " + bill.repeatRule.label().lowercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (late) Spent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(pounds(bill.amountPence), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        val account = bill.accountId ?: accounts.firstOrNull()?.id ?: return@TextButton
                        scope.launch {
                            repo.payBill(bill, account)
                            snackbar.showSnackbar("Paid ${bill.name}, next one ${bill.repeatRule.label().lowercase()}")
                        }
                    }, enabled = accounts.isNotEmpty()) { Text("Pay") }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Savings goals", Modifier.weight(1f))
                TextButton(onClick = { goalDraft = SavingsGoal(name = "", targetPence = 0) }) { Text("Add") }
            }
        }
        if (goals.isEmpty()) {
            item { Hint("Saving for a holiday or a new phone? Link it to a savings account or add to it by hand.") }
        }
        items(goals, key = { "goal-${it.id}" }) { goal ->
            val saved = goal.accountId?.let { balances[it] } ?: goal.savedPence
            val share = if (goal.targetPence > 0) saved / goal.targetPence.toFloat() else 0f
            val color = goal.color.toItemColor(MaterialTheme.colorScheme.primary)
            AtlasCard(
                Modifier.fillMaxWidth(),
                onClick = { goalDraft = goal },
                menu = {
                    menu(MenuHeader(goal.name, "Savings goal")) {
                        item("Edit") { goalDraft = goal }
                        item("Delete", danger = true) { scope.launch { repo.deleteGoal(goal.id) } }
                    }
                },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row {
                        Text(goal.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${(share * 100).toInt().coerceAtMost(999)}%", color = color, fontWeight = FontWeight.Medium)
                    }
                    LinearProgressIndicator(progress = { share.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = color)
                    val left = goal.targetPence - saved
                    val deadline = goal.deadline?.let { LocalDate.ofEpochDay(it) }
                    val perMonth = deadline?.let {
                        val months = java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.now(), YearMonth.from(it)).coerceAtLeast(1)
                        if (left > 0) " · ${pounds(left / months)} a month to make it" else null
                    }.orEmpty()
                    Text(
                        "${pounds(saved)} of ${pounds(goal.targetPence)}" + (deadline?.let { " by ${it.format(shortDate)}" } ?: "") + perMonth,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionTitle("Import")
            Spacer(Modifier.size(6.dp))
            OutlinedButton(onClick = pickFile, enabled = accounts.isNotEmpty()) {
                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import a bank export (CSV)")
            }
            Hint("Most UK banks let you download your statement as a CSV file. Atlas reads the date, amount and description.")
        }
    }

    budgetDraft?.let { draft ->
        BudgetDialog(draft, categories, onDismiss = { budgetDraft = null }) {
            scope.launch { repo.saveBudget(it) }
            budgetDraft = null
        }
    }
    billDraft?.let { draft ->
        BillDialog(draft, accounts, categories, onDismiss = { billDraft = null }) {
            scope.launch { repo.saveBill(it) }
            billDraft = null
        }
    }
    goalDraft?.let { draft ->
        GoalDialog(draft, accounts, onDismiss = { goalDraft = null }) {
            scope.launch { repo.saveGoal(it) }
            goalDraft = null
        }
    }
    importing?.let { rows ->
        ImportDialog(rows, accounts, entries, onDismiss = { importing = null }) { accountId, chosen ->
            importing = null
            scope.launch {
                repo.importMoneyEntries(chosen.map { MoneyEntry(accountId = accountId, day = it.day.toEpochDay(), amountPence = it.pence, category = it.category, note = it.description) })
                snackbar.showSnackbar("Imported ${chosen.size} entries")
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MoneyField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12)) },
        label = { Text(label) },
        prefix = { Text("£") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetDialog(draft: MoneyBudget, categories: List<String>, onDismiss: () -> Unit, onSave: (MoneyBudget) -> Unit) {
    var category by remember { mutableStateOf(draft.category) }
    var limit by remember { mutableStateOf(if (draft.limitPence > 0) penceInput(draft.limitPence) else "") }
    val pence = parsePence(limit)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == 0L) "New budget" else "Edit budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = category, onValueChange = { category = it.take(40) }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (categories.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                    }
                }
                MoneyField(limit, { limit = it }, "Most to spend a month")
            }
        },
        confirmButton = {
            TextButton(enabled = category.isNotBlank() && pence != null && pence > 0, onClick = { onSave(draft.copy(category = category.trim(), limitPence = pence ?: 0)) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillDialog(draft: MoneyBill, accounts: List<MoneyAccount>, categories: List<String>, onDismiss: () -> Unit, onSave: (MoneyBill) -> Unit) {
    var name by remember { mutableStateOf(draft.name) }
    var amount by remember { mutableStateOf(if (draft.amountPence > 0) penceInput(draft.amountPence) else "") }
    var repeat by remember { mutableStateOf(draft.repeatRule.takeIf { it != Repeat.NONE } ?: Repeat.MONTHLY) }
    var account by remember { mutableStateOf(draft.accountId) }
    var category by remember { mutableStateOf(draft.category.orEmpty()) }
    var remind by remember { mutableStateOf(draft.remind) }
    var dayText by remember { mutableStateOf(LocalDate.ofEpochDay(draft.nextDay).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))) }
    val day = com.forsakenblank.atlas.util.parseBankDate(dayText)
    val pence = parsePence(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == 0L) "New bill" else "Edit bill") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                MoneyField(amount, { amount = it }, "Amount")
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { dayText = it.take(10) },
                    label = { Text("Next due, like 01/01/2027") },
                    singleLine = true,
                    isError = day == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Comes round", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Repeat.WEEKLY, Repeat.FORTNIGHTLY, Repeat.MONTHLY, Repeat.YEARLY).forEach { r ->
                        FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r.label()) })
                    }
                }
                if (accounts.size > 1) {
                    Text("Paid from", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.forEach { a -> FilterChip(selected = account == a.id, onClick = { account = a.id }, label = { Text(a.name) }) }
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it.take(40) }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (categories.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.take(6).forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind me on the day", modifier = Modifier.weight(1f))
                    Switch(checked = remind, onCheckedChange = { remind = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && pence != null && pence > 0 && day != null,
                onClick = {
                    onSave(
                        draft.copy(
                            name = name.trim(), amountPence = pence ?: 0, repeatRule = repeat, accountId = account ?: accounts.firstOrNull()?.id,
                            category = category.trim().ifEmpty { null }, remind = remind, nextDay = day!!.toEpochDay(),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalDialog(draft: SavingsGoal, accounts: List<MoneyAccount>, onDismiss: () -> Unit, onSave: (SavingsGoal) -> Unit) {
    var name by remember { mutableStateOf(draft.name) }
    var target by remember { mutableStateOf(if (draft.targetPence > 0) penceInput(draft.targetPence) else "") }
    var saved by remember { mutableStateOf(if (draft.savedPence > 0) penceInput(draft.savedPence) else "") }
    var account by remember { mutableStateOf(draft.accountId) }
    var color by remember { mutableStateOf(draft.color) }
    var deadline by remember { mutableStateOf(draft.deadline?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) }.orEmpty()) }
    val targetPence = parsePence(target)
    val deadlineDay = deadline.takeIf { it.isNotBlank() }?.let { com.forsakenblank.atlas.util.parseBankDate(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == 0L) "New savings goal" else "Edit savings goal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("What it is for") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                MoneyField(target, { target = it }, "Target")
                Text("Counts", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = account == null, onClick = { account = null }, label = { Text("What I type in") })
                    accounts.forEach { a -> FilterChip(selected = account == a.id, onClick = { account = a.id }, label = { Text("${a.name}'s balance") }) }
                }
                if (account == null) MoneyField(saved, { saved = it }, "Saved so far")
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it.take(10) },
                    label = { Text("By when, optional, like 01/08/2027") },
                    singleLine = true,
                    isError = deadline.isNotBlank() && deadlineDay == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                ColorRow(selected = color, onSelect = { color = it })
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && targetPence != null && targetPence > 0 && (deadline.isBlank() || deadlineDay != null),
                onClick = {
                    onSave(
                        draft.copy(
                            name = name.trim(), targetPence = targetPence ?: 0, accountId = account,
                            savedPence = if (account == null) parsePence(saved) ?: 0 else draft.savedPence,
                            color = color, deadline = deadlineDay?.toEpochDay(),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// shows what is in the file before anything is added, rows already in the account are left unticked
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportDialog(rows: List<BankRow>, accounts: List<MoneyAccount>, entries: List<MoneyEntry>, onDismiss: () -> Unit, onImport: (Long, List<BankRow>) -> Unit) {
    var account by remember { mutableStateOf(accounts.first().id) }
    val existing = remember(entries, account) {
        entries.filter { it.accountId == account }.map { Triple(it.day, it.amountPence, it.note.orEmpty().lowercase()) }.toSet()
    }
    val fresh = rows.filter { Triple(it.day.toEpochDay(), it.pence, it.description.lowercase()) !in existing }
    val dupes = rows.size - fresh.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import ${rows.size} transactions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Into", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { a -> FilterChip(selected = account == a.id, onClick = { account = a.id }, label = { Text(a.name) }) }
                }
                val incoming = fresh.filter { it.pence > 0 }.sumOf { it.pence }
                val outgoing = -fresh.filter { it.pence < 0 }.sumOf { it.pence }
                Text("${fresh.size} new: ${pounds(incoming)} in, ${pounds(outgoing)} out" + if (dupes > 0) ". $dupes already in Atlas are left out." else ".")
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(fresh.take(200)) { row ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(row.day.format(DateTimeFormatter.ofPattern("d MMM")), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(56.dp))
                            Text(row.description, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pounds(row.pence), style = MaterialTheme.typography.bodySmall, color = if (row.pence < 0) Spent else Earned)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = fresh.isNotEmpty(), onClick = { onImport(account, fresh) }) { Text("Import ${fresh.size}") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
