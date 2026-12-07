package com.example.ui.components

import com.example.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductImageResolverTest {

    @Test
    fun `seeded products and categories resolve to exact matching referential product images`() {
        assertEquals(
            R.drawable.img_prod_lapicero,
            resolveReferentialProductDrawable("Lapicero Pilot Frixion Borrable 0.7", "Lapiceros"),
        )
        assertEquals(
            R.drawable.img_prod_cuaderno,
            resolveReferentialProductDrawable("Cuaderno A4 Standford Cuadriculado 100h", "Cuadernos"),
        )
        assertEquals(
            R.drawable.img_prod_colores,
            resolveReferentialProductDrawable("Colores Faber-Castell Eco x12 Largos", "Colores"),
        )
        assertEquals(
            R.drawable.img_prod_plumones,
            resolveReferentialProductDrawable("Plumones Dual Brush Artesco x12", "Arte"),
        )
        assertEquals(
            R.drawable.img_prod_resaltadores,
            resolveReferentialProductDrawable("Resaltadores Pastel x4 Faber-Castell", "Útiles"),
        )
        assertEquals(
            R.drawable.img_prod_tempera,
            resolveReferentialProductDrawable("Témpera Artesco Rosado Pastel 250ml", "Arte"),
        )
        assertEquals(
            R.drawable.img_prod_oficina,
            resolveReferentialProductDrawable("Tinta Pizarra Pilot WBS V-Board Negro", "Oficina"),
        )
        assertEquals(
            R.drawable.img_prod_cartuchera,
            resolveReferentialProductDrawable("Cartuchera Escolar Doble Cierre Pastel", "Bazar"),
        )
        assertEquals(
            R.drawable.img_prod_mochila,
            resolveReferentialProductDrawable("Mochila Escolar Ergonómica", "Mochilas"),
        )
        assertEquals(
            R.drawable.img_prod_computo,
            resolveReferentialProductDrawable("Mouse Inalámbrico + USB", "Cómputo"),
        )
        assertEquals(
            R.drawable.img_prod_utiles,
            resolveReferentialProductDrawable("Tijera Escolar Punta Roma", "Útiles"),
        )
    }
}
