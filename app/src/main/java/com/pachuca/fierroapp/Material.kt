package com.pachuca.fierroapp

data class Material(
    val id: String,
    val nombre: String,
    val precioPisoNacional: Double,
    val margenPorcentaje: Double,
    val factorLocal: Double = 1.0,
    val categoria: String = ""
) {
    /** Precio a pagar por kilo, redondeado al múltiplo más cercano de $0.10 MXN. */
    fun calcularPrecioCompra(): Double {
        val base = precioPisoNacional * factorLocal * (1.0 - margenPorcentaje / 100.0)
        val precioCompra = Math.round(base * 10.0) / 10.0
        return precioCompra
    }
}
