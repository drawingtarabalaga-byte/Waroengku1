package com.example.data.model

enum class AppLanguage(val code: String, val nativeName: String, val flagLabel: String) {
    ID("id", "Bahasa Indonesia", "ID"),
    EN("en", "English", "EN"),
    JV("jv", "Bahasa Jawa", "JV"),
    SU("su", "Bahasa Sunda", "SU"),
    MS("ms", "Bahasa Melayu", "MS");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ID
    }
}

enum class PriceUnitCategory {
    UNIT,
    LITER,
    KG
}

enum class PriceUnit(
    val code: String,
    val idKey: String,
    val category: PriceUnitCategory
) {
    PCS("pcs", "pcs", PriceUnitCategory.UNIT),
    RENCENG("renceng", "renceng", PriceUnitCategory.UNIT),
    DUS("dus", "dus", PriceUnitCategory.UNIT),
    SLOP("slop", "slop", PriceUnitCategory.UNIT),
    PACK("pack", "pack", PriceUnitCategory.UNIT),
    BKS("bks", "bks", PriceUnitCategory.UNIT),
    HET("het", "het", PriceUnitCategory.UNIT),
    GANTUNG("gantung", "gantung", PriceUnitCategory.UNIT),
    KARUNG("karung", "karung", PriceUnitCategory.UNIT),
    LITER_1_4("1/4 liter", "liter_1_4", PriceUnitCategory.LITER),
    LITER_1_2("1/2 liter", "liter_1_2", PriceUnitCategory.LITER),
    LITER_3_4("3/4 liter", "liter_3_4", PriceUnitCategory.LITER),
    LITER_1("1 liter", "liter_1", PriceUnitCategory.LITER),
    KG_1_4("1/4 kg", "kg_1_4", PriceUnitCategory.KG),
    KG_1_2("1/2 kg", "kg_1_2", PriceUnitCategory.KG),
    KG_3_4("3/4 kg", "kg_3_4", PriceUnitCategory.KG),
    KG_1("1 kg", "kg_1", PriceUnitCategory.KG);

    companion object {
        fun fromCode(code: String?): PriceUnit =
            entries.firstOrNull { it.code == code } ?: PCS
    }
}

data class ProductPrices(
    val pcs: Long? = null,
    val renceng: Long? = null,
    val dus: Long? = null,
    val slop: Long? = null,
    val pack: Long? = null,
    val bks: Long? = null,
    val het: Long? = null,
    val gantung: Long? = null,
    val karung: Long? = null,
    val literQuarter: Long? = null,
    val literHalf: Long? = null,
    val literThreeQuarter: Long? = null,
    val literOne: Long? = null,
    val kgQuarter: Long? = null,
    val kgHalf: Long? = null,
    val kgThreeQuarter: Long? = null,
    val kgOne: Long? = null,
) {
    fun hasAnyPrice(): Boolean = allValues().any { it != null }
    fun areAllValidOrNull(): Boolean = allValues().all { it == null || it in 0L..MAX_PRICE }
    fun primaryOrNull(): Long? = allValues().firstOrNull { it != null }

    fun hasAnyLiter(): Boolean =
        literQuarter != null || literHalf != null || literThreeQuarter != null || literOne != null

    fun hasAnyKg(): Boolean =
        kgQuarter != null || kgHalf != null || kgThreeQuarter != null || kgOne != null

    private fun allValues(): List<Long?> = listOf(
        pcs, renceng, dus, slop, pack, bks, het, gantung, karung,
        literQuarter, literHalf, literThreeQuarter, literOne,
        kgQuarter, kgHalf, kgThreeQuarter, kgOne
    )

    companion object {
        const val MAX_PRICE = 1_000_000_000L
    }
}

enum class AppTab {
    CREATE,
    CATALOG,
    CART,
    PROFILE
}

enum class CartSortOrder(val code: String) {
    ALPHABETICAL("alphabetical"),
    INPUT_ORDER("input_order"),
    NEWEST_FIRST("newest_first");

    companion object {
        fun fromCode(code: String?): CartSortOrder =
            entries.firstOrNull { it.code == code } ?: INPUT_ORDER
    }
}

enum class SharePriceMode {
    WITH_PRICES,
    WITHOUT_PRICES
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WarungProfile(
    val id: String = "",
    val username: String = "",
    val businessName: String = "",
    val phoneNumber: String = "",
    val languageCode: String? = null,
    val darkTheme: Boolean? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class Product(
    val id: String = "",
    val name: String = "",
    val nameLower: String = "",
    val price: Long = 0L,
    val pricePcs: Long? = null,
    val priceRenceng: Long? = null,
    val priceDus: Long? = null,
    val priceSlop: Long? = null,
    val pricePack: Long? = null,
    val priceBks: Long? = null,
    val priceHet: Long? = null,
    val priceGantung: Long? = null,
    val priceKarung: Long? = null,
    val priceLiterQuarter: Long? = null,
    val priceLiterHalf: Long? = null,
    val priceLiterThreeQuarter: Long? = null,
    val priceLiterOne: Long? = null,
    val priceKgQuarter: Long? = null,
    val priceKgHalf: Long? = null,
    val priceKgThreeQuarter: Long? = null,
    val priceKgOne: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toPrices(): ProductPrices = ProductPrices(
        pcs = pricePcs,
        renceng = priceRenceng,
        dus = priceDus,
        slop = priceSlop,
        pack = pricePack,
        bks = priceBks,
        het = priceHet,
        gantung = priceGantung,
        karung = priceKarung,
        literQuarter = priceLiterQuarter,
        literHalf = priceLiterHalf,
        literThreeQuarter = priceLiterThreeQuarter,
        literOne = priceLiterOne,
        kgQuarter = priceKgQuarter,
        kgHalf = priceKgHalf,
        kgThreeQuarter = priceKgThreeQuarter,
        kgOne = priceKgOne,
    )

    fun availablePriceOptions(): List<Pair<PriceUnit, Long>> = buildList {
        pricePcs?.let { add(PriceUnit.PCS to it) }
        priceRenceng?.let { add(PriceUnit.RENCENG to it) }
        priceDus?.let { add(PriceUnit.DUS to it) }
        priceSlop?.let { add(PriceUnit.SLOP to it) }
        pricePack?.let { add(PriceUnit.PACK to it) }
        priceBks?.let { add(PriceUnit.BKS to it) }
        priceHet?.let { add(PriceUnit.HET to it) }
        priceGantung?.let { add(PriceUnit.GANTUNG to it) }
        priceKarung?.let { add(PriceUnit.KARUNG to it) }
        priceLiterQuarter?.let { add(PriceUnit.LITER_1_4 to it) }
        priceLiterHalf?.let { add(PriceUnit.LITER_1_2 to it) }
        priceLiterThreeQuarter?.let { add(PriceUnit.LITER_3_4 to it) }
        priceLiterOne?.let { add(PriceUnit.LITER_1 to it) }
        priceKgQuarter?.let { add(PriceUnit.KG_1_4 to it) }
        priceKgHalf?.let { add(PriceUnit.KG_1_2 to it) }
        priceKgThreeQuarter?.let { add(PriceUnit.KG_3_4 to it) }
        priceKgOne?.let { add(PriceUnit.KG_1 to it) }
        // Fallback safety for legacy entries
        if (isEmpty()) {
            add(PriceUnit.PCS to price)
        }
    }

    fun priceFor(unit: PriceUnit): Long? = when (unit) {
        PriceUnit.PCS -> pricePcs
        PriceUnit.RENCENG -> priceRenceng
        PriceUnit.DUS -> priceDus
        PriceUnit.SLOP -> priceSlop
        PriceUnit.PACK -> pricePack
        PriceUnit.BKS -> priceBks
        PriceUnit.HET -> priceHet
        PriceUnit.GANTUNG -> priceGantung
        PriceUnit.KARUNG -> priceKarung
        PriceUnit.LITER_1_4 -> priceLiterQuarter
        PriceUnit.LITER_1_2 -> priceLiterHalf
        PriceUnit.LITER_3_4 -> priceLiterThreeQuarter
        PriceUnit.LITER_1 -> priceLiterOne
        PriceUnit.KG_1_4 -> priceKgQuarter
        PriceUnit.KG_1_2 -> priceKgHalf
        PriceUnit.KG_3_4 -> priceKgThreeQuarter
        PriceUnit.KG_1 -> priceKgOne
    }
}

data class CartItem(
    val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val unit: PriceUnit = PriceUnit.PCS,
    val unitPrice: Long = 0L,
    val quantity: Long = 1L,
    val checked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val subtotal: Long get() = unitPrice * quantity
}

fun List<CartItem>.sortedByOrder(order: CartSortOrder): List<CartItem> = when (order) {
    CartSortOrder.ALPHABETICAL -> sortedWith(
        compareBy({ it.productName.lowercase() }, { it.unit.ordinal })
    )
    CartSortOrder.INPUT_ORDER -> sortedWith(
        compareBy({ it.createdAtMillis }, { it.productName.lowercase() }, { it.unit.ordinal })
    )
    CartSortOrder.NEWEST_FIRST -> sortedWith(
        compareByDescending<CartItem> { it.createdAtMillis }
            .thenBy { it.productName.lowercase() }
            .thenBy { it.unit.ordinal }
    )
}
