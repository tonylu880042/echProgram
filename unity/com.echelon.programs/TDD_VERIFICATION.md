# TDD verification

The package was implemented in the RED -> GREEN -> REFACTOR order required by the repository guide.

## RED

After the self-contained console tests and copied CSV fixture were added, this command compiled the initial runtime and ran the tests:

```text
DOTNET_CLI_HOME=/private/tmp/ech-dotnet-home DOTNET_CLI_TELEMETRY_OPTOUT=1 /private/tmp/ech-dotnet/dotnet run --project unity/com.echelon.programs/Tests~/Echelon.Programs.Tests.csproj --configfile unity/NuGet.Config --no-restore -p:UseSharedCompilation=false
```

It failed with two meaningful assertions:

```text
FAIL CsvFixtureMatchesEveryExpandedTarget: phase at row 49: expected Recovery, got Cool-down
FAIL InvalidProgramInputsAreRejected: non-minute individual segment: expected ArgumentException
Ran 8 tests; 2 failed.
```

The first failure caught a missing recovery minute in `WALK + RUN`. The second reproduced the invalid custom-program boundary where two 30-second segments could total one minute but could not expand to per-minute targets safely.

## GREEN

The catalog now preserves that recovery minute, and `ProgramDefinition` rejects every segment whose duration is not a whole number of minutes. The same command now reports:

```text
PASS BuiltInCatalogContainsTheTwelvePrograms
PASS CsvFixtureMatchesEveryExpandedTarget
PASS StableIdsSupportListingAndLookup
PASS TargetLookupUsesHalfOpenFiniteIntervals
PASS ExpandedTargetsAreReadOnly
PASS CustomProgramsValidateAndExpand
PASS InvalidProgramInputsAreRejected
PASS SpeedConversionUsesExactMphFactor
Ran 8 tests; 0 failed.
```

The fixture equivalence test compares all 490 rows, including phase, mph, and incline values.

## REFACTOR and package build

After moving tests to `Tests~`, enabling hidden `Build~` output paths, and adding the UPM manifest and sample, the package build command was:

```text
DOTNET_CLI_HOME=/private/tmp/ech-dotnet-home DOTNET_CLI_TELEMETRY_OPTOUT=1 /private/tmp/ech-dotnet/dotnet build unity/com.echelon.programs/Echelon.Programs.csproj --configfile unity/NuGet.Config --no-restore -p:UseSharedCompilation=false
```

Unity Editor and IL2CPP compilation were not run in this workspace because Unity is not installed locally.

The post-refactor commands completed successfully on 2026-09-29:

```text
PASS ... (8 individual tests)
Ran 8 tests; 0 failed.

Echelon.Programs -> .../Build~/bin/Debug/netstandard2.1/Echelon.Programs.dll
Build succeeded.
    0 Warning(s)
    0 Error(s)
```

The final Release build was also run with warnings treated as errors:

```text
DOTNET_CLI_HOME=/private/tmp/ech-dotnet-home DOTNET_CLI_TELEMETRY_OPTOUT=1 /private/tmp/ech-dotnet/dotnet build unity/com.echelon.programs/Echelon.Programs.csproj -c Release --no-restore -p:UseSharedCompilation=false -warnaserror
Echelon.Programs -> .../Build~/bin/Release/netstandard2.1/Echelon.Programs.dll
Build succeeded.
    0 Warning(s)
    0 Error(s)
```

The Release test runner was rerun with `-warnaserror`; it reported the same eight `PASS` lines and `Ran 8 tests; 0 failed.`
