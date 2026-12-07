# Dataflow

## Projenin amacı

Dataflow, CSV dosyalarındaki müşteri kayıtlarını doğrulayan ve PostgreSQL'e arka planda aktaran bir uygulamadır. Kullanıcı aktarımın ilerleyişini takip edebilir, kaydedilen müşterileri ve hatalı satırları inceleyebilir ve sonuçları CSV olarak indirebilir.

## Temel özellikler

- CSV boyutu, uzantısı ve başlık doğrulaması
- Birden fazla dosyanın yüklenmesi, arka plan kuyruğu ve işlem geçmişi
- Müşteri alanlarının doğrulanması, telefon normalizasyonu ve mükerrerlik kontrolü
- Aktarım sayaçları, satır bazlı hata gerekçeleri ve iki ayrı CSV raporu
- Sayfalı müşteri dizini, durum ve tarih filtreleri, canlı ilerleme ve açık/koyu tema

[Son kullanıcı kılavuzu](docs/USER_GUIDE.md) · [API sözleşmesi](docs/api.md) · [Ödev gereksinimleri](docs/TASK_REQUIREMENTS.md)

## Kullanılan teknolojiler

| Teknoloji | Tercih gerekçesi |
| --- | --- |
| Java 21, Spring Boot ve Spring MVC | Multipart dosya yükleme, REST uçları ve sağlık kontrolü |
| Spring Batch | CSV'yi akış halinde okuma, kayıtları gruplar halinde işleme ve transaction yönetimi |
| PostgreSQL 18 ve Flyway | Benzersizlik ve veri bütünlüğü kısıtları ile sürümlü şema |
| Spring Data JPA ve JdbcTemplate | Sayfalı sorgular, kontrollü toplu SQL yazımları ve CSV dışa aktarma |
| Apache Commons CSV ve libphonenumber | CSV ayrıştırma ve telefon doğrulama |
| React, TypeScript ve Vite | İşlem takibi, dosya yükleme ve sayfalı sonuç ekranları |
| Maven, Docker Compose, JUnit ve Testcontainers | Tekrarlanabilir derleme, yerel servis kurulumu ve gerçek PostgreSQL entegrasyon senaryoları |

## Sistem mimarisi

```mermaid
flowchart LR
    UI[React arayüzü] --> Proxy[Vite /api proxy]
    Proxy --> API[Spring Boot REST API]
    API --> DB[(PostgreSQL)]
    API --> Disk[CSV dosya alanı]
    API --> Queue[Arka plan kuyruğu]
    Queue --> Batch[Spring Batch]
    Disk --> Batch
    Batch --> DB
```

API, dosyayı doğruladıktan sonra iş referansı döndürür. Worker, kayıtları varsayılan olarak **1.000 satırlık gruplar** halinde işler. Müşteri, hata ve sayaç yazımları her grup için aynı transaction'dadır. PostgreSQL, müşteri numarası ve kimlik numarası benzersizliğini korur. Varsayılan kuyruk üç eşzamanlı dosya ve 20 bekleyen iş için yapılandırılmıştır.

## Yerel ortamda kurulum ve çalıştırma

Java 21, Maven 3.9 ve çalışan PostgreSQL gerekir. PostgreSQL'de `customer_import_db` veritabanını oluşturun ve proje kökünde çalıştırın.

```powershell
$env:DB_PASSWORD = Read-Host -MaskInput "PostgreSQL parolası"
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/customer_import_db"
$env:SPRING_DATASOURCE_USERNAME = "postgres"
mvn spring-boot:run
```

Backend varsayılan olarak [localhost:8080](http://localhost:8080/actuator/health) üzerinden çalışır. Flyway uygulama tablolarını, Spring Batch kendi yürütüm tablolarını hazırlar.

## Docker Compose ile çalıştırma

Proje kökünde [`.env.example`](.env.example) dosyasını `.env` olarak kopyalayın ve `DB_PASSWORD` değerini girin. Host üzerinde 8080 doluysa `APP_PORT=8081` kullanın.

```powershell
docker compose up --build -d
docker compose ps
```

Compose, `app` ve `postgres` servislerini başlatır. Sağlık kontrolü seçtiğiniz portta `/actuator/health` adresindedir. PostgreSQL ve yüklemeler ayrı Docker volume'larında saklanır. `docker compose down` bu volume'ları korur. `docker compose down -v` onları siler.

## Frontend çalıştırma

Node.js `20.19.x+` (20 ana sürümü içinde) veya `22.12.0+` gerekir. Backend çalışırken ayrı bir terminal açın.

```powershell
cd frontend
npm ci
npm run dev
```

[localhost:5173](http://localhost:5173) adresini açın. Vite, `/api` çağrılarını varsayılan olarak `http://localhost:8080` adresine gönderir. Backend 8081'de çalışıyorsa `frontend/.env` dosyasına `BACKEND_URL=http://localhost:8081` yazın ve Vite'ı yeniden başlatın. `npm run build` statik çıktıyı `frontend/dist` altında oluşturur. Statik dağıtımda `/api` yolunu backend'e yönlendirin.

## Testlerin çalıştırılması

Proje kökünde `mvn test` çalıştırın. PostgreSQL entegrasyon ve uygulama bağlamı testleri için Docker motoru gerekir. Test kodu, HTTP sözleşmesi, satır doğrulama, mükerrerlik yarışı, rollback ve çıktı senaryolarını kapsar. Frontend derlemesi için `frontend` içinde `npm run build` çalıştırın.

## Örnek CSV dosyasının kullanımı

**Yeni Aktarım** ekranından [10.000 satırlık sentetik CSV'yi](examples/customers-10000.csv) seçin. Bu verilere ait kimlikler veritabanında yoksa beklenen dağılım **9.000 başarılı, 500 hatalı ve 500 mükerrer** kayıttır. Aynı dosyanın tekrar yüklenmesi mükerrer sayısını artırabilir. CSV başlık ve ayırıcı kuralları [kullanıcı kılavuzunda](docs/USER_GUIDE.md#csv-dosya-formatı) yer alır.

## Bilinen kısıtlar

- Dosya sınırı 256 MB, multipart istek sınırı 260 MB'dir. Bir milyon satır için tasarım ve sentetik üretici var. Hedef ortamda uçtan uca aktarım süresi ve bellek kullanımı ölçülmelidir.
- Kuyruk bellek içindedir. Zorunlu kapanıştan sonra otomatik iş toparlama ve yeniden başlatma API'si yoktur.
- Başarısız yüklemelerin dosyaları tutulur. Otomatik saklama süresi tanımlı değildir.
- API'de kimlik doğrulama ve yetkilendirme yoktur. Gerçek kişisel veriyle kullanılacak ortamda erişim ve saklama kontrolleri gerekir.
- Dashboard ve geçmiş filtreleri mevcut iş sayfalarını istemcide toplar. Uzun işlem geçmişinde bu sorgular daha maliyetlidir.
