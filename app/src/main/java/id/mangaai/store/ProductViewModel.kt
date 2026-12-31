package id.mangaai.store

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.mangaai.store.data.ProductEntity
import id.mangaai.store.data.ProductRepository
import id.mangaai.store.data.StoreDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProductViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ProductRepository(
        StoreDatabase.getInstance(application).productDao()
    )

    val products = repository.products.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val productCount = repository.productCount.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), 0
    )

    fun addProduct(
        sku: String,
        name: String,
        category: String,
        costPrice: Long,
        sellingPrice: Long,
        stock: Int,
        onResult: (String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.addProduct(
                    ProductEntity(
                        sku = sku,
                        name = name,
                        category = category,
                        costPrice = costPrice,
                        sellingPrice = sellingPrice,
                        stock = stock
                    )
                )
                AuditLogger.record(getApplication(), "Produk", sku, "CREATE", "Menambahkan produk $name (SKU $sku).")
                onResult(null)
            } catch (error: Exception) {
                onResult(error.message ?: "Produk gagal disimpan.")
            }
        }
    }
}
