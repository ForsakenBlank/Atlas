package com.forsakenblank.atlas.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

// one line of a bank export, money in is positive
data class BankRow(val day: LocalDate, val pence: Long, val description: String, val category: String?)

class BankImport(val rows: List<BankRow>, val skipped: Int, val problem: String?)

// splits one csv line, keeping commas inside quotes and "" as a quote
fun csvLine(line: String, separator: Char = ','): List<String> {
    val out = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < line.length) {
        val c = line[i]
        when {
            quoted && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                cell.append('"')
                i++
            }
            c == '"' -> quoted = !quoted
            c == separator && !quoted -> {
                out += cell.toString().trim()
                cell.clear()
            }
            else -> cell.append(c)
        }
        i++
    }
    out += cell.toString().trim()
    return out
}

private val dateFormats = listOf(
    "dd/MM/yyyy", "d/M/yyyy", "yyyy-MM-dd", "dd-MM-yyyy", "dd.MM.yyyy", "dd/MM/yy", "d MMM yyyy", "dd MMM yyyy",
    "d MMMM yyyy", "yyyy/MM/dd", "MM/dd/yyyy",
).map { DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it).toFormatter(Locale.UK) }

fun parseBankDate(text: String): LocalDate? {
    val clean = text.trim().substringBefore('T').substringBefore("  ").let { if (it.length > 10 && it[10] == ' ') it.take(10) else it }
    for (f in dateFormats) runCatching { return LocalDate.parse(clean, f) }
    return null
}

private fun header(cells: List<String>, vararg names: String): Int =
    cells.indexOfFirst { cell -> names.any { cell.trim().trim('"').equals(it, ignoreCase = true) } }

private fun money(text: String): Long? {
    var t = text.trim().replace("£", "").replace("GBP", "").replace(",", "").replace(" ", "")
    if (t.isEmpty()) return null
    var negative = false
    if (t.startsWith("(") && t.endsWith(")")) {
        negative = true
        t = t.drop(1).dropLast(1)
    }
    if (t.endsWith("CR", ignoreCase = true)) t = t.dropLast(2)
    if (t.endsWith("DR", ignoreCase = true)) {
        negative = true
        t = t.dropLast(2)
    }
    val pence = parsePence(t, allowNegative = true) ?: return null
    return if (negative) -kotlin.math.abs(pence) else pence
}

// reads exports from most UK banks: a date, then either one amount or paid out and paid in columns
fun parseBankCsv(text: String): BankImport {
    val lines = text.removePrefix("﻿").lines().filter { it.isNotBlank() }
    if (lines.isEmpty()) return BankImport(emptyList(), 0, "The file is empty")
    val separator = if (lines.first().count { it == ';' } > lines.first().count { it == ',' }) ';' else ','
    // some banks put a few lines of account details above the real header
    val headerAt = lines.take(15).indexOfFirst { line ->
        val cells = csvLine(line, separator).map { it.lowercase() }
        cells.any { it.contains("date") } && cells.any { it.contains("amount") || it.contains("paid") || it.contains("debit") || it.contains("money") || it.contains("value") }
    }
    if (headerAt < 0) return BankImport(emptyList(), 0, "Couldn't find a header row with a date and an amount")
    val head = csvLine(lines[headerAt], separator)
    val date = header(head, "Date", "Transaction Date", "Posted Date", "Posting Date", "Completed Date", "Started Date", "Value Date")
        .takeIf { it >= 0 } ?: head.indexOfFirst { it.lowercase().contains("date") }
    val amount = header(head, "Amount", "Value", "Amount (GBP)", "Transaction Amount")
    val paidOut = header(head, "Paid out", "Money Out", "Debit", "Debit Amount", "Out", "Withdrawals")
    val paidIn = header(head, "Paid in", "Money In", "Credit", "Credit Amount", "In", "Deposits")
    val description = header(head, "Description", "Name", "Payee", "Transaction Description", "Details", "Merchant", "Reference", "Memo", "Narrative")
    val category = header(head, "Category", "Type")
    if (date < 0 || (amount < 0 && paidOut < 0 && paidIn < 0)) return BankImport(emptyList(), 0, "Couldn't tell which columns hold the date and the amount")

    val rows = mutableListOf<BankRow>()
    var skipped = 0
    for (line in lines.drop(headerAt + 1)) {
        val cells = csvLine(line, separator)
        val day = cells.getOrNull(date)?.let(::parseBankDate)
        val pence = if (amount >= 0) {
            cells.getOrNull(amount)?.let(::money)
        } else {
            val out = cells.getOrNull(paidOut)?.let(::money)?.let { -kotlin.math.abs(it) }
            val inn = cells.getOrNull(paidIn)?.let(::money)?.let { kotlin.math.abs(it) }
            if (out == null && inn == null) null else (out ?: 0L) + (inn ?: 0L)
        }
        if (day == null || pence == null || pence == 0L) {
            skipped++
            continue
        }
        val name = cells.getOrNull(description)?.takeIf { it.isNotBlank() } ?: "Bank import"
        rows += BankRow(day, pence, name.take(80), cells.getOrNull(category)?.takeIf { it.isNotBlank() }?.take(40))
    }
    return BankImport(rows, skipped, if (rows.isEmpty()) "No transactions found in the file" else null)
}
