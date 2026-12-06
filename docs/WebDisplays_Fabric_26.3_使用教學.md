# WebDisplays（Fabric 26.3 移植版）螢幕設定與操作教學

> 對應版本：`webdisplays-3.0.0-26.3.jar`（分支 `fabric-26.3`）
> 前置需求：Fabric Loader、fabric-api、**MCEF Modern**（沒有它螢幕不會出畫面）、Java 25

---

## 一、五分鐘快速上手

1. 用 8 個 Web Screen 方塊排出至少 **2 格寬 × 1 格高**（或 1×2）的平面。
2. **空手右鍵**其中一格 → 系統建立多格螢幕並跳出「Set URL」視窗。
3. 輸入網址（例如 `https://www.youtube.com`，或內建首頁 `mod://webdisplays/main.html`）→ **OK**。
4. 手持 **Screen Configurator（螢幕設定器）右鍵**螢幕 → 選旋轉角度與解析度。
5. 之後 **空手右鍵** = 在點擊的位置點擊網頁；**Shift + 右鍵** = 重新設定網址或關閉網頁。

---

## 二、螢幕方塊的擺放與合併規則

螢幕不是單一方塊，而是「多格合併成一面螢幕」，規則寫在 `Multiblock.check()`：

| 規則 | 說明 |
|---|---|
| 最小尺寸 | 至少 2×1 或 1×2；只放 1 格會顯示 *too small* |
| 形狀 | 必須是完整矩形，中間不能有洞 |
| 同一平面 | 只能往上下左右延伸，不能轉折 |
| 前後淨空 | 螢幕方塊的正面與背面各一格都不能再放螢幕（避免貼背、貼面） |
| 尺寸上限 | 預設 16×16 格（`max_width` / `max_height`） |
| 解析度上限 | 預設 1920×1080（`max_resolution_x` / `max_resolution_y`） |

擺好後第一次空手右鍵，系統會量測整個矩形、檢查合法性，通過才建立螢幕並跳出網址視窗；若擺錯會提示 *invalid* 並指出出錯的座標。

---

## 三、螢幕的三種右鍵操作

| 操作 | 結果 |
|---|---|
| **空手右鍵** | 在游標指到的像素位置「點擊」網頁（需有 INTERACT 權限） |
| **Shift + 空手右鍵** | 開啟 Set URL 視窗：改網址、**Shut down** 關閉網頁（需 CHANGE_URL 權限） |
| **手持 Screen Configurator 右鍵** | 開啟螢幕設定畫面 |

### 螢幕設定畫面（Screen Configurator）

目前移植版提供：

- **旋轉**：`0° / 90° / 180° / 270°`（內容轉向，不動方塊）
- **解析度**：幾個預設值按鈕（受 `max_resolution_x/y` 限制）
- **Auto Volume**：YouTube 影片自動音量（僅在客戶端設定開啟時有效）
- **Done**：關閉

> 原版的「好友清單 / 權限管理」介面在本次移植中尚未實作，因此螢幕目前僅擁有者能設定與互動。

### Set URL 視窗

- **URL**：可填 `https://...`、`http://...` 或模組內建頁面 `mod://webdisplays/...`
- **OK**：套用並載入
- **Shut down**：關閉網頁（螢幕變黑但方塊保留）
- **Cancel**：取消

---

## 四、鍵盤、遙控器與紅石控制器

這三種都是「周邊（peripheral）」，必須先用 **Linking Tool（連結工具）** 與螢幕配對。

### 連結步驟

1. 手持 Linking Tool **右鍵螢幕** → 提示 *Screen set! Now right click on the peripheral*，並顯示螢幕座標與面。
2. 再 **右鍵周邊方塊** → 提示 *Linked!*。
3. 想重來：Shift + 右鍵（或右鍵空氣）可重置連結（*Linker reset*）。
4. 右鍵未連結的周邊會提示 *This peripheral has not been linked yet.*

### 鍵盤（Keyboard）

- 放置時自動佔 **2 格寬**，面向你要操作的方向。
- 連結後 **右鍵鍵盤** → 開啟打字視窗，打字即時送到螢幕網頁；**ESC** 離開。
- 貓、豹貓走過鍵盤會亂打字（原版彩蛋）。
- 注意：打字內容以**明碼**送到伺服器，不要用它輸入密碼。

### 遙控器（Remote Controller）

- 連結後右鍵即可對螢幕送出操作（等同遠端滑鼠／鍵盤入口）。
- 適合把螢幕架高、放在牆上時使用。

### 紅石控制器（Redstone Controller）

- 連結後右鍵 → 設定兩個網址：
  - **Rising edge URL**：紅石訊號由 0→1 時載入的網址
  - **Falling edge URL**：紅石訊號由 1→0 時載入的網址
- 可拿來做「拉桿開關燈光頁面」「按鈕播放影片」這類互動。

### 伺服器方塊（Server / miniserv）

- 放置後右鍵 = 開啟 miniserv 主控台，可上傳檔案、列出檔案、複製檔案 URL、刪除檔案、查看配額。
- 檔案實際存在世界資料夾的 `wd_filehost/`，網址形式為 `http://<主機>:<miniserv_port>/<檔名>`。
- 需要伺服器端 `miniserv_port` 不為 0（預設 25566），且該埠要對外開放。

---

## 五、升級模組（Screen Upgrade）

手持升級物品 **右鍵螢幕** 即安裝（螢幕需有 MANAGE_UPGRADES 權限，通常就是擁有者）。

| 升級 | 效果 |
|---|---|
| **Laser Sensor（雷射感應器）** | 讓雷射筆的光點變成滑鼠：可移動、左／右／中鍵點擊網頁 |
| **Redstone Input Port** | 網頁可讀取紅石訊號（給網頁用） |
| **Redstone Output Port** | 網頁可輸出紅石訊號 |
| **GPS Module** | 提供網頁地理位置資訊 |

### 用雷射筆操作網頁

1. 螢幕裝上 **Laser Sensor**。
2. 手持 **Laser Pointer（雷射筆）**，按住右鍵射出光點，移動即可移動網頁游標。
3. 按 **R**（預設鍵，可在按鍵設定改）切換「雷射滑鼠」模式，之後左／右鍵就是點擊網頁。
4. 距離上限約 64 格。

---

## 六、minePad 平板

- **右鍵**：第一次使用會建立平板並載入首頁；之後右鍵開啟瀏覽畫面。
- **Shift + 右鍵**：設定這台平板的網址。
- 瀏覽中 **Shift + ESC** 關閉。
- minePad 2 由 8 個鑽石方塊 + 1 台 minePad 合成（原版梗：「NO REFUNDS!」）。

---

## 七、完整合成表

工作台配方（`P`=玻璃片、`B`=Backlight、其餘見表）：

| 物品 | 配方（由上到下三列） | 備註 |
|---|---|---|
| Stone Key ×9 | `石製壓力板` | 所有按鍵的原料 |
| Backlight | `PPP` / `GGG`（G=螢光石粉） | 螢幕原料 |
| **Web Screen ×8** | `PPP` / `RGB`（紅綠藍染料） / `BBB` | 一次 8 個 |
| Peripheral Base | 8 個橡木半磚 + 中心紅石火把 | 所有周邊的原料 |
| **Screen Configurator** | `T_T`（T=紅石火把） / `PDP`（D=鑽石） / `PPP` | 螢幕設定器 |
| **Linking Tool** | `R__` / `S__` / `EB_`（E=終界珍珠、B=石按鈕） | 連結工具 |
| Keyboard | 8 個 Stone Key + 中心 Peripheral Base | |
| Remote Controller | `_P_` / `BBB`（P=Peripheral Base） | |
| Redstone Controller | `RRR` / `RPR` / `BBB` | |
| Server | `P G`（G=綠色染料） | miniserv |
| Extension Card | `CTR` / `IGD`（比較器、紅石火把、中繼器、鐵、金、紅石） | 升級原料 |
| Blank Upgrade | `_Q_` / `QEQ` / `_Q_`（Q=石英、E=Extension Card） | 升級原料 |
| Laser Diode ×2 | `IGI` / `IRI` / `_A_`（A=金錠） | |
| Battery Cell | `RGR` / `RIR` / `RGR` | |
| Battery Pack | `BBB`（B=Battery Cell） | |
| **Laser Pointer** | `D` / `C` / `B`（D=雷射二極體、C=電池、B=橡木按鈕） | |
| minePad | `PPP` / `RGB` / `DCD`（D=鑽石、C=電池） | |
| minePad 2 | 8 個鑽石方塊 + 中心 minePad | |
| Laser Sensor | Blank Upgrade + Laser Diode | |
| Redstone Input Port | Blank Upgrade + 紅石 | |
| Redstone Output Port | Blank Upgrade + 紅石火把 | |
| GPS Module | Blank Upgrade + 終界之眼 | |

---

## 八、伺服器與設定檔

設定檔位置：`.minecraft/config/webdisplays_common.json`（伺服器端為 `config/webdisplays_common.json`）

```json
{
  "mini_server": {
    "miniserv_port": 25566,
    "miniserv_quota": 1920
  },
  "screen_options": {
    "max_resolution_x": 1920,
    "max_resolution_y": 1080,
    "max_width": 16,
    "max_height": 16
  },
  "browser_options": {
    "home_page": "mod://webdisplays/main.html"
  }
}
```

- `miniserv_port`：`0` 可停用檔案伺服器；多人伺服器要記得開防火牆／連接埠轉發。
- `miniserv_quota`：單位 KiB（1920 ≈ 1.9 MiB）。
- `max_width` / `max_height`：多格螢幕上限，放太大會被拒絕（*too big*）。
- `home_page`：所有螢幕與平板的預設首頁。

修改後重啟遊戲或伺服器生效。

---

## 九、常見問題

| 症狀 | 原因與處理 |
|---|---|
| 螢幕全黑、沒有載入 | 先確認 MCEF Modern 已安裝；再看 `logs/latest.log` 有無 MCEF／JCEF 錯誤；確認網址可連線 |
| 提示 *too small* | 至少要 2 格；1 格不能成螢幕 |
| 提示 *invalid* | 矩形中間有洞，或前後多放了螢幕 |
| 提示 *restrictions* | 你不是擁有者（此移植版尚無好友權限 UI） |
| 右鍵周邊沒反應 | 尚未用 Linking Tool 連結螢幕 |
| miniserv 打不開 | `miniserv_port` 為 0、埠未開放，或伺服器端未啟動 |
| 物品是紫黑格 | 舊版 jar 缺 `assets/webdisplays/items/*.json`，換成最新 jar 即可 |

---

## 十、此移植版的已知限制

- 好友清單／權限管理 GUI 未移植（只有擁有者能設定）。
- ComputerCraft／OpenComputers 周邊已移除。
- 雷射筆、minePad 的第一人稱手持模型未繪製（功能正常，只是手上看不到模型）。
- 鍵盤、紅石控制器、伺服器主控台為精簡版介面。
- 必須搭配 MCEF Modern；純伺服器端（無 MCEF）仍可運作，但客戶端螢幕不會出畫面。
