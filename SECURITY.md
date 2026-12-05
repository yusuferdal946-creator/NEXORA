# NEXORA — Güvenlik

## İlkeler

- Kullanıcı verileri izinsiz hiçbir yere gönderilmez.
- Gizli API anahtarları kaynak koduna yazılmaz; kullanıcı ayarlarında saklanır.
- İzinsiz sistem erişimi veya gizli kontrol mekanizması oluşturulmaz.
- İnternet erişimi kullanıcı kontrolündedir.

## Merkezi İzin Sistemi

`SecurityManager` tüm kritik işlemleri yönetir. Her eylem bir `RiskLevel` taşır:

| Seviye | Örnek |
|---|---|
| DÜŞÜK | sohbet, hafıza arama |
| ORTA | hafıza düzenleme |
| YÜKSEK | dosya silme, veri dışa aktarma |
| KRİTİK | sistem ayarı değiştirme, yedekten geri yükleme |

Yüksek/kritik riskli işlemler `ApprovalRequest` ile kullanıcı onayı ister.

## Denetim Kaydı

Tüm kritik işlemler `AuditEntry` (zaman, eylem, ayrıntı, risk) olarak kaydedilir ve `SecurityManager.log()` ile görüntülenebilir.

## Acil Durdurma

`SecurityManager.emergencyStop()` tüm yüksek riskli işlemleri durdurur ve denetim kaydına işler.

## Şifreleme

- **Algoritma**: AES-GCM (128-bit etiket) + PBKDF2 (120.000 iterasyon, SHA-256).
- **Kullanım**: API anahtarları ve hassas veriler şifrelenerek saklanır.
- **Çıktı biçimi**: `salt + iv + ciphertext` (Base64).

## API Anahtarı Saklama

Anahtar Ayarlar ekranından girilir, ekranda maskelenir ve **Android Keystore** (AES-256-GCM, anahtar cihazdan çıkmaz)
ile şifrelenerek ayrı bir depoda saklanır; ayar JSON'una **yazılmaz**. Eski sürümdeki düz metin anahtar ilk açılışta
kayıpsız taşınır. Keystore kullanılamazsa düz metne geri dönülmez, anahtar saklanmaz ve kullanıcı uyarılır.
Anahtar HTTPS olmayan uç noktaya gönderilmez; hata mesajlarından silinir (`[gizli]`). `allowBackup=false`.

## Komut Çalıştırma (CommandRunner)

- Çalıştırıcının KENDİ kuralı: `userConfirmed=true` olmadan hiçbir komut çalışmaz. Sohbette her komut önce onay kartı gösterir
  (`SecurityManager` onay kaydı + denetim günlüğü).
- İzin listesi yalnızca Android'de bulunması beklenen temel komutlardır (ls, cat, echo, pwd, mkdir, touch, cp, mv, rm, find, grep,
  head, tail, wc, sort). python/node/git/gradle/kotlinc gibi yorumlayıcı ve geliştirme araçları listede YOKTUR.
  Listedeki komut cihazda yoksa çıkış kodu 127 ve "bu cihazda bulunamadı" mesajı döner.
- İzinli çalışma dizini tanımlı değilse komut çalışmaz; yalnızca çalışma alanı içinde çalışır.
- Mutlak yol, `..`, `~`, çalışma alanı dışına çözülen sembolik bağlantılar reddedilir.
- `.env`, `*.pem`, `*.key`, `*.jks`, `id_rsa*`, `shared_prefs` gibi hassas dosyalara erişim reddedilir.
- `-exec`, `-delete`, `--to-command` gibi başka program çalıştırabilen argümanlar reddedilir; kabuk yoktur (|, ;, &&, > desteklenmez).
- Zaman aşımı (varsayılan 30 sn, en çok 120 sn) ve çıktı sınırı (200 KB; fazlası okunup atılır) vardır.
- Gerçek çıkış kodu, stdout ve stderr kullanıcıya olduğu gibi gösterilir.
- Sınır: bu uygulama düzeyinde bir kısıtlamadır; asıl izolasyonu Android uygulama sandbox'ı sağlar.

## Hafıza Gizliliği

Hafıza kayıtları yalnızca cihazdaki yerel modele verilir. OpenAI/Ollama'ya gönderim varsayılan olarak KAPALIDIR;
Ayarlar → "Hafıza ve Gizlilik" altında açıkça etkinleştirilmelidir. Hafıza kapalıysa ne kayıt ne kullanım yapılır.

## İzinler

Yalnızca `INTERNET` istenir. `usesCleartextTraffic=true` yalnızca LAN üzerindeki Ollama (http) içindir.

## İnternet Erişimi

Yerel Beyin gerçek bir dil modeli değildir; önce cihazdaki varsayılan Ollama adresini (localhost:11434) dener, yoksa basit kural tabanlı yanıt verir. OpenAI/Ollama sağlayıcıları yalnızca Ayarlar'dan seçildiğinde kullanılır.
