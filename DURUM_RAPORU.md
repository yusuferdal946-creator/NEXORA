# NEXORA — Durum Raporu (2. tur)

## 0. Doğrulama durumu (ÖNEMLİ)
Bu çalışma ortamında Gradle, Kotlin derleyicisi, Android SDK, JDK araçları ve telefon **yoktu**; yalnızca web araştırması yapılabildi.
Bu yüzden:
- **Derleme çalıştırılmadı. Birim testleri çalıştırılmadı.** Aşağıdaki "testler" yazıldı ancak **hiç koşturulmadı**.
- Yerel modelin telefonda yüklendiği / yanıt ürettiği, **Infinix X6873 (Dimensity 8350)** üzerinde **doğrulanmadı**.
- Yapılan tek kontrol: kodun satır satır okunması, parantez dengesi ve `dev.zeka.*` import çözümleme betikleri, resmî doküman/model sayfası araştırması.
Gerçek sonuç için GitHub Actions çıktısına ve telefonda denemeye bakılmalıdır.

## 1. Gerçek yapay zekâ modeli
- **Teknoloji:** Google **MediaPipe LLM Inference API** (`com.google.mediapipe:tasks-genai:0.10.27`, resmî Android rehberinde belgeli), **CPU** arka ucu.
- **Nerede çalışır:** **Telefonun içinde** (işlemci + RAM). İnternet yalnızca modeli **bir kez indirmek** için gerekir; sonrasında çevrimdışı çalışır.
- **Model:** `litert-community/Qwen2.5-1.5B-Instruct` → `Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task` (int8, ~1,6 GB, Apache-2.0, erişim kısıtsız; model sayfasında doğrulandı).
  Gemma gibi başka `.task` modelleri adres girilerek/dosyadan içe aktarılarak kullanılabilir (şablon dosya adından seçilir: gemma → Gemma, diğerleri → ChatML).
- **Seçim gerekçesi:** 12 GB RAM'e rahat sığar (~2 GB çalışma belleği beklenir), Türkçe için 0,5B modellerden belirgin daha iyi. Bunlar tahmindir; ölçülmedi.
- **Donanım uyarısı:** Dimensity 8350 üzerinde çalıştığı/hızı **doğrulanmadı**. GPU/NPU kullanılmıyor (CPU seçildi; bu cihaz için GPU desteği doğrulanamadı). Android 16 ile uyum denenmedi.
- **Dikkat:** MediaPipe LLM Inference API Google tarafından "bakım modu"na alındı; yeni geliştirme LiteRT-LM'de. Çalışır durumda ama ileride LiteRT-LM'ye geçiş gerekebilir.
- **Model yönetimi (`LocalModelManager`):** HTTPS indirme (kaldığı yerden devam), depolama alanı kontrolü, `.task/.bin` dosyadan içe aktarma, silme, yükleme (arka plan, UI donmaz), bellek yetersizliği/yükleme/çıkarım hataları için anlaşılır Türkçe mesaj, model yoksa "modeli indir" yönlendirmesi. Model APK'ya gömülü **değil**.
- **Geçmiş + sistem istemi:** `ChatTemplate` ile modelin şablonuna çevrilir (son ~4500 karakter, eskiler kırpılır).
- **Hazır cevap / gerçek cevap ayrımı:** `LocalBrain` (hazır metin döndüren sahte beyin) **silindi**. Model hata verirse uydurma yanıt üretilmez. Her balonun üstünde kaynak etiketi vardır: *"NEXORA uygulama mesajı (yapay zekâ yanıtı değil)"* veya *"Yapay zekâ · yerel model / OpenAI / Ollama"*. Mesaj modelinde `fromApp` ve `provider` alanları var.
- **Bilinen sınırlar:** indirme için ön plan servisi yok (uygulama kapanırsa durur, devam ettirilebilir); yanıt akışı (streaming) yok, yanıt tek parça gelir; uzun sohbette bağlam kırpılır.

## 2. Sağlayıcılar ve ayarlar
- Üç sağlayıcı ayrı: **yerel model**, **OpenAI uyumlu API**, **ağdaki Ollama**. Her biri yalnızca kendi ayar alanlarını okur; ayarlar her çağrıda güncel okunur.
- Ollama artık `/api/chat` ile rol bilgili geçmiş/sistem istemi gönderir. **`localhost` telefonda telefonun kendisidir:** boş/loopback adres açık hata verir ("ağdaki bilgisayarın IP adresini yaz").
- OpenAI: uç nokta çözümleme, model adı, anahtar; anahtar HTTPS dışına gönderilmez; HTTP durum kodları anlaşılır mesaja çevrilir (401/404/429/5xx), ağ hataları (DNS, bağlantı, zaman aşımı, TLS) ayrı mesajlar.

## 3. Tek sohbet ekranı ve niyet yönlendirme
Ayrı ana ekran eklenmedi. `IntentRouter` (kural tabanlı, mesajın başına demirli, fiil+nesne ister) + `ActionDispatcher`. Tanınmayan her şey normal model sohbetidir.
Örnekler: `görev ekle: …`, `görevleri göster`, `görevi çalıştır`, `görev 2 iptal et`, `proje oluştur: X`, `X projesini başlat`, `X projesinin durumu`, `X projesinin ilerlemesi %60`,
`hatırla: …`, `ne hatırlıyorsun`, `unut: …`, `hepsini unut`, `otomasyon ekle: uygulama açılınca …`, `otomasyonları göster`, `güvenlik durumu`, `acil durdur`, `yedek al`, `yedekten geri yükle`,
`dosyaları listele`, `X dosyasını oku`, `X dosyası oluştur: …`, `kod yaz: …` (+ `kodu X olarak kaydet`), `çalıştır: ls -la`, `model durumu`, `modeli indir`.
Onay gerektirenler (sohbette Onayla/Reddet düğmesi veya "evet/hayır"): komut çalıştırma, dosya yazma, kod kaydetme, çok kayıtlı/tüm hafıza silme, otomasyon silme, model indirme/silme. Yedek ve geri yükleme parola ister (parola sohbete kaydedilmez, modele gitmez).
**Dürüstlük notları:** görevler yalnızca uygulama açıkken saklanır (bellekte); otomasyonlar **kaydedilir ama otomatik tetiklenmez** (bunu her cevapta belirtir); acil durdurma devam eden model yanıtını kesmez.

## 4. Hafıza
Hafıza kayıtları ilgili sohbetlerde sistem istemine eklenir (kelime kökü eşleşmesi + önem, en çok 5 kayıt). "unut/hepsini unut" desteklenir. Hafıza kapalıysa kayıt ve kullanım yok. **OpenAI/Ollama'ya hafıza gönderimi varsayılan KAPALI**, Ayarlar'da açıkça açılır. Yerel modelde kullanım serbesttir.

## 5. Komut çalıştırma ve güvenlik
Ayrıntı `SECURITY.md`. Özet: çalıştırıcı kendisi onaysız çalışmaz; yalnızca çalışma alanı; yorumlayıcılar (python/node/git/gradle…) listeden **çıkarıldı**; cihazda olmayan komut "bulunamadı" der; hassas dosya/yol çıkışı engelli; zaman aşımı + çıktı sınırı; gerçek hata gösterilir.
Sınır: uygulama düzeyi kısıtlama, tam sandbox değil.

## 6. API anahtarı
Android Keystore (AES-256-GCM) ile şifreli, JSON'a yazılmaz, maskeli, loglara/hatalara yazılmaz (`[gizli]`), HTTPS dışına gönderilmez, eski düz metin anahtar kayıpsız taşınır. Keystore çalışmazsa kaydedilmez ve uyarı verilir. **Cihazda denenmedi.**

## 7. Dosya ve ses
Dosya: yalnızca metin/kod (≤512 KB, ilk 10.000 karakter), ikili/PDF/Word/görsel için doğru bildirim; içerik **gönderilmeden** giriş kutusuna konur. **Görsel anlama yok** (modeller metin tabanlı; görseller metin gibi gönderilmez). Sesle yazma: sistemin konuşma tanıma ekranı (Türkçe); cihazda konuşma servisi yoksa sessizce çalışmaz — **doğrulanmadı**. **Sesli yanıt (TTS) yok.**

## 8. Gradle / CI
JDK 17, Gradle 8.9 (setup-gradle), SDK paketleri (platform 35/build-tools 35) garanti adımı, `:core:test`, `:app:assembleDebug` (test kırmızı olsa da çalışır), ayrı artifact'lar: `core-test-report` ve `nexora-debug-apk`. Wrapper jar'ı (ikili) depoda yok; CI Gradle'ı doğrudan kurar. APK yalnızca `arm64-v8a` (yerel kütüphane; x86 emülatörde yerel model çalışmaz). APK boyutu MediaPipe yerel kütüphanesi nedeniyle büyür (model hariç).

## 9. Testler (YAZILDI, ÇALIŞTIRILMADI)
Yeni/güncel: `IntentRouterTest`, `ActionDispatcherTest` (hafıza, görev, proje, onay, komut, yedek, acil durdurma), `LlmEngineTest` (sağlayıcı ayrımı, hafıza gizliliği, hata mesajları), `ChatTemplateTest`, `CommandRunnerTest` (Linux'ta `echo` ister), `MemoryRelevanceTest`, + önceki testler. `LocalBrainTest` sahte beyinle birlikte silindi.
Test **yazılmayan/yapılamayan:** gerçek model yükleme/yanıt, indirme, Keystore, OpenAI/Ollama canlı bağlantı, Android arayüzü, APK derlemesi.

## 10. Hâlâ tamamlanmayan / çalışmayan
- Cihazda hiçbir şey doğrulanmadı (model yükleme, hız, bellek, Keystore, sesle yazma).
- Otomasyonlar tetiklenmez; zamanlayıcı (`Scheduler`) sohbetten yönetilmiyor ve arka planda çalışmıyor; görevler kalıcı değil.
- Ajanlar (`Orchestrator`), cihaz sağlığı, klasörler/sabitleme/arşiv/özet için sohbet komutu yok; ilgili eski ekran dosyaları duruyor ama menüye bağlı değil (tek ekran kuralı).
- Görsel anlama, TTS, akışlı yanıt, indirme için ön plan servisi yok. Model GPU/NPU hızlandırması yok.
- `criticalMode` vb. yalnızca sistem istemine yansır; `Critique`/`Lessons` otomatik kullanılmıyor.
- Intent ayrıştırma katı kalıplıdır: farklı ifade ("bir görev eklesene") normal sohbete düşer.
- MediaPipe LLM API bakım modunda (LiteRT-LM'ye geçiş gelecekte gerekebilir).
