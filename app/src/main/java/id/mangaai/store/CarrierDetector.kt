package id.mangaai.store

/**
 * Conservative carrier recognition from barcode/QR payload text.
 * Unknown formats are intentionally left for manual confirmation.
 */
fun detectCarrier(rawValue: String): String? {
    val value = rawValue.uppercase().replace(" ", "").replace("-", "")
    return when {
        value.contains("SPX") || value.contains("SHOPEEXPRESS") -> "SPX Express"
        value.contains("J&T") || value.contains("JNT") || value.startsWith("JD") -> "J&T Express"
        value.contains("SICEPAT") || value.startsWith("SCP") -> "SiCepat"
        value.contains("ANTERAJA") || value.startsWith("TKP") -> "AnterAja"
        value.contains("NINJA") || value.startsWith("NJV") -> "Ninja Xpress"
        value.contains("JNE") || value.startsWith("JNE") -> "JNE"
        else -> null
    }
}
