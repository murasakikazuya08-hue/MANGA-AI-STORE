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
        photoUri: String,
        barcode: String,
        onResult: (String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (photoUri.isBlank()) {
                    onResult("Foto produk wajib dipilih sebelum menyimpan.")
                    return@launch
                }
                if (name.isBlank() || sku.isBlank()) {
                    onResult("SKU dan nama produk wajib diisi.")
                    return@launch
                }
                if (costPrice < 0 || sellingPrice < 0 || stock < 0) {
                    onResult("Harga dan stok tidak boleh bernilai negatif.")
                    return@launch
                }
                repository.addProduct(
                    ProductEntity(
                        sku = sku.trim(),
                        name = name.trim(),
                        category = category.trim(),
                        costPrice = costPrice,
                        sellingPrice = sellingPrice,
                        stock = stock,
                        photoUri = photoUri,
                        barcode = barcode.trim().ifBlank { null }
                    )
                )
                AuditLogger.record(getApplication(), "Produk", sku, "CREATE", "Menambahkan produk $name (SKU $sku) dengan foto.")
                onResult(null)
            } catch (error: Exception) {
                onResult(error.message ?: "Produk gagal disimpan.")
            }
        }
    }
}
