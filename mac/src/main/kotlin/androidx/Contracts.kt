@file:Suppress("UNUSED_PARAMETER")
package androidx.activity.result.contract

import android.content.Intent
import android.net.Uri
import com.foldnotes.mac.Files

abstract class ActivityResultContract<I, O> { abstract fun ask(i: I): O }
class ActivityResult(val data: Intent?)

/** What the phone asks other apps for, the Mac asks the Finder for. */
class ActivityResultContracts {
    class PickVisualMedia { object ImageOnly }
    class PickMultipleVisualMedia(private val max: Int) : ActivityResultContract<androidx.activity.result.PickVisualMediaRequest, List<Uri>>() {
        override fun ask(i: androidx.activity.result.PickVisualMediaRequest) = Files.open("Vyber obrázky", Files.IMAGES, true).take(max).map { Uri(it) }
    }
    class TakePicture : ActivityResultContract<Uri, Boolean>() { override fun ask(i: Uri) = false }
    class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun ask(i: Array<String>) = Files.open("Otvoriť", if ("application/pdf" in i) listOf("pdf") else listOf("zip"), false).firstOrNull()?.let { Uri(it) }
    }
    class CreateDocument(mime: String) : ActivityResultContract<String, Uri?>() { override fun ask(i: String) = Files.save("Uložiť", i)?.let { Uri(it) } }
    class RequestPermission : ActivityResultContract<String, Boolean>() { override fun ask(i: String) = i != android.Manifest.permission.ACCESS_COARSE_LOCATION }
    class StartActivityForResult : ActivityResultContract<Intent, ActivityResult>() { override fun ask(i: Intent) = ActivityResult(null) }
}
