# Retail Project

Spring Boot 3 / Java 21 backend, React frontend və PostgreSQL verilənlər bazasından ibarət satış idarəetmə tətbiqi.

## Repo strukturu

| Qovluq | Nədir |
| :--- | :--- |
| `retail-backend/` | Spring Boot backend |
| `retail-frontend/` | React frontend (Nginx ilə servis olunur) |
| `scripts/` | Docker ilə işə salma skripti |
| `.github/workflows/` | Backend və frontend üçün CI/CD pipeline-ları |
| `swrms-api-v1/` | Əvvəlki SWRMS API prototipi (v1), sənədləri və [Contributors](swrms-api-v1/CONTRIBUTORS.md) siyahısı |

Video təqdimat: https://youtu.be/h_vYt9ejSrE

## PyCharm-da bir kliklə işə salmaq

Tələblər:

- Docker Desktop işlək vəziyyətdə olmalıdır.
- PyCharm-da **Shell Script** plagini aktiv olmalıdır (standart olaraq daxildir).

1. PyCharm-da məhz bu kök qovluğu açın: `retail_project`.
2. Yuxarıdakı Run siyahısından **Retail (Docker)** seçin.
3. **Run** düyməsini basın.

İlk start zamanı Docker image-ləri və Maven/npm paketləri yükləndiyi üçün bir neçə dəqiqə çəkə bilər. Sistem hazır olanda brauzer avtomatik `http://localhost:3000` ünvanında açılacaq. PyCharm-da prosesi dayandırdıqda konteynerlər də dayandırılır.

Giriş məlumatları:

- İstifadəçi: `admin`
- Şifrə: `admin123`

## Demo məlumatlar

Lokal Docker-də baza boş olanda backend avtomatik demo məlumatlar əlavə edir: 3 filial, 6 işçi, 24 məhsul,
5 şirkət, 11 müştəri, ~40 satış (nağd, nisyə, beh, qaytarma), mal alışları, transferlər və kassa əməliyyatları.
Tarixlər son 30 günə paylanır ki, hesabatlar və tarixçələr dolu görünsün.

| İstifadəçi | Şifrə | Rol | Filial |
| :--- | :--- | :--- | :--- |
| `admin` | `admin123` | ADMIN | Baş Ofis / Anbar |
| `menecer` | `demo123` | MANAGER | Baş Ofis / Anbar |
| `satici1`, `satici2` | `demo123` | SELLER | Baş Ofis / Anbar |
| `mudur` | `demo123` | MUDUR | Yasamal Filialı |
| `satici3` | `demo123` | SELLER | Yasamal Filialı |
| `satici4` | `demo123` | SELLER | Nərimanov Filialı |

- Söndürmək üçün `.env`-də `DEMO_DATA=false` yazın.
- Demo məlumatları sıfırdan yaratmaq üçün bazanı silib yenidən işə salın (bütün məlumatlar silinir): `docker compose down -v`
- Serverdə (deploy) bu funksiya default olaraq sönülüdür.

## Mühit dəyişənləri (`.env`)

DB şifrəsi və `JWT_SECRET` kodda saxlanılmır, kök qovluqdakı `.env` faylından oxunur. Bu fayl git-ə düşmür.
`scripts/run-docker.sh` `.env` yoxdursa onu `.env.example`-dan avtomatik yaradır (təsadüfi `JWT_SECRET` ilə).
Əl ilə yaratmaq üçün:

```bash
cp .env.example .env
```

## Terminaldan Docker ilə işə salmaq

Avtomatik brauzer açılması və logların izlənməsi:

```bash
./scripts/run-docker.sh
```

Arxa planda əl ilə işə salmaq:

```bash
docker compose up --build -d
```

Dayandırmaq:

```bash
docker compose down
```

Verilənlər bazasını da tam təmizləmək lazım olarsa (bütün məlumatları silir):

```bash
docker compose down -v
```

## Ünvanlar

- Frontend: http://localhost:3000
- Backend API: http://localhost:8080/api
- Backend health: http://localhost:8080/actuator/health
- PostgreSQL: `localhost:5439` (`retail_db`, istifadəçi/şifrə: `postgres`)

PostgreSQL məlumatları `retail_postgres_data` Docker volume-da saxlanır və adi restart zamanı itmir.

## Lokal development

Yalnız verilənlər bazasını Docker-da başladın:

```bash
docker compose up -d database
```

Backend:

```bash
cd retail-backend
./mvnw spring-boot:run
```

Frontend (başqa terminalda):

```bash
cd retail-frontend
npm ci
npm start
```

Frontend-in lokal `.env` faylı API-ni `http://localhost:8080/api` ünvanına yönəldir.

## CI/CD pipeline-ları

`.github/workflows/` qovluğunda iki pipeline var. Hər biri `main` branch-ına push olunanda (məsələn PR merge ediləndə) yalnız öz qovluğu dəyişibsə işə düşür; GitHub-un **Actions** bölməsindən əl ilə də başlatmaq olar.

- `backend-pipeline.yml`: `retail-backend/` dəyişəndə backend image-ını build edib Docker Hub-a yükləyir və serverdə backend-i yeniləyir.
- `frontend-pipeline.yml`: `retail-frontend/` dəyişəndə eyni işi frontend üçün görür.

İşləməsi üçün repo-nun **Settings → Secrets and variables → Actions** bölməsində bu secret-lər olmalıdır:
`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `HOST`, `USERNAME`, `PASSWORD`.
Image adları `DOCKER_USERNAME/retail-backend:latest` və `DOCKER_USERNAME/retail-frontend:latest` olur; serverdəki `/root/docker-compose.yml` bu adlardan istifadə etməlidir.
