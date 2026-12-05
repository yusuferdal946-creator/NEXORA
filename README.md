# NEXORA — Kişisel Yapay Zekâ Platformu

> Geçici kod adı: **NEXORA**. Sıfırdan, genişletilebilir, Android-öncelikli bir kişisel yapay zekâ platformu.

Bu proje basit bir sohbet uygulaması değildir. Kullanıcıyla doğal Türkçe konuşan, onu ve projelerini hatırlayan, uzman ajanlarla görev yürütebilen, görevleri planlayıp izleyen ve zamanla yeni yeteneklerle genişleyen bir sistemdir.

## Genel Bakış

- **Android (Kotlin + Jetpack Compose)** birinci öncelikli platformdur.
- **Çekirdek mantık** (`core` modülü) saf Kotlin/JVM'dir; Android, web, Android TV ve masaüstü istemciler tarafından paylaşılabilir.
- **Çoklu sağlayıcı** LLM katmanı: Yerel Beyin (çevrimdışı), OpenAI-uyumlu API ve Ollama yerel modeller.
- **Çevrimdışı çalışma**: İnternet olmadan da hafıza, sohbet (yerel beyin), ajanlar ve görevler çalışır.
- **Güvenlik merkezi**: risk seviyeleri, onay kapıları, denetim kaydı ve AES-GCM şifreleme.

## Modül Yapısı

```
app/   Android uygulaması (Kotlin + Jetpack Compose)
core/  Paylaşılan çekirdek mantık (saf Kotlin/JVM)
```

## Ekranlar

Sohbet · Ajanlar · Görevler · Hafıza · Projeler · Otomasyonlar · Cihaz Sağlığı · Ayarlar

Çekirdek modüller: sohbet (özetleme, klasörler), hafıza (uzun vadeli + hata dersleri), LLM katmanı (yerel/OpenAI/Ollama + öz eleştiri), ajanlar, görevler (zamanlanmış dahil), projeler, otomasyonlar, veri aktarımı, güvenlik (şifreli yedekleme dahil).

## Derleme

Gereksinimler: JDK 17, Android SDK (compileSdk 35), Gradle 8.9.

Depoda `gradle-wrapper.jar` yoktur. Yerelde bir kez `gradle wrapper --gradle-version 8.9` çalıştırın
(veya Android Studio ile açın). GitHub Actions doğrudan `gradle` kullanır.

```bash
gradle :core:test            # çekirdek birim testleri
gradle :app:assembleDebug    # debug APK
```

APK çıktısı: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions (`.github/workflows/android.yml`) testleri çalıştırır ve APK'yı **Artifacts** bölümüne yükler.

**Güncel durum için `DURUM_RAPORU.md` dosyasına bakın** (çalışan/çalışmayan özellikler, bilinen sorunlar).

## Dokümanlar

| Dosya | İçerik |
|---|---|
| `PROJECT_MASTER_PLAN.md` | Vizyon, hedefler ve aşamalar |
| `ARCHITECTURE.md` | Mimari, veri akışı, teknoloji gerekçeleri |
| `FEATURES.md` | Özellik envanteri ve durum takibi |
| `SECURITY.md` | Güvenlik mimarisi |
| `DEVELOPMENT_ROADMAP.md` | Aşamalı geliştirme planı ve CI/CD |
| `TEST_STRATEGY.md` | Test stratejisi |

## Not

Bu depo, eski Zyren deposundan bağımsızdır; mevcut hiçbir depo silinmemiş veya üzerine yazılmamıştır.

## Yerel Yapay Zekâ (cihaz üstü)
Motor: Google MediaPipe LLM Inference (`tasks-genai`), CPU. Varsayılan model: Qwen2.5-1.5B-Instruct (q8, ~1,6 GB, `.task`).
Model APK'ya gömülü değildir: Ayarlar → Model Sağlayıcısı → Yerel model → **İndir** (veya sohbete "modeli indir" yaz).
İndirildikten sonra internet olmadan çalışır. Detay ve doğrulama durumu: `DURUM_RAPORU.md`.
