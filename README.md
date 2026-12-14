# SonicOrbit

HONOR Pad X9 için tasarlanmış, tamamen Türkçe, yatay (landscape) çalışan uzamsal ses uygulaması.
Kotlin + Jetpack Compose · paket: `com.sonicorbit.app` · minSdk 26 · targetSdk 34

## Ne yapar?
- 2D ses alanında sürüklenebilir ses noktası (X/Y canlı gösterilir); altı sanal hoparlör kazançlarına göre parlar.
- 12 profil: 1D, 2D, 3D, 4D, 5D, 6D, Sinema, Oyun, Bas, Ortam, 360°, Özel. Her biri gerçek DSP parametreleri
  kümesidir (konumsal dağılım, stereo genişlik, kafa gölgesi, arka karartma, yankı, bas, yörünge, seviye).
- Kendi profilinizi oluşturun, düzenleyin, kaydedin, silin (cihazda saklanır).
- Gerçek zamanlı motor: MediaCodec çözücü → `SpatialProcessor` → `AudioTrack` (float PCM, düşük gecikme modu).
- Uygulama içi müzik listesi (sistem dosya seçicisi) + dosyasız denemek için test sinyali.

## Dürüst sınırlar
- Android uygulamaları cihazın 6 fiziksel hoparlör sürücüsüne tek tek erişemez; çıkış stereodur. HONOR Pad X9'un
  6 hoparlörünü üreticinin ses yazılımı sürer. SonicOrbit'in "altı hoparlörü" kulak gecikmesi (ITD), kafa gölgesi (ILD),
  tiz filtreleme ve yankı ile çalışan **sanal bir modeldir**. En iyi sonuç kulaklıkta alınır.
- Arka planda çalma (servis) yoktur; uygulama arka plana gidince duraklatılır.
- Yalnızca uygulama içine eklenen müzikler desteklenir; diğer uygulamaların sesine müdahale edilmez.

## Derleme
### 1) GitHub Actions (en güvenilir)
Repoyu GitHub'a yükleyin; `APK Derle` iş akışı `app-debug.apk` dosyasını artifact olarak üretir.

### 2) Bilgisayar
JDK 17 + Android SDK (platform 34, build-tools 34.0.0), `local.properties` içinde `sdk.dir=...`:
```
chmod +x gradlew
./gradlew assembleDebug
```

### 3) Termux
```
pkg install git
git clone GITHUB_REPO_ADRESI
cd SonicOrbit
bash termux-setup.sh      # bir kez: JDK 17, Android SDK, Termux aapt2
chmod +x gradlew
./gradlew assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

Bağımlılıklar (Gradle indirir): AGP 8.5.2, Kotlin 1.9.24, Compose BOM 2024.06.00, Material3, activity-compose 1.9.0,
lifecycle 2.8.3, core-ktx 1.13.1. Gradle 8.7 (wrapper dahil).

Termux sorunları: bellek yetersizse `gradle.properties` içinde `-Xmx1536m` değerini düşürün; `aapt2` hatasında
`~/.gradle/gradle.properties` içindeki `android.aapt2FromMavenOverride` yolunu kontrol edin.

## Yapı
- `audio/SpatialProcessor.kt` – DSP çekirdeği (6 sanal hoparlör, ITD/ILD, yankı, bas, yörünge, yumuşak limiter)
- `audio/AudioEngine.kt`, `audio/PcmSources.kt` – çalma iş parçacığı, dosya çözücü, test sinyali
- `audio/Profile.kt` – profiller; `data/` – kayıt ve donanım bilgisi; `ui/` – Compose arayüzü
