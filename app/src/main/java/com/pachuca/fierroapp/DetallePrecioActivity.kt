package com.pachuca.fierroapp

import android.app.Activity
import android.os.Bundle
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.view.View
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
        findViewById<View>(R.id.franjaCategoria)
            .setBackgroundColor(getColor(Categoria.de(material.id).colorBorde))
        mostrarPrecio(material.calcularPrecioCompra())
        findViewById<Button>(R.id.btnRegresar).setOnClickListener { finish() }
    }

    private fun mostrarPrecio(precio: Double) {
        val numero = String.format(Locale.US, "$%.2f", precio)
        val texto = SpannableString(numero + SUFIJO_KG)
        texto.setSpan(
            RelativeSizeSpan(0.35f), numero.length, texto.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        val vista = findViewById<TextView>(R.id.txtPrecio)
        val ancho = resources.configuration.screenWidthDp * resources.displayMetrics.density -
            vista.paddingLeft - vista.paddingRight - 2
        val pincel = TextPaint(vista.paint)
        while (pincel.textSize > 12f && Layout.getDesiredWidth(texto, pincel) > ancho) {
            pincel.textSize -= 1f
        }
        vista.setTextSize(TypedValue.COMPLEX_UNIT_PX, pincel.textSize)
        vista.text = texto
    }

    companion object {
        const val EXTRA_MATERIAL_ID = "materialId"
        private const val SUFIJO_KG = "\u00A0/\u00A0KG"
    }
}
