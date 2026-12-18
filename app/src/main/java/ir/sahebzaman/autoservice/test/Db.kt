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

data class CatalogItem(val id: Long = 0L, val name: String, val price: Long, val smsShow: Boolean)

data class InvoiceItem(val name: String, val qty: Int, val unitPrice: Long, val smsShow: Boolean) {
    val total: Long get() = qty.toLong() * unitPrice
}

data class Payment(val id: Long, val date: String, val amount: Long, val note: String)

data class Invoice(
    val id: Long = 0L,
    val number: Long,
    val customerId: Long,
    val date: String,
    val discount: Long,
    val notes: String,
    val km: String,
    val nextKm: String,
    val items: List<InvoiceItem>,
    val payments: List<Payment> = emptyList()
) {
    val subtotal: Long get() = items.sumOf { it.total }
    val finalAmount: Long get() = maxOf(0L, subtotal - discount)
    val paid: Long get() = payments.sumOf { it.amount }
    val balance: Long get() = finalAmount - paid
}

class Db(context: Context) : SQLiteOpenHelper(context, "autoservice.db", null, 2) {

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
        createV2(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createV2(db)
    }

    private fun createV2(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE catalog (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, price INTEGER NOT NULL, sms_show INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE invoices (id INTEGER PRIMARY KEY AUTOINCREMENT, number INTEGER NOT NULL, customer_id INTEGER NOT NULL, date TEXT, discount INTEGER NOT NULL, notes TEXT, km TEXT, next_km TEXT)")
        db.execSQL("CREATE TABLE invoice_items (id INTEGER PRIMARY KEY AUTOINCREMENT, invoice_id INTEGER NOT NULL, name TEXT NOT NULL, qty INTEGER NOT NULL, unit_price INTEGER NOT NULL, sms_show INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE payments (id INTEGER PRIMARY KEY AUTOINCREMENT, invoice_id INTEGER NOT NULL, date TEXT, amount INTEGER NOT NULL, note TEXT)")
        val seed = listOf(
            Pair("روغن موتور", 1), Pair("فیلتر روغن", 1), Pair("فیلتر هوا", 1),
            Pair("فیلتر اتاق", 1), Pair("واسکازین", 1), Pair("ضدیخ", 1),
            Pair("روغن هیدرولیک", 1), Pair("پنچری", 1), Pair("اجرت", 0), Pair("سایر خدمات", 1)
        )
        for (s in seed) {
            val cv = ContentValues()
            cv.put("name", s.first)
            cv.put("price", 0L)
            cv.put("sms_show", s.second)
            db.insert("catalog", null, cv)
        }
    }

    // ------------------------------------------------------------ مشتری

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

    /** حذف مشتری همراه با همه فاکتورها و پرداخت‌هایش */
    fun delete(id: Long) {
        val ids = ArrayList<Long>()
        writableDatabase.rawQuery("SELECT id FROM invoices WHERE customer_id=?", arrayOf(id.toString())).use {
            while (it.moveToNext()) ids.add(it.getLong(0))
        }
        for (i in ids) deleteInvoice(i)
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

    // ------------------------------------------------------------ فهرست خدمات

    fun catalog(): List<CatalogItem> {
        val out = ArrayList<CatalogItem>()
        readableDatabase.rawQuery("SELECT id, name, price, sms_show FROM catalog ORDER BY id", null).use {
            while (it.moveToNext()) {
                out.add(CatalogItem(it.getLong(0), it.getString(1) ?: "", it.getLong(2), it.getInt(3) == 1))
            }
        }
        return out
    }

    fun saveCatalog(item: CatalogItem) {
        val cv = ContentValues()
        cv.put("name", item.name)
        cv.put("price", item.price)
        cv.put("sms_show", if (item.smsShow) 1 else 0)
        if (item.id == 0L) {
            writableDatabase.insert("catalog", null, cv)
        } else {
            writableDatabase.update("catalog", cv, "id=?", arrayOf(item.id.toString()))
        }
    }

    fun deleteCatalog(id: Long) {
        writableDatabase.delete("catalog", "id=?", arrayOf(id.toString()))
    }

    // ------------------------------------------------------------ فاکتور

    fun nextInvoiceNumber(): Long {
        readableDatabase.rawQuery("SELECT MAX(number) FROM invoices", null).use { cur ->
            if (cur.moveToFirst() && !cur.isNull(0)) return cur.getLong(0) + 1
        }
        return 1001L
    }

    fun saveInvoice(inv: Invoice, initialPaid: Long): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues()
            cv.put("number", inv.number)
            cv.put("customer_id", inv.customerId)
            cv.put("date", inv.date)
            cv.put("discount", inv.discount)
            cv.put("notes", inv.notes)
            cv.put("km", inv.km)
            cv.put("next_km", inv.nextKm)
            val id = db.insert("invoices", null, cv)
            for (item in inv.items) {
                val iv = ContentValues()
                iv.put("invoice_id", id)
                iv.put("name", item.name)
                iv.put("qty", item.qty)
                iv.put("unit_price", item.unitPrice)
                iv.put("sms_show", if (item.smsShow) 1 else 0)
                db.insert("invoice_items", null, iv)
            }
            if (initialPaid > 0) {
                val pv = ContentValues()
                pv.put("invoice_id", id)
                pv.put("date", inv.date)
                pv.put("amount", initialPaid)
                pv.put("note", "پرداخت هنگام ثبت فاکتور")
                db.insert("payments", null, pv)
            }
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun addPayment(invoiceId: Long, date: String, amount: Long) {
        val pv = ContentValues()
        pv.put("invoice_id", invoiceId)
        pv.put("date", date)
        pv.put("amount", amount)
        pv.put("note", "")
        writableDatabase.insert("payments", null, pv)
    }

    fun deleteInvoice(id: Long) {
        val db = writableDatabase
        val a = arrayOf(id.toString())
        db.delete("invoice_items", "invoice_id=?", a)
        db.delete("payments", "invoice_id=?", a)
        db.delete("invoices", "id=?", a)
    }

    private val invCols = "id, number, customer_id, date, discount, notes, km, next_km"

    private fun loadInvoice(row: Cursor): Invoice {
        val id = row.getLong(0)
        val items = ArrayList<InvoiceItem>()
        readableDatabase.rawQuery(
            "SELECT name, qty, unit_price, sms_show FROM invoice_items WHERE invoice_id=? ORDER BY id",
            arrayOf(id.toString())
        ).use {
            while (it.moveToNext()) {
                items.add(InvoiceItem(it.getString(0) ?: "", it.getInt(1), it.getLong(2), it.getInt(3) == 1))
            }
        }
        val pays = ArrayList<Payment>()
        readableDatabase.rawQuery(
            "SELECT id, date, amount, note FROM payments WHERE invoice_id=? ORDER BY id",
            arrayOf(id.toString())
        ).use {
            while (it.moveToNext()) {
                pays.add(Payment(it.getLong(0), it.getString(1) ?: "", it.getLong(2), it.getString(3) ?: ""))
            }
        }
        return Invoice(
            id = id,
            number = row.getLong(1),
            customerId = row.getLong(2),
            date = row.getString(3) ?: "",
            discount = row.getLong(4),
            notes = row.getString(5) ?: "",
            km = row.getString(6) ?: "",
            nextKm = row.getString(7) ?: "",
            items = items,
            payments = pays
        )
    }

    fun getInvoice(id: Long): Invoice? {
        readableDatabase.rawQuery(
            "SELECT $invCols FROM invoices WHERE id=?", arrayOf(id.toString())
        ).use { cur ->
            return if (cur.moveToFirst()) loadInvoice(cur) else null
        }
    }

    fun invoices(customerId: Long? = null): List<Invoice> {
        val out = ArrayList<Invoice>()
        val cur = if (customerId == null) {
            readableDatabase.rawQuery("SELECT $invCols FROM invoices ORDER BY id DESC", null)
        } else {
            readableDatabase.rawQuery(
                "SELECT $invCols FROM invoices WHERE customer_id=? ORDER BY id DESC",
                arrayOf(customerId.toString())
            )
        }
        cur.use {
            while (it.moveToNext()) out.add(loadInvoice(it))
        }
        return out
    }

    // ------------------------------------------------------------ پشتیبان‌گیری

    /** ساخت نسخه کامل و یک‌تکه از پایگاه داده در فایل داده‌شده */
    fun backupTo(f: java.io.File) {
        if (f.exists()) f.delete()
        writableDatabase.execSQL("VACUUM INTO '" + f.absolutePath.replace("'", "''") + "'")
    }

    /** جایگزینی پایگاه داده فعلی با فایل پشتیبان. در صورت خطا متن خطا، وگرنه null */
    fun restoreFrom(ctx: Context, src: java.io.File): String? {
        try {
            val t = SQLiteDatabase.openDatabase(src.path, null, SQLiteDatabase.OPEN_READONLY)
            var count = 0
            try {
                t.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('customers','invoices','invoice_items','payments','catalog')",
                    null
                ).use { count = it.count }
            } finally {
                t.close()
            }
            if (count != 5) return "این فایل، پشتیبان این برنامه نیست"
        } catch (e: Exception) {
            return "فایل انتخاب‌شده معتبر نیست"
        }
        close()
        val target = ctx.getDatabasePath("autoservice.db")
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            java.io.File(target.path + suffix).delete()
        }
        src.copyTo(target, overwrite = true)
        return null
    }
}
