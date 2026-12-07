# NEXORA özellik durumu ve 201–260 hedefleri

Bu dosya, kaynakta bulunan gerçek işlevlerle yol haritasındaki hedefleri ayırır. **Hedef olarak yazılmış bir madde, uygulamada çalışıyor anlamına gelmez.**

## Bu ZIP'te kaynak kodda bulunan işlevler

| Alan | Durum | Kanıt / not |
|---|---|---|
| Tek sohbet ekranı | Kısmi | Compose sohbet ekranı var; gelişmiş ChatGPT düzeyi arayüz değil |
| OpenAI | Var | Chat Completions sağlayıcısı, anahtar Keystore'da |
| Google Gemini | Kaynak eklendi, test kaynağı yazıldı | `GeminiProvider`; anahtar Keystore'da, gerçek API anahtarıyla cihaz/CI entegrasyonu henüz doğrulanmadı |
| Ollama | Var | `/api/chat`; ağ adresi ve model ayarlanabilir |
| Sağlayıcı fallback | Kaynakta var | Ayarlanan sağlayıcıdan başlayarak OpenAI/Gemini/Ollama → çevrimdışı; gerçek ağ testi bekliyor |
| Harici API gizliliği | Var | Varsayılan yalnızca sistem talimatı + son kullanıcı mesajı |
| Kalıcı sohbet | Var | Son 50 mesaj SharedPreferences'ta |
| Tercih/proje hafızası | Temel | SharedPreferences ve JSON tabanlı |
| Hafıza özeti | Temel | Anahtar kelime sıklığı özeti; semantik/vektör hafıza değil |
| Sohbet temizleme | Yeni eklendi | Tercih ve proje hafızasını koruyarak sohbet mesajlarını siler |
| Sohbet dışa aktarma | Yeni eklendi | Android paylaşım menüsüyle metin olarak |
| Sesli giriş | Yeni eklendi | Android sistem konuşma tanıma arayüzü; cihaz servisinin bulunmasına bağlı |
| Metin dosyası ekleme | Yeni eklendi | TXT/Markdown/JSON, 100.000 karaktere kadar |
| Görev planlama | Temel | Niyet sınıflandırması ve görev adımları; gerçek araç orkestrasyonu değil |
| Görev geçmişi / denetim izi | Yerel temel sürüm | Görev başlangıcı, planı, adımları ve bitişi en fazla 100 olay olarak kalıcı kaydedilir; dış araç işlemlerini denetlemez |
| İlgili hafıza bağlamı | Yerel temel sürüm | Son 50 sohbet mesajında kelime eşleşmesiyle ilgili parçalar bulunur; yalnızca harici hafıza paylaşımı açıkken modele eklenir |
| Prompt-injection dayanıklılığı | Temel yönerge | Dosya/hafıza metinlerini veri sayma ve etkili eylem için onay gerektirme sistem yönergesi eklendi; tek başına güvenlik garantisi değildir |
| API anahtarı saklama | Var | Android Keystore + AES/GCM |
| Birim testleri | Kaynakta var | Bu ortamda çalıştırılamadı |
| GitHub Actions APK | İş akışı eklendi | Gerçek başarı yalnızca Actions sonucu görüldüğünde doğrulanır |

## Bu güncellemede gerçekten eklenenler

- Görev olay günlüğü: görev başlangıcı, plan, adım başlangıcı/bitişi ve sonuç kaydı; en fazla 100 olay saklanır.
- Görev geçmişi ekranı: son 30 olay tek sohbet arayüzünden görüntülenebilir.
- Yerel hafıza eşleştirmesi: son sohbet mesajlarından anahtar kelime tabanlı ilgili bağlam çıkarılır.
- Gizlilik sınırı: ilgili hafıza bağlamı harici modele yalnızca mevcut hafıza paylaşım izni açıksa eklenir.
- Sistem yönergesine dosya/hafıza içeriğini talimat değil veri olarak ele alma, işlem/test yapılmadıysa yapılmış gibi söylememe ve etkili eylem öncesi onay gereksinimi eklendi.
- Bu değişiklikler temel seviyededir; gelişmiş vektör arama, gerçek izin motoru ve araç sandbox'ı değildir.

## 201–260 arası genişletilmiş hedefler

### 201–225: ajan ve yazılım geliştirme

201. Akıllı model yönlendirme ve görev türüne göre sağlayıcı seçimi. 202. Birden fazla modelin yanıtlarını karşılaştırma. 203. Yanıt kalite kontrolü ve ikinci değerlendirme. 204. Paralel uzman alt ajanlar. 205. Kalıcı arka plan görevleri. 206. Kod değişikliği diff önizlemesi. 207. Geri alma/checkpoint. 208. Güvenli terminal komutları. 209. Kod/uygulama önizleme ortamı. 210. API test laboratuvarı. 211. Tekrarlanabilir beceri/skill sistemi. 212. MCP araç entegrasyonu. 213. Araç kataloğu. 214. Plan ve işlem onayları. 215. Denetim günlüğü. 216. Bilgi grafiği. 217. Uzun bağlam sıkıştırma. 218. Sesli görev yönetimi. 219. Ekran/görsel anlama. 220. Belge üretimi. 221. Kod kalite analizi. 222. Otomatik test döngüsü. 223. Zamanlayıcı. 224. Kişisel bilgi grafiği. 225. Öz değerlendirme.

### 226–240: çok modlu ve doğrulama

226. Görsel anlama. 227. Video analizi. 228. Ses analizi. 229. Derin araştırma. 230. Akademik araştırma modu. 231. Model karşılaştırma. 232. Model hakemliği. 233. Kod tabanı haritası. 234. Görsel kod düzenleme. 235. Checkpoint/geri alma. 236. Akıllı dosya arşivi. 237. Kaynak doğrulama. 238. Kişisel iş akışları. 239. Görev kurtarma. 240. Sonuç doğrulama.

### 241–255: bulut, güvenlik ve sürekli çalışma

241. Kalıcı bulut görevleri. 242. Cihazlar arası devamlılık. 243. Kullanıcı onaylı görsel arayüz etkileşimi. 244. Akıllı işlem onayları. 245. Prompt injection savunması. 246. Sandbox içinde kod çalıştırma. 247. Otomatik güvenlik denetimleri. 248. Maliyet ve token kontrolü. 249. Olay tetiklemeli görevler. 250. Proje izleme. 251. Anlamsal bağlam indeksi. 252. Otomatik kod inceleme. 253. Ajan işlem denetçisi. 254. İş akışı senkronizasyonu. 255. Hata kurtarma.

### 256–260: NEXORA'ya özgü

256. Yaşayan bilgi ağı. 257. NEXORA görev merkezi. 258. Model bağımsızlığı. 259. Gerçeklik/sonuç doğrulama. 260. Kullanıcı onaylı geri bildirimle kişisel gelişim motoru.

Bu 60 madde mevcut ZIP'te tamamlanmış değildir. Bunlar mimari hedeflerdir ve bağımlılıklarına göre aşamalı geliştirilecektir. Uygulama üretme ve oyun üretme modülleri kapsam dışıdır. Kullanıcı arayüzünde tek asistan ve tek sohbet kimliği korunacaktır.

## Uygulama önceliği

1. Derleme ve test altyapısını CI üzerinde yeşile çevirmek.
2. Sağlayıcı bağlantılarını gerçek cihazda doğrulamak.
3. Sohbet arayüzü, hafıza ve dosya/voice akışını sağlamlaştırmak.
4. Görev merkezi, izin politikaları, işlem günlüğü ve sonuç doğrulamayı eklemek.
5. Web araştırması ve belge/PDF işleme altyapısını eklemek.
6. Kod çalışma alanı, sandbox, MCP ve uzman ajan orkestrasyonunu tasarlamak.
7. Bulut devamlılığı, cihazlar arası senkronizasyon ve çok modlu özellikleri eklemek.
8. Her aşamada test ve güvenlik incelemesi yapmak.

## Bu teslim paketindeki NEXORA ana proje düzeltmeleri

- Gemini sağlayıcısı ayrı ARVON örnek projesinden `dev.zeka.app` paket yapısına uyarlandı.
- Gemini API anahtarı Android Keystore'a kaydedilir; Ayarlar ekranında Gemini sağlayıcısı seçilebilir.
- Fallback sırası seçilen sağlayıcıya göre ayarlanır; Gemini ve OpenAI'ye konuşma geçmişi varsayılan olarak gönderilmez.
- Compose Material icon import'ları düzeltildi.
- Metin dosyası okuma sınırı güvenli ve kaynak kapatan bir okuyucuya dönüştürüldü.
- Gemini HTTP istek/yanıtı için birim test kaynağı eklendi.

## Derleme doğrulaması

Bu teslimde statik kaynak düzenlemesi yapılmıştır. Bu çalışma ortamında Android SDK ve Gradle komutları çalıştırılamadığı için Kotlin derlemesi, birim testleri ve APK üretimi doğrulanmış değildir. `.github/workflows/android.yml` GitHub Actions üzerinde Gradle wrapper üretip testleri ve debug APK derlemesini çalıştıracak şekilde kullanılmalıdır.
