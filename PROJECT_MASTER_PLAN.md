# NEXORA — Proje Ana Planı

## Vizyon

Kullanıcısıyla doğal konuşabilen, onu ve projelerini hatırlayan, yazılım ve oyun geliştirebilen, görevleri planlayıp yürütebilen, uzman ajanlar kullanabilen ve zamanla yeni yeteneklerle genişleyebilen bir kişisel yapay zekâ platformu.

Proje **Android** telefonlarda başlar; sonrasında bilgisayar, web kontrol paneli ve Android TV desteğine genişler.

## İlkeler

- Ücretsiz ve açık kaynak teknolojiler önceliklidir.
- Kullanıcı zorunlu ücretli API'lere bağımlı bırakılmaz.
- Birden fazla LLM sağlayıcısı desteklenir (Yerel Beyin, OpenAI-uyumlu, Ollama).
- İnternet olmadan mümkün olan işlevler çevrimdışı çalışır.
- Güvenlik en baştan mimariye dahildir.
- Kullanıcı verileri izinsiz hiçbir yere gönderilmez.
- Gizli API anahtarları kaynak koduna yazılmaz.
- Desteklenmeyen özellikler "varmış gibi" gösterilmez.

## Hedefler ve Durumlar

Her özellik şu durumlardan biriyle izlenir:

- **Planlandı** — henüz geliştirilmedi
- **Geliştiriliyor** — kod yazılıyor
- **Test ediliyor** — kod hazır, test aşamasında
- **Tamamlandı** — kod + test tamam
- **Engellendi** — dış bir kısıt nedeniyle ertelendi

İlk teslimatta **tamamlandı** işaretlenen özellikler yalnızca gerçekten uygulanmış olanlardır. Ayrıntılı envanter `FEATURES.md` içindedir.

## Aşamalar

| Aşama | İçerik | Durum |
|---|---|---|
| 0 | Mimari ve dokümantasyon | ✅ Tamamlandı |
| 1 | Android iskeleti + Gradle + CI (APK) | ✅ Tamamlandı |
| 2 | Çekirdek mantık: hafıza, LLM katmanı, ajanlar, görevler, güvenlik | ✅ Tamamlandı (birim testli) |
| 3 | Compose arayüzü: sohbet, ayarlar, ajanlar, görevler, hafıza | 🚧 Geliştiriliyor |
| 4 | Sesli sohbet, dosya analizi, görsel anlama | 📋 Planlandı |
| 5 | Yazılım/ooy geliştirme merkezleri (Git, APK üretimi, test) | 📋 Planlandı |
| 6 | Telefon dijital ikizi ve izinli cihaz etkileşimi | 📋 Planlandı |
| 7 | Çoklu cihaz senkronizasyonu (web, masaüstü, Android TV) | 📋 Planlandı |
| 8 | 3D futbol simülasyonu oyun projesi | 📋 Planlandı |

## Teslim Kriterleri

Her aşama şunları içerir: kaynak kod, derleme, birim testleri, entegrasyon testleri, güvenlik kontrolleri, dokümantasyon güncellemesi, GitHub'a kayıt ve uygun aşamada APK üretimi.

## Bağımsız Depo

Bu proje eski Zyren deposundan bağımsızdır. Mevcut hiçbir depo silinmemiş veya üzerine yazılmamıştır.
