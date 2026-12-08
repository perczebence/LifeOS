package com.lifeos.core.database

interface SqlRow {
    fun getLong(column: String): Long
    fun getLongOrNull(column: String): Long?
    fun getInt(column: String): Int
    fun getIntOrNull(column: String): Int?
    fun getDouble(column: String): Double
    fun getDoubleOrNull(column: String): Double?
    fun getString(column: String): String
}

interface SqlDriver {
    fun execute(sql: String, args: List<Any?> = emptyList())
    fun insert(sql: String, args: List<Any?> = emptyList()): Long
    fun <T> query(sql: String, args: List<Any?> = emptyList(), mapper: (SqlRow) -> T): List<T>
}