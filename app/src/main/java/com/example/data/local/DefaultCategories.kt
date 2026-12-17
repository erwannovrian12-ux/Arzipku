package com.example.data.local

import com.example.data.local.entity.CategoryEntity

object DefaultCategories {
    const val OTHER_CATEGORY_ID = "cat_lainnya"

    val list: List<CategoryEntity> = listOf(
        CategoryEntity("cat_ktp", "KTP", "badge", 0xFF2DD4A8, isDefault = true, sortOrder = 1),
        CategoryEntity("cat_kk", "Kartu Keluarga", "family", 0xFF38BDF8, isDefault = true, sortOrder = 2),
        CategoryEntity("cat_akta", "Akta", "article", 0xFFA78BFA, isDefault = true, sortOrder = 3),
        CategoryEntity("cat_ijazah", "Ijazah", "school", 0xFFFBBF24, isDefault = true, sortOrder = 4),
        CategoryEntity("cat_paspor", "Paspor", "flight", 0xFF34D399, isDefault = true, sortOrder = 5),
        CategoryEntity("cat_sim", "SIM", "directions_car", 0xFF60A5FA, isDefault = true, sortOrder = 6),
        CategoryEntity("cat_stnk", "STNK", "two_wheeler", 0xFFF472B6, isDefault = true, sortOrder = 7),
        CategoryEntity("cat_bpjs", "BPJS", "medical", 0xFF4ADE80, isDefault = true, sortOrder = 8),
        CategoryEntity("cat_asuransi", "Asuransi", "shield", 0xFF22D3EE, isDefault = true, sortOrder = 9),
        CategoryEntity("cat_sertifikat", "Sertifikat", "verified", 0xFFFB923C, isDefault = true, sortOrder = 10),
        CategoryEntity("cat_piagam", "Piagam", "emoji_events", 0xFFFACC15, isDefault = true, sortOrder = 11),
        CategoryEntity(OTHER_CATEGORY_ID, "Lainnya", "folder", 0xFF94A3B8, isDefault = true, sortOrder = 12)
    )
}
