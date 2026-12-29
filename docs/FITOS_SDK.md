# FitOS equipment SDK boundary

The app links the FitOS Equipment SDK **API v5** release archive. API v1 is
still the minimum host version the read path accepts (`FITOS_API_VERSION = 1`);
newer hosts use the same backward-compatible read path.

- Gradle artifact: `app/libs/FitOSEquipmentSDK-v5.aar` (replaces
  `FitOSEquipmentSDK-v1.aar`)
- Source supplied in this workspace: `AIDL/FitOSEquipmentSDK-AIDL-v5.zip`,
  inner file `FitOSEquipmentSDK-AIDL-v5/FitOSEquipmentSDK-release.aar`
- SHA-256: `c0f8af7db208f550130e4414e5bad8fd3b093a64331d3b1ab570d5941db83067`
- API guide: `FitOS-Equipment-SDK-Integration-Guide-v5.html` in the same zip
- Host package: `com.ucare.fitos`
- SDK `API_VERSION`: `5`

The application manifest declares the `<queries>` package visibility entry the
API guide requires for target SDK 30 and higher. Since API v4 the guide says no
permission is needed (FitOS admits an app by package name and signing
certificate SHA-256, registered with the FitOS team); the
`com.ucare.fitos.permission.EQUIPMENT_SERVICE` declaration is kept because the
SDK keeps it "for compatibility" and API v1 hosts may still check it.
This increment consumes only connection, state, limits, and telemetry reads;
workout and equipment-control methods remain outside the application boundary.

The app displays snapshot distance in `KM` when `EquipmentState.isMetric` is
true and `MI` otherwise, and displays calories as `KCAL`. FitOS documents the
console-unit behavior for snapshots via `isMetric`; the exact distance source
semantics should still be confirmed with FitOS before production release.

The adapter reports the service as unavailable when no service callback arrives
within five seconds, and marks a ready telemetry stream stale when the host
timestamp is at least three seconds old. These are conservative app-side
read-state thresholds, not FitOS host guarantees.

The supplied artifact does not contain independent release metadata or a
license notice. FitOS release/version and redistribution terms remain an open
release-readiness question.

## SDK upgrade v1 -> v5 (2026-12-15)

The code was written against the v1 archive. The v4 and v5 archives were
compared with `javap -p -constants` on `classes.jar` and a diff of the bundled
`.aidl` files and integration guides. Manifest, ProGuard rules and minSdk (23)
are unchanged across all three.

| Version | Interface change | How this app handles it |
| --- | --- | --- |
| v2-v3 | `startRecordedSession()`, `endRecordedSession(boolean)`, `setHeartRate(int)` (recording, authorised apps only) | Not used. The app is read-only; recording is outside the approved boundary. |
| v4 | `EquipmentServiceClient.Callback.onServiceUnavailable(int)`, `UNAVAILABLE_DISABLED = 1`, `UNAVAILABLE_NOT_ALLOWED = 2`; the helper unbinds and stops retrying instead of calling `onServiceConnected()` | Forwarded through `FitOsClientCallback.onServiceUnavailable`. The adapter publishes `ServiceUnavailable` with a reason at once instead of waiting for the 5 s connect timeout. |
| v4 | `TYPE_ELLIPTICAL = "Elliptical"`; four elliptical resistance/incline range fields at the end of `EquipmentLimits` | Elliptical maps to `EquipmentType.UNKNOWN`; elliptical ranges are not read. The console only drives treadmill features. |
| v4 | `META_DATA_CLIENT_API_VERSION = "com.ucare.fitos.equipment_sdk.client_api_version"` | Not declared. The guide does not document it and the SDK client never reads it; open question for FitOS. |
| v4 | Guide: no permission needs to be declared | Permission kept, see above. |
| v5 | `saveFitnessResult(FitnessResult)`, `getFitnessResult()`, `checkFitnessResultAccess(boolean)`, `FitnessResult` parcelable, `FITNESS_RESULT_*` codes, `FITNESS_PROTOCOL_*` names (authorised apps only) | `getFitnessResult()` is read fresh per setup/session start via `FitnessResultSource` (`FitOsEquipmentAdapter`) on API v5+ hosts to personalize program intensity, safety caps, Zone 2 HR defaults, and 5K Ready baseline pace (with walk-safe Ebbeling protection and 90-day staleness dampening). Saving/writing remains unused. |
| v5 (behaviour) | `hr = "0"` means no heart rate: no source, strap lost, or no new sample for 5 s; HR is pushed while the machine is stopped | `FitOsPayloadMapper` maps `"0"` to `heartRateBpm = null` (unavailable), never 0 bpm. Pushes never start a workout: the app sends no control commands. |
| v5 (guide) | Row `speed` is m/s and `distance` metres; Stairmill `speed` is climb rate and `distance` floors; neither follows `isMetric` | Speed and distance are dropped (`null`) for Row and Stairmill rather than mislabelled as km/h or mph. |
| v5 (behaviour) | Host stops a treadmill belt the app started or sped up when the app leaves | No impact: the app never calls `startWorkout()` or `setSpeed()`. Needed before any control increment: keep the screen on and stay bound while a workout runs. |

## Zone 2 HR advisory contract (preview only)

The v1 integration guide was the source for these API facts; the v5 guide
(`AIDL/FitOSEquipmentSDK-AIDL-v5.zip`) confirms them and adds the `"0"` rule:

- `EquipmentSnapshot.hr` is a display `String` containing BPM. It may be empty
  or otherwise not parseable, so the domain treats missing or invalid values as
  unavailable rather than guessing a value. From API v5, `"0"` also means no
  heart rate, so it is mapped to unavailable too.
- `EquipmentSnapshot.elapsedRealtimeMillis` is the host's
  `SystemClock.elapsedRealtime()` value. It is the timestamp used for sample
  age, freshness, and gaps between callbacks.
- `onEquipmentDataChanged` arrives roughly once per second while the equipment
  reports, with field changes within one machine tick conflated into one push.

The Zone 2 domain contract accepts only a positive, ordered target range that
the user has confirmed (`USER_CONFIRMED`); it does not derive a zone from age,
maximum heart rate, or a medical formula. Evaluation uses caller-provided
`nowElapsedRealtimeMillis` and `staleAfterMillis`, inclusive lower/upper
thresholds, and marks a sample as `HR_SIGNAL_LOST` when its age is at least the
stale threshold. Results are explicitly `PREVIEW_ONLY` and `ADVISORY_ONLY`:
each evaluated result snapshots the current BPM and the complete target range
so a stale sample cannot be paired later with a different target.
They may suggest incline, suggest reducing effort with manual-stop
availability, hold, or make no adjustment in manual mode. They contain no
motor setpoint, speed/incline command, command acknowledgement, or automatic
control operation.

FitOS does not provide target-zone ownership, hysteresis semantics, or medical
formula approval. The domain therefore labels this behavior
`DIRECT_THRESHOLD_PREVIEW` and `NO_HYSTERESIS_APPROVED`; those product and
safety decisions remain open for customer/FitOS confirmation.
