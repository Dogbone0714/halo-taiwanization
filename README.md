# Halo 台灣在地化外掛

讓 [Halo](https://www.halo.run) 部落格全面使用**台灣正體中文與台灣用語**的外掛。

多數 Halo 佈景主題與外掛由對岸開發者製作，前台常出現「阅读全文」「标签」「博客」「视频」等簡體字與大陸用語。
本外掛會在頁面送出前自動轉換，讀者看到的是「閱讀全文」「標籤」「部落格」「影片」。

## 功能

### 繁體轉換
- **簡體 → 台灣正體**，並套用 **台灣用語**（軟件→軟體、視頻→影片、網絡→網路、鼠標→滑鼠、服務器→伺服器、默認→預設、博主→部落客、點贊→按讚、土豆→馬鈴薯、菠蘿→鳳梨⋯⋯）
- 採用 [OpenCC](https://github.com/BYVoid/OpenCC) 詞庫（約 5 萬筆詞彙，以最長詞優先比對），另補充一份台灣生活與網路用語詞庫
- **兩種範圍**
  - 整個網頁：標題、選單、側邊欄、文章、`alt`/`title` 屬性、`<meta>` 描述、JSON-LD、RSS／Atom 訂閱
  - 只轉換文章與獨立頁面內文
- **不誤改繁體原文**：只轉換含有簡體字的文字，所以「干擾」不會變成「幹擾」，您自己寫的「數據」「對象」也不會被改掉
- **不動到程式碼**：`<pre>`、`<code>`、`<script>`、`<style>`、網址、HTML 結構都保持原樣
- **自訂詞庫**：自己加替換規則（例如 `地鐵=捷運`），或列出不要轉換的詞

### 排版
- **直角引號**：中文內容的 “ ” ‘ ’ 改為「 」『 』
- **盤古之白**：中英文、數字之間自動加空白
- **繁體中文字型**：黑體（思源黑體／蘋方／微軟正黑體）或明體（思源宋體／新細明體），可選擇從 Google Fonts 載入

### 在地化
- `<html lang="zh-Hant-TW">`、`og:locale=zh_TW`、`content-language: zh-TW`，讓搜尋引擎正確辨識台灣讀者
- **民國紀年**：將 `<time>` 中的日期顯示為「民國115年12月2日」或「115/12/02」

## 安裝

需求：Halo **2.20 以上**（已驗證 2.20、2.27 與 2.28.1）。

1. 到 [Releases](https://github.com/dogbone0714/halo-taiwanization/releases) 下載 `plugin-taiwanization-x.y.z.jar`（或自行建置，見下方）
2. Halo 後台 →「外掛」→「安裝」→ 上傳 jar
3. 啟用後點「設定」調整選項

> 後台介面語言：Halo 後台本身已內建正體中文，請到右上角個人選單 →「語言」切換為「繁體中文」。

## 使用技巧

| 需求 | 做法 |
|---|---|
| 某段內容不要轉換 | 在元素加上 `class="no-convert"` 或 `translate="no"` |
| 檢視轉換前的原始頁面 | 網址加上 `?tw=off` |
| 某個詞轉錯了 | 設定 →「自訂詞庫」→ 加入「不轉換的詞」或「自訂替換詞彙」 |
| 轉貼港澳／大陸繁體文章 | 開啟「原文已是繁體時也套用台灣用語」 |
| 任何元素都要民國紀年 | 加上 `data-roc-date` 屬性 |

### 目前限制
- 留言區由 Halo 留言元件在瀏覽器端透過 API 載入，不在轉換範圍內。
- 由 JavaScript 動態產生的文字（例如搜尋彈窗）不會被轉換。

### 關於「簡繁同形」的詞
像「博客」這種每個字在簡繁體都一樣的詞，外掛無法判斷它是不是簡體文字，預設會保留原樣。
若您的佈景主題有這類用語，可以：

- 在「自訂替換詞彙」加入 `博客=部落格`（自訂詞彙一律生效），或
- 開啟「原文已是繁體時也套用台灣用語」（會套用到全站，請先確認效果）

## MCP 工具（讓 Claude 等 AI 呼叫）

搭配 Halo 官方 [MCP Server](https://github.com/halo-dev/plugin-mcp-server) 外掛 1.3.0 以上（Halo 2.28 已內建），本外掛會自動提供以下工具。未安裝或停用 MCP Server 時，其他功能不受影響。

| 對外工具名稱 | 用途 | 類型 |
| --- | --- | --- |
| `taiwanization__convert_text` | 依外掛設定將文字或 HTML 轉為台灣正體與台灣用語（不會儲存） | 唯讀 |
| `taiwanization__get_settings` | 查詢目前設定、自訂詞彙與保護詞 | 唯讀 |

`convert_text` 可用 `phrasesOnTraditional: true` 單次套用台灣用語到繁體原文（例如「博客」→「部落格」），不影響全站設定。

設定方式：Halo 後台 → **工具 → MCP 服務** → 編輯存取金鑰，勾選上面的工具並儲存。新工具**不會**自動加入既有金鑰（允許全部工具的金鑰除外）。

同一把金鑰勾選的工具都在同一個 MCP 端點上，AI 可以把多個外掛的工具串起來用，例如：

> 「把這篇文章的原文改成台灣用語。」→ 內建的 `halo_get_post` → `convert_text` → `halo_update_post`

## 自行建置

需求：JDK 21。

```bash
./gradlew build
```

產出的外掛位於 `build/libs/plugin-taiwanization-<版本>.jar`。

## 專案結構

```
src/main/java/run/halo/taiwanization/
├── converter/   轉換引擎（OpenCC 演算法、詞典、排版）
├── html/        HTML／XML 掃描器（只轉換文字節點與可見屬性）
├── web/         整頁轉換（AdditionalWebFilter）
├── content/     文章／頁面內文轉換（ReactivePostContentHandler 等）
├── head/        <head> 注入：語系、字型、民國紀年
├── mcp/         MCP 工具
└── setting/     設定讀取
src/main/resources/
├── dict/        OpenCC 詞庫與台灣用語補充詞庫（TWPhrasesExtra.txt）
└── extensions/  設定表單與擴充點宣告
```

補充台灣用語：編輯 `src/main/resources/dict/TWPhrasesExtra.txt`，格式為 `大陸用語（繁體字形）<Tab>台灣用語`，歡迎發 PR。

## 授權

Apache License 2.0。內附 OpenCC 詞庫同為 Apache License 2.0，詳見 [NOTICE](NOTICE)。
