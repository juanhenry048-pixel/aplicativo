package com.example.util

import com.example.data.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExcelCatalogImporterTest {

    @Test
    fun parseDelimitedText_classifiesNewExistingAndPendingFields() {
        val existing = listOf(
            Product(
                id = "p1",
                codigoProducto = "LAPI-0001",
                codigoBarras = "7750001",
                nombreProducto = "Lapicero Pilot Negro",
                stockActual = 5,
                precioVenta = 6.5,
            )
        )
        val cleanCsv = """
            CODIGO,NOMBRE,CATEGORIA,STOCK,COSTO,PRECIO_VENTA,COLORES
            LAPI-0001,Lapicero Pilot Negro,Lapiceros,4,3.00,6.50,Negro;Azul
            CUAD-9001,Cuaderno Standford A4 Rayado,Cuadernos,10,8.50,0.00,Morado;Rosa
            BAD-01,,Útiles,1,2.00,5.00,
        """.trimIndent()

        val preview = ExcelCatalogImporter.parseDelimitedText("tai_loy.csv", cleanCsv, existing)
        assertEquals(1, preview.newProducts.size)
        assertEquals(1, preview.matchedExistingProducts.size)
        assertEquals(1, preview.incompleteCount)
        assertEquals(1, preview.pendingPriceCount)
        assertEquals(2, preview.pendingImageCount)
        assertEquals(9, preview.matchedExistingProducts.first().stockActual)
        assertEquals(listOf("Morado", "Rosa"), preview.newProducts.first().coloresDisponibles)
        assertTrue(preview.newProducts.first().requiereCompletarPrecio)
    }

    @Test
    fun parseXlsxBytes_readsMultiSheetWorkbookAndSharedStrings() {
        val xlsxBytes = buildMinimalXlsx(
            sheets = listOf(
                "Productos" to listOf(
                    listOf("CODIGO", "DESCRIPCION", "CATEGORIA", "MARCA", "STOCK", "COSTO", "PRECIO_VENTA", "COLORES"),
                    listOf("TL-101", "Témpera Artesco x6 Colores", "Arte", "Artesco", "15", "7.50", "12.00", "Surtido"),
                    listOf("TL-102", "Cartuchera Escolar Lila", "Mochilas", "Alpha", "6", "14.00", "", "Lila;Rosa"),
                ),
                "Resumen_Marcas" to listOf(
                    listOf("MARCA", "CANTIDAD"),
                    listOf("Artesco", "1"),
                    listOf("Alpha", "1"),
                ),
            )
        )

        val preview = ExcelCatalogImporter.parseXlsxBytes("TaiLoyCatalogo.xlsx", xlsxBytes, emptyList())
        assertEquals(listOf("Productos", "Resumen_Marcas"), preview.detectedSheets)
        assertEquals(2, preview.newProducts.size)
        assertEquals(1, preview.pendingPriceCount)
        assertEquals(1, preview.sheetNotes.size)
        assertTrue(preview.sheetNotes.first().contains("Resumen_Marcas"))
        assertEquals("Arte", preview.newProducts[0].categoria)
        assertEquals(12.0, preview.newProducts[0].precioVenta, 0.01)
        assertEquals(listOf("Lila", "Rosa"), preview.newProducts[1].coloresDisponibles)
    }

    private fun buildMinimalXlsx(sheets: List<Pair<String, List<List<String>>>>): ByteArray {
        val sharedStrings = mutableListOf<String>()
        val sharedIndex = mutableMapOf<String, Int>()
        fun intern(s: String): Int = sharedIndex.getOrPut(s) {
            sharedStrings.add(s)
            sharedStrings.lastIndex
        }

        val sheetXmls = sheets.mapIndexed { idx, (_, rows) ->
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                sb.append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val colLetter = ('A' + cIdx).toString()
                    val sIdx = intern(cellVal)
                    sb.append("""<c r="$colLetter$rNum" t="s"><v>$sIdx</v></c>""")
                }
                sb.append("</row>")
            }
            sb.append("</sheetData></worksheet>")
            "xl/worksheets/sheet${idx + 1}.xml" to sb.toString()
        }

        val sharedStringsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            sharedStrings.forEach { text ->
                append("<si><t>${escapeXml(text)}</t></si>")
            }
            append("</sst>")
        }

        val workbookXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
            sheets.forEachIndexed { idx, (name, _) ->
                append("""<sheet name="${escapeXml(name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
            }
            append("</sheets></workbook>")
        }

        val relsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            sheets.forEachIndexed { idx, _ ->
                append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
            }
            append("</Relationships>")
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("xl/workbook.xml", workbookXml)
            put("xl/_rels/workbook.xml.rels", relsXml)
            put("xl/sharedStrings.xml", sharedStringsXml)
            sheetXmls.forEach { (path, xml) -> put(path, xml) }
        }
        return baos.toByteArray()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
