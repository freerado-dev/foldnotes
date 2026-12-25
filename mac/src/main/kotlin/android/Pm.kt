@file:Suppress("UNUSED_PARAMETER")
package android.content.pm

class PackageInfo(val versionName: String?)
class PackageManager {
    fun getPackageInfo(name: String, flags: Int) = PackageInfo(System.getProperty("foldnotes.version") ?: "")
    companion object { const val PERMISSION_GRANTED = 0 }
}
