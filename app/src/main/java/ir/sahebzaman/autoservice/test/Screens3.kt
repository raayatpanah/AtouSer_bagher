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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Red3 = Color(0xFFB00020)

private val MONTHS = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)

@Composable
fun ModeButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
    }
}

// ---------------------------------------------------------------- گزارش درآمد

@Composable
fun ReportsScreen(db: Db, refresh: Int, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(1) }
    val invs = remember(refresh) { db.invoices() }
    val today = todayShamsi()
    val prefix = when (mode) {
        0 -> today
        1 -> today.substring(0, 7)
        2 -> today.substring(0, 4)
        else -> ""
    }
    val inRange = invs.filter { it.date.startsWith(prefix) }
    val invoiced = inRange.sumOf { it.finalAmount }
    val discounts = inRange.sumOf { it.discount }
    val debt = inRange.sumOf { it.balance }
    var collected = 0L
    for (inv in invs) {
        for (pay in inv.payments) {
            if (pay.date.startsWith(prefix)) collected += pay.amount
        }
    }

    val byService = LinkedHashMap<String, LongArray>()
    for (inv in inRange) {
        for (item in inv.items) {
            val a = byService.getOrPut(item.name) { LongArray(2) }
            a[0] += item.qty.toLong()
            a[1] += item.total
        }
    }
    val sortedServices = byService.entries.sortedByDescending { it.value[1] }

    val year = today.substring(0, 4)

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("گزارش درآمد", onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ModeButton("امروز", mode == 0, Modifier.weight(1f)) { mode = 0 }
            ModeButton("این ماه", mode == 1, Modifier.weight(1f)) { mode = 1 }
            ModeButton("امسال", mode == 2, Modifier.weight(1f)) { mode = 2 }
            ModeButton("همه", mode == 3, Modifier.weight(1f)) { mode = 3 }
        }
        Card(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("تعداد سرویس (فاکتور): " + fa(inRange.size.toString()))
                Text("جمع مبالغ فاکتورها: " + money(invoiced), fontWeight = FontWeight.Bold)
                Text("جمع تخفیف‌ها: " + money(discounts))
                Text("دریافتی (پرداخت‌های ثبت‌شده در این بازه): " + money(collected), fontWeight = FontWeight.Bold)
                Text(
                    "مانده بدهی فاکتورهای این بازه: " + money(debt),
                    color = if (debt > 0) Red3 else Color.Unspecified
                )
            }
        }

        Text("فروش به تفکیک خدمت", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        if (sortedServices.isEmpty()) Text("در این بازه خدمتی ثبت نشده است.")
        sortedServices.forEach { e ->
            Text(e.key + ":  " + fa(e.value[0].toString()) + " عدد  —  " + money(e.value[1]))
        }

        Text("خلاصه ماهانه سال " + fa(year), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        var any = false
        for (m in 1..12) {
            val mm = if (m < 10) "0" + m else m.toString()
            val pf = year + "/" + mm
            val billed = invs.filter { it.date.startsWith(pf) }.sumOf { it.finalAmount }
            var got = 0L
            for (inv in invs) {
                for (pay in inv.payments) {
                    if (pay.date.startsWith(pf)) got += pay.amount
                }
            }
            if (billed > 0 || got > 0) {
                any = true
                Text(MONTHS[m - 1] + ":  فاکتور " + money(billed) + "  |  دریافتی " + money(got))
            }
        }
        if (!any) Text("هنوز داده‌ای برای امسال ثبت نشده است.")
        Text(
            "توضیح: «دریافتی» بر اساس تاریخ ثبت پرداخت‌ها حساب می‌شود، «جمع فاکتورها» بر اساس تاریخ فاکتور.",
            modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
        )
    }
}

// ---------------------------------------------------------------- بدهکاران

@Composable
fun DebtorsScreen(db: Db, refresh: Int, onBack: () -> Unit, onOpenCustomer: (Long) -> Unit) {
    val ctx = LocalContext.current
    val data = remember(refresh) {
        val customers = HashMap<Long, Customer>()
        for (c in db.all()) customers[c.id] = c
        val debt = HashMap<Long, Long>()
        for (inv in db.invoices()) {
            if (inv.balance > 0) {
                debt[inv.customerId] = (debt[inv.customerId] ?: 0L) + inv.balance
            }
        }
        debt.entries
            .sortedByDescending { it.value }
            .mapNotNull { e ->
                val c = customers[e.key]
                if (c == null) null else Pair(c, e.value)
            }
    }
    var status by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(true) }
    val totalDebt = data.sumOf { it.second }

    Column(modifier = Modifier.fillMaxSize()) {
        Header("بدهکاران", onBack)
        Text(
            "جمع کل مطالبات: " + money(totalDebt),
            fontWeight = FontWeight.Bold,
            color = if (totalDebt > 0) Red3 else Color.Unspecified
        )
        StatusText(status, ok)
        if (data.isEmpty()) Text("هیچ مشتری بدهکاری وجود ندارد.", modifier = Modifier.padding(top = 10.dp))
        LazyColumn(
            modifier = Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(data) { pair ->
                val c = pair.first
                val d = pair.second
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text("موبایل: " + fa(c.phone) + "   پلاک: " + fa(c.plate))
                        Text("بدهی: " + money(d), color = Red3, fontWeight = FontWeight.Bold)
                        Row {
                            TextButton(onClick = { onOpenCustomer(c.id) }) { Text("پرونده") }
                            TextButton(onClick = {
                                if (!SmsHelper.hasPermission(ctx)) {
                                    ok = false
                                    status = "مجوز پیامک فعال نیست؛ از صفحه اصلی «تنظیمات و آزمایش پیامک» را باز کنید."
                                } else {
                                    ok = true
                                    status = "در حال ارسال…"
                                    val text = "مشتری عزیز، مبلغ " + money(d) +
                                        " بابت خدمات خودروی شما در اتوسرویس صاحب الزمان باقی مانده است. لطفاً جهت تسویه اقدام فرمایید."
                                    SmsHelper.send(ctx, c.phone, text) { success, msg ->
                                        ok = success
                                        status = c.name + ": " + msg
                                    }
                                }
                            }) { Text("پیامک یادآوری بدهی") }
                        }
                    }
                }
            }
        }
    }
}
