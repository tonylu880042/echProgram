# 語音提醒規格（Voice Coach）

狀態：**草案，待 Sol review 與客戶確認台詞**。對應 `docs/PLAN.md` Gate 3（運動中）。
依附於 `docs/LIVE_WORKOUT_V2.md` 的運動狀態、換段倒數與強度等級，不改變任何畫面版面，
只在運動中畫面的標頭加一個靜音按鈕。

## 1. 目的

跑步時眼睛不一定看著螢幕。語音提醒在「需要動作」與「需要被鼓勵」的時間點開口，
讓 22 個課程像有一位教練帶著跑：

- **換段前預告**：說出下一段要調整的速度與坡度。目前是預覽模式，使用者要自己在機台上調。
- **說明強度**：用說話測試描述現在該多用力，不講心率或燃脂效果。
- **陪伴感**：每個課程有自己的語氣與幾句招牌台詞，同一時間點有多種說法輪流使用。

不做的事：語音不控制機台、不聽使用者說話（沒有語音辨識）、不播放音樂。

## 2. 提醒時間點

| 代號 | 時間點 | 必說 | 內容 |
| --- | --- | --- | --- |
| `WORKOUT_START` | 按下開始後 | 是 | 課程名稱、總時長、第一段要做什麼 |
| `SEGMENT_PREVIEW` | 下一段開始前 10 秒（與畫面琥珀色倒數同一刻） | 是 | 下一段名稱，以及速度、坡度的新目標與升降方向 |
| `SEGMENT_START` | 每一段開始 | 是 | 強度等級與說話測試 |
| `PEAK_START` | 全課程強度最高的那一段第一次開始 | 是 | 取代該段的 `SEGMENT_START`，加一句鼓勵 |
| `HALFWAY` | 某段過半，且該段 ≥ 3 分鐘 | 否 | 鼓勵或姿勢提醒 |
| `FINAL_SEGMENT` | 最後一段（緩和）開始 | 是 | 取代該段的 `SEGMENT_START`，提醒放慢 |
| `WORKOUT_COMPLETE` | 課程跑完 | 是 | 收尾與肯定 |
| `PAUSED` | 按下暫停 | 是 | 一句短語 |
| `RESUMED` | 按下繼續 | 是 | 一句短語，加上目前這段的目標 |
| `SKIPPED` | 按住跳過成功 | 是 | 直接進入新一段的目標（不再另說 `SEGMENT_START`） |
| `ENDED` | 按下 END 提早結束 | 是 | 一句短語，不評價使用者 |

- 最後一段沒有下一段，所以不說 `SEGMENT_PREVIEW`（與畫面一致）。
- 「強度最高」依強度等級比較；同等級出現多次時只在第一次說 `PEAK_START`。
- 10 秒門檻與畫面共用同一個常數。目前 `SEGMENT_CHANGE_WARNING_SECONDS` 在
  presentation，實作時移到 domain，畫面與語音都從 domain 讀。

## 3. 說話規則

1. **同一時間只說一句**。新提醒到來時，必說的提醒會打斷非必說的；非必說的提醒在
   有其他語音播放時直接捨棄，不排隊。
2. **非必說的提醒之間至少隔 20 秒**，避免太吵。必說的提醒不受此限。目前唯一非必說的是
   `HALFWAY`，且只出現在 3 分鐘以上的段落，兩次之間至少隔 180 秒，所以 V3 未實作這條；
   新增第二種非必說提醒時再加。
3. **暫停期間不說話**，只說 `PAUSED` 一句；繼續後才恢復。
4. **數字說法**：速度與坡度說到小數點一位，整數省略 ".0"（"4.5 miles per hour"、
   "3 percent"），單位用全名讓語音引擎唸清楚。升降用 "raise" / "lower"；速度與坡度
   同方向時動詞只說一次（"raise your speed to 3.5 miles per hour and your incline to 8 percent"）。
5. **預覽模式的用詞**：目前 App 不控制機台，所以說 "Set your speed to 4.5"；
   Gate 3B 核准且由 App 調整機台後，才改成 "Speed is going up to 4.5"。
6. **不做的宣稱**：
   - 不保證燃脂、減重或任何身體效果；不說具體的卡路里數字（卡路里只說 "about"）。
   - 不說心率數字。ZONE 2 只在有新鮮心率樣本時，說「在／高於／低於你設定的範圍」。
   - 不說「打破個人紀錄」這類需要歷史資料的話（目前沒有歷史資料）。
   - 不用年齡或公式推算任何數值。
7. **輪流使用**：每個時間點準備 2–3 種說法，依「段落序號」決定用哪一句，
   同一課程同一段每次聽到的一樣（可測試），不同段之間會變化。
8. **靜音**：運動中標頭右側有一個靜音按鈕（文字 `VOICE ON` / `VOICE OFF`；專案尚無 icon 套件，
   先只用文字標籤），
   預設開啟，設定只在本次 App 執行期間有效（不存檔，因為尚未核准儲存功能）。
9. **音量**：跟隨系統媒體音量，App 不另設音量。

## 4. 台詞

### 4.1 共用句型（22 個課程都適用）

以英文撰寫，與畫面語言一致（2026-12-15 決定：第一版只提供英文）。`{}` 為代入值。

| 時間點 | 句型（輪流使用） |
| --- | --- |
| `WORKOUT_START` | "Let's start {program}. {minutes} minutes today. First up, {segment}: set your speed to {speed} and incline to {incline}." |
| `SEGMENT_PREVIEW` | "Ten seconds. Next is {segment}: raise your speed to {speed} miles per hour and lower your incline to {incline} percent." / "Get ready for {segment} in ten. Raise your incline to {incline} percent." 兩者都沒變時說 "Hold your pace." |
| `SEGMENT_START`（依強度） | 1 EASY："Easy pace. You should be able to hold a full conversation." 2 MODERATE："Moderate. You can still talk in full sentences." 3 HARD："Hard now. Short phrases only." 4 VERY HARD："Very hard. Just a few words at a time." 5 MAX："Max effort. Give it everything you have." |
| `HALFWAY` | "Halfway through this block." / "Half done. Keep your breathing steady." |
| `FINAL_SEGMENT` | "Last block. Bring it down and let your breathing settle." |
| `WORKOUT_COMPLETE` | "That's the workout. Nice work today." / "Done. Thanks for showing up." |
| `PAUSED` | "Paused. Take your time." |
| `RESUMED` | "Back at it. {segment}, speed {speed}, incline {incline}." |
| `SKIPPED` | "Skipping ahead. {segment}: speed {speed}, incline {incline}." |
| `ENDED` | "Workout ended. Good effort." |

速度或坡度不變時省略該項，例如只有坡度變化就只說坡度。

### 4.2 各課程的語氣與招牌台詞

每個課程有一種語氣，並提供 `WORKOUT_START`、`PEAK_START` 與 `HALFWAY` 的專屬句。以下為提案，
**需客戶確認**。撰寫規則：
- 過半專屬句必須適用於該課程的任何一段（包括暖身與緩和），所以只寫姿勢與呼吸提醒，
  不描述強度。V2 實測發現把高峰句拿來當過半句，FAT BURN 會在緩和段說出 "This is the big climb"。
- 過半時依段落序號在兩句共用句與一句專屬句之間輪流。
- 開場專屬句不提時長：共用開場句已說 "{minutes} minutes today"，而且多數課程可以改時長
  （例如 HIIT 20 可選 10、20、30 分鐘）。V4 因此改寫了 12-3-30、HIIT 20、SWEAT 30、
  BOOTY BURN 15、QUICK 10 的開場句，並以測試確保 22 個課程的開場只說一次分鐘數。

| 課程 | 語氣 | 開場專屬句 | 高峰專屬句 | 過半專屬句 |
| --- | --- | --- | --- | --- |
| FAT BURN | 穩定、耐心 | "Steady work today: climbs and pushes, no sprints." | "This is the big climb. Shorter steps, stay tall." | "Halfway. Stay tall and keep your steps steady." |
| GLUTE BLAST | 姿勢導向 | "Hands off the rails if you can. Let your legs do the work." | "Push through your heels. Squeeze at the top of each step." | "Halfway. Keep your hands light on the rails, or off them." |
| VERTICAL | 登山、沉穩 | "One long climb. Pace yourself for the top." | "Steepest part. Small steps, steady breathing." | "Halfway through this block. Find a rhythm you can keep." |
| SURPRISE ME | 輕鬆、俏皮 | "Let's see what we got today." | "Here's the twist. You've got this." | "Halfway there. Stay loose." |
| SUMMIT | 登山、沉穩 | "We're heading for the summit, one block at a time." | "Summit push. Lean in slightly, keep your chest up." | "Halfway. Keep your chest up." |
| 12-3-30 | 簡潔 | "Steep and steady walking. Simple, and no rush." | "Stay off the rails. Find your rhythm." | "Halfway. Stay off the rails if you can." |
| HIIT 20 | 短促有力 | "Work hard, recover fully." | "All out. Short and sharp." | "Halfway. Shake out your hands." |
| SWEAT 30 | 有活力 | "Mixed work today. Let's get sweaty." | "Keep moving. Shake out your arms." | "Halfway. Loose shoulders, steady breathing." |
| PYRAMID | 節奏感 | "We build up, hit the top, then come back down." | "Top of the pyramid. From here it gets easier." | "Halfway through this step of the pyramid." |
| SPEED LAB | 技術導向 | "Speed work today. Quick feet, relaxed shoulders." | "Fastest block. Light, quick steps." | "Halfway. Relax your shoulders." |
| BOOTY BURN 15 | 短促、姿勢導向 | "Steep and focused today." | "Steepest block. Drive from your glutes." | "Halfway. Stay upright and push through your heels." |
| 5K READY | 鼓勵、務實 | "One session toward your 5K. Run your own pace." | "Run tall, relax your hands." | "Halfway. Relax your hands and your jaw." |
| WALK + RUN | 鼓勵 | "We'll mix walking and running. Every run counts." | "Run block. Easy breathing, you can walk again soon." | "Halfway through this block. Keep your breathing easy." |
| ECHELON CHALLENGE | 挑戰感 | "A tougher session today. Take it block by block." | "Hardest block. Stay with it." | "Halfway. Take it one minute at a time." |
| POWER WALK | 輕快 | "Brisk walking. Swing your arms." | "Pick up the pace. Strong arms." | "Halfway. Keep those arms swinging." |
| ROLLING HILLS | 穩定 | "Rolling hills ahead: up, down, and up again." | "Top of this hill. Easier ground is coming." | "Halfway. Shorten your stride when it gets steep." |
| ENDURANCE | 平穩、長時間 | "A long, steady session. Settle into a pace you can hold." | "Stay relaxed. Check your shoulders." | "Halfway. Settle in and breathe steadily." |
| ZONE 2 | 平靜 | "Easy and steady. Stay in the range you set." | "Keep it conversational." | "Halfway. Nice and easy." |
| RECOVERY WALK | 放鬆 | "Easy recovery today. Nothing to prove." | "Loosen your shoulders. Breathe out slowly." | "Halfway. Breathe out slowly." |
| QUICK 10 | 俐落 | "Short and focused. Let's make it count." | "Last push before you cool down." | "Halfway. Keep it tidy." |
| CALORIE TARGET | 務實 | "We're working toward your calorie goal. Calories are estimates." | "Keep a pace you can hold." | "Halfway through this block. Stay consistent." |
| ECHELON HYBRID RUN | 有活力 | "Running blocks with steady work in between." | "Strong finish on this block." | "Halfway. Stay light on your feet." |

### 4.3 特殊課程的額外規則

- **ZONE 2**：每個 `HALFWAY` 依當下的心率狀態改說建議，不說數字：
  高於範圍 "You're above your range. Ease off a little."；低於範圍 "You're below your range.
  You can pick it up a little."；在範圍內 "You're in your range. Hold this effort."。
  資料過期、無資料或評估失敗時說 "Heart rate isn't available. Go by feel."，每次運動只說一次，
  之後的過半改用一般過半句；重新開始運動後可再說一次。心率狀態沿用畫面上的同一份評估
  （3 秒內的樣本才算新鮮）。
- **CALORIE TARGET**：不說已消耗的卡路里數字，不說「達成目標」（完成判定尚未核准）。
- **5K READY**：不說「你已準備好跑 5K」。
- **VERTICAL**：不說已爬升的高度（沒有核准的高度資料）。

## 5. 架構

依 AGENTS.md 的依賴方向：

```text
domain
  VoiceCueKind                提醒時間點（第 2 節的代號）
  VoiceCue                    一則提醒：時間點、課程、段落序號、代入值、是否必說
  VoiceCuePlanner             純函式：前後兩個 WorkoutSessionState → 應說的提醒清單
application/usecase
  CoachScriptCatalog (port)   依課程與 VoiceCue 取出句子
  VoicePlayer (port)          speak(text, interrupt) / stop()
  AnnounceVoiceCues           組合 planner、台詞與 player；套用第 3 節的間隔與打斷規則
data
  StaticCoachScriptCatalog    第 4 節的台詞
  OfflineVoicePlayer          以 app 內建的離線語音（sherpa-onnx + Piper kristin）實作 VoicePlayer
presentation
  LiveWorkoutViewModel        每次狀態更新時呼叫 AnnounceVoiceCues；處理靜音
  標頭靜音按鈕
MainActivity
  組裝 OfflineVoicePlayer 與上述物件
```

- `VoiceCuePlanner` 只比較「上一個狀態」與「目前狀態」，因此暫停、跳過、換段都能
  判斷，而且是純 JVM 測試。
- 20 秒間隔需要時間：`AnnounceVoiceCues` 使用課程的經過秒數，不讀系統時鐘。
- 語音內建在 app 裡，不依賴系統 TTS 引擎（2026-12-16 決定：客戶的跑機常常沒有預裝 TTS 引擎，Android 9 測試機
  回報 `engine status -1`）。引擎是 sherpa-onnx v2.0.4（官方 release 的
  `sherpa-onnx-static-link-onnxruntime-2.0.4.aar`，放在 `app/libs`，只打包 arm64-v8a 與 armeabi-v7a），
  聲音是 Piper `en_US-kristin-medium` int8（女聲，公有領域，LibriVox 錄音）。
- 檔案放在 `app/src/main/assets/voice/`：`kristin.onnx`、`kristin-tokens.txt`、`lexicon-en-us.txt`（英文發音
  字典）、`english_tn.fst`（把 3.5 這類數字轉成英文字，Apache 2.0）。sherpa-onnx 2.0 已移除 espeak-ng（GPLv3），
  所以不在字典裡的字會被**跳過不唸**。`CoachLexiconCoverageTest` 檢查所有台詞的每個字都在字典裡；字典缺的字
  （例如 per、or、glute、5k）加在檔尾的「Echelon additions」區段。
- 第一次說話時才在背景執行緒載入語音，每句先合成再播放；必說的提醒會清掉排隊中的句子並打斷正在播的句子。
  語音載入失敗時靜默略過，畫面照常運作，並在 log 記錄一次。播放走媒體音量。
- 之後改用真人錄音時，只需替換 `VoicePlayer` 與台詞來源，planner 不變。

## 6. 實作切分（每個增量都走 RED → GREEN → REFACTOR）

- **V1. 提醒時間點（已完成）**：`VoiceCueKind`、`VoiceCue`、`VoiceCuePlanner`，並把 10 秒門檻移到
  domain。測試：開始、換段前 10 秒、換段、最高強度段、過半（< 3 分鐘的段不說）、
  最後一段、暫停期間不產生提醒、跳過後只產生 `SKIPPED`、提早結束。

  增量 V1 的實作規則：
  - `VoiceCuePlanner.plan(previous, current, action)`：由呼叫端傳入造成這次狀態變化的
    `WorkoutSessionAction`，因此跳過不會被誤判為自然換段；狀態沒變或手動覆寫不產生提醒。
  - 每則提醒只帶「時間點」與「段落序號」；`SEGMENT_PREVIEW` 的序號是即將開始的那一段。
    台詞需要的速度、坡度與升降方向，由 V2 從時間軸查出。
  - 一次時間推進若同時跨過預告與換段（例如 App 在背景後恢復），只說新一段的開始。
  - 最後一段開始說 `FINAL_SEGMENT`；最高強度段若同時是最後一段，以 `FINAL_SEGMENT` 為準。
    課程沒有強度等級時不說 `PEAK_START`。
  - 只有 `HALFWAY` 是可捨棄的提醒；`PEAK_START` 取代必說的 `SEGMENT_START`，因此也是必說。
  - `SEGMENT_CHANGE_WARNING_SECONDS` 移到 domain（`SegmentChangeWarning.kt`），畫面倒數與
    語音預告共用。
- **V2. 台詞（已完成）**：`CoachScriptCatalog`、`StaticCoachScriptCatalog`（共用句型 + 4 個主打課程的
  專屬句）。測試：22 個課程每個必說時間點都有句子；代入值正確（升降方向、省略不變的值）；
  輪流規則可重現；禁用詞清單（"burn fat"、"lose weight"、"guarantee"、"personal best"、
  "bpm" 等）不出現在任何句子。

  增量 V2 的實作規則：
  - `CoachScriptCatalog.line(cue, timeline)`（application 的 port）；台詞放在 data 的
    `StaticCoachScriptCatalog`，速度、坡度與升降方向從時間軸查出。
  - 22 個課程都有給語音引擎唸的名稱（例如 HIIT 20 唸成 "hit twenty"、5K READY 唸成
    "five K Ready"）；目錄外的課程說 "your workout"。
  - 輪流規則：`句子清單[段落序號 % 句數]`，同一段每次相同。
  - 預告第一段（實際不會發生）時視為目標不變，說 "Hold your pace."。
- **V3. 播放與靜音（已完成）**：`VoicePlayer`、`AnnounceVoiceCues`、`AndroidTextToSpeechPlayer`、
  標頭靜音按鈕。測試：用假的 player 驗證打斷、捨棄與 20 秒間隔；靜音後不呼叫 player；
  Compose 測試靜音按鈕的文字與無障礙說明。模擬器實測一次完整的 QUICK 10。

  增量 V3 的實作規則：
  - 課程由 coordinator 開始，運動畫面之後才接上，所以 ViewModel 第一次看到「進行中」的課程
    就說 `WORKOUT_START`；之後每個指令（時間推進、暫停、繼續、跳過、結束）都把動作傳給 planner。
  - 語音引擎是非同步啟動（模擬器約 0.1 秒），引擎就緒前送出的最後一句會在就緒後補唸；
    按下靜音會清掉這句。引擎或美式英文語音不可用時一律靜默，只記一次 log。
  - 播放走 `USAGE_MEDIA`，跟隨媒體音量。
  - 靜音按鈕在新版與舊版（ZONE 2、CALORIE TARGET、VERTICAL、5K READY）運動畫面都有；
    App 沒有語音教練時不顯示。
  - 語音教練與播放器跟著 ViewModel 建立與釋放，畫面重建不會中斷語音。
  - 模擬器實測（2026-12-15，Android 16 模擬器，Google 語音引擎）：QUICK 10 的開始、預告、
    換段、暫停、繼續、跳過、最後一段預告、最後一段與完成都在預期的時間點播放；靜音期間的
    預告與換段沒有聲音；暫停期間沒有聲音。實測發現引擎啟動前的開場句被丟掉，已修正並加測試。
    錄影：`docs/demo/voice-coach-quick10.mp4`（未納入版本控制）。
- **V4. 其餘 18 個課程的專屬句（已完成）**：補齊 22 個課程的開場、高峰與過半專屬句，並加入
  ZONE 2 的心率建議句。台詞仍是提案，客戶確認後只需修改 `StaticCoachScriptCatalog` 的文字。

  增量 V4 的實作規則：
  - `CoachScriptCatalog.line` 多一個 `heartRate`（ZONE 2 當下的 `Zone2HeartRateStatus`，
    其他課程為 null）；ViewModel 在每次提醒時用畫面同一份評估取得。
  - 「心率無法取得」只說一次的記憶放在 `AnnounceVoiceCues`，台詞目錄仍是無狀態的。

## 7. 無障礙

- 靜音按鈕至少 48dp，有文字標籤與 contentDescription（"Voice coaching on" / "off"）。
- 語音不取代畫面：所有語音內容在畫面上都已經看得到（目標、倒數、強度）。
- 開啟 TalkBack 時，語音提醒仍會播放；兩者重疊的處理列為未決問題。

## 8. 驗收條件

- 以 QUICK 10 跑完全程：開始、每次換段前 10 秒、每段開始、最後一段、完成都有語音，
  且兩句非必說提醒之間至少隔 20 秒。
- 暫停期間沒有語音；繼續後說出目前這段的目標。
- 按住跳過後只聽到一句 `SKIPPED`。
- 靜音後整個課程不再出聲，畫面運作不受影響。
- TTS 無法使用時，課程照常進行，沒有錯誤畫面。
- `./gradlew check` 與 `:app:assembleDebug` 通過。

## 9. 未決問題

已決定：**語言**——第一版只提供英文，與畫面一致（2026-12-15）。之後若加入其他語言，
台詞來源依語系切換，planner 不變。

1. **聲音**：先用 Android 內建語音合成；正式版是否改用真人錄音或指定的品牌聲音？
2. **預設開或關**：本規格預設開啟。
3. **與 TalkBack 重疊**：開啟 TalkBack 時是否自動降低語音提醒的頻率。
4. **跑步機噪音**：機台實際音量與喇叭位置未知，20 秒間隔與句子長度需在實機上調整。
5. **ZONE 2 心率建議**：直接以上下限判斷、沒有緩衝區（`NO_HYSTERESIS_APPROVED`），
   靠近邊界時可能頻繁切換建議，需決定是否加最短間隔。
6. **台詞審核**：第 4 節的語氣與專屬句需客戶確認，尤其是姿勢提醒是否需要專業教練審閱。
