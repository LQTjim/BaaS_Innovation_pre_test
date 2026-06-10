# Design Notes

## 架構

專案採用簡單分層：

```text
controller -> service -> repository -> database
dto        -> API request / response
entity     -> JPA persistence model
model      -> internal value object / query criteria
config     -> Security / OpenAPI
exception  -> API error handling
ratelimit  -> in-memory API rate limit
```

目前專案規模較小，所以採用 layer-based package，方便快速瀏覽所有 controller、service、repository。若專案變大，會改成 domain / feature-based package，例如 `auth`、`product`、`order`、`audit`，再於各 domain 內部拆 `controller`、`service`、`repository`、`entity`、`dto`，降低不同業務模組互相干擾。

## ER Diagram

```mermaid
erDiagram
    roles ||--o{ app_users : has
    app_users ||--o{ orders : places
    orders ||--|{ order_items : contains
    products ||--o{ order_items : ordered_as

    roles {
        bigint id PK
        varchar code UK
        timestamptz created_at
    }

    app_users {
        bigint id PK
        varchar username UK
        varchar password_hash
        bigint role_id FK
        boolean enabled
        timestamptz created_at
        timestamptz updated_at
    }

    products {
        bigint id PK
        varchar name
        text description
        numeric price
        integer stock_quantity
        boolean deleted
        timestamptz deleted_at
        timestamptz created_at
        timestamptz updated_at
    }

    orders {
        bigint id PK
        bigint user_id FK
        varchar status
        numeric total_amount
        timestamptz created_at
        timestamptz updated_at
    }

    order_items {
        bigint id PK
        bigint order_id FK
        bigint product_id FK
        varchar product_name
        numeric unit_price
        integer quantity
        numeric subtotal
    }

    product_audit_logs {
        bigint id PK
        bigint product_id
        varchar actor_username
        varchar action
        jsonb changes
        timestamptz created_at
    }
```

`roles` 拉出來方便未來可能擴張
`product_audit_logs.product_id` 不設 FK，避免商品未來若被硬刪時歷史稽核紀錄被破壞。

## 主要設計取捨

- 認證使用 JWT stateless access token，密碼只存 BCrypt hash。
  JWT secret 目前直接寫在設定檔，是為了面試題與本機一鍵啟動簡化；正式環境應改由環境變數、Docker secret 或 Secret Manager 注入。
- 商品刪除使用 soft delete，保留 `deleted` 與 `deleted_at` 不然真刪除會導致其他關聯表會很難處理 例如order_items.product_id 目前有 FK 到 products，硬刪會被 FK 擋住或需要改 cascade/nullable/remove FK 且不能因為product消失導致訂單查不到
- 下單使用 transaction 內 `SELECT ... FOR UPDATE` 依 product id 排序鎖定商品，再批次扣庫存，避免併發下庫存變負數。
  不用樂觀鎖是因為當其中一個商品成為熱點 很容易一直回滾重試， 悲觀鎖等待可能比較好可是還是有pooling被打爆的風險
- 商品搜尋支援 keyword、價格區間、庫存篩選與排序；keyword 使用 PostgreSQL `pg_trgm` GIN index
  流量拉高的話還是要改用Elasticsearch
- 商品列表限制 `size <= 100` 與 deep page，避免一次查太多資料 還有參考了露天和蝦皮他們的操作
  限制頁碼範圍 避免深分頁 offset 太多導致性能緩慢
- Audit log 記錄成功的 admin 商品寫入操作，與原商品操作同 transaction 任一個失敗則全部rollback
  (如果不保證audit log成功的話 可以改用 PROPAGATION_REQUIRES_NEW。)
  如果考慮audit log 未來會長很多 要enhance Elasticsearch 改善搜索的話
  會考慮把原表擴張幾個column(通常可能一開始就會先塞幾個column) 然後轉 成outbox 模式 worker/cron job 去掃product_audit_logs 把這個當成狀態機 去
  去紀錄是否 記錄到Elasticsearch 還有retry count之類的。
- Rate limit 使用單機 in-memory Token Bucket + Caffeine；正式多 instance 可改 Redis 或 API Gateway。
  不用Fixed Window Counter 因為會有 邊界問題 比如 實際 1 秒內可能打200 次
  例如 10:00:59 打 100 次 10:01:00 又打 100 次
  Sliding Window Log 因為要記住timestamp 假設記住100個 timestamp 那就是根據原本ip/user group \* 10
  Sliding Window Counter 只是估算，不是完全精準
  Concurrent Limit 是限制同時間多少人訪問 可以疊加上去 但是複雜度會上升
  Leaky Bucket 適合下游服務防止灌爆 但是上游會卡在那 或者直接快速失敗出去

## 重要 Index

- `products(deleted, id DESC)`：商品列表過濾 soft delete。
- `LOWER(products.name) gin_trgm_ops WHERE deleted = false`：商品名稱模糊搜尋 為了對應原本%在最前面可能會破壞index這件事
- `products(created_at DESC, id DESC) WHERE deleted = false`：id DESC 作為次排序鍵，確保當 created_at 相同時排序結果穩定
- `products(price ASC, id ASC) WHERE deleted = false`：價格排序與價格區間查詢。用id 保證 price 穩定
- `orders(user_id, created_at DESC)`：使用者訂單查詢預留
- `product_audit_logs(product_id, created_at DESC, id DESC)`：依商品查 audit log
- `product_audit_logs(action, created_at DESC, id DESC)`：依操作類型查 audit log

## 100 倍流量時的瓶頸

- In-memory rate limit 無法跨 instance，需要 Redis 去做存取
- 熱門商品下單會卡在同一列 row lock 可能會需要redis 做一個快速失敗預判 不要讓無效庫存有機會進到DB才判斷 但是複雜度會上升 會有雙寫不一致問題
  DB 仍是最終一致來源
- 雖然目前有 size / deep page / capped count 限制，避免無上限 offset 與全表 count，
  但當 keyword 很短、命中大量資料，或排序條件無法完全吃到同一組 index 時，
  PostgreSQL 仍可能需要掃描較多資料。若流量與商品量再放大，可改 cursor pagination(可是會丟失頁碼分頁機制)、
  搜尋服務，或針對熱門查詢做快取 或者使用Elasticsearch 輔助查詢。

## 測試策略

測試主要不是追求把每個 getter/setter 或單純欄位 mapping 都測一遍，而是保護比較容易出錯的邊界與交易行為。像是登入錯誤、JWT 過期、角色權限、分頁上限、deep page、價格小數位、庫存上下限、重複商品 id、soft delete 後不可查詢等，這些都屬於 API 對外契約或限制條件，所以用 integration test 保護。

DB 相關測試使用 Testcontainers PostgreSQL，不依賴手動啟動的本機資料庫。這樣可以同時驗證 Flyway migration、Hibernate schema validate、PostgreSQL constraint。

下單的 concurrent test 是用來驗證避免超賣：測試建立一個庫存為 5 的商品，然後同時送出 10 個各買 1 件的訂單。預期只有 5 筆成功、5 筆回 `409 INSUFFICIENT_STOCK`，最後資料庫庫存為 0，且訂單數只增加 5 筆。確認 `SELECT ... FOR UPDATE` 加上同 transaction 內批次扣庫存，可以在併發下維持庫存不會變成負數。

另外也有測試「多商品下單其中一個商品庫存不足」時，所有商品庫存都不應被扣減、訂單也不應建立。這是為了保護交易一致性，避免部分扣庫存成功但訂單建立失敗或只有一部分商品被扣的狀況。

## Benchmark Test

`ProductSearchBenchmarkTest` 是手動啟動的 benchmark，不放在一般 `./mvnw test` 流程內，避免每次測試都產生大量資料。它會用 Testcontainers 建立 PostgreSQL，透過 `generate_series` 建立一百萬個商品資料，再測幾種 keyword 搜尋情境並印出 `EXPLAIN ANALYZE`。主要用途是確認 pg_trgm / index 設計在大量資料下是否真的有吃到 query plan，而不是只靠小資料測試判斷搜尋功能正確。也會輸出 API 呼叫耗時。

## AI 使用聲明

本專案有使用 AI(主要codex 5.5 高 , review claude Sonnet 4.6) 協助規劃、程式碼 review 與文件草稿。所有功能皆透過測試、Docker 啟動、Flyway migration、Testcontainers integration tests 與手動 API 驗證確認。
