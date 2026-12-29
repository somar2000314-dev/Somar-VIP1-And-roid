package com.somar.vip

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, "somar_vip.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', code TEXT NOT NULL UNIQUE, stamps INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("INSERT INTO settings(key,value) VALUES('reward_threshold','10')")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun allCustomers(): List<Customer> {
        val out = mutableListOf<Customer>()
        readableDatabase.rawQuery("SELECT * FROM customers ORDER BY name COLLATE NOCASE", null).use { c ->
            while (c.moveToNext()) out.add(Customer(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4),c.getLong(5)))
        }
        return out
    }
    fun customer(id: Long): Customer? = readableDatabase.rawQuery("SELECT * FROM customers WHERE id=?", arrayOf(id.toString())).use { c ->
        if (c.moveToFirst()) Customer(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4),c.getLong(5)) else null
    }
    fun findByCode(code: String): Customer? = readableDatabase.rawQuery("SELECT * FROM customers WHERE code=?", arrayOf(code)).use { c ->
        if (c.moveToFirst()) Customer(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4),c.getLong(5)) else null
    }
    fun addCustomer(name: String, phone: String): Long {
        val v = ContentValues().apply {
            put("name",name.trim()); put("phone",phone.trim())
            put("code","SOMAR-"+UUID.randomUUID().toString().replace("-","").take(12).uppercase())
            put("stamps",0); put("created_at",System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("customers",null,v)
    }
    fun updateCustomer(id: Long,name: String,phone: String) {
        writableDatabase.update("customers",ContentValues().apply { put("name",name.trim()); put("phone",phone.trim()) },"id=?",arrayOf(id.toString()))
    }
    fun deleteCustomer(id: Long) { writableDatabase.delete("customers","id=?",arrayOf(id.toString())) }
    fun addStamp(id: Long): Int {
        writableDatabase.execSQL("UPDATE customers SET stamps=stamps+1 WHERE id=?",arrayOf(id))
        return customer(id)?.stamps ?: 0
    }
    fun redeem(id: Long,threshold: Int): Boolean {
        val c=customer(id) ?: return false
        if(c.stamps<threshold) return false
        writableDatabase.execSQL("UPDATE customers SET stamps=stamps-? WHERE id=?",arrayOf(threshold,id))
        return true
    }
    fun threshold(): Int = readableDatabase.rawQuery("SELECT value FROM settings WHERE key='reward_threshold'",null).use { c ->
        if(c.moveToFirst()) c.getString(0).toIntOrNull()?.coerceIn(1,100) ?: 10 else 10
    }
    fun setThreshold(n: Int) {
        writableDatabase.insertWithOnConflict("settings",null,ContentValues().apply { put("key","reward_threshold"); put("value",n.coerceIn(1,100).toString()) },SQLiteDatabase.CONFLICT_REPLACE)
    }
}
