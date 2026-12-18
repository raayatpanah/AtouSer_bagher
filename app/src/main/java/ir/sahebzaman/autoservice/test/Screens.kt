package ir.sahebzaman.autoservice.test

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val RedColor = Color(0xFFB00020)
private val GreenColor = Color(0xFF1B7F3B)

@Composable
fun Header(title: String, onBack: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("بازگشت") }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
fun StatusText(text: String, ok: Boolean) {
    if (text.isNotEmpty()) {
        Text(
            text,
            color = if (ok) GreenColor else RedColor,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}

// ---------------------------------------------------------------- صفحه اصلی

@Composable
fun HomeScreen(db: Db, refresh: Int, go: (Screen) -> Unit) {
    val total = remember(refresh) { db.count() }
    val dueCount = remember(refresh) {
        db.all().count { c ->
            val d = daysUntil(c.nextDate)
            d != null && d <= 7
        }
    }
    val invs = remember(refresh) { db.invoices() }
    val sum = invs.sumOf { it.finalAmount }
    val debt = invs.sumOf { it.balance }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "اتوسرویس صاحب الزمان",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text("امروز: " + fa(todayShamsi()))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(Modifier.weight(1f), "مشتریان", fa(total.toString()))
            StatCard(Modifier.weight(1f), "سرویس‌های ثبت‌شده", fa(invs.size.toString()))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(Modifier.weight(1f), "جمع مبالغ", money(sum))
            StatCard(Modifier.weight(1f), "مانده بدهی‌ها", money(debt))
        }
        Button(onClick = { go(Screen.Form(null)) }, modifier = Modifier.fillMaxWidth()) {
            Text("ثبت مشتری جدید")
        }
        Button(onClick = { go(Screen.Customers) }, modifier = Modifier.fillMaxWidth()) {
            Text("فهرست مشتریان و ثبت سرویس (جستجو: نام، موبایل، پلاک)")
        }
        Button(onClick = { go(Screen.Invoices) }, modifier = Modifier.fillMaxWidth()) {
            Text("فاکتورها و سوابق سرویس")
        }
        Button(onClick = { go(Screen.Reminders) }, modifier = Modifier.fillMaxWidth()) {
            Text("یادآوری سرویس‌ها (" + fa(dueCount.toString()) + ")")
        }
        Button(onClick = { go(Screen.Reports) }, modifier = Modifier.fillMaxWidth()) {
            Text("گزارش درآمد")
        }
        Button(onClick = { go(Screen.Debtors) }, modifier = Modifier.fillMaxWidth()) {
            Text("بدهکاران")
        }
        Button(onClick = { go(Screen.Catalog) }, modifier = Modifier.fillMaxWidth()) {
            Text("قیمت خدمات")
        }
        Button(onClick = { go(Screen.SmsSetup) }, modifier = Modifier.fillMaxWidth()) {
            Text("تنظیمات و آزمایش پیامک")
        }
        Button(onClick = { go(Screen.Backup) }, modifier = Modifier.fillMaxWidth()) {
            Text("پشتیبان‌گیری و بازیابی اطلاعات")
        }
    }
}

@Composable
fun StatCard(modifier: Modifier, label: String, value: String) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label)
        }
    }
}

// ---------------------------------------------------------------- فهرست مشتریان

@Composable
fun CustomersScreen(
    db: Db,
    refresh: Int,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    onNew: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val list = remember(refresh, query) { db.all(toLatin(query)) }
    Column(modifier = Modifier.fillMaxSize()) {
        Header("مشتریان", onBack)
        Field("جستجو: نام، شماره موبایل یا پلاک", query) { query = it }
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("ثبت مشتری جدید") }
        if (list.isEmpty()) {
            Text("مشتری‌ای پیدا نشد.", modifier = Modifier.padding(top = 16.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(list) { c ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text("موبایل: " + fa(c.phone))
                        Text("خودرو: " + c.carType + " " + c.carModel + "   پلاک: " + fa(c.plate))
                        TextButton(onClick = { onOpen(c.id) }) { Text("مشاهده پرونده") }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- فرم مشتری

@Composable
fun FormScreen(db: Db, existing: Customer?, onBack: () -> Unit, onDone: () -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var carType by remember { mutableStateOf(existing?.carType ?: "") }
    var carModel by remember { mutableStateOf(existing?.carModel ?: "") }
    var plate by remember { mutableStateOf(existing?.plate ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var visit by remember { mutableStateOf(existing?.visitDate ?: todayShamsi()) }
    var next by remember { mutableStateOf(existing?.nextDate ?: "") }
    var error by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    var ocrMsg by remember { mutableStateOf("") }
    var camUri by remember { mutableStateOf<Uri?>(null) }

    fun runOcr(uri: Uri) {
        ocrMsg = "در حال تشخیص پلاک…"
        PlateOcr.recognize(ctx, uri) { suggestion, raw, err ->
            if (err != null) {
                ocrMsg = err
            } else if (suggestion.isEmpty()) {
                ocrMsg = "پلاک تشخیص داده نشد. لطفاً دستی وارد کنید."
            } else {
                plate = suggestion
                ocrMsg = "نتیجه تشخیص در کادر پلاک قرار گرفت؛ آن را بررسی کنید و به‌جای «؟» حرف پلاک را بنویسید. متن خام: " +
                    raw.replace("\n", " ")
            }
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val u = camUri
        if (success && u != null) runOcr(u) else ocrMsg = "عکسی گرفته نشد"
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runOcr(uri)
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header(if (existing == null) "ثبت مشتری جدید" else "ویرایش مشتری", onBack)
        Field("نام و نام خانوادگی", name) { name = it }
        Field("شماره موبایل", phone, KeyboardType.Phone) { phone = it }
        Field("نوع خودرو", carType) { carType = it }
        Field("مدل خودرو", carModel) { carModel = it }
        Field("شماره پلاک", plate) { plate = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    try {
                        val dir = File(ctx.cacheDir, "plates")
                        dir.mkdirs()
                        val f = File(dir, "plate.jpg")
                        f.delete()
                        val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                        camUri = u
                        takePicture.launch(u)
                    } catch (e: Exception) {
                        ocrMsg = "باز کردن دوربین ممکن نشد: " + (e.message ?: "")
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("اسکن پلاک با دوربین") }
            OutlinedButton(
                onClick = { pickImage.launch("image/*") },
                modifier = Modifier.weight(1f)
            ) { Text("انتخاب عکس پلاک") }
        }
        StatusText(ocrMsg, true)
        Field("توضیحات", notes, singleLine = false) { notes = it }
        Field("تاریخ مراجعه (مثال ۱۴۰۵/۰۹/۲۵)", visit) { visit = it }
        Field("تاریخ سرویس بعدی (اختیاری)", next) { next = it }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { next = shamsiAfterDays(30) }, modifier = Modifier.weight(1f)) { Text("۱ ماه") }
            OutlinedButton(onClick = { next = shamsiAfterDays(60) }, modifier = Modifier.weight(1f)) { Text("۲ ماه") }
            OutlinedButton(onClick = { next = shamsiAfterDays(90) }, modifier = Modifier.weight(1f)) { Text("۳ ماه") }
            OutlinedButton(onClick = { next = shamsiAfterDays(180) }, modifier = Modifier.weight(1f)) { Text("۶ ماه") }
        }
        StatusText(error, false)
        Button(
            onClick = {
                val p = SmsHelper.normalize(phone)
                val v = normalizeDate(visit)
                val n = if (next.isBlank()) "" else normalizeDate(next)
                if (name.isBlank()) {
                    error = "نام مشتری را وارد کنید"
                } else if (!SmsHelper.isValid(p)) {
                    error = "شماره موبایل باید به شکل ۰۹۱۲۳۴۵۶۷۸۹ باشد"
                } else if (v == null || n == null) {
                    error = "تاریخ را به شکل ۱۴۰۵/۰۹/۲۵ وارد کنید"
                } else {
                    db.save(
                        Customer(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            phone = p,
                            carType = carType.trim(),
                            carModel = carModel.trim(),
                            plate = toLatin(plate).trim(),
                            notes = notes.trim(),
                            visitDate = v,
                            nextDate = n
                        )
                    )
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("ذخیره") }
    }
}

// ---------------------------------------------------------------- پرونده مشتری

@Composable
fun DetailScreen(
    db: Db,
    id: Long,
    onBack: () -> Unit,
    onEdit: (Customer) -> Unit,
    onDeleted: () -> Unit,
    onSmsSetup: () -> Unit,
    onNewInvoice: (Customer) -> Unit,
    onOpenInvoice: (Long) -> Unit
) {
    val ctx = LocalContext.current
    val c = remember(id) { db.get(id) }
    val invs = remember(id) { db.invoices(id) }
    var status by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (c == null) {
        Column {
            Header("پرونده مشتری", onBack)
            Text("مشتری پیدا نشد.")
        }
        return
    }

    fun sendSms(text: String) {
        if (!SmsHelper.hasPermission(ctx)) {
            ok = false
            status = "مجوز پیامک داده نشده است. به «تنظیمات و آزمایش پیامک» بروید."
            return
        }
        ok = true
        status = "در حال ارسال…"
        SmsHelper.send(ctx, c.phone, text) { success, msg ->
            ok = success
            status = msg
        }
    }

    val debt = invs.sumOf { it.balance }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("پرونده مشتری", onBack)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("موبایل: " + fa(c.phone))
                Text("خودرو: " + c.carType + " " + c.carModel)
                Text("پلاک: " + fa(c.plate))
                Text("تاریخ مراجعه: " + fa(c.visitDate))
                Text("سرویس بعدی: " + (if (c.nextDate.isEmpty()) "—" else fa(c.nextDate)))
                if (c.notes.isNotEmpty()) Text("توضیحات: " + c.notes)
            }
        }

        Button(
            onClick = { onNewInvoice(c) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("ثبت سرویس و فاکتور جدید") }

        Text("سوابق سرویس و فاکتورها", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        if (invs.isEmpty()) {
            Text("هنوز فاکتوری ثبت نشده است.")
        } else {
            Text(
                "مانده بدهی کل: " + money(debt),
                color = if (debt > 0) RedColor else Color.Unspecified
            )
            invs.forEach { inv ->
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("فاکتور " + fa(inv.number.toString()) + " — " + fa(inv.date), fontWeight = FontWeight.Bold)
                        Text("مبلغ: " + money(inv.finalAmount) + "   مانده: " + money(inv.balance))
                        Text("خدمات: " + inv.items.joinToString("، ") { it.name })
                        TextButton(onClick = { onOpenInvoice(inv.id) }) { Text("مشاهده فاکتور") }
                    }
                }
            }
        }

        Text("پیامک", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        StatusText(status, ok)
        Button(onClick = { sendSms(WELCOME_TEXT) }, modifier = Modifier.fillMaxWidth()) {
            Text("ارسال پیامک خوشامدگویی")
        }
        Button(onClick = { sendSms(REMINDER_TEXT) }, modifier = Modifier.fillMaxWidth()) {
            Text("ارسال پیامک یادآوری سرویس")
        }
        TextButton(onClick = onSmsSetup) { Text("مشکل در ارسال؟ تنظیمات پیامک") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onEdit(c) }, modifier = Modifier.weight(1f)) { Text("ویرایش") }
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) { Text("حذف") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف مشتری") },
            text = { Text("پرونده «" + c.name + "» همراه با همه فاکتورها و پرداخت‌هایش حذف شود؟") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    db.delete(c.id)
                    onDeleted()
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
            }
        )
    }
}

// ---------------------------------------------------------------- یادآوری

@Composable
fun RemindersScreen(db: Db, refresh: Int, onBack: () -> Unit, onSmsSetup: () -> Unit) {
    val ctx = LocalContext.current
    val dueList = remember(refresh) {
        db.all()
            .mapNotNull { c ->
                val d = daysUntil(c.nextDate)
                if (d == null) null else Pair(c, d)
            }
            .filter { it.second <= 7 }
            .sortedBy { it.second }
    }
    var status by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize()) {
        Header("یادآوری سرویس‌ها", onBack)
        Text("مشتریانی که سرویسشان سررسید شده یا تا ۷ روز دیگر است:")
        StatusText(status, ok)
        if (dueList.isEmpty()) {
            Text("فعلاً سرویس نزدیکی ثبت نشده است.", modifier = Modifier.padding(top = 12.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(dueList) { pair ->
                val c = pair.first
                val d = pair.second
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text("موبایل: " + fa(c.phone) + "   پلاک: " + fa(c.plate))
                        val label = if (d < 0) "سررسید گذشته: " + fa((-d).toString()) + " روز پیش"
                        else if (d == 0) "سررسید: امروز"
                        else fa(d.toString()) + " روز دیگر"
                        Text(
                            label + " (" + fa(c.nextDate) + ")",
                            color = if (d <= 0) RedColor else Color.Unspecified
                        )
                        Button(onClick = {
                            if (!SmsHelper.hasPermission(ctx)) {
                                ok = false
                                status = "مجوز پیامک داده نشده است؛ «تنظیمات پیامک» را باز کنید."
                                onSmsSetup()
                            } else {
                                ok = true
                                status = "در حال ارسال…"
                                SmsHelper.send(ctx, c.phone, REMINDER_TEXT) { success, msg ->
                                    ok = success
                                    status = c.name + ": " + msg
                                }
                            }
                        }) { Text("ارسال پیامک یادآوری") }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- تنظیمات پیامک

@Composable
fun SmsSetupScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(SmsHelper.hasPermission(ctx)) }
    var asked by remember { mutableStateOf(false) }
    var testPhone by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(true) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        granted = result
        asked = true
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = SmsHelper.hasPermission(ctx)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("تنظیمات و آزمایش پیامک", onBack)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    if (granted) "وضعیت مجوز پیامک: فعال ✅" else "وضعیت مجوز پیامک: غیرفعال ❌",
                    fontWeight = FontWeight.Bold,
                    color = if (granted) GreenColor else RedColor
                )
            }
        }

        if (!granted) {
            Button(
                onClick = { launcher.launch(android.Manifest.permission.SEND_SMS) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text("۱) درخواست مجوز پیامک") }
            if (asked) {
                Text(
                    "پنجره مجوز نمایش داده نشد یا رد شد. مراحل زیر را انجام دهید.",
                    color = RedColor,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            OutlinedButton(
                onClick = {
                    val i = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", ctx.packageName, null)
                    )
                    ctx.startActivity(i)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("۲) باز کردن تنظیمات این برنامه") }

            Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("راهنمای فعال‌سازی (اندروید ۱۵ / سامسونگ)", fontWeight = FontWeight.Bold)
                    Text("چون برنامه از بیرون گوگل‌پلی نصب شده، اندروید مجوز پیامک را قفل می‌کند. برای باز کردن قفل:")
                    Text("الف) دکمه «درخواست مجوز پیامک» را یک بار بزنید (حتی اگر پنجره‌ای نیامد).")
                    Text("ب) «باز کردن تنظیمات این برنامه» را بزنید.")
                    Text("ج) بالا گوشه صفحه سه‌نقطه (⋮) را بزنید و «Allow restricted settings» (اجازه تنظیمات محدودشده) را انتخاب و تأیید کنید.")
                    Text("د) وارد «Permissions» (مجوزها) شوید، «SMS» را باز کنید و «Allow» را بزنید.")
                    Text("ه) به برنامه برگردید؛ وضعیت باید فعال شود.")
                    Text("اگر سه‌نقطه نبود: تنظیمات ← Security and privacy ← Auto Blocker را خاموش کنید و دوباره امتحان کنید.")
                }
            }
        }

        Text("آزمایش ارسال", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Field("شماره موبایل برای پیامک آزمایشی", testPhone, KeyboardType.Phone) { testPhone = it }
        StatusText(status, ok)
        Button(
            onClick = {
                if (!granted) {
                    ok = false
                    status = "ابتدا مجوز پیامک را فعال کنید"
                } else {
                    ok = true
                    status = "در حال ارسال…"
                    SmsHelper.send(ctx, testPhone, TEST_TEXT) { success, msg ->
                        ok = success
                        status = msg
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ارسال پیامک آزمایشی") }
        OutlinedButton(
            onClick = {
                if (!SmsHelper.openSmsApp(ctx, testPhone, TEST_TEXT)) {
                    ok = false
                    status = "برنامه پیامک پیدا نشد"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("راه جایگزین: باز کردن برنامه پیامک گوشی") }
    }
}
