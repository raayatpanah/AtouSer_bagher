package ir.sahebzaman.autoservice.test

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

object SmsHelper {

    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun normalize(raw: String): String {
        var p = toLatin(raw).filter { it in '0'..'9' }
        if (p.startsWith("0098")) p = "0" + p.substring(4)
        else if (p.startsWith("98") && p.length == 12) p = "0" + p.substring(2)
        else if (p.startsWith("9") && p.length == 10) p = "0" + p
        return p
    }

    fun isValid(phone: String): Boolean = Regex("^09\\d{9}$").matches(phone)

    private fun errorText(code: Int): String = when (code) {
        1 -> "خطای عمومی در ارسال (ممکن است سیم‌کارت اعتبار یا امکان ارسال پیامک نداشته باشد)"
        2 -> "رادیو گوشی خاموش است (حالت هواپیما؟)"
        3 -> "خطا در ساخت پیامک"
        4 -> "آنتن‌دهی یا سرویس شبکه موجود نیست"
        5 -> "سقف ارسال پیامک پر شده است؛ کمی بعد دوباره تلاش کنید"
        8 -> "ارسال به این شماره مجاز نیست"
        else -> "ارسال ناموفق بود (کد خطا $code)"
    }

    /** ارسال پیامک از سیم‌کارت پیش‌فرض پیامک گوشی. نتیجه روی ترد اصلی برمی‌گردد. */
    fun send(ctx: Context, rawPhone: String, text: String, onDone: (Boolean, String) -> Unit) {
        val phone = normalize(rawPhone)
        if (!isValid(phone)) {
            onDone(false, "شماره موبایل معتبر نیست")
            return
        }
        if (!hasPermission(ctx)) {
            onDone(false, "مجوز ارسال پیامک داده نشده است")
            return
        }
        val appCtx = ctx.applicationContext
        val action = "ir.sahebzaman.autoservice.test.SMS_SENT_" + System.nanoTime()
        var receiver: BroadcastReceiver? = null
        try {
            var sm: SmsManager = appCtx.getSystemService(SmsManager::class.java)
            try {
                val subId = SubscriptionManager.getDefaultSmsSubscriptionId()
                if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    sm = sm.createForSubscriptionId(subId)
                }
            } catch (e: Exception) {
                // از مدیر پیش‌فرض استفاده می‌شود
            }

            val parts = sm.divideMessage(text)
            var remaining = parts.size
            var failure: String? = null

            val rcv = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    if (resultCode != Activity.RESULT_OK && failure == null) {
                        failure = errorText(resultCode)
                    }
                    remaining--
                    if (remaining <= 0) {
                        try {
                            appCtx.unregisterReceiver(this)
                        } catch (e: Exception) {
                        }
                        val f = failure
                        if (f == null) onDone(true, "پیامک ارسال شد (" + parts.size + " بخش)")
                        else onDone(false, f)
                    }
                }
            }
            receiver = rcv
            ContextCompat.registerReceiver(
                appCtx, rcv, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val sentIntents = ArrayList<PendingIntent>()
            for (i in parts.indices) {
                val intent = Intent(action).setPackage(appCtx.packageName)
                sentIntents.add(
                    PendingIntent.getBroadcast(
                        appCtx, i, intent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
                    )
                )
            }

            if (parts.size == 1) {
                sm.sendTextMessage(phone, null, text, sentIntents[0], null)
            } else {
                sm.sendMultipartTextMessage(phone, null, parts, sentIntents, null)
            }
        } catch (e: SecurityException) {
            receiver?.let {
                try {
                    appCtx.unregisterReceiver(it)
                } catch (x: Exception) {
                }
            }
            onDone(false, "سیستم اندروید اجازه ارسال پیامک نداد. راهنمای «تنظیمات پیامک» را انجام دهید.")
        } catch (e: Exception) {
            receiver?.let {
                try {
                    appCtx.unregisterReceiver(it)
                } catch (x: Exception) {
                }
            }
            onDone(false, "خطا در ارسال: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    /** راه جایگزین بدون نیاز به مجوز: باز کردن برنامه پیامک با متن آماده. */
    fun openSmsApp(ctx: Context, rawPhone: String, text: String): Boolean {
        return try {
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + normalize(rawPhone)))
            i.putExtra("sms_body", text)
            ctx.startActivity(i)
            true
        } catch (e: Exception) {
            false
        }
    }
}
