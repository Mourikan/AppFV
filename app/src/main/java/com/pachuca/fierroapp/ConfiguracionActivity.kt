package com.pachuca.fierroapp

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class ConfiguracionActivity : Activity() {

    /** Fila editable; recuerda lo último cargado para distinguir lo que el dueño modificó. */
    private class Fila(val id: String, val campoPiso: EditText, val campoMargen: EditText) {
        var pisoCargado = ""
        var margenCargado = ""

        val pisoModificado get() = campoPiso.text.toString() != pisoCargado
        val margenModificado get() = campoMargen.text.toString() != margenCargado

        fun cargarPiso(valor: Double) {
            pisoCargado = aTexto(valor)
            campoPiso.setText(pisoCargado)
        }

        fun cargarMargen(valor: Double) {
            margenCargado = aTexto(valor)
            campoMargen.setText(margenCargado)
        }
    }

    private lateinit var repositorio: MaterialRepository
    private lateinit var campoMargenGlobal: EditText
    private val filas = ArrayList<Fila>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracion)
        repositorio = MaterialRepository(this)
        campoMargenGlobal = findViewById(R.id.campoMargenGlobal)
        crearFilas()

        findViewById<Button>(R.id.btnAplicarMargen).setOnClickListener { aplicarMargenGlobal() }
        findViewById<Button>(R.id.btnGuardar).setOnClickListener { guardarCambios() }
        findViewById<Button>(R.id.btnSincronizar).setOnClickListener { sincronizar(it as Button) }
        findViewById<Button>(R.id.btnCerrar).setOnClickListener { finish() }
    }

    private fun crearFilas() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorFilas)
        repositorio.obtenerMateriales().forEach { material ->
            val vista = layoutInflater.inflate(R.layout.fila_configuracion, contenedor, false)
            vista.findViewById<TextView>(R.id.txtNombreFila).text = material.nombre
            val fila = Fila(
                material.id,
                vista.findViewById(R.id.campoPiso),
                vista.findViewById(R.id.campoMargen)
            )
            fila.cargarPiso(material.precioPisoNacional)
            fila.cargarMargen(material.margenPorcentaje)
            filas.add(fila)
            contenedor.addView(vista)
        }
    }

    private fun aplicarMargenGlobal() {
        val margen = leerMargen(campoMargenGlobal) ?: return
        repositorio.guardarMateriales(
            repositorio.obtenerMateriales().map { it.copy(margenPorcentaje = margen) }
        )
        filas.forEach { it.cargarMargen(margen) }
        avisar(R.string.margen_aplicado)
    }

    private fun guardarCambios() {
        val pisos = HashMap<String, Double>()
        val margenes = HashMap<String, Double>()
        for (fila in filas) {
            if (fila.pisoModificado) pisos[fila.id] = leerPiso(fila.campoPiso) ?: return
            if (fila.margenModificado) margenes[fila.id] = leerMargen(fila.campoMargen) ?: return
        }
        repositorio.guardarMateriales(repositorio.obtenerMateriales().map {
            it.copy(
                precioPisoNacional = pisos[it.id] ?: it.precioPisoNacional,
                margenPorcentaje = margenes[it.id] ?: it.margenPorcentaje
            )
        })
        filas.forEach { fila ->
            pisos[fila.id]?.let { fila.cargarPiso(it) }
            margenes[fila.id]?.let { fila.cargarMargen(it) }
        }
        avisar(R.string.cambios_guardados)
    }

    private fun sincronizar(boton: Button) {
        boton.isEnabled = false
        PriceSyncManager(this).sincronizar { exito ->
            if (!isDestroyed) {
                boton.isEnabled = true
                if (exito) recargarPisos()
                avisar(if (exito) R.string.precios_actualizados else R.string.sin_conexion)
            }
        }
    }

    private fun recargarPisos() {
        val materiales = repositorio.obtenerMateriales().associateBy { it.id }
        filas.filterNot { it.pisoModificado }.forEach { fila ->
            materiales[fila.id]?.let { fila.cargarPiso(it.precioPisoNacional) }
        }
    }

    private fun leerPiso(campo: EditText): Double? =
        leerNumero(campo, R.string.error_piso) { it > 0.0 && it < 500.0 }

    private fun leerMargen(campo: EditText): Double? =
        leerNumero(campo, R.string.error_margen) { it >= 0.0 && it < 100.0 }

    private fun leerNumero(campo: EditText, error: Int, esValido: (Double) -> Boolean): Double? {
        val valor = campo.text.toString().toDoubleOrNull()
        if (valor != null && esValido(valor)) {
            campo.error = null
            return valor
        }
        campo.error = getString(error)
        campo.requestFocus()
        return null
    }

    private fun avisar(mensaje: Int) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        fun aTexto(valor: Double): String = valor.toString().removeSuffix(".0")
    }
}
