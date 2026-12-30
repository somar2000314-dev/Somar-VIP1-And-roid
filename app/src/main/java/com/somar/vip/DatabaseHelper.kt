
package com.somar.vip

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

data class LoyaltyEvent(
    val id: Long,
    val customerId: Long,
    val type: String,
    val stampChange: Int,
    val createdAt: Long,
    val note: String
)

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "somar_vip.db", null, 2) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                code TEXT NOT NULL UNIQUE,
                stamps INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
        """)

        db.execSQL("""
            CREATE TABLE settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
        """)

        db.execSQL("""
            INSERT INTO settings(key,value)
            VALUES('reward_threshold','10')
        """)

        createHistoryTable(db)
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            createHistoryTable(db)
        }
    }

    private fun createHistoryTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS loyalty_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                event_type TEXT NOT NULL,
                stamp_change INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                FOREIGN KEY(customer_id)
                    REFERENCES customers(id)
                    ON DELETE CASCADE
            )
        """)

        db.execSQL("""
            CREATE INDEX IF NOT EXISTS
            index_loyalty_history_customer
            ON loyalty_history(customer_id, created_at)
        """)
    }

    fun allCustomers(): List<Customer> {
        val result = mutableListOf<Customer>()

        readableDatabase.rawQuery(
            "SELECT * FROM customers ORDER BY name COLLATE NOCASE",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Customer(
                        cursor.getLong(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getInt(4),
                        cursor.getLong(5)
                    )
                )
            }
        }

        return result
    }

    fun customer(id: Long): Customer? {
        return readableDatabase.rawQuery(
            "SELECT * FROM customers WHERE id=?",
            arrayOf(id.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                Customer(
                    cursor.getLong(0),
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getString(3),
                    cursor.getInt(4),
                    cursor.getLong(5)
                )
            } else null
        }
    }

    fun findByCode(code: String): Customer? {
        return readableDatabase.rawQuery(
            "SELECT * FROM customers WHERE code=?",
            arrayOf(code)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                Customer(
                    cursor.getLong(0),
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getString(3),
                    cursor.getInt(4),
                    cursor.getLong(5)
                )
            } else null
        }
    }

    fun addCustomer(name: String, phone: String): Long {
        val values = ContentValues().apply {
            put("name", name.trim())
            put("phone", phone.trim())
            put(
                "code",
                "SOMAR-" +
                    UUID.randomUUID().toString()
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
    ) {
        writableDatabase.update(
            "customers",
            ContentValues().apply {
                put("name", name.trim())
                put("phone", phone.trim())
            },
            "id=?",
            arrayOf(id.toString())
        )
    }

    fun deleteCustomer(id: Long) {
        writableDatabase.delete(
            "customers",
            "id=?",
            arrayOf(id.toString())
        )
    }

    private fun addHistory(
        db: SQLiteDatabase,
        customerId: Long,
        type: String,
        change: Int,
        note: String = ""
    ) {
        val values = ContentValues().apply {
            put("customer_id", customerId)
            put("event_type", type)
            put("stamp_change", change)
            put("created_at", System.currentTimeMillis())
            put("note", note)
        }

        db.insertOrThrow("loyalty_history", null, values)
    }

    // إضافة ختم وتسجيل زيارة
    fun addStamp(id: Long): Int {
        val db = writableDatabase
        var result = -1

        db.beginTransaction()
        try {
            val updated = db.execSQL(
                "UPDATE customers SET stamps=stamps+1 WHERE id=?",
                arrayOf(id)
            )

            val current = customer(id)

            if (current != null) {
                addHistory(
                    db,
                    id,
                    "VISIT",
                    1,
                    "زيارة جديدة وإضافة ختم"
                )
                result = current.stamps
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return result
    }

    // حذف ختم واحد
    fun removeStamp(id: Long): Boolean {
        val db = writableDatabase
        var success = false

        db.beginTransaction()
        try {
            val cursor = db.rawQuery(
                "SELECT stamps FROM customers WHERE id=?",
                arrayOf(id.toString())
            )

            val exists = cursor.use {
                it.moveToFirst() && it.getInt(0) > 0
            }

            if (exists) {
                db.execSQL(
                    "UPDATE customers SET stamps=stamps-1 WHERE id=? AND stamps>0",
                    arrayOf(id)
                )

                addHistory(
                    db,
                    id,
                    "STAMP_REMOVED",
                    -1,
                    "حذف ختم واحد"
                )
                success = true
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return success
    }

    // حذف جميع الأختام
    fun clearStamps(id: Long): Boolean {
        val db = writableDatabase
        var success = false

        db.beginTransaction()
        try {
            val current = customer(id)

            if (current != null && current.stamps > 0) {
                db.execSQL(
                    "UPDATE customers SET stamps=0 WHERE id=?",
                    arrayOf(id)
                )

                addHistory(
                    db,
                    id,
                    "STAMPS_CLEARED",
                    -current.stamps,
                    "تصفير جميع الأختام"
                )
                success = true
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return success
    }

    // استبدال المكافأة
    fun redeem(id: Long, threshold: Int): Boolean {
        if (threshold !in 1..100) return false

        val db = writableDatabase
        var success = false

        db.beginTransaction()
        try {
            db.execSQL(
                """
                UPDATE customers
                SET stamps = stamps - ?
                WHERE id = ? AND stamps >= ?
                """.trimIndent(),
                arrayOf(threshold, id, threshold)
            )

            val remaining = customer(id)

            if (remaining != null) {
                val changed = remaining.stamps >= 0
                // التحقق من نجاح الخصم من خلال سجل العملية
                val cursor = db.rawQuery(
                    "SELECT changes()",
                    null
                )

                val updated = cursor.use {
                    it.moveToFirst() && it.getInt(0) > 0
                }

                if (updated) {
                    addHistory(
                        db,
                        id,
                        "REWARD_REDEEMED",
                        -threshold,
                        "استبدال مكافأة"
                    )
                    success = true
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return success
    }

    // قراءة سجل العميل
    fun history(id: Long): List<LoyaltyEvent> {
        val result = mutableListOf<LoyaltyEvent>()

        readableDatabase.rawQuery(
            """
            SELECT id, customer_id, event_type,
                   stamp_change, created_at, note
            FROM loyalty_history
            WHERE customer_id=?
            ORDER BY created_at DESC, id DESC
            """.trimIndent(),
            arrayOf(id.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    LoyaltyEvent(
                        cursor.getLong(0),
                        cursor.getLong(1),
                        cursor.getString(2),
                        cursor.getInt(3),
                        cursor.getLong(4),
                        cursor.getString(5)
                    )
                )
            }
        }

        return result
    }

    fun threshold(): Int {
        return readableDatabase.rawQuery(
            "SELECT value FROM settings WHERE key='reward_threshold'",
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)
                    .toIntOrNull()
                    ?.coerceIn(1, 100) ?: 10
            } else 10
        }
    }

    fun setThreshold(n: Int) {
        if (n !in 1..100) return

        writableDatabase.insertWithOnConflict(
            "settings",
            null,
            ContentValues().apply {
                put("key", "reward_threshold")
                put("value", n.toString())
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}
