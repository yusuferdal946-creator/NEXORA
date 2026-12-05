# NEXORA — Test Stratejisi

## Yaklaşım

Testler geliştirmeyle birlikte yürütülür. Çekirdek mantık saf Kotlin/JVM olduğu için JVM üzerinde hızlı birim testleriyle doğrulanır.

## Test Katmanları

### 1. Birim Testleri (JVM)
`core/src/test/kotlin` altında JUnit 4 ile.

| Modül | Kapsam |
|---|---|
| `MemoryTest` | ekleme, arama, güncelleme, silme, birleştirme, çelişki tespiti |
| `LlmEngineTest` | sağlayıcı ayrımı, hafıza bağlamı/gizlilik, anlaşılır hata mesajları |
| `IntentRouterTest`, `ActionDispatcherTest` | niyet ayrıştırma, onay akışı, görev/proje/hafıza/yedek/komut |
| `ChatTemplateTest`, `CommandRunnerTest` | model istem şablonu, komut güvenlik sınırı |
| `SecurityTest` | onay akışı, AES-GCM şifreleme turu, acil durdurma |
| `JsonUtilTest` | JSON içerik çıkarma, kaçış/kaçış çözme |

Çalıştırma: `./gradlew :core:test`

### 2. Entegrasyon Testleri (Android)
- `androidTest` (instrumented) henüz eklenmedi; ViewModel + Repository + Storage akışını kapsayacak şekilde aşama 3'te eklenecek.
- `ConversationRepository` ve `FileMemoryStore` kalıcılık testleri.

### 3. Güvenlik Testleri
- Şifreleme turu (şifrele → çöz → orijinal)
- Onay akışı (istek → onaylama/reddetme)
- Acil durdurma davranışı

### 4. CI Entegrasyonu
GitHub Actions, `main` dalına her gönderimde `:core:test` çalıştırır. Başarısız testler derlemeyi durdurur.

## Kapsam Notları

- UI testleri (Compose) henüz eklenmedi; ekranlar manuel önizleme ile doğrulanır.
- Ağ sağlayıcıları (OpenAI/Ollama) CI'da çağrılmaz; adaptörlerin yanıt ayrıştırması `JsonUtilTest` ile test edilir.

## Doğrulama Akışı

1. `./gradlew :core:test` — çekirdek birim testleri
2. `./gradlew :app:assembleDebug` — APK derlemesi
3. Cihaz/emülatörde manuel önizleme (sohbet, ayarlar, ajanlar, görevler, hafıza)
