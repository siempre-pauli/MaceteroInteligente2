package com.example.maceterointeligente

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var etCorreo: EditText
    private lateinit var etContrasena: EditText
    private lateinit var btnIniciarSesion: Button
    private lateinit var tvRegistrar: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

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

        auth = FirebaseAuth.getInstance()

        etCorreo = findViewById(R.id.etCorreo)
        etContrasena = findViewById(R.id.etContrasena)
        btnIniciarSesion = findViewById(R.id.btnIniciarSesion)
        tvRegistrar = findViewById(R.id.tvRegistrar)

        btnIniciarSesion.setOnClickListener {
            iniciarSesion()
        }

        tvRegistrar.setOnClickListener {
            etContrasena.text.clear()
            val intent = Intent(this, RegistroActivity::class.java)
            startActivity(intent)
        }
    }

    private fun iniciarSesion() {

        val correo = etCorreo.text.toString().trim()
        val contrasena = etContrasena.text.toString()

        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            etCorreo.error = "Ingresa un correo válido"
            return
        }

        if (contrasena.length < 6) {
            etContrasena.error = "Mínimo 6 caracteres"
            return
        }

        btnIniciarSesion.isEnabled = false
        tvRegistrar.isEnabled = false

        auth.signInWithEmailAndPassword(correo, contrasena)
            .addOnCompleteListener(this) { resultado ->

                btnIniciarSesion.isEnabled = true
                tvRegistrar.isEnabled = true

                if (resultado.isSuccessful) {

                    etContrasena.text.clear()

                    val intent = Intent(this, InicioActivity::class.java)
                    startActivity(intent)
                    finish()

                } else {

                    Toast.makeText(
                        this,
                        "No se pudo iniciar sesión. Revisa tus credenciales y conexión.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }
}