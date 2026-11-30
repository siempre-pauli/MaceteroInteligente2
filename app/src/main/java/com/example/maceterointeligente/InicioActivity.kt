package com.example.maceterointeligente

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.firebase.database.ServerValue
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject

class InicioActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var referencia: DatabaseReference
    private var listener: ValueEventListener? = null
    private var listenerConfiguracion: ValueEventListener? = null

    private lateinit var tvConexion: TextView
    private lateinit var tvHumedadSuelo: TextView
    private lateinit var tvTemperatura: TextView
    private lateinit var tvHumedadAmbiente: TextView
    private lateinit var tvEstadoPlanta: TextView
    private lateinit var tvRecomendacion: TextView
    private lateinit var tvLedVerde: TextView
    private lateinit var tvLedRojo: TextView
    private lateinit var progresoHumedad: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_inicio)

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

        val usuario = auth.currentUser

        if (usuario == null) {
            volverLogin()
            return
        }

        referencia = FirebaseDatabase.getInstance(
            "https://ev2macetero-default-rtdb.firebaseio.com"
        ).getReference("macetero")

        val tvBienvenida =
            findViewById<TextView>(R.id.tvBienvenida)

        val btnCerrarSesion =
            findViewById<Button>(R.id.btnCerrarSesion)

        val btnBluetooth =
            findViewById<Button>(R.id.btnBluetooth)

        btnBluetooth.setOnClickListener {

            if (BluetoothManager.estaConectado()) {

                BluetoothManager.desconectar()
                detenerConfiguracionBluetooth()

                btnBluetooth.text =
                    "Conectar ESP32 por Bluetooth"

            } else {

                solicitarPermisoBluetooth()
            }
        }
        val btnSimular =
            findViewById<Button>(R.id.btnSimular)

        btnSimular.setOnClickListener {

            val opciones = arrayOf(
                "Tierra seca (20%)",
                "Humedad adecuada (65%)",
                "Tierra muy húmeda (90%)"
            )

            AlertDialog.Builder(this)
                .setTitle("Simular medición")
                .setItems(opciones) { _, posicion ->

                    when (posicion) {
                        0 ->simularMedicion(20, 27, 45, btnSimular)
                        1 ->simularMedicion(65, 23, 58, btnSimular)
                        2 ->simularMedicion(90, 21, 75, btnSimular)
                    }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        val btnControl =
            findViewById<Button>(R.id.btnControl)

        btnControl.isEnabled = true

        btnControl.setOnClickListener {
            val intent = Intent(this, ControlActivity::class.java)
            startActivity(intent)
        }
        val btnHistorial =
            findViewById<Button>(R.id.btnHistorial)

        btnHistorial.isEnabled = true

        btnHistorial.setOnClickListener {
            val intent = Intent(this, HistorialActivity::class.java)
            startActivity(intent)
        }

        tvConexion = findViewById(R.id.tvConexion)
        tvHumedadSuelo = findViewById(R.id.tvHumedadSuelo)
        tvTemperatura = findViewById(R.id.tvTemperatura)
        tvHumedadAmbiente = findViewById(R.id.tvHumedadAmbiente)
        tvEstadoPlanta = findViewById(R.id.tvEstadoPlanta)
        tvRecomendacion = findViewById(R.id.tvRecomendacion)
        tvLedVerde = findViewById(R.id.tvLedVerde)
        tvLedRojo = findViewById(R.id.tvLedRojo)
        progresoHumedad = findViewById(R.id.progresoHumedad)

        val nombre = usuario.displayName

        tvBienvenida.text = if (nombre.isNullOrBlank()) {
            "¡Bienvenido/a!"
        } else {
            "¡Hola, $nombre!"
        }

        btnCerrarSesion.setOnClickListener {
            BluetoothManager.desconectar()
            detenerConfiguracionBluetooth()
            detenerLectura()
            auth.signOut()
            volverLogin()
        }
    }

    override fun onStart() {
        super.onStart()

        if (::referencia.isInitialized &&
            auth.currentUser != null) {
            escucharDatos()
        }
    }

    override fun onStop() {
        detenerLectura()
        super.onStop()
    }
    override fun onDestroy() {

        detenerConfiguracionBluetooth()
        BluetoothManager.desconectar()

        super.onDestroy()
    }

    private fun escucharDatos() {

        if (listener != null) return

        tvConexion.text = "Consultando Firebase..."

        listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {

                val sensores = snapshot.child("sensores")
                val actuadores = snapshot.child("actuadores")
                val configuracion = snapshot.child("configuracion")

                val humedadSuelo =
                    (sensores.child("humedadSuelo").value as? Number)
                        ?.toInt()

                val temperatura =
                    sensores.child("temperatura").value as? Number

                val humedadAmbiente =
                    sensores.child("humedadAmbiente").value as? Number

                val ledVerde =
                    actuadores.child("ledVerde").value as? Boolean

                val ledRojo =
                    actuadores.child("ledRojo").value as? Boolean

                val umbral =
                    (configuracion.child("umbralHumedad").value
                            as? Number)?.toInt() ?: 40

                val simulado =
                    sensores.child("simulado").value as? Boolean

                tvConexion.text = when (simulado) {
                    true -> "🟠 Datos simulados"
                    false -> "🟢 Mediciones reales del ESP32"
                    null -> "Esperando mediciones"
                }
                tvConexion.setTextColor(
                    Color.parseColor("#95681F")
                )

                tvHumedadSuelo.text =
                    humedadSuelo?.let { "$it%" } ?: "--%"

                tvTemperatura.text =
                    temperatura?.let { "$it °C" } ?: "-- °C"

                tvHumedadAmbiente.text =
                    humedadAmbiente?.let { "$it%" } ?: "--%"

                progresoHumedad.progress =
                    humedadSuelo?.coerceIn(0, 100) ?: 0

                tvLedVerde.text = when (ledVerde) {
                    true -> "🟢 LED verde: Encendido"
                    false -> "⚪ LED verde: Apagado"
                    null -> "LED verde: Sin datos"
                }

                tvLedRojo.text = when (ledRojo) {
                    true -> "🔴 LED rojo: Encendido"
                    false -> "⚪ LED rojo: Apagado"
                    null -> "LED rojo: Sin datos"
                }

                if (humedadSuelo == null) {

                    tvEstadoPlanta.text = "Esperando mediciones"
                    tvRecomendacion.text = "No hay datos disponibles."

                } else if (humedadSuelo < umbral) {

                    tvEstadoPlanta.text = "Humedad insuficiente"

                    tvEstadoPlanta.setTextColor(
                        Color.parseColor("#C62828")
                    )

                    tvRecomendacion.text =
                        "⚠️ Tu planta necesita riego."

                    tvRecomendacion.setBackgroundColor(
                        Color.parseColor("#FBE3E3")
                    )

                } else {

                    tvEstadoPlanta.text = "Humedad adecuada"

                    tvEstadoPlanta.setTextColor(
                        Color.parseColor("#387749")
                    )

                    tvRecomendacion.text =
                        "Tu planta no necesita riego."

                    tvRecomendacion.setBackgroundColor(
                        Color.parseColor("#E1EFDF")
                    )
                }
            }

            override fun onCancelled(error: DatabaseError) {

                tvConexion.text =
                    "Error al consultar: ${error.message}"

                tvConexion.setTextColor(
                    Color.parseColor("#C62828")
                )

                tvHumedadSuelo.text = "--%"
                tvTemperatura.text = "-- °C"
                tvHumedadAmbiente.text = "--%"
                progresoHumedad.progress = 0
                tvEstadoPlanta.text = "Datos no disponibles"
                tvRecomendacion.text = "Revisa los permisos de acceso."
                tvLedVerde.text = "LED verde: Sin datos"
                tvLedRojo.text = "LED rojo: Sin datos"
            }
        }

        referencia.addValueEventListener(listener!!)
    }

    private fun detenerLectura() {
        listener?.let {
            referencia.removeEventListener(it)
        }
        listener = null
    }
    private fun simularMedicion(
        humedad: Int,
        temperatura: Int,
        ambiente: Int,
        boton: Button
    ) {

        boton.isEnabled = false

        referencia.get()
            .addOnSuccessListener { datos ->

                val simulado =
                    datos.child("sensores")
                        .child("simulado").value as? Boolean

                if (simulado != true) {

                    boton.isEnabled = true

                    Toast.makeText(
                        this,
                        "El modo de simulación no está habilitado",
                        Toast.LENGTH_LONG
                    ).show()

                    return@addOnSuccessListener
                }

                val configuracion =
                    datos.child("configuracion")

                val automatico =
                    configuracion.child("modoAutomatico")
                        .value as? Boolean ?: true

                val umbral =
                    (configuracion.child("umbralHumedad")
                        .value as? Number)?.toInt() ?: 40

                val ledManual =
                    configuracion.child("ledManual")
                        .value as? String ?: "VERDE"

                val ledVerde = if (automatico) {
                    humedad >= umbral
                } else {
                    ledManual == "VERDE"
                }

                val ledRojo = if (automatico) {
                    humedad < umbral
                } else {
                    ledManual == "ROJO"
                }

                val sensores = mapOf(
                    "humedadSuelo" to humedad,
                    "temperatura" to temperatura,
                    "humedadAmbiente" to ambiente,
                    "simulado" to true
                )

                val actuadores = mapOf(
                    "ledVerde" to ledVerde,
                    "ledRojo" to ledRojo
                )

                val medicion = mapOf(
                    "humedadSuelo" to humedad,
                    "temperatura" to temperatura,
                    "humedadAmbiente" to ambiente,
                    "umbralHumedad" to umbral,
                    "simulado" to true,
                    "fecha" to ServerValue.TIMESTAMP
                )

                val id = referencia.child("historial")
                    .push().key ?: run {
                    boton.isEnabled = true
                    return@addOnSuccessListener
                }

                val cambios = mapOf(
                    "sensores" to sensores,
                    "actuadores" to actuadores,
                    "historial/$id" to medicion
                )

                referencia.updateChildren(cambios)
                    .addOnSuccessListener {

                        boton.isEnabled = true

                        Toast.makeText(
                            this,
                            "Medición simulada correctamente",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .addOnFailureListener {

                        boton.isEnabled = true

                        Toast.makeText(
                            this,
                            "No se pudo guardar la medición",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .addOnFailureListener {

                boton.isEnabled = true

                Toast.makeText(
                    this,
                    "No se pudo consultar la configuración",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun solicitarPermisoBluetooth() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                100
            )

        } else {

            mostrarDispositivosBluetooth()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == 100) {

            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {

                mostrarDispositivosBluetooth()

            } else {

                Toast.makeText(
                    this,
                    "Debes permitir el acceso a Bluetooth",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun mostrarDispositivosBluetooth() {

        val adaptador =
            getSystemService(
                android.bluetooth.BluetoothManager::class.java
            )?.adapter

        if (adaptador == null) {

            Toast.makeText(
                this,
                "Este dispositivo no dispone de Bluetooth",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        if (!adaptador.isEnabled) {

            startActivity(
                Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            )

            return
        }

        val dispositivos = adaptador.bondedDevices.toList()

        if (dispositivos.isEmpty()) {

            AlertDialog.Builder(this)
                .setTitle("Dispositivos Bluetooth")
                .setMessage(
                    "No hay dispositivos vinculados. " +
                            "Vincula primero la ESP32 desde los ajustes."
                )
                .setPositiveButton("Abrir ajustes") { _, _ ->

                    startActivity(
                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                    )
                }
                .setNegativeButton("Cancelar", null)
                .show()

            return
        }

        val nombres = dispositivos.map {
            "${it.name ?: "Dispositivo"}\n${it.address}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Seleccionar dispositivo Bluetooth")
            .setItems(nombres) { _, posicion ->

                val dispositivo = dispositivos[posicion]

                val boton =
                    findViewById<Button>(R.id.btnBluetooth)

                boton.isEnabled = false
                boton.text = "Conectando..."

                BluetoothManager.conectar(dispositivo) { exito ->

                    runOnUiThread {

                        if (!isFinishing && !isDestroyed) {

                            boton.isEnabled = true

                            if (exito) {

                                boton.text =
                                    "Desconectar Bluetooth"

                                escucharConfiguracionBluetooth()
                                BluetoothManager.iniciarRecepcion(
                                    recibir = { mensaje ->
                                        runOnUiThread {
                                            recibirMedicionBluetooth(mensaje)
                                        }
                                    },
                                    conexionPerdida = {
                                        runOnUiThread {
                                            detenerConfiguracionBluetooth()
                                            boton.text =
                                                "Conectar ESP32 por Bluetooth"

                                            tvConexion.text =
                                                "Bluetooth desconectado"
                                        }
                                    }
                                )

                                Toast.makeText(
                                    this,
                                    "Conexión Bluetooth exitosa",
                                    Toast.LENGTH_LONG
                                ).show()

                            } else {

                                boton.text =
                                    "Conectar ESP32 por Bluetooth"

                                Toast.makeText(
                                    this,
                                    "No se pudo conectar al dispositivo",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            }
            .setNeutralButton("Vincular dispositivo") { _, _ ->

                startActivity(
                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                )
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun escucharConfiguracionBluetooth() {

        if (listenerConfiguracion != null) return

        listenerConfiguracion = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {

                if (auth.currentUser == null ||
                    !BluetoothManager.estaConectado()) {
                    return
                }

                val automatico =
                    snapshot.child("modoAutomatico")
                        .value as? Boolean ?: true

                val umbral =
                    (snapshot.child("umbralHumedad")
                        .value as? Number)?.toInt() ?: 40

                val ledManual =
                    snapshot.child("ledManual")
                        .value as? String ?: "VERDE"

                if (umbral !in 0..100 ||
                    ledManual !in listOf(
                        "VERDE", "ROJO", "APAGADO"
                    )) {
                    return
                }

                val mensaje = JSONObject().apply {
                    put("tipo", "configuracion")
                    put("modoAutomatico", automatico)
                    put("umbralHumedad", umbral)
                    put("ledManual", ledManual)
                }

                BluetoothManager.enviar(
                    mensaje.toString()
                ) { exito ->

                    runOnUiThread {

                        if (!exito) {
                            detenerConfiguracionBluetooth()

                            findViewById<Button>(
                                R.id.btnBluetooth
                            ).text =
                                "Conectar ESP32 por Bluetooth"

                            Toast.makeText(
                                this@InicioActivity,
                                "No se pudo enviar al ESP32",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {

                android.util.Log.e(
                    "Macetero",
                    error.message
                )
            }
        }

        referencia.child("configuracion")
            .addValueEventListener(listenerConfiguracion!!)
    }

    private fun detenerConfiguracionBluetooth() {

        listenerConfiguracion?.let {
            referencia.child("configuracion")
                .removeEventListener(it)
        }

        listenerConfiguracion = null
    }

    private fun recibirMedicionBluetooth(mensaje: String) {

        try {
            val datos = JSONObject(mensaje)

            val humedad = datos.getInt("humedadSuelo")
            val temperatura = datos.getDouble("temperatura")
            val ambiente = datos.getDouble("humedadAmbiente")
            val ledVerde = datos.getBoolean("ledVerde")
            val ledRojo = datos.getBoolean("ledRojo")

            if (humedad !in 0..100 ||
                ambiente !in 0.0..100.0 ||
                temperatura !in -40.0..80.0) {
                return
            }

            if (auth.currentUser == null) return

            referencia.child("configuracion").get()
                .addOnSuccessListener { configuracion ->

                    if (auth.currentUser == null) {
                        return@addOnSuccessListener
                    }

                    val umbral =
                        (configuracion.child("umbralHumedad")
                            .value as? Number)?.toInt() ?: 40

                    val sensores = mapOf(
                        "humedadSuelo" to humedad,
                        "temperatura" to temperatura,
                        "humedadAmbiente" to ambiente,
                        "simulado" to false
                    )

                    val actuadores = mapOf(
                        "ledVerde" to ledVerde,
                        "ledRojo" to ledRojo
                    )

                    val medicion = mapOf(
                        "humedadSuelo" to humedad,
                        "temperatura" to temperatura,
                        "humedadAmbiente" to ambiente,
                        "umbralHumedad" to umbral,
                        "simulado" to false,
                        "fecha" to ServerValue.TIMESTAMP
                    )

                    val id = referencia.child("historial")
                        .push().key ?: return@addOnSuccessListener

                    val cambios = mapOf(
                        "sensores" to sensores,
                        "actuadores" to actuadores,
                        "historial/$id" to medicion
                    )

                    referencia.updateChildren(cambios)
                        .addOnFailureListener {
                            android.util.Log.e(
                                "Macetero",
                                "Error al guardar medición",
                                it
                            )
                        }
                }
                .addOnFailureListener {
                    android.util.Log.e(
                        "Macetero",
                        "Error al consultar configuración",
                        it
                    )
                }

        } catch (e: Exception) {
            android.util.Log.e(
                "Macetero",
                "Medición Bluetooth inválida",
                e
            )
        }
    }

    private fun volverLogin() {

        val intent = Intent(this, MainActivity::class.java)

        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
        finish()
    }
}