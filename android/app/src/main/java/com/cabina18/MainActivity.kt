package com.cabina18

import android.app.Activity
import android.app.AlertDialog
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Choreographer
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout

class MainActivity : Activity(), Choreographer.FrameCallback {
    private lateinit var cab: Cab
    private val link = Link()
    private lateinit var view: CabinView
    private var running = false
    private var last = 0L
    private val prefs by lazy { getSharedPreferences("cabina", MODE_PRIVATE) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        cab = Cab(Choice.load(prefs.getString("caja", null)), Modes.load(prefs.getString("modos", null)), Versions.load(prefs.getString("retardadores", null)),
            prefs.getInt("giro", Wheel.TURNS[1]), prefs.getBoolean("regreso_rapido", false))
        view = CabinView(this, cab, ::askConnection) { prefs.edit().putString("caja", it.save()).putString("modos", Modes.save(cab.modes)).putString("retardadores", Versions.save(cab.versions))
            .putInt("giro", cab.wheel.turn).putBoolean("regreso_rapido", cab.wheel.fast).apply() }
        setContentView(view)
    }

    override fun onResume() {
        super.onResume(); fullscreen()
        link.start(prefs.getString("ip", null))
        running = true; last = 0; Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onPause() {
        running = false; view.dropFingers()
        link.send(cab.lastFrame()); link.stop()
        super.onPause()
    }

    @Deprecated("Atrás cierra primero la pantalla de cajas")
    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (!view.back()) super.onBackPressed() }

    override fun onWindowFocusChanged(focus: Boolean) { super.onWindowFocusChanged(focus); if (focus) fullscreen() else view.dropFingers() }

    /** Cada cuadro: avanza el volante y los pulsos, y envía el estado (unas 60 veces por segundo). */
    override fun doFrame(now: Long) {
        if (!running) return
        Choreographer.getInstance().postFrameCallback(this)
        if (last == 0L) { last = now; return }
        val ms = ((now - last) / 1_000_000).toInt()
        if (ms < 15) return
        last += ms * 1_000_000L
        cab.game = if (link.connected) link.game else null
        link.send(cab.frame(ms.coerceAtMost(50)))
        view.connected = link.connected; view.buttons = link.buttons
        view.invalidate()
    }

    private fun askConnection() {
        view.dropFingers()
        val box = EditText(this).apply {
            hint = "Vacío = buscar sola"; setText(prefs.getString("ip", "")); setSingleLine()
            inputType = InputType.TYPE_CLASS_PHONE
        }
        val pad = (20 * resources.displayMetrics.density).toInt()
        AlertDialog.Builder(this)
            .setTitle(if (link.connected) "Conectado a la PC" else "Buscando la PC…")
            .setMessage("El teléfono y la PC deben estar en la misma red Wi-Fi. Si no la encuentra, escribe la IP que muestra el programa de la PC." +
                if (!link.connected) "" else if (cab.game != null) "\n\nJuego: la app muestra lo que está encendido en ATS." else "\n\nJuego: sin datos. Abre ATS con el complemento Cabina18-ATS.dll para ver lo que está encendido de verdad.")
            .setView(FrameLayout(this).apply { setPadding(pad, 0, pad, 0); addView(box) })
            .setPositiveButton("Conectar") { _, _ ->
                val ip = box.text.toString().trim()
                prefs.edit().putString("ip", ip).apply(); link.start(ip)
            }
            .setNegativeButton("Cerrar", null).show()
    }

    @Suppress("DEPRECATION")
    private fun fullscreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply { hide(WindowInsets.Type.systemBars()); systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        } else window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}
