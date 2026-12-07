package com.example.domain

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthGateResult
import com.example.auth.StaffCredentialStore
import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.GoodsReceipt
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.PurchaseOrder
import com.example.data.model.Supplier
import com.example.data.model.WorkerPermissions
import com.example.util.ExcelCatalogImporter
import com.example.util.ExportAndTicketUtils
import com.example.util.SupplierImportStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UnlimitedCatalogAndSuppliersTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("mj_staff_credentials_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun supplierValidation_detectsDuplicateRucAndRazonSocialRespectingExcludeId() {
        val existing = listOf(
            Supplier(
                id = "sup-1",
                codigoProveedor = "PROV-0001",
                ruc = "20100047218",
                razonSocial = "Tai Loy S.A.",
                nombreComercial = "Tai Loy",
                estado = "Activo",
            )
        )

        assertEquals("PROV-0001", BusinessLogic.formatProveedorCode(1))
        assertEquals("PROV-0042", BusinessLogic.formatProveedorCode(42))

        val dupRuc = BusinessLogic.findDuplicateSupplier("20100047218", "Otra Razón", existing)
        assertNotNull(dupRuc)
        assertTrue(dupRuc!!.reason.contains("20100047218"))

        val dupRazon = BusinessLogic.findDuplicateSupplier("20512345679", "  tai loy sa ", existing)
        assertNotNull(dupRazon)

        val selfEdit = BusinessLogic.findDuplicateSupplier("20100047218", "Tai Loy S.A.", existing, excludeSupplierId = "sup-1")
        assertNull(selfEdit)
    }

    @Test
    fun productVariants_supportPriceOverrideInactiveFilteringAndQrBarcodeLookup() {
        val product = Product(
            id = "p-1",
            codigoProducto = "CUAD-0010",
            codigoBarras = "7750009990001",
            codigoQr = "QR-CUAD-0010",
            nombreProducto = "Cuaderno Universitario Pasta Dura",
            categoria = "Cuadernos",
            marca = "Standford",
            precioVenta = 12.50,
            stockActual = 18,
            estado = "Activo",
            variantes = listOf(
                ProductVariant(
                    nombre = "Morado",
                    stockActual = 10,
                    skuVariante = "CUAD-0010-MOR",
                    codigoBarras = "7750009990011",
                    precioVenta = 0.0,
                    estado = "Activo",
                ),
                ProductVariant(
                    nombre = "Edición Especial Dorada",
                    stockActual = 8,
                    skuVariante = "CUAD-0010-DOR",
                    codigoBarras = "7750009990022",
                    precioVenta = 16.90,
                    estado = "Activo",
                ),
                ProductVariant(
                    nombre = "Descontinuado Gris",
                    stockActual = 5,
                    skuVariante = "CUAD-0010-GRI",
                    codigoBarras = "7750009990033",
                    precioVenta = 11.00,
                    estado = "Inactivo",
                ),
            ),
        )

        // Inactive variant excluded from effectiveColors and returns 0 stock
        assertEquals(listOf("Morado", "Edición Especial Dorada"), product.effectiveColors)
        assertEquals(0, product.variantStockForColor("Descontinuado Gris"))
        assertFalse(BusinessLogic.isSellableInPos(product, "Descontinuado Gris"))

        // Variant price fallback vs override
        assertEquals(12.50, product.variantPriceForColor("Morado"), 0.001)
        assertEquals(16.90, product.variantPriceForColor("Edición Especial Dorada"), 0.001)
        assertTrue(BusinessLogic.isSellableInPos(product, "Edición Especial Dorada"))

        // Lookup by QR and variant barcode
        val byQr = BusinessLogic.findProductAndVariantByCode("QR-CUAD-0010", listOf(product))
        assertNotNull(byQr)
        assertEquals("p-1", byQr!!.product.id)
        assertNull(byQr.matchedVariant)

        val byVariantBarcode = BusinessLogic.findProductAndVariantByCode("7750009990022", listOf(product))
        assertNotNull(byVariantBarcode)
        assertEquals("Edición Especial Dorada", byVariantBarcode!!.matchedVariant?.nombre)
    }

    @Test
    fun partialSaveAndInactiveProducts_areBlockedFromPosAndPublicCatalog() {
        val pendingPriceProduct = Product(
            id = "p-draft",
            codigoProducto = "UTIL-0099",
            nombreProducto = "Borrador sin precio",
            categoria = "Útiles",
            precioVenta = 0.0,
            stockActual = 10,
            requiereCompletarPrecio = true,
            estado = "Activo",
        )
        assertFalse(BusinessLogic.isSellableInPos(pendingPriceProduct))
        assertFalse(BusinessLogic.isPublicCatalogVisible(pendingPriceProduct, setOf("Útiles"), emptySet()))

        val inactiveProduct = pendingPriceProduct.copy(precioVenta = 5.0, requiereCompletarPrecio = false, estado = "Inactivo")
        assertFalse(BusinessLogic.isSellableInPos(inactiveProduct))
        assertFalse(BusinessLogic.isPublicCatalogVisible(inactiveProduct, setOf("Útiles"), emptySet()))

        val readyProduct = inactiveProduct.copy(estado = "Activo")
        assertTrue(BusinessLogic.isSellableInPos(readyProduct))
        assertTrue(BusinessLogic.isPublicCatalogVisible(readyProduct, setOf("Útiles"), emptySet()))
    }

    @Test
    fun excelImportersAndTemplates_validateSuppliersAndProductsCorrectly() {
        // 1. Templates include expanded fields
        val prodTpl = ExportAndTicketUtils.buildProductsTemplateCsv()
        assertTrue(prodTpl.contains("CODIGO_QR"))
        assertTrue(prodTpl.contains("UNIDAD_MEDIDA"))
        assertTrue(prodTpl.contains("PROVEEDOR"))

        val supTpl = ExportAndTicketUtils.buildSuppliersTemplateCsv()
        assertTrue(supTpl.contains("RAZON_SOCIAL"))
        assertTrue(supTpl.contains("WHATSAPP"))
        assertTrue(supTpl.contains("CONDICIONES_PAGO"))

        // 2. Supplier CSV import: 1 existing merge, 1 invalid RUC error, 1 intra-file duplicate
        val existing = listOf(
            Supplier(
                id = "sup-tailoy",
                codigoProveedor = "PROV-0001",
                ruc = "20100047218",
                razonSocial = "TAI LOY S.A.",
                telefono = "016193000",
                estado = "Activo",
            )
        )
        val csvSuppliers = """
            RUC,RAZON_SOCIAL,NOMBRE_COMERCIAL,TELEFONO,WHATSAPP,CONDICIONES_PAGO,ESTADO
            20100047218,TAI LOY S.A.,Tai Loy Mayorista,,999111222,Crédito 30 días,Activo
            20100047219,PROVEEDOR RUC MALO S.A.,Malo,944000111,,Contado,Activo
            10456789012,LIBRERIA NORTE E.I.R.L.,Norte,,,Contado,Activo
        """.trimIndent()
        val parsedSup = ExcelCatalogImporter.parseSuppliersDelimitedText("proveedores.csv", csvSuppliers, existing)
        assertEquals(1, parsedSup.existingUpdates.size)
        assertEquals("Tai Loy Mayorista", parsedSup.existingUpdates.first().nombreComercial)
        assertTrue(parsedSup.errorCount >= 1)
        assertTrue(parsedSup.rows.any { it.status == SupplierImportStatus.ERROR })

        // 3. Supplier spreadsheet XML export
        val xml = ExportAndTicketUtils.buildSuppliersSpreadsheetXml(
            suppliers = existing,
            receipts = listOf(GoodsReceipt(id = "r1", proveedorId = "sup-tailoy", totalIngreso = 450.0)),
            purchaseOrders = listOf(PurchaseOrder(id = "oc1", proveedorId = "sup-tailoy", estado = "Pendiente")),
        )
        assertTrue(xml.contains("TAI LOY S.A."))
        assertTrue(xml.contains("450.00"))

        // 4. Product CSV import validates negative values & new fields
        val csvProducts = """
            CODIGO_PRODUCTO,NOMBRE_PRODUCTO,CATEGORIA,PROVEEDOR,UNIDAD_MEDIDA,CODIGO_QR,PRECIO_VENTA,STOCK,ESTADO
            UTIL-0500,Regla Metálica 30cm,Útiles,Tai Loy,Unidad,QR-REG-30,-4.50,10,Activo
            LAPI-0501,Plumón Pizarra Azul,Lapiceros,Tai Loy,Unidad,QR-PLU-AZ,4.50,15,Activo
        """.trimIndent()
        val parsedProd = ExcelCatalogImporter.parseDelimitedText("productos.csv", csvProducts, emptyList())
        assertEquals(2, parsedProd.rows.size)
        assertEquals(1, parsedProd.errorMessages.size)
        val validProd = parsedProd.rows.last().product
        assertEquals("QR-PLU-AZ", validProd.codigoQr)
        assertEquals("Tai Loy", validProd.proveedorNombre)
        assertEquals("Unidad", validProd.unidadMedida)
    }

    @Test
    fun rbacAndStore_persistCanManageSuppliersPermissionForWorker() {
        assertFalse(
            BusinessLogic.canAccessAdminModule(
                AppRole.TRABAJADOR,
                WorkerPermissions.defaultWorker(),
                AdminModule.PROVEEDORES,
            )
        )
        assertTrue(
            BusinessLogic.canAccessAdminModule(
                AppRole.TRABAJADOR,
                WorkerPermissions.defaultWorker().copy(canManageSuppliers = true),
                AdminModule.PROVEEDORES,
            )
        )
        assertFalse(
            BusinessLogic.canAccessAdminModule(
                AppRole.CLIENTE,
                WorkerPermissions.none(),
                AdminModule.PROVEEDORES,
            )
        )

        val store = StaffCredentialStore(app)
        store.setupFirstAdmin("admin_mj", "AdminPass2026")
        val created = store.authorizeAndCreateWorker(
            adminUsername = "admin_mj",
            adminPassword = "AdminPass2026",
            workerUsername = "almacen1",
            workerDisplayName = "Ana Almacén",
            workerPassword = "Almacen2026",
            permissions = WorkerPermissions.defaultWorker().copy(
                canManageSuppliers = true,
                canRegisterGoodsReceipt = true,
                canCreateProducts = true,
            ),
        )
        assertTrue(created is AuthGateResult.Success)
        val verified = store.verifyWorker("almacen1", "Almacen2026") as AuthGateResult.Success
        assertTrue(verified.permissions.canManageSuppliers)
        assertTrue(verified.permissions.canRegisterGoodsReceipt)
        assertTrue(verified.permissions.canCreateProducts)
    }
}
