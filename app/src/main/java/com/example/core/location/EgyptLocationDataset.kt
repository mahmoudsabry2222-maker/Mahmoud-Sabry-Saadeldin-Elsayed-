package com.example.core.location

import com.example.models.City
import com.example.models.District
import com.example.models.Governorate

/**
 * Authoritative Egyptian Governorates and Major Cities dataset for VETO.
 * Covers all 27 official governorates of the Arab Republic of Egypt with stable IDs
 * and verified geographic center coordinates.
 */
object EgyptLocationDataset {

    val GOVERNORATES: List<Governorate> = listOf(
        Governorate("CAIRO", "Cairo", "القاهرة", "EG", 30.0444, 31.2357),
        Governorate("GIZA", "Giza", "الجيزة", "EG", 30.0131, 31.2089),
        Governorate("ALEXANDRIA", "Alexandria", "الإسكندرية", "EG", 31.2001, 29.9187),
        Governorate("QALYUBIA", "Qalyubia", "القليوبية", "EG", 30.3292, 31.2168),
        Governorate("SHARQIA", "Sharqia", "الشرقية", "EG", 30.5877, 31.5020),
        Governorate("DAKAHLIA", "Dakahlia", "الدقهلية", "EG", 31.0379, 31.3815),
        Governorate("GHARBIA", "Gharbia", "الغربية", "EG", 30.7963, 30.9998),
        Governorate("MONUFIA", "Monufia", "المنوفية", "EG", 30.5972, 30.9876),
        Governorate("BEHEIRA", "Beheira", "البحيرة", "EG", 31.0364, 30.4699),
        Governorate("KAFR_EL_SHEIKH", "Kafr El Sheikh", "كفر الشيخ", "EG", 31.1107, 30.9388),
        Governorate("DAMIETTA", "Damietta", "دمياط", "EG", 31.4175, 31.8144),
        Governorate("PORT_SAID", "Port Said", "بورسعيد", "EG", 31.2653, 32.3019),
        Governorate("ISMAILIA", "Ismailia", "الإسماعيلية", "EG", 30.5965, 32.2715),
        Governorate("SUEZ", "Suez", "السويس", "EG", 29.9668, 32.5498),
        Governorate("FAYOUM", "Fayoum", "الفيوم", "EG", 29.3084, 30.8428),
        Governorate("BENI_SUEF", "Beni Suef", "بني سويف", "EG", 29.0661, 31.0994),
        Governorate("MINYA", "Minya", "المنيا", "EG", 28.0871, 30.7618),
        Governorate("ASSIUT", "Assiut", "أسيوط", "EG", 27.1783, 31.1859),
        Governorate("SOHAG", "Sohag", "سوهاج", "EG", 26.5569, 31.6948),
        Governorate("QENA", "Qena", "قنا", "EG", 26.1551, 32.7160),
        Governorate("LUXOR", "Luxor", "الأقصر", "EG", 25.6872, 32.6396),
        Governorate("ASWAN", "Aswan", "أسوان", "EG", 24.0889, 32.8998),
        Governorate("RED_SEA", "Red Sea", "البحر الأحمر", "EG", 26.7292, 33.9365),
        Governorate("NEW_VALLEY", "New Valley", "الوادي الجديد", "EG", 25.4514, 30.5464),
        Governorate("MATROUH", "Matrouh", "مطروح", "EG", 31.3543, 27.2373),
        Governorate("NORTH_SINAI", "North Sinai", "شمال سيناء", "EG", 30.6085, 33.6176),
        Governorate("SOUTH_SINAI", "South Sinai", "جنوب سيناء", "EG", 28.9587, 34.0926)
    )

    val CITIES: List<City> = listOf(
        // Cairo
        City("CAIRO_NASR_CITY", "CAIRO", "Nasr City", "مدينة نصر", 30.0561, 31.3439),
        City("CAIRO_MAADI", "CAIRO", "Maadi", "المعادي", 29.9602, 31.2569),
        City("CAIRO_NEW_CAIRO", "CAIRO", "New Cairo", "القاهرة الجديدة", 30.0270, 31.4913),
        City("CAIRO_HELIOPOLIS", "CAIRO", "Heliopolis", "مصر الجديدة", 30.0894, 31.3285),
        City("CAIRO_DOWNTOWN", "CAIRO", "Downtown", "وسط البلد", 30.0478, 31.2336),
        City("CAIRO_SHOUBRA", "CAIRO", "Shoubra", "شبرا", 30.0984, 31.2462),

        // Giza
        City("GIZA_DOKKI", "GIZA", "Dokki", "الدقي", 30.0385, 31.2124),
        City("GIZA_MOHANDESSIN", "GIZA", "Mohandessin", "المهندسين", 30.0538, 31.2024),
        City("GIZA_6TH_OCTOBER", "GIZA", "6th of October", "السادس من أكتوبر", 29.9723, 30.9416),
        City("GIZA_SHEIKH_ZAYED", "GIZA", "Sheikh Zayed", "الشيخ زايد", 30.0463, 30.9859),
        City("GIZA_HARAM", "GIZA", "Al-Haram", "الهرم", 29.9972, 31.1486),

        // Alexandria
        City("ALEX_SMOUHA", "ALEXANDRIA", "Smouha", "سموحة", 31.2156, 29.9553),
        City("ALEX_LORAN", "ALEXANDRIA", "Loran", "لوران", 31.2483, 29.9727),
        City("ALEX_ROUSHDY", "ALEXANDRIA", "Roushdy", "رشدي", 31.2291, 29.9482),
        City("ALEX_AGAMI", "ALEXANDRIA", "Agami", "العجمي", 31.1025, 29.7618),
        City("ALEX_MONTAZA", "ALEXANDRIA", "Montaza", "المنتزه", 31.2829, 30.0154),

        // Qalyubia
        City("QAL_BENHA", "QALYUBIA", "Benha", "بنها", 30.4660, 31.1856),
        City("QAL_SHUBRA_KHEIMA", "QALYUBIA", "Shubra El-Kheima", "شبرا الخيمة", 30.1286, 31.2422),

        // Sharqia
        City("SHARQ_ZAGAZIG", "SHARQIA", "Zagazig", "الزقازيق", 30.5877, 31.5020),
        City("SHARQ_10TH_RAMADAN", "SHARQIA", "10th of Ramadan", "العاشر من رمضان", 30.3012, 31.7431),

        // Dakahlia
        City("DAK_MANSOURA", "DAKAHLIA", "Mansoura", "المنصورة", 31.0379, 31.3815),
        City("DAK_MIT_GHAMR", "DAKAHLIA", "Mit Ghamr", "ميت غمر", 30.7194, 31.2625),

        // Gharbia
        City("GHAR_TANTA", "GHARBIA", "Tanta", "طنطا", 30.7865, 31.0004),
        City("GHAR_MAHALLA", "GHARBIA", "El Mahalla El Kubra", "المحلة الكبرى", 30.9706, 31.1669),

        // Monufia
        City("MON_SHIBIN", "MONUFIA", "Shibin El Kom", "شبين الكوم", 30.5583, 31.0089),
        City("MON_SADAT", "MONUFIA", "Sadat City", "مدينة السادات", 30.3789, 30.5186),

        // Beheira
        City("BEH_DAMANHOUR", "BEHEIRA", "Damanhour", "دمنهور", 31.0364, 30.4699),

        // Kafr El Sheikh
        City("KAFR_CITY", "KAFR_EL_SHEIKH", "Kafr El Sheikh City", "كفر الشيخ", 31.1107, 30.9388),

        // Damietta
        City("DAM_CITY", "DAMIETTA", "Damietta City", "مدينة دمياط", 31.4175, 31.8144),
        City("DAM_NEW_DAMIETTA", "DAMIETTA", "New Damietta", "دمياط الجديدة", 31.4398, 31.6669),

        // Port Said
        City("PORT_SAID_CITY", "PORT_SAID", "Port Said City", "بورسعيد", 31.2653, 32.3019),
        City("PORT_FOUAD", "PORT_SAID", "Port Fouad", "بورفؤاد", 31.2472, 32.3256),

        // Ismailia
        City("ISM_CITY", "ISMAILIA", "Ismailia City", "مدينة الإسماعيلية", 30.5965, 32.2715),

        // Suez
        City("SUEZ_CITY", "SUEZ", "Suez City", "مدينة السويس", 29.9668, 32.5498),

        // Fayoum
        City("FAY_CITY", "FAYOUM", "Fayoum City", "مدينة الفيوم", 29.3084, 30.8428),

        // Beni Suef
        City("BENI_SUEF_CITY", "BENI_SUEF", "Beni Suef City", "مدينة بني سويف", 29.0661, 31.0994),

        // Minya
        City("MIN_CITY", "MINYA", "Minya City", "مدينة المنيا", 28.0871, 30.7618),

        // Assiut
        City("ASS_CITY", "ASSIUT", "Assiut City", "مدينة أسيوط", 27.1783, 31.1859),

        // Sohag
        City("SOH_CITY", "SOHAG", "Sohag City", "مدينة سوهاج", 26.5569, 31.6948),

        // Qena
        City("QEN_CITY", "QENA", "Qena City", "مدينة قنا", 26.1551, 32.7160),

        // Luxor
        City("LUX_CITY", "LUXOR", "Luxor City", "مدينة الأقصر", 25.6872, 32.6396),

        // Aswan
        City("ASW_CITY", "ASWAN", "Aswan City", "مدينة أسوان", 24.0889, 32.8998),

        // Red Sea
        City("RED_HURGHADA", "RED_SEA", "Hurghada", "الغردقة", 27.2579, 33.8116),
        City("RED_EL_GOUNA", "RED_SEA", "El Gouna", "الجونة", 27.3949, 33.6766),

        // New Valley
        City("NEW_VALLEY_KHARGA", "NEW_VALLEY", "El Kharga", "الخارجة", 25.4514, 30.5464),

        // Matrouh
        City("MAT_MARSA_MATROUH", "MATROUH", "Marsa Matrouh", "مرسى مطروح", 31.3543, 27.2373),
        City("MAT_ALAMEIN", "MATROUH", "El Alamein", "العلمين", 30.8354, 28.9567),

        // North Sinai
        City("SINAI_ARISH", "NORTH_SINAI", "Arish", "العريش", 31.1316, 33.7984),

        // South Sinai
        City("SINAI_SHARM", "SOUTH_SINAI", "Sharm El Sheikh", "شرم الشيخ", 27.9158, 34.3299),
        City("SINAI_DAHAB", "SOUTH_SINAI", "Dahab", "دهب", 28.5097, 34.5136)
    )

    val DISTRICTS: List<District> = listOf(
        // Nasr City
        District("DIST_NC_1", "CAIRO_NASR_CITY", "Zone 1 (Makram Ebeid)", "المنطقة الأولى - مكرم عبيد"),
        District("DIST_NC_7", "CAIRO_NASR_CITY", "Zone 7 (Abbas El Akkad)", "المنطقة السابعة - عباس العقاد"),
        District("DIST_NC_8", "CAIRO_NASR_CITY", "Zone 8 (Hassan El Maamoun)", "المنطقة الثامنة - حسن المأمون"),

        // Maadi
        District("DIST_MAADI_DEG", "CAIRO_MAADI", "Degla Maadi", "دجلة المعادي"),
        District("DIST_MAADI_SAR", "CAIRO_MAADI", "Sarayat El Maadi", "سرايات المعادي"),

        // New Cairo
        District("DIST_NC_5TH", "CAIRO_NEW_CAIRO", "Fifth Settlement (90th St)", "التجمع الخامس - شارع التسعين"),
        District("DIST_NC_1ST", "CAIRO_NEW_CAIRO", "First Settlement", "التجمع الأول"),

        // Dokki
        District("DIST_DOKKI_MOSS", "GIZA_DOKKI", "Mossadaq Area", "منطقة مصدق"),
        District("DIST_DOKKI_TAHRIR", "GIZA_DOKKI", "Tahrir St", "شارع التحرير"),

        // Smouha
        District("DIST_SMOUHA_VICT", "ALEX_SMOUHA", "Victor Emmanuel Square", "ميدان فيكتور عمانويل"),
        District("DIST_SMOUHA_GREEN", "ALEX_SMOUHA", "Green Plaza Area", "جرين بلازا")
    )

    fun getGovernorate(id: String): Governorate? =
        GOVERNORATES.firstOrNull { it.id.equals(id, ignoreCase = true) }

    fun getCity(id: String): City? =
        CITIES.firstOrNull { it.id.equals(id, ignoreCase = true) }

    fun getCitiesByGovernorate(govId: String): List<City> =
        CITIES.filter { it.governorateId.equals(govId, ignoreCase = true) }

    fun getDistrictsByCity(cityId: String): List<District> =
        DISTRICTS.filter { it.cityId.equals(cityId, ignoreCase = true) }

    fun getAllGovernorates(): List<Governorate> = GOVERNORATES

    fun getCitiesInGovernorate(govId: String): List<City> = getCitiesByGovernorate(govId)

    fun getDistrictsInCity(cityId: String): List<District> = getDistrictsByCity(cityId)
}
