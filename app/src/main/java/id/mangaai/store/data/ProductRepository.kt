package id.mangaai.store.data

import kotlinx.coroutines.flow.Flow

class ProductRepository(private val dao: ProductDao) {
    val products: Flow<List<ProductEntity>> = dao.observeAll()
    val productCount: Flow<Int> = dao.observeCount()

    suspend fun addProduct(product: ProductEntity) {
        require(product.sku.isNotBlank()) { "SKU wajib diisi." }
        require(product.name.isNotBlank()) { "Nama produk wajib diisi." }
        require(product.costPrice >= 0 && product.sellingPrice >= 0) {
            "Harga tidak boleh negatif."
        }
        require(product.stock >= 0) { "Stok tidak boleh negatif." }
        check(dao.findBySku(product.sku.trim()) == null) { "SKU sudah digunakan." }
        dao.insert(product.copy(sku = product.sku.trim(), name = product.name.trim()))
    }
}
