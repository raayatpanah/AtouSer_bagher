package ir.sahebzaman.autoservice.test

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun BackupScreen(db: Db, onBack: () -> Unit, onRestored: () -> Unit) {
    val ctx = LocalContext.current
    var status by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pending = uri
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Header("پشتیبان‌گیری و بازیابی", onBack)
        Text("پشتیبان شامل همه مشتریان، فاکتورها، پرداخت‌ها و قیمت خدمات است. پیشنهاد می‌شود هفته‌ای یک بار پشتیبان بگیرید و فایل را برای خودتان (ایتا، واتساپ، Google Drive یا کامپیوتر) بفرستید.")
        StatusText(status, ok)
        Button(
            onClick = {
                try {
                    val f = BackupHelper.createBackup(ctx, db)
                    val saved = BackupHelper.saveToDownloads(ctx, f)
                    ok = saved
                    status = if (saved) "پشتیبان در پوشه Downloads/AutoService ذخیره شد:\n" + f.name
                    else "ذخیره پشتیبان ناموفق بود"
                } catch (e: Exception) {
                    ok = false
                    status = "خطا در پشتیبان‌گیری: " + (e.message ?: e.javaClass.simpleName)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ایجاد پشتیبان در پوشه Downloads") }

        OutlinedButton(
            onClick = {
                try {
                    val f = BackupHelper.createBackup(ctx, db)
                    BackupHelper.share(ctx, f)
                } catch (e: Exception) {
                    ok = false
                    status = "خطا در پشتیبان‌گیری: " + (e.message ?: e.javaClass.simpleName)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ساخت پشتیبان و ارسال (ایتا، واتساپ، Drive ...)") }

        OutlinedButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        ) { Text("بازیابی از فایل پشتیبان") }
        Text("توجه: بازیابی، اطلاعات فعلی برنامه را کاملاً با محتوای فایل پشتیبان جایگزین می‌کند.")
    }

    val picked = pending
    if (picked != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("بازیابی اطلاعات") },
            text = { Text("اطلاعات فعلی برنامه حذف و با فایل پشتیبان جایگزین می‌شود. ادامه می‌دهید؟") },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    try {
                        val f = BackupHelper.readPicked(ctx, picked)
                        if (f == null) {
                            ok = false
                            status = "فایل خوانده نشد"
                        } else {
                            val err = db.restoreFrom(ctx, f)
                            if (err == null) {
                                ok = true
                                status = "اطلاعات با موفقیت بازیابی شد."
                                onRestored()
                            } else {
                                ok = false
                                status = err
                            }
                        }
                    } catch (e: Exception) {
                        ok = false
                        status = "خطا در بازیابی: " + (e.message ?: e.javaClass.simpleName)
                    }
                }) { Text("بازیابی") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("انصراف") }
            }
        )
    }
}
