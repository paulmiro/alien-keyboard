package de.paulmiro.alienkeyboard.core.data

/** Minimal RFC 4180-style CSV reader: quoted fields, doubled quotes, CRLF or LF line endings. */
object Csv {
    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        var rowHasContent = false
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"'); i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> { inQuotes = true; rowHasContent = true }
                    ',' -> { row.add(field.toString()); field.clear(); rowHasContent = true }
                    '\r' -> {}
                    '\n' -> {
                        if (rowHasContent || field.isNotEmpty()) {
                            row.add(field.toString()); rows.add(row)
                        }
                        row = mutableListOf(); field.clear(); rowHasContent = false
                    }
                    else -> { field.append(c); rowHasContent = true }
                }
            }
            i++
        }
        if (rowHasContent || field.isNotEmpty()) {
            row.add(field.toString()); rows.add(row)
        }
        return rows
    }

    /** Parses [text] with a header row into maps keyed by column name. Missing trailing cells read as "". */
    fun parseWithHeader(text: String): Table {
        val rows = parse(text.removePrefix("﻿"))
        if (rows.isEmpty()) return Table(emptyList(), emptyList())
        val header = rows.first().map { it.trim() }
        val records = rows.drop(1).map { cells ->
            header.withIndex().associate { (i, name) -> name to (cells.getOrNull(i) ?: "") }
        }
        return Table(header, records)
    }

    class Table(val header: List<String>, val rows: List<Map<String, String>>)
}
