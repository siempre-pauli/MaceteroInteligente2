package com.example.maceterointeligente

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
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.UserProfileChangeRequest

class RegistroActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var etNombre: EditText
    private lateinit var etCorreo: EditText
    private lateinit var etContrasena: EditText
    private lateinit var etConfirmar: EditText
    private lateinit var btnRegistrar: Button
    private lateinit var tvVolverLogin: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_registro)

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

        etNombre = findViewById(R.id.etNombre)
        etCorreo = findViewById(R.id.etCorreoRegistro)
        etContrasena = findViewById(R.id.etContrasenaRegistro)
        etConfirmar = findViewById(R.id.etConfirmarContrasena)
        btnRegistrar = findViewById(R.id.btnRegistrar)
        tvVolverLogin = findViewById(R.id.tvVolverLogin)

        btnRegistrar.setOnClickListener {
            registrarUsuario()
        }

        tvVolverLogin.setOnClickListener {
            finish()
        }
    }

    private fun registrarUsuario() {

        val nombre = etNombre.text.toString().trim()
        val correo = etCorreo.text.toString().trim()
        val contrasena = etContrasena.text.toString()
        val confirmar = etConfirmar.text.toString()

        if (nombre.isEmpty()) {
            etNombre.error = "Ingresa tu nombre"
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            etCorreo.error = "Ingresa un correo válido"
            return
        }

        if (contrasena.length < 6) {
            etContrasena.error = "Mínimo 6 caracteres"
            return
        }

        if (contrasena != confirmar) {
            etConfirmar.error = "Las contraseñas no coinciden"
            return
        }

        btnRegistrar.isEnabled = false
        tvVolverLogin.isEnabled = false

        auth.createUserWithEmailAndPassword(correo, contrasena)
            .addOnCompleteListener(this) { resultado ->

                if (resultado.isSuccessful) {

                    val usuario = resultado.result.user

                    val perfil = UserProfileChangeRequest.Builder()
                        .setDisplayName(nombre)
                        .build()

                    if (usuario != null) {
                        usuario.updateProfile(perfil)
                            .addOnCompleteListener(this) { actualizacion ->

                                auth.signOut()

                                val mensaje = if (actualizacion.isSuccessful) {
                                    "Cuenta creada correctamente"
                                } else {
                                    "Cuenta creada, pero no se pudo guardar el nombre"
                                }

                                Toast.makeText(
                                    this, mensaje,
                                    Toast.LENGTH_LONG
                                ).show()

                                finish()
                            }
                    } else {
                        auth.signOut()
                        finish()
                    }

                } else {

                    btnRegistrar.isEnabled = true
                    tvVolverLogin.isEnabled = true

                    val mensaje =
                        if (resultado.exception is FirebaseAuthUserCollisionException) {
                            "Este correo ya está registrado"
                        } else {
                            "No se pudo crear la cuenta. Revisa tus datos y conexión."
                        }

                    Toast.makeText(
                        this, mensaje,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }
}