# Customer Import Service

CSV ile gelen müşteri kayıtlarını PostgreSQL’e arka planda aktaran Java 21 servisi. Yükleme bir işlem kimliği döndürür. İstemci bu kimlikle ilerlemeyi, kabul edilen kayıtları ve hata raporunu sorgulayabilir veya CSV olarak indirebilir.

## Docker Compose ile başlatma

Docker Engine ve Compose v2 gerekir. Proje kökünde `.env.example` dosyasını `.env` olarak kopyalayın ve `DB_PASSWORD` alanını doldurun.

```powershell
Copy-Item .env.example .env
# .env içindeki DB_PASSWORD alanını doldurun.
docker compose up --build -d
docker compose ps
curl.exe http://localhost:8080/actuator/health
```

Uygulama varsayılan olarak `127.0.0.1:8080` adresinden erişilir. PostgreSQL portu ana makineye açılmaz. Compose, veritabanı sağlık kontrolü geçtikten sonra uygulamayı başlatır. `postgres_data` veritabanını, `uploads_data` ise yüklenen dosyaları saklar. `docker compose down` servisleri durdurur ve bu volume’ları korur. Var olan bir veritabanının parolasını değiştirmek için PostgreSQL rolünün parolası da değiştirilmelidir.

| Ayar | Varsayılan | Kullanım |
| --- | --- | --- |
| `DB_PASSWORD` | Zorunlu | PostgreSQL bağlantı parolası |
| `DB_NAME` / `DB_USER` | `customer_import_db` / `postgres` | Compose veritabanı ve kullanıcı adı |
| `APP_PORT` | `8080` | Compose’un ana makineye açtığı port |
| `UPLOAD_DIR` | `uploads` | Yerel yükleme dizini. Compose’ta `/app/uploads` |
| `BATCH_CHUNK_SIZE` | `1000` | Transaction başına kayıt sayısı |
| `BATCH_PARALLEL_FILES` | `3` | Uygulama örneği başına eşzamanlı dosya sayısı |
| `BATCH_QUEUE_CAPACITY` | `20` | İşlenmeyi bekleyen dosya sayısı |

PostgreSQL volume’u, PostgreSQL 18’in veri dizini düzenine uygun olarak `/var/lib/postgresql` altında bağlanır. [Resmî PostgreSQL imajı](https://hub.docker.com/_/postgres)

## Yerel çalıştırma

Java 21, Maven 3.9 ve çalışan bir PostgreSQL 18 örneği gerekir. Veritabanını önceden oluşturun. Uygulama açılırken Flyway iş tablolarını, Spring Batch ise kendi metadata tablolarını oluşturur.

```powershell
$env:DB_PASSWORD = Read-Host -MaskInput "PostgreSQL parolası"
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/customer_import_db"
$env:SPRING_DATASOURCE_USERNAME = "postgres"
mvn spring-boot:run
```

## Örnek yükleme ve veri üretimi

```powershell
curl.exe -F "file=@examples/customers-10000.csv;type=text/csv" http://localhost:8080/api/imports
```

Dönen `jobId` ile `GET /api/imports/{jobId}/summary` çağrısını yapın. Örnek daha önce yüklenmemişse [10.000 kayıtlık CSV](examples/customers-10000.csv) için beklenen dağılım 9.000 başarılı, 500 geçersiz ve 500 mükerrer kayıttır. Son durum `PARTIALLY_COMPLETED` olur. Ad, soyad ve tarihler sentetik olarak çeşitlendirilmiştir. E-postalar `.test` alan adlarını, telefonlar örnekler için ayrılmış 555-01xx numaralarını kullanır. Kimlik numaraları herhangi bir kişi veri kaynağından alınmaz. Mükerrer satır önceki geçerli satırı birebir tekrarlar.

CSV UTF-8 BOM ve virgül kullanır. Excel dosyayı tek sütunda açarsa **Veri → Metinden/CSV'den** üzerinden içe aktarın ve ayırıcı olarak **virgül** seçin. Uygulamaya yüklemek için özgün CSV dosyasını kullanın.

[Üretici](scripts/generate_customers.py) Python 3.9 ve üzeriyle ek paket gerektirmeden çalışır. Satırları sırayla diske yazar. Aynı parametreler aynı dosya içeriğini üretir.

```powershell
python scripts/generate_customers.py --rows 10000 --output examples/customers-10000.csv
python scripts/generate_customers.py --rows 1000000 --output temp/customers-1000000.csv
```

Performans ölçümünde her koşu için temiz bir test veritabanı kullanın. İş süresini `durationMillis` üzerinden, aktarım hızını `processedRecords / (durationMillis / 1000)` ile karşılaştırın. Sayaçların toplamını, tepe bellek kullanımını ve PostgreSQL yükünü de kaydedin. Aynı dosya dolu veritabanına tekrar yüklendiğinde veritabanındaki mevcut müşteriler mükerrer sayılır ve ölçülen iş yükü değişir.

## React arayüzü

Spring Boot servisi çalışırken proje kökünden arayüzü başlatabilirsiniz. Node.js 20.19+ veya 22.12+ gerekir.

```powershell
cd frontend
npm ci
npm run dev
```

Tarayıcıda `http://localhost:5173` adresini açın. Vite, `/api` isteklerini varsayılan olarak `http://localhost:8080` adresine yönlendirir. API başka bir adreste çalışıyorsa [frontend/.env.example](frontend/.env.example) dosyasındaki `BACKEND_URL` değişkenini yerel `frontend/.env` dosyasında ayarlayın.

Sol menüdeki **Müşteriler** ekranı tüm aktarımlardan kaydedilen müşterileri sayfalı olarak gösterir. İşlem ayrıntılarındaki müşteri ve hata sekmeleri seçilen aktarıma aittir. Yeni Aktarım ekranında dosya kabul edildikten sonra iş durumu ve sayaçlar görünür. İşlem sürerken bu bilgiler üç saniyede bir yenilenir. Geçmişte filtre uygulanmadığında API sayfalaması kullanılır. Arama, durum veya tarih filtresi uygulandığında arayüz tüm geçmişi sayfalar halinde okuyup filtreler. Çok büyük işlem geçmişlerinde ilk filtreli yükleme daha uzun sürebilir.

`npm run build` komutu statik dosyaları `frontend/dist` altında oluşturur. Dağıtımda bu dizini yayınlayın ve aynı origin’deki `/api` yolunu Spring Boot’a yönlendirin.

## API ve testler

[Tüm REST uçları ve örnek yanıtlar](docs/api.md) yüklemeyi, işlem geçmişini, durum sorgularını, sayfalamayı ve iki CSV indirmesini kapsar.

```powershell
mvn test
```

Birim ve MockMvc testleri HTTP sözleşmesini ve kuralları kapsar. Entegrasyon testleri PostgreSQL 18’i Testcontainers ile başlatır ve çalışan bir Docker motoru gerektirir. Bu testler eşzamanlı mükerrerlik, chunk rollback, gerçek CSV çıktısı ve işlem durumu kalıcılaştıktan sonra kaynak dosyanın silinmesini kapsar.

## Mimari ve teknik tercihler

| Bileşen | Görevi ve tercih nedeni |
| --- | --- |
| Java 21, Spring Boot ve Spring MVC | Multipart yükleme, JSON cevapları, yapılandırma ve Actuator sağlık kontrolü. |
| Spring Batch JDBC | Akış halinde okuma, yapılandırılabilir chunk boyutu, metadata ve okuma konumu için checkpoint. |
| PostgreSQL, Flyway, JPA ve JDBC | Flyway şemayı sürümler. JPA işlem geçmişi ve sayfalı okumalar için kullanılır. JDBC çok satırlı müşteri eklemeyi, hata batch’lerini ve atomik sayaç güncellemelerini sağlar. |
| Apache Commons CSV ve libphonenumber | Tırnaklı CSV alanlarını ve başlıkları ayrıştırır. Telefonları doğrular ve E.164 biçimine dönüştürür. |
| JUnit, MockMvc ve Testcontainers | İş kurallarını, HTTP sözleşmesini ve PostgreSQL’e özgü transaction ile benzersizlik davranışını kapsar. |

1. Yükleme isteği dosyayı UUID ile diske yazar, `PENDING` iş kaydını oluşturur ve sınırlı kuyruğa teslim eder. Worker `PENDING → PROCESSING` geçişini koşullu SQL ile yapar. Kuyruk dolarsa iş `FAILED` olur.
2. Worker, toplam kayıt sayısını belirlemek için CSV’yi bir kez tarar. Spring Batch ikinci geçişte dosyayı akış halinde okur. Aynı worker içinde Batch senkron çalışır. Birden fazla worker ayrı dosyaları işleyebilir.
3. Bir chunk içindeki müşteri eklemeleri, hata kayıtları ve sayaç artışları aynı transaction’da yazılır. Bir chunk geri alındığında o chunk’ın üç yazımı da geri alınır. Önceden commit edilen chunk’lar kalır. `processedRecords = successRecords + errorRecords + duplicateRecords` eşitliği veritabanında da korunur.
4. Customer ID ve National ID üzerinde ayrı `UNIQUE` kısıtları bulunur. `INSERT ... ON CONFLICT DO NOTHING RETURNING customer_id` veritabanı çakışmalarını yazma sırasında belirler. İki iş aynı kimlik için yarıştığında yalnızca bir ekleme kabul edilir.
5. Batch döndüğünde nihai işlem durumu ayrı bir transaction’da yazılır. Sayılar uyuşuyorsa ve en az bir başarılı satır varsa iş `COMPLETED` veya `PARTIALLY_COMPLETED` olur. Bu iki durumda commit sonrasında kaynak CSV silinir. Başlatma ve işleme hataları işi `FAILED` durumuna geçirir. Başarısız işlerin kaynak dosyası saklanır.
6. İndirme uçları veritabanını JDBC fetch size ile tarayıp çıktıyı istemciye akıtır. UTF-8 BOM eklenir. CSV hücrelerinde formül olarak yorumlanabilecek baştaki karakterler için tek tırnak öneki kullanılır.

## Mevcut kısıtlar

- Kuyruk bellek içindedir. Zorla durdurulan süreç veya durum yazılırken erişilemeyen veritabanı `PENDING` ya da `PROCESSING` kayıtları bırakabilir. Otomatik toparlama ve yeniden başlatma API’si henüz yoktur.
- Disk işlemi veritabanı transaction’ından ayrıdır. Başarılı işin dosyası, commit ile silme arasında süreç durursa veya silme hatası oluşursa diskte kalabilir. İşin ilk veritabanı kaydı oluşturulamazsa yüklenen dosya UUID ile diskte kalır. Başarısız ve kayıtsız dosyalar için otomatik saklama süresi politikası yoktur.
- Dosya başına sınır 256 MB, multipart istek sınırı 260 MB’dir. Bir milyon kayıt üretilebilir. Üretim kapasitesi, kabul edilebilir süre ve bellek sınırı hedef ortamda ölçülmelidir. Büyük chunk değerleri JDBC parametre, bellek ve bağlantı havuzu sınırlarıyla birlikte ayarlanmalıdır.
- Eşzamanlı dosya işlemesi tek uygulama örneğinde yapılandırılır. Paylaşımlı depolama ve kalıcı kuyrukla çoklu örnek işletimi tasarlanmamıştır.
- Hata kayıtları satır numarası, müşteri kimliği ve gerekçe içerir. `rawData` alanına özgün satır yazılmaz. API’de kimlik doğrulama ve yetkilendirme bulunmaz. Gerçek kişisel veriyle kullanımdan önce erişim ve saklama politikaları eklenmelidir.
