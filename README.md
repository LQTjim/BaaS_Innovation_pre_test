# BaaS Innovation Pre-test

## 一鍵啟動

啟動 Spring Boot + PostgreSQL：

```bash
./scripts/start-full.sh
```

這個 `.sh` 是在 macOS 開發環境建立的啟動腳本。Windows 如果沒有 WSL / Git Bash，可能無法直接執行。

如果腳本跑不起來，請直接用 Docker Compose 啟動：

```bash
docker compose -f compose.full.yaml up --build
```

啟動後可開：

```text
Swagger UI: http://localhost:8080/swagger-ui.html
Health:     http://localhost:8080/api/health
```

測試帳號：

```text
ADMIN: admin / test1234
USER:  user  / test1234
```

查看 Docker log：

```bash
docker compose -f compose.full.yaml logs -f app postgres
```

停止：

```bash
docker compose -f compose.full.yaml down
```

停止並清掉資料庫 volume：

```bash
docker compose -f compose.full.yaml down -v
```

如果 `localhost:8080` 被佔用，`./scripts/start-full.sh` 會用中文列出佔用的 PID。請先停止該進程，或先執行：

```bash
docker compose -f compose.full.yaml down
```

## 開發模式

只啟動 PostgreSQL，Spring Boot 在本機跑：

```bash
docker compose up -d postgres
./mvnw spring-boot:run
```

開發模式的 PostgreSQL 會暴露在本機：

```text
localhost:5432
database: baas_pretest
user:     baas_user
password: baas_password
```

停止開發用 PostgreSQL：

```bash
docker compose down
```

## 測試

跑完整測試：

```bash
./mvnw test
```

DB integration tests 使用 Testcontainers，測試時會自動啟動 PostgreSQL container。

手動跑商品搜尋 benchmark：

```bash
./mvnw -Dtest=ProductSearchBenchmarkTest -Dbenchmark=true test
```
