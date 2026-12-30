
package com.somar.vip

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "somar_vip.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                code TEXT NOT NULL UNIQUE,
                stamps INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            "INSERT INTO settings(key, value) VALUES('reward_threshold', '10')"
        )

        createIndexes(db)
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            createIndexes(db)
        }
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_customers_name ON customers(name)"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_customers_phone ON customers(phone)"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_customers_code ON customers(code)"
        )
    }

    private fun readCustomer(
        cursor: android.database.Cursor
    ): Customer {
        return Customer(
            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
            name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
            phone = cursor.getString(cursor.getColumnIndexOrThrow("phone")),
            code = cursor.getString(cursor.getColumnIndexOrThrow("code")),
            stamps = cursor.getInt(cursor.getColumnIndexOrThrow("stamps")),
            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at"))
        )
    }

    fun allCustomers(): List<Customer> {
        val customers = mutableListOf<Customer>()

        readableDatabase.rawQuery(
            "SELECT * FROM customers ORDER BY name COLLATE NOCASE",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                customers.add(readCustomer(cursor))
            }
        }

        return customers
    }

    fun customer(id: Long): Customer? {
        return readableDatabase.rawQuery(
            "SELECT * FROM customers WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) readCustomer(cursor) else null
        }
    }

    fun findByCode(code: String): Customer? {
        return readableDatabase.rawQuery(
            "SELECT * FROM customers WHERE code = ?",
            arrayOf(code.trim())
        ).use { cursor ->
            if (cursor.moveToFirst()) readCustomer(cursor) else null
        }
    }

    fun addCustomer(name: String, phone: String): Long {
        val cleanName = name.trim()

        require(cleanName.isNotEmpty()) {
            "اسم العميل مطلوب"
        }

        val values = ContentValues().apply {
            put("name", cleanName)
            put("phone", phone.trim())
            put(
                "code",
                "SOMAR-" +
                    UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .take(12)
                        .uppercase()
            )
            put("stamps", 0)
            put("created_at", System.currentTimeMillis())
        }

        return writableDatabase.insertOrThrow(
            "customers",
            null,
            values
        )
    }

    fun updateCustomer(
        id: Long,
        name: String,
        phone: String
    ): Boolean {
        val cleanName = name.trim()

        if (cleanName.isEmpty()) return false

        val values = ContentValues().apply {
            put("name", cleanName)
            put("phone", phone.trim())
        }

        return writableDatabase.update(
            "customers",
            values,
            "id = ?",
            arrayOf(id.toString())
        ) > 0
    }

    fun deleteCustomer(id: Long): Boolean {
        return writableDatabase.delete(
            "customers",
            "id = ?",
            arrayOf(id.toString())
        ) > 0
    }

    fun addStamp(id: Long): Int {
        val database = writableDatabase

        database.execSQL(
            "UPDATE customers SET stamps = stamps + 1 WHERE id = ?",
            arrayOf(id)
        )

        return customer(id)?.stamps ?: 0
    }

    // حذف ختم واحد فقط، مع منع وصول الرصيد إلى رقم سالب.
    fun removeOneStamp(id: Long): Boolean {
        val database = writableDatabase

        database.execSQL(
            """
            UPDATE customers
            SET stamps = stamps - 1
            WHERE id = ? AND stamps > 0
            """.trimIndent(),
            arrayOf(id)
        )

        return database.rawQuery(
            "SELECT changes()",
            null
        ).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) > 0
        }
    }

    // تصفير أختام عميل واحد.
    fun clearStamps(id: Long): Boolean {
        val values = ContentValues().apply {
            put("stamps", 0)
        }

        return writableDatabase.update(
            "customers",
            values,
            "id = ? AND stamps <> 0",
            arrayOf(id.toString())
        ) > 0
    }

    // تصفير أختام جميع العملاء.
    fun clearAllStamps(): Int {
        val values = ContentValues().apply {
            put("stamps", 0)
        }

        return writableDatabase.update(
            "customers",
            values,
            "stamps > 0",
            null
        )
    }

    // استبدال المكافأة وخصم عدد الأختام المطلوب فقط.
    fun redeem(id: Long, threshold: Int): Boolean {
        if (threshold !in 1..100) return false

        val database = writableDatabase

        database.execSQL(
            """
            UPDATE customers
            SET stamps = stamps - ?
            WHERE id = ? AND stamps >= ?
            """.trimIndent(),
            arrayOf(threshold, id, threshold)
        )

        return database.rawQuery(
            "SELECT changes()",
            null
        ).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) > 0
        }
    }

    // عدد الأختام المطلوب للحصول على المكافأة.
    fun threshold(): Int {
        return readableDatabase.rawQuery(
            "SELECT value FROM settings WHERE key = 'reward_threshold'",
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)
                    .toIntOrNull()
                    ?.coerceIn(1, 100) ?: 10
            } else {
                10
            }
        }
    }

    // حفظ عدد الأختام المطلوب للمكافأة.
    fun setThreshold(n: Int) {
        val values = ContentValues().apply {
            put("key", "reward_threshold")
            put("value", n.coerceIn(1, 100).toString())
        }

        writableDatabase.insertWithOnConflict(
            "settings",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}
