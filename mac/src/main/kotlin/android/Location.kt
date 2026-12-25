@file:Suppress("UNUSED_PARAMETER")
package android.location

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class Location(val latitude: Double, val longitude: Double, val time: Long) {
    companion object {
        fun distanceBetween(a: Double, b: Double, c: Double, d: Double, out: FloatArray) {
            fun r(x: Double) = Math.toRadians(x)
            out[0] = (2 * 6_371_000 * asin(sqrt(sin(r(c - a) / 2).pow(2) + cos(r(a)) * cos(r(c)) * sin(r(d - b) / 2).pow(2)))).toFloat()
        }
    }
}
class LocationManager { fun getProviders(on: Boolean) = emptyList<String>(); fun getLastKnownLocation(p: String): Location? = null }
