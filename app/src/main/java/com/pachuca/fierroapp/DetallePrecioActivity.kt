package com.pachuca.fierroapp

import android.app.Activity
import android.os.Bundle
import android.text.TextPaint
import android.util.TypedValue
import android.widget.Button
import android.widget.TextView
import java.util.Locale

class DetallePrecioActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalle_precio)

        val material = intent.getStringExtra(EXTRA_MATERIAL_ID)
            ?.let { MaterialRepository(this).obtenerMaterial(it) }
        if (material == null) {
            finish()
            return
        }

        findViewById<TextView>(R.id.txtNombreMaterial).text = material.nombre
        mostrarPrecio(material.calcularPrecioCompra())
        findViewById<Button>(R.id.btnRegresar).setOnClickListener { finish() }
    }

    private fun mostrarPrecio(precio: Double) {
        val texto = String.format(Locale.US, "$%.2f", precio)
        val vista = findViewById<TextView>(R.id.txtPrecio)
        val ancho = resources.configuration.screenWidthDp * resources.displayMetrics.density -
            2 * resources.getDimensionPixelSize(R.dimen.margen_detalle) -
            2 * resources.getDimensionPixelSize(R.dimen.relleno_tarjeta_precio) - 2
        val pincel = TextPaint(vista.paint)
        while (pincel.textSize > 12f && pincel.measureText(texto) > ancho) {
            pincel.textSize -= 1f
        }
        vista.setTextSize(TypedValue.COMPLEX_UNIT_PX, pincel.textSize)
        vista.text = texto
    }

    companion object {
        const val EXTRA_MATERIAL_ID = "materialId"
    }
}
