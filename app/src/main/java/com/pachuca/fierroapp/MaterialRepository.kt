package com.pachuca.fierroapp

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class MaterialRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NOMBRE, Context.MODE_PRIVATE)

    init {
        if (!prefs.contains(CLAVE_MATERIALES)) {
            guardarDatosIniciales()
        }
    }

    val ultimaActualizacionTexto: String
        get() = prefs.getString(CLAVE_FECHA_TEXTO, null) ?: FECHA_INICIAL

    val ultimaActualizacionEpochMs: Long
        get() = prefs.getLong(CLAVE_FECHA_EPOCH, 0L)

    fun obtenerMateriales(): List<Material> {
        val json = JSONArray(prefs.getString(CLAVE_MATERIALES, null) ?: "[]")
        return List(json.length()) { i -> desdeJson(json.getJSONObject(i)) }
    }

    fun obtenerMaterial(id: String): Material? = obtenerMateriales().find { it.id == id }

    fun estaDesactualizado(): Boolean =
        (System.currentTimeMillis() - ultimaActualizacionEpochMs) > LIMITE_DESACTUALIZADO_MS

    fun guardarMateriales(materiales: List<Material>) {
        prefs.edit().putString(CLAVE_MATERIALES, aJson(materiales)).apply()
    }

    /** Cambia solo el precio piso; respeta el margen y el factor local del dueño. */
    fun aplicarPreciosRemotos(remotos: PreciosRemotos) {
        val materiales = obtenerMateriales().map {
            it.copy(precioPisoNacional = remotos.preciosPorId[it.id] ?: it.precioPisoNacional)
        }
        prefs.edit()
            .putString(CLAVE_MATERIALES, aJson(materiales))
            .putString(CLAVE_FECHA_TEXTO, remotos.fechaTexto)
            .putLong(CLAVE_FECHA_EPOCH, remotos.epochMs)
            .apply()
    }

    private fun guardarDatosIniciales() {
        prefs.edit()
            .putString(CLAVE_MATERIALES, aJson(materialesIniciales()))
            .putString(CLAVE_FECHA_TEXTO, FECHA_INICIAL)
            .putLong(CLAVE_FECHA_EPOCH, System.currentTimeMillis())
            .apply()
    }

    private fun materialesIniciales(): List<Material> = listOf(
        Material("cobre_1ra", "Cobre 1ra", 207.20, MARGEN_COBRE),
        Material("cobre_quemado", "Cobre Quemado", 179.00, MARGEN_COBRE),
        Material("bronce", "Bronce", 122.50, MARGEN_COBRE),
        Material("aluminio_perfil", "Aluminio Perfil", 32.20, MARGEN_GENERAL),
        Material("latas_aluminio", "Latas Aluminio", 24.60, MARGEN_GENERAL),
        Material("fierro_pesado", "Fierro Pesado", 3.00, MARGEN_GENERAL),
        Material("fierro_mixto", "Fierro Mixto", 2.50, MARGEN_GENERAL),
        Material("lamina", "Lámina", 2.00, MARGEN_GENERAL),
        Material("pet", "PET", 4.00, MARGEN_GENERAL),
        Material("carton", "Cartón", 1.50, MARGEN_GENERAL)
    )

    private fun aJson(materiales: List<Material>): String {
        val json = JSONArray()
        materiales.forEach { json.put(aJson(it)) }
        return json.toString()
    }

    private fun aJson(material: Material): JSONObject = JSONObject()
        .put("id", material.id)
        .put("nombre", material.nombre)
        .put("precioPisoNacional", material.precioPisoNacional)
        .put("margenPorcentaje", material.margenPorcentaje)
        .put("factorLocal", material.factorLocal)

    private fun desdeJson(json: JSONObject): Material = Material(
        id = json.getString("id"),
        nombre = json.getString("nombre"),
        precioPisoNacional = json.getDouble("precioPisoNacional"),
        margenPorcentaje = json.getDouble("margenPorcentaje"),
        factorLocal = json.optDouble("factorLocal", 1.0)
    )

    companion object {
        const val PRECIOS_URL =
            "https://raw.githubusercontent.com/Mourikan/AppFV/claude/inspiring-goodall-nq0hl9/data/precios.json"

        private const val PREFS_NOMBRE = "fierroapp_precios"
        private const val CLAVE_MATERIALES = "materiales"
        private const val CLAVE_FECHA_TEXTO = "ultimaActualizacionTexto"
        private const val CLAVE_FECHA_EPOCH = "ultimaActualizacionEpochMs"
        private const val FECHA_INICIAL = "21 Dic 2026"
        private const val MARGEN_COBRE = 17.0
        private const val MARGEN_GENERAL = 25.0
        private const val LIMITE_DESACTUALIZADO_MS = 259200000L
    }
}
