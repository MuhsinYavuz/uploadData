# Dataflow

**Kaynak kod üzerinden teknik eğitim ve mülakat hazırlığı**

Spring Batch, PostgreSQL ve React ile CSV aktarımı

**Okuma yolu.** Mülakat yakınsa Bölüm 9, 14, 15, 20 ve 29 ile başla. Bir sınıf sorusunda Bölüm 5 veya 18’e, bir hata senaryosunda Bölüm 23 veya 25’e dön.

**Kanıt kapsamı.** Kaynak referansları mevcut çalışma ağacına dayanır. Tarihsel test raporları güncel paket için geçen bir test süiti olarak kullanılmadı. Performans tahminleri teoriktir.

**Sürüm anı.** 6 Aralık 2026. Java 21, Spring Boot 4.1.3, Spring Batch 6.0.6 ve PostgreSQL 18.

## İçindekiler

- [Bölüm 1 — Dataflow hangi problemi çözüyor?](#bolum-1)
- [Bölüm 2 — Teknoloji seçimi ve alternatifler](#bolum-2)
- [Bölüm 3 — Mimari tasarım ve sorumluluk sınırları](#bolum-3)
- [Bölüm 4 — Java paket yapısı](#bolum-4)
- [Bölüm 5 — Bütün Java sınıflarının ayrıntılı incelemesi](#bolum-5)
- [Bölüm 6 — Java, Spring, Jakarta ve test anotasyonları](#bolum-6)
- [Bölüm 7 — Modern Java özellikleri](#bolum-7)
- [Bölüm 8 — Spring Boot derinlemesine](#bolum-8)
- [Bölüm 9 — Spring Batch derinlemesine](#bolum-9)
- [Bölüm 10 — CSV dosya işleme ve bellek yönetimi](#bolum-10)
- [Bölüm 11 — Müşteri validasyonu ve normalizasyon](#bolum-11)
- [Bölüm 12 — PostgreSQL ve veritabanı mimarisi](#bolum-12)
- [Bölüm 13 — Mükerrerlik kontrolü](#bolum-13)
- [Bölüm 14 — Transaction ve veri tutarlılığı](#bolum-14)
- [Bölüm 15 — Asenkron çalışma ve concurrency](#bolum-15)
- [Bölüm 16 — REST API ve frontend iletişimi](#bolum-16)
- [Bölüm 17 — JSP ve jQuery deneyiminden React'e](#bolum-17)
- [Bölüm 18 — Ön yüz dizinleri ve kaynak dosyaları](#bolum-18)
- [Bölüm 19 — Ön yüz bağımlılıkları ve polling](#bolum-19)
- [Bölüm 20 — Docker, portlar ve bağlantı mekanizması](#bolum-20)
- [Bölüm 21 — Test mimarisi ve çalışma kanıtı](#bolum-21)
- [Bölüm 22 — Performans ve yüksek yük senaryoları](#bolum-22)
- [Bölüm 23 — Uçtan uca gerçek kod akışları](#bolum-23)
- [Bölüm 24 — Güvenlik ve hata senaryoları](#bolum-24)
- [Bölüm 25 — Kod incelemesi ve mevcut riskler](#bolum-25)
- [Bölüm 26 — Teknik mülakat soruları ve cevapları](#bolum-26)
- [Bölüm 27 — Projeyi mülakatta sunma](#bolum-27)
- [Bölüm 28 — Teknik sözlük](#bolum-28)
- [Bölüm 29 — Hızlandırılmış mülakat çalışma planı](#bolum-29)

<a id="bolum-1"></a>

## Bölüm 1 — Dataflow hangi problemi çözüyor?

Dataflow bir CSV aktarım uygulaması. Operatör dosyayı gönderir, işlem referansını alır ve iş sürerken ilerlemeyi sorgular. Dosya kayıtları doğrulanır, benzersiz müşteriler PostgreSQL'e yazılır ve sorunlu kayıtlar satır numarasıyla ayrı saklanır. Sonuçlar React ekranlarında ve indirilebilir CSV raporlarında görülür.

### CRUD geçmişinden aktarım modeline

Servlet ve JDBC ile tek formdan müşteri kaydettiğinde HTTP isteği, kayıt ve cevap aynı yaşam döngüsündedir. Burada HTTP isteği dosyayı kabul eder ve iş için bir UUID döndürür. İşleme, HTTP iş parçacığından ayrılır. Tek dosya kısmen başarılı olabilir ve önceki commit'ler korunabilir. Bu yüzden işlem kaydı, kayıt kalitesi, yeniden başlatma davranışı ve dosyanın yaşam döngüsü müşteri CRUD'unun ötesine geçer.

| Gereksinim | Kodda karşılığı | Gözle doğrulanacak çıktı |
| --- | --- | --- |
| CSV yükleme, boyut ve biçim kontrolü | `ImportController.upload`, `FileValidator.validate`, `CsvReader.validateHeader` | Geçerli başlıkta 202, hatalı başlıkta 400 |
| Dosya geçmişi ve benzersiz işlem | `ImportJobService.upload`, `ImportJobRepository`, `ImportQueryService.getJobs` | UUID üzerinden ayrıntı, sayfalı geçmiş |
| Arka planda işlem ve dosya paralelliği | `ImportJobLauncherService`, `BatchExecutorConfig` | Birden çok dosyanın ayrı işlerle ilerlemesi |
| Büyük dosyada kontrollü bellek | `CsvReader`, `CustomerItemReader`, `CustomerImportBatchConfig` | Akış halinde okuma ve sınırlı veri grupları |
| Alan doğrulama, mükerrer kayıt kontrolü | `CustomerValidator`, `NationalIdValidator`, `CustomerItemWriter`, PostgreSQL unique constraint'leri | Başarılı, hatalı ve mükerrer sayaçları |
| Hata raporu ve dışa aktarma | `ImportErrorBatchRepository`, `ImportQueryService.getErrors`, `CsvExportService` | Fiziksel satır no, hata nedeni, CSV |
| Bonus arayüz | `frontend/src/pages`, `useResource`, `useUploadQueue` | Genel bakış, canlı işlem durumu, müşteri dizini |
| Teslim ve çalıştırma | `Dockerfile`, `docker-compose.yml`, `README.md`, `docs/api.md`, `examples/customers-10000.csv` | Backend ve PostgreSQL kurulumu, örnek veri ve API sözleşmesi |

### Bir dosyanın hayatı

**Tarayıcı kontrolü.** Dosya ilk satırı kontrol edilerek kuyruğa alınır. Kullanıcı yüklemeyi başlatır ve gönderim ilerlemesini görür. **Sunucu kabulü.** Dosya tekrar doğrulanır, UUID adıyla saklanır ve `import_jobs` kaydı yazılır. **Worker.** İş sahiplenilir, kayıtlar sayılır ve Spring Batch başlatılır. **Chunk.** Okuma, doğrulama ve toplu yazma bir veri grubunda gerçekleştirilir. **Sonuç.** Durum veritabanına yazılır. Temiz veya kısmi başarılı işler için dosya silinmeye çalışılır. **Okuma.** Kullanıcı sayfalı müşteri ve hata kayıtlarını ya da akış halinde CSV çıktısını alır.

### Kanıt ve sınır

Mahalli geliştirme sırasında eski 10.000 satırlık örneğin iş kaydında 9.000 başarılı, 500 geçersiz, 500 mükerrer ve 10.000 işlenmiş satır görüldü. Güncel örnek farklı isim ve tarih kombinasyonları içeriyor. Aynı dağılım, güncel dosya için yapısal olarak doğrulandı. Yeni dosyayı mevcut müşterilerle dolu veritabanına yeniden yüklemek aynı ekleme sayısını garanti etmez. Bir milyon satır üretildiğine ilişkin önceki çalışma kaydı, dosya üreticisini doğrular. Uygulamanın milyon satırı kaç saniyede işlediğini veya ne kadar heap kullandığını gösteren ölçüm yok.

Ödev hedefi bir milyon satır işleyebilen tasarım. Bunu savunurken akış, chunk, toplu yazma ve kuyruk sınırlarını anlat. Kalan işler arasında kalıcı kuyruk, otomatik recovery, başarısız dosyalar için saklama politikası ve çoklu kullanıcı güvenlik sınırları var.

<a id="bolum-2"></a>

## Bölüm 2 — Teknoloji seçimi ve alternatifler

Projede görülen teknik kararlar şu iş yüküne karşılık verir. Kullanıcı büyük bir dosyayı web üzerinden yükler, uzun işlem bir worker üzerinde sürer ve sonuç, sayaç ve hatalar ayrı ayrı okunabilir. Kararların gerekçeleri kaynakta kaydedilmiş ekip görüşmeleri yerine kodun bu iş yüküne verdiği cevap üzerinden açıklanır. Sürüm kaynakları `pom.xml`, `frontend/package-lock.json`, `frontend/package.json`, `Dockerfile` ve `docker-compose.yml` dosyalarıdır.

### Java 21, derleme ve yardımcı kütüphaneler

`pom.xml` derleme hedefini Java 21, Spring Boot parent sürümünü 4.1.3 olarak bildirir. Java 8 geliştiricisinin bildiği collection, generics, stream ve java.time API’leri burada aynen kullanılır. Java 21 hedefi ayrıca record, text block, local variable type inference ve factory collection API’lerini kullanmayı mümkün kılar. Örneğin `ImportUploadResponse` için POJO alanları, kurucu ve eşitlik metotları tekrar edilmez, `CustomerBatchRepository.insertCustomers` SQL’i metin bloğu olarak okunur. Java 8 uyarlaması modern sözdizimini açmanın yanında uyumlu Boot, Batch ve Jakarta bağımlılıklarını seçmeyi gerektirir. Java sürümü tek başına throughput veya bellek garantisi vermez. Uzun dosyadaki ana maliyetler ayrıştırma, validasyon, JDBC ve disk erişimidir. Virtual thread bu kaynakta etkinleştirilmiş bir mekanizma değildir.

Maven, POM’dan bağımlılık, plugin ve lifecycle yönetir. Spring Boot parent ortak sürümleri ve derleme ayarlarını yönetir, `spring-boot-maven-plugin` çalıştırılabilir paket oluşturur. Gradle aynı işi esnek bir build DSL’i ve farklı görev modeliyle yapabilir. Mevcut Docker build Maven imajını kullanır ve Maven akışı burada yeterlidir. Gradle’a geçiş build dosyalarını ve CI/Docker adımlarını değiştirir. Runtime SQL veya concurrency davranışını doğrudan değiştirmez. Mülakatta “parent ne sağlıyor, hangi bağımlılıkların sürümü açıkça pinlenmiş?” sorusunu POM üzerinden yanıtlayın.

Lombok derleme zamanında `@RequiredArgsConstructor`, `@Getter`, `@Setter`, `@NoArgsConstructor` ve `@Slf4j` üzerinden tekrar eden kaynak kodu azaltır. Açık kurucu ve alan metotları da aynı runtime davranışını verebilir, IDE ve annotation-processing bağımlılığı azalır ama daha fazla görünür kod oluşur. SLF4J log çağrılarını uygulama sınıflarında ortak bir API’ye bağlar. Yoğun kayıt başına log üretmek yerine listener iş başı ve sonu olaylarını loglar. Bean Validation starter POM’da bulunur, dosya ve müşteri kuralları `FileValidator`, `CustomerValidator` ve `NationalIdValidator` içinde açık Java koduyla uygulanır. Bu seçim satır bazında birden fazla iş kuralı hatasını biriktirmeyi sağlar. Jakarta Validation anotasyonlarına geçiş, alan kuralları için şablonu sadeleştirebilir, ancak geçersiz CSV kolon sayısı, telefon normalizasyonu ve sonuç sınıflandırması için hâlâ özel kod gerekir.

### Servlet, Spring Boot, REST ve bağımlılık yönetimi

Servlet deneyimindeki `doPost`, URL kaydı, form parametresi, JSON ve hata gövdesi işlemleri Spring MVC’de `DispatcherServlet`, mapping anotasyonları, argument resolver, message converter ve advice üzerinden yürür. Spring Framework bu altyapıyı, Spring Boot ise classpath ve özelliklere göre otomatik yapılandırmayı, starter’ları ve gömülü sunucuyu sağlar. Servisi bir WAR olarak dış Tomcat’e dağıtmak veya ham Servlet yazmak mümkündür, fakat bu projede standart multipart, status, DTO ve test altyapısını manuel olarak birleştirmek gerekir. Servlet tabanlı iş parçacıkları upload süresince meşguldür. Worker kuyruğu HTTP thread’inin batch sonuçlarını beklemesini önler. JSP tarafındaki server-side view yerine React JSON tüketir, MVC sunucu katmanı olarak çalışmaya devam eder.

Constructor injection, `ImportController` ve `ImportJobService` gibi nesnelerin bağımlılıklarını açık kılar. Uygulama bağlamı JDBC, JPA ve transaction proxy’leriyle birlikte nesne grafiğini kurar. İçeride her bağımlılık için `new` kullanılırsa mock yerleştirmek zorlaşır ve elle kurulan service örneği container advice’ını almaz. Öte yandan `CsvReader` gibi kaynak sahipliği yerel olan bir nesneyi açıkça `new` ile oluşturup kapatmak burada doğru ayrımdır. Ek proxy çağrı maliyeti büyük dosya işinde tipik olarak SQL, disk ve ayrıştırmadan küçüktür. Mülakatta iki örneğin neden farklı şekilde oluşturulduğunu anlatın.

HTTP kaynakları `/api/imports`, `/api/imports/{jobId}` ve `/api/customers` ile temsil edilir. JSON sonucu ve CSV attachment aynı HTTP altyapısını kullanır, yükleme multipart POST’tur ve kabul için 202 döner. SOAP, XML envelope ve sözleşme tabanlı entegrasyon için bir alternatiftir. Tarayıcıya özel konsolda doğal JSON ve multipart akışı daha az protokol kodu gerektirir. REST seçimi performansı tek başına belirlemez, sayfalama ve streaming sınırlarının uygulamaya etkisi daha büyüktür. Mülakatta “202 sonuca dair hangi vaadi verir?” sorusuna kabul ile sonuç durumunu ayırarak cevap verin.

### JDBC, ORM, veritabanı ve migration

| Seçim | Bu projedeki rolü | Alternatif ve yük altında değişen maliyet |
|---|---|---|
| JDBC ve `JdbcTemplate` | Üç batch repository, SQL parametre bağlama, JDBC batch hata yazımı, atomik sayaç ve PostgreSQL’in `RETURNING` sonucu. CSV export cursor/fetch ayarına erişir. | Ham JDBC ile aynı SQL yazılır, connection/statement/result set yönetimi ve exception çevirisi uygulamaya kalır. Template ağ ve sorgu işini ortadan kaldırmaz. |
| Spring Data JPA ve Hibernate | Üç `JpaRepository`, `ImportJob` kaydı ve sayfalı okuma. JPA API sözleşmesidir, Hibernate ORM sağlayıcısıdır. | Doğrudan SQL tüm okumaları karşılayabilir, karşılığında satır eşleme, sayfalama ve count açık yazılır. Bütün batch insert’leri ORM’e taşımak managed entity ve flush maliyeti ekler, conflict/returning davranışı taşınabilir JPA’da doğrudan karşılanmaz. |
| PostgreSQL 18 | Compose imajı, unique constraint, identity, UUID, JSONB ve `ON CONFLICT DO NOTHING RETURNING`. JDBC driver runtime bağımlılığıdır. | MySQL de ACID ve unique index sunar. Dialect, JSON ve zaman tipleri, identity ve çakışma komutlarının davranışı ile sonuç döndürme protokolü yeniden tasarlanır. Unique index yazma maliyeti, satır kilitleri ve connection sayısı iki sistemde de önemlidir. |
| HikariCP | Boot JDBC/JPA otomatik yapılandırması, varsayılan havuz uygulaması. İşlemler fiziksel bağlantıları paylaşım için ödünç alır. | Her istek için yeni bağlantı handshake ve DB oturumu maliyetini ekler. Havuz kapasitesi sonludur, uzun export veya yavaş chunk bağlantıyı daha uzun süre tutar. |
| Flyway | `classpath:db/migration` iş şemasının sürümlü kaynağıdır. Hibernate `ddl-auto=validate` ile mapping’i şemaya karşı kontrol eder. | `ddl-auto=update/create` geliştirici denemesinde hızlıdır, dağıtımda constraint/index değişimini, sürüm takibini ve kontrollü geçişi açıklamak zorlaşır. Batch metadata şemasının Boot tarafından hazırlanması ayrı ayardır. |

Mülakatta JPA ve JDBC kararını “sayfalı iş API’si ve toplu yazma farklı ihtiyaçlara sahip” diye açıklayın. Sorguda hangi sonuçları Hibernate’in, hangilerini SQL’in ürettiğini gösterin. Batch yazımındaki bağlantının transaction tarafından kullanılabilmesi aynı DataSource ve uyumlu transaction manager’ın yönetimine bağlıdır. `JdbcTemplate` bir ORM veya connection pool işlevi görmez.

### Dosya, Batch ve executor

Apache Commons CSV 1.14.1, `CsvReader` ile quoted field, boş kayıt ve başlık işleme kuralları sağlar. `CsvExportService` aynı kütüphanenin `CSVPrinter` API’sini kullanır. `split(",")` gömülü virgülü ve satır sonunu yanlış ayırır, sondaki boş alan da ek işlem ister. Kendi parser’ınızı yazmak kontrol sağlar, CSV grammar ve test yükünü büyütür. Parser iterator ile kayıt bazlı ilerler, tek bir büyük quote içeriği veya kayıt yine büyük bir nesne olabilir. libphonenumber 9.0.44, telefon verisini `TR` bağlamında parse eder, geçerli numarayı E.164’e çevirir. Regex daha ucuz bir karakter kontrolü sağlar, ülke kodu ve telekom numaralandırma kurallarını tek başına karşılamaz. İki kütüphane için mülakat sorusu “parser’ın sağladığı sözdizimi kontrolü ile iş alanı validasyonu hangi sınıflarda ayrılır?” olabilir.

Spring Batch JDBC starter ile `CustomerImportBatchConfig` tek job, tek step, chunk transaction, listener ve checkpoint sağlayan bir job altyapısı tanımlar. Klasik Java döngüsü de streaming yapabilir. Ama chunk sınırları, transaction, sayaç, tekrar başlatma bilgisi ve yaşam döngüsü elle bağlanır. Job metadata tutulması uygulamaya otomatik yeniden başlatma akışı eklemez. Kafka, dayanıklı event log ve tüketici grubu ile dağıtık akış tasarlamak için uygundur. RabbitMQ kuyruk ve mesaj onayıyla iş teslimi sağlar. İkisinde de dosya/mesaj yaşam döngüsü, idempotency, retry, sıra ve sayaç tutarlılığı tasarlanır. Bir broker, Batch’e alternatif bir iş orkestrasyonu oluşturabilir veya birlikte kullanılabilir. Mevcut tasarım tek uygulama ve yerel dosya ile kurulabilir, in-memory bekleme kuyruğu süreç çöküşüne dayanıklı değildir. Mülakat sorusu “broker gelse chunk transaction ve duplicate kuralı nasıl korunur?” biçiminde gelebilir.

`BatchExecutorConfig` dosya bazında core = max = 3 ve queue = 20 varsayılanı verir. Senkron upload sonuna kadar tüm dosyayı işleseydi HTTP thread’i ve istemci uzun süre beklerdi. Burada validasyon, fiziksel kopyalama ve job kaydı istekte kalır, kalan iş executor’a verilir. Sınırsız `new Thread` DB bağlantısı, disk ve bellek yarışını büyütür. Sınırlı pool kapasite dolduğunda işi reddedebilir ve job durumu `FAILED` yapılmaya çalışılır. `@Async` de bir Spring proxy ve executor gerektirir. Açık `execute` çağrısı kuyruk kabul ve red davranışını `launch` metodunda görünür yapar.

### Tarayıcı, operasyon ve test

| Teknoloji | Kaynakta kullanımı | Alternatif ve kararın operasyonel etkisi |
|---|---|---|
| React ve React DOM | `frontend/src` bileşenleri, hook’lar ve tarayıcı DOM render’ı. | JSP/jQuery ile tek sayfada aynı iş yapılabilir, polling durumu ve yeniden kullanım elle yönetilir. Vue reaktif bileşen modeli, Angular daha kapsamlı framework sunar. Üç durumda da ağ ve DB yükünü polling ve veri boyutu belirler. |
| TypeScript | API türleri ve bileşen sözleşmeleri, build’de `tsc --noEmit`. | JavaScript tipi yazmayı zorunlu tutmaz, backend’den uyumsuz veri çalışma anında belli olur. TypeScript kontrolü derleme zamanındadır, JSON için runtime doğrulama garantilemez. |
| Vite, Node.js, npm | Dev sunucusu ve API proxy’si, production asset build, lockfile ile bağımlılık çözümü. `@vitejs/plugin-react` React geliştirme entegrasyonu sağlar. | Webpack veya başka bir bundler ile eşdeğer çıktı hazırlanabilir, yapılandırma ve HMR davranışı değişir. Proxy front-end geliştirme trafiğini yönlendirir, production backend yükünü kendi başına azaltmaz. |
| Native Fetch API | `frontend/src/api/imports.ts` GET çağrılarında `fetch`, `AbortSignal` ve `cache: 'no-store'`. | Axios bir ek bağımlılık ile interceptor ve ortak hata davranışı sunar. Fetch’te HTTP durumunu uygulama kontrol eder. Yükleme progress için `XMLHttpRequest` kullanılır. Network eşzamanlılığı tarayıcı ve sunucu kaynaklarına bağlıdır. |
| Lucide React | Arayüzde yeniden kullanılabilir SVG ikon bileşenleri. | El yapımı SVG veya başka ikon kütüphanesi aynı işlevi sağlar. Simgeleri frontend bundle’ında yönetir, backend batch throughput’u üzerinde etkisi yoktur. |
| Docker ve Compose | Maven ile çok aşamalı build, Java runtime imajı, PostgreSQL 18, özel ağ ve volume. | Manuel kurulumda PostgreSQL, Java ve config eşlemesini her ortam için yapmak gerekir. Container sınırları CPU/RAM/disk ihtiyacını ortadan kaldırmaz. |
| Actuator | `/actuator/health` README ve backend container healthcheck’inde kullanılır. | Basit bir kontrol endpoint’i yazılabilir, dependency durumlarına ilişkin standart health altyapısı elle kurulur. Sağlık kontrolü throughput ölçümü sayılmaz. |
| JUnit Jupiter, AssertJ ve Mockito | Test çalıştırma, akıcı assertion ve işbirlikçi nesneleri taklit etme veya izleme. Test sınıfları kaynakta explicit mock ve context override örnekleri verir. | Her şeyi gerçek bağımlılıkla sınamak yavaş geri bildirim verir. Mock ile hızlı örnekler yazılır, PostgreSQL çakışması ve rollback doğrulanmaz. |
| MockMvc, Testcontainers ve Awaitility | MVC slice ile route, payload ve async dispatch kontrolü. Gerçek PostgreSQL container’ında repository ve transaction davranışı. Awaitility ile worker’ın uç durumuna bekleme. | H2 veya sabit yerel DB daha kolay başlayabilir. PostgreSQL dialect ve eşzamanlı unique garantileri için gerçek motor değerlidir. Container başlatma ve isolation maliyeti vardır. |

Mülakatta iki bağımsız asenkronluk örneği verin. İş yükleme, işi HTTP isteğinden ayırmak için özel worker pool kullanır. CSV indirme, HTTP yanıt gövdesini yazarak ilerlemek için MVC async callback kullanır. Bu iki yolun aynı executor veya aynı timeout politikasına sahip olduğu kaynakta gösterilmez.

<a id="bolum-3"></a>

## Bölüm 3 — Mimari tasarım ve sorumluluk sınırları

Tek bir Spring Boot uygulaması, tek PostgreSQL veri tabanı ve ayrı React istemcisi var. Backend içindeki controller, service, repository, validation ve batch paketleri sorumluluğu bölüyor. Dağıtım birimi ve veri otoritesi ortaktır. Bu yüzden katmanlı monolit teknik olarak doğru bir tanımdır. Program modüllere benzer ad alanları kullanır, ancak bağımsız Maven modülleri veya araçla zorlanan modül sınırları görünmüyor.

### Uygulama ve Docker ağı

```mermaid
flowchart TD
  A["React 5173"] --> B["Vite /api proxy"]
  B --> C["Host 8081 → app 8080"]
  C --> D["Spring MVC controller"]
  D --> E["Service"]
  E --> F["Worker + Spring Batch"]
  E --> G["JPA / JdbcTemplate"]
  F --> G
  G --> H["postgres:5432"]
  E --> I["Uploads volume"]
  F --> I
  H --> J["PostgreSQL volume"]
```

Docker geliştirme senaryosunda Vite host üzerinde çalışır. Port yayını host 8081'i container içindeki 8080'e eşleyebilir. Veritabanı adresi backend container'ı açısından Compose servis adı `postgres` olur. Yerel Java sürecinin `localhost:5432` bağlantısı ayrı bir çalışma topolojisidir. Bakınız Bölüm 20.

### Nesneler arası bağımlılık, sade UML

```mermaid
classDiagram
  class ImportController
  class ImportJobService
  class ImportJobLauncherService
  class FileValidator
  class CsvReader
  class CustomerItemReader
  class CustomerItemProcessor
  class CustomerItemWriter
  class CustomerBatchRepository
  class ImportErrorBatchRepository
  class ImportJobBatchRepository
  ImportController --> ImportJobService : upload
  ImportJobService --> FileValidator : validate
  ImportJobService --> ImportJobLauncherService : launch
  FileValidator --> CsvReader : validateHeader
  CustomerItemReader --> CsvReader : read
  CustomerItemWriter --> CustomerBatchRepository : insertCustomers
  CustomerItemWriter --> ImportErrorBatchRepository : insertErrors
  CustomerItemWriter --> ImportJobBatchRepository : updateCounters
  ImportJobLauncherService --> ImportJobBatchRepository : state transitions
```

UML şemasındaki oklar bu sınıflar arasındaki bilinen çağrıları gösterir. Reader, processor ve writer'ı aynı sırayla çağıran bileşim Spring Batch step konfigürasyonundadır. Reader'dan processor'a doğrudan Java çağrısı çizmek kodun sahipliğini yanlış anlatır.

### Verinin kimliği ve ilişkiler

```mermaid
erDiagram
  IMPORT_JOBS ||--o{ CUSTOMERS : import_job_id
  IMPORT_JOBS ||--o{ IMPORT_ERRORS : import_job_id
  IMPORT_JOBS {
    bigint id PK
    uuid job_uuid UK
    varchar status
    bigint processed_records
  }
  CUSTOMERS {
    bigint id PK
    bigint import_job_id FK
    varchar customer_id UK
    varchar national_id UK
  }
  IMPORT_ERRORS {
    bigint id PK
    bigint import_job_id FK
    bigint row_number
    varchar error_type
  }
```

Bu diyagram iş tablolarının ilişki özetidir. Tüm kolonlar ve constraint'ler Bölüm 12'de. PostgreSQL iç kimliği `id` ile UI/API referansı `job_uuid` farklı amaçlara hizmet eder. Batch metadata tabloları uygulama şemasından kavramsal olarak ayrıdır.

### Prensipler ve bedeller

| Prensip veya desen | Somut karşılık | Bedel veya sınır |
| --- | --- | --- |
| Separation of concerns / SRP | `FileValidator` dosya ön koşullarını, `CustomerValidator` satır kurallarını ele alır | Dosya başlık kuralı istemci ve sunucuda bulunur, sözleşme değişikliğinde ikisi uyumlu kalmalı |
| Constructor injection / IoC | `ImportJobService` bağımlılıkları kurucudan alır. Spring bean'leri kurar | İşbirlikçilerin somut sınıflara bağlandığı yerler var, DIP'nin tamamı otomatik sağlanmaz |
| Repository | Okuma JPA repository'leri, toplu yazım JdbcTemplate tabanlı repository'leri kullanır | SQL ve entity modelini birlikte güncel tutmak gerekir |
| DTO ve mapper | `ImportJobMapper`, `CustomerMapper`, `PageMapper` HTTP sözleşmesini entity'den ayırır | Yeni bir alan entity, projection veya DTO tarafında açık karar gerektirir |
| Builder | `JobParametersBuilder`, `JobBuilder`, `StepBuilder` yapılandırılmış nesne kurar | Fluent zincirin sorumluluğunu framework yaşam döngüsünü açıklamadan anlamak zordur |
| Adapter rolü | `CustomerItemReader` proje CSV okuyucusunu Batch `ItemStreamReader` sözleşmesine bağlar | Batch yaşam döngüsü ve checkpoint anahtarı adaptörde korunmalıdır |
| OCP, ISP ve LSP açısından | Batch küçük reader, processor ve writer arayüzleriyle alternatif uygulamayı mümkün kılar | Yeni uygulama sözleşmenin null/EOF, exception ve stream yaşam döngüsü kurallarına uymalı |

Mikroservise bölme, bağımsız ölçekleme sağlayabilir. Bu projede ilk alternatif olarak ölçümle belirlenen darboğazı iyileştirmek daha sınırlı varsayımla savunulur. Servisleri ayırınca dosya paylaşımı, kuyruk dayanıklılığı, iş sahipliği, yeniden teslim ve gözlemlenebilirlik ayrı tasarım konuları olur. Mülakatta gerçek seçim gerekçesi ile okuma sonrasında yaptığın mimari değerlendirmeyi ayrı anlat.

<a id="bolum-4"></a>

## Bölüm 4 — Java paket yapısı

### Üretim kodu ağacı

Kök paket `com.dataflow.customerimport`, kaynak yolu `src/main/java/com/dataflow/customerimport/`. Ana sınıf 1, diğer üretim Java bildirimleri 49 olmak üzere toplam 50 dosya vardır. Repository interface’leri, enum ve record’lar bu envantere dahildir.

```text
com.dataflow.customerimport
├── CustomerImportServiceApplication
├── batch
│   ├── listener             CustomerImportJobListener
│   ├── processor            CustomerItemProcessor
│   ├── reader               CsvReader, CustomerItemReader
│   └── writer               CustomerItemWriter
├── config                   BatchExecutorConfig,
│                            CustomerImportBatchConfig,
│                            FileStorageProperties
├── controller               CustomerController, ImportController
├── dto                      ApiErrorResponse, CustomerCsvRow,
│                            CustomerResponse, CustomerValidationResult,
│                            ImportErrorRecord, ImportErrorResponse,
│                            ImportJobResponse, ImportSummaryResponse,
│                            ImportUploadResponse, PageResponse,
│                            ValidatedCustomer
├── entity                   Customer, ImportError, ImportJob
├── enums                    ImportErrorType, ImportJobStatus
├── exception                FileStorageException, InvalidFileException,
│                            ResourceNotFoundException, GlobalExceptionHandler
├── mapper                   CustomerMapper, ImportErrorMapper,
│                            ImportJobMapper, PageMapper
├── repository               CustomerRepository, ImportErrorRepository,
│                            ImportJobRepository, CustomerBatchRepository,
│                            ImportErrorBatchRepository, ImportJobBatchRepository
├── service                  CsvExportService, CsvReaderService,
│                            FileStorageService, ImportJobLauncherService,
│                            ImportJobService, ImportQueryService
└── validation               CustomerValidator, FileValidator,
                             NationalIdValidator
```

### Paketin uygulamadaki yeri

| Paket | Katman ve bağlar | Ayrı tutmanın etkisi |
|---|---|---|
| Kök | Boot giriş noktası ve varsayılan scan kökü | Ana sınıf alt pakete kayarsa üst veya kardeş paketler varsayılan tarama dışında kalabilir. |
| `controller` | HTTP adaptörü, `service` ve `dto` kullanır | Multipart, status, URI ve attachment ayrıntısı iş kurallarının içine dağılmaz. |
| `service` | Upload, sorgu, disk, CSV export, sayma ve worker orkestrasyonu | Controller batch ve SQL çağrılarını kendisi yönetirse API testi altyapıya aşırı bağlanır ve akışlar yeniden kullanılamaz. `CsvReaderService` alt seviye CSV okuyucuyu `batch.reader` paketinden kullanır. |
| `repository` | JPA proxy sözleşmeleri ile JDBC yazma adaptörleri | Sorgu ve SQL ayrıntısı servislerden ve writer’dan ayrılır. Repository yöntemleri aynı DataSource yaşam döngüsünü paylaşabilir. |
| `entity` | Kalıcılık modeli, JPA mapping, enum alanları | Veritabanı alanlarının API’ye doğrudan sızması önlenir. Entity’leri DTO ile birleştirmek şema ve API evrimini birbirine bağlar. |
| `dto` | HTTP payload ve işleme ara değerleri | Raw CSV, normalize edilmiş müşteri ve dışarıya maskeli gösterim aynı sınıfa doldurulursa hangi alanların hangi aşamada geçerli olduğu belirsizleşir. |
| `mapper` | Entity → DTO, sayfa dönüşümü ve kişisel alan maskeleme | Maskeyi endpoint’lerde tekrarlamak tutarsız gösterim üretir. `PageMapper` generic içerik eşleme ve sayfa metadata’sını ortaklaştırır. |
| `config` | Boot nesne grafiğini kuran infrastructure tanımları | Bean scope, executor kapasitesi ve chunk wiring tek tek servislerin içine yayılmaz. |
| `validation` | Dosya ön kontrolü, satır normalizasyonu, kimlik algoritması | Satır iş kuralları transport veya repository’ye bağlanmaz. `FileValidator` başlık denetimi için `CsvReader` kullanır. |
| `exception` | Uygulama hataları ve MVC advice | Uygulama istisnası fırlatan sınıflar HTTP status seçimini tekrar etmez. Worker hata durumu kendi akışında ele alınır. |
| `enums` | İş durumları ve hata kodları | Durum sözleşmeleri Java, SQL ve API arasında açıkça adlandırılır. SQL’deki literal değerlerle enum değişiklikleri uyumlu ilerlemelidir. |
| `batch.listener` | Job başlangıç/bitiş logları | Batch hook sorumluluğu akış kodundan ayrılır. İş tablosunu güncelleme görevi launcher ve repository’ye aittir. |
| `batch.reader` | Commons CSV adaptörü ve Batch `ItemStreamReader` köprüsü | CSV grammar ile checkpoint ve StepExecution yaşam döngüsü ayrı ayrı test edilebilir. |
| `batch.processor` | CSV DTO’sunu sonuç DTO’suna dönüştürür | Satır hataları kayıt olarak taşınır, Writer format kontrolü ve parsing yapmaz. |
| `batch.writer` | Chunk içi tasnif, mükerrer tespiti ve repository koordinasyonu | Chunk transaction’a doğru yerden katılır. SQL ile iş sınıflandırması ayrıdır. |

### Test kodu ağacı

Aynı Java paket kökü altında `src/test/java` farklı bir derleme kaynak kümesidir. Üç kök dosya test bootstrap’ı, container yapılandırması ve context smoke testi içindir. Alt paketler üretim paketini takip eder, `integration` ise çok katmanlı davranışı çalıştırır.

```text
com.dataflow.customerimport
├── CustomerImportServiceApplicationTests
├── TestCustomerImportServiceApplication
├── TestcontainersConfiguration
├── batch.processor          CustomerItemProcessorTest
├── batch.reader             CsvReaderTest
├── batch.writer             CustomerItemWriterTest
├── controller               ImportControllerTest
├── integration              CustomerImportIntegrationTest
├── service                  FileStorageServiceTest
└── validation               CustomerValidatorTest, NationalIdValidatorTest
```

Paket ayrımı mimari niyeti gösterir ve kod keşfini kolaylaştırır. Java module system veya mimari test ile zorlanan bir katman kuralı bu dosya ağacından çıkmaz. Örneğin controller’ın repository’ye doğrudan erişmemesi kaynakta izlenen tasarım ilişkisidir.

<a id="bolum-5"></a>

## Bölüm 5 — Bütün Java sınıflarının ayrıntılı incelemesi



### CustomerBatchRepository

`repository/CustomerBatchRepository.java`. `@Repository`, `@RequiredArgsConstructor`, final `JdbcTemplate`. Thread-safe template ve çağrıya yerel SQL/parametreler ile singleton. `public Set<String> insertCustomers(long importJobId,List<ValidatedCustomer> customers)` boşsa `Set.of()` döner. Satır başına dokuz `?` içeren SQL, her satırın normalize alanlarını, `Timestamp.from(createdDate)` ve job ID’yi bağlar. `ON CONFLICT DO NOTHING RETURNING customer_id` başarılı ID’leri verir. Row mapper sonucu string’e, metot sonucu HashSet’e dönüştürür. Writer bu kümeyle satırları sınıflandırır. DB hatası üst katmana yayılır, transaction Writer’ın step bağlamıdır. Yükte SQL, parametre listesi ve dönen ID’ler O(chunk size). Daha büyük grupta bind limiti ve SQL boyu değerlendirilmelidir. Staging + COPY aynı sonuç kurallarını ek SQL ile sağlayabilir.

### ImportErrorBatchRepository

`repository/ImportErrorBatchRepository.java`. `@Repository`, `@RequiredArgsConstructor`, final `JdbcTemplate`, static `INSERT_SQL`. Stateless singleton. `public void insertErrors(long,List<ImportErrorRecord>)` boş listeyi atlar, `batchUpdate` ile en fazla 1000’lik JDBC gruplarda 5 alan bağlar. Türü enum `name()` olarak yazar. `raw_data` eklemez. Writer çağırır ve aynı step transaction’a katılır. 1000 JDBC grubu sayısı sırf bu metotta commit sınırı oluşturmaz. Çok sayıda hata liste ve DB büyümesine sebep olur, her satıra bağımsız insert round-trip alternatifinden daha az istemci çağrısı vardır.

### ImportJobBatchRepository

`repository/ImportJobBatchRepository.java`. `@Repository`, `@RequiredArgsConstructor`, final `JdbcTemplate`. Singleton olup iş state’i PostgreSQL’de tutulur.

| Public imza | SQL davranışı ve çağıran |
|---|---|
| `void updateCounters(long id,long success,long errors,long duplicates)` | Writer, PROCESSING iken dört sayacı mevcut kolonda toplar. Etkilenen satır bir değilse `IllegalStateException` ile chunk’ın rollback olmasına katkı verir. |
| `boolean markProcessing(long id)` | Worker, yalnız PENDING satırı PROCESSING yapar, başlama zamanını yazar. Başarı ölçütü tek satır güncellemesidir. |
| `void updateTotalRecords(long id,long total)` | Worker sayımdan sonra PROCESSING satırına total yazar. Tek satır değilse hata. |
| `void markFailedIfPending(long id,String reason)` | Kuyruk red veya worker hata yolunda sadece PENDING satırı FAILED yapar. Satır yoksa veya başka statüdeyse update uygulanmaz. |
| `Optional<UUID> markFinished(long id,boolean completed,String failureReason)` | `@Transactional(propagation=REQUIRES_NEW)` ile yalnız PROCESSING satırını günceller. Completion false, toplam uyuşmazlığı veya sıfır başarı varsa FAILED. Hata/mükerrer ile başarı varsa PARTIALLY_COMPLETED, tamamı başarılıysa COMPLETED. CTE yalnız son iki statüde UUID verir. |

SQL koşulları ayrı select ile karar vermekten doğan state yarışını azaltır. Sayaç güncellemesi kısa süreli satır kilidi alır, DB hata ve kilit davranışı transaction’la birlikte değerlendirilir. `markFinished` çağrısı ayrı bean üzerinden gerçekleşir. Başarılı dönüş sonrası dosya silme, transaction commit’inden sonra yürür. Alternatif state machine Java’da ifade edilebilir, koşullu atomik SQL ve version kontrolü yine düşünülmelidir.

### ImportJobRepository

`repository/ImportJobRepository.java`. `@Repository`, `JpaRepository<ImportJob,Long>` interface’i. Field/kurucu yok, Spring Data yönetilen singleton proxy yaratır. `Optional<ImportJob> findByJobUuid(UUID jobUuid)` interface olduğu için public abstract’tır. UUID iş sorgusu türetilir, boş durum servis tarafından 404’e çevrilir. `saveAndFlush(ImportJob)` ve `findAll(Pageable)` kalıtılır ve upload/history tarafından çağrılır. SQL transaction ve entity yaşam döngüsünü Spring Data/Hibernate yürütür. İndeksli UUID lookup ve sayfalama maliyeti farklıdır. Doğrudan SQL ile aynı iş explicit mapping gerektirir.

### CustomerRepository

`repository/CustomerRepository.java`. `@Repository`, `JpaRepository<Customer,Long>` interface’i. Field/kurucu yok, singleton proxy. `public abstract Page<Customer> findByImportJobId(Long,Pageable)`, entity’nin scalar `importJobId` alanı ile türetilen filtreyi uygular. `findAll(Pageable)` global listeye hizmet eder. `ImportQueryService` sayfa transaction’ında çağırır, entity’ler mapper’a gider. Toplam/count maliyeti nedeniyle `Slice` veya cursor bir alternatif olabilir. Insert sorumluluğu `CustomerBatchRepository` tarafında yürür.

### ImportErrorRepository

`repository/ImportErrorRepository.java`. `@Repository`, `JpaRepository<ImportError,Long>` interface’i. Field/kurucu yok, singleton proxy. `public abstract Page<ImportError> findByImportJobId(Long,Pageable)`, job ID filtresi ve çağıranın `rowNumber` sıralamasını kullanır. `ImportQueryService` çağırır. Map alanı entity eşlemesinde vardır, DTO mapper null geçirir. DTO projection doğrudan istenen kolonları almak için alternatif olabilir. Hata listesi maliyeti page size, offset ve count’a bağlıdır.

### ImportJob

`entity/ImportJob.java`. `@Entity @Table(name="import_jobs") @Getter @NoArgsConstructor(access=PROTECTED)`. Field mapping’de `@Id`, identity `@GeneratedValue`, `@Column`, status’ta `@Enumerated(STRING)`. Hibernate için protected kurucu ve uygulanmış getter’lar Lombok üretimidir. `public ImportJob(UUID,String,String,Long)` iş UUID’si, dosya adı/yolu/boyutu ile PENDING ve `Instant.now()` yükleme zamanı oluşturur. Sayısal PK `id`. `totalRecords` nullable, dört iş sayacı primitive long. `startedAt/completedAt` ve `failureReason` sonradan SQL tarafından güncellenir. `uploadedAt` ORM açısından update edilmez. Managed entity/persistence context thread’ler arası paylaşılacak bir veri modeli değildir. I/O, `saveAndFlush` normal service akışındadır, constructor yalnız bellek kullanır. Mülakatta DB iç ID’si, dış UUID ve durum snapshot’ını ayırın.

### Customer

`entity/Customer.java`. `@Entity @Table(name="customers") @Getter @NoArgsConstructor(access=PROTECTED)`. `@Id @GeneratedValue(IDENTITY)` `Long id`. `@Column` alanları `customerId`, `firstName`, `lastName`, `nationalId`, `email`, `phone`, `birthDate`, `createdDate`, `importJobId`, `importedAt`. Customer ID ve national ID mapping’de unique, kısıt Flyway SQL’indedir. `birthDate` LocalDate, diğer tarihler Instant. Hibernate okuma sırasında alanları doldurur, yazım JDBC ile olur. DB varsayılanlı `importedAt` JPA insert/update dışıdır. Entity yaşam döngüsü persistence context ile sınırlıdır. Getter’lar mapper tarafından kullanılır, kendileri query/transaction başlatmaz. Scalar FK ile ilişki gezinimi yoktur, entity başına eager ilişki yüklemek için sebep oluşmaz.

### ImportError

`entity/ImportError.java`. `@Entity @Table(name="import_errors") @Getter @NoArgsConstructor(access=PROTECTED)`. Identity `id` yanında `importJobId`, `rowNumber`, nullable `customerId`, `errorType`, `errorMessage`, `rawData`, `createdAt`. `@Enumerated(STRING)` hata kodunu isimle eşler. `@JdbcTypeCode(SqlTypes.JSON)` ve `@Column(... columnDefinition="JSONB")` map eşlemesini tarif eder. JDBC insert `rawData` doldurmaz. `createdAt` DB varsayılanlıdır ve ORM sütuna yazmaz. Hibernate yaratır, DTO mapper getter kullanır, kayıt başına mutable entity paylaşılmaz. Hata içeriğini bir CSV satırı tam kopyası olarak saklama kararı gizlilik ve depolama maliyeti getirirdi.

### ImportJobMapper

`mapper/ImportJobMapper.java`. `@Component`, bağımlılık ve field yok, stateless singleton. `public ImportUploadResponse toUploadResponse(ImportJob)` UUID, dosya metadata, PENDING snapshot ve zamanı map eder. `public ImportJobResponse toResponse(ImportJob)` sayaçlar, süre alanları, reason ve ilerlemeyi ekler. `private Double calculateProgress(ImportJob)` total null veya ≤ 0 ise null, aksi halde processed/total yüzdesini iki ondalığa yuvarlayıp 100 ile sınırlar. Tek çağrı O(1), kendisi transaction açmaz. Bilinmeyen ilerlemeyi `0` kabul etmek frontend’e henüz ölçüm olmadığı bilgisini kaybettirir.

### CustomerMapper

`mapper/CustomerMapper.java`. `@Component`, stateless singleton, field/kurucu bağımlılığı yok. `public CustomerResponse toResponse(Customer)` kimlik, e-posta ve telefonu özel metotlarla maskeler, diğer alanları DTO’ya geçirir. `private String maskNationalId(String)` 11 basamak uzunluk kontrolünden sonra son ikiyi tutar, `maskEmail(String)` ilk karakteri ve @ sonrası alanı tutar, `maskPhone(String)` son dördü tutar. Uygun olmayan şekil null döner. Mapper liste çağrısında kayıt başına string üretir. CSV export SQL ile farklı kanal kullanır ve bu mapper’ı çağırmaz. Mülakatta maskelemenin veri erişim yetkilendirmesiyle neden ayrı olduğunu açıklayın.

### ImportErrorMapper

`mapper/ImportErrorMapper.java`. `@Component`, stateless singleton, field/kurucu bağımlılığı yok. `public ImportErrorResponse toResponse(ImportError)` satır numarası, müşteri ID, hata türü/mesaj/time alır, rawData’ya sabit null verir. QueryService çağırır, O(1) mapping ve transaction açmaz. API byte boyutu ve gizlilik açısından map’i doğrudan dışarı vermekten farklıdır.

### PageMapper

`mapper/PageMapper.java`. `@Component`, stateless singleton, field/kurucu bağımlılığı yok. `public <T,R> PageResponse<R> toResponse(Page<T>,Function<T,R>)` `page.getContent().stream().map(mapper).toList()` ile içerik dönüştürür ve page metadata’sını korur. `PageResponse` içerik listesi için defensive copy API’si kullanır. İş sayfa boyu ile orantılıdır, bütün tabloyu uygulamada map etmez. `Page.map` ardından DTO konstrüksiyonu diğer bir yaklaşımdır.

### ApiErrorResponse

`dto/ApiErrorResponse.java`. `Instant timestamp`, status, error, message, path. `GlobalExceptionHandler` tarafından public canonical constructor ile yaratılan record’dur. Getter yerine bileşen erişimcileri, eşitlik ve varsayılan `toString` derleyiciden gelir. Anotasyon/DI/transaction yoktur, HTTP response değeridir ve alan tipleri immutable’dır.

### CustomerCsvRow

`dto/CustomerCsvRow.java`. Record bileşenleri fiziksel rowNumber, sekiz ham string alan ve nullable formatError. Parser public canonical constructor veya `formatError=null` veren sekiz veri alanlı public overload’ı çağırır. `public @Override String toString()` yalnız satır numarasını verir. Processor bu value’yu okur. Spring kapsamı yoktur, referans aldığı String’ler immutable. CSV byte’ları JDBC’ye taşıyan model yerine parser ile normalizasyon arasında kullanılır.

### CustomerResponse

`dto/CustomerResponse.java`. Customer ID, ad, soyad, maskelenen nationalId/email/phone, `LocalDate birthDate`, `Instant createdDate/importedAt`. Canonical constructor `CustomerMapper.toResponse` tarafından çağrılır. Public bileşen erişimcileri JSON mapping’e açıktır. Bean olmayan immutable record, annotations ve custom metot yok. Maskenin kaynağı record yerine mapper’dır.

### CustomerValidationResult

`dto/CustomerValidationResult.java`. `source: CustomerCsvRow`, nullable `customer: ValidatedCustomer`, `errors: List<String>`. Public compact constructor `List.copyOf` ile snapshot alır. `public boolean isValid()` müşteri var ve hata listesi boşsa true. `public static success(CustomerCsvRow,ValidatedCustomer)` boş hata listesi, `failure(CustomerCsvRow,List<String>)` null customer kurar. Processor/validator oluşturur, writer okur. Scope/annotation/transaction yok. Liste kopyası hata sayısıyla büyür, null öğe kabul etmez.

### ImportErrorRecord

`dto/ImportErrorRecord.java`. `rowNumber`, `customerId`, `ImportErrorType errorType`, `errorMessage`. Writer canonical constructor’ı çağırır, JDBC repository erişimcileri ile bind eder. Record DAO’ya ihtiyaç duyduğu alanları taşır, JPA lifecycle kurmaz. Immutable değer, custom metot ve anotasyon yok.

### ImportErrorResponse

`dto/ImportErrorResponse.java`. `rowNumber`, `customerId`, `errorType`, `errorMessage`, `Map<String,Object> rawData` ve `Instant createdAt`. `ImportErrorMapper` canonical constructor’a rawData null verir. Record referansı finaldir, map verilirse otomatik savunma kopyası bulunmaz. Bu nedenle genel sözleşme shallow immutable’dır. Bean/transaction ve custom metot yoktur.

### ImportJobResponse

`dto/ImportJobResponse.java`. UUID jobId, fileName, fileSize, status, total/processed/success/error/duplicate sayıları, progressPercentage, uploaded/started/completed zamanları ve failureReason. Mapper iş ayrıntısı/history için canonical constructor’ı çağırır. Nullable değerler başlangıçta hesaplanmayan bilgiyi taşır. Immutable değer, annotations, DI veya kalıcılık metodu yoktur. Depolama yolu taşınmaz.

### ImportSummaryResponse

`dto/ImportSummaryResponse.java`. UUID jobId, status, total/processed/success/error/duplicate, progressPercentage, successRate, durationMillis. `ImportQueryService.getSummary` canonical constructor’a hesaplanmış oran ve süre verir. Ayrıntı yanıtındaki dosya ve zaman alanları burada alınmaz. Bean veya custom metot yoktur, immutable’dır.

### ImportUploadResponse

`dto/ImportUploadResponse.java`. UUID jobId, fileName, fileSize, status, uploadedAt. `ImportJobMapper.toUploadResponse` oluşturur, controller 202 gövdesi olarak döner. Client UUID ile daha sonra job state’i sorgular. Immutable record, annotations ve custom metot yok, DB sorgusu yapmaz.

### PageResponse

`dto/PageResponse.java`. Generic record `PageResponse<T>`. Bileşenler `List<T> content`, page, size, totalElements, totalPages, first, last. Public compact constructor `List.copyOf(content)` ile değiştirilemez liste kurar, elemanların daha derin nesne durumunu kopyalamaz. `PageMapper` oluşturur. Scope/annotation/transaction yok, liste girdisinin boyuna göre kopya maliyeti vardır.

### ValidatedCustomer

`dto/ValidatedCustomer.java`. Fiziksel rowNumber, Customer ID, ad, soyad, National ID, e-posta, telefon, LocalDate birthDate ve Instant createdDate. `CustomerValidator` canonical constructor’a normalize değerleri verir, writer ve JDBC repo erişimcilerle okur. `public @Override String toString()` yalnız rowNumber gösterir. Immutable ve Java tarafından yaratılan ara değer, Spring scope veya transaction yok. Ham CSV ve tipli kalıcılık arasında normalizasyon sözleşmesini taşır.

### ImportJobStatus

`enums/ImportJobStatus.java`. Enum sabitleri PENDING, PROCESSING, COMPLETED, PARTIALLY_COMPLETED ve FAILED. Özel alan/metot/anotasyon yok. JVM başlatır ve immutable enum referansları paylaşılır. `ImportJob` mapping ve DTO’lar tüketir, `ImportJobBatchRepository` SQL’i aynı adlarla iş durumunu değiştirir. Framework `BatchStatus` tek başına bu iş sözleşmesini temsil etmez.

### ImportErrorType

`enums/ImportErrorType.java`. `VALIDATION_ERROR`, `INVALID_FORMAT`, `DUPLICATE_CUSTOMER`. JVM’nin yönettiği enum, özel field/anotasyon/metot yok. Writer sınıflandırır, JDBC `name()` ile yazar ve JPA `EnumType.STRING` ile okur. Enum adını değiştirmek SQL/JSON uyumluluğuna ve mevcut satırlara etki edebilir.

### InvalidFileException

`exception/InvalidFileException.java`. `RuntimeException` alt sınıfı, `private static final long serialVersionUID=1L`, annotations ve DI yok. Public `InvalidFileException(String)` ve `InvalidFileException(String,Throwable)` üst kurucuya bağlanır. Dosya/başlık kuralı reddini taşıyan throw başına nesnedir. HTTP isteğinde advice 400 verir, worker’da launcher işi başarısız duruma taşır. Transaction’a etkisi fırlatıldığı sınırdan gelir.

### FileStorageException

`exception/FileStorageException.java`. RuntimeException, `serialVersionUID` sabiti ve public `(String)`/`(String,Throwable)` kurucuları. FileValidator ve FileStorageService I/O hatasını bağlamıyla taşır, HTTP advice genel 500 mesajı döner ve ayrıntıyı sunucuda loglar. Nesne throw sırasında yaratılır, bean ve scope yok. Dosya sistemi etkileri DB rollback ile geri alınmaz.

### ResourceNotFoundException

`exception/ResourceNotFoundException.java`. RuntimeException, `serialVersionUID` ve tek public `ResourceNotFoundException(String)`. Job lookup empty olduğunda Query/Export servisi oluşturur, MVC advice 404 döner. Anotasyon/DI ve paylaşılabilir bileşen lifecycle’ı yok. Throw alternatifi `Optional`’ı controller’a taşımak olur, ortak hata yerleştirme kuralını çoğaltabilir.

### GlobalExceptionHandler

`exception/GlobalExceptionHandler.java`. `@RestControllerAdvice`, `@Slf4j`, logger dışında alan/constructor dependency yok, singleton. Her public handler `@ExceptionHandler` ile exception tipi ve `HttpServletRequest` alıp `ResponseEntity<ApiErrorResponse>` verir.

| Metot | Sonuç |
|---|---|
| `handleInvalidFile(InvalidFileException,HttpServletRequest)` | 400 + exception mesajı. |
| `handleNotFound(ResourceNotFoundException,HttpServletRequest)` | 404 + exception mesajı. |
| `handleFileStorage(FileStorageException,HttpServletRequest)` | Server log + genel 500. |
| `handleMaxUploadSize(MaxUploadSizeExceededException,HttpServletRequest)` | 413 ve dosya limiti mesajı. |
| `handleMissingFile(MissingServletRequestPartException,HttpServletRequest)` | 400 ve zorunlu part mesajı. |
| `handleTypeMismatch(MethodArgumentTypeMismatchException,HttpServletRequest)` | 400 ve geçersiz parametre mesajı. |
| `handleUnexpectedError(Exception,HttpServletRequest)` | Spring `ErrorResponse` ise onun HTTP status kodunu kullanır ve genel mesaj verir. Diğer exception’ı loglar ve genel 500 döner. |

`private ResponseEntity<ApiErrorResponse> buildResponse(HttpStatusCode,String,HttpServletRequest)`, status, reason phrase, mesaj, anlık UTC zaman ve request URI’yi ortak kasa yapar. MVC resolver çağırır, transaction kurmaz. Worker’ın kendi exception yolunu MVC advice işlemez. `ProblemDetail` formatı standartlaşma alternatifi olur, mevcut API hata sözleşmesini değiştirir.

### Test sınıfları

Her test dosyası `src/test/java/com/dataflow/customerimport/` kökü içindedir. JUnit veya Spring Test yönetimi ile çalışırlar. Üretim scope’ları için test ayağa kaldırılması veya mock override ayrı koşuldur. Tam test akışı Bölüm 21’dedir.

| Test dosyası | Yaşam döngüsü, bağımlılık ve görev |
|---|---|
| `CustomerImportServiceApplicationTests.java` | `@SpringBootTest`, `@Import(TestcontainersConfiguration.class)`, package-private `@Test void contextLoads()`. Boot bean grafiğinin açılabilme smoke testi. |
| `TestcontainersConfiguration.java` | `@TestConfiguration(proxyBeanMethods=false)`. Package-private `PostgreSQLContainer postgresContainer()` `@Bean @ServiceConnection` ile PostgreSQL 18 test bağlantısını sağlar. |
| `TestCustomerImportServiceApplication.java` | `public static void main(String[] args)` test bootstrap’ıdır, Boot main girişine test container config’ini ekler. |
| `controller/ImportControllerTest.java` | `@WebMvcTest` + `@Autowired MockMvc`, üç servis `@MockitoBean`. Upload, eksik part, history/detail, müşteri/hata/summary, invalid UUID/404, iki tip streaming attachment. `streamsCsvAttachment(String)` parametriktir. |
| `integration/CustomerImportIntegrationTest.java` | Tam Boot context web server olmadan, container import’u, `@TempDir` ve `@DynamicPropertySource`. Service injection ve üç `@MockitoSpyBean`. Persist/export ve commit sonrası silme, iki worker national ID yarışı, failed chunk rollback, dosya okuma hatası, başlık reddi testleri. |
| `service/FileStorageServiceTest.java` | `@BeforeEach void setUp()` depolama properties ve servisi kurar. `@TempDir`, üç `@Test` ile UUID store/delete, bozuk stream’de geçici dosya temizliği, root dışı yol reddi. |
| `batch/reader/CsvReaderTest.java` | `@TempDir` ve üç `@Test`; BOM/quoted field/EOF, header sırası, kolon hatasından sonra okuma. |
| `batch/processor/CustomerItemProcessorTest.java` | Validator Mockito mock’udur. İki `@Test`; format hatasında validator çağrılmaz, geçerli formatta validator sonucu döner. |
| `batch/writer/CustomerItemWriterTest.java` | Üç repository mock’u, `@Test void recordsValidationErrorsAndBothKindsOfDuplicates()`. Writer sonuçları ve sayaç güncelleme argümanları. |
| `validation/CustomerValidatorTest.java` | Gerçek validator ve NationalIdValidator ile üç `@Test`; normalizasyon, hata biriktirme, gelecekteki doğum tarihi. |
| `validation/NationalIdValidatorTest.java` | İki `@ParameterizedTest`, `@ValueSource` ve `@NullAndEmptySource` ile geçerli ve geçersiz checksum/format. |


Her üretim dosyasının tam yolu, `src/main/java/com/dataflow/customerimport/` köküne aşağıdaki dosya adını ekleyerek bulunur. Tam paket adı da `com.dataflow.customerimport` ile ilgili alt dizinin noktalı birleşimidir. Örneğin `batch/reader/CsvReader.java` paketi `com.dataflow.customerimport.batch.reader` olur. Test sınıfları için karşılık gelen kök `src/test/java/com/dataflow/customerimport/` dizinidir. İmza açıklamalarında `public` dış çağrı sözleşmesini, `private` sınıf içi yardımcıyı gösterir. Lombok ile üretilen alan metotları ve record’un bileşen erişimcileri ilgili sınıfın girişinde açıklanır.

Singleton servis, mapper, validator ve controller’lar varsayılan olarak Spring container tarafından yaratılır. Çağrıya özgü veriyi yerel değişkenlerde tutmaları eşzamanlı isteklere uygun tasarımdır. Singleton kapsamı kendi başına thread safety garantisi değildir. Repository ve transaction proxy’leri Spring tarafından yönetilir. Entity’ler Hibernate tarafından okuma sırasında, `ImportJob` ayrıca uygulama tarafından oluşturulur. Değer nesneleri Spring bean değildir. Özel metotlar için transaction, varsa dış çağrıdaki proxy veya Batch step sınırından gelir.

### CustomerImportServiceApplication

`CustomerImportServiceApplication.java`. Kök pakette `@SpringBootApplication` ile uygulamayı ve tarama sınırını tanımlar. Açık kurucu ve instance field yoktur. `public static void main(String[] args)`, `SpringApplication.run(CustomerImportServiceApplication.class, args)` çağırır, dönüşü kullanmaz. JVM giriş noktasıdır ve context başlatma hatası çalıştırmanın başlangıçta kesilmesine neden olur. Manuel Servlet konteyneriyle karşılaştırmada Boot’un sunucu ve bean yaşam döngüsünü üstlenmesini anlatın. Bu metot HTTP request başına çağrılmaz.

### ImportController

`controller/ImportController.java`. `@RestController`, `@RequestMapping("/api/imports")`, `@RequiredArgsConstructor`. Final bağımlılıklar `ImportJobService`, `ImportQueryService`, `CsvExportService`. HTTP sözleşmesini iş akışından ayıran state tutmayan singleton’dır.

| Public metot | İşlem ve sonuç |
|---|---|
| `upload(MultipartFile): ResponseEntity<ImportUploadResponse>` | `@PostMapping` ve `@RequestParam("file")` ile upload alır, service sonucu 202 body olarak döner. İşlem sonunu beklemez, doğrulama/kopyalama/kayıt senkrondur. |
| `getJobs(int,int): PageResponse<ImportJobResponse>` | `@GetMapping` ile page=0, size=20 varsayılanlarından history sorgular. |
| `getJob(UUID): ImportJobResponse` | `@PathVariable` ile bağlanan iş UUID’sini servise verir, yoksa service exception üretir. |
| `getCustomers(UUID,int,int): PageResponse<CustomerResponse>` | İthalatın müşteri sayfasını getirir. |
| `getErrors(UUID,int,int): PageResponse<ImportErrorResponse>` | İthalatın hata sayfasını getirir. |
| `getSummary(UUID): ImportSummaryResponse` | Sayaç, başarı yüzdesi ve süre DTO’sunu döner. |
| `exportCustomers(UUID), exportErrors(UUID): ResponseEntity<StreamingResponseBody>` | Önce `getJob` ile UUID doğrulanır, ardından servis çağrısı yapan callback oluşturulur. HTTP 200, UTF-8 CSV ve job UUID’li attachment adı kurulur. |

Get endpoint’lerinin DTO dönüşü Spring message converter ile JSON’a çevrilir. UUID dönüşüm hatası handler’a ulaşır ve 400 olur. Streaming callback daha sonra MVC async yürütmesinde çalışır. Yanıt başlıkları commit edilirse sonraki bir I/O hatası kısmi sonuç olarak görünebilir. Büyük export’ta servis bağlantısı ve yanıt süresi normal liste uçlarından farklıdır. Test için transport ve iş servisini bu ayrım üzerinden mock’lamak mümkündür. Mülakatta “ön kontrol ve asıl export neden iki job sorgusu yapar?” sorusunu erken HTTP 404 ve transaction bağlamı üzerinden tartışın.

### CustomerController

`controller/CustomerController.java`. `@RestController` ve `@RequiredArgsConstructor` ile `queryService` final alanı alınır. `public getCustomers(int page,int size): PageResponse<CustomerResponse>` GET `/api/customers` çağrısında varsayılan 0 ve 20 ile global müşteri sayfasına gider. Kalıcı durum tutmaz, transaction QueryService sınırında başlar. Yük altında pagination ve masking maliyeti alt katmandadır. Aynı işi `ImportController` içine eklemek mümkündür, kaynak URI’si ve controller sorumluluğu ayrımı zayıflar.

### ImportJobService

`service/ImportJobService.java`. `@Service`, `@RequiredArgsConstructor`, `@Slf4j`. Final alanlar `fileValidator`, `fileStorageService`, `importJobRepository`, `importJobMapper`, `jobLauncherService`. Yönetilen singleton’dır, istek başına dosya bilgisi metodun yerel değişkenindedir.

`public upload(MultipartFile): ImportUploadResponse`, güvenli görüntüleme adını alır, `UUID.randomUUID()` ile kimlik üretir, dosyayı disk servisine kopyalatır ve `new ImportJob` ile PENDING entity oluşturur. `saveAndFlush` hata verirse dosya tutulur ve hata üst katmana çıkar. Başarılı kayıttan sonra `launch(id, storagePath)` çağrılır ve kayıt anındaki entity DTO’ya çevrilir. Dışta `@Transactional` yoktur, normal girişte repository işleminin dönüşü tamamlandıktan sonra worker’ı başlatır. `flush` tek başına commit değildir. Dış bir transaction’a alınırsa görünürlük sırası değişebilir. Büyük upload süresi disk kopyası nedeniyle hâlâ önemlidir. Transactional outbox ve disk telafisi, DB kaydı ve iş teslimi arası kesinti penceresini değiştirebilecek alternatiflerdir. 202 dönen snapshot’ın worker’ın daha yeni durumunu yansıtmayabileceğini açıklayın.

### ImportJobLauncherService

`service/ImportJobLauncherService.java`. `@Service`, `@Slf4j`. Açık public kurucu final `jobOperator`, `customerImportJob`, `taskExecutor`, `jobRepository`, `storageService`, `csvReaderService` alanlarını alır. Executor parametresindeki `@Qualifier("importTaskExecutor")` tanımlı pool’u seçer. Singleton’da iş başına değişkenler yereldir.

- `public void launch(long importJobId, String storagePath)` iş teslimi için `taskExecutor.execute` çağırır. Runtime hata halinde loglar ve `markFailedIfPending` çağırır. Kuyruk, içerik yerine kimlik ve storage path taşıyan callback tutar. Fail güncellemesi de hata verirse bu çağrı HTTP tarafına çıkabilir.
- `private void processJob(long importJobId,String storagePath)` PENDING → PROCESSING kapısını `markProcessing` ile atomik alır. Yol çözümü ve CSV sayımından sonra toplamı yazar. `JobParametersBuilder` iki parametre oluşturur. `JobOperator.start` worker içinde senkrondur. Yalnız `BatchStatus.COMPLETED` olumlu teknik sinyal sayılır. İş durumu için `markFinished` ayrıca sayaçları değerlendirir. Exception halinde `markFinished(false,...)` ve `markFailedIfPending` ile hata durumunu yazmaya çalışır, sorun devam ederse loglar. Başarılı/parsiyel job UUID’si gelirse `storageService::delete` çağrılır.

Dosya sayımı ve batch dosyayı tekrar okur, diskin işi artar. Bütün worker metodu tek transaction değildir. Queue dayanıklılığı ve uzun süre `PROCESSING` kurtarması için farklı bir iş teslimi mekanizması gerekir. Mülakatta worker başarısı ile iş durumu arasındaki ikinci kontrolü SQL’den gösterin.

### ImportQueryService

`service/ImportQueryService.java`. `@Service`, `@RequiredArgsConstructor`, sınıf düzeyinde `@Transactional(readOnly = true)`. Final bağımlılıklar `importJobRepository`, `customerRepository`, `importErrorRepository` ve `importJobMapper`, `customerMapper`, `importErrorMapper`, `pageMapper`. Spring’in yönettiği singleton’ın dış public metotları transaction proxy’sinden geçer.

| Metot | İşlem, çağrı ve sonuç |
|---|---|
| `public getJobs(int,int): PageResponse<ImportJobResponse>` | `findAll(Pageable)`, `uploadedAt DESC, id DESC`, DTO map. Geçmiş listesine bağlanır. |
| `public getJob(UUID): ImportJobResponse` | `findJob` ve job mapper, ayrıntı endpoint’i ve export ön kontrolünde kullanılır. |
| `public getCustomers(UUID,int,int): PageResponse<CustomerResponse>` | UUID’den iç ID, ID’ye göre `findByImportJobId`, ascending row `id`, müşteri mapper maskesi. |
| `public getCustomers(int,int): PageResponse<CustomerResponse>` | Global `findAll`, `id DESC`, aynı mapper. |
| `public getErrors(UUID,int,int): PageResponse<ImportErrorResponse>` | UUID çözümü, `rowNumber ASC`, hata mapper. |
| `public getSummary(UUID): ImportSummaryResponse` | Tek job satırından ilerleme, başarı oranı = success / processed × 100, iki ondalık. İş başlamadıysa süre null. Başladıysa completion veya şimdiye kadar milisaniye. |
| `private findJob(UUID): ImportJob` | Optional UUID sorgusu. Boşsa `ResourceNotFoundException`. |
| `private createPageable(int,int,Sort): Pageable` | Page ≥ 0, size 1–200 ve çağıranın sort bilgisiyle `PageRequest`. |

Sayfalama DB’ye dönen içerik boyutunu sınırlar. `Page` toplam sayısı için count yürütülebilir. Derin offset veya yoğun polling yük altında count ve sıralama maliyeti oluşturur. Cursor ve toplam sayısız `Slice` olası alternatiflerdir. `readOnly` kaynak sürücüsüne bir işarettir, farklı isteklerde otomatik sabit snapshot vermez.

### FileStorageService

`service/FileStorageService.java`. `@Service`, `@RequiredArgsConstructor`, `@Slf4j`. Final `properties` referansı upload klasörü bağlamını verir. Singleton’da istek yolları yerel tutulur. Yazılan dosyanın adı UUID’ye dayanır.

| Metot | İşlem, hata ve maliyet |
|---|---|
| `public store(MultipartFile,UUID): String` | Klasörü oluşturur, aynı klasörde UUID’den türetilen geçici dosya açar, input stream’i `Files.copy` ile kopyalar, `Files.move` ile hedefe alır. IOException → `FileStorageException`. `finally` geçici yolu silmeye çalışır. Sonuç, göreli saklama adıdır. |
| `public delete(UUID): void` | UUID’den hedef yolunu bulur ve silmeyi dener. |
| `public getStorageDirectory(): Path` | Properties’den yolu okur, mutlak ve normalize path döner. |
| `public resolvePath(String): Path` | Root ile birleştirip normalize eder, root dışında görünüyorsa `IllegalArgumentException`. Kontrol sözcükseldir ve sembolik bağlantı doğrulaması yapmaz. |
| `private deleteQuietly(Path): void` | Null ise döner, varsa siler, IO hatasını loglar. |

Dosya I/O’su DB transaction’ına katılmaz. Kopyalama byte array yerine stream ile yapılır ama disk bandwidth ve alan tüketimi dosya boyutuna göre büyür. Açık atomik move seçeneği ve daha sıkı disk/izin modeli olası geliştirme konularıdır. UUID’li fiziksel ad ile kullanıcıya gösterilen dosya adı arasındaki farkı anlatın.

### CsvReaderService

`service/CsvReaderService.java`. Alan ve dependency yok, `@Service` ile singleton. `public open(Path): CsvReader throws IOException` her çağrıda yeni kaynak nesnesi oluşturur ve sahipliği çağırana verir. `public countRecords(Path): long throws IOException` try-with-resources içinde EOF’a kadar `read` çağırır, format hatası taşıyan satırları da sayar ve sıfır kayıtta `InvalidFileException` üretir. Launcher thread’i çağırır. O(n) parse işi ve sınırlı akış belleği için dosya üzerinde tam geçiş yapar. İlk geçişi kaldırmak ilk işlemi öne çeker, fakat başlangıçtaki total bilinmez ve ilerleme formülü değişir.

### CsvExportService

`service/CsvExportService.java`. `@Service`, `@RequiredArgsConstructor`. Final `jdbcTemplate`, `importJobRepository`. Singleton instance çalışır, writer ve sorgu handler’ları metot çağrısına aittir.

- `public void exportCustomers(UUID, OutputStream) throws IOException` ve `public void exportErrors(UUID, OutputStream) throws IOException`, `@Transactional(readOnly=true)` taşır. İş için UUID’den iç ID çözer, biri müşteri alanlarını `id`, diğeri hata alanlarını `row_number` ile sıralayan SQL’i ve CSV başlıklarını `export` yardımcısına verir.
- `private void export(String sql,long importJobId,String[] headers,OutputStream) throws IOException`, UTF-8 writer, BOM ve `CSVPrinter` oluşturur. Prepared statement’ın ID’sini bağlar ve `setFetchSize(1000)` der. ResultSet callback her kolonu `sanitize` ederek print eder. `UncheckedIOException` açılıp checked IOException olarak iletilir. Kaynak try-with-resources ile kapanır.
- `private String sanitize(String)`, null için boş string, sol whitespace sonrasında `=+-@` ile başlayan değer için apostrof öneki döner. CSV tırnak kaçışından ayrı bir spreadsheet önlemidir ve `+` ile başlayan telefon alanının export görünümünü değiştirir. `private ImportJob findJob(UUID)` bulunmazsa `ResourceNotFoundException`.

Streaming bütün export listesini JVM’ye yüklemekten kaçınır. Cursor/fetch tutumu JDBC sürücüsüne ve transaction şartlarına bağlıdır. Yavaş istemci connection’ı uzun süre meşgul edebilir. Büyük indirmeyi önce dosyaya hazırlamak HTTP bağlantısı ve query ömrünü ayırabilir, disk ve yaşam döngüsü ekler.

### BatchExecutorConfig

`config/BatchExecutorConfig.java`. `@Configuration`, alan yok. `public importTaskExecutor(int parallelFiles,int queueCapacity): ThreadPoolTaskExecutor`, `@Bean("importTaskExecutor")` ve parametre `@Value` ile core = max, queue, thread name ve kapanış bekleme değerlerini kurar. Boot bu singleton’ın init/shutdown yaşam döngüsünü yürütür. Varsayılanlar 3, 20, `csv-import-` ve 60 saniye bekleme ayarıdır. Varsayılan red davranışı doygunlukta devreye girer. Executor eşzamanlı teslim için tasarlanır, teslim edilen işin thread-safe olmasını garanti etmez. Auto-configured varsayılan executor veya mesaj broker’ı seçimi kuyruk politikasını değiştirir.

### CustomerImportBatchConfig

`config/CustomerImportBatchConfig.java`. `@Configuration`, field yok, bean bağımlılıklarını parametre olarak alır. Job ve step singleton tanımdır, çalışma durumu framework execution nesnelerinde yaşar.

| Public fabrika metodu | Üretim ve sınır |
|---|---|
| `customerItemReader(String,FileStorageService): CustomerItemReader` | `@Bean @StepScope`, `@Value("#{jobParameters['storagePath']}")` ile dosyayı step açılırken çözer ve yeni reader üretir. |
| `customerItemWriter(Long,CustomerBatchRepository,ImportErrorBatchRepository,ImportJobBatchRepository): CustomerItemWriter` | `@Bean @StepScope`, geç bağlanan `importJobId` ve üç repo ile writer üretir. |
| `customerImportStep(JobRepository,PlatformTransactionManager,CustomerItemReader,CustomerItemProcessor,CustomerItemWriter,int): Step` | `@Bean`, son parametre `@Value`. `StepBuilder` ile generic giriş ve çıkış tipleri, chunk boyu, transaction manager ve bileşenleri bağlar. |
| `customerImportJob(JobRepository,Step,CustomerImportJobListener): Job` | `@Bean`, `JobBuilder` ile listener ve ilk/tek step tanımlanır. |

Bileşenlerin yanlış scope’a alınması reader state’i ve job ID’sinin paylaşılmasına yol açar. `@StepScope` proxy hedefi step çalışma bağlamına göre seçer. Aynı dosya içi paralellik, ayrı reader state ve bölümleme stratejisi gerektirir. Bu config dosyalar arasında dış executor ile paralellik kurar.

### FileStorageProperties

`config/FileStorageProperties.java`. `@Component`, `@ConfigurationProperties(prefix="app.storage")`, Lombok `@Getter`/ `@Setter`. `uploadDir="uploads"` ve `maxFileSize=DataSize.ofMegabytes(256)` alanları Spring Boot binder tarafından override edilebilir. Kurucu bağımlılığı yok, yönetilen singleton. Getter’lar `FileStorageService` ve `FileValidator` tarafından kullanılır. Setter’lar binding için vardır. Başlangıç sonrası config sabit varsayımıyla kullanılır, eşzamanlı canlı mutasyon için özel senkronizasyon içermez. Birkaç bağımsız `@Value` yerine tipli tek config nesnesidir.

### CsvReader

`batch/reader/CsvReader.java`. Spring anotasyonu yok, `AutoCloseable` uygular ve `close` üzerinde `@Override` vardır. Final `CSVParser parser` ve `Iterator<CSVRecord> iterator` tek dosyanın ilerleme durumunu tutar. Static `HEADER_SCAN_BYTES=4096`, `EXPECTED_HEADERS` ve `FORMAT` sabitleri paylaşılır. Instance stream state içerir ve thread-safe değildir.

- `public CsvReader(Path) throws IOException` UTF-8 `Files.newBufferedReader` açıp private `CsvReader(BufferedReader)` kurucusuna verir. Private kurucu BOM okur, Commons CSV parser’ı açar, `private void validateHeaders(CSVParser)` ile tam sıralı başlık eşitliğini kontrol eder. Hata halinde parser veya reader kapanır, ikincil close hatası suppressed olarak eklenir.
- `public static void validateHeader(InputStream) throws IOException` en çok 4096 byte okur, CR/LF’ye kadar ilk fiziksel satırla geçici bir reader kurup kapatır. Çok uzun başlık veya parse/başlık hatası `InvalidFileException`. Input stream sahipliği `FileValidator` tarafındadır.
- `public CustomerCsvRow read()`, fiziksel satır başlangıcını parser ilerlemeden önce hesaplar. EOF için null, kolon sayısı yanlışsa `formatError` taşıyan DTO, aksi halde 8 string alanı döner. Parser sözdizimi hatası satır DTO’suna dönüşmek zorunda değildir ve üst akışı durdurabilir. `public void close() throws IOException` parser ve arkasındaki reader’ı kapatır.

`Files.readAllLines` veya split tabanlı yaklaşım quote/multiline işlemesini ve bellek profilini bozar. Tek dev CSV kaydı yine heap’te genişleyebilir. `CsvReaderService` sayım için, `CustomerItemReader` işleme için ayrı instance açar.

### CustomerItemReader

`batch/reader/CustomerItemReader.java`. `@RequiredArgsConstructor`, final `Path filePath`, mutable `CsvReader csvReader` ve `long readCount`, checkpoint anahtarı `customer.reader.read.count`. Spring Batch config tarafından StepScope hedefi olarak oluşturulur, `ItemStreamReader<CustomerCsvRow>` sözleşmesini uygular. Tek yürütme state’i nedeniyle paylaşımlı kullanıma uygun değildir.

- `public void open(ExecutionContext)`: parser açar, checkpoint count’u alır ve o kadar mantıksal kaydı yeniden okur. Sayaç dosya boyunu aşarsa veya okuma açılışı bozulursa kapatır ve `ItemStreamException` üretir.
- `public CustomerCsvRow read()`: işlenebilir bir DTO geldiyse sayı artar, null EOF demektir. `public void update(ExecutionContext)`: checkpoint anahtarına sayıyı yazar. `public void close()`: varsa parser kapanır, IOException → `ItemStreamException`, field null yapılır.

Bu public metotlarda `@Override` vardır ve çağıran Batch framework’üdür. Checkpoint replay maliyeti O(başarılı kayıt sayısı) olabilir. Byte offset seek için decoder, multiline ve CSV kayıt sınırı gibi ek doğruluk koşulları gerekir. Merge edilmemiş checkpoint’in işlenmiş kalıcı veriye eşit kabul edilemeyeceğini açıklayın.

### CustomerItemProcessor

`batch/processor/CustomerItemProcessor.java`. `@Component`, `@RequiredArgsConstructor`, final `CustomerValidator`. Singleton’dır, `ItemProcessor<CustomerCsvRow,CustomerValidationResult>` uygular. `public @Override process(CustomerCsvRow): CustomerValidationResult` format hatası varsa `failure(item,List.of(...))` oluşturur. Diğer durumda `validate` çağırır. Bozuk alan beklenen iş sonucudur, throw veya null ile filtrelenmez, bu sayede Writer ilgili hata satırını yazar. Batch chunk çağırır, metot bağımsız transaction açmaz. CPU ve allocation maliyeti satır başıdır. Mülakatta line number ve invalid classification bilgisinin output DTO’da neden taşındığını gösterin.

### CustomerItemWriter

`batch/writer/CustomerItemWriter.java`. `@RequiredArgsConstructor`, final `importJobId`, `customerRepository`, `errorRepository`, `jobRepository`. `ItemWriter<CustomerValidationResult>` uygulaması ve step kapsamı vardır, hedefi config oluşturur. Bean’in üstünde mutable chunk state bulunmaz.

`public @Override void write(Chunk<? extends CustomerValidationResult>)` geçerli aday, hata listesi ve görülen Customer ID kümesini lokale alır. Format/validasyon sonucunu hata tipine çevirir, chunk içinde ikinci aynı Customer ID’yi eler. Adayları persist ettirir ve SQL `RETURNING` kümesinde görünmeyenleri mükerrer sayar. Hataları yazar, iş sayaçlarını günceller. `private ImportErrorRecord duplicateError(ValidatedCustomer)` fiziksel satır, ID ve standart duplicate mesajını oluşturur. Batch step transaction’ında müşteri, hata ve sayaç yazıları birlikte yürür. DB hatası yayılırsa ilgili chunk rollback olur. İşlem listeleri chunk ile orantılıdır. Aynı customer ID’ye sahip ilk aday DB’de national ID nedeniyle reddedilirse ikinci aday in-memory elemede tutulmaz. Bu davranışın iş kuralı olarak mı amaçlandığını kod tek başına söylemez.

### CustomerImportJobListener

`batch/listener/CustomerImportJobListener.java`. `@Component`, `@Slf4j`, iş state’i tutan instance field yoktur. `JobExecutionListener` singleton’ı. `public @Override void beforeJob(JobExecution)` parametreden UUID olmayan iç `importJobId` alır ve loglar. `public @Override void afterJob(JobExecution)` iş başlangıç kimliğiyle Batch status loglar. Çağrı sayısı satır başı yerine job başı ve sonudur, DB transaction kurmaz. Kalıcı iş durumu ve temizliği listener’a taşımak mümkündür, mevcut servis bunu açıkça `JobOperator.start` dönüşü sonrasında yapar.

### FileValidator

`validation/FileValidator.java`. `@Component`, `@RequiredArgsConstructor`, final `FileStorageProperties properties`. Stateless kullanımlı singleton. `public String validate(MultipartFile)`, null/empty, size, orijinal ad, basename, kontrol karakteri, uzunluk ve case-insensitive `.csv` kontrolü yapar. `Locale.ROOT` platform diline bağlı extension dönüşümünü engeller. Input stream’i açıp `CsvReader.validateHeader` çağırır. Kural hatası `InvalidFileException`, stream I/O hatası `FileStorageException`. Güvenli görüntüleme adını döner, fiziksel ad üretmez. Başlık istekte sınırlı byte ile kontrol edilir. İçerik tipine güvenmek daha az kod gerektirebilir, başlık sırası ve gerçek CSV içeriği hakkında sınırlı kanıt verir.

### CustomerValidator

`validation/CustomerValidator.java`. `@Component`, `@RequiredArgsConstructor`. Final `NationalIdValidator` ve static `EMAIL_PATTERN`, `PHONE_UTIL`, `BUSINESS_ZONE`. Hatalar `validate` çağrısının yerel listesinde tutulduğu için singleton Processor paylaşabilir.

| Metot | İşlev |
|---|---|
| `public validate(CustomerCsvRow): CustomerValidationResult` | Bütün alan kontrollerini çağırır, hataları toplar. Başarıda strip edilmiş string’ler ve normalize edilmiş tarih/telefonla yeni `ValidatedCustomer` üretir. |
| `private validateRequired(String,String,int,List<String>): void` | Zorunlu ad/ID’leri boşluk ve uzunluk sınırıyla denetler. |
| `private validateNationalId(String,List<String>): void` | Boşluk kontrolü, strip ve checksum validator’a delegasyon. |
| `private validateEmail(String,List<String>): void` | 254 karakter ve regex; adresin çalıştığını sorgulamaz. |
| `private validatePhone(String,List<String>): String` | TR parse, extension ve validity kontrolü, E.164 dönüşü veya hata ve null. |
| `private validateBirthDate(String,List<String>): LocalDate` | ISO tarih, İstanbul’da bugünden ileri olmama veya hata ve null. |
| `private validateCreatedDate(String,List<String>): Instant` | ISO-8601 instant parse, eksik/format durumunda hata ve null. |

Number/date parse exception’ları beklenen hatalara dönüşür, DB işlemi yoktur. Satır başı validasyon özellikle regex ve telefon parse ile CPU kullanır. Bean Validation alan kısıtını ifade edebilir, telefon ve tip dönüşümü için yine yardımcı gerekir. Zaman sınırına yakın testler için enjekte edilen `Clock` düşünülebilir.

### NationalIdValidator

`validation/NationalIdValidator.java`. `@Component`, alan ve dependency yok. `public boolean isValid(String nationalId)` 11 ASCII basamak ve sıfır olmayan ilk basamak kontrolü yapar. İlk dokuz basamakta odd/even ve toplam hesaplar. Onuncu basamak `floorMod(7*odd-even,10)`, on birinci toplamın 10’a kalanıdır. Sonuç boolean, istisna ile hata mesajı taşımaz. Stateless singleton, DB veya dış kimlik doğrulama servisi kullanmaz. Uzunluk sabit olduğu için normal girdide O(1) iş yapar, regex her çağrıda oluşturulabilir. Ön derlenmiş Pattern veya açık ASCII döngüsü alternatifidir. Checksum gerçek bir kişiye aidiyeti doğrulamaz.

<a id="bolum-6"></a>

## Bölüm 6 — Java, Spring, Jakarta ve test anotasyonları

Anotasyon (annotation) program öğesine iliştirilen metadata’dır. Etkisini kavramak için onu kimin hangi aşamada okuduğunu sorun. Örneğin Java derleyicisi `@Override` kontrolü, Lombok annotation processor’ı kurucu üretimi, Spring MVC route keşfi, Hibernate ise tablo ve sütun eşlemesi yapar. Aşağıdaki tablolar üretim ve test kaynaklarında görülen anotasyonları kapsar. Sınıf adları Bölüm 5’teki tam yol envanterine karşılık gelir.

### Boot ve bean wiring

| Anotasyon ve kütüphane | Kaynaktaki kullanımı ve çalışma biçimi |
|---|---|
| `@SpringBootApplication` · Spring Boot | `CustomerImportServiceApplication`. `@SpringBootConfiguration`, `@EnableAutoConfiguration`, `@ComponentScan` birleşimi. Boot configuration kaynak sınıfı, classpath/bean/property koşullu config’ler ve paket taraması başlar. Elle aynı üç iş kurulmazsa servis grafiği ve otomatik altyapı bu şekilde oluşmaz. |
| `@Configuration` · Spring Context | `BatchExecutorConfig` ve `CustomerImportBatchConfig`. Bean tanımı içeren sınıf; varsayılan full configuration davranışı sınıfı proxy’leyerek varsa bean metodu iç çağrılarına container semantiği verir. Buradaki wiring metot parametreleriyle yürür. `@Component` genel bileşen işaretidir. |
| `@Bean` · Spring Context | `BatchExecutorConfig.importTaskExecutor`, Batch config’in reader/writer/step/job metotları ve test `postgresContainer`. Fabrika dönüşünü container’a kaydeder, parametreler çözülür, init/destruction yönetilir. Sadece `new` ile aynı nesne Spring lifecycle’ında görünmez. |
| `@Component` · Spring Context | `FileStorageProperties`, dört mapper, üç validator, `CustomerItemProcessor`, `CustomerImportJobListener`. Tarayıcıda değil Boot context’in component scan’inde sınıf bean adayı olur. Bu işaret veya alternatif explicit registration olmadan constructor resolution bu elemanları bulamaz. |
| `@Service` · Spring Context | `ImportJobService`, `ImportJobLauncherService`, `ImportQueryService`, `FileStorageService`, `CsvReaderService`, `CsvExportService`. Component stereotype, uygulama hizmeti rolünü gösterir. Kendi başına transaction açmaz. Bean tanımı kaldırılırsa controller veya launcher enjeksiyonu eksik kalır. |
| `@Repository` · Spring Context | Üç JDBC repo ve üç Spring Data JPA interface’i. Stereotype ile JDBC sınıfları taranır ve uygun persistence exception translation altyapısına aday olur. `JdbcTemplate` zaten SQLException çevirisi yapar. Spring Data interface’i için implementation’ı repository factory üretir. Interface’e sınıf örneği yaratılmaz. |
| `@Value` · Spring Beans | İki config sınıfındaki pool, queue ve chunk `${...}` property placeholder’ları ve scoped reader/writer için `#{jobParameters[...]}` SpEL. İkincisi aktif step sırasında çözülür. `@ConfigurationProperties` tek örnek değeri yerine prefix altındaki bir config grubunu bağlar. |
| `@Qualifier` · Spring Beans | `ImportJobLauncherService` kurucusundaki `importTaskExecutor` seçimi. Aynı tipte adaylar içinden uzaklık veya isim tahmini yerine qualifier eşleşmesi seçtirir. Silinirse bağlam adaylarına bağlı olarak ambiguity veya yanlış seçim oluşabilir. `@Primary` bir adayın genel önceliğini değiştirir. |
| `@ConfigurationProperties` · Spring Boot | `FileStorageProperties`, prefix `app.storage`. Binder `upload-dir` ve `max-file-size` gibi property adlarını Java alan düzenine bağlar, `256MB` değerini `DataSize` yapar. `@Component` bean’i kaydeder. Yalnız `@Component` ile alan varsayılanları kalır. |
| `@Autowired` · Spring Beans | Testte `ImportControllerTest` ve `CustomerImportIntegrationTest` alan enjeksiyonu. Test framework context’ten uygun bean’i alır. Üretimde tek kurucu olduğundan `@Autowired` yazılmasa da Spring kurucu parametrelerini çözer. |

### MVC ve batch sınırları

| Anotasyon ve kütüphane | Kullanım, fark ve kaldırma sonucu |
|---|---|
| `@RestController` · Spring Web | `CustomerController`, `ImportController`. `@Controller` ve `@ResponseBody` semantiğini birleştirir. Normal DTO dönüşü view adı olarak yorumlanmak yerine message converter’la gövdeye yazılır. `@Controller` üretim sınıflarında tek başına kullanılmamıştır. |
| `@RequestMapping` · Spring Web | `ImportController` base `/api/imports`. Method-level mapping’lerle birleşir. Kaldırmak alt endpoint yollarını değiştirir. |
| `@GetMapping` · Spring Web | İki controller’ın okuma endpoint’leri. GET’e özelleşmiş composed `@RequestMapping`. Kaldırılan handler otomatik endpoint olmaz. |
| `@PostMapping` · Spring Web | `ImportController.upload`. POST ve multipart `consumes` koşulu. GET’ten yöntem ve semantik olarak ayrılır. Yanlış media type ile mapping/argument işleme başarısız olur. |
| `@RequestParam` · Spring Web | `page`, `size` query değerleri ve upload’daki `file` multipart form alanı. MVC varsayılanı ve primitive `int` dönüşümünü uygular. Multipart `file` adı sözleşmedir. |
| `@PathVariable` · Spring Web | İş ayrıntısı, müşteri/hata, özet ve export handler’larındaki `UUID jobId`. URI template değeri conversion service’den geçer. İş metadata sorgulamadan önce türü hatalı UUID 400 yoluna gidebilir. |
| `@RestControllerAdvice` · Spring Web | `GlobalExceptionHandler`. Controller advice ve JSON gövde semantiğini birleştirir. Bu kayıt olmadan uygulamanın ortak error DTO sözleşmesi kullanılmaz. |
| `@ExceptionHandler` · Spring Web | Advice’ta invalid file, resource not found, storage, max upload, missing part, argument type ve generic Exception için. MVC uygun eşleşmeyi seçer. Annotation sonuç tipi `ResponseEntity` ile status/body ayarlanır. Worker exception’ı MVC resolver’a dönmez. |
| `@StepScope` · Spring Batch | Batch config reader ve writer bean metotları. Singleton step tanımına scoped proxy enjekte edilir, asıl target her StepExecution için aktif bağlamdan alınır. Burada job parametreleri factory sırasında okunur ve reader sayaç/iterator state’i ayrılır. `@JobScope` tek job yürütmesi boyutundadır, `@StepScope` step yürütmesine bağlanır. |

### Transaction proxy’si

`@Transactional` Spring Transaction’a aittir. Üretim kaynağında QueryService sınıfında readOnly, ExportService public iki metodunda readOnly ve `ImportJobBatchRepository.markFinished` üzerinde `REQUIRES_NEW` kullanılır. Spring, bean çağrısının önünde bir AOP proxy kurar. Proxy transaction manager ile çağrı girişinde uygun sınırı açar veya mevcut sınıra katılır. İş metodu dönerse commit, rollback kuralına uyan hata yayılırsa rollback uygular. Varsayılan rollback RuntimeException ve Error içindir, checked exception için açık kural eklenebilir. `CsvExportService` checked IOException bildirebilir. Salt okunur query ve CSV output, bir dış akışın geri alınmasını transaction’ın işi yapmaz.

`this.method()` veya aynı bean içinde doğrudan metot çağrısı proxy’ye uğramaz. Örneğin `CsvExportService.exportCustomers` Spring proxy üzerinden girer, private `export` o sınırın içinde çalışır. Private `export` üstüne annotation koymak proxy tarafından yeni bir transaction açmaz. `ImportQueryService.getJob` dışarıdan çağrıldığında transaction açabilir, private `findJob` aynı bağlamı kullanır. `markFinished` launcher’dan başka bir bean’e yapılan çağrıdır. `REQUIRES_NEW` varsa dış transaction’ı askıya alır ve yeni sınırda tamamlar. Buradaki tipik worker akışında tamamlanma işlemi bağımsız yürür, UUID dönüp proxy commit ettikten sonra launcher dosyayı siler. Chunk transaction’ı ise `CustomerImportBatchConfig.customerImportStep` ile kurulmuştur. Writer üstünde bu anotasyon yoktur.

`readOnly` transaction yöneticisine ve sağlayıcıya verilen bir niyet sinyalidir. Otomatik kopya DB, kilitsiz sorgu veya “hiç yazılamaz” güvenlik garantisi taşımaz. Mülakatta proxy nesnesi, hedef nesne, çağrı kaynağı ve thread sınırını tek akışta çizin.

### Entity ve derleme zamanlı anotasyonlar

| Anotasyon | Kaynak ve etki |
|---|---|
| `@Entity` · Jakarta Persistence | `ImportJob`, `Customer`, `ImportError`. ORM mapping adayıdır ve lifecycle’ı persistence context yönetir. Entity Spring component kapsamına girmez, taşınabilir sorgu modeline kaydedilir. |
| `@Table` · Jakarta Persistence | Aynı üç sınıftaki `import_jobs`, `customers`, `import_errors` tablolarını açıkça belirtir. Kaldırılırsa sağlayıcı naming kurallarına bağımlı olursunuz. |
| `@Id` · Jakarta Persistence | Üç entity’nin `id` alanı. Identity map için PK’dır. Field üzerinde olması field access seçimini de belirler. Job UUID farklı alandır. |
| `@GeneratedValue(IDENTITY)` · Jakarta Persistence | Üç PK için DB insert sırasında üretilen kimliği ORM’e tarif eder. `SEQUENCE` farklı bir kimlik edinme stratejisidir. Fiziksel identity tanımı Flyway SQL’inde yer alır. |
| `@Column` · Jakarta Persistence | Sütun adı, uzunluk/nullability/unique ve insertable/updatable gibi eşlemeler. Hibernate validation ve ORM davranışını etkiler. Validasyon kuralını ve DB constraint’inin gerçek uygulanmasını Flyway/DB belirler. |
| `@Enumerated(STRING)` · Jakarta Persistence | `ImportJob.status`, `ImportError.errorType`. Enum’un ismini yazar. ORDINAL sıra değişikliklerine duyarlıdır, STRING’de isim değişikliği veri migration’ı gerektirebilir. |
| `@JdbcTypeCode(SqlTypes.JSON)` · Hibernate | `ImportError.rawData` Map alanı. Hibernate JDBC JSON mapping seçer ve sütun `JSONB` olarak tanımlanır. Bu explicit type mapping kaldırılırsa Map’i normal scalar alan olarak aynı şekilde okuma/yazma garanti edilemez. JDBC insert rawData’yı doldurmaz. |
| `@Override` · Java | CsvReader/CustomerItemReader, Processor, Writer, Job Listener ve `CustomerCsvRow`/`ValidatedCustomer` toString. Derleyici üst tipteki imzayı kontrol eder. Yazılmazsa doğru override hâlâ çalışır, yanlış overload daha zor fark edilir. |
| `@Getter` · Lombok | Üç entity ve `FileStorageProperties`. Derleme sırasında getter üretir, ORM field access için getter şartı yokken mapper ve binder tüketebilir. Record erişimcileri bu anotasyondan gelmez. |
| `@Setter` · Lombok | `FileStorageProperties`. Boot binder’ın JavaBean tarzı bağlaması için setter sağlar. Entity’lerde kullanılmaz. |
| `@RequiredArgsConstructor` · Lombok | İki controller, `ImportJobService`, `ImportQueryService`, `CsvExportService`, `FileStorageService`, üç JDBC repository, `FileValidator`, `CustomerValidator`, `CustomerItemProcessor`, `CustomerItemReader` ve `CustomerItemWriter`. Başlatılmamış final alanları kurucu parametresi yapar. Silinirse çoğu sınıfta açık kurucu yazmak gerekir. Launcher qualifier nedeniyle açık kurucu kullanır. |
| `@NoArgsConstructor(access=PROTECTED)` · Lombok | Üç entity. JPA’nın türetebildiği erişime sahip parametresiz kurucuyu derleme aşamasında üretir. `ImportJob` public iş kurucusuna ek olarak özellikle gereklidir. |
| `@Slf4j` · Lombok | `ImportJobService`, `ImportJobLauncherService`, `FileStorageService`, `CustomerImportJobListener`, `GlobalExceptionHandler`. SLF4J logger field üretir. Eşdeğer `LoggerFactory` field’ı elle yazılabilir. |

### Test anotasyonları

| Anotasyon | Kaynak, rol ve kaldırma sonucu |
|---|---|
| `@Test` · JUnit Jupiter | Smoke, unit, controller ve integration test metotları. Jupiter çalışma adayı keşfeder. İşaret kaldırılırsa normal metot olarak kalır. |
| `@BeforeEach` · JUnit Jupiter | `FileStorageServiceTest.setUp`. Her testten önce yeni test verisi/fixture kurar. `@BeforeAll` ile paylaşılan tek setup farklı isolation davranışı verir. |
| `@ParameterizedTest` · JUnit Jupiter Params | `NationalIdValidatorTest`, `ImportControllerTest.streamsCsvAttachment`. Aynı assertion metodu veri satırı başına çağrılır. `@Test` tek başına bu parametreleri sağlamaz. |
| `@ValueSource` · JUnit Jupiter Params | National ID girdi listesi ve customers/errors export yollarının literal seçenekleri. `@MethodSource` daha karmaşık argüman oluşturabilir. |
| `@NullAndEmptySource` · JUnit Jupiter Params | `NationalIdValidatorTest` geçersiz case’ine null ve boş değer enjekte eder. Kaldırmak bu iki sınır girdisini çıkarır. |
| `@TempDir` · JUnit Jupiter | `CsvReaderTest`, `FileStorageServiceTest`, `CustomerImportIntegrationTest`. Test dosya alanı izole edilir ve lifecycle sonunda temizlenir. Elle ortak klasör kullanımı çakışma yaratabilir. |
| `@SpringBootTest` · Spring Boot Test | `CustomerImportServiceApplicationTests`, `CustomerImportIntegrationTest`. Full context. Integration test `webEnvironment=NONE` ve override properties ile job davranışını sunucusuz sınar. `@WebMvcTest` seçili MVC slice açar. |
| `@WebMvcTest` · Spring Boot MVC Test | `ImportControllerTest`. MVC test bileşenlerini ve MockMvc’yi hazırlar, servisler context’te mock olarak tanımlanır. Kaldırmak route test bağlamını kaldırır. |
| `@Import` · Spring Context | İki full Boot testte `TestcontainersConfiguration`’ı ekler. Explicit registration’dır ve component scan’in keşfine gerek bırakmaz. |
| `@TestConfiguration(proxyBeanMethods=false)` · Spring Boot Test | `TestcontainersConfiguration`. Teste özel bean sağlanır ve bean metotları arası interception kapatılır. Normal scan dışından açıkça dahil edilir. |
| `@ServiceConnection` · Spring Boot Testcontainers | `TestcontainersConfiguration.postgresContainer`. Container’dan JDBC connection details üretilir, el ile port/URL hesaplamak gerekmeyebilir. Sadece `@Bean` context’e container’ı ekler, JDBC auto-config için bu bağlantı bilgisi ayrı sağlanır. |
| `@DynamicPropertySource` · Spring TestContext | `CustomerImportIntegrationTest.configureStorage(DynamicPropertyRegistry)` test runtime upload klasörünü config’e ekler. Statik property’ye göre runtime değer kullanılabilir. |
| `@MockitoBean` · Spring TestContext | `ImportControllerTest` üç servis mock’u. Test ApplicationContext bağımlılığı mock’la değiştirir veya yaratır. `Mockito.mock` yalnız çağrılan Java koduna referans verilirse etkili olur. |
| `@MockitoSpyBean` · Spring TestContext | `CustomerImportIntegrationTest` repo ve storage spy’ları. Gerçek bean davranışı üzerinden seçili noktaya interception, assertion veya hata enjeksiyonu eklenir. Tam mock gerçek SQL etkilerini kaldırırdı. |

### Bean ve context sözlüğü

Bean, Spring container’ın yarattığı veya kaydettiği ve yaşam döngüsünü yönettiği nesnedir. `ApplicationContext` bean factory özellikleri yanında environment, olaylar ve kaynak erişimini de sağlar. Component scan sınıf metadata’sını bean tanımına çevirir. Dependency resolve sırasında kurucu/fabrika parametreleri doldurulur. Post-processor aşamasında property binding, init callback ve gerekli proxy wrapping gerçekleşir. Kapanışta uygun destruction callback’leri işlenir. Singleton bir context içinde bean tanımı başına bir instance demektir. Prototip her talepte yeni örnek, request scope HTTP isteği, step scope ise Batch yürütme sınırına göre hedef seçer. Bir bean’e enjekte edilen proxy referansı uzun ömürlü olabilir ve arkasındaki scoped target her yürütmede değişebilir.

<a id="bolum-7"></a>

## Bölüm 7 — Modern Java özellikleri

Java 8’de öğrendiğiniz generics, lambda, Stream API, Optional, arayüz varsayılanları ve java.time burada geçerlidir. Java 21 hedefi eski temelin üzerinde değer modeli, collection factory ve metin yazımını sadeleştirir. Bir özelliğin Java 21 ile kullanılabilmesi, ilk kez Java 21’de geldiği anlamına gelmez.

### Record, immutability ve collection factory

`CustomerCsvRow` için record ana bileşenleri ve `rowNumber()`, `customerId()` gibi erişimcileri tanımlar. Derleyici canonical constructor, equals, hashCode ve toString üretir. Kaynak iki özel karar içerir. Başarılı parsing overload’ında `formatError=null`, özel `toString` ile sadece satır numarası görünür. `ValidatedCustomer` da özel toString kullanır. Java 8’de eşdeğeri final bir sınıf, private final alanlar, kurucu, getter, equals/hashCode ve özel toString olur. Entity alanlarının Hibernate tarafından doldurulması gerektiği için bu üç JPA sınıfı record yapılmamıştır.

`PageResponse<T>` ve `CustomerValidationResult` compact constructor’da `List.copyOf` kullanır. Record alanı final referanstır, mutability bir alt nesnede durabilir. `List.copyOf` listenin içerik yapısını korur, null öğeleri reddeder, elemanları derin kopyalamaz. `ImportErrorResponse.rawData` alanına verilen map için aynı savunma yoktur. Bu mapper’ın gönderdiği gerçek değer null’dır. Java 8 eşdeğeri `Collections.unmodifiableList(new ArrayList<>(input))` olabilir, ancak null davranışı için ayrıca kontrol gerekir. `List.of` processor hata listesinde, başlık listesinde ve validation success’te, `Set.of()` boş müşteri insert sonucu için kullanılır. Java 8’de `Collections.emptyList()`, `Collections.singletonList(x)`, sabit çoklu başlık için defensive wrapper ve `Collections.emptySet()` karşılık olur. `Arrays.asList` sabit boyutlu olsa da element replacement’a açıktır.

### Tür, davranış ve collection işleme

`PageMapper.toResponse` generic `<T,R>` kullanır. `Page<T>` ve `Function<T,R>` birlikte entity girişini ve DTO çıkışını derleyicide denetler. QueryService, `customerMapper::toResponse` gibi method reference verir. Type erasure Java 8’le ortak modeldir. `getContent().stream().map(mapper).toList()` burada materialize edilmiş bir sayfa üzerinde çalışır, JDBC cursor streaming değildir. Java 8 Stream API ve method reference mevcut olup `Stream.toList()` yoktur. `collect(Collectors.toList())` kullanılabilir ve sonuç mutability sözleşmesi `toList()` ile aynı kabul edilmemelidir.

`ImportJobLauncherService.launch` içindeki `() -> processJob(importJobId, storagePath)` bir `Runnable`’dır. `uploadedFileToDelete.ifPresent(storageService::delete)` ise `Consumer<UUID>`. `ImportController` indirme `StreamingResponseBody` lambda’sı çıkış stream’ini parametre alır. `CsvExportService` prepared statement callback ve satır callback’i verir. Arayüz (interface) bir sözleşmedir, functional interface tek abstract method ile lambda hedefi olabilir. Java 8’den önce anonymous class gerekirdi. Java 8’de bu kod yapılarıyla aynı şey yapılabilir. Lambda kaç adet thread açılacağını belirlemez, executor yürütme kararını verir.

`ImportJobRepository.findByJobUuid` `Optional<ImportJob>` döner. `orElseThrow(() -> new ResourceNotFoundException(...))`, boş değeri web/domain ayrımına uygun exception’a dönüştürür. `ImportJobBatchRepository.markFinished` sonucu `Optional<UUID>` ile silme hakkı olarak ifade eder. Java 8’de `Optional`, supplier alan `orElseThrow` ve `ifPresent` zaten vardır. Null ile aynı iş yapılabilir, çağıranın ele alacağı yokluk tipte daha az görünür.

`CustomerItemWriter` içindeki `ArrayList` sırayla valid aday ve hata kayıtlarını, `HashSet` ilk görülen Customer ID’leri tutar. Ortalama sabit zamanlı `add` boolean’ı aynı chunk’ta tekrar olup olmadığını söyler. `List.contains` ile her kaydı önceki listeye karşı aramak O(n²) davranışına yaklaşır. `CustomerBatchRepository` başarılı insert ID’lerini HashSet’e çevirir, `Collections.nCopies` aynı placeholder desenini tekrarlar. `CsvReader`’ın `Iterator<CSVRecord>` nesnesi sırayla `hasNext/next` kullanır. Java 8’de bu collection’lar ve iterasyon aynı şekilde vardır. Sınıfın tuttuğu mutable iterator worker’lar arasında paylaşılmaz.

### SQL metni, kaynak yaşam döngüsü ve string API

SQL text block `CustomerBatchRepository`, `ImportErrorBatchRepository`, `ImportJobBatchRepository` ve `CsvExportService` sorgularını SQL’e yakın yazar. Text block Java 15’ten beri standarttır. Java 8’de `"INSERT INTO ...\n" + ...` veya ayrı kaynak dosyasında SQL kullanılır. Buradaki dinamik birleştirme kullanıcı verisini SQL’e eklemez, `?` sayısını çoğaltır. Alan değerleri JDBC ile bind edilir.

`CsvExportService` içinde `var ps = con.prepareStatement(sql)`, derleyiciye `PreparedStatement` türünü çıkarttırır. `var` dinamik tip değildir, yerel değişken seviye inference’dır. Java 8’de `PreparedStatement ps = ...` yazılır. `String.strip()`, `stripLeading()`, `isBlank()` ve `repeat()` burada modern String API’leridir. `trim()` ve `isEmpty()` Java 8 eşdeğerine yakın olsa da Unicode whitespace davranışları bire bir aynı değildir. FileValidator’da `Character::isISOControl` method reference’ı bir `IntStream.anyMatch` girdi filtresidir.

`CsvReader implements AutoCloseable`, dosya input’ı ve CSV printer try-with-resources içinde kapanır. `CsvReaderService.countRecords` örneğinde success, exception veya erken dönüş çıkışında close çağrılır. Asıl hata ve ikincil close hatası varsa suppressed exception mekanizması ikisini taşıyabilir. CSV constructor kendi kısmi kaynak ediniminde suppressed hatayı açıkça ekler. Bu özellikler Java 7’den beri vardır. `InputStream.readNBytes` Java 8’de bulunmaz. Ön denetim 4096 byte sınırına ulaşana veya EOF olana kadar buffer read döngüsüyle yazılabilirdi.

### Tarih, kimlik, regex ve exception

| Kavram | Gerçek kullanım ve Java 8 karşılığı |
|---|---|
| `LocalDate` | `CustomerValidator.validateBirthDate`, takvim günü. `LocalDate.now(ZoneId.of("Europe/Istanbul"))` iş takvimini belirler. Java 8 java.time’da var. |
| `Instant` | `validateCreatedDate`, `ImportJob.uploadedAt`, API error timestamp. Zaman çizgisinde an; kayıt sorgusunda DB timestamp dönüşü yapılır. Java 8’de var. |
| `Duration` | `ImportQueryService.getSummary`, başlangıç ile completion/şimdi farkı milisaniye. Java 8’de var. İşlemdeki bekleme zamanı dahil mi sorusu `startedAt` ne zaman yazıldığına bağlıdır. |
| `UUID` | `ImportJobService.upload` işin dış kimliğini üretir, FileStorage fiziksel adı türetir. Java 8’de var. Rastgele kimlik erişim yetkisi oluşturmaz. |
| `Pattern` ve regex | `CustomerValidator.EMAIL_PATTERN` ön derlenir, satırda matcher oluşur. National ID kabı `String.matches` ile ASCII formatını kontrol eder, aritmetik kural sonra uygulanır. Java 8’de ikisi de var. |
| Exception | `NumberParseException`, `DateTimeParseException` normal satır hatasına çevrilir. `IOException` disk/CSV kesintisi olarak bağlama göre taşınır. `UncheckedIOException` callback’te checked hata taşır ve export sonunda cause geri fırlatılır. |
| Pattern matching for `instanceof` | `GlobalExceptionHandler` içindeki `ex instanceof org.springframework.web.ErrorResponse error`, true dalında typed değişken verir. Java 8’de önce test sonra cast yapılır. |
| Thread ve Executor | `ThreadPoolTaskExecutor`, bounded kuyruk ve worker lifecycle sağlar. `Runnable` iş tanımıdır. Java 8’de `ThreadPoolExecutor` ve bounded `BlockingQueue` ile çalışır, bean lifecycle/shutdown wiring’i elle yapılır. |

Mülakatta ham CSV string, normalize değer, entity ve HTTP response arasındaki tür dönüşümünü anlatın. `LocalDate` için “müşteri sabah mı doğdu?” sorusu verinin semantiği dışındadır. `Instant` ile işin başladığı an ise saat diliminden bağımsız bir timeline referansıdır. JSON biçimini Jackson, DB bind’ini JDBC/Hibernate yönetir.

<a id="bolum-8"></a>

## Bölüm 8 — Spring Boot derinlemesine

### Spring Framework, Boot ve Spring MVC

Spring Framework, IoC container, dependency injection, AOP, transaction ve web MVC altyapısını sağlar. Spring Boot bunun üzerinde başlatma, konvansiyon, starter bağımlılıkları, otomatik yapılandırma, embedded server ve işletim endpoint’leri getirir. Spring MVC ise Servlet tabanlı web katmanıdır. JSP/Servlet geçmişinden bakarsanız `DispatcherServlet` tek front controller’dır. Projenin handler’ları `doGet`/`doPost` override etmek yerine route anotasyonlu metotlardır. JSP view çözümleme yerine JSON ve CSV response kullanılır.

`pom.xml` parent ve starter’ları işlevsel gruplar halinde seçer. Web MVC, JDBC, Data JPA, Batch JDBC, Flyway, Validation ve Actuator starter’ları ortak transitif bileşenleri ve Boot otomatik yapılandırma yolunu sağlar. PostgreSQL runtime driver seçimi URL ile birlikte bağlantıyı kurdurur. Starter, özel iş mantığınızın uygulaması değildir. Örneğin Batch starter framework bileşenlerini yapılandırır, `CustomerImportBatchConfig` job ve step tanımlar. Bean Validation starter’ın bulunması CSV satırlarının otomatik anotasyonla kontrol edildiğini göstermez.

### Context açılışı ve bean grafiği

1. JVM `CustomerImportServiceApplication.main` çağırır, `SpringApplication.run` uygun web context ve environment hazırlayarak property kaynaklarını toplar.
2. `@SpringBootApplication` tarama kökünü, konfigürasyonu ve otomatik yapılandırmayı devreye alır. Koşullu otomatik config, classpath, property ve önceden tanımlanmış bean’leri değerlendirir. Uygun bir custom bean varsa varsayılan bazı tanımlar geri çekilebilir.
3. `@Component`/`@Service`/`@RestController` ve config fabrikaları bean tanımlarını verir. JPA entity discovery ve Spring Data repository discovery kendi altyapılarına bağlanır. `@Bean` metot parametreleri ve constructor bağımlılıkları çözülür. Sıra dosya adına dayanmaz, bağımlılık grafiği ve ilgili initialization koşullarıyla belirlenir.
4. Uygun DataSource ve JDBC/JPA altyapısı hazırlanır. Boot’un tipik JDBC havuz seçimi HikariCP’dir. Flyway migration çalışır, Hibernate uygulama şemasını `validate` eder. Boot Batch JDBC şema başlatma ayarı framework metadata tablolarına yöneliktir. `spring.batch.job.enabled=false`, açılışta tek job’ın kendiliğinden koşmasını kapatır.
5. `FileStorageProperties` binder ile typed değer alır. Executor bean init olur, kapatırken bekleme ayarı uygulanır. Reader/Writer için step-scoped proxy referansları singleton step tanımına bağlanır, hedefler daha sonra execution bağlamında üretilir.
6. Web starter embedded Tomcat’i uygulama sürecinde başlatır ve Spring MVC `DispatcherServlet` ile URL’leri işler. Konteyner bir WAR’ı sonradan deploy etmez, Boot uygulama sunucusunu ayağa kaldırır.

Constructor injection örneği `ImportController` ve `ImportJobService` için Lombok kurucularıdır. Launcher, executor qualifier’ı nedeniyle açık kurucu alır. Bağımlılık kurucu imzasında görünür, final referanslar iş akışında değişmez. `new ImportJob(...)` veya `new CsvReader(...)` ise local veri/kaynak nesnesi yaratır ve component graph’a dahil değildir. Spring singleton bir statik global alan değildir, context kapanıp yeniden açıldığında yeni bean yaşam döngüsü kurulur.

### HTTP request lifecycle

Tarayıcının upload isteği Vite dev proxy üzerinden backend’e ulaşabilir. Sonrasında embedded Tomcat HTTP method, URL, header, body ve Servlet request/response nesnelerini hazırlar. Multipart işleme boyut limitlerini ve dosya part’larını ele alır. İstek application-level `FileValidator`’a ulaşmadan limit nedeniyle reddedilebilir. `DispatcherServlet` handler mapping ile `ImportController.upload` seçer. Handler adapter ve argument resolver formdaki `file` değerini `MultipartFile` olarak bağlar. GET detayda `@PathVariable UUID jobId` URI segmentini parse eder. Query parametreli endpoint’te page/size int’e dönüşür.

Controller iş servisini çağırır. Upload’da başlık ve dosya kontrolleri, storage copy, job kaydı ve executor teslimi sonrası `ResponseEntity.status(ACCEPTED)` döner. MVC return-value handler status ve header’ı işler ve JSON message converter record’u serialize eder. Response commit ve HTTP gövde gönderimi Servlet altyapısıyla yürür. Bilinen exception, uygun MVC exception resolver üzerinden `GlobalExceptionHandler` metodu ile ortak DTO’ya çevrilir. Batch worker daha sonra ayrı thread’de çalışır. İlk HTTP request transaction’ı ve hata bağlamı callback’e taşınmaz.

Export yolu GET framework davranışını iki aşamalı gösterir. İlk controller çağrısı job varlığını sorgular ve header’larla `StreamingResponseBody` döner. Ardından MVC async callback output stream üzerinden `CsvExportService` bean’ini çağırır. Bu ayrı iş yürütmesi transaction’ı export servis proxy’sinde oluşturur. Upload isteğinin 202 ile dönmesi import worker’ı HTTP isteğinden ayırır. Async CSV streaming ise HTTP yanıtı açıkken çıktı üretir.

JSP/Servlet karşılığıyla söylersek `web.xml` veya servlet mapping, elle `getParameter` ve `getPart`, JSON writer ve `setStatus` kodunun önemli kısmını Spring üstlenir. HTTP protokolü, multipart disk kullanımı ve socket kapasitesi hâlâ vardır. Çok sayıda küçük GET isteğinde framework dispatch maliyetine ek olarak JPA proje sorguları ve connection pool beklemesi, büyük upload’da ise HTTP ve disk süresi önemlidir.

### Properties, environment ve profiles

`src/main/resources/application.properties` yerel varsayılan JDBC URL’sini, `${DB_PASSWORD}` ile parolayı, Flyway/ORM/Batch ayarlarını ve upload limitlerini bildirir. `${UPLOAD_DIR:uploads}` ortam değeri yoksa relative klasör sağlar. `${BATCH_CHUNK_SIZE:1000}`, `${BATCH_PARALLEL_FILES:3}` ve `${BATCH_QUEUE_CAPACITY:20}` işler için override noktalarıdır. Boot relaxed binding ve property precedence, Compose’daki `SPRING_DATASOURCE_URL` gibi ortam değişkenlerinin aynı mantıksal property’yi override etmesini sağlar. Docker içinde `postgres` servis adı, yerel işlemin kendi `localhost` adresinden farklı bağlantı rotasıdır.

`@ConfigurationProperties` grup halinde tipli bağlama yapar, `@Value` tek parametreyi resolve eder. `spring.servlet.multipart.max-file-size` storage limiti referansı kullanır. Request limiti 260 MB, `file-size-threshold=0B` ile multipart disk eşiği, uygulama storage config’inden ayrı Servlet davranışı olarak ayarlanmıştır. Bu ayrım 413 framework sınırı ile `FileValidator` uygulama kontrolündeki 400 sonucunu açıklamaya yardım eder.

Spring Profiles (`spring.profiles.active`, `application-<profile>.properties`, `@Profile`) farklı ortamda koşullu tanım veya property seti seçme mekanizmasıdır. Mevcut yerel/Compose ayrımı environment override ile görülür. Kaynak ağacında profile’a özel property dosyaları veya `@Profile` bean seçimi yoktur. Profile eklemek ortama özgü değerleri gruplayabilir, gizli değerleri dosyaya yazma gerekliliği doğurmaz.

### Actuator ve sağlık durumu

`spring-boot-starter-actuator` ve `/actuator/health` endpoint’i Boot health contributor’larını birleştirir. README yerel endpoint’i, Dockerfile container içi port 8080 üzerinden healthcheck’i kullanır. Compose’de PostgreSQL servisi kendi healthcheck’iyle kontrol edilir. Bir container’ın “healthy” olması her job’ın iş başarısına veya queue gecikmesinin kabul edilebilir olduğuna dair ölçüm değildir. İş sonucu için `import_jobs` kaydı sorgulanır. Üretim gözlemlemesinde queue depth, worker latency ve DB pool kullanımı gibi ölçüler ayrıca değerlendirilir. Mülakatta “Tomcat ayakta, DB kapalı, worker queue dolu” durumlarının hangi seviyede gösterileceğini açıklayın.

<a id="bolum-9"></a>

## Bölüm 9 — Spring Batch derinlemesine

### Kütüphane, sürüm ve bu projedeki iş

Spring Batch, sonlu ve toplu işler için yürütme kimliği, parçalı transaction, çalışma istatistikleri ve checkpoint sağlar. Bir JDBC döngüsünde bu parçaları kendimiz tasarlamamız gerekirdi. Tek adımlı importta framework ile veri okuma, doğrulama ve yazma sözleşmelerini ayrı tutabiliyoruz. Kafka veya RabbitMQ dosya girişinden bağımsız kalıcı teslim ve dağıtım gerektiğinde tartışılır. Dosya içerikleri, iş kimliği, sonuç kayıtları ve tekrar oynatma kuralları yine tasarlanır.

Projede Spring Boot 4.1.3 ve `spring-boot-starter-batch-jdbc` var. Yerel Boot BOM ve Spring Batch çekirdek JAR’ı **6.0.6** sürümünü doğrular. `CustomerImportBatchConfig`, `new JobBuilder("customerImportJob", jobRepository)` ile tek `customerImportStep` tanımlar. Step, 6.0.6’daki `.<CustomerCsvRow, CustomerValidationResult>chunk(chunkSize).transactionManager(transactionManager)` API’sini kullanır. Okuma/yazma sözleşmeleri `org.springframework.batch.infrastructure.item`, job ve step API’leri `org.springframework.batch.core` altındadır. `ImportJobLauncherService.processJob` bir worker’dan `JobOperator.start(Job, JobParameters)` çağırır ve senkron yürütmenin `JobExecution` sonucunu kullanır. `spring.batch.job.enabled=false` uygulama açılışında otomatik başlatmayı kapatır. Kaynaklar [pom.xml](../pom.xml), [application.properties](../src/main/resources/application.properties), [CustomerImportBatchConfig.java](../src/main/java/com/dataflow/customerimport/config/CustomerImportBatchConfig.java), [ImportJobLauncherService.java](../src/main/java/com/dataflow/customerimport/service/ImportJobLauncherService.java).

| Kavram | Kodla bağlantısı |
|---|---|
| Job | Akış tanımı. `customerImportJob`, listener ve bir step içerir. |
| JobInstance | İş adı ve tanımlayıcı parametrelerin mantıksal kimliği. `addLong("importJobId", ...)` ve `addString("storagePath", ...)` varsayılan olarak tanımlayıcıdır. Yeni bir upload yeni iş kimliği üretir. |
| JobExecution | Bir JobInstance için tek çalıştırma girişimi. Durum, başlangıç/bitiş ve çıkış bilgilerini taşır. |
| JobParameters | Girişteki `importJobId` ve `storagePath`. Step scope proxy bu parametreleri runtime’da reader ve writer’a aktarır. |
| Step / StepExecution | Step tanımı işi hangi aşamanın yapacağını söyler. Her yürütme kendi okuma, yazma, commit ve rollback ölçümlerine sahiptir. |
| ExecutionContext | Job veya step’e bağlı, kalıcı anahtar/değer durumu. Reader step bağlamında `customer.reader.read.count` tutar. |
| JobRepository | Framework metadata’sını JDBC ile kalıcılaştırır. İş sayaçlarını güncelleyen `ImportJobBatchRepository` uygulamanın kendi sınıfıdır. |
| ItemReader / ItemStreamReader | `read()` bir öğe, EOF’da `null` verir. ItemStream ayrıca `open`, `update` ve `close` yaşam döngüsünü sağlar. |
| ItemProcessor | Geçerli normalize DTO’yu veya hatalarla birlikte kaynak satırı taşıyan `CustomerValidationResult` üretir. |
| ItemWriter | `write(Chunk<? extends CustomerValidationResult>)` müşteri, hata ve sayaç işlemlerini yapar. |
| Listener | `beforeJob` ve `afterJob` uygulama import ID’si ile durumunu loglar. Son iş durumunu launcher üzerinden repository yazar. |

### Bir chunk ne zaman başlar ve biter?

1. Worker önce `markProcessing` ile `PENDING` satırını sahiplenir. Tam bir CSV sayımı yapar ve `total_records` yazar. Bu sayım job/step başlamadan gerçekleşir.
2. Step açılırken `CustomerItemReader.open`, parser’ı açar ve kalıcı okuma sayacına kadar ilerler. Yeni yürütmede sayaç sıfırdır.
3. Spring Batch 6.0.6 `ChunkOrientedStep.doExecute`, her iterasyonu `TransactionTemplate` içinde yürütür. Sıra `readChunk`, `processChunk`, `writeChunk`, stream/metadata güncellemesi ve transaction commit’tir. Burada validation ve dosya okumaları da chunk sınırı içindedir.
4. 1.000 kayıttan 980’i yazılır, 12’si doğrulama veya biçim hatasına, 8’i mükerrerliğe düşerse bir commit’le müşteri ve hata satırları ile `processed += 1000, success += 980, error += 12, duplicate += 8` kalıcılaşır. `StepExecution.writeCount` framework’ün writer’a ilettiği öğeleri sayar. Uygulamanın müşteri başarı sayısı SQL’in döndürdüğü kimliklere dayanır.
5. Bir milyon mantıksal kayıt ve 1.000’lik interval, istisnasız tamamlanırsa 1.000 dolu veri chunk’ı eder. Tam katlarda framework EOF’u saptamak için ek boş iterasyon yapabilir. Bir önceki commit tamamlanmadan sonraki dolu chunk’a geçilmez. Son chunk hata verirse o chunk’ın uygulama yazıları geri alınır ve önceki commit’ler kalır.

```mermaid
flowchart TD
    A["Worker: sayım ve toplam"] --> B["JobOperator.start"]
    B --> C["StepScope reader açılır"]
    C --> D["Chunk transaction başlar"]
    D --> E["1.000 kayda kadar oku"]
    E --> F["Doğrula ve dönüştür"]
    F --> G["Müşteri, hata ve sayaçları yaz"]
    G --> H["Checkpoint ve step metadata"]
    H --> I["Commit"]
    I --> J{"Sonraki kayıt?"}
    J -->|Evet| D
    J -->|Hayır| K["Job sonucunu iş durumuna aktar"]
```

### Checkpoint, hata toleransı ve yeniden başlatma

`CustomerItemReader.update` sayacı step context’ine yazar. Başarılı commit’te `BATCH_STEP_EXECUTION_CONTEXT` ile kalıcılık kazanır. Restart yapılırsa reader ilk kayıttan sayacı kadar **mantıksal** kayıt okumayı tekrarlar. Dosyanın aynı içeriğe sahip olması gerekir ve büyüklükle birlikte bu yeniden ilerleme de maliyetlidir. DB checkpoint’i ile uygulama işinin işletimsel kurtarılması farklı parçalardır. Mevcut akışta `JobOperator.restart` çağrısı, kurtarma uç noktası, kalıcı kuyruk taraması veya açılışta yarım işleri yeniden sahiplenme yoktur. Ani kesinti sonrasında `PENDING` veya `PROCESSING` durumunda kalmış iş ve disk dosyası bulunabilir. Başarısız dosyanın saklanması inceleme imkânı sağlar. Yeni upload ise farklı import kimliği ve yeni JobInstance üretir.

Fault tolerance’ta **retry** geçici hatanın sınırlı tekrarı, **skip** seçilmiş istisna veya öğenin kayıtlara geçirilerek atlanmasıdır. Bu step retry/skip politikası tanımlamaz. Beklenen satır hataları processor/writer iş sonucu olarak taşınır. Parser’ın okuyamadığı bozuk CSV, ilk sayımda tüm işi sonlandırabilir. Yazıcı veya DB istisnası chunk transaction’ını geri alır ve yürütmeyi başarısız bitirebilir. Kaynaklar [CustomerItemReader.java](../src/main/java/com/dataflow/customerimport/batch/reader/CustomerItemReader.java), [CustomerItemWriter.java](../src/main/java/com/dataflow/customerimport/batch/writer/CustomerItemWriter.java), yerel `spring-batch-core-6.0.6-sources.jar` içindeki `ChunkOrientedStep.doExecute/saveState/processChunkSequentially`.

### PostgreSQL’deki framework tabloları

`spring.batch.jdbc.initialize-schema=always`, Batch PostgreSQL schema initializer’ını etkinleştirir. Aşağıdaki tablo adları **6.0.6 JAR içindeki `org/springframework/batch/core/schema-postgresql.sql`** kaynağından alınmıştır. PostgreSQL tırnaksız adları küçük harfe katlar.

| Tablo | Anahtar ve içerik |
|---|---|
| `BATCH_JOB_INSTANCE` | `JOB_INSTANCE_ID` PK, `VERSION`, benzersiz `(JOB_NAME, JOB_KEY)`. |
| `BATCH_JOB_EXECUTION` | `JOB_EXECUTION_ID` PK, instance FK; create/start/end, status, exit code/message, last updated ve version. |
| `BATCH_JOB_EXECUTION_PARAMS` | Execution FK, parametre adı/tipi/değeri ve `IDENTIFYING` işareti. |
| `BATCH_STEP_EXECUTION` | `STEP_EXECUTION_ID` PK, execution FK, step adı; create/start/end, status, read/write/filter, read/process/write skip, commit/rollback, exit, last updated ve version. |
| `BATCH_STEP_EXECUTION_CONTEXT` | Step execution ID hem PK hem FK; `SHORT_CONTEXT` ve `SERIALIZED_CONTEXT`. Reader checkpoint’i buradadır. |
| `BATCH_JOB_EXECUTION_CONTEXT` | Job execution ID hem PK hem FK; kısa ve serialize edilmiş job bağlamı. |
| Üç PostgreSQL sequence | `BATCH_JOB_INSTANCE_SEQ`, `BATCH_JOB_EXECUTION_SEQ`, `BATCH_STEP_EXECUTION_SEQ` teknik kimlik üretir. |

Uygulamanın `import_jobs` tablosu Flyway ile oluşturulur. Kullanıcı UUID’si, dosya bilgisi, iş sayaçları ve hata nedeni gibi API alanlarını taşır. Framework metadata ile doğrudan FK yoktur. `BatchStatus.COMPLETED` step’in teknik olarak bittiğini gösterir. `markFinished`, iş başarısı yoksa veya sayım tutmuyorsa `FAILED`, başarının yanında hata/mükerrer varsa `PARTIALLY_COMPLETED`, temiz sonuçta `COMPLETED` yazar. İş doğrudan sayımda veya kuyruğa eklenirken başarısız olursa Batch execution henüz oluşmamış olabilir. Kaynaklar [ImportJobBatchRepository.java](../src/main/java/com/dataflow/customerimport/repository/ImportJobBatchRepository.java), [V1 migration](../src/main/resources/db/migration/V1__create_import_jobs.sql).

<a id="bolum-10"></a>

## Bölüm 10 — CSV dosya işleme ve bellek yönetimi

### Multipart’tan diske

`MultipartFile`, HTTP formunun dosya parçasını temsil eder. Servlet multipart ayarlarında dosya üst sınırı 256 MB, tüm request sınırı 260 MB, disk eşiği `0B` olarak verilir. Spring’in `DataSize` birimleriyle 256 MB burada 256 MiB, yani 268.435.456 bayttır. `FileValidator.validate` boş dosya, boyut, dosya adı, uzantı ve başlığı kontrol eder. Orijinal adın yol parçaları atılır, kontrol karakterleri ve 255 karakter üzeri ad reddedilir, `.csv` büyük/küçük harften bağımsız denetlenir. Uzantının yanında içeriğin beklenen ilk satıra sahip olması aranır. Dosya staging dizinine HTTP thread’de kopyalanır. Upload süresi istemci aktarımı, servlet spool’u, başlık denetimi ve disk kopyasından etkilenir.

`FileStorageService.store`, depolama dizininde UUID önekli `.tmp` oluşturur, `file.getInputStream()` ile kopyalar ve `Files.move` ile `<uuid>.csv` adına taşır. Kaynak koddaki move işlemine `ATOMIC_MOVE` seçeneği geçirilmez. `finally` geçici dosyayı temizlemeyi dener. Depolama adı tamamen sunucuda üretilir. `resolvePath` normalize edilmiş yolun dizin altında kalmasını sınar. Bu kontrol sözcükseldir. Dizin erişimi ve sembolik bağlantı politikası dağıtımın dosya sistemi sınırlarında ayrıca önem taşır. Kaynaklar [application.properties](../src/main/resources/application.properties), [FileValidator.java](../src/main/java/com/dataflow/customerimport/validation/FileValidator.java), [FileStorageService.java](../src/main/java/com/dataflow/customerimport/service/FileStorageService.java).

### Parser, başlık ve satır numarası

`CsvReader.validateHeader` ilk 4.096 bayta kadar okur, ilk CR/LF’ye kadarki kısmı sıkı UTF-8 decoder ile parse eder. Veri okumada `Files.newBufferedReader(path, UTF_8)` kullanılır. Constructor ilk karakter `U+FEFF` ise BOM’u tüketir, diğer durumda `reset()` ile karakteri geri verir. Header listesi sıralı ve birebir karşılaştırılır. Beklenen kolonlar `Customer ID`, `First Name`, `Last Name`, `National ID`, `Email`, `Phone`, `Birth Date`, `Created Date`.

Apache Commons CSV 1.14.1, `CSVParser` ve `Iterator<CSVRecord>` üzerinden tek mantıksal kaydı üretir. Varsayılan CSV formatı ve `setTrim(true)` uygulanır. `"Soyad, Ek"` bir alan kalır. Doğru tırnaklanmış çok satırlı alan bir mantıksal kayıttır. Kaynak satır numarası, parser sonraki kaydı tüketmeden önce `getCurrentLineNumber() + 1` ile hesaplanır. Bu numara fiziksel başlangıç satırını izler. Çok satırlı bir alan sonrasında fiziksel satır artışı birden fazla olabilir. `setIgnoreEmptyLines(false)` sayesinde boş veri satırı da biçim denetimine düşebilir.

| CSV girdisi | Akış |
|---|---|
| 8 kolon, geçerli tırnaklama | DTO ve alan bazında doğrulama. |
| Eksik veya fazla kolon | `formatError` taşıyan DTO, writer’da `INVALID_FORMAT`. |
| Kabul edilemeyen başlık | HTTP doğrulamasında upload reddedilir. |
| Açık kalan tırnak veya parser’ın okuyamadığı içerik | Sayımda exception çıkabilir, job yürütmesi başlamadan iş başarısız olur. |
| Yalnızca header | Upload başlık kontrolü geçebilir, worker `countRecords` sıfır kayıtta hata verir. |

### Geçiş sayısı, sınırlar ve temizlik

Kabul edilen normal dosyada dört I/O faaliyeti var. Başlık için en çok 4.096 bayt okunur, staging için tam dosya kopyalanır, worker `CsvReaderService.countRecords` ile depodaki kopyayı baştan sona parse eder, Batch reader onu yeniden okuyup iş kurallarını uygular. Dolayısıyla depolanan CSV iki kez tamamen parse edilir. Sayım bir canlı sayaç ve tek kayıtla ilerler. Geçersiz kolon sayısı olan kayıt da toplamın parçasıdır. Sayım, ilk müşteri commit’inin önüne bir tam tarama koyar.

`Files.readAllLines()` bütün fiziksel satırları JVM nesnelerine çevirir. `getBytes()` bütün dosyayı tek byte dizisine toplar. Bütün `CSVRecord` nesnelerini listeye eklemek kayıt sayısına orantılı heap ayırır. Byte dizisi ve parse edilmiş kopyalar birlikte oluştuğunda heap ve GC baskısı büyür, JVM `OutOfMemoryError` ile karşılaşabilir. Mevcut tasarımda parser tamponu, tek kayıt ve o andaki chunk ile SQL parametreleri heap’te tutulur. Tek çok geniş kayıt veya çok satırlı alan yine büyüyebilir. Toplam disk tüketimi, elde tutulan başarısız dosyalar, servlet spool’u ve eşzamanlı kopyalar üzerinden hesaplanır.

`markFinished` commit’inden sonra launcher yalnız `COMPLETED` veya `PARTIALLY_COMPLETED` UUID’si dönerse `delete` çağırır. `FAILED`, DB kaydı oluşturulamayan upload ve kuyruk reddi dosya bırakabilir. Silme hatası uyarı olarak loglanır ve disk ile DB transaction’ı ortak değildir. Kaynaklar [CsvReader.java](../src/main/java/com/dataflow/customerimport/batch/reader/CsvReader.java), [CsvReaderService.java](../src/main/java/com/dataflow/customerimport/service/CsvReaderService.java), [ImportJobLauncherService.java](../src/main/java/com/dataflow/customerimport/service/ImportJobLauncherService.java).

<a id="bolum-11"></a>

## Bölüm 11 — Müşteri validasyonu ve normalizasyon

### Parse, iş kuralı ve tip dönüşümü

`CustomerItemProcessor.process`, kaynak DTO’da `formatError` varsa alan validasyonuna girmeden hata sonucu üretir. Normal bir sekiz kolonlu satırı `CustomerValidator.validate` denetler. Başarılı çıktı `ValidatedCustomer`, hata çıktısı kaynak DTO ve mesaj listesini taşır. `String.join("; ", result.errors())` ile mesajlar bir hata satırına çevrilir. `error_records` hatalı CSV kayıtlarını sayar. Bir CSV kaydında dört ihlal olması dört sayaç artışı üretmez.

| Kolon | Kural ve saklanan değer |
|---|---|
| Customer ID | Zorunlu. `strip()` sonrası en çok 50 Java `String.length()` birimi. Büyük/küçük harf dönüştürülmez. |
| First Name / Last Name | Ayrı ayrı zorunlu, `strip()` sonrası en çok 100. Adlar için başka bir biçim kuralı yoktur. |
| National ID | Zorunlu. Trim sonrası 11 ASCII rakam, ilk rakam 1–9 ve iki kontrol hanesi. |
| Email | Zorunlu, trim sonrası en çok 254. Regex boşluk ve ilave `@` içermeyen yerel kısım ve noktalı alan adı biçimi arar. DNS veya posta kutusu ulaşılabilirliğini sınamaz. Harf durumu korunur. |
| Phone | Zorunlu. libphonenumber 9.0.44 ile `parse(value, "TR")`, uzantı yasağı, `isValidNumber` ve `E164` çıktısı. Uluslararası önekli geçerli numaraya da izin verir. |
| Birth Date | Zorunlu, `LocalDate.parse`. İstanbul’un gününe göre gelecekte olamaz. DB tipi `DATE`. |
| Created Date | Zorunlu, `Instant.parse`. Zaman çizelgesinde bir an olarak `TIMESTAMPTZ` sütununa gider. Kod yaş, doğumla kayıt tarihi ilişkisi veya gelecekte oluşturulma denetimi koymaz. |

### T.C. kimlik kontrol haneleri

`NationalIdValidator.isValid`, önce regex uygular. Soldan 1, 3, 5, 7 ve 9. konumların toplamı `tek`, 2, 4, 6 ve 8’in toplamı `çift` olsun. Beklenen 10. hane `floorMod(7 * tek - çift, 10)` değeridir. Java’da negatif bir sayının `%` sonucu negatif olabileceği için `floorMod` burada önemlidir. 11. hane ilk dokuz hanenin toplamı ile 10. hanenin toplamının 10’a bölümünden kalandır. Bu, biçim ve aritmetik denetimidir. Kişinin varlığı ya da kimliğin sahibine ait oluşu uygulama tarafından sorgulanmaz. SQL’deki regex, uygulamadaki iki kontrol hanesi kuralından daha dar kapsamlıdır.

`LocalDate.of(1990, 5, 2)` takvim günü gösterir ve saat dilimine bağlı bir an taşımaz. `Instant.parse("2024-04-15T09:30:00Z")` tek anı gösterir. Bu an bir kullanıcıya İstanbul saatinde farklı saatle sunulabilir. Doğum gününü epoch’a çevirmek tarih kaydırması riskini gündeme getirirken, aktarıma ait teknik zaman damgaları için `Instant` uygundur.

### Satırları sözle yürütme

- **Geçerli örnek.** `DEMO-A`, kırpılacak boşluklarla gelen bir ad, checksum’u tutan sentetik kimlik, `person@example.test`, libphonenumber’ın geçerli bulduğu bir test numarası, `1990-05-02` ve `2024-04-15T09:30:00Z` içeren sekiz kolonlu satır normalize edilir. SQL eklerse başarı sayacı bir artar.
- **Yapısal hata.** Yedi kolonlu `DEMO-B` önce parser sonucu `formatError` alır ve `INVALID_FORMAT` kaydı oluşur.
- **Alan hataları.** Boş `First Name`, `bad-email` ve `1980-02-31` içeren sekiz kolonlu `DEMO-C` birden fazla mesajla tek `VALIDATION_ERROR` üretir.
- **Mükerrer.** Tüm validasyonları geçen bir `DEMO-A`, kimlik kurallarından biriyle çakışırsa `DUPLICATE_CUSTOMER` olur. Bu karar processor sonrasında verilir.

`ImportErrorBatchRepository.insertErrors` satır konumu, Customer ID, tip ve mesaj yazar. Şemadaki `raw_data` alanı bu insert’te kullanılmaz. Kaynaklar [CustomerValidator.java](../src/main/java/com/dataflow/customerimport/validation/CustomerValidator.java), [NationalIdValidator.java](../src/main/java/com/dataflow/customerimport/validation/NationalIdValidator.java), [CustomerItemProcessor.java](../src/main/java/com/dataflow/customerimport/batch/processor/CustomerItemProcessor.java), [CustomerItemWriter.java](../src/main/java/com/dataflow/customerimport/batch/writer/CustomerItemWriter.java), [ImportErrorBatchRepository.java](../src/main/java/com/dataflow/customerimport/repository/ImportErrorBatchRepository.java).

<a id="bolum-12"></a>

## Bölüm 12 — PostgreSQL ve veritabanı mimarisi

### İş şeması ve ilişkiler

Flyway üç migration’ı sırasıyla çalıştırır. `ddl-auto=validate`, Hibernate’in mevcut entity eşleşmelerini kontrol etmesini sağlar. Migration SQL’i constraint, index ve varsayılanların kaynağıdır. Framework metadata’sı ayrı initializer’dan gelir. Bir import işinin sıfır veya daha çok müşterisi ve hata kaydı olabilir. Müşteri ve hata satırının bir iş referansı zorunludur.

```mermaid
erDiagram
    IMPORT_JOBS ||--o{ CUSTOMERS : kaynak
    IMPORT_JOBS ||--o{ IMPORT_ERRORS : hata
    IMPORT_JOBS {
        BIGINT id PK
        UUID job_uuid UK
        VARCHAR status
        BIGINT processed_records
    }
    CUSTOMERS {
        BIGINT id PK
        BIGINT import_job_id FK
        VARCHAR customer_id UK
        VARCHAR national_id UK
    }
    IMPORT_ERRORS {
        BIGINT id PK
        BIGINT import_job_id FK
        BIGINT row_number
        VARCHAR error_type
    }
```

### import_jobs — iş durumu ve sayaçlar

| Kolon | Tip ve null/default davranışı |
|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY`, PK. |
| `job_uuid` | `UUID NOT NULL`, `uq_import_jobs_uuid`. Uygulama UUID üretir. |
| `file_name` | `VARCHAR(255) NOT NULL`. |
| `storage_path` | `TEXT NOT NULL`. |
| `file_size` | `BIGINT NOT NULL`, `chk_import_jobs_file_size` pozitif bayt sayısı. |
| `status` | `VARCHAR(30) NOT NULL DEFAULT 'PENDING'`. `chk_import_jobs_status`, beş iş durumunu sınırlar. |
| `total_records` | `BIGINT NULL`, sayım bitene dek bilinmeyebilir. |
| `processed_records`, `success_records`, `error_records`, `duplicate_records` | Hepsi `BIGINT NOT NULL DEFAULT 0`. |
| `uploaded_at` | `TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP`. |
| `started_at`, `completed_at` | `TIMESTAMPTZ NULL`, durum ilerledikçe değer alır. |
| `failure_reason` | `TEXT NULL`. |

`chk_import_jobs_counters` negatif değerleri, `chk_import_jobs_processed` üç alt sayacın toplamıyla uyuşmayan ilerlemeyi, `chk_import_jobs_total` bilinen toplamı aşmayı reddeder. `chk_import_jobs_dates` başlangıç ve bitişin upload’dan önce olmasını, her ikisi doluyken bitişin başlangıçtan önce olmasını engeller. `idx_import_jobs_uploaded_at(uploaded_at DESC, id DESC)` geçmiş sırasına, `idx_import_jobs_pending(uploaded_at, id) WHERE status = 'PENDING'` bekleyen satırların aranmasına elverişlidir. Mevcut launcher ID ile günceller ve `PENDING` işleri tarayan arka plan tüketicisi yoktur. Kaynak [V1 migration](../src/main/resources/db/migration/V1__create_import_jobs.sql).

### customers — işlenmiş müşteri

| Kolon | Tip ve null/default davranışı |
|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY`, PK. |
| `customer_id`, `national_id` | Sırasıyla `VARCHAR(50)`, `VARCHAR(11)`. İkisi de NOT NULL ve ayrı UNIQUE. |
| `first_name`, `last_name` | `VARCHAR(100) NOT NULL`. |
| `email`, `phone` | `VARCHAR(254) NOT NULL`, `VARCHAR(16) NOT NULL`. |
| `birth_date`, `created_date` | `DATE NOT NULL`, `TIMESTAMPTZ NOT NULL`. |
| `import_job_id` | `BIGINT NOT NULL`, `fk_customers_import_job` ile `ON DELETE RESTRICT`. |
| `imported_at` | `TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP`. |

`uq_customers_customer_id` ve `uq_customers_national_id` bütün tabloyu kapsar. `chk_customers_national_id` PostgreSQL regex’iyle ilk haneyi ve 11 rakamlık yapıyı sınar. `idx_customers_import_job_id` işe bağlı listelemenin ve FK erişiminin iş yüküne yardım eder. Filtreyle birlikte `ORDER BY id` kullanıldığında optimizer veri dağılımına göre ayrıca sıralama seçebilir. Kaynak [V2 migration](../src/main/resources/db/migration/V2__create_customers.sql).

### import_errors — her kaynak satırı için hata özeti

| Kolon | Tip ve null/default davranışı |
|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY`, PK. |
| `import_job_id` | `BIGINT NOT NULL`, `fk_import_errors_job` ve `ON DELETE RESTRICT`. |
| `row_number` | `BIGINT NOT NULL`, `chk_import_errors_row_number` pozitif değer ister. |
| `customer_id` | `TEXT NULL`. Yapısal hata sırasında kimlik bulunmayabilir, hatalı kaynak kimliği müşteri sütunundan daha uzun olabilir. |
| `error_type` | `VARCHAR(50) NOT NULL`, `chk_import_errors_type` üç enum değerini izinli kılar. |
| `error_message` | `TEXT NOT NULL`, writer birden çok mesajı tek metin yapabilir. |
| `raw_data` | `JSONB NULL`. Batch INSERT bu alanı doldurmaz. |
| `created_at` | `TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP`. |

`uq_import_errors_job_row` aynı işe aynı fiziksel satırın ikinci kez hata olarak eklenmesini engeller ve `import_job_id, row_number` B-tree anahtarını da oluşturur. Hata export’unun iş filtresi ve artan satır sırası bu bileşik anahtarın ön ekini ve sırasını kullanabilir. Kaynak [V3 migration](../src/main/resources/db/migration/V3__create_import_errors.sql).

### MySQL deneyiminden PostgreSQL kavramlarına

- **Identity ve BIGINT.** `GENERATED ALWAYS AS IDENTITY`, MySQL’deki `AUTO_INCREMENT` gibi sunucuda kimlik üretir. PostgreSQL altta sequence kullanır. Sequence boşlukları rollback veya çakışmalarla normaldir. API sayacını en büyük ID’den türetmek yanlıştır.
- **UUID ve zaman.** `UUID` yerleşik, 128 bitlik veri tipidir. `TIMESTAMPTZ` bir anı tutar ve çıktı oturum zaman diliminde biçimlenebilir. Kaynak dilim adını saklamak ayrı bir veri modelidir. Takvim günü yalnız `DATE` ile temsil edilir.
- **JSONB.** Ayrıştırılmış, sorgulanabilir JSON temsili esnek şema sağlar. Projedeki hata akışı tam ham satır yerine hata özeti ve opsiyonel Customer ID saklar.
- **ACID ve MVCC.** Atomiklik bir chunk’ın üç iş yazısını birlikte bağlar. Consistency şema ve uygulama kurallarından gelir. Isolation eşzamanlı sorguların birbirini nasıl gördüğünü tanımlar. Durability başarılı commit’in kalıcılığıdır. PostgreSQL’in varsayılan `READ COMMITTED` ayarında her SQL ifadesi yeni snapshot alır. Uygulama iş yazıları için ayrı isolation seviyesi seçmez. Spring Batch execution oluşturma işlemleri kendi metadata isolation ayarına sahiptir.
- **Kilitler.** Satır güncellemesi ve benzersizlik denetimi rakip işlemlerin beklemesine neden olabilir. İki transaction ters sırada örtüşen anahtarları tutup birbirini beklerse PostgreSQL deadlock algılar ve birini iptal eder. Optimistic locking sürüm doğrulamasıyla çakışmayı fark eder. Batch metadata’da `VERSION` bunun içindir. Pessimistic locking `SELECT … FOR UPDATE` gibi bir sorguyla önceden kilit alır. İş akışı `markProcessing` için beklenen durum filtreli tek UPDATE, müşteriler için UNIQUE/ON CONFLICT kullanır.
- **Pool.** HikariCP bağlantıları yeniden kullanır. Aynı DB bağlantı havuzu import, metadata, API ve export baskısını hisseder. Connection sayısını artırmak DB’nin CPU, I/O ve kilit sınırlarını artırmaz. Bu kaynak için özel Hikari boyutu kodda belirtilmemiştir.

Kaynaklar [application.properties](../src/main/resources/application.properties), [PostgreSQL transaction isolation](https://www.postgresql.org/docs/18/transaction-iso.html).

<a id="bolum-13"></a>

## Bölüm 13 — Mükerrerlik kontrolü

### İki anahtar, üç çakışma alanı

`customers.customer_id` dış sistemin müşteri anahtarı, `national_id` ikinci tekillik anahtarıdır. Her biri bağımsız UNIQUE olduğu için çakışma ikisinden herhangi biriyle oluşur. Bir çift üzerinde bileşik UNIQUE, yalnız iki değeri de aynı olan satırı engellerdi. Mükerrerlik her import’a özel bir kapsam taşımaz.

1. **Aynı chunk ve Customer ID:** `CustomerItemWriter.write` geçerli sonuçların Customer ID değerini yerel `HashSet` içine ekler. İlk ekleme başarılı, sonraki ekleme `false` olur. İkinci aday SQL’e gitmeden bir hata kaydı oluşturur.
2. **Aynı chunk ve National ID:** Writer National ID için ikinci bir set tutmaz. Farklı Customer ID’li adayların ikisi de SQL’e gider. PostgreSQL benzersiz indeksle hangisinin yazıldığına karar verir.
3. **Farklı chunk, dosya ve eşzamanlı işler:** Yeni chunk yeni set oluşturur. Önceki chunk’lar ve diğer job’lar için koruma DB’de sürer. Eşzamanlı işlem aynı UNIQUE anahtarda bekleyebilir. Öteki işlem commit ederse çakışan satır atlanır, rollback ederse bekleyen taraf ekleme fırsatı bulabilir.

### Neden SELECT + INSERT yarışı oluşur?

```mermaid
sequenceDiagram
    participant A as Worker A
    participant P as PostgreSQL
    participant B as Worker B
    A->>P: SELECT kimlik X
    P-->>A: Satır yok
    B->>P: SELECT kimlik X
    P-->>B: Satır yok
    A->>P: INSERT X, COMMIT
    B->>P: INSERT X
    P-->>B: UNIQUE hatası veya çatışma politikası
```

A ve B aynı anda henüz kalıcı satır görmez. Uygulamadaki ön okuma tekilliği garanti edemez. `SELECT FOR UPDATE` geleneksel satır kilidiyle bulunmayan satırı kilitleyemez. Ayrı iki sorgu ayrıca satır başına SQL ve ağ maliyeti doğurur. Proje şu yapıda tek toplu prepared statement kurar:

```sql
INSERT INTO customers (..., import_job_id)
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?), (...)
ON CONFLICT DO NOTHING
RETURNING customer_id
```

Burada `...` yalnız kısaltmadır. Dynamic SQL’e eklenen metin placeholder gruplarıdır. Gerçek değerler JDBC parametresidir. `ON CONFLICT DO NOTHING` hedef belirtmediği için mevcut iki müşteri UNIQUE kuralını kapsar. `RETURNING` gerçekten yazılan Customer ID’leri verir. Writer kendisine özgü `validCustomers` ile bu seti karşılaştırır ve eksik kimlikleri `DUPLICATE_CUSTOMER` olarak kaydeder. DB’nin `CHECK`, FK veya `NOT NULL` ihlali bu iş sınıfına dönüşmez. Normalde statement ve chunk başarısız olur. Kaynaklar [CustomerBatchRepository.java](../src/main/java/com/dataflow/customerimport/repository/CustomerBatchRepository.java), [CustomerItemWriter.java](../src/main/java/com/dataflow/customerimport/batch/writer/CustomerItemWriter.java), [PostgreSQL INSERT](https://www.postgresql.org/docs/18/sql-insert.html).

### Sınır durumları ve savunulabilir iş kuralları

| Senaryo | Mevcut karar ve sonuç |
|---|---|
| Birinci satır alan validasyonunda düşer, aynı Customer ID’li ikinci satır geçer. | Birinci satır seti işgal etmez. Sonraki geçerli aday yazılabilir. |
| Aynı chunk’ta A/X ve A/Y geçerli. Veri tabanında X kayıtlı. | Set A/X’i seçer, A/Y’yi önceden mükerrer sayar. DB A/X’i de X yüzünden atlayabilir. A için iki hata ve sıfır insert oluşur. İlk geçerli adayı öncelemek mevcut davranıştır. Beklenti ilk yazılabilir adayı kabul etmekse bu kuralı gereksinimde netleştirip yeniden tasarlamak gerekir. |
| Çakışan iki dosyanın yükleme sırası belli. | Hangisinin kazanacağı DB’ye ulaşma ve commit düzenine bağlıdır. Yükleme zamanı önceliği garantisine ihtiyaç duyulursa ayrı sıralama kuralı gerekir. |
| Yeni bir benzersiz indeks eklenir. | Hedef belirtilmeyen `ON CONFLICT` onu da kapsayabilir. “Duplicate Customer ID or National ID” mesajının kapsamı bu değişiklikle gözden geçirilmelidir. |
| Çakışan dosyaların anahtarları ters sırada gelir. | Tekillik sağlanır. Çok anahtarlı seri dışı kilit ediniminde deadlock yine mümkündür. Mevcut step özel retry tanımlamaz. |

`CustomerImportIntegrationTest.insertsSharedNationalIdOnlyOnceWhenTwoJobsReachTheInsertTogether`, iki worker’ı `CyclicBarrier` ile müşteri insert’i önünde buluşturup gerçek PostgreSQL UNIQUE kuralını hedefler. Kaynak testten davranış niyeti okunur. Eşzamanlı kazanan için önceden belirlenmiş iş UUID’si beklemek bu tasarımı yanlış yorumlar. Kaynak [CustomerImportIntegrationTest.java](../src/test/java/com/dataflow/customerimport/integration/CustomerImportIntegrationTest.java).

<a id="bolum-14"></a>

## Bölüm 14 — Transaction ve veri tutarlılığı

### Gerçek sınırlar

| Aşama | Transaction ve sonuç |
|---|---|
| HTTP doğrulama ve disk kopyası | Dosya sistemi işi. `ImportJobService.upload` bir üst `@Transactional` sınırı kurmaz. |
| `saveAndFlush(importJob)` | Spring Data JPA repository yazma transaction’ı, flush SQL’i erkenden gönderir. Repository çağrısı çevresinde daha üst bir transaction olmadığı için başarılı dönüşte kayıt transaction’ı tamamlanır. |
| Kuyruğa ekleme | Kaydedilen iç ID ve depolama yolu task’a verilir. JVM kuyruğu DB commit’ine atomik bağlanmaz. |
| `markProcessing`, `updateTotalRecords` | Worker’da iki ayrı JDBC güncellemesi. Arada dosya sayımı vardır. |
| Batch chunk | Enjekte edilen `PlatformTransactionManager` ile okuma, işlem ve yazmanın transaction’ı. Müşteri INSERT’i, hata JDBC batch’i, sayaç ve step checkpoint güncellemesi aynı sınır içindedir. |
| `markFinished` | Ayrı `REQUIRES_NEW` transaction. Genel iş durumunu daha önce commit edilmiş sayılara göre günceller. |
| Kaynak silme | `markFinished` dönüşünden sonra olası fiziki silme. IO hatasında log uyarısı. |
| Listeleme ve export | `ImportQueryService` ve iki `CsvExportService` metodu read-only transaction kullanır. |

`flush`, persistence context değişikliklerini SQL’e senkronize eder. SQL yürütülmüş ve constraint kontrol edilmiş olsa bile içinde bulunulan transaction daha sonra rollback edilebilir. `save()` repository üzerinden entity’yi kalıcılık bağlamına alır, `saveAndFlush()` ek olarak derhal flush ister. `Propagation.REQUIRED` varsa çalışan transaction’a katılır, yoksa başlatır. `REQUIRES_NEW` dış transaction varsa askıya alıp bağımsız bir transaction başlatır. Thread’e bağlanan işlem bağlamı worker’a otomatik aktarılmaz.

Aynı DataSource ve uyumlu transaction manager kullanıldığında `JdbcTemplate` mevcut Spring transaction’ına bağlanır. JPA ve JDBC’nin birlikte çalışması bunun sonucudur. Chunk yazıcı akışındaki üç iş repository’si doğrudan JDBC kullanır. Upload `saveAndFlush` ve okuma servislerindeki JPA sorguları kendi sınırlarında çalışır. `readOnly=true` okuma niyeti ve altyapı optimizasyonları sağlar. Uygulama seviyesinde yazma yetkisi ve erişim denetimi ayrıca tasarlanır. Varsayılan PostgreSQL `READ COMMITTED` altında API, işlem sırasında son commit edilmiş sayaçları gözler. Kaynaklar [ImportJobService.java](../src/main/java/com/dataflow/customerimport/service/ImportJobService.java), [CustomerImportBatchConfig.java](../src/main/java/com/dataflow/customerimport/config/CustomerImportBatchConfig.java), [ImportQueryService.java](../src/main/java/com/dataflow/customerimport/service/ImportQueryService.java), [CsvExportService.java](../src/main/java/com/dataflow/customerimport/service/CsvExportService.java).

### İlk 1.000 satır yazıldı, ikinci chunk çöktü

```mermaid
sequenceDiagram
    participant W as Import worker
    participant B as Spring Batch
    participant P as PostgreSQL
    W->>B: JobOperator.start
    B->>P: Chunk 1 yazıları ve checkpoint
    B->>P: COMMIT
    B->>P: Chunk 2 müşteri ve hata yazıları
    P-->>B: Sayaç güncellemesi başarısız
    B->>P: ROLLBACK
    B->>P: Başarısız step ve job metadata
    B-->>W: JobExecution FAILED
    W->>P: markFinished bağımsız transaction
```

Birinci chunk 1.000 müşteri commit ettiyse `customers` içinde kalırlar. O chunk hata kayıtları da üretmiş olsaydı onlar da korunurdu. İkinci chunk’ın müşteri SQL’i veya hata insert’i başarıyla çalışmış olsa bile sayaç güncellemesinde exception olursa ikinci chunk’taki tüm yazılar geri alınır. `import_jobs` ilk chunk sayaçlarını ve önceden kaydedilmiş toplamı taşır. İkinci chunk checkpoint’i ileri alınmaz. Batch başarısızlık metadata’sı, rollback sonrası step ve job execution finalizasyonunda tutulur. Metadata’daki her sayaç müşteri INSERT adediyle birebir eşit yorumlanamaz. Launcher Batch durumu tamamlanmadığı için `markFinished(false, …)` ile işi `FAILED` yapar ve dosyayı saklar. “Önceki chunk başarılıydı” uygulama sonucunu `PARTIALLY_COMPLETED` yapmaya yetmez. İş durumu yazımı sırasında DB de erişilemezse son durum kalıcılaşmayabilir.

`updateCounters`, `SET processed_records = processed_records + ?` ve diğer sayaç artışlarını tek UPDATE’te yapar. `WHERE id = ? AND status = 'PROCESSING'` ile beklenen durum aranır. Güncellenen satır sayısı 1 değilse exception bütün chunk’ı geri alır. Bu model uygulamada sayaç okuyup yeni değeri hesaplayarak yazmanın oluşturduğu lost update penceresini kaldırır. `CustomerImportIntegrationTest.rollsBackCustomersErrorsAndCountersOfFailedChunkAndRetainsSource`, write sonrası sayaç hatasını test eder. Kaynaklar [ImportJobBatchRepository.java](../src/main/java/com/dataflow/customerimport/repository/ImportJobBatchRepository.java), [CustomerImportIntegrationTest.java](../src/test/java/com/dataflow/customerimport/integration/CustomerImportIntegrationTest.java).

### Disk ve DB arasındaki kesinti pencereleri

Disk move başarılı, kayıt transaction’ı başarısız olduğunda dosya elde kalır. DB satırı kaydedildiğinde JVM kuyruk kaydı henüz yapılmamış olabilir. Başarı durumu commit edildikten ve disk silmeden önce süreç durursa tamamlanmış işin CSV’si kalabilir. Ayağa kalkınca DB satırı, depolanan dosya ve checkpoint’i uzlaştıracak tasarım için kalıcı kuyruk/outbox, idempotent sahiplenme, içerik doğrulaması ve saklama politikası düşünülür. Bunların her biri kesinti sonrası beklenen davranışa göre seçilir.

<a id="bolum-15"></a>

## Bölüm 15 — Asenkron çalışma ve concurrency

### İş parçacığından görev planlamaya

Uygulama açılışındaki main thread Spring’i başlatır. HTTP container’ın request thread’i upload doğrulaması, disk kopyası, JPA kaydı ve `taskExecutor.execute` çağrısını yapar. Ayrı `csv-import-*` worker’ı `processJob` içinde sayar, Batch’i senkron çalıştırır ve sonucu sonlandırır. Asenkronluk HTTP yanıtı ile import süresini ayırır. HTTP yanıtı için dosyanın alınması ve saklanması hâlâ gerekir.

`BatchExecutorConfig.importTaskExecutor` bir `ThreadPoolTaskExecutor` bean’idir. Varsayılan `app.batch.parallel-files=3` ile core ve max 3, `app.batch.queue-capacity=20` ile bekleme kuyruğu 20’dir. Core ve max eşit olduğundan bu ayarlarda dört ve üzeri eşzamanlı işçi yaratılmaz. `BATCH_PARALLEL_FILES` ve `BATCH_QUEUE_CAPACITY` çalışma ortamında ayarlanabilir. Her worker bir dosyanın sayımını ve job çalışmasını sırayla yürütür. Step’e satır paralelliği için executor verilmez.

| Bir anda executor’a ulaşan görev | Worker | Bekleyen | Reddedilen |
|---:|---:|---:|---:|
| 1 | 1 | 0 | 0 |
| 3 | 3 | 0 | 0 |
| 5 | 3 | 2 | 0 |
| 23 | 3 | 20 | 0 |
| 24 | 3 | 20 | 1 |
| 100 | 3 | 20 | 77 |

Bu tablo bir anlık kapasite senaryosudur. İlk kabulden son gönderime kadar hiçbir slot boşalmadığını varsayar. Gerçek HTTP upload ve disk kopyaları farklı sürede bitebilir, dolayısıyla 100 talep gönderildiği anda bu kadar ret garanti edilemez. Reddedilen görev için `ImportJobLauncherService.launch` exception yakalar ve `markFailedIfPending` yürütür. `ImportJobService.upload` response’u ilk JPA nesnesinden map ettiği için upload yine HTTP 202 dönebilir ve ilk DTO `PENDING` gösterebilir. Güncel sorgu DB’de `FAILED` durumunu okur. Reddedilme, staging ve DB kaydından sonra tespit edildiği için upload maliyetini de kapsar.

### Scope, paylaşılan durum ve yarışlar

- Reader’ın parser object’i ve `readCount` alanı değişkendir. `@StepScope` her StepExecution için ayrı hedef nesne üretir. Singleton reader farklı dosyaların ilerlemesini karıştırabilir. Writer’ın step scope’u runtime `importJobId` bağlamak içindir. Writer koleksiyonları `write` çağrısının yerel değişkenleridir.
- Stateless processor ve validator bean’leri paylaşılır. Doğrulama hata listesi her metot çağrısında yeniden yaratılır ve mevcut libphonenumber yardımcı sınıfı ortak kullanılır.
- `markProcessing`, `UPDATE … WHERE id=? AND status='PENDING'` sonucunu kontrol eder. Aynı iş iki kez başlatılmak istenirse yalnız bir worker koşulu sağlayabilir. Farklı işlerin müşteri anahtar yarışı ise PostgreSQL UNIQUE üzerinden çözülür.
- Sınırsız işçi thread’i stack belleği, context switch ve scheduler baskısını, dosya tanıtıcısı kullanımını ve JDBC pool beklemesini artırır. Küçük bounded pool bir kapasite sınırı sunar. Job süresine göre queue delay ve reddedilme ayrı gözlenir.

`@Async`, doğru proxy sınırından çağrıldığında aynı executor’ı kullanabilen deklaratif alternatiftir. Hata bildirimi dönüş tipine göre `Future` veya async exception handler’a taşınabilir. Mevcut explicit `execute` yaklaşımı submission hatasının yakalandığı yeri görünür kılar. Dosya içi paralellik eklenirse parser state, checkpoint sırası, mükerrer aday önceliği ve writer transaction’ı tekrar tasarlanmalıdır. Dosya paralelliği her işin ayrı okuyucu ve sayaca sahip olmasıyla daha basit kalır.

Shutdown’da `setWaitForTasksToCompleteOnShutdown(true)` ve `setAwaitTerminationSeconds(60)` orderly kapanışta kabul edilmiş task’ların tamamlanmasını beklemeyi tanımlar. JVM zorla sonlandırılırsa veya altyapı 60 saniyeden önce kill uygularsa bellek kuyruğu kalıcı değildir. Uzun worker görevleri de container yaşam döngüsü ve datasource kapanışıyla yarışabilir. Kaynaklar [BatchExecutorConfig.java](../src/main/java/com/dataflow/customerimport/config/BatchExecutorConfig.java), [ImportJobLauncherService.java](../src/main/java/com/dataflow/customerimport/service/ImportJobLauncherService.java), [CustomerImportBatchConfig.java](../src/main/java/com/dataflow/customerimport/config/CustomerImportBatchConfig.java).

<a id="bolum-16"></a>

## Bölüm 16 — REST API ve frontend iletişimi

### Servlet deneyiminden kaynak odaklı API'ye

Klasik Servlet'te `doPost` içinde form parçasını siz açar, durum kodunu ve yanıt gövdesini siz yazarsınız. Dataflow'da Spring MVC yolu ve metodu eşleştirir, `@RequestParam("file")` ile multipart parçasını bağlar, `@PathVariable UUID` ile metni dönüştürür, DTO'yu JSON'a serileştirir. Tarayıcı ile sunucu arasındaki sözleşme HTTP metodu, URL, başlık, durum kodu ve gövdeyle kurulur. REST kaynakları dosya aktarımı, işlem müşterileri ve hata satırlarıdır. `/summary` aktarımın hesaplanmış görünümü, `/export` CSV gösterimidir.

### Uçların gerçek sözleşmesi

GET uçları istek gövdesi kullanmaz. Aşağıdaki iş kimliği parametresi URL yolundaki UUID'dir. Sayfalı uçlar `page` ve `size` query parametrelerini alır. JPA repository adları Java paketlerine göredir.

| HTTP ve yol | Controller → servis → veri kaynağı | Başarılı yanıt, arayüz ve hata sınırı |
| --- | --- | --- |
| `POST /api/imports` | `ImportController.upload` → `ImportJobService.upload` → `FileValidator`, `FileStorageService`, `ImportJobRepository.saveAndFlush`, launcher | Multipart `file`. `202` ve `ImportUploadResponse`. `uploadCsv` ve Yeni Aktarım ekranı. Geçersiz dosya veya eksik parça `400`, multipart limit aşımı `413`, depolama/beklenmeyen hata `500`. |
| `GET /api/imports` | `ImportController.getJobs` → `ImportQueryService.getJobs` → `ImportJobRepository.findAll` | `200`, `PageResponse<ImportJobResponse>`. Dashboard ve Geçmiş. Sayı olmayan parametre `400`. |
| `GET /api/imports/{jobId}` | `ImportController.getJob` → `ImportQueryService.getJob` → `ImportJobRepository.findByJobUuid` | `200`, `ImportJobResponse`. Ayrıntı, iki kayıt sekmesinin üst bölümü ve yükleme sonrası iş göstergesi. UUID biçimi `400`, tanınmayan UUID `404`. |
| `GET /api/imports/{jobId}/customers` | `ImportController.getCustomers` → `ImportQueryService.getCustomers(UUID,…)` → iş araması ve `CustomerRepository.findByImportJobId` | `200`, `PageResponse<CustomerResponse>`. İşin Müşteriler sekmesi. Kötü parametre `400`, tanınmayan iş `404`. |
| `GET /api/imports/{jobId}/errors` | `ImportController.getErrors` → `ImportQueryService.getErrors` → iş araması ve `ImportErrorRepository.findByImportJobId` | `200`, `PageResponse<ImportErrorResponse>`. Hatalı Kayıtlar sekmesi. Kötü parametre `400`, tanınmayan iş `404`. |
| `GET /api/imports/{jobId}/summary` | `ImportController.getSummary` → `ImportQueryService.getSummary` → `ImportJobRepository.findByJobUuid` | `200`, `ImportSummaryResponse`. Güncel UI doğrudan çağırmaz. Kötü UUID `400`, tanınmayan iş `404`. |
| `GET /api/imports/{jobId}/customers/export` | `ImportController.exportCustomers` → iş kontrolü ve `CsvExportService.exportCustomers` → iş repository'si ve JDBC `customers` sorgusu | `200`, CSV attachment. İşin Müşteriler sekmesindeki bağlantı. Akış öncesi `400/404`. |
| `GET /api/imports/{jobId}/errors/export` | `ImportController.exportErrors` → iş kontrolü ve `CsvExportService.exportErrors` → iş repository'si ve JDBC `import_errors` sorgusu | `200`, CSV attachment. Hatalı Kayıtlar sekmesindeki bağlantı. Akış öncesi `400/404`. |
| `GET /api/customers` | `CustomerController.getCustomers` → `ImportQueryService.getCustomers(int,int)` → `CustomerRepository.findAll` | `200`, `PageResponse<CustomerResponse>`. Genel Müşteri Dizini. Sayı olmayan parametre `400`. |
| `GET /actuator/health` | Spring Boot Actuator sağlık endpoint'i | Sağlıklı örnekte `200` ve `{"status":"UP"}`. Dockerfile sağlık denetimi buraya bakar. Uygulama controller'ı üzerinden geçmez. |

Kaynaklar `controller/ImportController.java:26–113`, `controller/CustomerController.java:13–23`, `service/ImportQueryService.java:33–105`, `docs/api.md`.

### Multipart, durum kodları ve DTO sınırı

Tarayıcı `FormData` alanına `file` anahtarıyla dosyayı ekler. Boundary değerini ve `Content-Type` başlığını tarayıcı oluşturur. Sunucunun efektif dosya sınırı 256 MB, multipart istek sınırı 260 MB ve disk eşiği `0B` olarak tanımlıdır. Başlık kontrolü dosya kalıcı alana alınmadan önce çalışır. Sözleşmedeki `202 Accepted` yanıtı dosya adı, byte boyutu, zaman, UUID ve başlangıç durumu taşır. Başarılı satır sayısını görmek için iş kaynağı okunur. Aynı dosyanın tekrar POST edilmesi yeni UUID ile ayrı iş oluşturabilir.

`PageResponse` alanları `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`. Varsayılanlar 0 ve 20, sayfa en az 0, boyut 1–200 aralığına çekilir. Geçmiş `uploadedAt DESC, id DESC`, iş müşterileri `id ASC`, genel dizin `id DESC`, hatalar `rowNumber ASC` sıralanır. Out-of-range sayfayı son sayfaya taşıyan servis kuralı yoktur. Uçlar JPA entity'si yerine mapper üzerinden sözleşmeye özgü alanları döndürür. Örneğin diskteki saklama yolu yayımlanmaz. `CustomerResponse` ise kimlik numarası, e-posta ve telefonu tam içerir. Hata yanıtındaki `rawData` alanı müşteri satırının tamamını açan bir kanal olarak kullanılmaz ve `ImportErrorMapper` bunu `null` verir. Statik DTO'ya sahip olmak alan düzeyinde maskeleme sağlamaz.

`ImportJobMapper.calculateProgress` toplam pozitifse işlenen/toplam hesabını iki ondalığa yuvarlar ve yüzdeyi 100 ile sınırlar. `ImportQueryService.getSummary`, başarıyı işlenen kayıtlara böler. Toplam 100, commit edilmiş 40 ve başarılı 30 olduğunda ilerleme %40, başarı oranı %75'tir. İşlenen sıfırsa oran `null`, başlangıç yoksa süre `null`. Başlamış işte bitiş yoksa süre o andan hesaplanır. `GlobalExceptionHandler` yanıtı `timestamp, status, error, message, path` alanlarıyla kurar. Geçersiz UUID parametre dönüşümünde yakalanır, geçerli ancak bulunamayan UUID repository aramasından sonra 404 olur. Depolama ve beklenmeyen hatalarda istemci genel mesajı alır. `FAILED` olan işin geçerli bir GET ile okunması `200` döner.

### CSV indirmede akışın iki ucu

Controller önce UUID'nin kayıtlı olduğunu doğrular, ardından `StreamingResponseBody` ile `text/csv;charset=UTF-8` ve `Content-Disposition: attachment` üretir. İndirme adı `customers-{jobId}.csv` veya `errors-{jobId}.csv`. Lambda çağrıldığında `CsvExportService` kendi salt okunur transaction'ında işi çözer, `PreparedStatement` üzerinden DB iş kimliğini bind eder ve `setFetchSize(1000)` kullanır. PostgreSQL JDBC'de uygun cursor koşulları arasında autocommit kapalı transaction ve forward-only sonuç kümesi bulunur. Fetch size işlenen satır sayısı limiti veya SQL sayfalaması anlamına gelmez. JDBC callback her satırı UTF-8 `CSVPrinter` üzerinden HTTP çıkışına yazar. BOM, elektronik tablo okuyucularında UTF-8 tanınmasına yardım eder. Hata CSV'si `rawData` içermez.

`sanitize` boşlukları önden göz ardı ederek `= + - @` başlangıçlarından önce tek tırnak ekler. Bu yüzden uluslararası telefon bile export'ta tırnak öneki alabilir. Sütunlar `ResultSet.getString` ile alınır. PostgreSQL zaman damgası metni ve telefon öneki nedeniyle export çıktısının yeniden aktarım öncesinde normalize edilmesi gerekebilir. Akışlama heap büyümesini sınırlar. Yavaş indirme açık JDBC bağlantısını, transaction'ı ve MVC async yürütme kapasitesini uzunca tutabilir. İstemci ağ bağlantısı koptuğunda kısmi dosya olasılığı vardır. HTTP yanıtı akmaya başladıktan sonra aynı yanıtta temiz bir JSON hata gövdesine dönmek güvenilir bir seçenek değildir.

```powershell
$base = 'http://localhost:8080'
curl.exe -i -F "file=@examples/customers-10000.csv;type=text/csv" "$base/api/imports"
# jobId değerini yükleme yanıtından alıp aşağıya yerleştir.
$job = '<jobId>'
curl.exe "$base/api/imports/$job/summary"
curl.exe --fail "$base/api/imports/$job/errors/export" --output errors.csv
```

<a id="bolum-17"></a>

## Bölüm 17 — JSP ve jQuery deneyiminden React'e

### Aynı ekranı iki farklı yaşam döngüsüyle düşünmek

JSP, Java tarafında HTTP isteğine HTML üretir. jQuery ile AJAX kullandığınızda tabloyu güncellemek için DOM düğümlerini seçer, boşaltır ve yeni satırları elle ekler, yükleme ve hata bölümlerini ayrıca gösterirsiniz. Dataflow'da `index.html` boş `#root` elemanını verir. `main.tsx` bu noktaya React kökünü bağlar. Tarayıcıdaki tek sayfalı uygulama (single-page application, SPA) JSON'u sonradan alır ve hangi tablo, hata veya yüklenme bileşeninin gösterileceğini state'ten türetir.

```tsx
// frontend/src/pages/CustomerDirectory.tsx
const [page, setPage] = useState(0)
const load = useCallback(
  (signal: AbortSignal) => getCustomerDirectory(page, signal),
  [page],
)
const { data, error, loading, retry } = useResource(load)
```

Bu örnekte `setPage` ile sayfa değişince bileşen tekrar çalışır, `load` fonksiyonunun kimliği değişir ve hook yeni isteği başlatır. JSX dönüşü o andaki görünümü tanımlar. React bir sonraki eleman ağacını öncekiyle uzlaştırır (reconciliation) ve gereken tarayıcı DOM değişikliklerini commit eder. Virtual DOM terimi bu deklaratif temsil için kullanılır. Ağ isteğinin veya her render'ın tüm DOM'u yeniden kurduğu anlamına gelmez. `CustomerTable` içindeki `key={row.customerId}`, yeniden sıralama ve eklemelerde satır kimliğini taşır.

### Props, state, ref ve effect

Props bir üst bileşenin sağladığı girdidir. `CustomerTable({ rows })` veriyi alır ve tablo üretir. Listeyi getiren state üst bileşende kaldığından aynı tablo hem genel dizinde hem işe özel sekmede kullanılır. State, bileşenin render'lar boyunca hatırladığı veridir. `NewImport` içindeki `dragging` değişince dropzone sınıfı değişir. Kontrollü form örneği `History` arama alanıdır. `value={search}` state'ten gelir ve `onChange` yeni değeri state'e yazıp sayfayı sıfırlar.

`useRef` render'lar arasında aynı kutuyu korur. `picker.current` gizli file input'u açar, kuyruktaki `running.current` eşzamanlı ikinci `start` çağrısını engeller. Ref değişimi tek başına render planlamaz, kullanıcıya görünen `busy` state olarak güncellenir. `useEffect` render'ın dışında kalan sistemlerle eşzamanlama kurar. `App` hash değişimine abone olur ve temizlemede dinleyiciyi söker. `useTheme` state'i HTML `data-theme`, meta rengi ve yerel depoya yazar. `useResource` effect'i fetch ve zamanlayıcıyı yönetir. Geliştirme `StrictMode` effect kurulumunu ve temizlemesini ek bir döngüyle sınayabilir. Cleanup eski isteğin yanıtını state'e uygulamayı önler.

`useCallback` fonksiyonun kimliğini bağımlılıklar değişene dek korur. Bu projede `load` kimliği istek kapsamı için anlamlıdır. `useMemo` hesaplanmış değeri bağımlılıklara göre önbelleğe alabilen React hook'udur. Dashboard toplamları ve grafik gruplaması mevcut kodda render sırasında tekrar hesaplanır. Önce ölçüm, sonra gerekiyorsa memoization, burada uygun tartışmadır. Context, temayı veya başka bir ortak değeri katmanlar boyunca taşımak için React'in sağladığı mekanizmadır. Bu projede tema `App`'ten `ConsoleLayout`'a props ile geçer. `useTheme`, `useResource` ve `useUploadQueue` yeniden kullanılabilir davranışı birleştiren custom hook'lardır.

### Yönlendirme ve TypeScript sözleşmesi

`parseRoute` hash'i `Route` union tipine dönüştürür. `App`, `route.page` ve `'jobId' in route` ile geçerli bileşeni seçer. Hash fragment HTTP isteğine dahil edilmediği için doğrudan bir iş detay linki açıldığında sunucuya `/imports/{id}` diye ayrı bir sayfa isteği gitmez. Sayfa sayısı ve ihtiyaç büyürse React Router nested route ve gezinti API'leri sunan bir alternatiftir. Mevcut yönlendirme `utils/routes.ts` ve tarayıcı `hashchange` API'sindedir.

`types/imports.ts` içindeki `interface ImportJob extends UploadResponse`, temel yükleme alanlarına ilerleme ve sonuç sayaçları ekler. `type JobStatus = …` belirli string değerlerinden oluşan bir union'dır. `Page<T>` aynı sayfa üst verisini müşteri, iş ve hata tipleriyle kullanır. `RecordsPage` türünde `kind` kontrolü, `result.content` öğelerinin `Customer` veya `ImportError` olmasını derleyiciye anlatır. Tipler Java generic'lerini andırır. Canlı JSON doğrulaması için ayrıca runtime şeması gerekir. `read<T>` başarı HTTP durumu ve JSON içerik tipi kontrol eder, dönen JSON alanlarını tek tek teyit etmez.

`uploadCsv` bir XHR işlemini `Promise<UploadResponse>` olarak paketler. Promise gelecekte tamamlanabilecek değer veya hatayı temsil eder. `await` o async fonksiyonun kalanını bekletir. Kuyruktaki her worker kendi aktarımını beklerken diğer worker'lar çalışabilir. ES Modules `import` ve `export` ile dosya sınırları kurar. `import type` yalnız derleme zamanındaki tipe işaret eder. `tsconfig.json` `strict`, `noUnusedLocals`, `noUnusedParameters` ve `noEmit` ile tip denetimini zorlar. `jsx: react-jsx` JSX dönüşümünü, `moduleResolution: Bundler` paket çözümlemesini tarif eder.

### Vite ve npm ile kaynak dosyadan dağıtım çıktısına

`package.json` paket aralıkları, Node gereksinimi ve npm komutlarını tutar. `package-lock.json` çözümlenmiş ağaçtır. `npm ci` bu kilitten `node_modules` kurar. `npm run dev`, kaynak değişikliklerini izleyen ve HMR sağlayan Vite sunucusunu açar. `npm run build`, önce `tsc --noEmit` ile tip kontrolünü yapar, sonra Vite ile statik üretim dosyalarını `dist` altına yazar. `npm run preview` bu çıktıyı yerelde önizler. Vite konfigürasyonundaki proxy dev ve preview için geçerlidir. Ayrı bir statik sunucuya koyulan `dist` için `/api` yönlendirmesi dağıtım katmanında sağlanmalıdır. İlgili giriş noktaları `frontend/index.html`, `frontend/src/main.tsx`, `frontend/package.json`, `frontend/tsconfig.json` ve `frontend/vite.config.ts`.

<a id="bolum-18"></a>

## Bölüm 18 — Ön yüz dizinleri ve kaynak dosyaları

### Kaynak haritası

```text
frontend/
├── index.html
├── package.json / package-lock.json
├── tsconfig.json / vite.config.ts / .env.example
└── src/
    ├── main.tsx
    ├── api/imports.ts
    ├── components/{CustomerTable,JobTable,Ui}.tsx
    ├── hooks/{useResource,useUploadQueue}.ts
    ├── layouts/ConsoleLayout.tsx
    ├── pages/{CustomerDirectory,Dashboard,History,JobWorkspace,NewImport}.tsx
    ├── theme/styles.css
    ├── theme/useTheme.ts
    ├── types/imports.ts
    └── utils/{csvUpload,format,routes}.ts
```

### Giriş, yaşam süresi ve ortak katmanlar

- `frontend/index.html` Türkçe belge dili, UTF-8, mobil viewport, tema meta etiketi ve `#root` sağlar. Module script `/src/main.tsx` girişidir.
- `main.tsx:15–52`, `App` kökünde route, toast dizisi, artan toast ID ref'i ve tema tutar. `notify` önceki son üç bildirimi alıp yenisini ekleyerek aynı anda en fazla dört toast bırakır. `dismiss` ID ile kaldırır. `navigate` hash'i ayrıştırır, sayfayı başa kaydırır. Route değişiminde önceki sayfa kaldırılabilir, `useUploadQueue` köke bağlı kaldığından sayfa geçişinde yükleme devam eder. Sayfa yenilemesi kökteki belleği sıfırlar.
- `layouts/ConsoleLayout.tsx:5–50` `route, dark, toggle, children` props'uyla kenar menüsü, başlık, tema düğmesi ve içerik alanını çizer. Bir işin alt sekmesindeyken Geçmiş menüsü vurgulanır. `İçeriğe geç` bağlantısı hash'i değiştirmeden `main#content` odağını alır. Layout ağ isteği başlatmaz, rota veya tema prop'u değiştiğinde görünümü günceller.
- `theme/useTheme.ts:3–10` `localStorage` içinden `dataflow-theme` okur, açık tema kaydı bulunmadığında koyu başlar. `toggle` state'i tersine çevirir. Effect, HTML temasını ve mobil tema rengini günceller, seçimi saklar. CSS media query ile sistem temasından başlamak bir tasarım seçeneğidir. Yerel tercih mevcut davranışı öngörülebilir kılar.
- `theme/styles.css` :root ve açık tema değişkenleri, layout ve bileşen sınıfları, chart, tablo, toast, yükleme, odak ve duyarlı ekran kurallarını birleştirir. 1200, 1020, 800, 585 piksel eşikleri ve `prefers-reduced-motion` kuralı vardır. Globalliğin bedeli sınıf adlarının çakışma ihtimalidir. CSS Modules bileşen kapsamını daha sıkı tanımlayan bir alternatiftir.
- `types/imports.ts:1–51`, `JobStatus`, `UploadResponse`, `ImportJob`, `Page<T>`, `Customer` ve `ImportError` ile UI sözleşmesini ifade eder. `totalRecords`, `progressPercentage` ve bazı zamanlar nullable'dır. UI hata modelinin `rawData` alanını kullanması gerekmez. Derleme zamanı tipi, canlı JSON alanlarına runtime garantisi vermez.
- `utils/routes.ts:1–13` `jobLink` ile fragment bağlantısı üretir ve `parseRoute` ile dört üst rota ile UUID biçimli detay, müşteri, hata rotalarını ayırır. Eşleşme yoksa `missing`. UUID'nin DB'de bulunması ayrı bir HTTP aramasıdır.
- `utils/format.ts:3–33` `count` ve `dateTime` için tr-TR formatlayıcıları modül seviyesinde bir kez kurar. `isActive` yalnız PENDING/PROCESSING'i kabul eder. `statuses` etiket ve renk eşler. `fileSize` 1024 katlarıyla biçimler, `elapsed` negatif farkı sıfıra çeker, `localDateKey` tarayıcının yerel takvim tarihini üretir. `tr-TR` dil tercihidir, sabit İstanbul saat dilimi atamaz.
- `utils/csvUpload.ts:1–32` `csvUploadError` ile uzantı, boşluk, 256 MiB sınırı ve ilk 4096 byte içindeki başlığı denetler. BOM'u kaldırır, virgüle göre başlığı ayırır ve sekiz beklenen sütunun tam sırasını kontrol eder. Bu hızlı ön denetim kullanıcının büyük dosyayı göndermeden geri bildirim almasını sağlar. Tam CSV parser ve backend doğrulaması ayrı köşelere sahiptir.
- `api/imports.ts:3–72` göreli `/api` yollarını kurar. `jobPath` ID'yi encode eder, `read<T>` Fetch, AbortSignal, `cache: 'no-store'`, HTTP/JSON denetimi ve hata mesajı çıkarımı uygular. `getJobs` sunucu sayfasını okur. `getAllJobs` sayfaları 200'lük ardışık isteklerle toplar ve UUID anahtarlı Map ile aynı kaydı bir kez tutar. `getJob`, `getCustomers`, `getCustomerDirectory`, `getErrors`, `exportUrl` kendi uçlarını sarar. `uploadCsv` XHR upload progress'i ve 202 + jobId kontrolünü Promise'e taşır. `onerror` bağlantı hatası gösterir.
- `hooks/useResource.ts:9–44` `load` ve isteğe bağlı `pollWhile` alır. Dışarıya `data, error, loading, retry` verir. `load` veya retry sürümü değişince eski sonucun görünmesini engeller. Effect temizliğinde istek iptali ve timer temizliği yapar. Bileşene göre kalan yük ve ölçek tartışması Bölüm 19'da.
- `hooks/useUploadQueue.ts` `add` dosyalara paralel ön kontrol uygular. Ad/boyut/son değişiklik birleşimi, aynı görünen seçimi Map üzerinden bir kez tutar. `update` immutable dizide ilgili satırı kısmi alanlarla değiştirir. `start` hazır kümenin snapshot'ını alır, `running` ref'i ile yeniden girişi engeller ve en çok üç worker ile kuyruğu tüketir. XHR progress state'e akarken render tekrarlanır. `remove` satırı siler. `retry` başarısız satırı hazır duruma döndürür. Gönderim manuel bir sonraki `start` ile olur. Başarısız yanıt nedeniyle tekrar gönderimde sunucuda daha önce oluşmuş bir işi aynı POST ile eşleyen idempotency anahtarı yoktur.

### Ortak UI bileşenleri

| Dosya ve öğe | Girdi, olay ve render |
| --- | --- |
| `components/CustomerTable.tsx` | `rows` prop'undan semantik tablo. Müşteri ID'si `key`. Doğum tarihi tarih string'i, createdDate yerel zaman gösterimi. Ağ, state, yükleme ve hata üst bileşende. Kimlik numarası açık gösterilir. |
| `components/JobTable.tsx` | `jobs` prop'u, `jobId` anahtarı, durum etiketi ve iki detay bağlantısı. Görünen kısa ID sekiz karakter, link tam UUID. Satır maliyeti gösterilen işler kadardır. |
| `components/Ui.tsx` — `Toast`, `Toasts` | Mesaj dizisi ve dismiss callback'i. Toast effect'i 5500 ms sonra kapatır, unmount temizler. Elle kapatma düğmesi ve `aria-live` var. |
| `components/Ui.tsx` — `Status`, `PageHeader`, `Empty` | Durum etiketini, başlık/aksiyonları ve boş görünümü props ile çizer. Yerel state ve API çağrısı içermez. |
| `components/Ui.tsx` — `ErrorNotice`, `Skeleton` | Hata mesajı ve retry handler'ı, placeholder satır sayısı ve isteğe bağlı CSS sınıfı. Görünüm ebeveynin hata/yükleme state'iyle değişir. |
| `components/Ui.tsx` — `Progress` | 0–100 arası görseli sınırlar. `null` ve `animate` ile belirsiz veya bekleyen görünüm kurar. ARIA değerleri belirli ilerlemeyi ifade eder. |
| `components/Ui.tsx` — `Pagination`, `Download` | İlki `page,pages,total,change` ile önceki/sonraki düğmelerini sınırlar ve insana 1 tabanlı gösterim verir. İkincisi `url` prop'uyla tarayıcıya attachment indirmesini devreder. Blob bellekte biriktirme ve özel indirme sonucu state'i yoktur. |

### Ekranların olay ve veri akışı

**Dashboard — `pages/Dashboard.tsx`.** `Dashboard`, `getAllJobs` ile iş metriklerini reduce eder ve son beş işi `JobTable` ile verir. `hasActiveJobs` dizide iş sürüyorsa polling ister. `chartDays` yükleme tarihine göre işlenenleri toplar. `ActivityChart` kendi `period` state'inde 7/14 seçer, en yüksek sayıya göre eksen oluşturur, çubuk genişliği/yüksekliği CSS yerleşimine dayalıdır. `Distribution` başarı, hata ve mükerrer props'undan conic-gradient ve açıklama üretir. İlk ağ bekleyişinde skeleton, hata halinde `ErrorNotice`, iş yoksa ilk aktarım bağlantılı `Empty` gösterilir. Büyük geçmişte metrik ve grafik hesabını sunucu agregasyonuna taşımak ağ, tarayıcı belleği ve render maliyetini azaltır.

**Yeni aktarım — `pages/NewImport.tsx`.** `NewImport` kuyruk prop'u, drag state'i ve input ref'i kullanır. Drop, çoklu dosya seçimi, başlatma, yeniden kuyruğa alma ve silme olaylarını hook'a bağlar. İlerleme olayları XHR byte yüzdesini günceller. `UploadedJobStatus` `jobId, initialStatus` props'u ile iş durumunu getirir, aktif durumlarda tekrar sorgular, toplam bilinmiyorsa belirsiz ilerleme, hata varsa durum yeniden alma düğmesi verir. `COMPLETED` ve `PARTIALLY_COMPLETED` gösteriminde %100 kullanır. İş tamamlanma durumu ile ağ gönderimi ayrı göstergelerdir. Büyük dosyada tarayıcı ön kontrolü yalnız başlık kesitini okur. Sunucu kabulünden sonra her görünür yüklenmiş satır ayrı durum isteği yaratabilir.

**Geçmiş — `pages/History.tsx`.** Sayfa, arama, durum, başlangıç ve bitiş state'i vardır. Filtre yokken API'den tek sayfa alınır. Bir filtre etkinleşince `getAllJobs` tüm sayfaları alır. Sonraki metin değişiklikleri `filtered` ve diğer load bağımlılıkları değişmedikçe eldeki dizide eşleşmeyi yeniden kurar. Arama dosya adı veya UUID, tarih kapsayıcı aralık ve tarayıcı gününe göre çalışır. Geçersiz tarih aralığında loader boş sonuç verir, ekran mesaj gösterir. `clear` filtreleri ve sayfayı sıfırlar. Hata/skeleton/boş/tablo dalları ve tekrar deneme vardır. Filtrelerin API ve uygun DB indeksleriyle bağlanması büyük geçmiş için alternatif oluşturur.

**Aktarım ayrıntısı ve kayıt sekmeleri — `pages/JobWorkspace.tsx`.** `JobWorkspace(jobId,tab)`, iş üst bilgisini getirir ve aktif işte polling yapar. `Details(job)` sayaçlar, yüzdeler, dosya ve tarih bilgisi ile varsa `failureReason` gösterir. Geçen süre render anındaki zamana göre hesaplanır. `JobReference` Clipboard API'ye yazar, olmazsa referansı görünür yapar ve job ID key'iyle durum sıfırlanır. `Records(jobId,kind,active)` kendi sayfasını yönetir. Job ve sekme birleşimi key'dir, bu değişirse sayfalama sıfırlanır ve eski effect temizlenir. `ErrorRows(rows)`, hata türünü etiketler ve satır numarasını anahtar yapar. `Records` skeleton, hata, boş sonuç, paginate ve CSV bağlantısı kullanır. `MissingPage` bozuk hash için Dashboard bağlantısı üretir. Veritabanında bulunmayan doğru biçimli UUID, normal `ErrorNotice` ile görünür.

**Genel müşteri dizini — `pages/CustomerDirectory.tsx`.** Props'suz sayfa. `page` state'i ve `useCallback` ile `getCustomerDirectory` isteği kurulur. Sayfa geçişi yeniden fetch yapar. Loading, hata ve retry, boş sonuç, toplam ve `CustomerTable` bulunur. Polling yoktur. Sayfa boyutu varsayılan UI ayarıyla 10. Çok derin sayfalar için backend keyset veya arama desteği düşünülebilir.

### Ekran ve backend eşlemesi

| Ekran | İstek ve kullanım |
| --- | --- |
| Dashboard | `GET /api/imports?page=n&size=200`, ilk sayfanın totalPages değerine kadar |
| Yeni Aktarım | `POST /api/imports`, sonra görünür kabul edilen iş başına `GET /api/imports/{jobId}` |
| Geçmiş | `GET /api/imports?page=n&size=10` veya filtre varken 200'lük sayfalar |
| İş ayrıntısı | `GET /api/imports/{jobId}` |
| İş müşterileri | İş ayrıntısı + `GET /api/imports/{jobId}/customers` ve bağlantı ile `/customers/export` |
| İş hataları | İş ayrıntısı + `GET /api/imports/{jobId}/errors` ve bağlantı ile `/errors/export` |
| Tüm müşteriler | `GET /api/customers?page=n&size=10` |

<a id="bolum-19"></a>

## Bölüm 19 — Ön yüz bağımlılıkları ve polling

### Beyan edilen sürüm ve kilitlenen sürüm

`frontend/package-lock.json` kök deklarasyonu `packages[""]`, çözülen sürüm `packages["node_modules/<ad>"].version` alanındadır. `^` uyumlu aralığı, `~5.9.3` bu minor serinin patch güncellemelerini ifade eder. Aşağıdaki tablo doğrudan bağımlılıkların tamamını kapsar. Alt bağımlılıklar bunlarla birlikte çözülür.

| Paket | Aralık → kilit | Kullanım, gerekçe ve alternatif |
| --- | --- | --- |
| `react` | `^19.2.0` → 19.3.1 | JSX bileşen yapısı, state, effect ve hook. Birçok ekranda ortak davranış taşınır. Tarayıcıda ayrı JS çalışma zamanı gerekir. Vue başka bileşen ve reaktivite yaklaşımı sunar. |
| `react-dom` | `^19.2.0` → 19.3.1 | `main.tsx` içinde `createRoot`. React ağacını DOM'a bağlar. Sunucuda HTML üretimi veya Preact alternatifi farklı uyumluluk ve yaşam döngüsü kararları getirir. |
| `lucide-react` | `^0.577.0` → 0.577.0 | Menü, durum, aksiyon ve grafik ikonları. SVG bileşenleri erişilebilir isimleri taşıyan düğmelerle birlikte kullanılır. Elle SVG daha az paket, daha fazla bakım ister. |
| `@types/node` | `^24.0.0` → 24.19.4 | Vite config'teki `process.cwd()` gibi Node API tipleri. Derleme aracının tiplerini sağlar. Projenin minimum çalıştırma sürümünü engine şartı verir. |
| `@types/react` | `^19.2.0` → 19.3.3 | JSX ve React hook/props tipleri. Tip denetimi için JS dışındaki bildirimler. UI runtime'da ayrıca yüklenmez. |
| `@types/react-dom` | `^19.2.0` → 19.3.0 | `react-dom/client` ve `createRoot` tipleri. Alternatif JS yaklaşımı bu tiplerden vazgeçebilir. |
| `@vitejs/plugin-react` | `^5.1.4` → 5.2.0 | `vite.config.ts` içinde React dönüşüm entegrasyonu ve Fast Refresh. Başka eklenti veya bundler aynı sorumluluğu farklı derleme hattına taşır. |
| `typescript` | `~5.9.3` → 5.9.3 | `tsc --noEmit` ve sıkı TSX/DTO tipi kontrolü. JS/JSDoc daha az tip altyapısı gerektirir, bazı sözleşme hatalarını daha geç bulur. |
| `vite` | `^7.3.1` → 7.3.8 | Dev server, HMR, build, preview ve proxy. Webpack daha çok kurulum denetimiyle benzer işi yapabilir. Dev proxy üretim ters vekili görevini üstlenmez. |

`package.json` Node için `^20.19.0 || >=22.12.0` ister. npm komutları ve kilit dosyası geliştirme ortamı ile derleme tekrarlanabilirliğini birlikte belirler.

### Projede bulunmayan yaygın paketlerin karşılığı

| Alternatif | Bu projedeki karşılık | Takas |
| --- | --- | --- |
| Axios | JSON için Fetch, gönderim ilerlemesi için XHR | Axios interceptor ve ortak HTTP seçenekleri sunar. Yerleşik API'lerin paket maliyeti yoktur. Hata sınıflandırma, iptal ve test yüzeyi uygulamaya aittir. |
| React Router | `parseRoute`, `jobLink`, `hashchange` | Az route için okunabilir. Nested route/loader, kompleks yönlendirme ve route testleri çoğaldığında kütüphane avantaj kazanır. |
| Material UI | `Ui.tsx` ve `styles.css` | Kendi UI parçaları görsel kontrol sağlar. Zengin erişilebilir bileşenler, klavye kalıpları ve tema ölçeğinde hazır sistem zaman kazandırabilir. |
| TanStack Query | `useResource` | Yerel state ve tek effect kolay izlenir. Paylaşılan cache, aynı kaynağın eşzamanlı çağrılarını birleştirme, backoff ve cache invalidation gibi davranışlar ayrıca tasarlanır. |
| Recharts | Dashboard'da CSS çubuk ve conic-gradient | Küçük iki grafik hafif kalır. Tooltip, eksen, etkileşim ve çok seri ihtiyaçları arttığında kütüphane bakım yükünü düşürebilir. |

### Üç saniye neyi ölçüyor?

`useResource.ts:14–37` effect kurulduğunda ilk isteği hemen başlatır. `await load(signal)` döndükten sonra, varsa son veri ile `pollWhile(data)` doğruysa `setTimeout(refresh, 3000)` planlar. Başlangıçtan başlangıca süre kabaca ağ/işleme süresi artı üç saniyedir. Dashboard için ağ/işleme süresi, ardışık alınan bütün sayfaların toplamıdır. Aynı hook effect'i içinde overlap oluşmaz. Bileşen kalkarsa, loader değişirse veya retry sürümü artarsa eski timer ve tarayıcı isteği temizlenir. İptal tarayıcının sonuca ilgisini keser ve sunucunun daha önce başlattığı SQL'i her durumda geri almaz.

- Dashboard, aldığı işlerin herhangi biri aktifken tüm geçmişi yeniler. İlk listede aktif iş yoksa sonradan başka bir sekmede açılan işi otomatik keşfedecek sürekli timer kurulmaz.
- Geçmiş, filtreli kullanımda tüm veri içinde, filtresiz kullanımda yüklenen sayfa içinde aktif iş arar. Filtrelenen görünümde eşleşmeyen aktif iş de polling'i sürdürebilir.
- İş çalışma alanı, iş kaynağını terminal duruma kadar yeniler. Müşteri veya hata sekmesi açıksa ikinci hook, kayıt listesini ebeveynin active prop'una göre yeniler. Aktiflik değişince kayıt effect'i yeniden kurulur ve son bir okuma yapar.
- Yeni Aktarımda görünür her kabul edilen iş satırı bir `UploadedJobStatus` hook'u çalıştırır. Üç XHR worker tavanı, aynı anda görünen geçmiş yüklemelerin durum sorgusu sayısını belirlemez.
- Genel müşteri dizini ilk açılış, sayfa değişimi veya retry ile okunur. Periyodik yenileme kullanmaz.

İlk ağ çağrısı hata verirse closure içinde `data` null kaldığından otomatik timer oluşmaz. Daha önce aktif veri varsa geçici hata eski veriyi bırakabilir ve polling devam eder. Manuel retry yeni bir effect kurar. Başarı ve terminal durumu ayrı değerlendirmek önemlidir. Basit örnekte aktif 90 iş ayrıntısı tarayıcısı, gecikmeler göz ardı edildiğinde 30 civarı iş GET'i/saniye üretir. Kayıt sekmesi de açıksa buna benzer büyüklükte sayfa GET'i eklenebilir. Bu hesap ölçüm değildir. Dashboard'da 1000 iş ve tarayıcı başına beş sayfa, her yenilemede beş GET yapar. Ardışık sayfalar tek DB snapshot'ı değildir, yeni yüklemelerin sayfa sınırlarını kaydırması bazı öğeleri atlatabilir. Map dönen tekrarları giderir. Sunucu agregasyonu, cache/backoff veya aktif işler için dar durum uçları bu maliyeti değiştiren seçeneklerdir.

<a id="bolum-20"></a>

## Bölüm 20 — Docker, portlar ve bağlantı mekanizması

### Image'dan çalışan sisteme

Image, çalıştırılabilir dosya sistemi ve ayar katmanlarının şablonudur. Container, image'dan başlatılan, kendi süreç ve ağ bağlamına sahip çalışan örnektir. Docker Engine image derler, container ve kaynaklarını yönetir. Windows'ta Docker Desktop Linux container'larını yönetmek için Engine erişimini ve arka plandaki Linux ortamını sağlar. Compose birden çok container'ın ayarını, ortak ağı, healthcheck'leri ve kalıcı kaynakları tek YAML dosyasında birleştirir. CLI Engine'e bağlandığında Eclipse veya başka bir IDE'nin Docker bağlantısı gerekmez. IDE, debug ve container görselleştirmesi için isteğe bağlı bir istemcidir.

Volume, container'ın yazılabilir katmanından bağımsız veri saklama alanıdır. Image yeniden üretilse de mevcut volume adlarına bağlanan yeni container'lar veriye erişir. Host ve container portları ayrı ağ bağlamlarındadır. `127.0.0.1:8081:8080`, host loopback 8081'e gelen trafiği uygulama container portu 8080'e iletir. `EXPOSE` image metadata'sıdır.

### Dockerfile satır satır

| Satır | Komut | Etki |
| --- | --- | --- |
| 1 | `FROM maven:3.9.13-eclipse-temurin-21-noble AS build` | Maven/JDK 21 içeren derleme image'ı, `build` aşama adı. |
| 2 | `WORKDIR /build` | İzleyen göreli yolları derleme dizinine bağlar. |
| 3 | `COPY pom.xml ./` | Proje bağımlılığı ve build tarifini image'a alır. |
| 4 | `COPY src/main ./src/main` | Backend Java kaynakları ve kaynak dosyaları. |
| 5 | `RUN mvn -B -Dmaven.test.skip=true package` | Batch modunda çalıştırılabilir JAR üretir. Bu paketleme testleri derleyip çalıştırmaz. |
| 6–7 | Boş satır ve `FROM eclipse-temurin:21-jre-noble` | Yeni runtime aşaması. JDK/Maven ve kaynak ağacı önceki aşamada kalır. |
| 8 | `RUN apt-get update` | Sonraki paketin deposunu günceller. |
| 9 | `apt-get install -y --no-install-recommends curl` | Healthcheck için curl kurar. |
| 10 | `rm -rf /var/lib/apt/lists/*` | Aynı katmandaki apt liste dosyalarını temizler. |
| 11 | `groupadd --gid 10001 app` | Runtime grubu oluşturur. |
| 12 | `useradd --uid 10001 --gid app --no-create-home app` | Ayrı yetkili uygulama kullanıcısı oluşturur. |
| 13 | `install -d -o app -g app /app/uploads` | Varsayılan upload dizinini uygulama kullanıcısına hazırlar. |
| 14 | `WORKDIR /app` | Runtime göreli yollarının dayanağı. |
| 15 | `COPY --from=build … ./service.jar` | Build çıktısını çalışma image'ına taşır. |
| 16 | `USER 10001:10001` | Uygulama sürecini root olmayan kimlikle çalıştırır. |
| 17 | `EXPOSE 8080` | Container servis portunu belgeler. |
| 18 | `HEALTHCHECK …` | 15 sn aralık, 5 sn Docker timeout, 60 sn başlangıç toleransı ve dört denemelik eşik. |
| 19 | `curl --fail --silent --max-time 4 …` | Container içi 8080 Actuator health'e bakar, çıktıyı atar, başarısızlığa exit code ile işaret eder. |
| 20 | `ENTRYPOINT ["java", "-jar", "service.jar"]` | JVM'yi shell sarmalayıcısı olmadan başlatır, container sinyali JVM'ye gider. |

Build context `build: .` nedeniyle proje köküdür. `.dockerignore` önce `*` ile her şeyi dışlar, `pom.xml`, `src/` üzerinden `src/main/**` ve Dockerfile'ı yeniden dahil eder. Böylece gerçek env, ön yüz, CSV örnekleri ve testler backend image derleme bağlamına taşınmaz. Tek aşamalı build de çalışabilir; multi-stage yaklaşım dağıtılan image'ı çalışma için gerekenlere indirger.

### Compose hizmetleri ve her ayarın görevi

| YAML yolu | Açıklama |
| --- | --- |
| `services.postgres.image` | `postgres:18`, PostgreSQL resmi image major etiketi. |
| `postgres.environment` | `POSTGRES_DB` ve `POSTGRES_USER` Compose `DB_NAME`/`DB_USER` üzerinden, varsayılanları `customer_import_db` ve `postgres`. `POSTGRES_PASSWORD` zorunlu `DB_PASSWORD` ile sağlanır. `:-` boş/eksik değere varsayılan verir. `:?` boş/eksikte Compose'u durdurur. İlk boş veri dizini başlatılırken bu değişkenler çalışır. Mevcut volume'da rol parolası otomatik dönmez. |
| `postgres.volumes` | `postgres_data:/var/lib/postgresql`, PostgreSQL 18 image'ının veri dizinini kapsayan named volume. |
| `postgres.healthcheck.test` | `CMD-SHELL` içinde `pg_isready -h 127.0.0.1`. `$$`, Compose'un değişkeni erkenden açmasını engeller, shell container içindeki `POSTGRES_*` değişkenlerine bakar. Bu denetim sunucu kabul durumunu yoklar. |
| `postgres.healthcheck` zamanları | 5 sn aralık, 3 sn timeout, 12 deneme, 10 sn başlangıç payı. |
| `app.build` | Proje kökünde Dockerfile ile backend image'ını üretir. |
| `app.depends_on.postgres.condition` | `service_healthy`, DB sağlık denetimi geçildikten sonra app başlatılır. Çalışma sırasında her bağlantıyı garanti eden bir mekanizma değildir. |
| `app.ports` | `127.0.0.1:${APP_PORT:-8080}:8080`. Yalnız host loopback'e yayınlanır. PostgreSQL için host portu yayımlayan kural yoktur. |
| `app.environment` bağlantı | `SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/<DB_NAME>`, `SPRING_DATASOURCE_USERNAME` ve `DB_PASSWORD`. JDBC URL ve kullanıcı, yerel property varsayılanlarını geçersiz kılar. Parola `spring.datasource.password=${DB_PASSWORD}` ile çözülür. |
| `app.environment` iş yükü | `UPLOAD_DIR=/app/uploads`. `BATCH_CHUNK_SIZE` varsayılan 1000, `BATCH_PARALLEL_FILES` 3, `BATCH_QUEUE_CAPACITY` 20. Property placeholder'larıyla Java konfigürasyonuna gider. |
| `app.volumes` | `uploads_data:/app/uploads`, saklanan dosyalar app katmanı yaşamından bağımsızdır. |
| `app.stop_grace_period` | Engellenen veya uzun işlerin kapanması için 75 sn tolerans. Süre sonunda platform zorla durdurabilir. |
| Üst seviye `volumes` | `postgres_data` ve `uploads_data` adlarını tanımlar. Docker gerçek kaynak adını Compose proje adıyla niteleyebilir. |

### Spring Boot ve PostgreSQL'in ilk bağlantısı

JDBC driver ve starter'lar Maven classpath'indedir. Compose DNS, varsayılan proje ağında `postgres` servis adını IP'ye çözer. Uygulama container'ından `localhost` aynı app container'ına döner. DB'nin container içi 5432 portuna gitmek için `postgres` kullanılır. `DataSourceAutoConfiguration` ve HikariCP classpath koşulları DataSource pool'unu sağlar. Proje özel bir bağlantı açan Java sınıfı tanımlamaz. Flyway uygulama başlatılırken DataSource'tan bağlantı alıp `classpath:db/migration` dosyalarını uygular, uygulanmış değişiklikleri şema geçmişinde takip eder. Hibernate `ddl-auto=validate` ile eşleşmeyi doğrular. Spring Batch metadata şeması ayrıca `spring.batch.jdbc.initialize-schema=always` üzerinden ele alınır. İşlem başladığında JDBC/JPA aynı DB pool üzerinden çalışır. Dosya saklama ayrıca upload volume'una yapılır.

### İki çalışma ortamı

```mermaid
flowchart LR
  B["Tarayıcı · localhost:5173"] -->|"/api"| V["Vite · ana makine"]
  V -->|"BACKEND_URL · varsayılan 8080"| A["Spring Boot JVM · ana makine"]
  A -->|"localhost:5432"| P["Yerel PostgreSQL"]
  A --> U["Yerel uploads dizini"]
```

```mermaid
flowchart LR
  B["Tarayıcı · localhost:5173"] -->|"/api"| V["Vite · ana makine"]
  V -->|"yerel ayar localhost:8081"| H["Host loopback · 8081"]
  H -->|"Docker port mapping"| A["app · 8080"]
  A -->|"Compose DNS · postgres:5432"| P["postgres"]
  A --> U["uploads_data"]
  P --> D["postgres_data"]
```

Ana projenin `.env` dosyası Compose interpolation içindir. Yerelde Spring Boot ayrı başlatılırsa README'deki gibi gerekli ortam değerleri JVM sürecine ayrıca verilir. `frontend/.env` Vite için kendi çalışma dizininde okunur. `loadEnv(mode, process.cwd(), '')` sunucu config'inde `BACKEND_URL` değerini alır. Tarayıcı kodu hedef adresi içermez, göreli `/api` isteği gönderir. Vite bunu `changeOrigin: true` ile backend'e vekâleten iletir. Tarayıcı açısından origin hâlâ Vite adresidir. CORS, tarayıcının farklı origin'lere script erişimini denetleyen HTTP mekanizmasıdır. Port farklılığı origin'i değiştirir. Doğrudan 5173'ten 8081'e tarayıcı isteği için uygun CORS politikası veya aynı-origin reverse proxy gerekir. Vite yalnız `/api` yolunu proxy eder. Actuator sağlık yolu doğrudan backend'e sorgulanır.

Depo varsayılanı 8080; `frontend/.env.example` özel port örneği olarak 8081 gösterir. İncelenen yerel dosyalardaki port ayarları `APP_PORT=8081` ve `BACKEND_URL=http://localhost:8081` olarak eşleşti. İnceleme sırasında 8081 health isteği bağlantı kuramadı ve Docker pipe erişimi reddedildi. Çalışan container portu doğrulanamadı. `.env.example` örnek ve gerekli değerlerin şablonudur. Compose ve Vite'ın otomatik okuduğu normal yerel dosya adı `.env`'dir. Yerel PostgreSQL ve Compose PostgreSQL, aynı DB adı seçilse bile ayrı sunucu, ayrı veri dizini ve bağımsız şema geçmişi kullanır. Host'taki bazı yerel test verilerinin Docker'da görünmemesi beklenebilir.

### İşletim komutları

```powershell
docker compose up -d --build
docker compose ps
docker compose logs --tail 100 app
docker compose logs -f postgres
docker compose build app
docker compose down
```

`up -d --build` image'ı gerekirse üretir ve servisleri arka planda başlatır. `build app` derleme aşamasıdır. `ps` durum ve port, `logs` servis günlüklerini gösterir. `down` container'ları ve Compose ağını kaldırır, normal kullanımda named volume'ları korur. **`docker compose down -v` PostgreSQL ve upload volume'larını silebilir.** Bu komut veri silme kararıyla değerlendirilmelidir. `.gitignore`, env dosyaları, upload'lar, target, frontend bağımlılıkları ve çıktıları dışlar ve `.env.example` şablonuna izin verir.

<a id="bolum-21"></a>

## Bölüm 21 — Test mimarisi ve çalışma kanıtı

### Test sınırları ve araçlar

Unit test, doğrudan kurulan doğrulayıcı/reader/writer/storage sınıflarını kontrollü girdilerle dener. MockMvc dilimi gerçek Spring MVC eşleşmesini, bağlamayı, JSON'u ve hata handler'ını bellekteki HTTP simülasyonuyla sınar. Integration test Spring context, gerçek PostgreSQL, dosya ve asenkron Spring Batch yürütmesini birlikte kullanır. `CustomerImportIntegrationTest` `WebEnvironment.NONE` ile çalışır ve servisleri doğrudan çağırır. Tarayıcı, Vite, gerçek ağ ve API zincirini bir arada süren otomatik E2E testi kaynak ağacında yer almıyor.

JUnit 5 ile yerleşen Jupiter API'sinin `@Test`, `@ParameterizedTest` ve `@TempDir` kullanım kalıpları burada tanınır. Yerel Spring Boot 4.1.3 BOM'unda yönetilen Jupiter sürümü 6.0.3, AssertJ 3.27.7, Mockito 5.23.0, Testcontainers 2.0.5 ve Awaitility 4.3.0'dır. AssertJ fluent sonuç ve exception beklentileri kurar. Mockito `mock` tüm işbirlikçiyi kontrol eden test çifti, `when(...).thenReturn/thenThrow` stub, `verify` çağrı denetimidir. `spy` gerçek bean'e çağrı yapmaya devam ederek seçili metotları sarar. `doAnswer` çağrı anında parametreleri inceleme, engel kurma, gerçek metodu çağırma veya kontrollü hata üretmeye yarar. `any`, `anyList`, `anyLong` ve `eq` matcher'ları testin ilgilendiği argümanları ifade eder.

`TestcontainersConfiguration.postgresContainer()`, `@TestConfiguration(proxyBeanMethods=false)` içinde `@Bean @ServiceConnection` ile `postgres:18` kurar. Spring Boot dinamik URL, kullanıcı ve port için container bağlantı bilgilerini kullanır. Docker Engine erişimi gereklidir. `TestCustomerImportServiceApplication.main`, `SpringApplication.from(...).with(TestcontainersConfiguration.class)` ile test classpath'inden çalıştırılabilir yardımcı giriş noktasıdır. `CustomerImportServiceApplicationTests.contextLoads`, `@SpringBootTest` ve `@Import` ile context açılışını smoke test eder. İş kuralı için ayrı assert içermez.

### Birim test metotlarının tamamı

| Sınıf / metot | Doğrulanan davranış ve yakalanan sapma |
| --- | --- |
| `NationalIdValidatorTest.acceptsNumbersWithValidCheckDigits` | `@ValueSource` iki geçerli kontrol basamağı örneği verir. Doğru girdinin reddedilmesini yakalar. |
| `NationalIdValidatorTest.rejectsInvalidFormatOrCheckDigits` | `@NullAndEmptySource` ve altı metin örneği. Null/boş, sıfırla başlama, boyut, rakam ve kontrol basamağı sapmaları. |
| `CustomerValidatorTest.trimsFieldsAndNormalizesPhoneAndDates` | Boşluklu alanları trim, telefonda E.164, yerel doğum tarihi ve Instant normalizasyonu. |
| `CustomerValidatorTest.reportsMissingAndInvalidFieldsTogether` | Zorunluluk, uzunluk, kimlik, e-posta, telefon ve tarih hatalarını aynı sonuçta görür. İlk hatada yanlış erken dönüşü yakalar. |
| `CustomerValidatorTest.rejectsFutureBirthDate` | Test anındaki İstanbul gününe göre ileri tarihi reddeder. |
| `CsvReaderTest.readsUtf8BomQuotedFieldsAndEndOfFile` | TempDir ile oluşturulan dosyada BOM, UTF-8, tırnaklı alan, veri satırı ve EOF. |
| `CsvReaderTest.rejectsIncorrectHeaderOrder` | Sırası değişen alanlar açılışta reddedilir. |
| `CsvReaderTest.reportsWrongColumnCountAndContinuesReading` | Eksik alan yapısal hataya döner ve sonraki satır okunur. |
| `FileStorageServiceTest.storesFileUnderJobIdAndDeletesIt` | Dosya orijinal adından bağımsız UUID yolunda saklanır, içerik ve silme denenir. |
| `FileStorageServiceTest.removesTemporaryFileWhenUploadCannotBeRead` | Mock `MultipartFile.getInputStream` IOException verir. Beklenen depolama istisnası ve temiz dizin kontrol edilir. |
| `FileStorageServiceTest.rejectsPathOutsideUploadDirectory` | Normalleştirmeden sonra kök dışında kalan yol reddedilir. |
| `CustomerItemProcessorTest.returnsFormatErrorWithoutValidatingFields` | Reader'ın biçim hatası sonuçta korunur. Semantik doğrulayıcıya gereksiz geçiş yapılmadığını Mockito denetler. |
| `CustomerItemProcessorTest.returnsValidatorResultForWellFormedRow` | Yapısal olarak geçerli girdide sahte doğrulayıcının döndürdüğü sonuç nesnesinin aynen iletilmesini dener. |
| `CustomerItemWriterTest.recordsValidationErrorsAndBothKindsOfDuplicates` | Aynı chunk tekrarı, repository'den dönmeyen ID ile temsil edilen DB çakışması, biçim ve doğrulama hataları. Üç repository çağrısının içeriği ve 1 başarı/2 hata/2 mükerrer sayacı doğrulanır. |

### MVC sözleşme testleri

`controller/ImportControllerTest` `@WebMvcTest(ImportController.class)`, `@Autowired MockMvc`, üç `@MockitoBean` servis ve fixture DTO'ları kullanır. Test backend bağlantısı veya çalışan bir Tomcat portu gerektirmeden HTTP sözleşmesini kapsar.

| Test | Beklenti |
| --- | --- |
| `acceptsMultipartUploadAndReturnsJobId` | `file` parçalı POST, 202, jobId, dosya adı ve PENDING. Uploader stub olduğundan fixture gerçek başlık denetimine tabi değildir. |
| `reportsMissingMultipartPart` | Dosyasız multipart yanıtı 400 ve standart mesaj. |
| `returnsJobHistoryAndDetails` | Varsayılan `(0,20)`, sayfa elemanı ve toplam, ayrıntıda durum/sayaç/bitiş. |
| `returnsCustomersErrorsAndSummary` | Üç GET için müşterinin tanımlayıcısı, satır/hata türü ve başarı oranı/hata sayısı JSON alanları. |
| `returnsClientErrorsForInvalidAndUnknownIds` | Bozuk UUID 400, bilinmeyen geçerli UUID 404 ve bulunamayan export 404. |
| `streamsCsvAttachment` | `@ParameterizedTest` ile customers ve errors. Stub `OutputStream`'e byte yazar. Önce async started, sonra `asyncDispatch` ile 200, CSV türü, attachment adı ve tam byte dizisi kontrol edilir. |

### Gerçek DB ile beş entegrasyon senaryosu

| Test | Kurgu ve beklenen sonuç |
| --- | --- |
| `persistsAndExportsResultsAndDeletesSourceOnlyAfterCommittingStatus` | Beş satırdan 1 başarı, 2 validation/format hatası ve 2 mükerrer bekler. Hata satır numaraları 3–6 ve tür sırası kontrol edilir. `storage.delete` spy'ı silme anında commit edilmiş `PARTIALLY_COMPLETED` ve dosyanın henüz diskte olduğunu okur. İki export'ta BOM, başlık ve örnek terminal satırlar doğrulanır, dosyanın silinmesi ayrıca beklenir. |
| `insertsSharedNationalIdOnlyOnceWhenTwoJobsReachTheInsertTogether` | İki ayrı iş aynı kimlik numarasıyla gerçek JDBC insert sınırında buluşur. Sonuç düzeni bağımsızdır. 1 başarı, 1 mükerrer, toplam tek müşteri, kazanan kaynak silinir ve kaybedenin dosyası kalır. |
| `rollsBackCustomersErrorsAndCountersOfFailedChunkAndRetainsSource` | İkinci counter yazımı gerçek işlemden sonra kasıtlı hata atar. Erken chunk durur, ikinci chunk transaction'ı geri alınır. İş FAILED, toplam 4, işlenmiş 2, başarı 1, hata 1 ve mükerrer 0. Kaynak korunur. |
| `marksJobFailedWhenCsvCannotBeReadBeforeBatchStarts` | Başlığı doğru, tırnağı kapanmayan veri. Başlangıç zamanlı FAILED, sıfır işlenen, iş başlatamama mesajı ve korunan dosya. |
| `rejectsIncorrectCsvHeaderBeforeStoringFileOrCreatingJob` | Bozuk başlık `InvalidFileException` üretir. `never()` ile kalıcı store çağrısı olmadığı, sayfa toplamından iş eklenmediği görülür. |

`@DynamicPropertySource configureStorage` statik `@TempDir` yolunu `app.storage.upload-dir` olarak verir. `@MockitoSpyBean` gerçek `CustomerBatchRepository`, `ImportJobBatchRepository` ve `FileStorageService` bean'leri üzerinde gözlem ve kontrollü arıza sağlar. `upload` ve `uploadCsv` fixture CSV'yi `MockMultipartFile` ile gerçek servise verir, `storedFile` UUID yolunu hesaplar, `csvRow` sentetik satır üretir. `awaitFinished`, Awaitility ile `completedAt != null` olana kadar en çok 20 saniye sorgular. Dosya temizliği bekleyişinin ayrıca yapılması, iş durumu commit'i ve sonra gelen dosya yan etkisi arasındaki sınırı yansıtır. Testler iş UUID'si ve ayrı fixture kimlikleriyle ayrıştırılır. Statik TempDir ve Spring context, aynı test sınıfında her metot için yeni PostgreSQL sunucusu anlamına gelmez.

### Concurrency ve rollback testinin ispat sınırı

Concurrency testinde `app.batch.parallel-files=2` ve `CyclicBarrier(2)` kullanılır. Her iki worker `insertCustomers` spy'ına geldiğinde 10 saniyeye kadar diğerini bekler. İkisi de ulaştığında her iki çağrı kendi gerçek metodu ve transaction'ıyla DB'ye devam eder. Bu koordinasyon, iki iş yükleyip şansa bağlı çakışmayı beklemeye göre daha doğrudan yarış kurar. `containsExactlyInAnyOrder` sayesinde hangi worker'ın kazandığı önemli değildir. Tek kabul ve mükerrer hata, DB constraint ve conflict yolunun sonucunu sınar.

Rollback testinde chunk size 2. Birinci chunk bir müşteri ve bir format hatası yazar, sayaç güncellemesi tamamlanıp commit olur. İkinci chunk yine müşteri ve hata yazar. Spy, gerçek `updateCounters` çağrısını tamamlar ve ikinci çağrıda `IllegalStateException` atar. Aynı transaction'a katılan ikinci müşteri, hata ve sayaç birlikte geri alınır. Birincinin committed sonuçları sorguda durur. Terminal FAILED kaydının ve diskte kalan dosyanın kontrolü, job kapanışında telafi davranışını da kapsar. Test Spring Batch metadata satırlarını doğrudan sorgulamaz.

### Mevcut çalışma kanıtı

`target/surefire-reports` altında 6 Aralık 2026 tarihli altı birim test raporu 22 yürütümde sıfır hata ve başarısızlık gösteriyor. Aynı dizindeki entegrasyon raporu iki **eski adlı** metotla sınırlı. Her ikisi Spring context kurulurken Flyway'nin DB bağlantısı ve `SocketException: Permission denied: getsockopt` nedeniyle error. Bu rapor, güncel beş entegrasyon metodunun sonucu değildir. Güncel `ImportControllerTest` ve `contextLoads` için rapor bulunmadı. Doküman hazırlanırken test çalıştırılmadı. Dolayısıyla mevcut ağaç için toplu başarı iddiası yoktur. Kaynakta 26 test metodu ve parametreli genişlemeyle 35 beklenen yürütüm bulunur. Bu son sayı çalıştırma sonucu değil, kaynak envanteridir.

<a id="bolum-22"></a>

## Bölüm 22 — Performans ve yüksek yük senaryoları

### Dört hacim için kapasite modeli

Satır adedi tek başına dosya boyutunu belirlemez. Repodaki 10.000 veri kaydı içeren `examples/customers-10000.csv` dosyası diskte **1.104.434 bayt**. Bu fixture’daki başlık hariç satır biçimleri ve uzunlukları temsili kabul edilirse ortalama yaklaşık 110 bayt/kayıt alınabilir. Aşağıdakiler **teorik ölçek tahminidir**. Süre ve JVM heap ölçümü içermez. Satırların tamamı validasyon ve DB benzersizlik kontrollerinden geçerse müşteri INSERT SQL sayısı en sağdaki iş yükünü verir.

| Mantıksal kayıt | Temsili dosya boyutu | 1.000’lik veri chunk’ı | Müşteri INSERT üst sınırı |
|---:|---:|---:|---:|
| 10.000 | Yaklaşık 1,05 MiB | 10 | 10 |
| 100.000 | Yaklaşık 10,5 MiB | 100 | 100 |
| 1.000.000 | Yaklaşık 105 MiB | 1.000 | 1.000 |
| 10.000.000 | Yaklaşık 1.050 MiB | 10.000 | 10.000 |

On milyonluk temsili dosya 256 MiB upload sınırını aşar. 256 MiB içinde on milyon kayıt tutmak için başlık dahil ortalama yaklaşık 26,8 bayt gerekir. Fixture ve normal geçerli sekiz kolonlu iş yükü bunun çok üzerindedir. Örnek üretici de en çok 1.000.000 satırı kabul eder. On milyonluk teorik iş yükü için sınır veya giriş yöntemi değişikliği ayrıca ele alınır. 1.000.000 satırlık dosya uzun alanlar ve Unicode karakterler içerdiğinde temsili boyuttan büyük olabilir. Kaynaklar [örnek CSV](../examples/customers-10000.csv), [üretici](../scripts/generate_customers.py), [application.properties](../src/main/resources/application.properties).

### SQL, heap, CPU ve I/O maliyeti

Satır başına ayrı INSERT, milyon başarılı aday için bir milyon statement çağrısı, bind/execute maliyeti ve daha fazla ağ etkileşimi üretir. Satır başına ön SELECT de eklenirse iş daha pahalı ve yarışa açık olur. Proje her boş olmayan aday listesi için bir çoklu `INSERT … VALUES … ON CONFLICT … RETURNING` çağırır. Her veri chunk’ında bir sayaç UPDATE vardır. Hata yazımı koşullu `jdbcTemplate.batchUpdate` kullanır, grup boyutu en çok 1.000. Buna teknik metadata, transaction commit ve başlangıç/son durum güncellemeleri eklenir. JDBC çağrısı, SQL statement ve gerçek ağ gidiş dönüşü farklı ölçütlerdir. Sürücü ve bağlantı ayarı ağ davranışını etkiler.

- **Heap ve GC.** 1.000’lik buffer tek dosyanın tamamını tutmaz. Chunk büyürse kaynak DTO’lar, normalize DTO’lar, hata mesajları, SQL metni, parametre koleksiyonu ve `RETURNING` listesi birlikte büyür. Aynı anda çalışan üç dosyanın geçici nesneleri heap basıncına birlikte katkı yapar. Geniş tek kayıt streaming ile de büyük tahsis yaratabilir.
- **Disk ve CPU.** Upload spool’u, staging kopyası ve depodaki iki tam parse disk trafiği oluşturur. UTF‑8 decoding, CSV ayrıştırma, regex, checksum, telefon ve tarih parse işlemleri worker CPU’sunu kullanır. DB tarafında hem tablo hem index güncellenir, WAL üretilir. Disk kapasitesi bekleyen veya saklanan başarısız dosyalara da yetmelidir.
- **Uzun transaction ve kilitler.** Chunk büyüdükçe müşteri ve sayaç kilitlerinin bekleme süresi ile geri alınacak iş büyüyebilir. UNIQUE indeksler her müşteri için iki iş anahtarını kontrol eder. Birbirine benzeyen eşzamanlı aktarım dosyaları yoğun çakışma üretebilir. Row lock wait, deadlock, WAL ve disk kullanımı ölçülecek ayrı etkenlerdir.
- **Bağlantı havuzu ve API.** Okuma, işlem ve yazmayı kapsayan chunk’lar transaction açık tutar. Aynı pool’a polling ve export da gelir. Yavaş istemci, export akışı bitene kadar transaction ve bağlantı tutabilir. API upload gecikmesini müşteri işleminden ayırır, ancak istemci yüklemesi, doğrulama, kopya ve job kaydı HTTP yanıtı öncesindedir.
- **Listeleme ve export.** `PageRequest` offset sayfalarını ve gerektiğinde count sorgularını kullanır. Derin sayfalar için filtre ile sıralama anahtarına uygun keyset pagination ve indeks düşünülür. CsvExportService JDBC `setFetchSize(1000)` ve satır callback’i ile HTTP stream’e yazar. PgJDBC cursor için transaction içinde autocommit’in kapalı olması, ileri yönlü sonuç kümesi ve tek statement önemlidir. Fetch size tüm export süresine üst sınır getirmez. Kaynaklar [CsvExportService.java](../src/main/java/com/dataflow/customerimport/service/CsvExportService.java), [pgJDBC sorgu ve cursor belgeleri](https://jdbc.postgresql.org/documentation/query/).

### Chunk boyutu ve PostgreSQL bind sınırı

Yerel Boot 4.1.3 BOM, pgJDBC **42.7.14**’ü yönetir. Müşteri statement’ında aday başına dokuz bind parametresi vardır. PostgreSQL extended protokolünde bir statement için 65.535 parametre üst sınırıyla `floor(65.535 / 9) = 7.281` müşteri adayı hesaplanır. Bu limit `validCustomers.size()` üzerinden oluşur. Invalid veya aynı chunk’ta elenen Customer ID aday sayısını düşürebilir. İş kuralı yük dağılımına bağlı bir parametre sınırı varsaymak risklidir. Hata tablosu aynı SQL biçimini kullanmaz. Kaynaklar [CustomerBatchRepository.java](../src/main/java/com/dataflow/customerimport/repository/CustomerBatchRepository.java), [ImportErrorBatchRepository.java](../src/main/java/com/dataflow/customerimport/repository/ImportErrorBatchRepository.java), [PostgreSQL parametre sınırı](https://www.postgresql.org/docs/18/postgres-fdw.html).

| Chunk | Bir milyon için veri chunk’ı | Her kayıt aday olursa bind | Etki |
|---:|---:|---:|---|
| 100 | 10.000 | 900 | Küçük tahsis ve geri alma. Çok daha sık commit, sayaç ve metadata yazısı. |
| 500 | 2.000 | 4.500 | 100’e göre daha az transaction. 1.000’e göre daha kısa chunk ve daha küçük veri grubu. |
| 1.000 | 1.000 | 9.000 | Mevcut varsayılan. Import yükü üzerinde optimal olduğuna dair bir benchmark sonucu yok. |
| 5.000 | 200 | 45.000 | Daha az statement/commit. Uzun transaction, heap ve SQL boyutu yükü artar. |
| 10.000 | 100 | 90.000 | Temiz dosyada mevcut tek müşteri statement’ının sınırını aşar. |

Ödevdeki sınırlı, tek-instance iş yükü için sırayla parse, dosya bazında sınırlı paralellik, aynı DB’de tekillik ve chunk transaction’ı daha az bileşenle izlenebilir bir yürütme sunar. Yük değişirse önce farklı hata oranlarında chunk süresi, kuyruk bekleme, pool wait, DB CPU/IO/WAL, GC ve export gecikmesi ölçülür. Aynı dataset ve ayarlar altında karşılaştırma tekrarlanır.

### Yük büyüdüğünde mimari seçenekler

| Seçenek | Ne sağlar ve neye mal olur? |
|---|---|
| PostgreSQL COPY + staging | Veriyi iş ID’si ve fiziksel satır numarasıyla toplu staging’e taşır. Sonra set bazlı doğrulama/insert ve hata eşlemesi kurulur. Mevcut Java telefon/checksum ve satır bazlı hata davranışını korumak için iki aşamanın sözleşmesi tasarlanır. |
| JDBC Batch / küçük SQL grupları | Prepared statement ve sürücü batching ile parametre tepesini kontrol eder. Başarılı kimlikleri güvenilir eşlemek ve tüm chunk atomicity’sini korumak gerekir. |
| Partitioning | Retention ve bazı sorgular için yardımcı olabilir. Müşterideki global iki UNIQUE anahtarın partition key ile uyumu tasarım gerektirir. |
| Keyset pagination | Son sıralama anahtarı üzerinden indeks aralığı okur. Tutarlı sort ve cursor API gerekir. Geniş offset taramalarını azaltır. |
| Dosya içinde parallel processing | CPU yoğun doğrulamayı bölebilir. Reader order ve checkpoint, duplicate önceliği ve writer transaction yeniden ele alınır. |
| Kalıcı message queue | Teslim, backpressure ve yeniden deneme kullanılabilir. DB kaydı ile mesajı ilişkilendirme ve idempotent tüketici gerekir. |
| Horizontal scaling / dağıtık job | Worker ve HTTP kapasitesi ayrı ölçeklenebilir. Job claim, ortak kaynak erişimi ve küresel tekillik için koordinasyon gerekir. |
| Redis | Kısa ömürlü hızlı durum/izleme cache’i düşünülebilir. DB ile tutarlılık ve invalidate maliyeti vardır. |
| Object Storage | Birden çok worker dosyaya erişebilir, yaşam döngüsü politikası uygulanabilir. Upload kimliği, tutarlı erişim, tekrar okuma ve I/O maliyetleri tasarlanır. |

Mülakatta önce darboğazı yerelleştirin. Bir milyon kayıtta DB insert süresi büyürken API yanıtı, parsing CPU’su ve GC profili farklı sonuçlar verebilir. `chunk=10.000` ile hızlanma iddiasından önce bind hesabını ve en kötü validasyon dağılımını gösterin. Kaynaklar [CustomerItemWriter.java](../src/main/java/com/dataflow/customerimport/batch/writer/CustomerItemWriter.java), [ImportQueryService.java](../src/main/java/com/dataflow/customerimport/service/ImportQueryService.java), [BatchExecutorConfig.java](../src/main/java/com/dataflow/customerimport/config/BatchExecutorConfig.java).

<a id="bolum-23"></a>

## Bölüm 23 — Uçtan uca gerçek kod akışları

### HTTP kabulü ve iş başlangıcı

```mermaid
sequenceDiagram
  participant U as React
  participant A as ImportController
  participant S as ImportJobService
  participant P as PostgreSQL
  participant W as Executor worker
  U->>A: POST multipart file
  A->>S: upload(file)
  S->>S: Başlık doğrula ve dosyayı yaz
  S->>P: saveAndFlush(PENDING)
  S->>W: launch(id, storagePath)
  A-->>U: 202 ve jobId
  W->>P: PENDING → PROCESSING
  W->>W: countRecords ve jobOperator.start
  U->>A: GET durum sorguları
```

Worker, API cevabından önce çalışmaya başlayabilir. Diyagram 202 cevabının iş bitişini beklemediğini gösterir. Tarayıcı dosya gönderim yüzdesini XHR event'inden, kayıt işleme yüzdesini GET cevabından alır.

### Chunk ve sonuç

```mermaid
sequenceDiagram
  participant B as Spring Batch
  participant R as CustomerItemReader
  participant S as CustomerItemProcessor
  participant W as CustomerItemWriter
  participant D as PostgreSQL
  B->>R: open / read
  R-->>B: CustomerCsvRow
  B->>S: process
  S-->>B: CustomerValidationResult
  B->>W: write(chunk)
  W->>D: Müşterileri toplu ekle
  W->>D: Hata satırları ve sayaçlar
  alt Başarılı chunk
    B->>D: Checkpoint ve commit
  else Exception
    B->>D: Chunk rollback
  end
```

### Durum ve dosya temizliği

```mermaid
flowchart TD
  A["PENDING"] --> B["PROCESSING"]
  A --> E["FAILED"]
  B --> C["COMPLETED"]
  B --> D["PARTIALLY_COMPLETED"]
  B --> E
  C --> F["Commit sonrası silmeyi dene"]
  D --> F
  E --> G["Kaynak dosya tutulur"]
```

### Rapor indirme

```mermaid
sequenceDiagram
  participant U as Tarayıcı
  participant C as ImportController
  participant S as CsvExportService
  participant P as PostgreSQL
  U->>C: GET .../export
  C->>C: getJob(UUID)
  C-->>U: CSV header + streaming response
  C->>S: exportCustomers / exportErrors
  S->>P: PreparedStatement fetch size 1000
  loop Satırlar okundukça
    P-->>S: Sonuç satırı
    S-->>U: CSVPrinter ile UTF-8 çıktı
  end
```

### Kod açıldığında izlenecek 21 senaryo

| # | Senaryo | Kod zinciri ve beklenen sonuç |
| --- | --- | --- |
| 1 | Frontend açılır | `main.tsx` → `parseRoute` → `ConsoleLayout` → ilgili sayfa. Hash değişimi aynı SPA'da kalır. |
| 2 | Dashboard | `Dashboard` → `useResource(getAllJobs)` → `getJobs` → `ImportQueryService.getJobs`. Kartlar ve grafik tarayıcıda hesaplanır. |
| 3 | Yeni CSV | `NewImport` → `useUploadQueue.add` → `csvUploadError` → `uploadCsv` → `ImportController.upload`. |
| 4 | Uzantı yanlış | Tarayıcı engeller. Tarayıcı atlanırsa `FileValidator.validate` 400 nedenine dönüşen exception atar. |
| 5 | Boyut sınırı | Tarayıcı ve uygulama kontrolü var. Multipart çözümleme limitinde `GlobalExceptionHandler.handleMaxUploadSize` 413 döner. |
| 6 | İş kaydı | `ImportJobService.upload` UUID oluşturur, saklanan dosya yolunu iş kaydına yazar ve `saveAndFlush` çağırır. |
| 7 | Kuyruk | `ImportJobLauncherService.launch` executor'a Runnable verir. Reddedilirse `markFailedIfPending` çağrılır. |
| 8 | Batch başlar | `processJob` koşullu sahiplenir, `countRecords` ve `updateTotalRecords` yapar, `jobOperator.start` çağırır. |
| 9 | Geçerli kayıt | `CustomerValidator.validate` → normalleştirilmiş veri → `CustomerBatchRepository.insertCustomers`. |
| 10 | Hatalı kayıt | `CustomerItemProcessor.process` format veya alan hatası üretir. `ImportErrorBatchRepository.insertErrors` hata listesini yazar. |
| 11 | Mükerrerlik | Writer chunk içi müşteri numarasını ayıklar. PostgreSQL global kısıtlarla çakışmayı engeller. `RETURNING` yazılanları ayırır. |
| 12 | Exception | Chunk geri alınır, önceki commit'ler kalır. İş sonuç durumu ayrı güncellenir. |
| 13 | Kısmi başarı | Spring Batch tamamlanır, sayaçlar dengeli ve başarı pozitif, hata veya mükerrer pozitif ise `PARTIALLY_COMPLETED`. |
| 14 | Tam başarısızlık | Teknik hata, işlenen-toplam uyumsuzluğu veya sıfır başarılı satır `FAILED` üretir. |
| 15 | Dosya temizliği | `markFinished` başarılı UUID döndürdükten sonra `FileStorageService.delete`. DB ile disk tek atomik işlem değildir. |
| 16 | İlerleme | `UploadedJobStatus` ve `JobWorkspace`, `getJob` cevabını aktif statüde periyodik sorgular. |
| 17 | Müşteri listesi | `CustomerDirectory` → `GET /api/customers` → `CustomerController.getCustomers` → sayfalı JPA okuması. |
| 18 | Hata CSV | İş ayrıntısı hata sekmesi → `/errors/export` → `CsvExportService.exportErrors`. |
| 19 | Müşteri CSV | İş ayrıntısı müşteri sekmesi → `/customers/export` → `CsvExportService.exportCustomers`. |
| 20 | İki yükleme | Tarayıcı bağımsız istekleri gönderir. Worker'lar ayrı reader durumu kullanır, ortak benzersizlik PostgreSQL'dedir. |
| 21 | Docker | Compose veritabanı health koşulundan sonra backend'i başlatır. JDBC adresi servis adını kullanır, Vite host portuna gider. |

### Hızlı teşhis

202 sonrasında iş yok sanıyorsan önce sözleşmeyi kontrol et. Başarılı HTTP yüklemesi ile başarılı veri aktarımı ayrı olaylardır. 400'de dosyanın ilk satırını doğrula. 404'te hedef backend portu ve UUID'yi karşılaştır. Durum sürekli `PROCESSING` ise en son iş ve Batch metadata zamanlarına bak. Chunk ilerliyor mu, DB kilit bekliyor mu, yoksa worker gerçekten kapanmış mı sorularını ayır.

<a id="bolum-24"></a>

## Bölüm 24 — Güvenlik ve hata senaryoları

### Mevcut sınırlar

| Konu | Kodda yapılan | Kalan değerlendirme |
| --- | --- | --- |
| Parametre bağlama | JdbcTemplate sorguları değerleri bind eder. Toplu SQL değerleri yer tutucularla taşır. Sort alanları sunucu kodunda seçilir. | Dinamik sort veya filtre eklenirse identifier için izin verilen alan listesi gerekir. |
| Dosya adı ve depolama | `FileValidator.validate` dosya adından yol parçalarını ayıklar. `FileStorageService.store` UUID ile hedef üretir. `resolvePath` normalize edip baz dizin kontrolü yapar. | Sembolik bağ ve yerel dosya yazma yetkileri için işletim sistemi sınırı gerekir. |
| CSV formülleri | `CsvExportService.sanitize` boşluk sonrası formül başlangıcını değerlendirir ve tek tırnak ekler. | Programlar ve yeniden içe aktarma akışları farklı yorum yapabilir. Bu dönüşüm çıktı değerini değiştirebilir. |
| Kişisel veri | `ImportErrorBatchRepository` ham müşteri verisini hata tablosuna yazmaz. Hata raporu satır, müşteri no, tür ve gerekçe içerir. | `GET /api/customers` ve iş bazlı müşteri yanıtları kimlik, telefon ve e-posta içerir. Maskeleme ve erişim yetkisi uygulanmıyor. |
| Kaynak tüketimi | Dosya limiti, disk tabanlı multipart ve sınırlı worker kuyruğu var. | Kuyruk reddinden önce dosya ve iş kaydı oluşabilir. Kullanıcı başına kotayı veya yükleme öncesi kabul sınırını ayrıca değerlendirmek gerekir. |
| Secret yönetimi | Postgres ve uygulama parolayı ortam değişkeninden alır. `.env` ignore kapsamındadır. | Git geçmişi, CI secret'ları, rotasyon ve prod secret kaynağı ayrı operasyon konuları. |
| Log | İşlemlerde UUID veya sayısal kimlik ve sınırlı hata bilgisi kullanılır. | Framework stacktrace ve SQL log seviyelerini kontrol etmeden üretim gizliliği iddia edilemez. |
| Transaction ve recovery | PostgreSQL transaction'ı chunk bütünlüğünü sağlar. Başarılı işin CSV'si commit sonrasında silinir. | Süreç kesintisi, kuyruk kaybı, disk birikmesi ve eksik terminal durum için kalıcı recovery mekanizması gerekli. |

### Üretime geçiş sırası

İlk iş erişimi kimlik doğrulama ve iş sahipliğiyle sınırlandırmak. İşe ve müşteriye erişim kontrolü API tarafında yapılmalı. Sonra disk kotası, oran sınırları ve iş kabul politikası tanımlanır. Ardından güvenli loglama, saklama süresi, silme işlerinin denetimi, şifre rotasyonu ve trafik şifrelemesi gelir. İsteklerin hata kodlarını izlemekle işi tekrar çalıştırma yetkisini aynı fonksiyon olarak tasarlama.

### Hata mesajı tasarımı

Operatörün düzeltebildiği sorunlarda beklenen başlığı ve ayırıcıyı söylemek yararlı. Dosya yolu, SQL, parola veya exception stack'i istemciye taşınmamalı. İşlem referansı destek incelemesinde log ve veri tabanı kaydını bağlayabilir. UUID'yi bilmek yetkilendirme yerine geçmez.

<a id="bolum-25"></a>

## Bölüm 25 — Kod incelemesi ve mevcut riskler

Öncelik, uygulamanın üretim koşullarına açıldığı varsayımına göre. Bu inceleme olası etkileri gösterir. Hız, bellek veya hata oranı konusunda ölçülmeyen değerler yoktur.

| Öncelik | Bulgu ve tetikleyici | Kaynak | Önerilen yön |
| --- | --- | --- | --- |
| Kritik | Müşteri listesi ve dışa aktarma kişisel veri alanlarını servis eder. Auth ve sahiplik kontrolü görünmüyor. Üretimde her erişilebilir istemciye aynı veri alanı açılır. | `CustomerController.getCustomers`, `ImportController.getCustomers/exportCustomers`, `CustomerMapper` | Kimlik, iş sahipliği, rol ve kayıtlı erişim denetimi |
| Yüksek | Bellek içi executor, süreç kapanırsa bekleyen Runnable'ları kaybedebilir. Commit edilen job satırı kendi kendine toparlanmaz. | `BatchExecutorConfig.importTaskExecutor`, `ImportJobLauncherService.launch/processJob` | Dayanıklı iş kuyruğu, lease/heartbeat veya kontrollü recovery |
| Yüksek | Kaynak CSV ve job kaydı tek transaction değil. İş kaydı yazılamazsa CSV tutulur. Başarılı commit sonrası silme de başarısız olabilir. | `FileStorageService.store/delete`, `ImportJobService.upload`, `processJob` | Saklama politikası ve gözlemlenen mutabakat temizliği |
| Yüksek | Dosya kaydetme, kuyruğa kabulden önce olur. Yoğun kabul reddinde disk ve kayıt birikmesi mümkün. | `ImportJobService.upload`, `ImportJobLauncherService.launch` | Kabul kapasitesini erken kontrol et, yine de yarış için atomik kabul tasarla |
| Yüksek | Parametre sayısı 9 × geçerli müşteri adayı. 10.000 adaylı tek INSERT 65.535 bağlama sınırını aşar. | `CustomerBatchRepository.insertCustomers`, chunk ayarı | Aday listesini alt gruplara böl veya staging/COPY değerlendir |
| Orta | Normal iş iki tam CSV geçişi yapar. Büyük ve eşzamanlı dosyalarda disk işi artar. | `CsvReaderService.countRecords`, `CustomerItemReader.open/read` | Ön sayım maliyetini ölç, toplam bilinmeyen ilerleme ile kıyasla |
| Orta | Geçmiş filtresi ve dashboard çok sayfalı tam tarama yapabilir. Aynı anda yeni iş eklendiğinde offset sayfaları tutarlı bir snapshot sayılmaz. | `getAllJobs`, `History`, `Dashboard` | Sunucu tarafı filtre ve toplama uçları, gerekiyorsa keyset |
| Orta | Export sürerken JDBC bağlantısı ve transaction açık kalır. Yavaş istemci pool kapasitesini düşürebilir. | `CsvExportService.export`, `StreamingResponseBody` | Zaman aşımı, bağlantı ölçümü, büyük export için ayrı iş |
| Orta | İlk polling isteği hata verirse veri yoktur ve otomatik döngü başlamaz. | `useResource.refresh` | Sınırlı backoff ve görünür retry durumu |
| Orta | Hata raporunda kaynak satırın tamamı saklanmadığından kullanıcı düzeltme için özgün dosyaya ihtiyaç duyabilir. | `ImportErrorBatchRepository.insertErrors`, `ImportErrorResponse.rawData` | PII değerlendirmesiyle alan bazlı redakte düzeltme çıktısı |
| Orta | Son iş durumunu yazarken DB erişilemezse önceki `PROCESSING` satırı kalabilir. | `ImportJobLauncherService.processJob` catch ve `markFinished` | Aktif iş yaşını izle, kontrollü recovery ve operasyon alarmı |
| Düşük | Sunucunun genel preflight mesajları ve bazı batch hata nedenleri aynı dilde değil. | `FileValidator`, `CsvReader`, `ImportJobLauncherService` | Hata kodu ve istemci tarafında sözlük |
| Düşük | Referans, kuyruğa kabul ve terminal sonuç birbirine karıştırılabilir. | `NewImport`, `ImportUploadResponse` | Demo sırasında 202 ile iş sonu arasındaki bağı açık göster |

Ölçümle önceliklendirme örneği. Heap sabit ama dosya başına süre artıyorsa ikinci disk taraması, unique index beklemeleri, JDBC statement süresi ve bağlantı bekleme sırasını ayrı izle. Yalnızca chunk boyutunu artırmak, darboğaz bağlantı beklemesi veya tekil indeks çakışmasıysa ters etki yaratabilir.

<a id="bolum-26"></a>

## Bölüm 26 — Teknik mülakat soruları ve cevapları

Her soruda önce kısa cevabı, sonra ilgili kod yolunu ve takip sorusunu sesli açıkla.

#### Temel — Java ve Spring

### S001. Neden Java 21 hedeflendi?

**Kısa cevap** — POM güncel Spring stack ile Java 21’i hedefler ve uygulama modern veri/sözdizimi araçlarından yararlanır.

**Ayrıntı ve kaynak** — `pom.xml` Java 21’i seçer. `CustomerCsvRow` ve response tipleri record, JDBC sorguları text block, PageMapper çıktısı Stream.toList kullanır. Java 8 uyarlaması framework sürüm uyumluluğunu da değiştirir.

**Takip** — Virtual thread burada etkin mi? Executor yapılandırmasını gösterin.

**Yaygın hata** — “Bu Java sürümü dosyaları kendiliğinden paralel okur.”

### S002. Boot ve Spring MVC’nin bu projedeki farkı nedir?

**Kısa cevap** — Boot uygulamanın başlangıcını ve altyapı seçimini, MVC HTTP dispatch ve controller bağlamayı yürütür.

**Ayrıntı ve kaynak** — `CustomerImportServiceApplication.main` Boot’u başlatır. `ImportController.upload` MVC eşlemesidir. Web starter tomcat/servlet otomasyonunu sağlar.

**Takip** — Ham Servlet’te hangi adımları elle yazardınız?

**Yaygın hata** — “Boot, DispatcherServlet’e alternatif uç noktadır.”

### S003. ImportController hangi gerekçeyle storage sınıfını almıyor?

**Kısa cevap** — Controller HTTP sınırına, ImportJobService upload orkestrasyonuna odaklanır.

**Ayrıntı ve kaynak** — `ImportController.upload` multipart ve 202’yi yönetir. `ImportJobService.upload` doğrulama, disk, DB ve teslimi sıralar, constructor bağımlılıkları bu ayrımı görünür kılar.

**Takip** — Storage başarısızlığında HTTP kodunu kim seçiyor?

**Yaygın hata** — “Controller doğrudan dosya adıyla diske yazar.”

### S004. Constructor injection için neden üretim controller’ında @Autowired yok?

**Kısa cevap** — Spring, yönetilen bean’in tek kurucusunu otomatik aday alır.

**Ayrıntı ve kaynak** — `ImportController` Lombok `@RequiredArgsConstructor` kullanır. `ImportJobLauncherService` tek açık kurucusunda executor qualifier taşır.

**Takip** — Aynı tipe birden fazla aday olursa ne değişir?

**Yaygın hata** — “Lombok servlet isteği geldiğinde servisi yaratır.”

### S005. Neden ImportJob ve CsvReader elle oluşturuluyor?

**Kısa cevap** — İlki iş başına entity, ikincisi dosya başına kaynak sahibidir.

**Ayrıntı ve kaynak** — `ImportJobService.upload` yeni entity’yi JPA’ya kaydeder. `CsvReaderService.open` yeni parser açar, `countRecords` kapatır. İş servisleri ve altyapı Spring context’e aittir.

**Takip** — CsvReader singleton olursa hangi state paylaşılır?

**Yaygın hata** — “Uygulamada tüm Java nesneleri Spring bean olmak zorundadır.”

### S006. Neden açılış sınıfı kök pakette?

**Kısa cevap** — Varsayılan tarama ve Boot paket discovery kapsamı alt paketleri kapsar.

**Ayrıntı ve kaynak** — `CustomerImportServiceApplication` kök `com.dataflow.customerimport` paketindedir. Component’ler taranır, repository ve entity için Boot altyapıları devreye girer.

**Takip** — Ana sınıfı controller paketine alınca neden bazı bean’ler kaybolur?

**Yaygın hata** — “Java import ifadeleri Spring component scan’i yapar.”

### S007. HTTP 202 hangi işi garanti eder?

**Kısa cevap** — Normal akışta upload kaydı için kabul yanıtıdır, müşteri aktarımının sonucunu job UUID bildirir.

**Ayrıntı ve kaynak** — `ImportController.upload` 202 döndürür. `ImportJobService.upload` kayıt snapshot’ı gönderir. Worker hızlı davranırsa status daha yeni olabilir. `launch` red yolunda PENDING’i FAILED yapmayı dener.

**Takip** — Queue red sonrasında istemci status’u nasıl görür?

**Yaygın hata** — “202 tüm müşteri kayıtları başarıyla commit edildi demektir.”

### S008. Upload tam anlamıyla asenkron mu?

**Kısa cevap** — Multipart alımı, ön kontrol, disk copy ve job kaydı isteğin içindedir, sayım ve Batch worker’da yürür.

**Ayrıntı ve kaynak** — `FileValidator.validate`, `FileStorageService.store` ve `saveAndFlush` sonrası `ImportJobLauncherService.launch` çağrılır.

**Takip** — 256 MB yüklemede yanıtı bekleten adımlar hangileri?

**Yaygın hata** — “İstek gelir gelmez body tüketmeden 202 gönderilir.”

### S009. Yanlış UUID ile bulunamayan UUID nasıl ayrılıyor?

**Kısa cevap** — Tür dönüşüm hatası 400, biçimi doğru ama DB’de yoksa 404.

**Ayrıntı ve kaynak** — `ImportController.getJob(UUID)` path parametresini MVC bağlar. `ImportQueryService.findJob` boş Optional’da `ResourceNotFoundException` fırlatır. `GlobalExceptionHandler` durumları ayrı işler.

**Takip** — Bu iki senaryo controller testinde nasıl taklit edilir?

**Yaygın hata** — “Her iki durumda da repository boş Optional döner.”

### S010. Dosya boyutu denetimi kaç seviyede?

**Kısa cevap** — Servlet multipart ve uygulama doğrulaması ayrı katmanlardır.

**Ayrıntı ve kaynak** — `application.properties` max-file-size ve 260 MB request sınırı verir. `FileValidator` `DataSize.toBytes` ile ayrıca bakar. MVC max-upload 413, uygulama InvalidFile 400 olur.

**Takip** — Post isteğinin metadata/header boyutu sınırı nasıl etkiler?

**Yaygın hata** — “Tüm büyük dosyalar hep aynı Java exception’ı ile reddedilir.”

### S011. @Value ile @ConfigurationProperties farkı uygulamada nerede?

**Kısa cevap** — @Value tek değer veya ifade çözer, configuration properties grubu tipli bind eder.

**Ayrıntı ve kaynak** — `CustomerImportBatchConfig.customerImportStep` property üzerinden chunk alır. `FileStorageProperties` `app.storage` altında `String` ve `DataSize` bind eder.

**Takip** — `${...}` ile `#{...}` ne fark eder?

**Yaygın hata** — “`@Value` parametreden hangi değeri alacağını çalışma anında rastgele seçer.”

### S012. StepScope neden yalnız component scan ile çözülemiyor?

**Kısa cevap** — Reader ve Writer iş parametresine sahip hedef olarak her StepExecution’da oluşur.

**Ayrıntı ve kaynak** — `CustomerImportBatchConfig.customerItemReader` storagePath, `customerItemWriter` importJobId bağlar. Singleton step scoped proxy referanslarını saklar.

**Takip** — Processor neden singleton kalabilir?

**Yaygın hata** — “StepScope, chunk başına yeniden açılan CSV parser demektir.”

### S013. Reader bean singleton olursa ne yaşanır?

**Kısa cevap** — Aynı mutable parser ve sayaç birden fazla çalışma arasında karışabilir.

**Ayrıntı ve kaynak** — `CustomerItemReader` `csvReader` ve `readCount` tutar. Config’in geç bağlanan path parametresi ve StepScope’u her çalışma için ayrı hedef verir.

**Takip** — Aynı dosyayı çok thread ile işlemek isterseniz ne gerekir?

**Yaygın hata** — “JVM singleton ise Java otomatik synchronize eder.”

### S014. CsvReader’daki checkpoint fiziksel byte offset mi?

**Kısa cevap** — Hayır, saklanan değer okunmuş CSV kayıt sayısıdır.

**Ayrıntı ve kaynak** — `CustomerItemReader.update` `customer.reader.read.count` yazar, `open` parser ile baştan o kadar mantıksal kayıt atlar. Multiline kayıt bir fiziksel satıra denk gelmeyebilir.

**Takip** — Restart büyüyen dosyada niçin O(k) replay gerektirir?

**Yaygın hata** — “ExecutionContext, kaynak CSV’nin son konumunu byte olarak saklar.”

### S015. Neden InvalidFormat satırı Exception yerine DTO oluyor?

**Kısa cevap** — Beklenen satır hatası Writer tarafından kaydedilip işlemin sürmesine izin verir.

**Ayrıntı ve kaynak** — `CsvReader.read` kolon sayısı hatalıysa formatError atar. `CustomerItemProcessor.process` validation bypass edip failure DTO yapar. Writer türü INVALID_FORMAT seçer.

**Takip** — Kapanmayan tırnak da her zaman DTO’ya dönüşür mü?

**Yaygın hata** — “Tüm parser hataları Spring Batch skip ile çözülür.”

### S016. Validation sonucu neden mutable List almıyor?

**Kısa cevap** — Compact constructor savunma kopyasıyla sonraki mutasyonların sonucu değiştirmesini engeller.

**Ayrıntı ve kaynak** — `CustomerValidationResult` `List.copyOf(errors)`, `PageResponse` `List.copyOf(content)` kullanır. Record bileşeninin final olması tek başına alt nesne mutability’sini engellemez.

**Takip** — `ImportErrorResponse.rawData` için aynı garanti var mı?

**Yaygın hata** — “Record kullanınca tüm referans grafiği otomatik deep copy olur.”

### S017. Neden müşterinin doğum tarihi LocalDate, oluşturulma zamanı Instant?

**Kısa cevap** — Doğum günü bir iş takvimi günüdür, oluşturulma zamanı timeline üzerindeki bir andır.

**Ayrıntı ve kaynak** — `CustomerValidator.validateBirthDate` İstanbul takviminin bugünüyle kıyaslar. `validateCreatedDate` ISO instant parse eder. `Customer` alanları bu farkı korur.

**Takip** — Saat dilimi değişirse bugünün hesabı nasıl etkilenir?

**Yaygın hata** — “LocalDate her zaman UTC gece yarısı demektir.”

### S018. NationalIdValidator dış kimlik servisine gider mi?

**Kısa cevap** — Biçim ve checksum’u yerel olarak doğrular.

**Ayrıntı ve kaynak** — `NationalIdValidator.isValid` ASCII 11 basamak ve iki kontrol hane hesabını yapar. `Math.floorMod` negatif ara değer için de pozitif mod verir.

**Takip** — Bu kontrol gerçek kişinin kimliğini bağlar mı?

**Yaygın hata** — “Checksum doğruysa kullanıcı kimliği ispatlanmıştır.”

### S019. Telefon için niçin regex yerine libphonenumber?

**Kısa cevap** — Numaralandırma bağlamına göre parse ve E.164 normalizasyonu sağlar.

**Ayrıntı ve kaynak** — `CustomerValidator.validatePhone` bölge TR ile parse eder, extension/invalid reddeder ve `E164` formatlar.

**Takip** — TR varsayılan bölge ne zaman devreye girer?

**Yaygın hata** — “Her girdi için +90’ı başına koyuyoruz.”

### S020. PageMapper’daki Stream veritabanından streaming yapar mı?

**Kısa cevap** — Hayır, hazır sayfa içeriğini DTO listesine map eder.

**Ayrıntı ve kaynak** — `PageMapper.toResponse(Page<T>,Function<T,R>)`, `page.getContent()` sonrası Stream.map/toList çağırır. Gerçek export satır callback’i `CsvExportService` içindedir.

**Takip** — Java 8’de .toList yerine ne yazılır?

**Yaygın hata** — “Bu stream sonuçları cursor ile istemciye gönderir.”

### S021. Neden JPA ve JdbcTemplate bir arada?

**Kısa cevap** — JPA iş kaydı ve sayfalı sorguyu, JDBC SQL davranışı önemli bulk yazım ve export’u taşır.

**Ayrıntı ve kaynak** — `ImportJobRepository.saveAndFlush`, `CustomerRepository.findByImportJobId` JPA. `CustomerBatchRepository.insertCustomers` PostgreSQL RETURNING ve `CsvExportService` fetch size kullanır.

**Takip** — Her şeye ORM uygulansaydı bulk duplicate sınıflandırması nasıl değişirdi?

**Yaygın hata** — “JdbcTemplate aynı SQL’i JPA’dan bağımsız başka sunucuya gönderir.”

### S022. Batch Writer’ın void dönüşü sonuçları nasıl ifade ediyor?

**Kısa cevap** — Değişikliğin sonucu DB satır ve sayaçlarında gözlenir, hata exception’dan çıkar.

**Ayrıntı ve kaynak** — `CustomerItemWriter.write` müşteri insert, hata insert ve `updateCounters` çağırır, step transaction her üç işi kapsar.

**Takip** — Sayaç güncellemesi bir satır yerine sıfır etkilerse?

**Yaygın hata** — “Writer bir sonraki step’e DTO listesi döndürür.”

### S023. Aynı chunk’ta aynı Customer ID için HashSet ne sağlar?

**Kısa cevap** — İkinci geçerli adayın erken ve ortalama O(1) lookup ile ayrılmasını sağlar.

**Ayrıntı ve kaynak** — `CustomerItemWriter.write`, `customerIds.add(customer.customerId())` false ise duplicate çıkarır. National ID çatışması DB unique üzerinden değerlendirilir.

**Takip** — İlk customer ID adayı national ID yüzünden elenirse ikinci aday ne olur?

**Yaygın hata** — “HashSet iki alanı tüm dosyalar arasında global takip eder.”

### S024. Customer insert’in başarılı ID’lerini niçin Set olarak döndürüyoruz?

**Kısa cevap** — Writer, gönderilen adayların hangisinin gerçekten insert edildiğini hızlı eşler.

**Ayrıntı ve kaynak** — `CustomerBatchRepository.insertCustomers` `ON CONFLICT DO NOTHING RETURNING customer_id` ile DB sonucunu alıp HashSet döner. Writer üyelikten duplicate çıkarır.

**Takip** — Sadece JDBC etkilenen satır sayısı satır bazında sınıflandırmaya yeter mi?

**Yaygın hata** — “Conflict olan satırlar da RETURNING’den gelir.”

### S025. Sayaç UPDATE niçin mevcut kolonlara toplama yapıyor?

**Kısa cevap** — İşlenmiş sayıları DB’de atomik artırır ve statü önkoşulunu uygular.

**Ayrıntı ve kaynak** — `ImportJobBatchRepository.updateCounters` `processed_records=processed_records+?` kullanır, `status='PROCESSING'` ve tek satır kontrolü vardır.

**Takip** — Java’da önce okuyup sonra yeni değeri yazsaydık nasıl yarışırdı?

**Yaygın hata** — “Writer tüm dosya bitene kadar bir Java counter saklar.”

### S026. SaveAndFlush neden commit ile eş anlamlı değil?

**Kısa cevap** — Flush pending ORM değişikliklerini DB’ye gönderir, commit transaction’ı tamamlar.

**Ayrıntı ve kaynak** — `ImportJobService.upload` dış @Transactional taşımıyor. Normal akışta Spring Data repository transaction’ı yöntem dönüşünde tamamlanır. Dış transaction’a katılırsa flush sonrası worker’ın görünürlüğü değişebilir.

**Takip** — Worker başlatmayı commit sonrasına bağlamak için hangi seçenekler var?

**Yaygın hata** — “saveAndFlush çağırınca her koşulda commit olur.”

### S027. MarkFinished neden Optional UUID döndürüyor?

**Kısa cevap** — Final statü ile fiziksel silme kararını ayrıştıran başarı sinyalidir.

**Ayrıntı ve kaynak** — `ImportJobBatchRepository.markFinished` CTE yalnız COMPLETED/PARTIALLY_COMPLETED durumlarında UUID seçer. Launcher `ifPresent(storageService::delete)` çağırır.

**Takip** — Spring Batch COMPLETED olduğu halde işlem neden FAILED olabilir?

**Yaygın hata** — “FAILED durumda da her zaman UUID gelip dosya silinir.”

### S028. REQUIRES_NEW burada nasıl işliyor?

**Kısa cevap** — Ayrı transaction scope’u ile final durum güncellemesini çağrı tamamlanmadan commit ettirir.

**Ayrıntı ve kaynak** — `ImportJobLauncherService.processJob` başka Spring bean’i olan `ImportJobBatchRepository.markFinished` çağırır. Proxy üzerinden dönüş ve sonrasında dosya silme çıkar.

**Takip** — Bu çağrı aynı bean içindeki `this.markFinished` olsaydı ne değişirdi?

**Yaygın hata** — “REQUIRES_NEW her çağrıda yeni thread başlatır.”

### S029. @Transactional readOnly neden var?

**Kısa cevap** — Okuma transaction niyetini sağlayıcıya bildirir ve sorgu akışı için transaction sınırı kurar.

**Ayrıntı ve kaynak** — `ImportQueryService` class level, `CsvExportService` export metotları readOnly. Export, JDBC fetch ve uzun connection ömrüyle birlikte işler.

**Takip** — readOnly veritabanı yetkisi veya zorunlu replica routing sayılır mı?

**Yaygın hata** — “ReadOnly işaretli bir sorgu connection kullanmaz.”

### S030. CSV export cevabını neden ResponseEntity<StreamingResponseBody> oluşturuyor?

**Kısa cevap** — Status ve attachment header ile response stream yazımını ayrı callback olarak sunar.

**Ayrıntı ve kaynak** — `ImportController.exportCustomers` önce UUID kontrolü, sonra `CsvExportService.exportCustomers` callback’i döner. Servlet async yazımı JDBC callback’iyle satır satır sağlar.

**Takip** — Yanıt commit edildikten sonra I/O hata verirse 500 body güvenilir mi?

**Yaygın hata** — “Controller export listesini JSON olarak serialize eder.”

### S031. Müşteri maskesi hangi kanallara uygulanıyor?

**Kısa cevap** — Müşteri liste DTO’sunda uygulanır.

**Ayrıntı ve kaynak** — `CustomerMapper.toResponse` national ID, e-posta ve telefonu maskeler. `CsvExportService` SQL ile bağımsız kolon seçer ve spreadsheet formula sanitize eder.

**Takip** — Export yetkilendirmesi maskelemeden nasıl ayrılır?

**Yaygın hata** — “CSV export CustomerMapper çağırdığı için tüm kişisel alanlar maskelidir.”

### S032. İlk başlık taraması ile tam dosya okuması neden iki farklı iş?

**Kısa cevap** — Upload sırasında sınırlı prefix ile reddetmek ve worker’da gerçek kayıt toplamını bulmak farklı hedeflerdir.

**Ayrıntı ve kaynak** — `CsvReader.validateHeader` 4096 byte üst sınır, `CsvReaderService.countRecords` EOF’a kadar tam parse, Batch reader sonra işler.

**Takip** — Toplam kayıt ilk geçişi kaldırılırsa ilerleme nasıl gösterilir?

**Yaygın hata** — “Backend tüm dosyanın satırlarını ilk HTTP isteğinde RAM’e alır.”

### S033. Dosya adı ve storage path aynı mı?

**Kısa cevap** — Görüntüleme adı kullanıcı girdisinden temizlenir, fiziksel ad UUID’den üretilir.

**Ayrıntı ve kaynak** — `FileValidator.validate` basename ve uzantıyı kontrol eder, `FileStorageService.store` `<jobUuid>.csv` kullanır. `resolvePath` normalize containment uygular.

**Takip** — Sözcüksel normalize ile real-path/symlink kontrolü farkı ne?

**Yaygın hata** — “Son kullanıcının adı doğrudan disk hedefi için kullanılır.”

### S034. Entity’lerde import job ilişkisi neden scalar görünüyor?

**Kısa cevap** — Model bu sorgularda ilişki gezinimi yerine sayısal filtre kullanır.

**Ayrıntı ve kaynak** — `Customer.importJobId` ve `ImportError.importJobId` Long field, JPA repo `findByImportJobId` üzerinden filtreler. FK PostgreSQL migration katmanındadır.

**Takip** — @ManyToOne eklense fetch ve serialization davranışı ne olurdu?

**Yaygın hata** — “Java entity ilişki anotasyonu yoksa veritabanında FK da yoktur.”

### S035. Hata tablosundaki rawData kolonu tasarımda var, gerçek sonuçta neden null?

**Kısa cevap** — Mevcut write akışı ham satırı persist etmez ve mapper rawData yayınlamaz.

**Ayrıntı ve kaynak** — `ImportError` `@JdbcTypeCode(SqlTypes.JSON)` ile alanı eşler, `ImportErrorBatchRepository.INSERT_SQL` bu alanı yazmaz, `ImportErrorMapper.toResponse` null geçirir.

**Takip** — Ham satır saklama kararı hangi kişisel veri maliyetini yaratır?

**Yaygın hata** — “JSONB mapping varsa parser bütün CSV alanlarını otomatik oraya yazar.”

### S036. Boot profile kullanıyor musunuz?

**Kısa cevap** — Kaynaktaki yerel/Compose farkı environment override ile sağlanır.

**Ayrıntı ve kaynak** — `application.properties` yerel JDBC adresi, `docker-compose.yml` `SPRING_DATASOURCE_URL` ile container ağındaki `postgres` adresini verir. Profile-specific config ve `@Profile` tanımı görülmez.

**Takip** — Environment ve properties aynı key’e değer verirse sonuç nasıl seçilir?

**Yaygın hata** — “Docker uygulaması için ayrı Java bağlantı sınıfı zorunlu.”

### S037. @MockitoBean ile @MockitoSpyBean ayrımı nedir?

**Kısa cevap** — Mock bean yerine geçer, spy gerçek davranış üzerine seçili test müdahalesi ekler.

**Ayrıntı ve kaynak** — `ImportControllerTest` üç servisi mock’lar ve MVC sözleşmesini sınar. `CustomerImportIntegrationTest` DB ve depolama spy’larıyla commit ve hata noktalarını gözler.

**Takip** — Tam mock kullanarak PostgreSQL constraint ve rollback kanıtlanabilir mi?

**Yaygın hata** — “Spy çağrıları da her zaman SQL’e gitmeden varsayılan değer döner.”

### S038. HikariCP niçin yüksek yük kararının parçası?

**Kısa cevap** — İşlerin kullandığı DB bağlantıları sınırlı pool’da paylaşılır.

**Ayrıntı ve kaynak** — `pom.xml` JDBC/JPA yapılandırması ve datasource özellikleri pool altyapısını kullanır. Export ve chunk transaction bağlantı tutma süresini değiştirir.

**Takip** — İşçi sayısını artırmak pool bekleme süresini hangi durumda yükseltir?

**Yaygın hata** — “Spring her SQL için TCP bağlantısını açıp kapatır.”

#### Orta — Batch ve PostgreSQL

### S039. [Temel] Spring Batch burada neyi üstleniyor?

**Kısa cevap**  Job/step yürütmesini, chunk commit ve metadata kaydını.

**Ayrıntı ve kaynak**  CustomerImportBatchConfig.customerImportJob/customerImportStep, Reader–Processor–Writer zincirini kurar. Klasik döngüyle bunların transaction, checkpoint ve istatistiklerini ayrıca üretmek gerekirdi.

**Takip**  Bu ihtiyaç bir mesaj kuyruğuyla nasıl kesişir?

**Yaygın hata**  “Spring Batch dosya yükleme servisi veya bir mesaj kuyruğudur.”

### S040. [Temel] Uygulamanın Batch sürümünü nasıl doğrularsın?

**Kısa cevap**  Boot 4.1.3 BOM ile Batch 6.0.6 gelir.

**Ayrıntı ve kaynak**  pom.xml parent ve JDBC starter’ı gösterir. Yerel spring-boot-dependencies POM ve spring-batch-core JAR sürümü doğrular. CustomerImportBatchConfig 6.0.6 ChunkOrientedStepBuilder API’sini kullanır.

**Takip**  Eski örneklerdeki API’yi kopyalamadan önce neye bakarsın?

**Yaygın hata**  “Spring Boot 4.1.3 ile Spring Batch’in sürümü de 4.1.3’tür.”

### S041. [Temel] Job, JobInstance ve JobExecution neyi temsil ediyor?

**Kısa cevap**  Tanım, mantıksal kimlik ve bir çalıştırma girişimi.

**Ayrıntı ve kaynak**  CustomerImportBatchConfig.customerImportJob tanımdır. ImportJobLauncherService.processJob iç ID ve storagePath ile parametreleri kurar. Job adı ve tanımlayıcı parametreler instance, start dönüşü execution’dır.

**Takip**  Yeni bir upload aynı içeriğe sahipse aynı instance mı?

**Yaygın hata**  “Üçü de import_jobs tablosundaki aynı satırdır.”

### S042. [Temel] JobOperator çağrısı HTTP thread’ini bloklar mı?

**Kısa cevap**  Job çağrısı worker’da senkron çalışır.

**Ayrıntı ve kaynak**  ImportJobLauncherService.launch, processJob’u importTaskExecutor’a verir. processJob, JobOperator.start dönüşünü bekler ve ardından iş durumunu yazar.

**Takip**  HTTP yanıtından önce hangi disk işlemi biter?

**Yaygın hata**  “JobOperator asenkron olduğu için worker da başlamayı beklemez.”

### S043. [Temel] Reader ne zaman null döner?

**Kısa cevap**  Son mantıksal kayıttan sonra.

**Ayrıntı ve kaynak**  CustomerItemReader.read CsvReader.read değerini aktarır. CsvReader yanlış kolon sayısı için formatError taşıyan DTO üretir. Batch null dönüşünü EOF olarak yorumlar.

**Takip**  Boş bir veri satırı nasıl ele alınır?

**Yaygın hata**  “Validasyon hatasında reader null döndürür ve sonraki satıra geçer.”

### S044. [Temel] Processor hatalı satır için niçin null döndürmüyor?

**Kısa cevap**  Writer hatayı ve satır numarasını saklamak için sonucu almalı.

**Ayrıntı ve kaynak**  CustomerItemProcessor.process, format hatası için failure üretir. CustomerValidator.validate alan hatalarını listeler. Writer hata sonucu üzerinden import_errors satırı ekler.

**Takip**  Processor null döndürse Batch hangi metriği artırır?

**Yaygın hata**  “Validation hatası framework skip sayacına otomatik düşer.”

### S045. [Temel] Upload adını neden UUID ile değiştiriyoruz?

**Kısa cevap**  Depolama yolunu sunucu üretir.

**Ayrıntı ve kaynak**  FileValidator.validate orijinal adı temizler. FileStorageService.store hedefi UUID ve .csv uzantısından kurar. Orijinal ad iş metadata’sında gösterilebilir.

**Takip**  Yol normalize edilince sembolik bağlantılar çözülür mü?

**Yaygın hata**  “Orijinal dosya adı doğrudan diskte kullanılır.”

### S046. [Temel] BOM ve tırnak içindeki virgül nasıl ele alınıyor?

**Kısa cevap**  BOM başlangıçta tüketilir, parser tırnaklanmış alanı tek alan görür.

**Ayrıntı ve kaynak**  CsvReader constructor mark/read/reset kullanır, Apache Commons CSV CSVRecord üretir. CSVParser header sırasını da açıkça doğrular.

**Takip**  Quoted newline sonrasındaki rowNumber neyi ifade eder?

**Yaygın hata**  “Virgülle split edip ilk elemandan BOM’u silmek yeterlidir.”

### S047. [Temel] Üç hata türünün farkı nedir?

**Kısa cevap**  Kolon biçimi, alan geçerliliği ve müşteri tekilliği.

**Ayrıntı ve kaynak**  CustomerItemWriter.write, formatError için INVALID_FORMAT, alan ihlali için VALIDATION_ERROR, set veya INSERT sonucundaki çakışma için DUPLICATE_CUSTOMER kaydeder.

**Takip**  Hata tablosunda tek satıra iki alan ihlali nasıl yazılır?

**Yaygın hata**  “Her bozuk CSV içeriği VALIDATION_ERROR olarak kaydedilir.”

### S048. [Temel] Doğum tarihi ve oluşturulma zamanı neden ayrı tiplerde?

**Kısa cevap**  Doğum tarihi takvim günü, oluşturulma zamanı bir andır.

**Ayrıntı ve kaynak**  CustomerValidator.validateBirthDate, LocalDate ve Europe/Istanbul gününü kullanır. validateCreatedDate Instant.parse uygular. Şema DATE ve TIMESTAMPTZ kullanır.

**Takip**  TIMESTAMPTZ istemciye neden farklı saatle gösterilebilir?

**Yaygın hata**  “İki alanı LocalDateTime yapınca aynı anlam korunur.”

### S049. [Orta] CSV’nin gövdesi kaç kez parse ediliyor?

**Kısa cevap**  Normal akışta iki kez.

**Ayrıntı ve kaynak**  CsvReaderService.countRecords toplamı çıkarır. CustomerItemReader.open/read aynı dosyayı işlemek için yeniden açar. Header örneği ve staging kopyası farklı I/O adımlarıdır.

**Takip**  Ön sayım first-result latency’yi nasıl değiştirir?

**Yaygın hata**  “Header okumasını tam bir parse, dosya kopyasını veritabanı yazısı saymak.”

### S050. [Orta] T.C. kimlik algoritmasında floorMod neden var?

**Kısa cevap**  Negatif ara değeri 0–9 aralığında mod’a çevirir.

**Ayrıntı ve kaynak**  NationalIdValidator.isValid ilk dokuz konumu tek/çift toplar. 10. hane floorMod(7×tek−çift,10), 11. hane ilk on hanenin toplamının mod 10’udur.

**Takip**  PostgreSQL CHECK aynı checksum’u doğrular mı?

**Yaygın hata**  “İlk hane sıfır olmadığında kimlik gerçek ve doğrulanmıştır.”

### S051. [Orta] TR parametresi yalnız Türk telefonlarını mı kabul ettirir?

**Kısa cevap**  TR, ülke kodu belirtilmemiş numaranın parse bölgesidir.

**Ayrıntı ve kaynak**  CustomerValidator.validatePhone libphonenumber ile parse, extension kontrolü, isValidNumber ve E.164 formatı uygular. Açık uluslararası kod varsa parse onu dikkate alır.

**Takip**  Telefon uzantısını hangi aşama reddeder?

**Yaygın hata**  “TR argümanı verildiği için +1 numarası her durumda geçersizdir.”

### S052. [Orta] Neden import_jobs ile BATCH_JOB_EXECUTION ayrı?

**Kısa cevap**  İş durumu ve teknik yürütme farklı veri taşır.

**Ayrıntı ve kaynak**  ImportJobBatchRepository iş sayaçları ve UUID’yi işler. Batch JobRepository instance, execution, context ve BatchStatus metadata’sını yönetir. Join için uygulama doğrudan FK kurmaz.

**Takip**  Batch COMPLETED iken iş FAILED olabilir mi?

**Yaygın hata**  “Spring Batch metadata tablosuna müşteri başarı sayısını API doğrudan yazar.”

### S053. [Orta] Neden @StepScope reader ve writer’da var?

**Kısa cevap**  Çalıştırmaya özel yol, sayaç ve iş kimliği bağlanır.

**Ayrıntı ve kaynak**  CustomerImportBatchConfig.customerItemReader/customerItemWriter job parameter ifadelerini step başlayınca çözer. Reader state başka dosyanın parser’ıyla paylaşılmaz.

**Takip**  Processor neden singleton kalabilir?

**Yaygın hata**  “StepScope üç worker thread arasında tek parser’ı güvenli paylaşır.”

### S054. [Orta] 1.000 kayıtlık chunk’ta transaction ne zaman açılır?

**Kısa cevap**  Chunk okumasından önce.

**Ayrıntı ve kaynak**  CustomerImportBatchConfig StepBuilder’a transaction manager verir. Batch 6.0.6 ChunkOrientedStep.doExecute transaction içinde okur, işler, yazar ve state’i günceller.

**Takip**  Ön tam CSV sayımı bu transaction’a dahil mi?

**Yaygın hata**  “JDBC yazma başlayana dek chunk transaction’ı oluşmaz.”

### S055. [Orta] saveAndFlush çağrısı commit ile aynı mı?

**Kısa cevap**  Flush SQL’i gönderir, commit transaction’ı tamamlar.

**Ayrıntı ve kaynak**  ImportJobService.upload üst transaction kurmaz. Repository’nin iş transaction’ı bu çağrı dönüşünde tamamlanır. Üst transaction olsaydı flush sonrasında rollback mümkün olurdu.

**Takip**  Flush neden constraint hatasını daha erken gösterebilir?

**Yaygın hata**  “SQL DB’ye ulaştığında rollback imkânsızdır.”

### S056. [Orta] Writer aynı chunk’ın sonuçlarını hangi sırada yazar?

**Kısa cevap**  Müşteri INSERT, hata batch’i, sayaç UPDATE.

**Ayrıntı ve kaynak**  CustomerItemWriter.write önce valid ve invalid sonuçları ayırır, INSERT RETURNING ile mükerrerleri saptar, errorRepository.insertErrors ve jobRepository.updateCounters’i çağırır.

**Takip**  Sayaç güncellemesi exception atarsa DB INSERT’leri ne olur?

**Yaygın hata**  “Sayaç güncellemesi önce çalışır ve müşteri yazılarını kapsam dışı bırakır.”

### S057. [Orta] Customer ID ve National ID neden ayrı UNIQUE?

**Kısa cevap**  Her biri kendi başına tekillik kuralıdır.

**Ayrıntı ve kaynak**  V2 migration’da uq_customers_customer_id ve uq_customers_national_id iki ayrı benzersiz indeks oluşturur. Bir bileşik UNIQUE yalnız çiftin tekrarını engeller.

**Takip**  E-posta için de tekillik uygulanıyor mu?

**Yaygın hata**  “UNIQUE (customer_id, national_id) bu kuralları aynı şekilde sağlar.”

### S058. [Orta] RETURNING customer_id bize neyi verir?

**Kısa cevap**  Statement ile gerçekten eklenen kimlikleri.

**Ayrıntı ve kaynak**  CustomerBatchRepository.insertCustomers, JdbcTemplate.query sonucunu Set’e çevirir. Writer valid liste eksi dönen set ile DB kaynaklı mükerrerleri bulur.

**Takip**  Neden updateCount tek başına yeterli olmaz?

**Yaygın hata**  “RETURNING atlanan müşteri kimlikleri listesini getirir.”

### S059. [Orta] Hangisi kalan dosyanın saklanmasına neden olur?

**Kısa cevap**  Kuyruk reddi, iş başarısızlığı veya silmenin gerçekleşememesi.

**Ayrıntı ve kaynak**  ImportJobLauncherService.processJob yalnız markFinished başarılı/karışık sonuç UUID’si döndürürse delete çağırır. ImportJobService kayıt hatasında kaynak CSV’yi bırakır.

**Takip**  Job başarı commit’i ile dosya silme arasına çökme girerse ne olur?

**Yaygın hata**  “Her job afterJob listener’da dosyayı siler.”

### S060. [İleri] PostgreSQL tekillik kontrolünde A ve B aynı anda gelirse ne olur?

**Kısa cevap**  Çakışan anahtar için biri kazanır, diğeri sonunda conflict yoluna düşebilir.

**Ayrıntı ve kaynak**  CustomerBatchRepository INSERT, PostgreSQL UNIQUE indeksleri kullanır. Commit bekleme ve rollback sonrasında yeniden değerlendirme mümkündür. Integration test CyclicBarrier ile iki işi insert önünde buluşturur.

**Takip**  Bir job’ın kazanacağı upload zamanından kesin bilinir mi?

**Yaygın hata**  “İki worker birbirinin kaydını SELECT’te görmediyse iki satır da eklenir.”

### S061. [İleri] HashSet neden National ID’yi önceden elemez?

**Kısa cevap**  Mevcut küçük set Customer ID tekrarını eler, diğer anahtar DB’de çözülür.

**Ayrıntı ve kaynak**  CustomerItemWriter.write sadece customerIds ekler. İki farklı Customer ID aynı National ID ile insert’e gider. RETURNING hangisinin kalıcı yazı adayı olduğunu gösterir.

**Takip**  Yerel National ID seti eklemek bazı adayların nihai sonucunu değiştirir mi?

**Yaygın hata**  “National ID için benzersizlik kontrolü yoktur.”

### S062. [İleri] Sayaç UPDATE’i neden atomik artış biçiminde?

**Kısa cevap**  DB mevcut değer üzerinden dört artışı birlikte uygular.

**Ayrıntı ve kaynak**  ImportJobBatchRepository.updateCounters, sayıları SET x=x+? ile değiştirir ve yalnız PROCESSING satırını hedefler. 1 güncelleme çıkmazsa chunk hata verir.

**Takip**  Bütün sayaçları önce SELECT edip sonra yazmanın riski nedir?

**Yaygın hata**  “Sayaç değişiklikleri worker belleğinde tutulup job sonunda tek kez yazılır.”

### S063. [İleri] REQUIRES_NEW sonlandırmada ne sağlar?

**Kısa cevap**  Son iş durumu kendi transaction’ında tamamlanır.

**Ayrıntı ve kaynak**  ImportJobBatchRepository.markFinished, job sonucunu commit edilmiş sayaçlarla birlikte hesaplar ve başarı/karışık durumda UUID döndürür. Launcher döndükten sonra dosya temizliği yapabilir.

**Takip**  Bu transaction ikinci chunk’ın kayıp kayıtlarını geri getirir mi?

**Yaygın hata**  “REQUIRES_NEW dosya silmeyi DB transaction’ına dahil eder.”

### S064. [İleri] Metadata checkpoint’i nasıl restore edilir?

**Kısa cevap**  Reader, kalıcı mantıksal kayıt sayısı kadar CSV’den ilerler.

**Ayrıntı ve kaynak**  CustomerItemReader.open, customer.reader.read.count değerini okur. update bu değeri step context’e yazar. BATCH_STEP_EXECUTION_CONTEXT kalıcı bağlamı içerir.

**Takip**  İlk milyon kayıt commit edildiyse restart için I/O ne olur?

**Yaygın hata**  “Checkpoint fiziksel bayt ofseti olarak saklanır.”

### S065. [İleri] Bir milyon kayıtta performans neden doğrudan heap taşması demek değil?

**Kısa cevap**  Toplam N yerine parser ve aktif chunk’ın verisi ağırlık kazanır.

**Ayrıntı ve kaynak**  CsvReader iterator ve CustomerItemWriter 1.000’lik koleksiyonlarla çalışır. Geçici SQL parametreleri, üç worker ve tek çok büyük kayıt heap gereksinimini yine büyütebilir.

**Takip**  Disk ve GC ölçümünde hangi iki metrikten başlarsın?

**Yaygın hata**  “Streaming kullanıldığı için heap ihtiyacı her zaman sabit ve küçük.”

### S066. [İleri] 10.000 chunk değerinde SQL’in limit çarpımı nedir?

**Kısa cevap**  10.000 × 9 = 90.000 bind, 65.535 sınırını aşar.

**Ayrıntı ve kaynak**  CustomerBatchRepository.insertCustomers dokuz placeholder üretir. 7.281 geçerli aday teorik üst sınırdır. Hata JDBC batch’i farklı sorgu biçimine sahiptir.

**Takip**  Parametre sayısını azaltmak için aynı chunk içindeki INSERT’i bölebilir miyiz?

**Yaygın hata**  “PostgreSQL bind sınırı toplam CSV satır sayısına göre hesaplanır.”

### S067. [İleri] Büyük CSV export neden transaction içinde fetchSize kullanıyor?

**Kısa cevap**  İleri yönlü cursor ile sonuç gruplar halinde gelebilir.

**Ayrıntı ve kaynak**  CsvExportService.export, JDBC fetchSize 1000, read-only transaction ve satır callback’i ile OutputStream’e yazar. Yavaş istemci bağlantıyı uzun tutabilir.

**Takip**  Autocommit açıkken sürücünün davranışı neden değişir?

**Yaygın hata**  “Fetch size 1000 CSV’nin en fazla bin satır çıkacağı anlamına gelir.”

### S068. [İleri] PENDING partial index restart mekanizması sağlar mı?

**Kısa cevap**  Index yalnız filtreli erişim için veri yapısıdır.

**Ayrıntı ve kaynak**  V1 migration idx_import_jobs_pending oluşturur. ImportJobLauncherService ID ile task kabul eder ve kuyruğun tarandığı bir startup job yoktur.

**Takip**  İki instance kalıcı bir kuyruktan claim yapacaksa hangi atomiklik gerekir?

**Yaygın hata**  “Partial index, PENDING işleri otomatik başlatır.”

### S069. [Senaryo] 24 görev aynı anda geldi, ilk üç görev bitmedi. Ne olur?

**Kısa cevap**  3 işler, 20 bekler, 1 task reddedilir.

**Ayrıntı ve kaynak**  BatchExecutorConfig varsayılan core/max 3, queue 20’dir. launch ret yakalayıp DB’de FAILED yazar. Upload response ilk nesneyle map edildiği için 202 ve PENDING gözlenebilir.

**Takip**  Kapasite reddinin disk maliyetini azaltmak için karar nerede alınabilir?

**Yaygın hata**  “24. görev request thread’inde otomatik çalışır.”

### S070. [Senaryo] İlk chunk 1.000 müşteri commit etti. İkinci chunk’ta sayaç hatası var. Ne kalır?

**Kısa cevap**  İlk chunk kalır. İkinci chunk yazıları ve ilerlemesi geri alınır.

**Ayrıntı ve kaynak**  CustomerItemWriter.write ve updateCounters aynı chunk transaction’ındadır. Batch başarısız çıkış metadata’sını yazar. markFinished işi FAILED yapar ve dosyayı saklar.

**Takip**  İşin FAILED olmasına rağmen müşteri export’u neyi gösterebilir?

**Yaygın hata**  “İlk bin müşteri global job rollback’i ile silinir.”

### S071. [Senaryo] Yalnızca geçersiz ve mükerrer kayıtların olduğu dosya ne olur?

**Kısa cevap**  Adım tamamlanabilir. İş başarı sayısı sıfır olduğu için FAILED olur.

**Ayrıntı ve kaynak**  ImportJobBatchRepository.markFinished total-processed eşleşmesinin yanında success_records=0 denetler. Hata kayıtları ve önceki sayaç commit’leri kalır.

**Takip**  BatchStatus ve ImportJobStatus’u API’de neden aynı adla sunmuyoruz?

**Yaygın hata**  “En az bir hata varsa iş mutlaka PARTIALLY_COMPLETED olur.”

### S072. [Senaryo] JVM bir chunk commit’inden sonra aniden durursa neden PROCESSING kalabilir?

**Kısa cevap**  Job sonlandırma adımı çalışmamış ve kuyruk kaybolmuş olabilir.

**Ayrıntı ve kaynak**  ImportJobLauncherService dosya sayımından önce markProcessing yazar. Checkpoint kalıcı olsa da uygulama bootstrap’ında kurtarma veya JobOperator.restart yoktur.

**Takip**  Kalıcı toparlama için hangi state’i uzlaştırırsın?

**Yaygın hata**  “Batch metadata’sı varsa Boot her işi otomatik devam ettirir.”

### S073. [Senaryo] A/X DB’de X ile çakışıyor, A/Y aynı chunk’ta sonra geliyor. Ne olur?

**Kısa cevap**  A/Y set tarafından, A/X INSERT tarafından elenebilir.

**Ayrıntı ve kaynak**  CustomerItemWriter.write valid sonuçları Customer ID başına ilk adayla sınırlar. INSERT sonucunu diğer adaylara yeniden açmaz. Bu davranış ilk geçerli adayı öncelemenin yan etkisidir.

**Takip**  İş kuralı ilk yazılabilir aday olsaydı algoritma değişir miydi?

**Yaygın hata**  “Y boşta olduğu için A/Y SQL’e mutlaka gönderilir.”

### S074. [Senaryo] CSV başlığı doğru, gövdede kapanmayan tırnak var. İş ne aşamada durur?

**Kısa cevap**  İlk tam sayım parser hatası verebilir ve Batch başlamaz.

**Ayrıntı ve kaynak**  CsvReader.validateHeader ilk satırı doğrular. CsvReaderService.countRecords iterator üzerinden bütün gövdeyi okur. processJob exception durumunda iş durumunu yazmayı dener.

**Takip**  Kolon sayısı yanlış tek bir satır için sonuç neden farklıdır?

**Yaygın hata**  “Her parser hatası reader tarafından INVALID_FORMAT’a çevrilir.”

### S075. [Senaryo] 10 milyon kayıt için öncelikle ne değişir?

**Kısa cevap**  Temsili dosya upload sınırını aşar, önce giriş kapasitesi ve depolama ele alınır.

**Ayrıntı ve kaynak**  application.properties 256 MiB sınırı koyar. Örnek satırla 10 milyon yaklaşık 1.050 MiB’dir. Ortak depolama, kalıcı queue veya staging/COPY gerçek SLO ve doğrulama gereksinimine göre değerlendirilir.

**Takip**  COPY’ye geçildiğinde hangi iş kurallarını korumak gerekir?

**Yaygın hata**  “Pool’u büyütüp chunk=10000 yapmak tek başına yeterlidir.”

### S076. [Senaryo] PostgreSQL deadlock bir müşteri çakışması gibi mi işlenir?

**Kısa cevap**  Deadlock chunk’ı başarısız kılabilir, duplicate sonucu üretmez.

**Ayrıntı ve kaynak**  CustomerBatchRepository ON CONFLICT unique çakışmasını ele alır. CustomerImportBatchConfig retry politikası kurmaz. Ters sırada örtüşen anahtarlar içeren işler bir transaction’ı iptal ettirebilir.

**Takip**  Geçici DB hatasına sınırlı retry eklerken checkpoint ve idempotency nasıl korunur?

**Yaygın hata**  “ON CONFLICT tüm SQL hatalarını sessizce atlar.”

#### İleri — API, React, Docker ve testler

### S077. Yükleme 202 ile dönerken ne tamamlanmıştır?

**Kısa cevap** — Dosya doğrulaması, kalıcı dosya ve iş kaydı adımları tamamlanmış ve launcher çağrılmıştır.

**Ayrıntı ve kaynak** — `ImportController.upload` ve `ImportJobService.upload` kayıt işini diskten ve UUID'den üretir. Satır doğrulama ve chunk commit'leri arka plandadır.

**Takip** — HTTP yanıtı gecikirse kullanıcı aynı dosyayı tekrar gönderdiğinde ne olur?

**Yaygın hata** — 202'yi bütün müşterilerin kaydedildiği anlamında kullanmak.

### S078. Eksik file parçası ile yanlış CSV başlığı nerede ayrılır?

**Kısa cevap** — Eksik parça Spring MVC bağlamasında, yanlış başlık `FileValidator` içinde yakalanır.

**Ayrıntı ve kaynak** — `GlobalExceptionHandler.handleMissingFile` ve `handleInvalidFile` ikisi için ayrı 400 mesajları üretir.

**Takip** — Multipart gövdesi limitten büyükse ne değişir?

**Yaygın hata** — Multipart request'e dosyayı JSON alanı olarak koymak.

### S079. Geçersiz UUID ile bilinmeyen UUID neden farklı kod alır?

**Kısa cevap** — Birincisi tip bağlama hatası 400, ikincisi kaynak arama sonucu 404.

**Ayrıntı ve kaynak** — `ImportController.getJob` UUID bekler. `ImportQueryService.findJob` geçerli UUID'yi repository'de arar.

**Takip** — Export da işe başlamadan önce hangi aramayı yapar?

**Yaygın hata** — Bütün bulunamayan işlere ve dönüşüm hatalarına 500 dönmek.

### S080. Geçmişte sayfalama sınırları ve sıra garantisi nedir?

**Kısa cevap** — Sayfa 0'a, boyut 1–200'e çekilir, son yükleme önce gelir.

**Ayrıntı ve kaynak** — `ImportQueryService.getJobs/createPageable` sırayı `uploadedAt DESC, id DESC` kurar. İkinci kolon eşit tarihi ayırır.

**Takip** — Eşzamanlı INSERT üst sıralara gelirse offset ne yapar?

**Yaygın hata** — Boyut limiti olduğundan büyük offset'in ucuz olduğunu çıkarmak.

### S081. İş müşterileri ile genel dizin sorgusu nasıl ayrılır?

**Kısa cevap** — İş müşterisi iç job ID ile filtreli, genel dizin tüm müşterilerden oluşur.

**Ayrıntı ve kaynak** — `ImportQueryService.getCustomers` overload'ları job sayfasında `id ASC`, genel dizinde `id DESC` kullanır.

**Takip** — Daha yeni dizin kaydı ile yeni yüklenen dosyayı aynı şey sayabilir misin?

**Yaygın hata** — Directory'yi aktif işle sınırlı sanmak.

### S082. İlerleme ile başarı oranı hangi paydalara bölünür?

**Kısa cevap** — İlerleme toplam, başarı oranı işlenmiş kayıt sayısıyla hesaplanır.

**Ayrıntı ve kaynak** — `ImportJobMapper.calculateProgress` ile `ImportQueryService.getSummary` farklı oranlar üretir. 40/100 işlenmiş, 30 başarılıysa %40 ve %75.

**Takip** — İlk chunk commit edilmeden başarı oranı ne olur?

**Yaygın hata** — Başarı oranını toplam kayıt sayısına bölmek.

### S083. FAILED işin GET yanıtı neden 200 olabilir?

**Kısa cevap** — HTTP okuma başarılıdır, JSON alanı işin başarısız olduğunu belirtir.

**Ayrıntı ve kaynak** — `ImportController.getJob` DTO döndürür. `ImportJobResponse.status` ve `failureReason` domain durumu taşır.

**Takip** — Hangi durumda iş detayı 404 olur?

**Yaygın hata** — Arka plan hatasında sonraki tüm GET'lere 500 beklemek.

### S084. DTO müşteri verisini otomatik maskeler mi?

**Kısa cevap** — Hayır. Çıktı alanlarını sınırlar. `CustomerResponse` kimlik, e-posta ve telefonu taşır.

**Ayrıntı ve kaynak** — `CustomerMapper` ile `ImportErrorMapper` farklı alanlar açar. Hata JSON'unda rawData kullanıma sokulmaz.

**Takip** — İç dosya yolu nerede tutulur ve neden response'a alınmaz?

**Yaygın hata** — Entity yerine DTO var diye PII'nin yok olduğunu söylemek.

### S085. CSV export'ta stream ve JDBC cursor nasıl birlikte çalışır?

**Kısa cevap** — MVC akış verir, JDBC transaction içinde sonuçları parçalı okuyabilir.

**Ayrıntı ve kaynak** — `CsvExportService.export` fetch size 1000 ve satır callback'iyle `CSVPrinter`a yazdırır. `@Transactional(readOnly = true)` cursor için gerekli bağlantı bağlamına katkı verir.

**Takip** — Yavaş tarayıcı pool'u nasıl etkiler?

**Yaygın hata** — Fetch size'ı en çok indirilen satır sayısı diye anlatmak.

### S086. Export'taki uluslararası telefon neden tek tırnakla başlayabilir?

**Kısa cevap** — `sanitize`, + dahil belirli başlatıcı karakterleri elektronik tablo formülü olarak değerlendirilmesin diye önekler.

**Ayrıntı ve kaynak** — `CsvExportService.sanitize` sola boşlukları yok sayarak =,+,-,@ kontrol eder. Ayrıca tarih alanları JDBC getString biçimine bağlıdır.

**Takip** — Çıktıyı yeniden yüklemeden önce neyi dönüştürürsün?

**Yaygın hata** — CSV quoting ile elektronik tablo formülü korumasını aynı sanmak.

### S087. Tarayıcı 5173'ten API çağrısı yaparken hangi URL'yi görüyor?

**Kısa cevap** — Aynı origin'deki `/api/...` URL'sini.

**Ayrıntı ve kaynak** — `frontend/src/api/imports.ts` göreli yollar kullanır. `frontend/vite.config.ts` dev ve preview isteğini hedefe aktarır.

**Takip** — Ayrı statik üretim sunucusunda aynı yol nasıl çalışır?

**Yaygın hata** — React içindeki API çağrısına doğrudan 8081 yazıldığını varsaymak.

### S088. Browser upload ilerlemesi ile batch ilerlemesi nerede ayrılıyor?

**Kısa cevap** — XHR yüzdesi byte transferi, iş yüzdesi backend kayıt commit ilerlemesidir.

**Ayrıntı ve kaynak** — `uploadCsv` upload progress event'i verir. `NewImport.UploadedJobStatus` sonraki `getJob` durumunu gösterir.

**Takip** — XHR %100 iken work hâlâ PENDING olabilir mi?

**Yaygın hata** — %100 byte gönderimi, %100 veri işlendi demek.

### S089. Neden JSON GET ve upload için iki tarayıcı API'si var?

**Kısa cevap** — Fetch iptal edilebilir JSON okumaları, XHR upload progress için kullanılır.

**Ayrıntı ve kaynak** — `read<T>` AbortSignal ve HTTP durumunu kontrol eder, `uploadCsv` FormData + XMLHttpRequest kullanır.

**Takip** — HTTP 500 Fetch Promise'ini kendi başına reject eder mi?

**Yaygın hata** — Fetch `response.ok` denetimi olmadan bütün JSON'u başarı kabul etmek.

### S090. Tarayıcı CSV ön denetiminde bütün dosyayı okuyor mu?

**Kısa cevap** — Yalnız ilk 4096 byte içinde başlığı arar.

**Ayrıntı ve kaynak** — `csvUploadError` uzantı, boş dosya, 256 MiB ve sıralı sekiz başlığı denetler. Kayıtların gerçek biçimi backend tarafından okunur.

**Takip** — Ön denetimin atlanarak API'ye POST edilmesi kuralı nasıl etkiler?

**Yaygın hata** — Tarayıcı başlık denetiminin tüm veri satırlarını doğruladığını anlatmak.

### S091. Gönderim kuyruğu sayfalar arasında nasıl yaşamaya devam ediyor?

**Kısa cevap** — `useUploadQueue`, `NewImport` sayfasına değil kök `App`'e bağlıdır.

**Ayrıntı ve kaynak** — `main.tsx` hook'u kurar ve `NewImport`'a prop geçirir. Hash değişimi sayfa bileşenini kaldırsa da kök state sürer.

**Takip** — Tarayıcı yenilenirse hangi katmandaki iş kalabilir?

**Yaygın hata** — Route değişimi ve tam sayfa yenilemesini aynı saymak.

### S092. Üç upload worker sınırı backend'de de üç job anlamına gelir mi?

**Kısa cevap** — İki ayrı kapasite sınırı vardır.

**Ayrıntı ve kaynak** — `useUploadQueue` üç XHR gönderimi, backend `BatchExecutorConfig` iş paralelliği ve kuyruğu yönetir. Birden fazla tarayıcı ayrı kuyruklar açabilir.

**Takip** — Dokuz tarayıcının eşzamanlı üçer POST'u hangi basıncı oluşturur?

**Yaygın hata** — Tarayıcı sınırını global throughput veya rate limit diye anlatmak.

### S093. Neden `useResource` çağrısında loader `useCallback` içine alınır?

**Kısa cevap** — Fonksiyon kimliği effect'in bağımlılığıdır.

**Ayrıntı ve kaynak** — `CustomerDirectory` sayfasında kimlik yalnız `page` değişince değişir. Her render yeni loader üretirse sonuç set edilince yeniden fetch döngüsü kurulabilir.

**Takip** — `useMemo` burada fonksiyonla mı değerle mi ilgilenir?

**Yaygın hata** — `useCallback` fonksiyonun dönüş sonucunu HTTP cache'e kaydeder demek.

### S094. Hızla sayfa değiştirince eski yanıt tabloyu nasıl bozmaz?

**Kısa cevap** — Önceki effect iptal edilir ve yeni load/version ile eşleşmeyen sonuç gösterilmez.

**Ayrıntı ve kaynak** — `useResource` AbortController, `signal.aborted` ve `shown` eşleşmesi kullanır.

**Takip** — İptal server tarafındaki SQL'i kesin durdurur mu?

**Yaygın hata** — İptali backend transaction rollback garantisi saymak.

### S095. Polling periyodu tam üç saniye mi?

**Kısa cevap** — Son çağrı bitince üç saniye beklenir.

**Ayrıntı ve kaynak** — `useResource.refresh` await dönüşünden sonra `setTimeout(refresh, 3000)` kurar. İş bitmişse predicate false olur.

**Takip** — 1,5 saniyelik GET'te bir sonraki başlangıç ne zaman olur?

**Yaygın hata** — `setInterval` ile sabit aralıktan ve üst üste isteklerden söz etmek.

### S096. İlk GET hatalıysa polling yeniden çalışır mı?

**Kısa cevap** — İlk dönemde veri null kaldığından otomatik timer kurulmaz.

**Ayrıntı ve kaynak** — `useResource` eski aktif veri ardından hata gelirse closure'daki veriyi tutabilir. UI retry sürümü yeni effect başlatır.

**Takip** — Ağ kopukluğunda tekrar sıklığını kontrol eden backoff nerede?

**Yaygın hata** — Her ilk hatanın üç saniye sonra otomatik denendiğini varsaymak.

### S097. Dashboard neden çok istek yapabilir?

**Kısa cevap** — Tüm işler, 200'lük sayfalarla tarayıcıda toplanır.

**Ayrıntı ve kaynak** — `getAllJobs` ilk `totalPages` sınırına dek ardışık fetch yapar. `Dashboard` aktif iş görünürse tüm döngüyü yeniler.

**Takip** — 5000 iş için tam bir yenilemede kaç istek beklenir?

**Yaygın hata** — Son beş kayıt çiziliyor diye sadece beş iş istendiğini söylemek.

### S098. Geçmiş filtreleri API'de mi uygulanıyor?

**Kısa cevap** — Arama, durum ve tarih filtreleri tarayıcıdaki iş dizisinde uygulanır.

**Ayrıntı ve kaynak** — `History` filtre açıkken `getAllJobs` çağırır, ardından `filter` ve `slice` kullanır. Filtresiz kullanım bir sayfa okur.

**Takip** — Büyük veri ve derin sayfada hangi backend değişikliği masrafı düşürür?

**Yaygın hata** — UI filtrelerini doğrudan PostgreSQL WHERE koşulları sanmak.

### S099. İş sekmesi değiştiğinde kayıt sayfası neden baştan açılır?

**Kısa cevap** — `Records` bileşeninin `key` değeri iş ve sekmeyle değişir.

**Ayrıntı ve kaynak** — `JobWorkspace` `key={jobId + ':' + tab}` ile yeni bileşen kimliği oluşturur. `page` state'i sıfırdan kurulur.

**Takip** — Aynı iş ve sekmede poll cevabı `page`'i sıfırlar mı?

**Yaygın hata** — Her React render'ında tüm local state sıfırlanır demek.

### S100. Hash rotası HTTP isteğine katılır mı?

**Kısa cevap** — Fragment sunucuya gönderilmez.

**Ayrıntı ve kaynak** — `utils/routes.ts` hash'i ayrıştırır, `App` hashchange ile ekranı seçer. Backend URL'si gereken yerde ayrıca API çağrısı kurulur.

**Takip** — Geçerli UUID biçimli fakat bilinmeyen rota nasıl görünür?

**Yaygın hata** — React Router'ın projede hash rotalarını kurduğunu söylemek.

### S101. TypeScript `Page<Customer>` sunucudan gelen değeri doğrular mı?

**Kısa cevap** — Derleme zamanı yardımcı tipidir.

**Ayrıntı ve kaynak** — `frontend/src/types/imports.ts` ve `api/imports.ts:read<T>` kod içinde erişimi tipler. Runtime kontrolü HTTP/JSON içeriği düzeyinde kalır.

**Takip** — Backend number yerine string yollarsa nasıl yakalarsın?

**Yaygın hata** — TypeScript generic'in runtime JSON şeması gibi çalıştığını varsaymak.

### S102. npm lock dosyası hangi sürüm bilgisini verir?

**Kısa cevap** — Çözümlenmiş tam sürüm ve kurulum ağacını.

**Ayrıntı ve kaynak** — `frontend/package.json` React için aralık, `package-lock.json` React ve React DOM için 19.3.1 verir. `npm ci` kilit ağacını kurar.

**Takip** — Vite konfigürasyonu için Node sürüm aralığını nerede okursun?

**Yaygın hata** — Caret ile başlayan aralığı yüklü tam sürüm olarak sunmak.

### S103. Neden `.env` dosyaları iki konumda?

**Kısa cevap** — Compose backend ve DB ayarlarını, Vite frontend proxy hedefini kendi bağlamında okur.

**Ayrıntı ve kaynak** — Kök `.env` içindeki APP_PORT host portunu, `frontend/.env` içindeki BACKEND_URL proxy hedefini belirler.

**Takip** — Örnek dosyayı `.env.example` olarak bırakınca neden varsayılan port devreye girer?

**Yaygın hata** — Frontend .env üzerinden Spring parolası beslendiğini varsaymak.

### S104. 8081:8080 ve `EXPOSE 8080` arasında ne fark var?

**Kısa cevap** — İlki host'tan port yayınlar, ikincisi image metadata'sıdır.

**Ayrıntı ve kaynak** — `docker-compose.yml:23` 127.0.0.1 sınırlı host eşlemesi kurar. `Dockerfile:17` iç servis portunu bildirir.

**Takip** — Dış makineden 8081'e bağlantıyı loopback yayınıyla kurabilir misin?

**Yaygın hata** — `EXPOSE` tek başına host'ta 8080'i açar demek.

### S105. Backend neden JDBC URL'de postgres kullanıyor?

**Kısa cevap** — Compose ağı, diğer container'a servis adıyla erişim sağlar.

**Ayrıntı ve kaynak** — `docker-compose.yml:25` `jdbc:postgresql://postgres:5432/...` verir. `localhost` app container'ının kendi ağ kapsamıdır.

**Takip** — Host PostgreSQL'i kullanırken URL neden ayrışır?

**Yaygın hata** — Container içi localhost'u host localhost'u varsaymak.

### S106. Flyway ile Hibernate aynı açılışta ne yapar?

**Kısa cevap** — Flyway migration uygular, Hibernate şema eşleşmesini validate eder.

**Ayrıntı ve kaynak** — `application.properties` flyway enable, migration location ve `ddl-auto=validate` ayarları taşır. Batch metadata başlangıcı ayrıdır.

**Takip** — Migration başarısızsa uygulama healthcheck'i nasıl etkilenebilir?

**Yaygın hata** — Hibernate'in mevcut tablolara migration yazdığını söylemek.

### S107. Volume yoksa container değişiminde neyi kaybedebilirsin?

**Kısa cevap** — DB veri dizini ve saklanan upload dosyaları container katmanına kalabilir.

**Ayrıntı ve kaynak** — Compose postgres_data ve uploads_data ile iki farklı named volume bağlar. Normal down kaynakları korur. `down -v` bu veriyi silebilir.

**Takip** — Yeni `.env` parolası eski PostgreSQL rol parolasını otomatik günceller mi?

**Yaygın hata** — `docker compose down -v` komutunu temiz bir restart olarak sunmak.

### S108. Docker image derlendiğinde otomatik test geçmiş olur mu?

**Kısa cevap** — Dockerfile açıkça test derleme/çalıştırmayı atlayarak paketler.

**Ayrıntı ve kaynak** — `Dockerfile:5` `-Dmaven.test.skip=true` verir. Multi-stage build sonucu runtime image'a JAR kopyalanır.

**Takip** — Bu image için hangi bağımsız test kanıtı gerekir?

**Yaygın hata** — Image build exit code 0 gördüğünde unit ve integration testlerin geçtiğini söylemek.

### S109. MockMvc upload testi gerçek CSV doğrulaması yapıyor mu?

**Kısa cevap** — Controller sözleşmesini sınar ve uploader stub kullanır.

**Ayrıntı ve kaynak** — `ImportControllerTest.acceptsMultipartUploadAndReturnsJobId` HTTP 202, UUID ve PENDING'i denetler. `ImportJobService.upload` fixture içinde çalıştırılmaz.

**Takip** — Başlık reddini gerçek servisle hangi test sınar?

**Yaygın hata** — Stub'daki 202 ile parser ve veritabanının doğrulandığını iddia etmek.

### S110. CSV attachment async testinde asyncDispatch niye var?

**Kısa cevap** — İlk MockMvc sonucu async başlatmayı, ikinci dispatch tamamlanan response'u test eder.

**Ayrıntı ve kaynak** — `ImportControllerTest.streamsCsvAttachment` `request().asyncStarted()` ve `asyncDispatch(result)` kullanır. İçerik stub'dan gelir.

**Takip** — Gerçek BOM ve export satırlarını hangi test kontrol eder?

**Yaygın hata** — İlk dispatch'te bütün CSV'nin hazır olacağını varsaymak.

### S111. Concurrency testinde barrier hangi yarışı garantiye yaklaştırır?

**Kısa cevap** — İki işin gerçek insert çağrısından önce aynı noktada buluşmasını sağlar.

**Ayrıntı ve kaynak** — `CustomerImportIntegrationTest.insertsSharedNationalIdOnlyOnceWhenTwoJobsReachTheInsertTogether` 2 worker, `CyclicBarrier(2)` ve spy `callRealMethod` kullanır.

**Takip** — Niçin kazanan iş kimliği sabitlenmez?

**Yaygın hata** — İki CSV yüklemek kesin olarak aynı anda SQL çalıştırır demek.

### S112. Rollback testi neden ikinci sayaç çağrısına hata enjekte eder?

**Kısa cevap** — Müşteri, hata ve sayaç yazıldıktan sonra aynı chunk transaction'ının geri alınmasını göstermek için.

**Ayrıntı ve kaynak** — `CustomerImportIntegrationTest.rollsBackCustomersErrorsAndCountersOfFailedChunkAndRetainsSource` gerçek counter çağrısını tamamlatır, sonra ikinci çağrıda exception atar.

**Takip** — İlk chunk commit'i ve terminal FAILED kaydı neden görülebilir?

**Yaygın hata** — Bir chunk hata verirse dosyanın başından itibaren tüm commit'ler geri alınır demek.

### S113. Testcontainers'da test DB portu nasıl bulunur?

**Kısa cevap** — `@ServiceConnection`, PostgreSQL container bağlantı ayrıntılarını Spring'e verir.

**Ayrıntı ve kaynak** — `TestcontainersConfiguration.postgresContainer` postgres:18 başlatır. Integration test `@DynamicPropertySource` ile upload dizinini ayrı bağlar.

**Takip** — Docker Engine erişimi koparsa unit testleri ayrıca çalıştırabilir misin?

**Yaygın hata** — Test DB bağlantısının Compose veya sabit host 5432 kullandığını varsaymak.

### S114. Yerelde eski Surefire raporu güncel suite için neyi kanıtlar?

**Kısa cevap** — Yalnız rapordaki sınıf ve metotların o çalışmadaki durumunu.

**Ayrıntı ve kaynak** — 6 Aralık raporları 22 unit yürütümde hata göstermiyor. Entegrasyon raporu eski iki metot ve DB bağlantı hatası içeriyor, güncel MVC raporu yok.

**Takip** — Başarılı bir güncel suite için rapor adlarını hangi kaynak envanteriyle eşleştirirsin?

**Yaygın hata** — Rapor klasörünün dolu olmasını bütün güncel testleri geçmiş saymak.

#### Zorlayıcı — operasyon ve tasarım senaryoları

### S115. 202 döndüğünde kullanıcıya neyi taahhüt ediyorsun?

**Kısa cevap** Dosya kabul akışından geçti ve bir işlem referansı var.

**Ayrıntı ve kaynak** Worker iş bitirmeden HTTP dönebilir. Kuyruk reddi bile uygulama durumunu daha sonra FAILED yapabilir. `ImportJobService.upload` / `ImportJobLauncherService.launch`.

**Takip** 202 sonrasında sonucu nasıl doğrularsın?

**Yaygın hata** 202'yi müşteri kayıtlarının commit edildiği şeklinde açıklamak.

### S116. Hata ve mükerrer sayaçlarını neden ayırdın?

**Kısa cevap** Düzeltme gerektiren satırla zaten bulunan müşteriyi ayırt etmek için.

**Ayrıntı ve kaynak** İkisi de hata tablosunda izlenebilir. İşlenmiş toplam, başarılı + geçersiz + mükerrer toplamıdır. `CustomerItemWriter.write` / V1 migration.

**Takip** Ayrı sayaç ile tek hata tablosu nasıl birlikte çalışır?

**Yaygın hata** Mükerrerleri success içine katmak.

### S117. İş kısmen başarılıyken Batch neden COMPLETED?

**Kısa cevap** Batch teknik yürütümü ile uygulama iş sonucu farklı anlam taşır.

**Ayrıntı ve kaynak** Hatalı satırlar normal veri olarak yazılabilir. Terminal SQL sayaçlara bakıp PARTIALLY_COMPLETED üretir. `markFinished`.

**Takip** Hiç başarılı satır yoksa ne olur?

**Yaygın hata** Batch COMPLETED her müşteri eklendi demektir.

### S118. Retry eden tarayıcı aynı işi tekrar oluşturabilir mi?

**Kısa cevap** Evet. İş UUID'si her kabulde yeniden üretilir.

**Ayrıntı ve kaynak** Müşteri kısıtı yeniden eklemeyi önler. HTTP işi için bir idempotency anahtarı saklanmaz. `ImportJobService.upload`.

**Takip** İstemci zaman aşımından sonra hangi bilgi kurtarıcı olur?

**Yaygın hata** Unique constraint her endpoint'i kendiliğinden idempotent yapar.

### S119. Neden işlem kimliğini sayısal PK ile aynı tutmadın?

**Kısa cevap** API referansı ile iç ilişki anahtarı farklı görevlerde.

**Ayrıntı ve kaynak** URL ve depolama adında UUID, iş tablosu FK'lerinde sayısal id var. `V1__create_import_jobs.sql` / `ImportJobRepository.findByJobUuid`.

**Takip** UUID ile erişim yetkisi verilir mi?

**Yaygın hata** UUID tahmin edilmez, o yüzden auth gerekmez.

### S120. Başarılı bir dosyanın silme işlemi hata alırsa iş geri alınır mı?

**Kısa cevap** Hayır. Terminal durum commit edildikten sonra dosya temizliği denenir.

**Ayrıntı ve kaynak** Veritabanı ile dosya sistemi ortak transaction yürütmüyor. `ImportJobLauncherService.processJob` / `FileStorageService.delete`.

**Takip** Kalan dosyayı nasıl fark edersin?

**Yaygın hata** Silme hatasının önceki müşteri kayıtlarını geri aldığını söylemek.

### S121. Kaynak dosya yazıldı ancak job satırı açılamadı. Ne kalır?

**Kısa cevap** Kaynak CSV diskte kalabilir.

**Ayrıntı ve kaynak** `upload` DB istisnasını loglayıp yukarı taşır. Dosya hareketi transaction dışıdır. `ImportJobService.upload`.

**Takip** Kayıtsız CSV'yi temizlemek için nasıl güvenli kural koyarsın?

**Yaygın hata** Veritabanı rollback'inin diski de geri aldığını sanmak.

### S122. Uygulama kapanırsa PENDING işleri nereye gider?

**Kısa cevap** DB kaydı kalabilir, bellekteki Runnable kaybolabilir.

**Ayrıntı ve kaynak** Executor kalıcı değildir. Başlangıçta bekleyen işleri tarayıp sahiplenen akış görünmüyor. `BatchExecutorConfig` / `launch`.

**Takip** Ani kapanış ile düzgün shutdown farkı nedir?

**Yaygın hata** Metadata varsa kuyruk da otomatik geri gelir.

### S123. Aktif işi iki worker'ın sahiplenmesini ne engeller?

**Kısa cevap** PENDING koşullu UPDATE.

**Ayrıntı ve kaynak** İlk etkilenen satır sayısı 1 olan worker devam eder, diğeri çıkar. `ImportJobBatchRepository.markProcessing`.

**Takip** Bunun read-then-write kontrolünden farkı nedir?

**Yaygın hata** Önce SELECT yapıp sonra koşulsuz UPDATE yeterlidir.

### S124. Uygulamanın üç worker kullanması üç SQL yazma garantisi mi?

**Kısa cevap** Üç dosya worker'ı var. Her biri farklı aşamada olabilir.

**Ayrıntı ve kaynak** Bir worker sayım yaparken diğeri SQL bekleyebilir. Bağlantı havuzu ve unique kilitleri paralelliği etkiler. `BatchExecutorConfig`.

**Takip** DB bağlantı havuzu daha küçükse ne olur?

**Yaygın hata** Thread sayısını DB throughput ile bire bir bağlamak.

### S125. 24. dosyaya ne olur?

**Kısa cevap** İlk 23 pozisyon doluysa executor reddedebilir.

**Ayrıntı ve kaynak** Üç çalışan + yirmi bekleyen kapasitesi anlık durumdur. Dosya/satır daha önce oluşmuş olabilir. `launch` / `markFailedIfPending`.

**Takip** İlk 23'ten biri tamamlanırsa durum değişir mi?

**Yaygın hata** 24. isteğin her zaman HTTP 429 döndüğünü varsaymak.

### S126. PDF'deki bir milyon satır ifadesi benchmark mı?

**Kısa cevap** Hayır. Üretici ve mimari hedef doğrulaması ayrı konular.

**Ayrıntı ve kaynak** Dosya üretimi uygulama, DB ve JVM ölçümü içermez. `scripts/generate_customers.py` / `README.md`.

**Takip** Uçtan uca ölçümde hangi göstergeleri kaydedersin?

**Yaygın hata** Tahmini süreyi ölçülmüş gibi anlatmak.

### S127. Port 8080 doluyken Compose neden PostgreSQL'i bırakıp app'i çalıştırmaz?

**Kısa cevap** Yayınlanacak host portu uygulama container'ına atanamaz.

**Ayrıntı ve kaynak** PostgreSQL'in host portu yayımlanmıyor. Uygulamanın host portu .env ile değişebilir. `docker-compose.yml`.

**Takip** 8081 seçince JDBC URL değişir mi?

**Yaygın hata** İç portu veya PostgreSQL portunu rastgele değiştirmek.

### S128. Vite 5173'teyken neden Chrome doğrudan 8081'e istek atmak zorunda değil?

**Kısa cevap** Tarayıcı `/api` altında Vite'a çağrı yapar. Proxy arka uç hedefini seçer.

**Ayrıntı ve kaynak** Hedef `BACKEND_URL`, varsayılan 8080. `frontend/vite.config.ts`.

**Takip** Statik prod yayında bu yönlendirme nasıl sağlanır?

**Yaygın hata** Vite proxy'nin production dist içine sihirli biçimde gömüldüğünü söylemek.

### S129. Docker Postgres ile yerel Postgres neden farklı müşteri listesi gösterir?

**Kısa cevap** Ayrı veri dizinleri ve ayrı bağlantı hedefleri var.

**Ayrıntı ve kaynak** Docker app servis DNS'ine, yerel app varsayılan localhost'a gider. `docker-compose.yml` / `application.properties`.

**Takip** Named volume kaldırılırsa ne olur?

**Yaygın hata** Port numarası aynıysa iki sunucunun verileri aynıdır.

### S130. Aktarım kartı yükselirken SQL commit mi izliyoruz?

**Kısa cevap** İşleme göstergesi commit edilmiş sayaçları, yükleme göstergesi ağ aktarımını izler.

**Ayrıntı ve kaynak** XHR onprogress HTTP gövdesi için. Polling GET kayıt sayısı için. `uploadCsv` / `UploadedJobStatus`.

**Takip** Toplam sayı henüz null ise UI ne yapar?

**Yaygın hata** Yükleme %100 olduğunda bütün müşteri kayıtları eklendi demek.

### S131. İş gösterge numarası belli değilken niçin yapay yüzde göstermiyorsun?

**Kısa cevap** Terimin gerçek pay ve paydaya bağlanması gerekir.

**Ayrıntı ve kaynak** Toplam bilinmeden `progressPercentage` null olabilir. Yeni aktarım ekranı sabit gösterge kullanır. `ImportJobMapper` / `styles.css`.

**Takip** Başarısız bir işi %100 göstermek zorunda mısın?

**Yaygın hata** Zaman geçtikçe sahte sayıyı %99'a çıkarmak.

### S132. Yükleme formatı nerede doğrulanıyor?

**Kısa cevap** Hem dosya seçiminde hem sunucu kabulünde.

**Ayrıntı ve kaynak** İki kontrol de ilk satırın sütun düzenini sınırlı okumayla kontrol eder. `csvUploadError` / `CsvReader.validateHeader`.

**Takip** İstemci kontrolünü devre dışı bırakırsan ne olur?

**Yaygın hata** Tarayıcı kontrolü güvenlik sınırıdır.

### S133. Tırnak içindeki virgül ve yeni satır ne yapar?

**Kısa cevap** CSV parser mantıksal kayıtları çözer.

**Ayrıntı ve kaynak** Satır numarası parser konumundan kayıt başlangıcına bağlanır. Tırnaklı gövde alanı salt split ile çözülemez. `CsvReader.read`.

**Takip** Başlık kontrolü neden tek fiziksel satırla sınırlı?

**Yaygın hata** Her `split(',')` gerçek CSV parser'dır.

### S134. Dosyaya UUID adı koymak tek başına yol güvenliği sağlar mı?

**Kısa cevap** Yol riskini azaltır, yerel dosya sınırı da gerekir.

**Ayrıntı ve kaynak** `resolvePath` normalize eder ve dizin dışına çıkışı kontrol eder. Dosya sistemi yetkileri ayrı kalır. `FileStorageService`.

**Takip** Symlink veya operatör erişimi nasıl sınırlandırılır?

**Yaygın hata** UUID kullanınca bütün dosya güvenliği çözülür.

### S135. Dışa aktarma tüm kayıtları RAM'de oluşturuyor mu?

**Kısa cevap** ResultSet ve CSVPrinter üzerinden akış kullanıyor.

**Ayrıntı ve kaynak** JDBC fetch size sürücüye getirme boyutu bildirir. Akış sırasında bağlantı meşgul kalabilir. `CsvExportService.export`.

**Takip** Tarayıcı indirmeyi yarıda keserse hangi kaynaklar kapatılır?

**Yaygın hata** Streaming sınırsız eşzamanlı indirmede bedelsizdir.

### S136. CSV formül koruması ile SQL injection koruması aynı mı?

**Kısa cevap** Farklı alıcılar ve farklı riskler.

**Ayrıntı ve kaynak** SQL parametre bağlama DB ifadesini korur. CSV sanitizer tablo uygulamasının yorumunu sınırlar. `CustomerBatchRepository` / `CsvExportService.sanitize`.

**Takip** Telefon + ile başlıyorsa export ne yapabilir?

**Yaygın hata** CSV tırnaklaması bütün formülleri engeller.

### S137. Müşteri listesinde hangi alanlara neden dikkat edilmeli?

**Kısa cevap** Kimlik, telefon ve e-posta gerçek ortamlarda kişisel veri.

**Ayrıntı ve kaynak** `CustomerMapper.toResponse` bu alanları mapping ile taşır. Auth ve maskeleme katmanı görünmüyor. `CustomerResponse`.

**Takip** Üretimde varsayılan kolon gösterimini nasıl belirlerdin?

**Yaygın hata** DTO kullandığımız için kişisel veri kendiliğinden maskelenir.

### S138. Exception handler chunk rollback'ini mi yönetiyor?

**Kısa cevap** HTTP exception handler ile worker transaction ayrı katman.

**Ayrıntı ve kaynak** ControllerAdvice HTTP exception'larını response'a dönüştürür. Batch transaction hatası worker üzerinde yönetilir. `GlobalExceptionHandler` / `processJob`.

**Takip** İlk CSV başlığı hatası neden handler'a ulaşır?

**Yaygın hata** Worker exception'ı her zaman aynı HTTP response'a gider.

### S139. Kuyruk doluyken yüklenen dosyalar hangi riski taşır?

**Kısa cevap** Disk ve iş kayıtları reddedilen taleplerle birikebilir.

**Ayrıntı ve kaynak** Yükleme ve kayıt, enqueue öncesinde. Reddedilen iş FAILED olabilir fakat dosya saklanır. `ImportJobService.upload`.

**Takip** Kabul kotasını nereye taşırsın?

**Yaygın hata** Worker kuyruğu tek başına disk kullanımını sınırlar.

### S140. Java nesnesi immutable olunca collection da immutable mı?

**Kısa cevap** Alan referansı ile içeriğin değişmezliği farklıdır.

**Ayrıntı ve kaynak** Record scalar alanlarda basit, liste gibi alanlar defensive copy isteyebilir. `PageResponse` / `CustomerValidationResult`.

**Takip** `List.copyOf` öğelerin içini de kopyalar mı?

**Yaygın hata** Record her şeyi derin immutable yapar.

### S141. Neden iş durumunu dosya silindikten sonra yazmıyorsun?

**Kısa cevap** DB güncellemesi başarısız olursa kaynak elde kalabilmeli.

**Ayrıntı ve kaynak** Terminal commit, silmenin ön koşulu. Aradaki çökme temizliğe ihtiyaç doğurur. `markFinished` / `FileStorageService.delete`.

**Takip** Bu boşluğu dayanıklı cleanup işine nasıl taşırdın?

**Yaygın hata** Dosyayı önce silmek tüm tutarlılık problemlerini çözer.

### S142. Dashboard tüm geçmişi her zaman istemeli mi?

**Kısa cevap** Küçük demo için kabul edilebilir, uzun geçmişte pahalı olabilir.

**Ayrıntı ve kaynak** `getAllJobs` API sayfalarını toplayıp tarayıcıda hesaplar. Büyük veri için aggregate endpoint daha ucuz olabilir. `Dashboard`.

**Takip** Gerçek rekor sayısı büyürse önce nasıl ölçersin?

**Yaygın hata** Her sayfalı API toplamda küçük yanıt garantiler.

### S143. Neden sıfır başarı, mükerrerler de olsa FAILED?

**Kısa cevap** Terminal SQL, kullanılabilir yeni müşteri olup olmadığına bakıyor.

**Ayrıntı ve kaynak** İş teknik olarak bitse de sıfır başarılı kayıt ayrı iş kuralı. `ImportJobBatchRepository.markFinished`.

**Takip** Ürün sahibi bunu başarılı tekrar kabul etmek isterse nereye dokunursun?

**Yaygın hata** Bu davranışı PostgreSQL hatası olarak açıklamak.

### S144. Chunk'ı 10.000 yapmak niçin ters tepebilir?

**Kısa cevap** Bağlama, bellek, kilit ve rollback maliyeti artar.

**Ayrıntı ve kaynak** Tek satır dokuz parametre bağlıyor. 10.000 aday 90.000 parametreye çıkar. `CustomerBatchRepository.insertCustomers`.

**Takip** 5.000 ile hangi kaynakları izlersin?

**Yaygın hata** Daha büyük chunk kesin daha hızlıdır.

### S145. Aynı anda birkaç işte aynı National ID çakışınca ne beklersin?

**Kısa cevap** Bir işlem bekleyebilir. Kısıt commit sonucuna göre kabulü belirler.

**Ayrıntı ve kaynak** DB unique kontrolü, Java belleğindeki set'in kapsamadığı işler arası yarışı kapatır. `CustomerItemWriter` / V2.

**Takip** İlk işlem rollback yaparsa ikinci işlem ne yapabilir?

**Yaygın hata** Chunk içi set tüm JVM'ler arasında mükerrerliği engeller.

### S146. Offset pagination neden canlı listede satır atlayabilir?

**Kısa cevap** Yeni kayıtlar sıralamanın başına gelirse sonraki offset kayar.

**Ayrıntı ve kaynak** Dashboard ve geçmişte `getAllJobs` birden çok ayrı HTTP snapshot okur. Dedupe aynı ID'yi eleyebilir ama kayıp pencereyi doldurmaz.

**Takip** Keyset pagination hangi sıralama çiftini kullanabilir?

**Yaygın hata** Sayfaların tamamı tek DB snapshot olduğundan kayma olmaz.

### S147. Java uygulama süreç sınırı ile container sınırı nasıl ayrılır?

**Kısa cevap** Uygulama çalıştırma biçimi ile ağ ve volume görünümü ayrı konulardır.

**Ayrıntı ve kaynak** Dockerfile jar üretip Java ile çalıştırır. Compose bağlantı ve volume ayarlarını verir. `Dockerfile` / `docker-compose.yml`.

**Takip** Aynı jar Eclipse'te hangi değişkenlerle çalışır?

**Yaygın hata** Compose olmadığında proje PostgreSQL'e bağlanamaz.

### S148. Mülakatta yapay zekâ desteğini nasıl açıklarsın?

**Kısa cevap** Aldığım desteği ve bizzat doğruladığım noktaları açıklarım.

**Ayrıntı ve kaynak** Örnek olarak MIME/başlık davranışı, UI state, sayaçlar veya Compose sağlığı üzerinden kendi doğrulama payını anlat. Mevcut test kaydını güncel başarı diye sunma.

**Takip** Kodda zorlandığın bir tasarım kararı neydi?

**Yaygın hata** Tüm kodu yardım almadan yazdığını iddia etmek.

### S149. Bir üretim iyileştirmesini nasıl önceliklendirirsin?

**Kısa cevap** Önce kullanıcı ve veri riski, sonra gözlenen darboğaz.

**Ayrıntı ve kaynak** Auth/tenant izolasyonu kritik. Sonra dayanıklı iş yürütümü ve ölçümlerle kuyruk, GC, disk, SQL süresi. `CustomerController` / `BatchExecutorConfig`.

**Takip** En düşük riskli ilk pilot değişiklik hangisi?

**Yaygın hata** Mikroservis, Redis ve Kafka eklemeyi her durumda ilk adım saymak.

### S150. 15 dakikalık demo sırasında iş ekleme sayısı beklediğinden düşükse ne yaparsın?

**Kısa cevap** Hata ve mükerrer sayaçlarını açıp temiz veri varsayımını doğrularım.

**Ayrıntı ve kaynak** Daha önce aynı CSV işlendiğinde UNIQUE yeni satırları reddeder. Örnek üretici, iş özeti ve hata raporu birlikte okunur.

**Takip** Veri değiştirmeden tanıyı nasıl doğrularsın?

**Yaygın hata** Dosyayı yeniden tekrar yükleyerek rastgele başarı beklemek.

<a id="bolum-27"></a>

## Bölüm 27 — Projeyi mülakatta sunma

### 30 saniye

“Dataflow, müşteri CSV'lerini arka planda PostgreSQL'e aktaran bir uygulama. Spring Batch dosyayı akış halinde okuyup gruplar halinde doğruluyor ve yazıyor. Sonuçlar iş kimliğiyle takip ediliyor, geçersiz ve mükerrer kayıtlar ayrı raporlanıyor. React ekranı işi ve sayaçları gösteriyor. PostgreSQL kısıtları aynı müşteri veya kimliğin eşzamanlı yüklemelerde de tekil kalmasını sağlıyor.”

### 2 dakika

“HTTP yükleme isteğinde önce dosya adı, boyut ve ilk satır kontrol ediliyor. Uygulama dosyayı UUID ile kaydediyor, iş kaydını oluşturuyor ve sınırlı bir executor'a gönderiyor. Worker işin sahipliğini koşullu bir güncellemeyle alıyor. Ön sayımdan sonra Spring Batch, varsayılan 1.000 satırlık gruplarla ilerliyor. Reader belleğe bütün dosyayı almıyor. Processor format ve alan hatalarını sınıflandırıyor. Writer toplu müşteri eklemesi, hata kaydı ve sayaç güncellemesini aynı transaction'da yapıyor. Spring Batch tamamlandıktan sonra işin terminal durumunu belirliyoruz. Sonuç commit edilirse başarılı ya da kısmi başarılı işin kaynak dosyasını silmeyi deniyoruz. Sonucu sayfalı API ve akış halinde CSV ile sunuyoruz.”

“Bu yaklaşım tek servisle anlaşılır bir yürütüm veriyor. Bellek içi kuyruk süreç kapanmasına dayanıklı değil. Büyük veri için tasarım kararlarımız var, milyon satırın uçtan uca performansını ölçtüğümü iddia etmiyorum.”

### 5 dakikalık teknik anlatım

| Süre | Ne göstereceksin? | Teknik cümle |
| --- | --- | --- |
| 0:00–0:45 | Dashboard ve yükleme | 202, HTTP kabulü. Dosya gönderim yüzdesi ile veri işleme yüzdesi ayrıdır. |
| 0:45–1:25 | `ImportJobService.upload`, `ImportJobLauncherService.processJob` | Dosya, iş satırı ve kuyruk arasında ayrı hata sınırları var. |
| 1:25–2:20 | `CustomerImportBatchConfig` ve Reader | Bir dosya bir job. Step scope, yol ve cursor durumunu yürütüme bağlıyor. |
| 2:20–3:20 | Processor ve Writer | Beklenen satır hataları veri olarak taşınıyor. Teknik exception chunk'ı geri alıyor. |
| 3:20–4:05 | PostgreSQL migration + toplu INSERT | Mükerrerliği DB unique constraint koruyor. RETURNING yeni kayıtları belirliyor. |
| 4:05–5:00 | Compose, risk ve ölçüm | Docker servis DNS'i, port yayını ve volume ayrımı. Kalıcı kuyruk sonraki aşama. |

### 15 dakikalık canlı demo

1. **Dakika 0–2.** Backend sağlık durumunu ve hangi PostgreSQL'e bağlandığını göster. Vite yönünü kontrol et. Önceden kullanılmış veritabanında 9.000 yeni müşteri garantisi verme.
2. **Dakika 2–4.** Geçersiz başlık örneği göster. Arayüzün dosyayı reddetmesini ve herhangi bir job oluşmamasını anlat.
3. **Dakika 4–6.** Örnek CSV'yi yükle. Dosya yükleme ve job durumunu ayır. Çok hızlı biten işte ilerlemenin terminal sonucu görünür.
4. **Dakika 6–9.** Ayrıntı sayaçlarını, müşterileri, format/hata türlerini, mükerrer satırları ve CSV indirmeyi aç.
5. **Dakika 9–12.** Reader, Processor ve Writer ile migration dosyalarını aç. 2. chunk hatasında hangi değişikliklerin geri alındığını tahtada çiz.
6. **Dakika 12–15.** Aynı kimliği iki dosyada düşün. Dış servis ekleme zorunluluğu olmadan DB kısıtının neden işe yaradığını ve ölçeklenince neleri değiştireceğini anlat.

### Beyaz tahta sırası

Üç dikey sınır çiz: **HTTP**, **worker**, **PostgreSQL**. HTTP bölümüne 202, worker bölümüne PENDING → PROCESSING, DB bölümüne chunk transaction ve unique constraint yaz. Alt tarafa ayrı dosya sistemi kutusunu ekle. Job commit okundan sonra silme oku çiz. Durum geri bildiriminde GET çağrısının hangi sınırdan geçtiğini göster.

### Yapay zekâ desteğini dürüstçe anlatma

“Yapay zekâdan taslak, test senaryosu ve kod inceleme desteği aldım. Akışı kaynak üzerinden takip ederek transaction, sayaçlar ve hata yollarını ayrı ayrı kontrol ettim. Derleme, örnek API tarayıcı kontrolü ve gerçek ortam gözlemini ayrı değerlendiriyorum. Tam test süiti ve yük ölçümü için elimde olmayan sonuçları başarılı diye sunmuyorum.”

Kendi deneyiminle örtüşen doğrulamaları söyle. Tasarımın tarihini bilmiyorsan “kaynakta gördüğüm tercih şu, bugün benzer kısıtlarla şu gerekçeyle savunurum” diye ayır.

<a id="bolum-28"></a>

## Bölüm 28 — Teknik sözlük

| English | Türkçe | Projedeki karşılık |
| --- | --- | --- |
| AbortController | İstek iptal denetleyicisi | `useResource` temizliğinde fetch çağrısını keser |
| Actuator | Uygulama işletim uçları | `/actuator/health` |
| Atomicity | Atomiklik | Chunk içinde müşteri, hata ve sayaç değişiklikleri birlikte commit olur |
| Batch / chunk | Toplu iş / veri grubu | `customerImportStep` |
| Bean | Container yönetimli nesne | `ImportQueryService`, `CustomerValidator` |
| BOM | Bayt sırası işareti | UTF-8 CSV başlığında kabul edilir, export'a eklenir |
| Check constraint | Koşul kısıtı | Sayaç ve durum geçerliliği migration'larda korunur |
| Checkpoint | Kaldığı yer bilgisi | `CustomerItemReader.update` |
| Commit | Kalıcılaştırma | Başarılı chunk sonundaki transaction işlemi |
| Connection pool | Bağlantı havuzu | Boot JDBC yapılandırmasındaki HikariCP |
| Constraint | Veri kısıtı | `UNIQUE`, FK, CHECK |
| Container | Konteyner | Docker Compose `app` ve `postgres` |
| Concurrency | Eşzamanlılık | Birden çok dosya worker'ı, tekil müşteri açısından DB kontrolü |
| Controller | HTTP denetleyicisi | `ImportController`, `CustomerController` |
| CORS | Çapraz kaynak paylaşımı | Geliştirmede Vite proxy, tarayıcıya aynı origin gösterir |
| Cursor | Sonuç konumu | Akış halinde JDBC export'ta fetch size ile ilişkili |
| Dependency injection | Bağımlılık enjeksiyonu | Kurucudan aldığı hizmetlerle çalışan bean |
| DispatcherServlet | Merkezi istek dağıtıcısı | MVC controller yöntemine yönlendirme |
| DTO | Veri taşıma nesnesi | `ImportJobResponse`, `CustomerResponse` |
| Entity | Kalıcı veri nesnesi | `Customer`, `ImportJob`, `ImportError` |
| ETag | HTTP kaynak sürüm etiketi | Bir optimizasyon alternatifi, mevcut polling sözleşmesinde kullanılmıyor |
| ExecutionContext | Yürütüm bağlamı | Batch reader konumu için kalıcı anahtar-değer durumu |
| Executor | Görev yürütücü | `importTaskExecutor` |
| Fetch size | Getirme grubu boyutu | Rapor yazarken `setFetchSize(1000)` |
| Flyway | Şema migration aracı | `db/migration/V1…V3` |
| Foreign key | Yabancı anahtar | İşe bağlı müşteri ve hata kayıtları |
| Garbage collection | Çöp toplama | Chunk nesneleri erişilemez olduğunda JVM toplar |
| Health check | Sağlık kontrolü | Compose ve Actuator |
| Heap | Dinamik nesne belleği | JVM'de chunk, DTO ve ara nesneler |
| Hibernate | JPA uygulayıcısı | Entity yönetimi ve şema doğrulama |
| Hook | React davranış işlevi | `useResource`, `useUploadQueue`, `useTheme` |
| Idempotency | Tekrarda aynı etki | Küresel müşteri kısıtı mükerrer eklemeyi önler. HTTP isteği tekrarlandığında ayrı iş açılabilir |
| IoC | Kontrolün tersine çevrilmesi | Bean kurulumunu Spring yapar |
| Isolation | Yalıtım | Eşzamanlı transaction'ların görünürlük kuralları |
| JDBC | Java DB bağlantı API'si | `JdbcTemplate` altında SQL |
| JobExecution | İş yürütüm denemesi | Batch metadata'sı, iş kaydı DTO'sundan ayrı |
| JobInstance | Mantıksal iş örneği | İş adı ve tanımlayıcı parametrelerle kurulur |
| JSP | Sunucu tarafı sayfa şablonu | React yaklaşımını öğrenmek için karşılaştırma noktası |
| Keyset pagination | Anahtar tabanlı sayfalama | Büyük offset için alternatif |
| Lock | Kilit | Eşzamanlı INSERT ve UPDATE sırasında PostgreSQL |
| Mapper | Veri dönüştürücü | Entity → DTO |
| Metadata | Yürütüm üst verisi | Batch iş, adım ve context tabloları |
| Migration | Şema sürüm adımı | Flyway dosyası |
| Multipart | Birden çok parçalı HTTP gövdesi | `file` alanı |
| MVCC | Çok sürümlü eşzamanlılık denetimi | PostgreSQL okuma görünürlüğü modeli |
| Offset pagination | Atlamalı sayfalama | `PageRequest.of(page, size, sort)` |
| Optimistic locking | İyimser kilitleme | Batch metadata version kolonu, iş kuralı status koşulundan ayrı |
| Polling | Periyodik sorgulama | `useResource` |
| PreparedStatement | Parametreli ifade | CSV export sorgusu |
| Proxy | Aracı nesne veya istek yönlendirici | Spring AOP proxy ile Vite HTTP proxy farklı katmanlardır |
| Record | Kayıt türü | Java DTO'ları |
| Repository | Veri erişim sınırı | JPA okuma, JdbcTemplate toplu yazma |
| Retry | Yeniden deneme | Uygulama polling retry düğmesi ile Batch retry farklıdır |
| Rollback | Geri alma | Hata alan chunk |
| Semaphore | Eşzamanlı izin denetimi | Bir alternatif, mevcut sınır thread pool ve tarayıcı worker'larında |
| SPA | Tek sayfalık uygulama | `parseRoute` hash rotaları |
| StepScope | Adım yürütümü kapsamı | Reader/writer için job parametresi ve durum izolasyonu |
| Streaming | Akış halinde işleme | CSV okuma ve indirme |
| Testcontainers | Test konteynerleri | Gerçek PostgreSQL ile entegrasyon |
| Transaction | İşlem birimi | Chunk ve ayrı terminal durum güncellemesi |
| TypeScript | Tip denetimli JavaScript | DTO uyumlu frontend arayüzleri |
| Unique constraint | Benzersizlik kısıtı | Müşteri numarası ve kimlik |
| UUID | Evrensel benzersiz tanımlayıcı | API işlem referansı ve depolama adı |
| Volume | Kalıcı veri alanı | `postgres_data`, `uploads_data` |
| Worker | Arka plan işçisi | `csv-import-` önekli executor iş parçacığı |
| XHR | XMLHttpRequest | Dosya yükleme ilerlemesi |

<a id="bolum-29"></a>

## Bölüm 29 — Hızlandırılmış mülakat çalışma planı

| Zaman | Önerilen sıra | Çıktı |
| --- | --- | --- |
| 30 dakika | 8 dk mimari + akış, 12 dk Batch/rollback/mükerrer, 5 dk Docker, 5 dk kritik soruları sesli anlat | HTTP 202, chunk, commit ve UNIQUE ayrımını tahtada çiz |
| 1 saat | İlk plan, sonra 15 dk sınıf ve anotasyon, 10 dk React/Docker, 5 dk risk | İki kaynak dosyayı açıp kodla cevap ver |
| 2 saat | 1 saatlik plan, 25 dk schema ve SQL, 20 dk test senaryoları, 15 dk demo | 2. chunk hatası ile iki eşzamanlı yüklemeyi açıklayabil |
| 4 saat | 2 saatlik plan, 45 dk Java sınıf kataloğu, 35 dk performans senaryoları, 25 dk prova, 15 dk düzeltme | Kısa sunumu ve zor soruları kod referansıyla tamamla |

### En kritik 25 soru ve kısa cevap

1. **202 neyi kanıtlar?** HTTP isteği kabul edildi. İşin terminal sonucu GET uçlarında.
2. **Neden Spring Batch?** Gruplama, transaction, job metadata, checkpoint ve okumayı düzenleyen bir çalışma modeli sunuyor.
3. **Reader ne yapıyor?** CSV'yi satır satır döndürüyor, EOF'ta null veriyor ve okunmuş kayıt konumunu Batch bağlamına yazıyor.
4. **Processor ne yapıyor?** Format hatası veya validasyon sonucu üretip geçerli alanları normalleştiriyor.
5. **Writer ne yapıyor?** Müşterileri toplu ekliyor, hataları yazıyor, sayaçları güncelliyor.
6. **Varsayılan chunk boyutu?** 1.000. Bu varsayılan, yapılandırılabilir bir başlangıç noktası.
7. **Chunk transaction neyi kapsar?** O gruptaki müşteri, hata, sayaç ve yönetilen checkpoint yazımları.
8. **İkinci chunk hata alırsa?** İkinci grup geri alınır. İlk grubun commit edilmiş verileri kalır.
9. **İki dosya aynı kimliği taşırsa?** PostgreSQL UNIQUE kısıtı en fazla bir yeni kayıt kabul eder.
10. **RETURNING niçin var?** Başarı sayısına girecek yeni müşteri eklemelerini tespit etmek için.
11. **`@StepScope` ne sağlar?** Job parametresi çözümleme ve adım yürütümüne bağlı nesne durumu.
12. **Bir milyon satır neden bütünüyle heap'e çıkmıyor?** Akış okuyucu ve sınırlı chunk; tek kayıt boyutu ve eşzamanlı iş sayısı ayrı sınırlar.
13. **Dosya kaç kez taranıyor?** Başlık ön kontrolü ve saklamadan sonra worker tarafında tam sayım ve tam Batch okuması.
14. **Job metadata neden ayrı?** Batch yürütüm bilgisi ile kullanıcıya sunulan iş kuralı durumu farklı amaç taşır.
15. **Job ne zaman kısmi başarılı?** Teknik çalışma tamamlanmış, sayaçlar dengeli, en az bir başarı ve hata/mükerrer var.
16. **Dosya ne zaman silinir?** Başarılı veya kısmi başarılı terminal DB commit'inden sonra silme denenir.
17. **Neden paralellik sınırlı?** İş, DB havuzu, disk, heap ve thread sayısı aynı kaynak bütçesini paylaşır.
18. **Varsayılan kabul kapasitesi ne?** Üç çalışan ve yirmi bekleyen iş. Kapanışlar ve yeni boşalan yerler sonucu değiştirir.
19. **Neden JPA + JdbcTemplate?** Basit okumada repository ve sayfalama, yazmada toplu SQL ve PostgreSQL sonuç kontrolü.
20. **Proxy ve self-invocation?** Varsayılan Spring proxy dış çağrıyı yakalar, nesnenin kendi iç çağrısı proxy'yi atlayabilir.
21. **Compose veritabanı adresi?** Container içinden `postgres:5432`. `localhost` içinde bulunulan sürecin ağ ortamıdır.
22. **8081:8080 ne demek?** Host bağlantı noktası 8081, container içi uygulama 8080.
23. **Başarılı import tekrarlanırsa?** Ayrı iş açılabilir, mevcut müşteri anahtarları nedeniyle yeni eklemeler mükerrer sayılır.
24. **Recovery neden eksik?** Checkpoint var, kalıcı kuyruk ve uygulama tarafından koordineli otomatik restart yok.
25. **Bir milyon satır için performans iddian ne?** Tasarım akış ve chunk kullanıyor. Uçtan uca süre ve bellek ölçülmeden rakam vermem.

### Deneme mülakatı

Aşağıdaki soruları kod açmadan cevapla. Her soruda sınır, davranış ve kanıta birer cümle ayır.

1. Bir yüklemenin neden 202 dönmesine rağmen işin daha sonra başarısız olabileceğini çiz.
2. 2. chunk'taki SQL exception'ında üç iş tablosunun durumunu açıkla.
3. Aynı kimlik, farklı müşteri numarası ve farklı dosya gelirse ne olur?
4. 8080 doluyken portu 8081'e alıp frontend'i nasıl bağlarsın?
5. Hazırlanan bir milyon satırlık dosyanın neden performans ölçümü olmadığını açıkla.
6. 10.000 adaylı chunk neden sorun olabilir?
7. Hangi koşullarda kullanıcıya görünen `PROCESSING` terminale geçmeyebilir?
8. React yükleme yüzdesi ile işleme yüzdesi hangi kaynaktan geliyor?

### Deneme cevap anahtarı

1. HTTP dosya kabulü → executor kuyruğu → worker → Batch. Hata, kabul sonrasındaki worker aşamasında oluşabilir.
2. İkinci gruptaki yeni müşteri ve hata satırları ile sayaç artışı geri alınır. İlk grup kalır. Son durum ayrı transaction'da yazılır.
3. `national_id` benzersizliği müşteri numarası farklı olsa da eklemeyi engeller. Başarı verilen INSERT'lerden yalnızca biri kalabilir.
4. Compose host portu için `APP_PORT=8081`. Vite hedefi `BACKEND_URL=http://localhost:8081`. Container içi uygulama portu değişmez.
5. Dosya üretimi ve uygulama içe aktarımı farklı işler. Aktarım için DB, JVM, I/O ve süre ayrıca ölçülmeli.
6. Çok satırlı SQL aday başına dokuz parametre bağlar. 10.000 aday 90.000 yer tutucu oluşturur.
7. Süreç zorla kapanır veya son DB durum geçişi başarısız olursa. Bellek içi iş kaydı ve otomatik toparlama ayrı sorunlardır.
8. Yükleme yüzdesi XHR ilerlemesinden. İşleme yüzdesi `processedRecords / totalRecords` üzerinden API cevabından.

Kendini değerlendirme ölçütü. Her cevaba bir gerçek dosya/metot, bir sınır ve bir doğrulanabilir çıktı bağlayabiliyorsan sunum sırasında ezbere ihtiyaç azalır.

## Kaynaklar

- Proje kaynakları proje köküne göre verilmiştir. Markdown bağlantıları proje dizininde yerel dosyalara gider.
- [Spring Batch 6.0: chunk modeli](https://docs.spring.io/spring-batch/reference/6.0/step/chunk-oriented-processing.html)
- [Spring Batch 6.0: step yapılandırması](https://docs.spring.io/spring-batch/reference/6.0/step/chunk-oriented-processing/configuring.html)
- [Spring Batch 6.0: sürüm değişiklikleri](https://docs.spring.io/spring-batch/reference/6.0/whatsnew.html)
- [Spring Framework: transaction proxy ve anotasyonlar](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)
- [PostgreSQL 18: INSERT ve ON CONFLICT](https://www.postgresql.org/docs/18/sql-insert.html)
- [PostgreSQL 18: transaction yalıtımı](https://www.postgresql.org/docs/18/transaction-iso.html)
- [PostgreSQL 18: bağlama parametreleri ve diğer sınırlar](https://www.postgresql.org/docs/18/limits.html)
- [Docker: PostgreSQL 18 imajı ve depolama](https://hub.docker.com/_/postgres)
- [Vite: sunucu proxy seçenekleri](https://vite.dev/config/server-options.html#server-proxy)
- [React: Effect yaşam döngüsü](https://react.dev/reference/react/useEffect)
- [Java 21: dil değişiklikleri](https://docs.oracle.com/en/java/javase/21/language/java-language-changes.html)
