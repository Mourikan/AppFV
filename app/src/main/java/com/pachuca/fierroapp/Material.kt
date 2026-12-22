package com.pachuca.fierroapp

data class Material(
    val id: String,
    val nombre: String,
    val precioPisoNacional: Double,
    val margenPorcentaje: Double,
    val factorLocal: Double = 1.0
) {
    /** Precio a pagar por kilo, siempre redondeado hacia abajo a múltiplos de $0.50 MXN. */
    fun calcularPrecioCompra(): Double {
        val base = precioPisoNacional * factorLocal * (1.0 - margenPorcentaje / 100.0)
        val precioCompra = Math.floor(base * 2.0) / 2.0
        return precioCompra
    }
}
