package com.pachuca.fierroapp

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.HapticFeedbackConstants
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
        findViewById<TextView>(R.id.txtTitulo).setOnLongClickListener {
            startActivity(Intent(this, ConfiguracionActivity::class.java))
            true
        }
        PriceSyncManager(this).sincronizar { exito ->
            if (exito && !isDestroyed) mostrarEstadoFecha()
        }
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
            franja.setTextColor(getColor(R.color.franja_alerta_texto))
            franja.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            franja.text = getString(R.string.precios_antiguos, fecha)
        } else {
            franja.setBackgroundColor(getColor(R.color.franja_normal))
            franja.setTextColor(getColor(R.color.franja_normal_texto))
            franja.setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
            franja.text = getString(R.string.actualizado, fecha)
        }
    }

    private fun mostrarMateriales() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorMateriales)
        contenedor.removeAllViews()
        repositorio.obtenerMateriales().groupBy { it.categoria }.forEach { (categoria, grupo) ->
            val subtitulo =
                layoutInflater.inflate(R.layout.subtitulo_categoria, contenedor, false) as TextView
            subtitulo.text = categoria
            contenedor.addView(subtitulo)
            grupo.chunked(2).forEach { par ->
                val fila = layoutInflater.inflate(R.layout.fila_materiales, contenedor, false)
                configurarBoton(fila.findViewById(R.id.btnIzquierdo), par[0])
                configurarBoton(fila.findViewById(R.id.btnDerecho), par.getOrNull(1))
                contenedor.addView(fila)
            }
        }
    }

    private fun configurarBoton(boton: Button, material: Material?) {
        if (material == null) {
            boton.visibility = View.INVISIBLE
            return
        }
        boton.text = material.nombre
        ajustarTexto(boton)
        boton.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            startActivity(
                Intent(this, DetallePrecioActivity::class.java)
                    .putExtra(DetallePrecioActivity.EXTRA_MATERIAL_ID, material.id)
            )
        }
    }

    /** Reduce la letra solo lo necesario para que el nombre quepa en 2 líneas sin partir palabras. */
    private fun ajustarTexto(boton: Button) {
        val anchoPantalla = resources.configuration.screenWidthDp * resources.displayMetrics.density
        val margenBoton = resources.getDimensionPixelSize(R.dimen.margen_boton)
        val margenCuadricula = resources.getDimensionPixelSize(R.dimen.margen_cuadricula)
        val ancho = (anchoPantalla.toInt() - 2 * margenCuadricula) / 2 -
            2 * margenBoton - boton.paddingLeft - boton.paddingRight - 2
        if (ancho <= 0) return

        val pincel = TextPaint(boton.paint)
        val palabras = boton.text.split(' ')
        while (pincel.textSize > TEXTO_MINIMO_PX && !cabe(boton.text, palabras, pincel, ancho)) {
            pincel.textSize -= 1f
        }
        boton.setTextSize(TypedValue.COMPLEX_UNIT_PX, pincel.textSize)
    }

    private fun cabe(
        texto: CharSequence,
        palabras: List<String>,
        pincel: TextPaint,
        ancho: Int
    ): Boolean = palabras.all { pincel.measureText(it) <= ancho } &&
        StaticLayout.Builder.obtain(texto, 0, texto.length, pincel, ancho)
            .build().lineCount <= 2

    private companion object {
        const val TEXTO_MINIMO_PX = 12f
    }
}
