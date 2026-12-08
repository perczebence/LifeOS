package com.lifeos.android

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.lifeos.core.database.SqlDriver
import com.lifeos.core.database.SqlRow

class AndroidSqlDriver(context: Context) :
    SQLiteOpenHelper(context, "lifeos.db", null, 1), SqlDriver {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {}
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    override fun execute(sql: String, args: List<Any?>) {
        val db = writableDatabase
        if (args.isEmpty()) {
            db.execSQL(sql)
        } else {
            db.execSQL(sql, args.toTypedArray())
        }
    }

    override fun insert(sql: String, args: List<Any?>): Long {
        val stmt = writableDatabase.compileStatement(sql)
        return stmt.use { s ->
            args.forEachIndexed { index, arg ->
                val idx = index + 1
                when (arg) {
                    null -> s.bindNull(idx)
                    is Int -> s.bindLong(idx, arg.toLong())
                    is Long -> s.bindLong(idx, arg)
                    is Double -> s.bindDouble(idx, arg)
                    is String -> s.bindString(idx, arg)
                    else -> s.bindString(idx, arg.toString())
                }
            }
            s.executeInsert()
        }
    }

    override fun <T> query(sql: String, args: List<Any?>, mapper: (SqlRow) -> T): List<T> {
        val selectionArgs = if (args.isEmpty()) null else args.map { it?.toString() ?: "" }.toTypedArray()
        readableDatabase.rawQuery(sql, selectionArgs).use { cursor ->
            val row = AndroidSqlRow(cursor)
            val result = mutableListOf<T>()
            while (cursor.moveToNext()) {
                result.add(mapper(row))
            }
            return result
        }
    }

    private class AndroidSqlRow(private val cursor: Cursor) : SqlRow {
        private fun col(name: String): Int = cursor.getColumnIndexOrThrow(name)
        override fun getLong(column: String): Long = cursor.getLong(col(column))
        override fun getLongOrNull(column: String): Long? {
            val idx = col(column)
            return if (cursor.isNull(idx)) null else cursor.getLong(idx)
        }
        override fun getInt(column: String): Int = cursor.getInt(col(column))
        override fun getIntOrNull(column: String): Int? {
            val idx = col(column)
            return if (cursor.isNull(idx)) null else cursor.getInt(idx)
        }
        override fun getDouble(column: String): Double = cursor.getDouble(col(column))
        override fun getDoubleOrNull(column: String): Double? {
            val idx = col(column)
            return if (cursor.isNull(idx)) null else cursor.getDouble(idx)
        }
        override fun getString(column: String): String = cursor.getString(col(column)) ?: ""
    }
}