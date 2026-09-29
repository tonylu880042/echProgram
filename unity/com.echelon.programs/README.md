# Echelon Treadmill Programs

This Unity Package Manager package provides the fixed speed and incline profiles used by Echelon Worlds. The runtime assembly targets standard C# and has no Unity or device SDK dependency, so the same catalog can be used by a Unity client, a preview screen, or a test harness.

## Install

In Unity, add this folder as a local package from **Window > Package Manager > + > Add package from disk**, then select `package.json`. The package supports Unity 2021.3 and newer. The `Runtime/Echelon.Programs.asmdef` file has `noEngineReferences` enabled.

## Read a built-in program

Built-in IDs are stable and are exposed by `ProgramIds`. `ProgramCatalog.List()` returns the catalog in the same order as the source plans. `ProgramCatalog.Get(id)` throws for an unknown ID; `TryGet` returns `false` instead.

| ID | Display name | Minutes |
| --- | --- | ---: |
| `recovery_walk` | RECOVERY WALK | 15 |
| `power_walk` | POWER WALK | 20 |
| `walk_and_run` | WALK + RUN | 20 |
| `fat_burn` | FAT BURN | 30 |
| `glute_blast` | GLUTE BLAST | 30 |
| `rolling_hills` | ROLLING HILLS | 30 |
| `5k_ready` | 5K READY | 45 |
| `speed_lab` | SPEED LAB | 30 |
| `summit` | SUMMIT | 45 |
| `endurance_60` | ENDURANCE 60 | 60 |
| `endurance_75` | ENDURANCE 75 | 75 |
| `endurance_90` | ENDURANCE 90 | 90 |

```csharp
using Echelon.Programs;

var summit = ProgramCatalog.Get(ProgramIds.Summit);

foreach (var target in summit.ExpandPerMinute())
{
    // SpeedMph and InclinePercent are the treadmill setpoints.
    UnityEngine.Debug.Log(
        target.MinuteIndex + ": " + target.SpeedMph + " mph / " + target.InclinePercent + "%");
}

ProgramTarget current;
if (summit.TryGetTargetAtSeconds(elapsedSeconds, out current))
{
    var speedMetersPerSecond = current.SpeedMetersPerSecond;
    // Apply the target through the separately tested treadmill adapter.
}
```

Targets are immutable. Each built-in program is made from compact constant segments and expands to one target per minute. `TryGetTargetAtSeconds` uses half-open intervals `[start, end)`, accepts only finite non-negative elapsed seconds, and returns `false` at or after completion. `SpeedMetersPerSecond` uses the exact conversion `1 mph = 0.44704 m/s`.

## Create a fixed custom program

Custom programs are intentionally limited to fixed segments whose durations contain whole minutes. There is no time scaling, ramp generator, workout session engine, or treadmill device control in this package.

```csharp
var custom = ProgramDefinition.Create(
    "custom_walk",
    "Custom Walk",
    new[]
    {
        new ProgramSegment(5 * 60, 2.5, 0, ProgramPhase.WarmUp),
        new ProgramSegment(10 * 60, 3.0, 2, ProgramPhase.Training)
    });
```

Use the package's `Samples~/BasicProgramReader` sample for a complete Unity `MonoBehaviour` example. The `Tests~` folder contains the self-contained .NET console checks and the copied CSV fixture used to verify all 490 source rows.
