# NEXORA — Geliştirme Yol Haritası

## Çalışma Modeli

Her aşama şu sırayla tamamlanır:

1. Kaynak kodunun oluşturulması
2. Derleme
3. Birim testleri
4. Entegrasyon testleri
5. Güvenlik kontrolleri
6. Hataların düzeltilmesi
7. Dokümantasyon güncellemesi
8. Çalışan sürümün GitHub'a kaydedilmesi
9. Uygun aşamada APK üretimi
10. Sonuç raporu

## Aşamalar

### Aşama 0 — Mimari ve Dokümantasyon ✅
`PROJECT_MASTER_PLAN.md`, `ARCHITECTURE.md`, `FEATURES.md`, `SECURITY.md`, `DEVELOPMENT_ROADMAP.md`, `TEST_STRATEGY.md`, `README.md`.

### Aşama 1 — Android İskeleti + CI ✅
- Gradle çok modüllü yapı (`app` + `core`)
- Kotlin 2.0 + Jetpack Compose, compileSdk 35
- GitHub Actions: birim testleri + `assembleDebug` APK üretimi

### Aşama 2 — Çekirdek Mantık ✅
- Hafıza servisi (arama, düzenleme, silme, çelişki, birleştirme)
- Çoklu sağlayıcı LLM katmanı (Yerel Beyin, OpenAI, Ollama)
- Ajan sistemi ve orkestratör
- Görev yöneticisi
- Güvenlik merkezi (onay, denetim, şifreleme)

### Aşama 3 — Compose Arayüzü 🚧
- Sohbet ekranı (mesaj listesi, giriş çubuğu, sesli sohbet düğmesi)
- Ayarlar ekranı (tema, sağlayıcı, tarz, modlar)
- Ajanlar ekranı (görev atama, sonuç görüntüleme)
- Görevler ekranı (ekle, çalıştır, duraklat, devam, iptal)
- Hafıza ekranı (arama, ekleme, silme)

### Aşama 4 — Ses ve Dosya 📋
Sesli sohbet, konuşmayı yazıya çevirme (STT), yazıyı sese çevirme (TTS), dosya ekleme ve analizi.

### Aşama 5 — Geliştirme Merkezleri 📋
Yazılım ve oyun geliştirme merkezleri, Git/GitHub entegrasyonu, APK üretimi, yedekleme, geri alma.

### Aşama 6 — Telefon Dijital İkizi 📋
Cihaz analizi, dosya yöneticisi, bildirim yönetimi, otomasyon (izinli).

### Aşama 7 — Çoklu Cihaz 📋
Web kontrol paneli, masaüstü istemcisi, Android TV, kablosuz kumanda, senkronizasyon.

### Aşama 8 — 3D Futbol Simülasyonu 📋
11v11 maç, takım seçimi, kaleci YZ, zorluk seviyeleri, turnuvalar, telefon kumandası.

## CI/CD (GitHub Actions)

`.github/workflows/android.yml`:

- `push`/`pull_request` → `main`
- JDK 17, Gradle 8.9
- `:core:test` birim testleri
- `:app:assembleDebug` APK üretimi
- APK yapılandırması olarak yüklenir

## Sürüm Yönetimi

- `versionCode = 1`, `versionName = "0.1.0"` (ilk sürüm)
- Her aşama sonunda sürüm artırılır ve etiketlenir.
