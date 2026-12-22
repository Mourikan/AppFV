package com.pachuca.fierroapp

import android.app.Activity
import android.os.Bundle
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
        findViewById<TextView>(R.id.txtPrecio).text =
            String.format(Locale.US, "$%.2f", material.calcularPrecioCompra())
        findViewById<Button>(R.id.btnRegresar).setOnClickListener { finish() }
    }

    companion object {
        const val EXTRA_MATERIAL_ID = "materialId"
    }
}
