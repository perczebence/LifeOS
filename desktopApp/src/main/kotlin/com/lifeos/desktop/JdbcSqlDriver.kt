package com.lifeos.desktop

import com.lifeos.core.database.SqlDriver
import com.lifeos.core.database.SqlRow
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Statement
import java.sql.Types

class JdbcSqlDriver : SqlDriver {
    private val dbFile: File by lazy {
        val dir = File(System.getProperty("user.home"), ".lifeos")
        if (!dir.exists()) dir.mkdirs()
        File(dir, "lifeos.db")
    }

    private val jdbcUrl: String
        get() = "jdbc:sqlite:${dbFile.absolutePath}"

    private fun <T> withConnection(block: (Connection) -> T): T {
        return DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
            block(conn)
        }
    }

    private fun bindArgs(ps: PreparedStatement, args: List<Any?>) {
        args.forEachIndexed { index, arg ->
            val idx = index + 1
            when (arg) {
                null -> ps.setNull(idx, Types.NULL)
                is Int -> ps.setInt(idx, arg)
                is Long -> ps.setLong(idx, arg)
                is Double -> ps.setDouble(idx, arg)
                is String -> ps.setString(idx, arg)
                else -> ps.setString(idx, arg.toString())
            }
        }
    }

    override fun execute(sql: String, args: List<Any?>) {
        withConnection { conn ->
            conn.prepareStatement(sql).use { ps ->
                bindArgs(ps, args)
                ps.executeUpdate()
            }
        }
    }

    override fun insert(sql: String, args: List<Any?>): Long {
        return withConnection { conn ->
            conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { ps ->
                bindArgs(ps, args)
                ps.executeUpdate()
                ps.generatedKeys.use { keys ->
                    if (keys.next()) keys.getLong(1) else -1L
                }
            }
        }
    }

    override fun <T> query(sql: String, args: List<Any?>, mapper: (SqlRow) -> T): List<T> {
        return withConnection { conn ->
            conn.prepareStatement(sql).use { ps ->
                bindArgs(ps, args)
                ps.executeQuery().use { rs ->
                    val row = JdbcSqlRow(rs)
                    val result = mutableListOf<T>()
                    while (rs.next()) {
                        result.add(mapper(row))
                    }
                    result
                }
            }
        }
    }

    private class JdbcSqlRow(private val rs: ResultSet) : SqlRow {
        override fun getLong(column: String): Long = rs.getLong(column)
        override fun getLongOrNull(column: String): Long? {
            val v = rs.getLong(column)
            return if (rs.wasNull()) null else v
        }
        override fun getInt(column: String): Int = rs.getInt(column)
        override fun getIntOrNull(column: String): Int? {
            val v = rs.getInt(column)
            return if (rs.wasNull()) null else v
        }
        override fun getDouble(column: String): Double = rs.getDouble(column)
        override fun getString(column: String): String = rs.getString(column) ?: ""
    }
}