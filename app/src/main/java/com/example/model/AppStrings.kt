package com.example.model

object AppStrings {
    fun tr(lang: AppLanguage, en: String, hi: String): String =
        if (lang == AppLanguage.HI) hi else en

    fun roomTypeName(lang: AppLanguage, type: RoomType): String = when (type) {
        RoomType.BEDROOM -> tr(lang, "Bedroom", "बेडरूम")
        RoomType.LIVING_ROOM -> tr(lang, "Living Room", "लिविंग रूम")
        RoomType.KITCHEN -> tr(lang, "Kitchen", "किचन")
        RoomType.BATHROOM -> tr(lang, "Bathroom", "बाथरूम")
        RoomType.TOILET -> tr(lang, "Toilet", "टॉयलेट")
        RoomType.DINING_ROOM -> tr(lang, "Dining Room", "डाइनिंग रूम")
        RoomType.BALCONY -> tr(lang, "Balcony", "बालकनी")
        RoomType.PASSAGE -> tr(lang, "Passage", "पैसेज")
        RoomType.UTILITY -> tr(lang, "Utility & Wash", "यूटिलिटी और वॉश")
        RoomType.STORAGE -> tr(lang, "Store Room", "स्टोर रूम")
    }

    fun floorName(lang: AppLanguage, index: Int): String = when (index) {
        0 -> tr(lang, "Ground Floor", "ग्राउंड फ्लोर")
        1 -> tr(lang, "First Floor", "फर्स्ट फ्लोर")
        2 -> tr(lang, "Second Floor", "सेकंड फ्लोर")
        else -> tr(lang, "Floor ${index + 1}", "फ्लोर ${index + 1}")
    }

    fun floorShortName(lang: AppLanguage, index: Int): String = when (index) {
        0 -> tr(lang, "Ground", "ग्राउंड")
        1 -> tr(lang, "1st Floor", "1st फ्लोर")
        2 -> tr(lang, "2nd Floor", "2nd फ्लोर")
        else -> "F${index + 1}"
    }

    fun roofStyleName(lang: AppLanguage, style: RoofStyle): String = when (style) {
        RoofStyle.FLAT_PARAPET -> tr(lang, "Flat Parapet", "फ्लैट पैरापेट")
        RoofStyle.GABLE_SLOPED -> tr(lang, "Sloped Roof", "ढलान वाली छत")
        RoofStyle.TERRACE_RAILING -> tr(lang, "Open Terrace", "ओपन टेरेस")
    }

    fun wallMaterialName(lang: AppLanguage, mat: WallMaterial): String = when (mat) {
        WallMaterial.PLASTER_PAINT -> tr(lang, "Plaster", "प्लास्टर")
        WallMaterial.BRICK_FINISH -> tr(lang, "Brick", "ईंट")
        WallMaterial.STONE_CLADDING -> tr(lang, "Stone", "पत्थर")
        WallMaterial.MODERN_CONCRETE -> tr(lang, "Concrete", "कंक्रीट")
    }

    fun floorMaterialName(lang: AppLanguage, mat: FloorMaterial): String = when (mat) {
        FloorMaterial.CERAMIC_TILES -> tr(lang, "Tiles", "टाइल्स")
        FloorMaterial.ITALIAN_MARBLE -> tr(lang, "Marble", "मार्बल")
        FloorMaterial.POLISHED_GRANITE -> tr(lang, "Granite", "ग्रेनाइट")
        FloorMaterial.HARDWOOD_OAK -> tr(lang, "Wood", "लकड़ी")
    }

    fun ceilingStyleName(lang: AppLanguage, style: CeilingStyle): String = when (style) {
        CeilingStyle.PLAIN_WHITE -> tr(lang, "Plain", "सादा")
        CeilingStyle.COFFERED_POP -> tr(lang, "POP Tray", "POP डिज़ाइन")
        CeilingStyle.WOODEN_BEAMS -> tr(lang, "Wood Beams", "वुड बीम")
    }

    fun categoryName(lang: AppLanguage, cat: ComponentCategory): String = when (cat) {
        ComponentCategory.DOORS -> tr(lang, "Doors", "दरवाज़े")
        ComponentCategory.WINDOWS -> tr(lang, "Windows", "खिड़कियाँ")
        ComponentCategory.STAIRS -> tr(lang, "Stairs", "सीढ़ियाँ")
        ComponentCategory.FURNITURE -> tr(lang, "Furniture", "फ़र्नीचर")
        ComponentCategory.KITCHEN_BATH -> tr(lang, "Kitchen/Bath", "किचन/बाथ")
        ComponentCategory.ELECTRICAL -> tr(lang, "Electrical", "इलेक्ट्रिकल")
        ComponentCategory.EXTERIOR -> tr(lang, "Exterior", "बाहरी")
    }

    fun doorStyleName(lang: AppLanguage, style: DoorStyle): String = when (style) {
        DoorStyle.MAIN_ENTRANCE -> tr(lang, "Main Entrance Door", "मुख्य प्रवेश द्वार")
        DoorStyle.BEDROOM -> tr(lang, "Bedroom Door", "बेडरूम दरवाज़ा")
        DoorStyle.BATHROOM -> tr(lang, "Bathroom Door", "बाथरूम दरवाज़ा")
        DoorStyle.KITCHEN -> tr(lang, "Kitchen Door", "किचन दरवाज़ा")
        DoorStyle.DOUBLE_DOOR -> tr(lang, "Double Door", "डबल दरवाज़ा")
        DoorStyle.SLIDING_DOOR -> tr(lang, "Sliding Door", "स्लाइडिंग दरवाज़ा")
    }

    fun doorMaterialName(lang: AppLanguage, mat: DoorMaterial): String = when (mat) {
        DoorMaterial.WOOD -> tr(lang, "Wooden", "लकड़ी")
        DoorMaterial.GLASS -> tr(lang, "Glass", "काँच")
        DoorMaterial.METAL -> tr(lang, "Metal", "मेटल")
    }

    fun windowStyleName(lang: AppLanguage, style: WindowStyle): String = when (style) {
        WindowStyle.SLIDING_WINDOW -> tr(lang, "Sliding Window", "स्लाइडिंग खिड़की")
        WindowStyle.GLASS_WINDOW -> tr(lang, "Glass Window", "ग्लास खिड़की")
        WindowStyle.VENTILATION_WINDOW -> tr(lang, "Ventilation Window", "वेंटिलेशन खिड़की")
    }

    fun stairStyleName(lang: AppLanguage, style: StairStyle): String = when (style) {
        StairStyle.STRAIGHT -> tr(lang, "Straight Stairs", "सीधी सीढ़ी")
        StairStyle.L_SHAPED -> tr(lang, "L-Shaped Stairs", "L-आकार सीढ़ी")
        StairStyle.U_SHAPED -> tr(lang, "U-Shaped Stairs", "U-आकार सीढ़ी")
        StairStyle.SPIRAL -> tr(lang, "Spiral Stairs", "घुमावदार सीढ़ी")
    }

    fun catalogObjectName(lang: AppLanguage, type: CatalogObjectType): String = when (type) {
        CatalogObjectType.BED -> tr(lang, "Bed", "बेड")
        CatalogObjectType.SOFA -> tr(lang, "Sofa", "सोफा")
        CatalogObjectType.DINING_TABLE -> tr(lang, "Dining Table", "डाइनिंग टेबल")
        CatalogObjectType.CHAIR -> tr(lang, "Chair", "कुर्सी")
        CatalogObjectType.WARDROBE -> tr(lang, "Wardrobe", "अलमारी")
        CatalogObjectType.TV_UNIT -> tr(lang, "TV Unit", "टीवी यूनिट")
        CatalogObjectType.REFRIGERATOR -> tr(lang, "Refrigerator", "फ्रिज")
        CatalogObjectType.KITCHEN_CABINET -> tr(lang, "Kitchen Cabinets", "किचन कैबिनेट")
        CatalogObjectType.KITCHEN_PLATFORM -> tr(lang, "Kitchen Platform", "किचन प्लेटफॉर्म")
        CatalogObjectType.CHIMNEY -> tr(lang, "Chimney", "चिमनी")
        CatalogObjectType.SINK -> tr(lang, "Kitchen Sink", "किचन सिंक")
        CatalogObjectType.WASHBASIN -> tr(lang, "Washbasin", "वॉशबेसिन")
        CatalogObjectType.TOILET -> tr(lang, "Toilet (WC)", "टॉयलेट")
        CatalogObjectType.SHOWER -> tr(lang, "Shower", "शावर")
        CatalogObjectType.WATER_TAP -> tr(lang, "Water Tap", "पानी का नल")
        CatalogObjectType.BATHTUB -> tr(lang, "Bathtub", "बाथटब")
        CatalogObjectType.CEILING_FAN -> tr(lang, "Ceiling Fan", "सीलिंग फैन")
        CatalogObjectType.LIGHT_FIXTURE -> tr(lang, "Light", "लाइट")
        CatalogObjectType.SWITCH_BOARD -> tr(lang, "Switch Board", "स्विच बोर्ड")
        CatalogObjectType.PLUG_SOCKET -> tr(lang, "Plug Socket", "प्लग सॉकेट")
        CatalogObjectType.AIR_CONDITIONER -> tr(lang, "AC Unit", "एसी (AC)")
        CatalogObjectType.EXHAUST_FAN -> tr(lang, "Exhaust Fan", "एग्जॉस्ट फैन")
        CatalogObjectType.MAIN_GATE -> tr(lang, "Main Gate", "मेन गेट")
        CatalogObjectType.COMPOUND_WALL -> tr(lang, "Compound Wall", "कंपाउंड दीवार")
        CatalogObjectType.EXTERIOR_PILLAR -> tr(lang, "Pillar / Column", "पिलर / कॉलम")
        CatalogObjectType.GARDEN_PATCH -> tr(lang, "Garden", "गार्डन")
        CatalogObjectType.PARKING_BAY -> tr(lang, "Car Parking", "पार्किंग")
        CatalogObjectType.TERRACE_PERGOLA -> tr(lang, "Terrace Pergola", "टेरेस पेर्गोला")
    }

    fun cameraPresetName(lang: AppLanguage, preset: CameraPreset): String = when (preset) {
        CameraPreset.ORBIT_3D -> tr(lang, "3D Orbit", "3D ऑर्बिट")
        CameraPreset.TOP -> tr(lang, "Top", "ऊपर")
        CameraPreset.FRONT -> tr(lang, "Front", "सामने")
        CameraPreset.LEFT -> tr(lang, "Left", "बाएँ")
        CameraPreset.RIGHT -> tr(lang, "Right", "दाएँ")
        CameraPreset.FIRST_PERSON -> tr(lang, "Walk Inside", "अंदर घूमें")
    }
}
