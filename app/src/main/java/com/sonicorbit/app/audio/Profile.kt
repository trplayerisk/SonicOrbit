package com.sonicorbit.app.audio

import org.json.JSONObject

/**
 * Bir ses profili = gerçek ses işleme parametreleri kümesi.
 * "1D…6D" gibi adlar pazarlama adlarıdır; burada her biri aşağıdaki
 * parametrelerin belgelenmiş bir kombinasyonuna karşılık gelir.
 */
data class Profile(
    val id: String,
    val name: String,
    val description: String = "",
    val builtIn: Boolean = false,
    /** 0..1  Konuma bağlı sanal hoparlör dağılımı (0 = yalnızca stereo pan). */
    val spread: Float = 0.5f,
    /** 0..2  Stereo genişlik (0 = mono). */
    val width: Float = 1f,
    /** 0..1  Kulaklar arası gecikme + kafa gölgesi (ITD/ILD). */
    val headShadow: Float = 0.5f,
    /** 0..1  Arkadaki sanal hoparlörlerde tiz kısma (ön/arka algısı). */
    val rearDamping: Float = 0.5f,
    /** 0..1  Oda yankısı miktarı. */
    val reverb: Float = 0f,
    /** -6..12 dB  Bas (alçak raf filtresi, 120 Hz). */
    val bassDb: Float = 0f,
    /** -0.4..0.4 tur/sn  Otomatik yörünge dönüş hızı (0 = kapalı). */
    val orbitSpeed: Float = 0f,
    /** 0.2..1  Yörünge yarıçapı. */
    val orbitRadius: Float = 0.7f,
    /** -12..6 dB  Çıkış seviyesi. */
    val outputDb: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("spread", spread.toDouble())
        put("width", width.toDouble())
        put("headShadow", headShadow.toDouble())
        put("rearDamping", rearDamping.toDouble())
        put("reverb", reverb.toDouble())
        put("bassDb", bassDb.toDouble())
        put("orbitSpeed", orbitSpeed.toDouble())
        put("orbitRadius", orbitRadius.toDouble())
        put("outputDb", outputDb.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject): Profile = Profile(
            id = o.getString("id"),
            name = o.getString("name"),
            description = o.optString("description", ""),
            builtIn = false,
            spread = o.optDouble("spread", 0.5).toFloat(),
            width = o.optDouble("width", 1.0).toFloat(),
            headShadow = o.optDouble("headShadow", 0.5).toFloat(),
            rearDamping = o.optDouble("rearDamping", 0.5).toFloat(),
            reverb = o.optDouble("reverb", 0.0).toFloat(),
            bassDb = o.optDouble("bassDb", 0.0).toFloat(),
            orbitSpeed = o.optDouble("orbitSpeed", 0.0).toFloat(),
            orbitRadius = o.optDouble("orbitRadius", 0.7).toFloat(),
            outputDb = o.optDouble("outputDb", 0.0).toFloat()
        )

        val CUSTOM_TEMPLATE = Profile(
            id = "ozel", name = "Özel", builtIn = true,
            description = "Tarafsız başlangıç noktası. Kaydırıcıları değiştirip kendi profilinizi kaydedin."
        )

        val BUILT_IN: List<Profile> = listOf(
            Profile("1d", "1D", "Mono; yalnızca sol-sağ konumlama.", true,
                spread = 0f, width = 0f, headShadow = 0f, rearDamping = 0f),
            Profile("2d", "2D", "Klasik stereo; konuma göre hafif pan.", true,
                spread = 0.15f, width = 1f, headShadow = 0.2f, rearDamping = 0.2f),
            Profile("3d", "3D", "Altı sanal hoparlör, kulak gecikmesi ile çevreleme.", true,
                spread = 0.6f, width = 1.2f, headShadow = 0.7f, rearDamping = 0.5f, reverb = 0.1f),
            Profile("4d", "4D", "3D + oda yankısı ile derinlik.", true,
                spread = 0.7f, width = 1.4f, headShadow = 0.8f, rearDamping = 0.6f, reverb = 0.3f),
            Profile("5d", "5D", "4D + yavaş otomatik yörünge.", true,
                spread = 0.8f, width = 1.5f, headShadow = 0.8f, rearDamping = 0.6f, reverb = 0.35f,
                orbitSpeed = 0.05f, orbitRadius = 0.7f),
            Profile("6d", "6D", "Tam sanal çevreleme + yörünge + hafif bas.", true,
                spread = 0.9f, width = 1.7f, headShadow = 0.9f, rearDamping = 0.6f, reverb = 0.4f,
                bassDb = 3f, orbitSpeed = 0.08f, orbitRadius = 0.75f),
            Profile("sinema", "Sinema", "Geniş sahne, güçlü bas, orta yankı.", true,
                spread = 0.5f, width = 1.3f, headShadow = 0.6f, rearDamping = 0.4f, reverb = 0.2f,
                bassDb = 4f),
            Profile("oyun", "Oyun", "Keskin ön/arka ayrımı, kısa yankı: yön tayini için.", true,
                spread = 0.85f, width = 1.2f, headShadow = 0.9f, rearDamping = 0.8f, reverb = 0.05f,
                bassDb = 2f),
            Profile("bas", "Bas", "Güçlü alçak frekans, dar sahne.", true,
                spread = 0.3f, width = 1f, headShadow = 0.3f, rearDamping = 0.2f, bassDb = 9f,
                outputDb = -2f),
            Profile("ortam", "Ortam", "Çok geniş, yankılı, rahat dinleme alanı.", true,
                spread = 0.5f, width = 1.6f, headShadow = 0.5f, rearDamping = 0.3f, reverb = 0.6f),
            Profile("360", "360°", "Ses sürekli etrafınızda döner.", true,
                spread = 1f, width = 1.4f, headShadow = 1f, rearDamping = 0.6f, reverb = 0.15f,
                orbitSpeed = 0.15f, orbitRadius = 0.8f),
            CUSTOM_TEMPLATE
        )
    }
}

/** Ses iş parçacığı ile arayüz arasında paylaşılan canlı parametreler. */
class SpatialParams {
    @Volatile var profile: Profile = Profile.BUILT_IN[2]
    /** Kullanıcının koyduğu nokta: x sağ(+), y ön(+); birim daire içinde. */
    @Volatile var x: Float = 0f
    @Volatile var y: Float = 0.5f
    /** Yörünge sonrası gerçek konum (arayüz çizimi için). */
    @Volatile var effX: Float = 0f
    @Volatile var effY: Float = 0.5f
    /** Altı sanal hoparlörün anlık kazancı (arayüz için). */
    val gains = FloatArray(6)
}
