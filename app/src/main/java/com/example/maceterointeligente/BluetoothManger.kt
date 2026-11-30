package com.example.maceterointeligente

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.util.UUID

object BluetoothManager {

    private val uuid = UUID.fromString(
        "00001101-0000-1000-8000-00805F9B34FB"
    )

    @Volatile
    private var socket: BluetoothSocket? = null

    private var socketLectura: BluetoothSocket? = null

    fun estaConectado(): Boolean {
        return socket?.isConnected == true
    }

    @SuppressLint("MissingPermission")
    fun conectar(
        dispositivo: BluetoothDevice,
        resultado: (Boolean) -> Unit
    ) {
        desconectar()

        val nuevoSocket = try {
            dispositivo.createRfcommSocketToServiceRecord(uuid)
        } catch (e: Exception) {
            resultado(false)
            return
        }

        socket = nuevoSocket

        Thread {
            try {
                nuevoSocket.connect()

                if (socket === nuevoSocket) {
                    resultado(true)
                }

            } catch (e: Exception) {
                if (cerrarSocket(nuevoSocket)) {
                    resultado(false)
                }
            }
        }.start()
    }

    fun enviar(
        mensaje: String,
        resultado: (Boolean) -> Unit = {}
    ) {
        val conexion = socket

        if (conexion == null || !conexion.isConnected) {
            resultado(false)
            return
        }

        Thread {
            try {
                synchronized(conexion) {
                    val datos = "$mensaje\n"
                        .toByteArray(Charsets.UTF_8)

                    conexion.outputStream.write(datos)
                    conexion.outputStream.flush()
                }

                resultado(true)

            } catch (e: Exception) {
                cerrarSocket(conexion)
                resultado(false)
            }
        }.start()
    }

    @Synchronized
    fun iniciarRecepcion(
        recibir: (String) -> Unit,
        conexionPerdida: () -> Unit = {}
    ) {
        val conexion = socket ?: return

        if (!conexion.isConnected ||
            socketLectura === conexion) {
            return
        }

        socketLectura = conexion

        Thread {
            try {
                val lector = conexion.inputStream
                    .bufferedReader(Charsets.UTF_8)

                while (socket === conexion) {
                    val mensaje = lector.readLine() ?: break

                    if (mensaje.isNotBlank() &&
                        socket === conexion) {
                        recibir(mensaje)
                    }
                }

            } catch (e: Exception) {
                // Se finaliza la recepción.
            } finally {
                if (cerrarSocket(conexion)) {
                    conexionPerdida()
                }
            }
        }.start()
    }

    @Synchronized
    private fun cerrarSocket(
        conexion: BluetoothSocket
    ): Boolean {
        if (socket !== conexion) {
            return false
        }

        desconectar()
        return true
    }

    @Synchronized
    fun desconectar() {
        val anterior = socket

        socket = null
        socketLectura = null

        try {
            anterior?.close()
        } catch (e: Exception) {
        }
    }
}
