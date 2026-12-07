# Diğer AI sistemlerinden araştırma ve NEXORA'ya uyarlama

Bu belge, Aralık 2026 itibarıyla incelenen resmi ürün belgelerinden çıkarılan mimari fikirleri ve NEXORA için uygulanabilir uyarlamaları özetler. Ürünlerin ücretli/kapalı altyapıları doğrudan NEXORA'ya kopyalanamaz; yalnızca tasarım ilkeleri alınır.

## 1. Codex Cloud / Agents API

Resmi belgelerde bulut görevlerinin izole çalışma alanlarında yürütülmesi, görevlerin cihazlar arasında sürdürülmesi, komut çalıştırma, dosya düzenleme, test ve çıktı üretme akışları anlatılıyor. Agents API; oturum yönetimi, orkestrasyon, bağlam sıkıştırma ve kurtarma gibi altyapıların servis tarafından yönetilebildiğini belirtiyor.

**NEXORA'ya uyarlama:** kalıcı görev kimliği, görev durumu, görev başına izole çalışma alanı, test raporu, değişiklik özeti ve kullanıcı onaylı dışa aktarma. Bunlar için ayrı bulut servisi veya kendi sunucumuz gerekir; yalnızca Android APK'sına eklemek yeterli değildir.

Kaynaklar:
- https://learn.chatgpt.com/docs/environments/cloud-environments
- https://developers.openai.com/api/docs/guides/agents-api/overview

## 2. Claude Code: Skills, subagents, hooks ve checkpoints

Claude belgeleri tekrarlanan iş akışları için skills, bağımsız görevler için ayrı bağlamlı subagents, belirli olaylarda otomatik çalışan hooks, izin kuralları ve dosya değişikliklerini geri alabilen checkpoints yaklaşımını anlatıyor. Ayrıca izinleri tamamen kapatmak yerine izin listesi, denetim ve sandbox sınırları öneriliyor.

**NEXORA'ya uyarlama:** araç tarifleri (skills), sınırlı görev uzmanları (subagents), işlem öncesi/sonrası doğrulama (hooks), işlem günlüğü, değişiklik önizlemesi, geri alma noktaları ve her araç için allow/ask/deny politikası. Uzman ajanlar arka planda çalışabilir; kullanıcı arayüzünde tek NEXORA asistanı kalır.

Kaynaklar:
- https://support.claude.com/en/articles/14554000-claude-code-power-user-tips
- https://claude.com/resources/articles/how-to-configure-hooks
- https://code.claude.com/docs/en/how-claude-code-works

## 3. Google Gemini API ve Gemini Enterprise Agent Platform

Google'ın güncel Gemini API belgeleri Interactions API'yi yeni model/ajan etkileşimleri için öne çıkarıyor ve Gemini 3.8 Flash gibi güncel modelleri listeliyor. Agent Platform belgeleri ayrıca kalıcı oturumlar arası hafıza, sandbox içinde kod çalıştırma, ajan ve araç kayıt defteri, merkezi politika uygulama, kimlik, güvenlik taraması, değerlendirme ve izlenebilirlik özelliklerini açıklıyor.

**NEXORA'ya uyarlama:** yapılandırılmış hafıza, izinli araç kataloğu, araç çağrısı denetimi, sandbox, test senaryoları, kalite ölçümü ve işlem izleri. Android uygulaması tek başına kurumsal Agent Platform'un yerini tutmaz; bu fikirlerin yerel ve küçük ölçekli karşılıkları tasarlanabilir.

Kaynaklar:
- https://aistudio.google.com/docs
- https://docs.cloud.google.com/gemini-enterprise-agent-platform/overview

## 4. Android platform kısıtları

Android'in resmi belgeleri AccessibilityService'in öncelikle engelli kullanıcıların cihaz etkileşimini desteklemek için tasarlandığını ve genel amaçlı otomasyon için sıradan bir arayüz olmadığını vurgular.

**NEXORA'ya uyarlama:** cihaz işlemleri için önce resmi Android intent/API'leri, en az izin, işlem öncesi kullanıcı onayı ve görünür işlem kaydı. Ekran okuma/tıklama gibi erişilebilirlik özellikleri yalnızca gerçekten erişilebilirlik amacı varsa ve açık kullanıcı kontrolüyle ele alınmalıdır.

Kaynak:
- https://developer.android.com/guide/topics/ui/accessibility/service

## Araştırmadan seçilen yeni hedefler

1. Görev kontrol merkezi ve kalıcı görev kimlikleri.
2. Araç kataloğu ve beceri tanımları.
3. Araç başına izin politikası: izin ver / kullanıcıya sor / engelle.
4. Her önemli işlem için denetim izi.
5. Kod değişikliği önizlemesi ve geri alma noktaları.
6. Görev sonunda otomatik test ve sonuç doğrulama.
7. Güvenli sandbox ve ağ/komut sınırları.
8. Bağlam sıkıştırma ve oturumlar arası devamlılık.
9. Kalıcı görev ve hata kurtarma mekanizması.
10. Tek arayüz arkasında paralel uzman ajan orkestrasyonu.
11. Model/sağlayıcı bağımsız araç protokolü (MCP benzeri adaptör katmanı).
12. Ajan kalitesini ölçen tekrarlanabilir değerlendirme testleri.

Bu maddeler hedef mimaridir; yalnızca bu araştırma dosyasına yazılmaları uygulamaya eklenmiş oldukları anlamına gelmez.
