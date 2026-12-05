# NEXORA — Mimari

## Genel Bakış

Sistem, paylaşılan bir **çekirdek mantık** etrafında inşa edilir. Çekirdek saf Kotlin/JVM'dir; bu sayede aynı kod Android, web, masaüstü ve Android TV istemcilerinde kullanılabilir.

```
+------------------------------------------------------------+
|  app (Android, Kotlin + Jetpack Compose)                   |
|  - MainActivity, AppNavigation (çekmece menü)              |
|  - Ekranlar: Sohbet, Ayarlar, Ajanlar, Görevler, Hafıza   |
|  - ViewModel'ler, AppContainer (DI)                        |
+----------------------------+-------------------------------+
                             | bağımlılık
+----------------------------v-------------------------------+
|  core (paylaşılan, saf Kotlin/JVM)                         |
|  - chat: ChatMessage, Conversation, Summarizer, Folder     |
|  - memory: MemoryService, MemoryStore, LessonsStore        |
|  - llm: LlmProvider, ChatTemplate, OpenAIAdapter, OllamaAdapter,    |
|         Critique                                            |
|  - agents: AgentRegistry, Orchestrator                     |
|  - tasks: TaskManager, Task, Scheduler                     |
|  - projects: ProjectManager, Project                       |
|  - automation: AutomationManager, Automation               |
|  - data: TransferService (dışa/içe aktarma)                |
|  - security: SecurityManager, BackupService, Audit         |
|  - settings: AppSettings                                   |
+------------------------------------------------------------+
```

## Veri Akışı

1. Kullanıcı mesajı `ChatViewModel.send()` ile gönderilir.
2. Mesaj `Conversation`'a eklenir ve `ConversationRepository` ile kalıcılaştırılır.
3. `LlmEngine.generate()` seçili sağlayıcıyı çağırır (Yerel Beyin / OpenAI / Ollama).
4. Yerel Beyin, ilgili hafıza kayıtlarını `MemoryService.search()` ile bağlama enjekte eder.
5. Yanıt konuşmaya eklenir; "hatırla" niyeti tespit edilirse bilgi hafızaya yazılır.
6. Ajanlar ve görevler aynı `LlmEngine` üzerinden çalışır.

## LLM Katmanı (Çoklu Sağlayıcı)

`LlmProvider` arayüzü tüm sağlayıcıları soyutlar:

| Sağlayıcı | Kimlik | Çevrimdışı | Açıklama |
|---|---|---|---|
| Yerel Beyin | `local` | ✅ | Niyet algılama + hafıza entegrasyonlu yanıtlar |
| OpenAI-uyumlu | `openai` | ❌ | OpenAI/Azure ve uyumlu API'ler |
| Ollama | `ollama` | ✅ | Yerel model sunucusu |

Kullanıcı ayarlardan sağlayıcı seçer. API anahtarları kaynak kodunda değil, kullanıcı ayarlarında saklanır.

## Hafıza Mimarisi

- **Kısa vadeli**: her konuşmanın mesaj listesi (`Conversation.messages`).
- **Uzun vadeli**: `MemoryRecord` (içerik, kategori, kaynak, zaman, güven, önem, etiketler).
- **Kalıcılık**: `MemoryStore` arayüzü → `FileMemoryStore` (JSON) Android'de, `InMemoryMemoryStore` testlerde.
- **İşlevler**: ekleme, arama, düzenleme, silme, çelişki tespiti, birleştirme.
- **Hata hafızası**: `LessonsStore` önceki hataları ve dersleri saklar; benzer hatalar tekrar ettiğinde hatırlatır.

## Ajan Sistemi

`AgentRegistry` 12 uzman ajan tanımlar. `Orchestrator` görevleri ajanlara dağıtır, sonuçları karşılaştırır ve bir ajanın diğerinin çalışmasını incelemesini sağlar. Her ajan gerçek üretimi `LlmEngine` üzerinden yapar.

## Güvenlik Mimarisi

- **Merkezi izin sistemi**: her eylem bir `RiskLevel` taşır.
- **Onay kapıları**: yüksek riskli işlemler önce kullanıcı onayı ister.
- **Denetim kaydı**: tüm kritik işlemler `AuditEntry` olarak kaydedilir.
- **Acil durdurma**: `SecurityManager.emergencyStop()`.
- **Şifreleme**: AES-GCM + PBKDF2 ile API anahtarı ve hassas veri koruması.
- **Şifreli yedekleme**: `BackupService` kullanıcı verilerini AES-GCM ile şifreler ve geri yükler.

## Ek Sistemler

- **Projeler**: `ProjectManager` uzun süreli projeleri durum ve ilerleme ile izler; "kaldığı yerden devam" için son durumu saklar.
- **Zamanlanmış görevler**: `Scheduler` vadesi gelen görevleri tespit eder.
- **Otomasyonlar**: `AutomationManager` kullanıcı tanımlı otomasyonları yönetir (yalnızca kullanıcının açıkça tanımladıkları çalışır).
- **Veri aktarımı**: `TransferService` hafıza ve sohbetleri tek JSON paketi olarak dışa/içe aktarır.
- **Öz eleştiri**: `Critique` üretilen yanıtları kural tabanlı değerlendirir.
- **Cihaz sağlığı**: `DeviceHealth` Android'in izin verdiği zararsız sistem bilgilerini toplar.

## Teknoloji Gerekçeleri

| Tercih | Gerekçe |
|---|---|
| Kotlin + Jetpack Compose | Modern Android UI, tek kod tabanı, performans |
| Saf Kotlin/JVM çekirdek | Çoklu platform paylaşımı, JVM'de test edilebilirlik |
| kotlinx.serialization | Hafif, çoklu platform JSON serileştirme |
| kotlinx.coroutines | Süspansiyonlu görev/ajan yürütme |
| Gradle + sürüm kataloğu | Standart, tekrarlanabilir derleme |
| GitHub Actions | Otomatik test + APK üretimi |

## Android Yol Haritası

İlk sürüm tek modüllü bir Android uygulamasıdır. İleride `app` (telefon), `tv` (Android TV), `desktop` (masaüstü) ve `web` istemcileri aynı `core` modülüne bağlanacaktır.


## Güncel akış (tek sohbet ekranı)
Kullanıcı mesajı → `ActionDispatcher.route` (kural tabanlı `IntentRouter`) →
 - tanınan komut: mevcut sistem (görev/proje/hafıza/otomasyon/güvenlik/yedek/çalışma alanı/komut/yerel model) çalışır,
   riskli işlemler onay ister, sonuç aynı sohbette **uygulama mesajı** olarak görünür;
 - tanınmayan: `LlmEngine.generate` → seçili sağlayıcı (yerel model | OpenAI uyumlu API | ağdaki Ollama).
Yerel model: app modülünde `LocalModelManager` (MediaPipe LLM Inference, CPU) → `LocalModelProvider`.
