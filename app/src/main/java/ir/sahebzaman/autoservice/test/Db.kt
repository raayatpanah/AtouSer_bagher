package ir.sahebzaman.autoservice.test

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Customer(
    val id: Long = 0L,
    val name: String,
    val phone: String,
    val carType: String,
    val carModel: String,
    val plate: String,
    val notes: String,
    val visitDate: String,
    val nextDate: String
)

class Db(context: Context) : SQLiteOpenHelper(context, "autoservice.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE customers (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "phone TEXT NOT NULL, " +
                "car_type TEXT, " +
                "car_model TEXT, " +
                "plate TEXT, " +
                "notes TEXT, " +
                "visit_date TEXT, " +
                "next_date TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    private fun read(c: Cursor): Customer = Customer(
        id = c.getLong(0),
        name = c.getString(1) ?: "",
        phone = c.getString(2) ?: "",
        carType = c.getString(3) ?: "",
        carModel = c.getString(4) ?: "",
        plate = c.getString(5) ?: "",
        notes = c.getString(6) ?: "",
        visitDate = c.getString(7) ?: "",
        nextDate = c.getString(8) ?: ""
    )

    private val cols = "id, name, phone, car_type, car_model, plate, notes, visit_date, next_date"

    fun save(c: Customer): Long {
        val cv = ContentValues()
        cv.put("name", c.name)
        cv.put("phone", c.phone)
        cv.put("car_type", c.carType)
        cv.put("car_model", c.carModel)
        cv.put("plate", c.plate)
        cv.put("notes", c.notes)
        cv.put("visit_date", c.visitDate)
        cv.put("next_date", c.nextDate)
        return if (c.id == 0L) {
            writableDatabase.insert("customers", null, cv)
        } else {
            writableDatabase.update("customers", cv, "id=?", arrayOf(c.id.toString()))
            c.id
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("customers", "id=?", arrayOf(id.toString()))
    }

    fun get(id: Long): Customer? {
        readableDatabase.rawQuery(
            "SELECT $cols FROM customers WHERE id=?", arrayOf(id.toString())
        ).use { cur ->
            return if (cur.moveToFirst()) read(cur) else null
        }
    }

    fun all(query: String = ""): List<Customer> {
        val q = query.trim()
        val out = ArrayList<Customer>()
        val cur = if (q.isEmpty()) {
            readableDatabase.rawQuery("SELECT $cols FROM customers ORDER BY id DESC", null)
        } else {
            val like = "%" + q + "%"
            readableDatabase.rawQuery(
                "SELECT $cols FROM customers WHERE name LIKE ? OR phone LIKE ? OR plate LIKE ? ORDER BY id DESC",
                arrayOf(like, like, like)
            )
        }
        cur.use {
            while (it.moveToNext()) out.add(read(it))
        }
        return out
    }

    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM customers", null).use { cur ->
            return if (cur.moveToFirst()) cur.getInt(0) else 0
        }
    }
}
