package com.leo.subtrackbh.util

import android.database.Cursor
import android.util.Base64
import androidx.room.withTransaction
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Lossless, versioned backup of every application table, including audit and reconciliation data. */
class DatabaseSnapshotManager(private val database: AppDatabase) {
    suspend fun export(): String = database.withTransaction {
        val sqlite = database.openHelper.writableDatabase
        val tableNames = sqlite.query(
            "SELECT name FROM sqlite_master WHERE type='table' " +
                "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata','room_master_table') ORDER BY name"
        ).useRows { cursor -> List(cursor.count) { cursor.moveToNext(); cursor.getString(0) } }
        var recordCount = 0
        val tables = JSONObject()
        tableNames.forEach { table ->
            val rows = JSONArray()
            sqlite.query("SELECT * FROM ${quote(table)}").use { cursor ->
                while (cursor.moveToNext()) {
                    val row = JSONObject()
                    cursor.columnNames.forEachIndexed { index, column -> row.put(column, cursor.cell(index)) }
                    rows.put(row)
                    recordCount++
                }
            }
            tables.put(table, rows)
        }
        val canonical = tables.toString()
        JSONObject()
            .put("format", FORMAT)
            .put("schemaVersion", 2)
            .put("databaseVersion", 14)
            .put("app", "SubTrack BH")
            .put("exportedAt", System.currentTimeMillis())
            .put("manifest", JSONObject().put("complete", true).put("tableCount", tableNames.size).put("recordCount", recordCount))
            .put("checksumSha256", sha256(canonical))
            .put("tables", tables)
            .toString(2)
    }

    suspend fun restore(json: String) {
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "Unsupported full-backup format" }
        require(root.optInt("databaseVersion") == 14) { "This backup requires database version 14" }
        require(root.optJSONObject("manifest")?.optBoolean("complete") == true) { "Backup is incomplete" }
        val tables = root.getJSONObject("tables")
        require(root.optString("checksumSha256") == sha256(tables.toString())) { "Backup checksum does not match" }

        database.withTransaction {
            val sqlite = database.openHelper.writableDatabase
            val liveTables = sqlite.query(
                "SELECT name FROM sqlite_master WHERE type='table' " +
                    "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata','room_master_table') ORDER BY name"
            ).useRows { cursor -> List(cursor.count) { cursor.moveToNext(); cursor.getString(0) } }
            val supplied = tables.keys().asSequence().toSet()
            require(supplied == liveTables.toSet()) { "Backup table manifest does not match this app version" }
            val insertOrder = dependencyOrder(liveTables)
            sqlite.execSQL("PRAGMA defer_foreign_keys = ON")
            insertOrder.asReversed().forEach { sqlite.execSQL("DELETE FROM ${quote(it)}") }
            insertOrder.forEach { table ->
                val rows = tables.getJSONArray(table)
                for (rowIndex in 0 until rows.length()) {
                    val row = rows.getJSONObject(rowIndex)
                    val columns = row.keys().asSequence().toList()
                    val sql = "INSERT INTO ${quote(table)} (${columns.joinToString(",") { quote(it) }}) VALUES (${columns.joinToString(",") { "?" }})"
                    sqlite.compileStatement(sql).use { statement ->
                        columns.forEachIndexed { index, column -> statement.bindCell(index + 1, row.getJSONObject(column)) }
                        statement.executeInsert()
                    }
                }
            }
        }
    }

    private fun dependencyOrder(tables: List<String>): List<String> {
        val remaining = tables.toMutableSet()
        val result = mutableListOf<String>()
        while (remaining.isNotEmpty()) {
            val ready = remaining.filter { table -> foreignKeyParents(table).none { it in remaining } }.sorted()
            if (ready.isEmpty()) { result += remaining.sorted(); break }
            result += ready
            remaining.removeAll(ready.toSet())
        }
        return result
    }

    private fun foreignKeyParents(table: String): Set<String> = database.openHelper.writableDatabase
        .query("PRAGMA foreign_key_list(${quote(table)})")
        .useRows { cursor ->
            val index = cursor.getColumnIndex("table")
            buildSet { while (cursor.moveToNext()) add(cursor.getString(index)) }
        }

    private fun Cursor.cell(index: Int): JSONObject = when (getType(index)) {
        Cursor.FIELD_TYPE_NULL -> JSONObject().put("type", "NULL")
        Cursor.FIELD_TYPE_INTEGER -> JSONObject().put("type", "INTEGER").put("value", getLong(index))
        Cursor.FIELD_TYPE_FLOAT -> JSONObject().put("type", "REAL").put("value", getDouble(index))
        Cursor.FIELD_TYPE_BLOB -> JSONObject().put("type", "BLOB").put("value", Base64.encodeToString(getBlob(index), Base64.NO_WRAP))
        else -> JSONObject().put("type", "TEXT").put("value", getString(index))
    }

    private fun androidx.sqlite.db.SupportSQLiteStatement.bindCell(index: Int, cell: JSONObject) {
        when (cell.getString("type")) {
            "NULL" -> bindNull(index)
            "INTEGER" -> bindLong(index, cell.getLong("value"))
            "REAL" -> bindDouble(index, cell.getDouble("value"))
            "BLOB" -> bindBlob(index, Base64.decode(cell.getString("value"), Base64.NO_WRAP))
            else -> bindString(index, cell.getString("value"))
        }
    }

    private fun <T> Cursor.useRows(block: (Cursor) -> T): T = use(block)
    private fun quote(identifier: String): String = "\"${identifier.replace("\"", "\"\"")}\""
    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    companion object { const val FORMAT = "SUBTRACK_FULL_DATABASE_V2" }
}
