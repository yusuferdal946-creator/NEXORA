# NEXORA - ARVON entegrasyon durumu

## Bu revizyonda kaynak koda entegre edilenler

- ARVON ortak sağlayıcı arayüzü, OpenAI sağlayıcısı, Ollama sağlayıcısı, çevrimdışı komut sağlayıcısı ve fallback yöneticisi ana NEXORA Android uygulamasına taşındı.
- 260 hedef paketindeki Gemini sağlayıcısı ana projeye uyarlanarak eklendi; OpenAI/Gemini/Ollama/çevrimdışı fallback sırası ayarlanan sağlayıcıya göre yapılandırılabilir.
- Gemini API anahtarı Android Keystore tabanlı SecureKeyStore içinde tutulur; ayarlar ekranına Gemini sağlayıcısı eklendi.
- Gemini isteklerinde de harici sohbet geçmişi paylaşımı varsayılan olarak kapalıdır.
- `ArvonLlmBridge`, ARVON sağlayıcı zincirini NEXORA'nın mevcut `LlmProvider` arayüzüne bağlar; ayrı bir ikinci uygulama veya ikinci sohbet ekranı oluşturmaz.
- API anahtarı saklama için Android Keystore AES/GCM tabanlı `SecureKeyStore` eklendi.
- `SettingsStore`, eski JSON ayarındaki düz metin API anahtarını ilk yüklemede Keystore'a taşımayı dener; yeni kayıtlar API anahtarını ayar JSON'una yazmaz.
- Sohbet isteği artık son 20 mesajı yerel sağlayıcıya bağlam olarak sunar. OpenAI sağlayıcısına sohbet geçmişi paylaşımı, ARVON `FallbackManager` içinde varsayılan olarak kapalıdır; sistem talimatı ve son kullanıcı mesajı gönderilir.
- Tek ve sabit NEXORA kişilik talimatı eklendi.
- OpenAI/Ollama HTTP sağlayıcıları için MockWebServer tabanlı birim testleri projeye eklendi.

## Bilinen sınırlar

- `NEXORA_260_hedef_guncellemesi.zip` incelendi. Paket, 260 hedefin tümünü uygulayan bir kaynak kod paketi değil; özellik analizleri ve ayrı ARVON örnek uygulaması içeriyor. 201–260 hedefleri proje dokümanında açıkça yol haritası olarak tanımlanıyor.
- ARVON'un ayrı `AgentEngine`/`Planner`/`MemoryManager` sınıfları henüz ana NEXORA görev ve hafıza mimarisine taşınmadı. Ana projedeki mevcut görev/hafıza modülleri korunmuştur.
- Sohbet geçmişini harici OpenAI sağlayıcısına gönderme izni için henüz Ayarlar arayüzü eklenmedi; güvenli varsayılan kapalıdır.
- Derleme ve testler bu çalışma ortamında çalıştırılamadı. Android SDK/Gradle yürütülebilir ortamı bulunmadığından GitHub Actions sonucu görülmeden APK/derleme başarılı denemez.
- ZIP içinde Gradle wrapper özellik dosyası bulunur; CI iş akışı kurulu Gradle ile wrapper script/JAR dosyalarını üretip test ve APK derlemesini çalıştırır.
- API anahtarının eski sürümden Keystore'a otomatik taşınması cihaz üzerinde test edilmelidir.

## Doğrulama gereksinimi

1. `:core:test`
2. `:app:testDebugUnitTest`
3. `:app:assembleDebug`
4. Cihazda API anahtarı kaydetme/yükleme ve eski ayarlardan geçiş
5. OpenAI başarısız olduğunda Ollama'ya, o da başarısız olduğunda çevrimdışı moda geçiş
6. OpenAI isteğinin sohbet geçmişini varsayılan olarak içermediğinin HTTP testi

## Bu teslimde yapılan ek düzenlemeler
- Gemini sağlayıcısı, API anahtarı saklama ve ayarlar seçeneği ana NEXORA projesine eklendi.
- Fallback yöneticisi bulut sağlayıcılarında sohbet geçmişini varsayılan olarak filtreleyecek şekilde genişletildi.
- Ayarlar ekranındaki Material icon import'u düzeltildi.
- Gemini sağlayıcısı için MockWebServer tabanlı birim testleri eklendi.

## Henüz uygulanmayan büyük hedefler
201–260 listesindeki gelişmiş web araştırması, PDF/görsel/video/ses anlama, TTS, MCP, güvenli sandbox, terminal araçları, checkpoint/geri alma, gerçek paralel alt ajanlar, bulut görevleri, cihazlar arası senkronizasyon ve semantik vektör hafızası bu pakette tamamlanmış değildir. Bu ZIP bu özellikler tamamlandı iddiası taşımaz.
