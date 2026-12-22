package com.pachuca.fierroapp

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var repositorio: MaterialRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        repositorio = MaterialRepository(this)
    }

    override fun onResume() {
        super.onResume()
        mostrarEstadoFecha()
        mostrarMateriales()
    }

    private fun mostrarEstadoFecha() {
        val franja = findViewById<TextView>(R.id.txtEstadoFecha)
        val fecha = repositorio.ultimaActualizacionTexto
        if (repositorio.estaDesactualizado()) {
            franja.setBackgroundColor(getColor(R.color.franja_alerta))
            franja.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            franja.text = getString(R.string.precios_antiguos, fecha)
        } else {
            franja.setBackgroundColor(getColor(R.color.franja_normal))
            franja.setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
            franja.text = getString(R.string.actualizado, fecha)
        }
    }

    private fun mostrarMateriales() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorMateriales)
        contenedor.removeAllViews()
        repositorio.obtenerMateriales().chunked(2).forEach { par ->
            val fila = layoutInflater.inflate(R.layout.fila_materiales, contenedor, false)
            configurarBoton(fila.findViewById(R.id.btnIzquierdo), par[0])
            configurarBoton(fila.findViewById(R.id.btnDerecho), par.getOrNull(1))
            contenedor.addView(fila)
        }
    }

    private fun configurarBoton(boton: Button, material: Material?) {
        if (material == null) {
            boton.visibility = View.INVISIBLE
            return
        }
        boton.text = material.nombre
        boton.setOnClickListener {
            startActivity(
                Intent(this, DetallePrecioActivity::class.java)
                    .putExtra(DetallePrecioActivity.EXTRA_MATERIAL_ID, material.id)
            )
        }
    }
}
