package com.example.maceterointeligente

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistorialActivity : AppCompatActivity() {

    private lateinit var referencia: Query
    private lateinit var contenedor: LinearLayout
    private lateinit var tvCantidad: TextView
    private lateinit var tvEstado: TextView

    private var listener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_historial)

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { v, insets ->
            val barras = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )
            v.setPadding(
                barras.left, barras.top,
                barras.right, barras.bottom
            )
            insets
        }

        if (FirebaseAuth.getInstance().currentUser == null) {
            finish()
            return
        }

        contenedor = findViewById(R.id.contenedorHistorial)
        tvCantidad = findViewById(R.id.tvCantidadMediciones)
        tvEstado = findViewById(R.id.tvEstadoHistorial)

        referencia = FirebaseDatabase.getInstance(
            "https://ev2macetero-default-rtdb.firebaseio.com"
        ).getReference("macetero")
            .child("historial")
            .orderByKey()
            .limitToLast(50)

        findViewById<Button>(R.id.btnVolverHistorial)
            .setOnClickListener {
                finish()
            }
    }

    override fun onStart() {
        super.onStart()

        if (::referencia.isInitialized) {
            cargarHistorial()
        }
    }

    override fun onStop() {

        listener?.let {
            referencia.removeEventListener(it)
        }

        listener = null

        super.onStop()
    }

    private fun cargarHistorial() {

        if (listener != null) return

        listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {

                contenedor.removeAllViews()

                val mediciones = snapshot.children.toList()
                    .sortedByDescending {
                        (it.child("fecha").value as? Number)
                            ?.toLong() ?: 0L
                    }

                tvCantidad.text =
                    "Mediciones mostradas: ${mediciones.size}"

                if (mediciones.isEmpty()) {

                    tvEstado.text =
                        "Todavía no existen mediciones registradas."

                } else {

                    tvEstado.text =
                        "Últimas mediciones del macetero"

                    mediciones.forEach {
                        agregarMedicion(it)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {

                contenedor.removeAllViews()

                tvEstado.text =
                    "No se pudo consultar el historial."

                tvCantidad.text = "Mediciones no disponibles"
            }
        }

        referencia.addValueEventListener(listener!!)
    }

    private fun agregarMedicion(datos: DataSnapshot) {

        val humedad =
            (datos.child("humedadSuelo").value as? Number)
                ?.toInt()

        val temperatura =
            datos.child("temperatura").value as? Number

        val ambiente =
            datos.child("humedadAmbiente").value as? Number

        val fecha =
            (datos.child("fecha").value as? Number)
                ?.toLong()

        val umbral =
            (datos.child("umbralHumedad").value as? Number)
                ?.toInt()

        val simulado =
            datos.child("simulado").value as? Boolean

        val formato = SimpleDateFormat(
            "dd/MM/yyyy - HH:mm:ss",
            Locale("es", "CL")
        )

        val fechaTexto = fecha?.let {
            formato.format(Date(it))
        } ?: "Fecha no disponible"

        val estado = when {
            humedad == null || umbral == null ->
                "Estado no disponible"

            humedad < umbral ->
                "Necesita riego"

            else ->
                "Humedad adecuada"
        }

        val colorEstado = when {
            humedad == null || umbral == null ->
                "#657963"

            humedad < umbral ->
                "#C62828"

            else ->
                "#387749"
        }

        val tarjeta = LinearLayout(this)

        tarjeta.orientation = LinearLayout.VERTICAL

        val parametros = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        parametros.bottomMargin = dp(14)

        tarjeta.layoutParams = parametros

        tarjeta.setPadding(
            dp(18), dp(18), dp(18), dp(18)
        )

        val fondo = GradientDrawable()
        fondo.setColor(Color.WHITE)
        fondo.cornerRadius = dp(12).toFloat()

        tarjeta.background = fondo

        agregarTexto(
            tarjeta, fechaTexto,
            13f, "#657963"
        )

        agregarTexto(
            tarjeta,
            "💧 Humedad del suelo: " +
                    (humedad?.let { "$it%" } ?: "--%"),
            24f, colorEstado, true
        )

        agregarTexto(
            tarjeta, estado,
            16f, colorEstado, true
        )

        agregarTexto(
            tarjeta,
            "🌡️ Temperatura: " +
                    (temperatura?.let { "$it °C" } ?: "-- °C"),
            15f, "#285B38"
        )

        agregarTexto(
            tarjeta,
            "Humedad ambiental: " +
                    (ambiente?.let { "$it%" } ?: "--%"),
            15f, "#285B38"
        )

        agregarTexto(
            tarjeta,
            when (simulado) {
                true -> "Medición simulada"
                false -> "Medición de ESP32"
                null -> "Origen no identificado"
            },
            13f, "#657963"
        )

        contenedor.addView(tarjeta)
    }

    private fun agregarTexto(
        contenedor: LinearLayout,
        mensaje: String,
        tamano: Float,
        color: String,
        negrita: Boolean = false
    ) {

        val texto = TextView(this)

        texto.text = mensaje
        texto.textSize = tamano
        texto.setTextColor(Color.parseColor(color))
        texto.setPadding(0, dp(5), 0, dp(5))

        if (negrita) {
            texto.setTypeface(null, Typeface.BOLD)
        }

        contenedor.addView(texto)
    }

    private fun dp(valor: Int): Int {
        return (
                valor * resources.displayMetrics.density
                ).toInt()
    }
}