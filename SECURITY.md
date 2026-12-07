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

API anahtarları kaynak kodunda yer almaz. Kullanıcı bunları Ayarlar ekranından girer; anahtarlar `SecurityManager` şifrelemesiyle yerel olarak saklanır.

## İnternet Erişimi

Yerel Beyin tamamen çevrimdışı çalışır. OpenAI/Ollama gibi ağ sağlayıcıları yalnızca kullanıcı bunları seçtiğinde ve yapılandırdığında kullanılır.
