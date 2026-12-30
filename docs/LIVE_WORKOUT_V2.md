# 運動中畫面 v2 規格（Live Workout v2）

狀態：**草案，待 Sol review**。對應 `docs/PLAN.md` Gate 3 的 Screen 4（運動中）與
Screen 5（換段倒數），另加暫停狀態。Screen 6（個人化／手動覆寫）不在本規格範圍。

## 1. 為什麼要改

現行運動中畫面（`LiveWorkoutActiveContent`）的問題：

- 強度規劃看不到：畫面只列出目前區塊名稱與目標數字，沒有整段課程的強度曲線。
- 數值太小、中間大片空白，跑步中一眼讀不到「現在該多用力、多久後要換」。
- 按鈕偏小，跑步中不好按。
- 換段只有一個 `COUNTDOWN` 數字，沒有事前提醒與前後對比。

v2 的原則：**強度規劃放在最顯眼的位置**，大數字、大按鈕，換段前明確預告。

## 2. 參考稿

- Stitch 專案：「Echelon Console — Live Workout Intensity Guidance」
  （ID `13905888289625919214`，私人專案）。
- 參考圖（1280×800）：
  - [1-running.png](live-workout-v2/1-running.png)：運動中
  - [2-change-countdown.png](live-workout-v2/2-change-countdown.png)：換段前倒數
  - [3-paused.png](live-workout-v2/3-paused.png)：暫停
- 視覺方向參考客戶的 Studio HIIT 畫面：**實心色塊**，不用外框。
- 參考稿是方向，不是像素規格。**本文件與參考圖衝突時，以本文件為準**
  （差異列在第 9 節）。

## 3. 版面（1280×800dp 橫向，density 160）

運動中為**全螢幕模式**：不顯示左側導覽列，避免跑步中誤觸切頁。

```text
┌──────────────────────────── 標頭 48dp ─────────────────────────────┐
├──────────┬──────────────────────────────────────────┬──────────┤
│ 坡度階梯 │ 強度規劃（最大元素，約 340dp 高）          │ 速度階梯 │
│ 230dp    ├──────────────────────────────────────────┤ 230dp    │
│          │ 倒數／下一段卡片（約 150dp）              │          │
│          ├──────────────────────────────────────────┤          │
│          │ 數據列（4 格，約 76dp）                   │          │
├──────────┴──────────────────────────────────────────┴──────────┤
│ 動作列 92dp：Skip Segment │ Pause / Resume │ End                  │
└──────────────────────────────────────────────────────────────────┘
```

- 外距 20dp，區塊間距 12–14dp，沿用 `DESIGN.md` 的 4dp 基準。
- 寬度小於 960dp 時：左右階梯收成中欄上方的一列（只顯示目標值與 −／+），
  強度規劃與動作列不得被擠出畫面；**END 永遠可見，不需捲動**。
- 顏色沿用 `DESIGN.md`：藍色（圖形 `#1282F6`、文字 `#7CB9F5`）是唯一互動色；琥珀色 `#F4C779`
  **只**用在換段倒數；紅色只用在 END。

### 3.1 色塊與細框

依客戶 Zeplin 設計（P22–P24）更新：卡片、階梯列、標籤與按鈕都是不透明底色加 1dp 細框
（`liveSurface`），不使用虛線或漸層。狀態靠「底色＋細框＋文字標籤」表示。

| 用途 | 底色 | 細框 | 文字 |
|---|---|---|---|
| 畫面底 | `#0F1115` | — | — |
| 欄位、卡片、數據格 | `#1A1D22` | `#282C34` | `#FFFFFF` |
| 一般階梯列、−／+、Skip、Pause | `#21252C` | `#313640` | `#FFFFFF` |
| `NOW`／`RESUME` 階梯列、`NOW` 標籤 | `#1A3A59` | `#2A6296` | `#7CB9F5` |
| 換段倒數的階梯列、標籤、`GET READY` 卡片、`NOT CONNECTED` | `#332613` | `#8F6524` | `#F4C779` |
| Resume 按鈕 | `#1D4368` | `#2A6296` | `#7CB9F5` |
| End 按鈕 | `#3A2224` | `#593135` | `#E06C65` |
| 停用 | `#16191E` | `#242831` | `#565D68` |

強度柱：目前 `#1282F6`、已完成 `#1E4469`、下一段與未來 `#313640`（倒數中的下一段 `#F4C779`）。
進度條未走部分 `#252931`。

## 4. 元件

### 4.1 標頭（48dp）

- 置中：`● FAT BURN · SEGMENT 4 OF 9 · PUSH`（課程名、第幾段、區塊名）。
  暫停時圓點改為鋼灰方塊，尾端改 `PAUSED`。
- 右側：`PREVIEW ONLY` 晶片（`ProgramPreviewMode` 非真實控制時顯示）與設備狀態
  （沿用 `EquipmentReadState`，不可用時顯示 `EQUIPMENT UNAVAILABLE`）。
- 不放關閉（X）按鈕，結束運動只走 END。

### 4.2 強度規劃（最大元素）

- 每個區塊一根柱子：**寬度與時長成正比**（`endSecond - startSecond`），
  **高度與強度等級成正比**（第 6 節的 `EffortLevel`，1–5）。
- 左側格線與刻度：`EASY`、`MODERATE`、`HARD`、`VERY HARD`、`MAX`。
- 柱子下方：區塊名稱，以及 `速度 · 坡度`，例如 `4.5 · 3%`。
- 狀態樣式：

  | 區塊 | 樣式 |
  |---|---|
  | 已完成 | 實心 `#1E4469` |
  | 目前 | 實心 `#1282F6`，白色播放線依區塊內進度移動，上方實心 `NOW` 標籤，整欄 `#1A2D40` 底 |
  | 下一段（一般） | 實心 `#313640`，實心 `NEXT` 標籤 |
  | 下一段（倒數中） | 實心琥珀 `#F4C779`，深色字 `NEXT 0:08` 標籤 |
  | 未來 | 實心 `#313640` |
  | 暫停時 | 全部改用較暗的實心色（已完成 `#1A2D40`、目前 `#1E4469`、其餘 `#313640`），目前柱加實心 `PAUSED` 標籤 |

- 標題列：`INTENSITY PLAN · EFFORT 4/5 VERY HARD — Only a few words at a time.`
  右側 `30 MIN TOTAL`。強度說明文字見第 6 節。
- 課程沒有強度等級資料時：柱子等高，標題列不顯示 EFFORT。不得自行推算假的強度。

### 4.3 倒數／下一段卡片

- **運動中**：左邊 `TIME LEFT IN PUSH` + 剩餘時間（約 96sp 等寬數字）+ 區塊提示語；
  右邊 `NEXT · CLIMB  3.2 MPH ↓ / 10.0 % ↑  in 01:32`。
- 剩餘時間下方一條實心區塊進度條：已走部分 `#1282F6`、未走部分 `#252931`，
  附 `01:28 ELAPSED · 01:32 LEFT`。
- 區塊提示語取自課程規格的 UI coaching，例如 FAT BURN 的 PUSH 是
  `CONTROLLED PUSH`（`docs/programs/01_fat_burn.txt` 第三節）。
- **最後一段**：右邊改為 `FINAL SEGMENT · finish in 03:12`，不顯示 NEXT。

### 4.4 速度／坡度階梯（左右 230dp）

- 頂部：大字目標值（`4.5 MPH`、`3.0 %`）。有 telemetry 時，下方小字 `ACTUAL 3.9`。
  坡度的 telemetry 是機台等級（`EquipmentInclineLevel`），換算成百分比的規則
  尚未核准，**核准前不顯示坡度實際值**。
- 中段：5 列，每列高 64dp。內容是「這個課程用到的目標值」由小到大排列，
  取一個包含目前值與下一段值的 5 列視窗。
  例如 FAT BURN 的坡度值為 1、2、3、5、8、10、12；目前 3、下一段 10 時，顯示 3、5、8、10、12。
- 列的標籤：`NOW`（整列深藍實心）、`NEXT · 0:08`（倒數中整列琥珀實心）、
  `RESUME`（暫停時整列 `#1A3A59` 實心）。
- 底部：高 50dp 的 − 與 +（客戶設計規範 SG3），兩者間距至少 8dp。
- **目前（Gate 3B 前）階梯與 −／+ 只做顯示，不可點**：用 3.1 節的停用色，
  並以小字 `SET ON TREADMILL` 提示使用者在機台上手動調整。
  接通控制前不得做出「點了會改機台」的外觀或回饋。

### 4.5 數據列（4 格）

| 欄位 | 來源 | 無資料時 |
|---|---|---|
| ELAPSED | `LiveWorkoutReadModel.elapsedSeconds` | 一定有 |
| DISTANCE | `EquipmentTelemetry.distance`（依機台單位） | `--` |
| PACE | 由 telemetry 實際速度換算（分:秒／mi 或 km） | 速度為空或 0 時 `--` |
| CALORIES | `EquipmentTelemetry.calories`，標示為估計值 | `--` |

不顯示心率格；Zone 2 等心率課程沿用既有的心率面板，放在數據列位置。

### 4.6 動作列（92dp 高）

| 按鈕 | 寬度 | 行為 |
|---|---|---|
| SKIP SEGMENT | 約 22% | **按住 1 秒**才觸發（防誤觸），按住時顯示進度。提案：暖身與緩和不可跳過（比照課程規格第四節 EFFORT ± 的原則） |
| PAUSE / RESUME | 約 40% | 一次點擊。PAUSE 為 `#21252C` 實心；暫停時變成深藍實心的 RESUME，是最醒目的按鈕 |
| END | 約 38% | 點擊後先詢問 `End this workout?`，選 `End Workout` 才結束，選 `Keep Going` 回到運動；詢問期間運動照常進行。未連線時停止指令送不到跑步機，因此改為提醒使用者自行停下跑帶。實心深紅底 `#3A2224`、紅字 `#E06C65`，與 PAUSE 間距 16dp |

## 5. 狀態

| 狀態 | 條件 | 畫面差異 |
|---|---|---|
| 運動中 | `Active`、未暫停，且距下一段 > 10 秒或沒有下一段 | 基本版面 |
| 換段倒數 | `Active`、未暫停、`nextSegment != null` 且 `secondsUntilNextSegment ≤ 10` | 倒數卡片換成實心 `#332613` 的 `GET READY · CLIMB IN`，大字 `0:08`，前後對比 `SPEED 4.5 → 3.2 MPH ↓`、`INCLINE 3.0 → 10.0 % ↑`，加下一段提示語與實心倒數條；階梯的下一段列整列琥珀實心並標 `NEXT · 0:08`；強度規劃的下一段柱改琥珀實心 |
| 暫停 | `isPaused` | 強度規劃改用暫停的暗色實心（4.2 節）、播放線凍結並標 `PAUSED`；倒數卡片顯示凍結的 `TIME LEFT IN PUSH 01:32` 與 `WHEN YOU RESUME · PUSH 4.5 MPH / 3.0 %`；RESUME 取代 PAUSE；SKIP 停用 |
| 結束／完成 | `Stopped`／`Completed` | 沿用現行結束畫面，不在本規格範圍 |

跑步機在運動中斷線時，標頭下方顯示 `Treadmill connection lost` 四秒，不擋住動作列；從未連線則不顯示。

倒數門檻 10 秒為提案值，寫成具名常數，不散落在 UI。

## 6. 需要新增的資料

1. **強度等級 `EffortLevel`（domain）**：1–5 的列舉，掛在每個課程區塊上，
   由課程目錄明確寫入，不由速度與坡度推算。

   | 等級 | 標籤 | 說明（talk test） |
   |---|---|---|
   | 1 | EASY | You can hold a full conversation. |
   | 2 | MODERATE | You can talk in full sentences. |
   | 3 | HARD | You can speak in short phrases. |
   | 4 | VERY HARD | Only a few words at a time. |
   | 5 | MAX | Hard to speak at all. |

   FAT BURN 提案值（待客戶確認）：Warm Up 1、Climb 3、Climb 3、Push 4、Climb 3、
   Push 4、Big Climb 5、Finish 4、Cool Down 1。

   增量 A 已為目錄中 22 個課程的每個區塊都寫入提案值（`StaticProgramCatalog` 的
   `segment(..., effort)`），供客戶展示用，展示後再微調。動態產生的課程
   （SURPRISE ME、VERTICAL、5K READY、ECHELON CHALLENGE 的產生器）暫無強度等級，
   依 4.2 節顯示等高柱子。

2. **區塊提示語**：把課程規格中的 UI coaching 文字放進區塊資料。

3. **階梯列**：presentation 層的純函式，輸入課程所有目標值與目前、下一段的值，
   輸出 5 列視窗。不需要新的 domain 型別。

4. **跳過區塊 `LiveWorkoutAction.SkipSegment`**：需要 session coordinator 支援
   「立即進入下一段」；「暖身與緩和不可跳過」為提案，待確認。這是獨立的增量（第 8 節 C）。

除此之外，v2 只使用現有的 `LiveWorkoutReadModel` 與 `EquipmentTelemetry`。

## 7. 無障礙

- 階梯列高 64dp，−／+ 高 50dp，動作列高 92dp；相鄰按鈕間距至少 8dp。
- 強度規劃整體提供一段語意描述，例如
  `Segment 4 of 9, Push, effort 4 of 5, 4.5 miles per hour, 3 percent, 1 minute 32 seconds left`。
  不得只靠顏色區分已完成、目前、下一段，一律搭配 `NOW`／`NEXT` 文字標籤。
- 進入倒數與換段時，以 polite live region 播報一次，不要每秒播報。
- 遵守系統動畫比例與 reduced motion：標頭狀態點在運動中緩慢明暗，暫停或系統關閉動畫時不動；倒數只換數字。
- 字級不低於 `DESIGN.md` 的下限；大數字使用等寬數字，避免跳動。

## 8. 實作切分（每個增量都走 RED → GREEN → REFACTOR）

- **A. 強度等級資料（已完成）**：domain `EffortLevel`、課程目錄寫入 22 個課程的提案值、
  `LiveWorkoutReadModel` 帶出目前與下一段的等級。domain 與 use case 測試。
- **B. v2 版面（唯讀，已完成）**：運動中、換段倒數、暫停三個狀態；階梯只顯示；
  不含 SKIP。測試：階梯視窗函式、倒數門檻、Compose 測試（END 一直可見、
  按鈕尺寸、預覽模式下階梯不可點）。**同時修正 code review 第 6 點**：
  重新進入運動畫面時，不得先顯示上一場的 `Stopped` 狀態。

  增量 B 的實作範圍與暫時做法：
  - 套用於一般課程（固定 profile 與 SURPRISE ME 產生的課程）。帶專屬面板的課程
    （5K READY 的跑走摘要、VERTICAL、ZONE 2、CALORIE TARGET）暫時沿用舊版面，
    之後再各自搬到 v2。
  - 區塊提示語（第 6 節第 2 項）尚未放進區塊資料；倒數卡片暫以下一段強度等級的
    talk test 說明代替。
  - 寬度小於 960dp 時，階梯收成中欄上方的兩格目標值（不含 −／+，因為目前不可操作）。
  - 動作列只有 PAUSE／RESUME 與 END；SKIP SEGMENT 屬於增量 C。
- **C. 跳過區塊（已完成）**：`SkipSegment` 動作、按住 1 秒、暖身與緩和不可跳過。
  session 狀態測試。

  增量 C 的實作規則：
  - domain `WorkoutSessionStateMachine.skipSegment`：只有運動中可跳過；第一段與最後一段
    （所有目錄課程的暖身與緩和）回傳 `SegmentNotSkippable`；暫停時是無效轉換。
  - 跳過後直接進入下一段的開頭，改用下一段的課程目標；手動覆寫只屬於被跳過的那段，不保留。
  - 被跳過的時間計入 ELAPSED（課程時間軸位置），因此實際運動時間會比總時長短。
  - SKIP SEGMENT 按住 1 秒（`SKIP_HOLD_MILLIS`）才觸發，按住時底色由左向右填滿；
    放開即取消。無障礙服務以長按動作（`onLongClick`）觸發。
  - 不可跳過時按鈕顯示 `NOT AVAILABLE` 並標示停用。
- **D. 機台控制（Gate 3B，未核准）**：階梯與 −／+ 真正改變機台速度與坡度。
  等 ACK、timeout、安全語意核准後才開始。

## 9. 與 Stitch 參考稿的差異

| 參考稿 | 本規格 | 原因 |
|---|---|---|
| 階梯列有 FLAT／ROLL／PUSH 等名稱 | 只顯示數值 | 同一數值可能對應多個區塊名稱，命名需產品決定（第 11 節） |
| 標頭有 X 與時鐘 | 都拿掉 | X 與 END 重複；時鐘不影響運動決策 |
| 一般狀態下一段的區塊名用琥珀字 | 一般狀態用 `#313640` 實心與白字，只有倒數時用琥珀 | `DESIGN.md`：琥珀只用於提醒 |
| 暫停圖的 `NEXT` 小標籤仍有外框 | 一律實心，暫停時不顯示 `NEXT` 標籤 | 3.1 節：不用外框 |
| 暫停卡片顯示暫停時長 `00:42` | 顯示凍結的區塊剩餘時間 | 不需新增暫停計時欄位 |
| 階梯 −／+ 看起來可點 | 預覽模式下停用並提示 `SET ON TREADMILL` | 機台控制尚未核准 |
| 提示語由 Stitch 撰寫 | 取自課程規格的 UI coaching | 課程規格是產品文案來源 |

## 10. 驗收條件

- 在 1280×800dp 上，強度規劃是畫面中面積最大的元素；END 在所有狀態都可見。
- FAT BURN 跑到第 4 段時，強度規劃顯示 9 根柱子，寬度與時長、高度與強度等級一致，
  第 4 根標示 `NOW`。
- 距下一段 10 秒內出現 `GET READY` 與前後對比；最後一段不出現。
- 暫停時 RESUME 是最寬的深藍按鈕，階梯標出恢復後的目標。
- 預覽模式下點階梯與 −／+ 沒有任何效果，也沒有按壓回饋。
- 運動中畫面沒有任何外框、虛線或漸層；所有狀態都以 3.1 節的實心色塊加文字標籤表示。
- 沒有 telemetry 時，DISTANCE、PACE、CALORIES 顯示 `--`，不出現假數字。
- `./gradlew check` 與 `:app:assembleDebug` 通過。

## 11. 未決問題

1. **強度等級由誰定**：22 個課程的提案值已先寫入目錄，需在客戶展示後確認或調整；
   動態產生的課程是否也要有強度等級待定。
2. **階梯列要不要有名稱**：例如 FLAT／HILL／PEAK。若要，需定義名稱與數值的對應，
   以及多個區塊共用同一數值時如何命名。
3. **END 防誤觸**：已決定，依客戶設計（PE01）改為二次確認。
4. **倒數門檻**：10 秒是提案值；速度與坡度變化很大時是否要更早提醒。
5. **跳過的時間怎麼算**：目前計入 ELAPSED；若客戶希望 ELAPSED 顯示實際運動時間，
   需要在 session 另外記錄跳過的秒數。
6. **坡度實際值**：機台等級換算百分比的規則核准前，坡度只顯示目標值。
