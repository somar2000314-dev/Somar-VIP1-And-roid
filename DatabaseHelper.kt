package com.somar.vip

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "somar_vip.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL,
                qr_code TEXT NOT NULL UNIQUE,
                visits INTEGER NOT NULL DEFAULT 0,
                stamps INTEGER NOT NULL DEFAULT 0,
                rewards INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Database migrations should be added here when the schema version changes.
    }

    fun getCustomers(): List<Customer> {
        val result = mutableListOf<Customer>()
        readableDatabase.rawQuery(
            "SELECT id,name,phone,qr_code,visits,stamps,rewards FROM customers ORDER BY name COLLATE NOCASE",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Customer(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getInt(4), cursor.getInt(5), cursor.getInt(6)
                    )
                )
            }
        }
        return result
    }

    fun findByQr(qr: String): Customer? {
        readableDatabase.rawQuery(
            "SELECT id,name,phone,qr_code,visits,stamps,rewards FROM customers WHERE qr_code=?",
            arrayOf(qr)
        ).use { c ->
            if (!c.moveToFirst()) return null
            return Customer(
                c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                c.getInt(4), c.getInt(5), c.getInt(6)
            )
        }
    }

    fun saveCustomer(id: Long?, name: String, phone: String) {
        val values = ContentValues().apply {
            put("name", name.trim())
            put("phone", phone.trim())
        }
        if (id == null) {
            values.put("qr_code", "SOMAR-${UUID.randomUUID()}")
            writableDatabase.insertOrThrow("customers", null, values)
        } else {
            writableDatabase.update("customers", values, "id=?", arrayOf(id.toString()))
        }
    }

    fun deleteCustomer(id: Long) {
        writableDatabase.delete("customers", "id=?", arrayOf(id.toString()))
    }

    fun addVisit(qr: String, rewardEvery: Int): Customer? {
        val customer = findByQr(qr) ?: return null
        val newVisits = customer.visits + 1
        val newStamps = customer.stamps + 1
        val earnsReward = newVisits % rewardEvery.coerceAtLeast(1) == 0
        val values = ContentValues().apply {
            put("visits", newVisits)
            put("stamps", if (earnsReward) 0 else newStamps)
            put("rewards", customer.rewards + if (earnsReward) 1 else 0)
        }
        writableDatabase.update("customers", values, "id=?", arrayOf(customer.id.toString()))
        return findByQr(qr)
    }
}
