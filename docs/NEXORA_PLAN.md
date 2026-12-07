# NEXORA geliştirme planı

Bu plan Android Kotlin + Jetpack Compose uygulamasını esas alır. Eski Web/PWA mimari çizimleri güncel değildir.

## Ürün ilkeleri
- Tek sohbet ekranı, tek NEXORA asistan kimliği ve tek tutarlı konuşma tarzı.
- Uzman ajanlar arka planda görevleri böler; kullanıcıya ayrı AI departmanları olarak sunulmaz.
- Uygulama yapma ve oyun yapma modülleri kapsam dışıdır.
- Eğitilmiş, NEXORA'ya ait model ağırlıkları yoktur. Uygulama sağlayıcı modelleri üzerinden çalışır.
- Güvenlik, gizlilik, kullanıcı izni ve sonuç doğrulama tüm özelliklerde temel gereksinimdir.

## Mevcut Android mimarisi
1. UI: Jetpack Compose tek sohbet ekranı.
2. Agent Core: `AgentEngine`, `Planner`, `Task`, `ArvonPersona`.
3. Provider Layer: OpenAI, Google Gemini, Ollama, Offline.
4. Memory: SharedPreferences/JSON; sohbet, tercihler, proje verisi ve önemli kararlar.
5. Security: Android Keystore ile AES-GCM API anahtarı saklama; harici geçmiş paylaşımı varsayılan kapalı.
6. CI: GitHub Actions, JDK 17, Android SDK 34, Gradle 8.5, unit test ve debug APK artifact.

## Son güncellemede eklenen gerçek işlevler
- Görev olay günlüğü ve son 30 olayın uygulama içinden görüntülenmesi.
- Son sohbet mesajlarında anahtar kelime tabanlı ilgili bağlam araması.
- Hafıza bağlamının harici sağlayıcıya eklenmesinde mevcut paylaşım ayarına uyulması.
- Dosya ve hafıza içeriğini güvenilmeyen veri kabul eden, yapılmamış işlemi yapılmış göstermeyi yasaklayan sistem yönergesi.

## Aşamalı yol haritası

### Aşama 1: temel sağlamlaştırma
- GitHub Actions test/build sonucunu yeşile çevirmek.
- Gemini/OpenAI/Ollama gerçek bağlantılarını cihazda test etmek.
- Sohbet, dosya seçici, sesli giriş, gizlilik ve Keystore testleri.
- UI durumları, hata mesajları ve erişilebilirlik iyileştirmeleri.

### Aşama 2: hafıza ve görev merkezi
- Çoklu sohbet kimliği ve geçmiş yönetimi.
- Düzenlenebilir hafıza, dışa/içe aktarma, arama.
- Kalıcı görevler, ilerleme, iptal, hata kurtarma.
- İşlem denetim günlüğü ve risk bazlı kullanıcı onayı.

### Aşama 3: araştırma ve belgeler
- Kaynaklı web araştırması için güvenilir arama/indirme altyapısı.
- TXT/Markdown yanında PDF metin çıkarımı.
- Kaynak doğrulama, rapor ve belge dışa aktarma.

### Aşama 4: kodlama ve araç kullanımı
- Kod tabanı inceleme ve dosya değişikliği önizlemesi.
- İzinli komut allowlist'i, sandbox, test ve geri alma.
- MCP benzeri araç adaptörleri ve beceri kataloğu.
- Uzman alt ajanlar, ancak tek kullanıcı arayüzü korunarak.

### Aşama 5: çok modlu ve cihaz entegrasyonu
- TTS, görsel/ses/video model sağlayıcıları.
- Android'in resmi API/intent'leriyle kullanıcı onaylı cihaz işlemleri.
- Bulut görevleri ve cihazlar arası devamlılık için ayrı backend.

## Özelliklerin durumu

201–260 arası hedefler, uygulanmış özellikler değildir. Ayrıntılı liste ve her özelliğin durum ayrımı `docs/FEATURE_STATUS.md` içindedir. Diğer AI sistemlerinden alınan tasarım fikirleri `docs/AI_SYSTEMS_RESEARCH.md` içindedir.

## Gerçekçi teknik sınırlar
- Android uygulaması tek başına bulut görevleri, MCP sunucuları, sürekli çalışan çoklu ajanlar veya güvenli genel amaçlı bilgisayar kontrolü sağlamaz; backend ve ayrı izin mimarisi gerekir.
- Android AccessibilityService sıradan otomasyon aracı değildir; yalnızca uygun erişilebilirlik kullanım amacı ve açık kullanıcı kontrolüyle değerlendirilmelidir.
- Yerel Ollama modeli, model dosyası ve ayrı çalışan Ollama sunucusu gerektirir.
- Ücretsiz API kullanımı garanti edilemez; sağlayıcıların fiyat ve kotaları değişebilir.
- CI başarılı olmadan APK'nın derlendiği, testler çalışmadan testlerin geçtiği iddia edilmez.
