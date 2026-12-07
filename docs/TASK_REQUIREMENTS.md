# Teknik ödev gereksinimleri

Bu tablo, yüksek hacimli müşteri aktarımı ödevinin dosya yönetimi, veri işleme, işlem takibi, raporlama, teknik gereksinimler ve teslim kalemlerini mevcut kaynakla eşleştirir.

## Zorunlu özellikler

| Gereksinim | Projedeki çözüm | İlgili sınıf veya bileşen | Durum |
| --- | --- | --- | --- |
| CSV dosyası yükleme | Multipart yükleme, `.csv` uzantısı, boyut ve başlık kontrolü | `ImportController`, `FileValidator`, `CsvReader` | Uygulandı |
| Yüklenen dosyaların kayıt altına alınması | Dosya yükleme dizinine, adı, boyutu, tarihi ve durumu iş tablosuna yazılır | `FileStorageService`, `ImportJobService`, `V1__create_import_jobs.sql` | Uygulandı |
| Her dosya için benzersiz işlem numarası | Yüklemeye UUID atanır ve API yanıtında paylaşılır | `ImportJobService`, `ImportJob`, `ImportUploadResponse` | Uygulandı |
| Geçmişe dönük dosya listeleme | Sayfalı geçmiş, yeni yüklemeler önce | `ImportQueryService.getJobs`, `GET /api/imports` | Uygulandı |
| CSV kayıtlarının ve zorunlu alanların okunması | Sekiz başlık, veri satırı kolon sayısı ve zorunlu alan kontrolü | `CsvReader`, `CustomerItemReader`, `CustomerValidator` | Uygulandı |
| T.C. kimlik, e-posta, telefon ve tarih doğrulaması | Kimlik kontrol basamakları, e-posta biçimi, E.164 normalizasyonu ve tarih ayrıştırma | `NationalIdValidator`, `CustomerValidator` | Uygulandı |
| Mükerrer müşteri kontrolü | Grup içi kontrol ve dosyalar arasında geçerli PostgreSQL `UNIQUE` kısıtları | `CustomerItemWriter`, `CustomerBatchRepository`, `V2__create_customers.sql` | Uygulandı |
| Geçerli kayıtların toplu aktarımı | Spring Batch ve çok satırlı PostgreSQL ekleme sorgusu | `CustomerImportBatchConfig`, `CustomerItemWriter`, `CustomerBatchRepository` | Uygulandı |
| Hatalı kayıtların ayrı saklanması | Satır numarası, hata türü ve gerekçesi ayrı tabloya yazılır | `ImportErrorBatchRepository`, `V3__create_import_errors.sql` | Uygulandı |
| Toplam, işlenen, başarılı, hatalı ve mükerrer sayaçları | Toplam ön sayımda belirlenir, sonuç sayaçları her grupta güncellenir | `ImportJobLauncherService`, `ImportJobBatchRepository`, `ImportJobResponse` | Uygulandı |
| Dosya adı, yüklenme, başlangıç ve bitiş tarihleri | İş kaydında saklanır, ayrıntı uçlarında döndürülür | `ImportJob`, `ImportJobMapper` | Uygulandı |
| Beş işlem durumu ve ilerleme takibi | Beklemede, işleniyor ve üç son durum. İlerleme, sayaçlar üzerinden hesaplanır | `ImportJobStatus`, `ImportJobBatchRepository`, `ImportJobMapper` | Uygulandı |
| Dosya bazlı hata raporu ve ayrı listeleme API'si | Hatalar iş referansı ve satır numarasıyla sorgulanır | `ImportController.getErrors`, `ImportQueryService.getErrors` | Uygulandı |
| Hata raporunu CSV olarak dışa aktarma | Akış halinde UTF-8 CSV indirme | `ImportController.exportErrors`, `CsvExportService.exportErrors` | Uygulandı |
| İşlem sonuçlarını özetleme | Durum, sayaçlar, ilerleme, başarı oranı ve süre | `GET /api/imports/{jobId}/summary` | Uygulandı |
| Belirtilen backend ve veri tabanı teknolojileri | Java 21, Spring Boot, PostgreSQL ve Flyway | `pom.xml`, `application.properties`, `db/migration` | Uygulandı |
| RESTful API, arka plan işleme ve eşzamanlı dosyalar | REST uçları ve kapasiteli executor | `ImportController`, `CustomerController`, `BatchExecutorConfig` | Uygulandı |
| Veri tutarlılığı ve hata yönetimi | Grup bazlı transaction, benzersizlik kısıtları ve yapılandırılmış HTTP hataları | `CustomerImportBatchConfig`, `CustomerItemWriter`, `GlobalExceptionHandler` | Uygulandı |
| Büyük CSV'lerde bellek tüketimini sınırlama | Akış halinde okuma, gruplu yazma ve sınırlı dosya paralelliği | `CsvReader`, `CustomerImportBatchConfig`, `BatchExecutorConfig` | Uygulandı |
| Tek dosyada 1.000.000 satır hedefi | Akış tabanlı işleme ve bu boyutta sentetik veri üretme aracı | `CustomerItemReader`, `scripts/generate_customers.py` | Tasarım mevcut, uygulama yük ölçümü doğrulanmadı |
| Hata yönetimi ve loglama | HTTP hataları ile iş başlatma ve işleme durumları kaydedilir | `GlobalExceptionHandler`, `ImportJobLauncherService`, `CustomerImportJobListener` | Uygulandı |
| Unit ve integration testleri | Doğrulama, CSV, HTTP ve gerçek PostgreSQL senaryoları | `src/test/java`, `TestcontainersConfiguration` | Testler mevcut, bu teslim turunda çalıştırılmadı |
| En az 10.000 kayıtlık örnek CSV | Geçerli, hatalı ve mükerrer sentetik kayıtlar | [Örnek CSV](../examples/customers-10000.csv) | Hazır |
| Çalıştırılabilir backend ve şema | Maven projesi, Spring Boot giriş noktası ve migration dosyaları | `pom.xml`, `CustomerImportServiceApplication`, `db/migration` | Hazır |
| Dockerfile ve mümkünse Docker Compose | Backend ve PostgreSQL servisleri, named volume ve sağlık kontrolü | `Dockerfile`, `docker-compose.yml` | Hazır |
| Kurulum, API ve mimari dokümantasyonu | Çalıştırma, teknoloji tercihleri, kullanım ve endpoint sözleşmesi | [README](../README.md), [API](api.md), [Kullanıcı kılavuzu](USER_GUIDE.md) | Hazır |

## Bonus özellikler

| Gereksinim | Projedeki çözüm | İlgili sınıf veya bileşen | Durum |
| --- | --- | --- | --- |
| Ürün arayüzü | React ile genel bakış, yükleme, geçmiş, iş ayrıntıları ve müşteri listeleri | `frontend/src/pages`, `ConsoleLayout` | Uygulandı |
| Kullanılabilir ve uyarlanabilir ekranlar | Mobil düzen, açık/koyu tema ve renkli durum etiketleri | `styles.css`, `useTheme`, `Status` | Uygulandı |
| Canlı takip ve görsel sonuçlar | Aktif iş için otomatik yenileme, aktarım hacmi ve kayıt dağılımı grafikleri | `useResource`, `NewImport`, `Dashboard` | Uygulandı |
| Başarılı müşterileri CSV olarak indirme | İş bazında müşteri raporu | `CsvExportService.exportCustomers`, `JobWorkspace` | Uygulandı |
