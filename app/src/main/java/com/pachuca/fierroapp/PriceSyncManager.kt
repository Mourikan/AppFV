package com.pachuca.fierroapp

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class PriceSyncManager(
    context: Context,
    private val url: String = MaterialRepository.PRECIOS_URL
) {

    private val repositorio = MaterialRepository(context)
    private val hiloPrincipal = Handler(Looper.getMainLooper())

    /** Descarga en segundo plano; guarda y avisa en el hilo principal. Nunca lanza errores. */
    fun sincronizar(alTerminar: (Boolean) -> Unit) {
        Thread {
            val precios = try {
                interpretar(descargar())
            } catch (e: Exception) {
                null
            }
            hiloPrincipal.post {
                if (precios != null) repositorio.aplicarPreciosRemotos(precios)
                alTerminar(precios != null)
            }
        }.start()
    }

    private fun descargar(): String {
        val conexion = URL(url).openConnection() as HttpURLConnection
        try {
            conexion.connectTimeout = TIMEOUT_MS
            conexion.readTimeout = TIMEOUT_MS
            conexion.useCaches = false
            check(conexion.responseCode == HttpURLConnection.HTTP_OK)
            return conexion.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conexion.disconnect()
        }
    }

    private fun interpretar(texto: String): PreciosRemotos {
        val json = JSONObject(texto)
        val fecha = json.getString("fecha_texto")
        val epochMs = json.getLong("epoch_ms")
        val lista = json.getJSONArray("materiales")
        val precios = HashMap<String, Double>()
        for (i in 0 until lista.length()) {
            val item = lista.getJSONObject(i)
            val precio = item.getDouble("precio_piso")
            if (precio > PRECIO_MINIMO && precio < PRECIO_MAXIMO) {
                precios[item.getString("id")] = precio
            }
        }
        check(fecha.isNotBlank() && epochMs > 0L && precios.isNotEmpty())
        return PreciosRemotos(fecha, epochMs, precios)
    }

    private companion object {
        const val TIMEOUT_MS = 5000
        const val PRECIO_MINIMO = 0.5
        const val PRECIO_MAXIMO = 500.0
    }
}

class PreciosRemotos(
    val fechaTexto: String,
    val epochMs: Long,
    val preciosPorId: Map<String, Double>
)
