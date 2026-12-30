
package com.somar.vip

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "somar_vip.db", null, 3) {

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
            "INSERT INTO settings(key,value) VALUES('reward_threshold','10')"
        )

        createIndexes(db)
        createHistoryTable(db)
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            createIndexes(db)
        }

        if (oldVersion < 3) {
            createHistoryTable(db)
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

    private fun createHistoryTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS customer_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                type TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                stamp_change INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_history_customer
            ON customer_history(customer_id, created_at)
            """.trimIndent()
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
            createdAt = cursor.getLong(
                cursor.getColumnIndexOrThrow("created_at")
            )
        )
    }

    private fun recordEvent(
        db: SQLiteDatabase,
        customerId: Long,
        type: String,
        note: String,
        stampChange: Int
    ) {
        val values = ContentValues().apply {
            put("customer_id", customerId)
            put("type", type)
            put("note", note)
            put("stamp_change", stampChange)
            put("created_at", System.currentTimeMillis())
        }

        db.insertOrThrow("customer_history", null, values)
    }

    private fun changedRows(db: SQLiteDatabase): Int {
        return db.rawQuery("SELECT changes()", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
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
                "SOMAR-" + UUID.randomUUID()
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
        val database = writableDatabase
        database.beginTransaction()

        return try {
            database.delete(
                "customer_history",
                "customer_id = ?",
                arrayOf(id.toString())
            )

            val deleted = database.delete(
                "customers",
                "id = ?",
                arrayOf(id.toString())
            ) > 0

            database.setTransactionSuccessful()
            deleted
        } finally {
            database.endTransaction()
        }
    }

    // إضافة ختم وتسجيل الزيارة في السجل.
    fun addStamp(id: Long): Int {
        val database = writableDatabase
        database.beginTransaction()

        return try {
            database.execSQL(
                "UPDATE customers SET stamps = stamps + 1 WHERE id = ?",
                arrayOf(id)
            )

            val changed = changedRows(database)

            if (changed > 0) {
                recordEvent(
                    database,
                    id,
                    "VISIT",
                    "تم تسجيل زيارة وإضافة ختم",
                    1
                )
            }

            val result = database.rawQuery(
                "SELECT stamps FROM customers WHERE id = ?",
                arrayOf(id.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }

            database.setTransactionSuccessful()
            result
        } finally {
            database.endTransaction()
        }
    }

    // حذف ختم واحد وتسجيل العملية.
    fun removeOneStamp(id: Long): Boolean {
        val database = writableDatabase
        database.beginTransaction()

        return try {
            database.execSQL(
                """
                UPDATE customers
                SET stamps = stamps - 1
                WHERE id = ? AND stamps > 0
                """.trimIndent(),
                arrayOf(id)
            )

            val changed = changedRows(database)

            if (changed > 0) {
                recordEvent(
                    database,
                    id,
                    "STAMP_REMOVED",
                    "تم حذف ختم واحد",
                    -1
                )
            }

            database.setTransactionSuccessful()
            changed > 0
        } finally {
            database.endTransaction()
        }
    }

    // تصفير أختام عميل واحد وتسجيل العملية.
    fun clearStamps(id: Long): Boolean {
        val database = writableDatabase
        database.beginTransaction()

        return try {
            val oldStamps = database.rawQuery(
                "SELECT stamps FROM customers WHERE id = ?",
                arrayOf(id.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }

            if (oldStamps <= 0) {
                database.setTransactionSuccessful()
                return false
            }

            database.execSQL(
                "UPDATE customers SET stamps = 0 WHERE id = ?",
                arrayOf(id)
            )

            recordEvent(
                database,
                id,
                "STAMPS_CLEARED",
                "تم تصفير جميع أختام العميل",
                -oldStamps
            )

            database.setTransactionSuccessful()
            true
        } finally {
            database.endTransaction()
        }
    }

    // تصفير أختام جميع العملاء مع تسجيل كل عملية.
    fun clearAllStamps(): Int {
        val database = writableDatabase
        database.beginTransaction()

        return try {
            val customers = mutableListOf<Pair<Long, Int>>()

            database.rawQuery(
                "SELECT id, stamps FROM customers WHERE stamps > 0",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    customers.add(
                        cursor.getLong(0) to cursor.getInt(1)
                    )
                }
            }

            customers.forEach { (id, stamps) ->
                recordEvent(
                    database,
                    id,
                    "STAMPS_CLEARED",
                    "تم تصفير الأختام",
                    -stamps
                )
            }

            database.execSQL(
                "UPDATE customers SET stamps = 0 WHERE stamps > 0"
            )

            database.setTransactionSuccessful()
            customers.size
        } finally {
            database.endTransaction()
        }
    }

    // استبدال المكافأة وتسجيل العملية.
    fun redeem(id: Long, threshold: Int): Boolean {
        if (threshold !in 1..100) return false

        val database = writableDatabase
        database.beginTransaction()

        return try {
            database.execSQL(
                """
                UPDATE customers
                SET stamps = stamps - ?
                WHERE id = ? AND stamps >= ?
                """.trimIndent(),
                arrayOf(threshold, id, threshold)
            )

            val changed = changedRows(database)

            if (changed > 0) {
                recordEvent(
                    database,
                    id,
                    "REWARD_REDEEMED",
                    "تم استبدال المكافأة",
                    -threshold
                )
            }

            database.setTransactionSuccessful()
            changed > 0
        } finally {
            database.endTransaction()
        }
    }

    // قراءة سجل زيارات ومكافآت العميل.
    fun history(id: Long): List<HistoryEvent> {
        val events = mutableListOf<HistoryEvent>()

        readableDatabase.rawQuery(
            """
            SELECT id, customer_id, type, note, stamp_change, created_at
            FROM customer_history
            WHERE customer_id = ?
            ORDER BY created_at DESC, id DESC
            """.trimIndent(),
            arrayOf(id.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                events.add(
                    HistoryEvent(
                        id = cursor.getLong(0),
                        customerId = cursor.getLong(1),
                        type = cursor.getString(2),
                        note = cursor.getString(3),
                        stampChange = cursor.getInt(4),
                        createdAt = cursor.getLong(5)
                    )
                )
            }
        }

        return events
    }

    fun threshold(): Int {
        return readableDatabase.rawQuery(
            "SELECT value FROM settings WHERE key = 'reward_threshold'",
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0).toIntOrNull()?.coerceIn(1, 100) ?: 10
            } else {
                10
            }
        }
    }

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
