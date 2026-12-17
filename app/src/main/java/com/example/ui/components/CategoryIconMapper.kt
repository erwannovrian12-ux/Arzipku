package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIconMapper {
    val availableIcons: List<Pair<String, String>> = listOf(
        // Identitas & Keluarga
        "badge" to "Identitas",
        "family" to "Keluarga",
        "favorite" to "Nikah",
        "child_care" to "Anak",
        "card_membership" to "Anggota",
        // Hukum, Sertifikat & Pendidikan
        "article" to "Akta",
        "gavel" to "Hukum",
        "verified" to "Sertifikat",
        "school" to "Pendidikan",
        "emoji_events" to "Piagam",
        "menu_book" to "Panduan",
        // Keuangan, Pajak & Kerja
        "account_balance" to "Bank",
        "credit_card" to "Kartu",
        "savings" to "Tabungan",
        "payments" to "Gaji",
        "receipt" to "Pajak",
        "work" to "Kerja",
        "store" to "Usaha",
        // Properti & Tagihan Rumah
        "home" to "Properti",
        "apartment" to "Sewa",
        "key" to "Kunci",
        "bolt" to "Listrik",
        "water_drop" to "Air",
        "wifi" to "Internet",
        // Kendaraan & Perjalanan
        "directions_car" to "Mobil",
        "two_wheeler" to "Motor",
        "flight" to "Paspor",
        "luggage" to "Visa",
        "hotel" to "Hotel",
        "directions_boat" to "Kapal",
        "local_shipping" to "Ekspedisi",
        "qr_code" to "Tiket",
        // Kesehatan, Ibadah & Lainnya
        "medical" to "Kesehatan",
        "vaccines" to "Vaksin",
        "medication" to "Resep",
        "shield" to "Asuransi",
        "security" to "Keamanan",
        "mosque" to "Ibadah",
        "build" to "Garansi",
        "devices" to "Gadget",
        "pets" to "Hewan",
        "volunteer_activism" to "Sosial",
        "star" to "Penting",
        "folder" to "Folder"
    )

    val availableColorHexes: List<Long> = listOf(
        0xFF2DD4A8,
        0xFF38BDF8,
        0xFFA78BFA,
        0xFFFBBF24,
        0xFF34D399,
        0xFFF472B6,
        0xFFFB923C,
        0xFF60A5FA,
        0xFFFB7185,
        0xFF22D3EE,
        0xFFC084FC,
        0xFF94A3B8
    )

    fun iconForKey(key: String): ImageVector = when (key) {
        "badge" -> Icons.Rounded.Badge
        "family" -> Icons.Rounded.Groups
        "favorite" -> Icons.Rounded.Favorite
        "child_care" -> Icons.Rounded.ChildCare
        "card_membership" -> Icons.Rounded.CardMembership
        "article" -> Icons.Rounded.Description
        "gavel" -> Icons.Rounded.Gavel
        "verified" -> Icons.Rounded.Verified
        "school" -> Icons.Rounded.School
        "emoji_events" -> Icons.Rounded.EmojiEvents
        "menu_book" -> Icons.Rounded.MenuBook
        "account_balance" -> Icons.Rounded.AccountBalance
        "credit_card" -> Icons.Rounded.CreditCard
        "savings" -> Icons.Rounded.Savings
        "payments" -> Icons.Rounded.Payments
        "receipt" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "work" -> Icons.Rounded.Work
        "store" -> Icons.Rounded.Storefront
        "home" -> Icons.Rounded.Home
        "apartment" -> Icons.Rounded.Apartment
        "key" -> Icons.Rounded.Key
        "bolt" -> Icons.Rounded.Bolt
        "water_drop" -> Icons.Rounded.WaterDrop
        "wifi" -> Icons.Rounded.Wifi
        "directions_car" -> Icons.Rounded.DirectionsCar
        "two_wheeler" -> Icons.Rounded.TwoWheeler
        "flight" -> Icons.Rounded.Flight
        "luggage" -> Icons.Rounded.Luggage
        "hotel" -> Icons.Rounded.Hotel
        "directions_boat" -> Icons.Rounded.DirectionsBoat
        "local_shipping" -> Icons.Rounded.LocalShipping
        "qr_code" -> Icons.Rounded.QrCode2
        "medical" -> Icons.Rounded.MedicalServices
        "vaccines" -> Icons.Rounded.Vaccines
        "medication" -> Icons.Rounded.Medication
        "shield" -> Icons.Rounded.Shield
        "security" -> Icons.Rounded.AdminPanelSettings
        "mosque" -> Icons.Rounded.Mosque
        "build" -> Icons.Rounded.Build
        "devices" -> Icons.Rounded.Devices
        "pets" -> Icons.Rounded.Pets
        "volunteer_activism" -> Icons.Rounded.VolunteerActivism
        "star" -> Icons.Rounded.Star
        else -> Icons.Rounded.Folder
    }
}

