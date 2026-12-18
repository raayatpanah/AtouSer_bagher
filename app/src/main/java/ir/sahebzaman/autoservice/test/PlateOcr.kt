package ir.sahebzaman.autoservice.test

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object PlateOcr {

    /** از متن خام OCR یک پیشنهاد برای پلاک می‌سازد. حرف پلاک را OCR نمی‌تواند بخواند و «؟» می‌گذارد. */
    fun parse(raw: String): String {
        val t = toLatin(raw)
        val m = Regex("(\\d{2})\\D{0,6}(\\d{3})\\D{0,6}(\\d{2})").find(t)
        if (m != null) {
            return m.groupValues[1] + " ؟ " + m.groupValues[2] + " - " + m.groupValues[3]
        }
        val groups = Regex("\\d+").findAll(t).map { it.value }.toList()
        return groups.joinToString(" ")
    }

    /** onDone(پیشنهاد پلاک، متن خام، خطا) روی ترد اصلی صدا زده می‌شود */
    fun recognize(ctx: Context, uri: Uri, onDone: (String, String, String?) -> Unit) {
        try {
            val image = InputImage.fromFilePath(ctx, uri)
            val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            rec.process(image)
                .addOnSuccessListener { result ->
                    rec.close()
                    onDone(parse(result.text), result.text, null)
                }
                .addOnFailureListener { e ->
                    rec.close()
                    onDone("", "", "خطا در تشخیص: " + (e.message ?: "نامشخص"))
                }
        } catch (e: Exception) {
            onDone("", "", "خواندن تصویر ممکن نشد: " + (e.message ?: "نامشخص"))
        }
    }
}
