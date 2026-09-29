# Echelon Worlds C# 課程函式庫

此函式庫讓 Unity Worlds 讀取本次客戶提案的 12 套課程，並展開速度與坡度時間表。
資料以 V2 圖表隨附的 `minute_by_minute_speed_and_incline.csv` 為準，共 490 分鐘。
這是獨立的 Unity 套件，不會自動取代 Android App 原有的課程目錄。

## 使用範圍

- 速度使用 mph，坡度使用百分比；坡度不是角度或機台專用等級。
- 包含完整暖身、主訓練、恢復及冷身；每分鐘目標與 V2 圖表一致。
- 可用於課程選單、速度／坡度圖、下一段提示及場景事件。
- 不會送出機台指令，也不包含速度漸變控制、個人化強度或任意時長縮放。
- 固定目標是提案值；設備能力、使用者上限及控制權限須由機台控制層處理。

## Unity 安裝

相容性目標為 Unity 2021.3 以上、`.NET Standard 2.1` API profile；
Runtime 採用 C# 7.3 語法，沒有 UnityEngine 或第三方套件依賴。

解壓下載包後，在 Unity 的 Package Manager 選擇 **Add package from disk**，
指定 `com.echelon.programs/package.json`。此套件以原始碼交付，讓 Unity 自行編譯。
若遊戲腳本使用自訂 Assembly Definition，請加入 `Echelon.Programs` 的參照。
不要同時安裝原始碼套件和同名 DLL，以免重複定義。

若偏好 DLL，改將下載包中的 `DLL/Echelon.Programs.dll` 放入 Unity 專案的
`Assets/Plugins/`，並使用 `.NET Standard 2.1` API profile；不必再安裝 UPM 原始碼。
旁邊的 XML 檔提供 IDE 文件提示，可一併保留。

## 最小使用範例

```csharp
using Echelon.Programs;

// 讀取課程；可用 ProgramCatalog.List() 建立課程選單。
var program = ProgramCatalog.Get(ProgramIds.Summit);

// 展開成每分鐘一筆，可直接拿來繪製速度與坡度長條圖。
var timeline = program.ExpandPerMinute();
foreach (var point in timeline)
{
    // point.MinuteIndex: 從 0 開始的分鐘索引
    // point.SpeedMph: 速度目標
    // point.InclinePercent: 坡度目標
    // point.Phase: WarmUp / Training / Recovery / CoolDown
}

// 查詢第 20 分鐘開始的目標：SUMMIT 為 2.4 mph、8%。
if (program.TryGetTargetAtSeconds(20 * 60, out var target))
{
    double speedMph = target.SpeedMph;
    double inclinePercent = target.InclinePercent;
}
```

`ExpandPerMinute()` 回傳唯讀時間表。`TryGetTargetAtSeconds()` 在時間超過課程、
為負值或非有限值時回傳 `false`，呼叫端此時不可使用 `out` 目標。
它不是暫停或停止命令，遊戲必須依自己的 session 狀態更新 UI。

`ProgramIds` 提供穩定識別碼；`ENDURANCE 60`、`75`、`90` 是三個獨立方案。
第一版不會把指定課程任意拉長或壓縮。

## 建立自訂課程

```csharp
var custom = ProgramDefinition.Create("custom_walk", "Custom Walk", new[]
{
    new ProgramSegment(300, 2.0, 0.0, ProgramPhase.WarmUp),
    new ProgramSegment(300, 2.8, 2.0, ProgramPhase.Training),
    new ProgramSegment(300, 2.0, 0.0, ProgramPhase.CoolDown)
});
```

分段時間以秒指定，但每段必須是正整分鐘，例如 60、120、300 秒。
速度與坡度必須為非負有限值；這些資料驗證不代表任何目標適合特定使用者或機台。

## 時間與場景同步

查詢時間應使用「已經過的有效運動秒數」。呼叫端負責開始、暫停、恢復與停止，
不要直接把遊戲啟動後的累計時間當成課程時間。
每段採起點包含、終點不包含的區間；到達課程總秒數時不再提供運動目標。

速度目標用於提示；人物實際前進應依有效的機台遙測速度。
Unity 畫面卡頓、場景切換或載入，不應決定跑帶的控制週期。
坡度目標也不表示機台會瞬間完成調整。

## 官方整合參考

- [Unity .NET API profiles](https://docs.unity3d.com/6000.0/Documentation/Manual/dotnet-profile-support.html)
- [從本機資料夾安裝 UPM 套件](https://docs.unity.com/en-us/engine/6000.5/manual/packages-list/managing-packages-window/upm-ui-actions/upm-ui-local)

## 已完成的驗證

- 8 項純 C# 測試通過，包含全部 490 筆速度、坡度、階段與時長比對。
- 分鐘交界、課程結束、非有限時間、唯讀集合、自訂分段驗證通過。
- `.NET Standard 2.1` Release DLL 編譯成功，零警告、零錯誤。
- Android 既有 `test`、`:app:testDebugUnitTest`、`lint`、`:app:assembleDebug`、
  `check` 品質檢查通過；本套件不修改 Android 執行邏輯。

實際 Unity Editor 匯入與目標平台 IL2CPP 建置，仍需在 Worlds 專案驗證；
純 C# 測試不能替代 Unity 或跑步機實測。
