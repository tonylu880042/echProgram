# Design System: Echelon Console / Runline

## 1. Visual Theme & Atmosphere

An industrial, night-time Android treadmill console: cockpit-dense but legible,
calibrated for a user who is moving and needs to understand the next decision in
under a second. The visual language is **dark control-room utility** with
measured glow-free blue focus, crisp telemetry lines, and intentional negative
space around the current workout state.

- Density: **8/10 — Cockpit Dense** for live workout screens; **6/10** for the
  goal library so the customer can scan without decoding firmware labels.
- Variance: **6/10 — Offset Asymmetric**. Use a left rail, an asymmetric hero
  composition, and one dominant current-state panel; never a centered marketing
  hero.
- Motion: **5/10 — Fluid Compose**. Motion communicates treadmill state and control
  feedback; it never competes with the workout.
- Material: thin structural rules, matte charcoal surfaces, compact telemetry
  labels, and rounded cards (13dp) holding smaller-radius controls (9dp). This is
  hardware software, not a wellness scrapbook. The running workout uses the same surfaces and
  thin edges, with larger values and controls (see Buttons and controls).

The customer’s goal is always the first readable noun. Use the four hero
promises from the concept: **FAT BURN**, **GLUTE BLAST**, **VERTICAL**, and
**SURPRISE ME**. “Fat Burn” describes sustained calorie-burning effort; it does
not promise a unique physiological effect.

`design/idea.png` is the primary 12-screen storyboard. `design/home2.png`
refines the goal-first Programs landing screen, `design/home.png` refines the
Fat Burn detail/configuration screen, and `design/profile.png` refines the
profile-chart language. These references are visual inputs only; the shipped
runtime is a landscape Android/Compose console and must preserve touch targets,
system insets, and accessibility semantics.

## 2. Color Palette & Roles

The palette follows the client's Zeplin project "HIIT" (Programs, P01–P31). Its
tokens live in `presentation/ConsoleChrome.kt`; screens use the tokens, never
their own hex values. Blue is the one interactive accent. Green, amber, and red
carry status only and are never decoration.

- **Canvas** (`#0F1115`) — page background; never pure black.
- **Card** (`#1A1D22`) — cards and panels, with a 1dp `#282C34` edge.
- **Control** (`#21252C`) — secondary buttons, unselected options, input wells,
  back button, with a 1dp `#313640` edge.
- **Primary Text** (`#FFFFFF`), **Secondary Text** (`#B5BCC8`), **Muted Text**
  (`#8A929E`) — values, supporting copy and clock, captions.
- **Blue** (`#1282F6`) — chart marks, progress, and the header status dot.
- **Sky** (`#7CB9F5`) — the accent when it is text: highlighted values, primary
  button and selected-option labels.
- **Action Fill** (`#1D4368`, edge `#2A6296`) — primary buttons.
- **Bar Fill** (`#1E4469`) — low-effort and completed chart bars.
- **Track** (`#252931`) — the unfilled part of a progress bar.
- **Disabled** (`#16191E`, edge `#242831`, text `#565D68`) — controls that cannot be
  used now.
- **Selected Fill** (`#1A3A59`, edge `#2A6296`) — chosen option, `NOW` rows.
- **Amber** (`#F4C779` on `#332613`, edge `#8F6524`) — notices and countdowns.
- **Red** (`#E06C65` on `#3A2224`, edge `#593135`) — errors, stop, end, exit.
- **Green** (`#4ADE80`) — completed status.

Supporting lines inside an amber notice use Secondary Text. Text on each fill,
except Disabled, keeps at least 4.5:1 contrast (`ConsoleChromeTest`). Do not
use gradients, glows, pure black, or tinted gray surfaces. If a workout chart
has two metrics, use line style, opacity, dash pattern, and a labeled legend
before introducing another color.

## 3. Typography Rules

- **All text:** the Android system `sans-serif` (Roboto), which matches the client
  design. No font files are bundled.
- **Workout values:** bold and proportional, never monospace. The shared frame
  turns on tabular numerals so changing values do not shift.
- **Body / controls:** 14–16sp minimum, 65ch maximum for explanatory copy.
- **Captions and card titles:** `ConsoleLabel`, uppercase 13sp medium with 1.1sp
  letter spacing, and clear unit suffixes.
- Headings use weight and contrast for hierarchy. Never solve hierarchy with a
  huge all-caps headline or six-line wraps.
- Use sentence case for explanatory copy, Title Case for action buttons (`Start
  Workout`), and concise all-caps only for screen titles and console labels (`TIME REMAINING`, `NEXT UP`, `EFFORT`).

`Inter` is banned for this system. Generic serif fonts are banned in the
console. Minimum body size is 14sp; minimum interactive label size is 12sp.

## 4. Component Stylings

### Page header

`ConsoleScaffold` draws it: a 44dp rounded back button at the left, the uppercase
screen title centred with a status dot, the program name below it, and the clock
at the right. There is no full-width bar. Screens do not repeat the title in
their content. The dot is blue normally, green when a workout is complete, and red
when it was stopped. A running workout has no back button.

### Navigation rail

The supported console landscape uses a 64dp left rail with line icons, an active
blue rule, and a text label visible on the goal library. A narrow Android window
uses a 44dp+ top bar or a labeled menu; never hide the current location behind
an unlabeled icon. A running workout is full-screen and hides the rail so a
moving user cannot switch pages by accident (see `docs/LIVE_WORKOUT_V2.md`).

### Goal and program tiles

Use an asymmetric grid: one large hero tile may share a row with two compact
tiles, followed by a horizontal program strip on wide screens. Each tile has a
clear title, promise, duration/range metadata, and a low-contrast profile line.
The whole tile is a keyboard target, but its icon is a line icon with an
accessible label — never an emoji. Selected tiles use a 1dp
action-coloured edge; inactive tiles stay neutral.

### Buttons and controls

The action that moves a setup or preview forward is `ConsoleButtonSize.LARGE`
(76dp, 26sp). The other sizes are `REGULAR` 44dp, `POPUP` 58dp, `MEDIUM` 60dp, and
`LIVE` 92dp. A preview closes with `PlanActions`, where accepting is twice as
wide as going back. Icons come from `ConsoleIcon` and never replace the label.
Option labels are Title Case (`More Incline`); summaries keep console capitals.
Setup and preview screens share `ConsoleSetupBody`, `ConsoleNoticeCard`,
`ConsoleLimitsCard`, `PlanSummaryCard`, and `PlanSegmentRow`.

The small chart in `PlanSummaryCard` draws the plan's speed and incline targets.
Generated plans have no effort rating, so never label it as effort.

Use `ConsoleButton` (`PRIMARY`, `SECONDARY`, `DANGER`) and `ConsoleChoiceButton`
for pick-one rows; do not restyle buttons per screen. Primary actions are Action
Fill with Sky text and a thin edge. Secondary actions are Control surfaces.
Selected options are Selected Fill with Sky text and also expose their selected
state to accessibility. During a running
workout every card, ladder row, tag, and button is an opaque fill with a 1dp edge
(`liveSurface`), without dashed lines or gradients. State changes the fill, the
edge, and a text label (`NOW`, `NEXT`, `RESUME`). The colours are listed in
`docs/LIVE_WORKOUT_V2.md` §3.1. Focus uses a 2dp
blue outline with 2dp offset. Every touch target is at least 44×44dp; during a
running workout ladder rows are 64dp high, `−`/`+` are 50dp high, and the
action bar is 92dp tall.

A disabled `ConsoleButton` uses the Disabled colours and is
announced as disabled. Disable a primary action only while a field on the same
screen shows what to correct.

### Dialogs and notices

`ConsoleDialog` (640dp wide) dims the screen with 60% black and asks one question with two equal buttons:
the safe choice on the left, the action on the right. Red is for ending a
workout, amber for everything else. Back always means the safe choice. Use it
only for ending a workout, starting without a treadmill, and a plan that could
not be created.

`ConsoleTopMessage` is for news that needs no answer (a lost connection). It
stays four seconds, is the only surface with a shadow, and never covers the workout controls. `ConsoleEmptyState`
fills a page that has nothing to list, with the one action that helps.

Speed/incline controls show the value first, unit second, and `−`/`+` controls
as labeled buttons. Do not rely on color alone to show an active state.

### Charts and live telemetry

Charts are compact instrument panels with explicit axis units, current marker,
next-segment label, and visible profile. Animate only the trace/marker with
`Modifier.graphicsLayer` translation/alpha; do not animate layout. Important
values stay in the
telemetry column so users never have to infer them from a graph.

### Inputs, switches, and states

Labels sit above controls. Helper text follows the control; errors sit below it
and state what to do next. “Adapt to you” is an explicit switch with `on/off`
text. A rejected entry uses `ConsoleEntryField`: 2dp red edge, one short shake,
and the correction in red right under the field. Loading uses structural skeletons matching the final shape, never a
generic spinner. Empty states explain how to create or save a program. Errors
are inline, concise, and safe: stop/hold commands must be visible when device
state is unknown.

## 5. Layout Principles

- Use a max-width 1440dp console frame with 24–40dp outer padding in the
  supported landscape window.
- Use Compose grid primitives (`LazyVerticalGrid`/`LazyRow`) for major layout.
  Landscape library is a 12-column-inspired grid; live workout is a
  three-column cockpit — incline ladder, a dominant intensity plan with the
  segment timer, speed ladder — above a full-width action bar
  (`docs/LIVE_WORKOUT_V2.md`). 5K Ready, Vertical, Zone 2, and Calorie Target keep
  the same columns: incline steps left, clock and program details centre, speed
  steps right. `LiveActionBar` is shared, so pause and end never move.
- Every element occupies its own spatial zone. Do not overlap text, charts,
  controls, or decorative images.
- Use a left-aligned/asymmetric hero with a single dominant goal action. A
  centered hero and a generic row of three equal cards are prohibited.
- Use 4dp base spacing; common gaps are 8, 12, 16, 24, and 32dp. Keep panel
  padding predictable so the moving user can form muscle memory.
- Full-height surfaces use the Compose window insets and available height; do
  not hard-code a fixed screen height that breaks landscape system bars.
- Charts and controls may scroll only inside a clearly labeled region; page-level
  horizontal overflow is forbidden.

## 6. Responsive Rules

- Treat `WindowWidthSizeClass.Expanded` as the primary landscape console mode.
  At compact/medium widths (or a `BoxWithConstraints` width below 840dp),
  multi-column grids become one column and the telemetry rail moves below the
  current value.
- Preserve the current value, next segment, and stop/end action above the fold
  at every width. Do not make a user scroll to stop a workout.
- Headings choose bounded `TextUnit` tokens from the current window class; body
  text stays at least 14sp. Keep labels short rather than shrinking type.
- Touch targets remain at least 44×44dp; adjacent speed/incline controls need an
  8dp separation.
- The expanded rail collapses into a labeled touch menu at narrow widths; no
  icon-only navigation.
- Reduce vertical gaps through window-class spacing tokens (24dp compact,
  32–64dp expanded) while preserving grouping. Honor the Android system
  animator duration scale and an explicit `reducedMotion` presentation flag by
  removing perpetual loops and keeping state changes instantaneous but explicit.

## 7. Motion & Interaction

Timings follow the client's motion pages and live in `ConsoleMotion.kt`. The
main easing is `CubicBezier(0.2, 0.8, 0.2, 1)`.

| Motion | Timing |
| --- | --- |
| Press | shrink to 97% while held, 120ms |
| Chart bars | grow from the bottom, 500ms each, 30ms apart, last one starts by 600ms |
| Progress bars | fill in 700ms, then follow the value over 1s, linear |
| Dialog | dim 200ms, card from 92% in 240ms; out in 160ms |
| Notice | drop 24dp in 320ms, hold 4s, out in 200ms |
| Live dot | fade to 35% and back, 800ms each way; still while paused |
| Rejected entry | one shake, 400ms |

- Draw motion with `graphicsLayer` or in the draw phase; never animate layout.
- Android's "Remove animations" turns all of it off. Loops check the setting
  themselves; one-shot tweens already honor it.
- Never delay a safety control or the primary action. Avoid bouncing, confetti,
  and decoration unrelated to workout progress.

## 8. Anti-Patterns — NEVER DO

- Never use emojis anywhere in UI copy or as icons; use line icons plus text.
- Never use `Inter`, generic serif fonts, or fake brand names.
- Never use pure black (`#000000`), purple/neon gradients, outer glow shadows,
  oversaturated accents, or gradient text.
- Never use centered hero sections, overlapping elements, or a 3-column equal
  card row as the primary information architecture.
- Never use `calc()` percentage hacks for layout or page-level horizontal scroll.
- Never hide stop/end controls, active values, errors, or device safety state.
- Never display fake round achievements such as `99.99%`, `50%`, or an invented
  “new PR” without a real comparison.
- Never use copy clichés such as “Elevate”, “Seamless”, “Unleash”, or “Next-Gen”.
- Never use filler text like “Scroll to explore”, bouncing chevrons, or custom
  mouse cursors.
- Never load broken remote image links or rely on imagery to explain a workout
  state. The console should work as a labeled instrument panel.
