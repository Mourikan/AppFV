package com.pachuca.fierroapp

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable

enum class Categoria(val colorFondo: Int, val colorBorde: Int) {
    COBRE(R.color.cobre_fondo, R.color.cobre_borde),
    ALUMINIO(R.color.aluminio_fondo, R.color.aluminio_borde),
    FIERRO(R.color.fierro_fondo, R.color.fierro_borde),
    RECICLABLE(R.color.reciclable_fondo, R.color.reciclable_borde);

    /** Tarjeta con canto inferior; al presionarla se hunde y se oscurece. */
    fun crearTarjeta(context: Context): Drawable {
        val fondo = context.getColor(colorFondo)
        val borde = context.getColor(colorBorde)
        val canto = context.resources.getDimensionPixelSize(R.dimen.tarjeta_canto)

        val normal = LayerDrawable(
            arrayOf(forma(context, borde, borde), forma(context, fondo, borde))
        )
        normal.setLayerInset(0, 0, canto, 0, 0)
        normal.setLayerInset(1, 0, 0, 0, canto)

        val presionada = LayerDrawable(
            arrayOf(forma(context, mezclar(fondo, borde), borde))
        )
        presionada.setLayerInset(0, 0, canto, 0, 0)

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), presionada)
            addState(intArrayOf(android.R.attr.state_focused), presionada)
            addState(intArrayOf(), normal)
        }
    }

    private fun forma(context: Context, relleno: Int, borde: Int) = GradientDrawable().apply {
        setColor(relleno)
        setStroke(context.resources.getDimensionPixelSize(R.dimen.tarjeta_borde), borde)
        cornerRadius = context.resources.getDimension(R.dimen.tarjeta_radio)
    }

    /** Fondo con 35 % del color del borde: se nota el toque y el texto negro sigue legible. */
    private fun mezclar(fondo: Int, borde: Int): Int {
        fun canal(desplazamiento: Int): Int {
            val a = fondo shr desplazamiento and 0xFF
            val b = borde shr desplazamiento and 0xFF
            return (a * 65 + b * 35) / 100 shl desplazamiento
        }
        return (0xFF shl 24) or canal(16) or canal(8) or canal(0)
    }

    companion object {
        fun de(materialId: String): Categoria = when (materialId) {
            "cobre_1ra", "cobre_quemado", "bronce" -> COBRE
            "aluminio_perfil", "latas_aluminio" -> ALUMINIO
            "pet", "carton" -> RECICLABLE
            else -> FIERRO
        }
    }
}
