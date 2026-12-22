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
        } else {
            migrarCatalogo()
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

    /** Agrega los materiales que falten y respeta precio, margen y factor de los ya guardados. */
    private fun migrarCatalogo() {
        val guardados = obtenerMateriales()
        val porId = guardados.associateBy { it.id }
        val completos = materialesIniciales().map { inicial ->
            porId[inicial.id]?.copy(nombre = inicial.nombre, categoria = inicial.categoria)
                ?: inicial
        }
        if (completos != guardados) guardarMateriales(completos)
    }

    private fun guardarDatosIniciales() {
        prefs.edit()
            .putString(CLAVE_MATERIALES, aJson(materialesIniciales()))
            .putString(CLAVE_FECHA_TEXTO, FECHA_INICIAL)
            .putLong(CLAVE_FECHA_EPOCH, System.currentTimeMillis())
            .apply()
    }

    private fun materialesIniciales(): List<Material> = listOf(
        Material("cobre_1ra", "Cobre 1ra", 207.20, 17.0, categoria = METALES_CAROS),
        Material("cobre_quemado", "Cobre Quemado", 179.00, 17.0, categoria = METALES_CAROS),
        Material("bronce", "Bronce", 122.50, 17.0, categoria = METALES_CAROS),
        Material("cable_cobre", "Cable Cobre", 87.00, 20.0, categoria = METALES_CAROS),
        Material("acero_inoxidable", "Acero Inox", 14.00, 25.0, categoria = METALES_CAROS),
        Material("aluminio_perfil", "Aluminio Perfil", 32.20, 25.0, categoria = ALUMINIO_BATERIAS),
        Material("aluminio_grueso", "Aluminio Grueso", 36.30, 25.0, categoria = ALUMINIO_BATERIAS),
        Material("latas_aluminio", "Latas Aluminio", 24.60, 25.0, categoria = ALUMINIO_BATERIAS),
        Material("bateria_carro", "Batería Carro", 11.00, 25.0, categoria = ALUMINIO_BATERIAS),
        Material("fierro_pesado", "Fierro Pesado", 3.00, 25.0, categoria = FIERRO),
        Material("fierro_mixto", "Fierro Mixto", 2.50, 25.0, categoria = FIERRO),
        Material("lamina", "Lámina", 2.00, 25.0, categoria = FIERRO),
        Material("pet", "PET", 4.00, 25.0, categoria = PLASTICOS_PAPEL),
        Material("plastico_duro", "Plástico Duro", 4.50, 25.0, categoria = PLASTICOS_PAPEL),
        Material("carton", "Cartón", 1.50, 25.0, categoria = PLASTICOS_PAPEL),
        Material("papel_archivo", "Papel Archivo", 2.00, 25.0, categoria = PLASTICOS_PAPEL)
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
        .put("categoria", material.categoria)

    private fun desdeJson(json: JSONObject): Material = Material(
        id = json.getString("id"),
        nombre = json.getString("nombre"),
        precioPisoNacional = json.getDouble("precioPisoNacional"),
        margenPorcentaje = json.getDouble("margenPorcentaje"),
        factorLocal = json.optDouble("factorLocal", 1.0),
        categoria = json.optString("categoria")
    )

    companion object {
        const val PRECIOS_URL =
            "https://raw.githubusercontent.com/Mourikan/AppFV/claude/inspiring-goodall-nq0hl9/data/precios.json"

        private const val PREFS_NOMBRE = "fierroapp_precios"
        private const val CLAVE_MATERIALES = "materiales"
        private const val CLAVE_FECHA_TEXTO = "ultimaActualizacionTexto"
        private const val CLAVE_FECHA_EPOCH = "ultimaActualizacionEpochMs"
        private const val FECHA_INICIAL = "21 Dic 2026"
        private const val METALES_CAROS = "METALES CAROS"
        private const val ALUMINIO_BATERIAS = "ALUMINIO Y BATERÍAS"
        private const val FIERRO = "FIERRO"
        private const val PLASTICOS_PAPEL = "PLÁSTICOS Y PAPEL"
        private const val LIMITE_DESACTUALIZADO_MS = 259200000L
    }
}
