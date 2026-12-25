package android.app

import android.content.Context
import com.foldnotes.mac.Files
import java.util.Calendar
import javax.swing.JOptionPane
import javax.swing.JSpinner
import javax.swing.SpinnerDateModel

private fun ask(title: String, pattern: String, c: Calendar, step: Int): Calendar? {
    val s = JSpinner(SpinnerDateModel(c.time, null, null, step)); s.editor = JSpinner.DateEditor(s, pattern)
    if (JOptionPane.showConfirmDialog(Files.frame, s, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null
    return Calendar.getInstance().apply { time = s.value as java.util.Date }
}

class DatePickerDialog(@Suppress("UNUSED_PARAMETER") c: Context, private val done: (Any?, Int, Int, Int) -> Unit, private val y: Int, private val m: Int, private val d: Int) {
    fun show() { ask("Deň pripomienky", "d. M. yyyy", Calendar.getInstance().apply { set(y, m, d) }, Calendar.DAY_OF_MONTH)?.let { done(null, it.get(Calendar.YEAR), it.get(Calendar.MONTH), it.get(Calendar.DAY_OF_MONTH)) } }
}

class TimePickerDialog(@Suppress("UNUSED_PARAMETER") c: Context, private val done: (Any?, Int, Int) -> Unit, private val h: Int, private val m: Int, @Suppress("UNUSED_PARAMETER") day: Boolean) {
    fun show() { ask("Čas pripomienky", "HH:mm", Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m) }, Calendar.MINUTE)?.let { done(null, it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE)) } }
}
