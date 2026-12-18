package ir.sahebzaman.autoservice.test

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private val Red2 = Color(0xFFB00020)

// یک ردیف خدمت در فرم فاکتور
class Line(
    val custom: Boolean,
    name0: String,
    val smsShow: Boolean,
    sel0: Boolean,
    qty0: String,
    price0: String
) {
    var name by mutableStateOf(name0)
    var selected by mutableStateOf(sel0)
    var qty by mutableStateOf(qty0)
    var price by mutableStateOf(price0)
}

@Composable
fun LineRow(l: Line) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = l.selected, onCheckedChange = { l.selected = it })
                if (l.custom) {
                    OutlinedTextField(
                        value = l.name,
                        onValueChange = { l.name = it },
                        label = { Text("نام خدمت") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(l.name, fontWeight = FontWeight.Bold)
                }
            }
            if (l.selected) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = l.qty,
                        onValueChange = { l.qty = it },
                        label = { Text("تعداد") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = l.price,
                        onValueChange = { l.price = it },
                        label = { Text("قیمت واحد (تومان)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.65f)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- فرم ثبت سرویس و فاکتور

@Composable
fun InvoiceFormScreen(db: Db, customer: Customer, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val number = remember { db.nextInvoiceNumber() }
    val lines = remember {
        val l = mutableStateListOf<Line>()
        for (c in db.catalog()) {
            l.add(Line(false, c.name, c.smsShow, false, "1", c.price.toString()))
        }
        l
    }
    var date by remember { mutableStateOf(todayShamsi()) }
    var km by remember { mutableStateOf("") }
    var nextKm by remember { mutableStateOf("") }
    var discount by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun qtyOf(l: Line): Int {
        val q = parseMoney(l.qty).toInt()
        return if (q < 1) 1 else q
    }

    val chosenNow = lines.filter { it.selected }
    var subtotal = 0L
    for (l in chosenNow) subtotal += qtyOf(l).toLong() * parseMoney(l.price)
    val disc = parseMoney(discount)
    val finalAmount = maxOf(0L, subtotal - disc)
    val paidAmt = parseMoney(paid)
    val balance = finalAmount - paidAmt

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("ثبت سرویس و فاکتور", onBack)
        Text("مشتری: " + customer.name + "   پلاک: " + fa(customer.plate), fontWeight = FontWeight.Bold)
        Text("شماره فاکتور: " + fa(number.toString()))
        Field("تاریخ فاکتور", date) { date = it }
        Field("کیلومتر فعلی خودرو", km, KeyboardType.Number) { km = it }
        Field("کیلومتر سرویس بعدی", nextKm, KeyboardType.Number) { nextKm = it }

        Text(
            "خدمات انجام‌شده (تیک بزنید):",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
        )
        lines.forEach { LineRow(it) }
        OutlinedButton(
            onClick = { lines.add(Line(true, "", true, true, "1", "0")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("افزودن خدمت دیگر") }

        Field("تخفیف (تومان)", discount, KeyboardType.Number) { discount = it }
        Field("مبلغ پرداخت‌شده (تومان)", paid, KeyboardType.Number) { paid = it }
        Field("توضیحات", notes, singleLine = false) { notes = it }

        Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("جمع خدمات: " + money(subtotal))
                Text("تخفیف: " + money(disc))
                Text("مبلغ نهایی: " + money(finalAmount), fontWeight = FontWeight.Bold)
                Text("پرداخت‌شده: " + money(paidAmt))
                Text(
                    "مانده بدهی: " + money(balance),
                    fontWeight = FontWeight.Bold,
                    color = if (balance > 0) Red2 else Color.Unspecified
                )
            }
        }
        StatusText(error, false)
        Button(
            onClick = {
                val chosen = lines.filter { it.selected && it.name.isNotBlank() }
                val d = normalizeDate(date)
                if (chosen.isEmpty()) {
                    error = "حداقل یک خدمت را تیک بزنید"
                } else if (d == null) {
                    error = "تاریخ را به شکل ۱۴۰۵/۰۹/۲۵ وارد کنید"
                } else if (paidAmt > finalAmount) {
                    error = "مبلغ پرداخت‌شده بیشتر از مبلغ نهایی است"
                } else {
                    val inv = Invoice(
                        number = number,
                        customerId = customer.id,
                        date = d,
                        discount = disc,
                        notes = notes.trim(),
                        km = digitsOnly(km),
                        nextKm = digitsOnly(nextKm),
                        items = chosen.map {
                            InvoiceItem(it.name.trim(), qtyOf(it), parseMoney(it.price), it.smsShow)
                        }
                    )
                    val id = db.saveInvoice(inv, paidAmt)
                    onSaved(id)
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp)
        ) { Text("ثبت فاکتور") }
    }
}

// ---------------------------------------------------------------- مشاهده فاکتور

@Composable
fun InvoiceDetailScreen(db: Db, id: Long, onBack: () -> Unit, onDeleted: () -> Unit) {
    val ctx = LocalContext.current
    var ver by remember { mutableIntStateOf(0) }
    val inv = remember(id, ver) { db.getInvoice(id) }
    val customer = remember(inv?.customerId) { inv?.let { db.get(it.customerId) } }
    var smsText by remember(id) {
        mutableStateOf(db.getInvoice(id)?.let { buildServiceSms(it) } ?: "")
    }
    var payText by remember { mutableStateOf("") }
    var payError by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pdfMsg by remember { mutableStateOf("") }
    var pdfOk by remember { mutableStateOf(true) }

    if (inv == null) {
        Column {
            Header("فاکتور", onBack)
            Text("فاکتور پیدا نشد.")
        }
        return
    }

    fun pdfAction(kind: Int) {
        try {
            val f = InvoicePdf.create(ctx, inv, customer)
            if (kind == 0) {
                InvoicePdf.print(ctx, f, "فاکتور " + inv.number)
                pdfOk = true
                pdfMsg = "پنجره چاپ باز شد. برای ذخیره PDF گزینه «Save as PDF» را انتخاب کنید."
            } else if (kind == 1) {
                val saved = InvoicePdf.saveToDownloads(ctx, f)
                pdfOk = saved
                pdfMsg = if (saved) "فایل در پوشه Downloads/AutoService ذخیره شد." else "ذخیره فایل ناموفق بود."
            } else {
                InvoicePdf.share(ctx, f)
                pdfOk = true
                pdfMsg = ""
            }
        } catch (e: Exception) {
            pdfOk = false
            pdfMsg = "خطا در ساخت PDF: " + (e.message ?: e.javaClass.simpleName)
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("فاکتور " + fa(inv.number.toString()), onBack)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("اتوسرویس صاحب الزمان", fontWeight = FontWeight.Bold)
                Text("تاریخ: " + fa(inv.date))
                Text("مشتری: " + (customer?.name ?: "—") + "   موبایل: " + fa(customer?.phone ?: ""))
                Text("خودرو: " + (customer?.carType ?: "") + " " + (customer?.carModel ?: "") + "   پلاک: " + fa(customer?.plate ?: ""))
                if (inv.km.isNotEmpty()) Text("کیلومتر: " + fa(inv.km) + "   کیلومتر بعدی: " + fa(inv.nextKm))
            }
        }

        Text("خدمات", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        inv.items.forEach { it0 ->
            Text(
                it0.name + "  " + fa(it0.qty.toString()) + " × " + money(it0.unitPrice) + " = " + money(it0.total),
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
        Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("جمع: " + money(inv.subtotal))
                Text("تخفیف: " + money(inv.discount))
                Text("مبلغ نهایی: " + money(inv.finalAmount), fontWeight = FontWeight.Bold)
                Text("پرداخت‌شده: " + money(inv.paid))
                Text(
                    "مانده بدهی: " + money(inv.balance),
                    fontWeight = FontWeight.Bold,
                    color = if (inv.balance > 0) Red2 else Color.Unspecified
                )
                if (inv.notes.isNotEmpty()) Text("توضیحات: " + inv.notes)
            }
        }

        Text("پرداخت‌ها", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        if (inv.payments.isEmpty()) Text("پرداختی ثبت نشده است.")
        inv.payments.forEach { p ->
            Text(fa(p.date) + " — " + money(p.amount))
        }
        if (inv.balance > 0) {
            Field("ثبت پرداخت جدید (تومان)", payText, KeyboardType.Number) { payText = it }
            StatusText(payError, false)
            OutlinedButton(
                onClick = {
                    val a = parseMoney(payText)
                    if (a <= 0) {
                        payError = "مبلغ را وارد کنید"
                    } else if (a > inv.balance) {
                        payError = "مبلغ بیشتر از مانده بدهی است"
                    } else {
                        db.addPayment(inv.id, todayShamsi(), a)
                        payText = ""
                        payError = ""
                        ver++
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("ثبت پرداخت") }
        }

        Text("چاپ و PDF", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        StatusText(pdfMsg, pdfOk)
        Button(onClick = { pdfAction(0) }, modifier = Modifier.fillMaxWidth()) { Text("چاپ فاکتور") }
        OutlinedButton(onClick = { pdfAction(1) }, modifier = Modifier.fillMaxWidth()) {
            Text("ذخیره PDF در پوشه Downloads")
        }
        OutlinedButton(onClick = { pdfAction(2) }, modifier = Modifier.fillMaxWidth()) {
            Text("اشتراک‌گذاری PDF (واتساپ، ایتا و ...)")
        }

        Text("پیامک اطلاع‌رسانی سرویس", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        Text("متن پیامک را می‌توانید قبل از ارسال ویرایش کنید:")
        OutlinedTextField(
            value = smsText,
            onValueChange = { smsText = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            minLines = 4
        )
        StatusText(status, ok)
        Button(
            onClick = {
                if (customer == null) {
                    ok = false
                    status = "مشتری این فاکتور پیدا نشد"
                } else if (!SmsHelper.hasPermission(ctx)) {
                    ok = false
                    status = "مجوز پیامک فعال نیست؛ از صفحه اصلی «تنظیمات و آزمایش پیامک» را باز کنید."
                } else {
                    ok = true
                    status = "در حال ارسال…"
                    SmsHelper.send(ctx, customer.phone, smsText) { success, msg ->
                        ok = success
                        status = msg
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ارسال پیامک به مشتری") }
        OutlinedButton(
            onClick = {
                if (customer == null || !SmsHelper.openSmsApp(ctx, customer.phone, smsText)) {
                    ok = false
                    status = "برنامه پیامک پیدا نشد"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("باز کردن در برنامه پیامک گوشی") }

        OutlinedButton(
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp)
        ) { Text("حذف این فاکتور") }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف فاکتور") },
            text = { Text("فاکتور و پرداخت‌های آن حذف شود؟") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    db.deleteInvoice(inv.id)
                    onDeleted()
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
            }
        )
    }
}

// ---------------------------------------------------------------- فهرست همه فاکتورها

@Composable
fun InvoicesScreen(db: Db, refresh: Int, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val list = remember(refresh) { db.invoices() }
    val names = remember(refresh) {
        val m = HashMap<Long, String>()
        for (c in db.all()) m[c.id] = c.name
        m
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Header("فاکتورها و سوابق سرویس", onBack)
        if (list.isEmpty()) {
            Text("هنوز فاکتوری ثبت نشده است. از «فهرست مشتریان» وارد پرونده مشتری شوید و «ثبت سرویس و فاکتور جدید» را بزنید.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list) { inv ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "فاکتور " + fa(inv.number.toString()) + " — " + (names[inv.customerId] ?: "؟"),
                            fontWeight = FontWeight.Bold
                        )
                        Text("تاریخ: " + fa(inv.date))
                        Text("مبلغ: " + money(inv.finalAmount))
                        Text(
                            "مانده: " + money(inv.balance),
                            color = if (inv.balance > 0) Red2 else Color.Unspecified
                        )
                        TextButton(onClick = { onOpen(inv.id) }) { Text("مشاهده") }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- قیمت خدمات

@Composable
fun CatalogScreen(db: Db, onBack: () -> Unit) {
    var ver by remember { mutableIntStateOf(0) }
    val list = remember(ver) { db.catalog() }
    var editing by remember { mutableStateOf<CatalogItem?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Header("قیمت خدمات", onBack)
        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("افزودن خدمت جدید") }
        LazyColumn(
            modifier = Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(list) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(item.name, fontWeight = FontWeight.Bold)
                        Text("قیمت واحد: " + money(item.price))
                        Text(if (item.smsShow) "در متن پیامک نمایش داده می‌شود" else "در پیامک نمایش داده نمی‌شود")
                        Row {
                            TextButton(onClick = { editing = item }) { Text("ویرایش") }
                            TextButton(onClick = {
                                db.deleteCatalog(item.id)
                                ver++
                            }) { Text("حذف") }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        CatalogDialog(
            initial = null,
            onSave = {
                db.saveCatalog(it)
                adding = false
                ver++
            },
            onDismiss = { adding = false }
        )
    }
    val e = editing
    if (e != null) {
        CatalogDialog(
            initial = e,
            onSave = {
                db.saveCatalog(it)
                editing = null
                ver++
            },
            onDismiss = { editing = null }
        )
    }
}

@Composable
fun CatalogDialog(initial: CatalogItem?, onSave: (CatalogItem) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var price by remember { mutableStateOf(initial?.price?.toString() ?: "0") }
    var sms by remember { mutableStateOf(initial?.smsShow ?: true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "خدمت جدید" else "ویرایش خدمت") },
        text = {
            Column {
                Field("نام خدمت", name) { name = it }
                Field("قیمت واحد (تومان)", price, KeyboardType.Number) { price = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = sms, onCheckedChange = { sms = it })
                    Text("نمایش در متن پیامک")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onSave(CatalogItem(initial?.id ?: 0L, name.trim(), parseMoney(price), sms))
                }
            }) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
