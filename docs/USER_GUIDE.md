# Kullanıcı kılavuzu

## Uygulamayı açma

Servisler başlatıldıktan sonra tarayıcıda [localhost:5173](http://localhost:5173) adresine gidin. Kurulum ve servis adresleri [README](../README.md) dosyasında yer alır.

## Genel Bakış

**Genel Bakış**, toplam aktarım sayısını, işlenen kayıtları ve başarılı ve hatalı kayıt sayaçlarını gösterir. **Kayıt dağılımı** grafiğinde başarılı, hatalı ve mükerrer kayıtlar ayrı gösterilir. **Aktarım hacmi** grafiğinde son 7 veya 14 günü seçebilirsiniz. **Son aktarımlar** bölümünden bir dosyanın ayrıntılarına geçebilirsiniz.

## CSV dosyası yükleme

1. Sol menüden **Yeni Aktarım** ekranını açın.
2. Dosyayı yükleme alanına sürükleyin veya **Dosya seç** düğmesini kullanın. Birden fazla CSV seçebilirsiniz.
3. **Yüklemeyi başlat** düğmesine basın. Geçersiz dosyalarda gerekçe, ilgili dosya satırında görünür.
4. Yükleme tamamlanınca dosya satırından durum ve sayaçları izleyin veya **Ayrıntılar** bağlantısını açın.

Dosya gönderimi ve kayıt işleme ayrı aşamalardır. Dosyanın gönderilmiş olması müşteri kayıtlarının tamamlandığı anlamına gelmez.

## CSV dosya formatı

Dosya uzantısı `.csv`, kodlama UTF-8, ayırıcı virgül olmalıdır. İlk satırda aşağıdaki sekiz başlık bu sırayla bulunmalıdır. Dosya başına sınır 256 MB'dir.

```csv
Customer ID,First Name,Last Name,National ID,Email,Phone,Birth Date,Created Date
```

| Alan | Beklenen değer |
| --- | --- |
| `Customer ID` | Benzersiz müşteri numarası |
| `First Name`, `Last Name` | Müşterinin adı ve soyadı |
| `National ID` | Kontrol basamakları geçerli, 11 haneli kimlik numarası |
| `Email` | Geçerli e-posta biçimi |
| `Phone` | Geçerli telefon numarası |
| `Birth Date` | `yyyy-MM-dd` biçiminde, gelecekte olmayan tarih |
| `Created Date` | ISO 8601 zaman damgası. Örnek `2025-01-01T09:00:00Z` |

[Örnek CSV dosyasını](../examples/customers-10000.csv) biçim referansı olarak kullanabilirsiniz. Excel dosyayı tek sütunda gösteriyorsa **Veri → Metinden/CSV’den** seçeneğiyle açın ve ayırıcı olarak **virgül** seçin.

## Aktarım geçmişi

**Aktarım Geçmişi** ekranında daha önce yüklenen dosyaları, yüklenme tarihlerini ve işlem durumlarını görebilirsiniz. Dosya adı veya işlem kimliğiyle arama yapabilir, durum ve tarih aralığına göre filtreleyebilirsiniz. Dosya adına veya ayrıntı simgesine tıklayarak işlem ekranını açın.

## İşlem durumları ve ilerleme

| Durum | Anlamı |
| --- | --- |
| Beklemede | Dosya kabul edildi ve işlem sırasını bekliyor. |
| İşleniyor | Uygulama satırları sayıyor veya işliyor. |
| Tamamlandı | Tüm satırlar başarıyla aktarıldı. |
| Kısmen tamamlandı | En az bir müşteri kaydedildi. Hatalı veya mükerrer satırlar da var. |
| Başarısız | İş tamamlanamadı veya yeni müşteri kaydedilemedi. Varsa daha önce kaydedilen gruplar ekranda kalabilir. |

**İşlem ayrıntıları** ekranı toplam, işlenen, başarılı, hatalı ve mükerrer kayıt sayaçlarını gösterir. Aktif işin bilgileri otomatik yenilenir. Toplam kayıt sayısı belirlenene kadar kesin yüzde görünmeyebilir. Destek ekibi isterse **Referansı kopyala** düğmesiyle işlem referansını paylaşabilirsiniz.

## Başarılı müşteri kayıtları

Bir aktarıma ait kayıtlar için işlem ayrıntılarındaki **Müşteriler** sekmesini açın. Tüm aktarım dosyalarından kaydedilen müşteriler için sol menüdeki **Müşteriler** ekranını kullanın.

## Hatalı ve mükerrer kayıtlar

İşlem ayrıntılarında **Hatalı kayıtlar** sekmesini açın. Listede satır numarası, varsa müşteri numarası, hata türü ve açıklama bulunur. Mükerrerlik, müşteri numarası veya kimlik numarasının daha önce kabul edilmiş bir kayıtla çakıştığını gösterir.

## CSV raporlarını indirme

İşlem ayrıntılarında **Müşteriler → CSV indir** ile kaydedilen müşterileri, **Hatalı kayıtlar → CSV indir** ile hatalı ve mükerrer satırları indirebilirsiniz. Tam sonuç için işin son duruma gelmesini bekleyin.

## Sık karşılaşılan sorunlar

| Sorun | Çözüm |
| --- | --- |
| Dosya biçimi geçersiz | İlk satırın sekiz başlığını ve sırasını örnekle karşılaştırın. Virgül ayırıcı ve UTF-8 kullanın. |
| Dosya yüklenemiyor | Dosyanın boş olmadığını, `.csv` uzantısını ve 256 MB sınırını kontrol edin. |
| İşleme yüzdesi görünmüyor | Dosya sayımı tamamlanana kadar bekleyin ve güncel durumu ayrıntılardan izleyin. |
| Aynı dosyayı yükledikten sonra yeni müşteri görünmüyor | Mevcut müşteri veya kimlik numarası tekrar eklenmez. Mükerrer satırları hata raporunda kontrol edin. |
| Excel raporu tek sütunda açıyor | Excel'in metinden CSV içe aktarma seçeneğini kullanıp virgül ayırıcıyı seçin. |
| Veriler alınamadı | **Tekrar dene** düğmesini kullanın. Sorun sürerse hizmetin çalıştığını yöneticinize doğrulatın. |
