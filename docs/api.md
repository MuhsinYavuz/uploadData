# Dataflow API

Varsayılan backend adresi `http://localhost:8080`. Docker Compose'ta `APP_PORT` değiştirilmişse örneklerde o portu kullanın. JSON yanıtları UTF-8, indirme yanıtları UTF-8 BOM'lu CSV biçimindedir.

Aşağıdaki örneklerdeki işlem kimliği temsili. Kendi yüklemenizin döndürdüğü `jobId` değerini kullanın.

```bash
BASE=http://localhost:8080
JOB=614ae0f7-4028-4d71-b54b-7ce51a261021
```

| Yöntem | Yol | Sonuç |
| --- | --- | --- |
| POST | `/api/imports` | `202` İş referansı |
| GET | `/api/imports` | `200` Sayfalı işlem geçmişi |
| GET | `/api/imports/{jobId}` | `200` İşlem durumu ve sayaçlar |
| GET | `/api/imports/{jobId}/summary` | `200` İşlem özeti |
| GET | `/api/imports/{jobId}/customers` | `200` İş bazında müşteri listesi |
| GET | `/api/imports/{jobId}/errors` | `200` İş bazında hata listesi |
| GET | `/api/imports/{jobId}/customers/export` | `200` Müşteri CSV'si |
| GET | `/api/imports/{jobId}/errors/export` | `200` Hata CSV'si |
| GET | `/api/customers` | `200` Tüm aktarımların müşteri listesi |
| GET | `/actuator/health` | Sağlık durumu |

## CSV yükleme

`POST /api/imports`, `multipart/form-data` içinde `file` alanı bekler. Dosya uzantısı `.csv` olmalı ve UTF-8 CSV aşağıdaki sütunları aynı sırayla içermelidir. İlk satır başlıktır.

```csv
Customer ID,First Name,Last Name,National ID,Email,Phone,Birth Date,Created Date
DEMO-0000001,Onur,Arslan,97000000130,onur.arslan.1@demo.test,+17025550144,1974-05-01,2025-07-26T03:07:04Z
```

`Birth Date` için `yyyy-MM-dd`, `Created Date` için ISO-8601 zaman damgası kullanılır. Telefon doğrulandığında E.164 biçimine dönüştürülür.

Dosya başına üst sınır 256 MB, multipart istek sınırı 260 MB'dir. Ayırıcı virgüldür. UTF-8 BOM kabul edilir.

```bash
curl -i -F 'file=@examples/customers-10000.csv;type=text/csv' "$BASE/api/imports"
```

`202 Accepted`, dosya ve başlık kontrollerinden geçen yüklemenin alındığını gösterir. Eksik, sırası değişmiş veya virgülle ayrılmamış başlıklar `400 Bad Request` ile reddedilir. Bu durumda işlem kaydı oluşturulmaz. Veri satırları arka planda okunup doğrulanır. Asıl sonuç durum ve özet uçlarından alınır.

```json
{
  "jobId": "614ae0f7-4028-4d71-b54b-7ce51a261021",
  "fileName": "customers-10000.csv",
  "fileSize": 1104434,
  "status": "PENDING",
  "uploadedAt": "2026-01-15T10:00:00Z"
}
```

## İşlem geçmişi

`GET /api/imports?page=0&size=20`, en yeni yüklemeler önce gelecek şekilde işlem kayıtlarını döndürür. Sayfalar sıfırdan başlar ve boyut 1–200 aralığına çekilir. Müşteri ve hata listeleri de aynı sayfalama yapısını kullanır.

Tüm liste uçlarında varsayılan `page=0` ve `size=20` kullanılır. Negatif sayfa sıfıra çekilir. Geçmiş ekranındaki dosya adı, durum ve tarih filtreleri arayüzde uygulanır. Bu uç `page` ve `size` parametrelerini destekler.

```bash
curl "$BASE/api/imports?page=0&size=20"
```

`200 OK`

```json
{
  "content": [
    {
      "jobId": "614ae0f7-4028-4d71-b54b-7ce51a261021",
      "fileName": "customers-10000.csv",
      "fileSize": 1104434,
      "status": "PENDING",
      "totalRecords": null,
      "processedRecords": 0,
      "successRecords": 0,
      "errorRecords": 0,
      "duplicateRecords": 0,
      "progressPercentage": null,
      "uploadedAt": "2026-01-15T10:00:00Z",
      "startedAt": null,
      "completedAt": null,
      "failureReason": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

## İşlem ayrıntısı

`GET /api/imports/{jobId}`

```bash
curl "$BASE/api/imports/$JOB"
```

`200 OK`

```json
{
  "jobId": "614ae0f7-4028-4d71-b54b-7ce51a261021",
  "fileName": "customers-10000.csv",
  "fileSize": 1104434,
  "status": "PARTIALLY_COMPLETED",
  "totalRecords": 10000,
  "processedRecords": 10000,
  "successRecords": 9000,
  "errorRecords": 500,
  "duplicateRecords": 500,
  "progressPercentage": 100.0,
  "uploadedAt": "2026-01-15T10:00:00Z",
  "startedAt": "2026-01-15T10:00:01Z",
  "completedAt": "2026-01-15T10:00:04Z",
  "failureReason": null
}
```

| Durum | Anlamı |
| --- | --- |
| `PENDING` | İş worker tarafından alınmayı bekliyor. |
| `PROCESSING` | Dosya sayılıyor veya kayıtlar işleniyor. |
| `COMPLETED` | İş bitti, tüm kayıtlar kabul edildi. |
| `PARTIALLY_COMPLETED` | İş bitti, en az bir kayıt kabul edildi. Geçersiz veya mükerrer kayıt da var. |
| `FAILED` | İş başlatılamadı, işleme hatası oluştu, kayıt sayıları uyuşmadı veya hiçbir kayıt kabul edilmedi. Daha önce commit edilen kayıtlar erişilebilir. |

İş aktifken bu uç düzenli aralıklarla sorgulanabilir. Toplam kayıt bilinmiyorsa `totalRecords` ve `progressPercentage` boş olabilir. İşlenen kayıt sayısı başarılı, hatalı ve mükerrer kayıtların toplamıdır. Hatalı ve mükerrer sayaçları ayrı tutulur.

## Aktarılan müşteriler

`GET /api/imports/{jobId}/customers?page=0&size=1`

```bash
curl "$BASE/api/imports/$JOB/customers?page=0&size=1"
```

`200 OK`

```json
{
  "content": [
    {
      "customerId": "DEMO-0000001",
      "firstName": "Onur",
      "lastName": "Arslan",
      "nationalId": "97000000130",
      "email": "onur.arslan.1@demo.test",
      "phone": "+17025550144",
      "birthDate": "1974-05-01",
      "createdDate": "2025-07-26T03:07:04Z",
      "importedAt": "2026-01-15T10:00:02Z"
    }
  ],
  "page": 0,
  "size": 1,
  "totalElements": 9000,
  "totalPages": 9000,
  "first": true,
  "last": false
}
```

## Tüm müşteriler

`GET /api/customers?page=0&size=20` tüm aktarımlardan kaydedilen müşterileri en son eklenenler önce gelecek şekilde listeler. `200 OK` yanıtı yukarıdaki müşteri sayfasıyla aynı yapıyı kullanır.

```bash
curl "$BASE/api/customers?page=0&size=20"
```

## Hatalı ve mükerrer satırlar

`GET /api/imports/{jobId}/errors?page=0&size=1`, satır numarasına göre artan sıralanır. İlk veri satırının numarası 2'dir. Hata tipleri `INVALID_FORMAT`, `VALIDATION_ERROR` ve `DUPLICATE_CUSTOMER` olarak döner. Kaynak satırın ham içeriği saklanmadığından `rawData` alanı boş gelir.

```bash
curl "$BASE/api/imports/$JOB/errors?page=0&size=1"
```

`200 OK`

```json
{
  "content": [
    {
      "rowNumber": 20,
      "customerId": "DEMO-0000018",
      "errorType": "DUPLICATE_CUSTOMER",
      "errorMessage": "Duplicate Customer ID or National ID.",
      "rawData": null,
      "createdAt": "2026-01-15T10:00:02Z"
    }
  ],
  "page": 0,
  "size": 1,
  "totalElements": 1000,
  "totalPages": 1000,
  "first": true,
  "last": false
}
```

## İşlem özeti

`GET /api/imports/{jobId}/summary`. Başarı oranı, başarı sayısının commit edilen işlenmiş kayıt sayısına oranıdır. Toplam bilinmeden ilerleme yüzdesi, hiç satır işlenmeden başarı oranı `null` olabilir.

`progressPercentage` ve `successRate` yüzde değerleridir. `durationMillis` işin başladığı andan bitişe, aktif işte ise sorgu anına kadar geçen süreyi milisaniye olarak verir.

```bash
curl "$BASE/api/imports/$JOB/summary"
```

`200 OK`

```json
{
  "jobId": "614ae0f7-4028-4d71-b54b-7ce51a261021",
  "status": "PARTIALLY_COMPLETED",
  "totalRecords": 10000,
  "processedRecords": 10000,
  "successRecords": 9000,
  "errorRecords": 500,
  "duplicateRecords": 500,
  "progressPercentage": 100.0,
  "successRate": 90.0,
  "durationMillis": 3000
}
```

## Müşterileri CSV olarak indir

`GET /api/imports/{jobId}/customers/export`. `200 OK` yanıtı `Content-Type: text/csv;charset=UTF-8` ve `Content-Disposition: attachment; filename="customers-{jobId}.csv"` başlıklarını içerir.

```bash
curl --fail "$BASE/api/imports/$JOB/customers/export" --output customers.csv
```

Yanıtın ilk iki satırı

```csv
Customer ID,First Name,Last Name,National ID,Email,Phone,Birth Date,Created Date
DEMO-0000001,Onur,Arslan,97000000130,onur.arslan.1@demo.test,'+17025550144,1974-05-01,2025-07-26 03:07:04+00
```

Telefonun başındaki tek tırnak CSV formül korumasından gelir. Dışa aktarılan dosyayı tekrar yüklemek için telefon ve zaman damgası alanlarını yükleme biçimine dönüştürün.

## Hataları CSV olarak indir

`GET /api/imports/{jobId}/errors/export`. `200 OK` yanıtı `Content-Type: text/csv;charset=UTF-8` ve `Content-Disposition: attachment; filename="errors-{jobId}.csv"` başlıklarını içerir.

```bash
curl --fail "$BASE/api/imports/$JOB/errors/export" --output errors.csv
```

Yanıtın ilk iki satırı

```csv
Row Number,Customer ID,Error Type,Error Message,Created At
20,DEMO-0000018,DUPLICATE_CUSTOMER,Duplicate Customer ID or National ID.,2026-01-15 10:00:02+00
```

## Sağlık kontrolü

`GET /actuator/health`

```bash
curl "$BASE/actuator/health"
```

`200 OK` örneği

```json
{"status":"UP"}
```

## Hata yanıtları

| HTTP | Koşul |
| --- | --- |
| `400 Bad Request` | Geçersiz UUID, sayıya dönüştürülemeyen sayfa parametresi, eksik dosya alanı veya dosya doğrulama hatası |
| `404 Not Found` | İş referansı bulunamadı |
| `413 Payload Too Large` | Multipart boyut sınırı aşıldı |
| `500 Internal Server Error` | Dosya depolama hatası veya beklenmeyen servis hatası |

```bash
curl -i "$BASE/api/imports/invalid-uuid"
```

`400 Bad Request`

```json
{
  "timestamp": "2026-01-15T10:01:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Invalid request parameter.",
  "path": "/api/imports/invalid-uuid"
}
```
