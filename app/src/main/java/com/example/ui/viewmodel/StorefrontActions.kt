package com.example.ui.viewmodel

import com.example.data.model.AppShellMode
import com.example.data.model.CartItem
import com.example.data.model.ClientAddress
import com.example.data.model.ClientPreferences
import com.example.data.model.ClientProfile
import com.example.data.model.ClientTab
import com.example.data.model.OrderRecord
import com.example.data.model.Product

interface StorefrontActions {
    fun openClientTab(tab: ClientTab, categoryFilter: String? = null)
    fun openProductDetail(productId: String)
    fun setCategoryFilter(cat: String)
    fun switchShell(mode: AppShellMode)
    fun addToCart(product: Product, qty: Int = 1, color: String = "")
    fun updateCartQty(item: CartItem, delta: Int)
    fun clearCart()
    fun toggleFavorite(productId: String)
    fun submitClientOrder(order: OrderRecord, clearCartAfter: Boolean)
    fun saveAddress(address: ClientAddress)
    fun deleteAddress(id: String)
    fun saveProfile(profile: ClientProfile)
    fun savePreferences(prefs: ClientPreferences)
    fun createSupportTicket(motivo: String, detalle: String, telefono: String, correo: String)
    fun markNotificationRead(id: String)
    fun requestSignIn()
}
