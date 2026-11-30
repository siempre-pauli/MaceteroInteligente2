package com.example.maceterointeligente

import android.os.Bundle
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase

class ControlActivity : AppCompatActivity() {

    private lateinit var referencia: DatabaseReference

    private lateinit var rgModo: RadioGroup
    private lateinit var rgLuces: RadioGroup
    private lateinit var sbUmbral: SeekBar
    private lateinit var tvUmbral: TextView
    private lateinit var tvDescripcionModo: TextView
    private lateinit var tvDescripcionUmbral: TextView
    private lateinit var tvEstadoControl: TextView
    private lateinit var btnGuardar: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_control)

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

        referencia = FirebaseDatabase.getInstance(
            "https://ev2macetero-default-rtdb.firebaseio.com"
        ).getReference("macetero").child("configuracion")

        rgModo = findViewById(R.id.rgModo)
        rgLuces = findViewById(R.id.rgLuces)
        sbUmbral = findViewById(R.id.sbUmbral)
        tvUmbral = findViewById(R.id.tvUmbral)
        tvDescripcionModo = findViewById(R.id.tvDescripcionModo)
        tvDescripcionUmbral = findViewById(R.id.tvDescripcionUmbral)
        tvEstadoControl = findViewById(R.id.tvEstadoControl)
        btnGuardar = findViewById(R.id.btnGuardarConfiguracion)

        val btnVolver = findViewById<Button>(R.id.btnVolver)

        rgModo.setOnCheckedChangeListener { _, _ ->
            actualizarModo()
        }

        sbUmbral.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    actualizarUmbral(progress)
                }

                override fun onStartTrackingTouch(
                    seekBar: SeekBar?
                ) {}

                override fun onStopTrackingTouch(
                    seekBar: SeekBar?
                ) {}
            }
        )

        btnGuardar.setOnClickListener {
            guardarConfiguracion()
        }

        btnVolver.setOnClickListener {
            finish()
        }

        actualizarModo()
        cargarConfiguracion()
    }

    private fun actualizarModo() {

        val automatico =
            rgModo.checkedRadioButtonId == R.id.rbAutomatico

        tvDescripcionModo.text = if (automatico) {
            "Las luces se controlan según la humedad del suelo."
        } else {
            "Selecciona la luz que deseas encender."
        }

        for (i in 0 until rgLuces.childCount) {
            rgLuces.getChildAt(i).isEnabled = !automatico
        }
    }

    private fun actualizarUmbral(valor: Int) {

        tvUmbral.text = "$valor%"

        tvDescripcionUmbral.text =
            "Si la humedad baja del $valor%, la planta necesita riego."
    }

    private fun cargarConfiguracion() {

        referencia.get()
            .addOnSuccessListener { datos ->

                val automatico =
                    datos.child("modoAutomatico")
                        .getValue(Boolean::class.java) ?: true

                val umbral =
                    (datos.child("umbralHumedad").value as? Number)
                        ?.toInt() ?: 40

                val ledManual =
                    datos.child("ledManual")
                        .getValue(String::class.java) ?: "VERDE"

                if (automatico) {
                    rgModo.check(R.id.rbAutomatico)
                } else {
                    rgModo.check(R.id.rbManual)
                }

                sbUmbral.progress = umbral.coerceIn(0, 100)

                when (ledManual) {
                    "ROJO" -> rgLuces.check(R.id.rbLedRojo)
                    "APAGADO" -> rgLuces.check(R.id.rbApagarLuces)
                    else -> rgLuces.check(R.id.rbLedVerde)
                }

                actualizarModo()
                actualizarUmbral(sbUmbral.progress)

                tvEstadoControl.text =
                    "Configuración cargada desde Firebase"

                btnGuardar.isEnabled = true

            }
            .addOnFailureListener {

                tvEstadoControl.text =
                    "No se pudo cargar la configuración"

                Toast.makeText(
                    this,
                    "Revisa la conexión y los permisos",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun guardarConfiguracion() {

        val automatico =
            rgModo.checkedRadioButtonId == R.id.rbAutomatico

        val ledManual = when (rgLuces.checkedRadioButtonId) {
            R.id.rbLedRojo -> "ROJO"
            R.id.rbApagarLuces -> "APAGADO"
            else -> "VERDE"
        }

        val configuracion = mapOf(
            "modoAutomatico" to automatico,
            "umbralHumedad" to sbUmbral.progress,
            "ledManual" to ledManual
        )

        btnGuardar.isEnabled = false

        tvEstadoControl.text = "Guardando configuración..."

        referencia.updateChildren(configuracion)
            .addOnSuccessListener {

                btnGuardar.isEnabled = true

                tvEstadoControl.text =
                    "Instrucción guardada en Firebase"

                Toast.makeText(
                    this,
                    "Configuración guardada correctamente",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener {

                btnGuardar.isEnabled = true

                tvEstadoControl.text =
                    "No se pudo guardar la configuración"

                Toast.makeText(
                    this,
                    "Revisa los permisos de Firebase",
                    Toast.LENGTH_LONG
                ).show()
            }
    }
}