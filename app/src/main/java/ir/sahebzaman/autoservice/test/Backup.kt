package ir.sahebzaman.autoservice.test

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.LocalTime
import java.util.Locale

object BackupHelper {

    private fun dir(ctx: Context): File {
        val d = File(ctx.cacheDir, "backup")
        d.mkdirs()
        return d
    }

    fun createBackup(ctx: Context, db: Db): File {
        val t = LocalTime.now()
        val name = "autoservice-backup-" + todayShamsi().replace("/", "") + "-" +
            String.format(Locale.US, "%02d%02d", t.hour, t.minute) + ".db"
        val f = File(dir(ctx), name)
        db.backupTo(f)
        return f
    }

    fun saveToDownloads(ctx: Context, file: File): Boolean {
        val values = ContentValues()
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
        values.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AutoService")
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        val out = ctx.contentResolver.openOutputStream(uri) ?: return false
        out.use { o ->
            FileInputStream(file).use { it.copyTo(o) }
        }
        return true
    }

    fun share(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val i = Intent(Intent.ACTION_SEND)
        i.type = "application/octet-stream"
        i.putExtra(Intent.EXTRA_STREAM, uri)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "ارسال نسخه پشتیبان"))
    }

    /** کپی فایل انتخاب‌شده توسط کاربر به حافظه موقت */
    fun readPicked(ctx: Context, uri: Uri): File? {
        val input = ctx.contentResolver.openInputStream(uri) ?: return null
        val out = File(dir(ctx), "restore.db")
        input.use { i ->
            FileOutputStream(out).use { o -> i.copyTo(o) }
        }
        return out
    }
}
