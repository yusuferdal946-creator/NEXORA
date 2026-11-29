# Proje Notları

- Android projesi çok modüllüdür: `app` (Kotlin + Compose) ve `core` (saf Kotlin/JVM).
- Bu sandbox'ta internet ve JDK yoktur; yerel derleme mümkün değildir. APK, GitHub Actions CI (`:app:assembleDebug`) ile üretilir.
- Çekirdek birim testleri: `./gradlew :core:test` (CI'da çalışır).
- API anahtarları kaynak koduna yazılmaz; kullanıcı Ayarlar ekranından girer.
- Gradle sürüm kataloğu: `gradle/libs.versions.toml` (AGP 8.7.3, Kotlin 2.0.21, compileSdk 35).
- Gradle wrapper jar'ı depoda yoktur; CI `gradle wrapper --gradle-version 8.9` ile üretir.

## Kullanıcı ve Hatırlama Talimatları

- Projenin yapımcısı ve kullanıcısı: **Yusuf Erdal** (beni bilsin).
- Kullanıcı aynı şeyi 1 sene sonra tekrar sorarsa bile konuşma bağlamını hatırla.
- Kullanıcı "şöyle ol, bunu böyle yap" dediğinde o şekilde davran ve asla unutma.
- Yapay zeka bir hatası yaptıysa, o hatayı bir daha asla tekrarlama.
- Ücretsiz kullanım limiti: yok (tamamen ücretsiz).
