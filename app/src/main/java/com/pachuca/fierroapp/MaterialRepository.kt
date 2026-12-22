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

    private fun guardarDatosIniciales() {
        val json = JSONArray()
        materialesIniciales().forEach { json.put(aJson(it)) }
        prefs.edit()
            .putString(CLAVE_MATERIALES, json.toString())
            .putString(CLAVE_FECHA_TEXTO, FECHA_INICIAL)
            .putLong(CLAVE_FECHA_EPOCH, System.currentTimeMillis())
            .apply()
    }

    private fun materialesIniciales(): List<Material> = listOf(
        Material("cobre_1ra", "Cobre 1ra", 144.00, MARGEN_INICIAL),
        Material("cobre_quemado", "Cobre Quemado", 120.00, MARGEN_INICIAL),
        Material("bronce", "Bronce", 82.00, MARGEN_INICIAL),
        Material("aluminio_perfil", "Aluminio Perfil", 23.00, MARGEN_INICIAL),
        Material("latas_aluminio", "Latas Aluminio", 17.50, MARGEN_INICIAL),
        Material("fierro_pesado", "Fierro Pesado", 3.00, MARGEN_INICIAL),
        Material("fierro_mixto", "Fierro Mixto", 2.50, MARGEN_INICIAL),
        Material("lamina", "Lámina", 2.00, MARGEN_INICIAL),
        Material("pet", "PET", 4.00, MARGEN_INICIAL),
        Material("carton", "Cartón", 1.50, MARGEN_INICIAL)
    )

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

    private companion object {
        const val PREFS_NOMBRE = "fierroapp_precios"
        const val CLAVE_MATERIALES = "materiales"
        const val CLAVE_FECHA_TEXTO = "ultimaActualizacionTexto"
        const val CLAVE_FECHA_EPOCH = "ultimaActualizacionEpochMs"
        const val FECHA_INICIAL = "21 Dic 2026"
        const val MARGEN_INICIAL = 25.0
        const val LIMITE_DESACTUALIZADO_MS = 259200000L
    }
}
