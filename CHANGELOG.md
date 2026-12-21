# ChangeLog

All notable changes to 'Pre-equalization project' will be documented in this file.

Updates should follow the [Keep a CHANGELOG](http://keepchangelog.com/) principles.

## Unreleased / TODO
- nothing planned

## v0.7.0 @avrbanac - CM response matching (correlation)

### Added
- `PreEqCorrelation`: signature matching of CMs, CableLabs CM-GL-PNMP-V03 6.7.5 / 6.7.6 - frequency domain division method: taps
  zero-padded to 32 with the main tap at index 0, response of CM A divided by CM B, 32-point inverse FFT; the match is the main tap to
  other tap energy ratio (dB) of the quotient, limited to +-100 dB. Optional zeroing of close-in taps (+-n around the main tap) so a
  CM with an additional in-home echo still matches the CMs that share its hardline echo. Amplitude, normalization, encoding and main
  tap position do not matter
- `CorrelationResult` (match dB + `CorrelationBond`): STRONG >= 25 dB (6.7.6.2), WEAK >= 18 dB (Table 21 "good match"), thresholds
  adjustable (`DEFAULT_WEAK_THRESHOLD_DB`, `DEFAULT_STRONG_THRESHOLD_DB`)
- `PreEqCorrelation.matchMatrix(...)`: symmetric match matrix (pairs forced to agree, 6.7.6.1 step 5) and `groups(...)`: CMs without a
  serious echo (MTR >= 25 dB) left out (step 3), then groups formed in list order, each CM removed from the pool once grouped (step 6)
- `testCorrelation` (`TestCorrelation` in `TestBook`): identity, quantization (511 3-nibble vs 32767), main tap 6 vs 8, five closed-form
  cases (same echo delay, echoes a / b: match = 10 log((1 - |a|^2) / |b - a|^2), within 0.2 dB, measured within 0.1 dB), different
  delays, in-home echo with / without close-in zeroing plus a control
- `testCorrelationGroups`: 7 CMs (shared plant echoes, 511 / 1023 / 3-nibble variants, plant + in-home echo, a clean CM, an own echo):
  groups {X}, {Y}, {own echo}, clean CM left out; matrix symmetric

### Changed
- `CorrelationBond` (was a placeholder): Javadoc defines NONE / WEAK / STRONG by the match thresholds

## v0.6.1 @avrbanac - amplitude and encoding coverage

### Added
- `EchoChannelGenerator.Encoding` (test scope): `FOUR_NIBBLE` (default) or `THREE_NIBBLE` (lower 12 bits, leading nibble 0, amplitudes
  up to 2047, CM-GL-PNMP-V03 6.2.2); amplitude / normalization / encoding overloads of `singleEcho` and `fromChannelResponse`

### Tested
- `testAmplitudeInvariance` (`TestChannel` in `TestBook`): 5 channels (echoes at 1.5 / 3.3 / 5.7 T, tilt + echo, linear group delay)
  generated at amplitudes 511 / 1023 / 2047 / 32767, main-tap and total-energy normalization, 4- and 3-nibble encoding (70 strings).
  Every ratio metric (MTC, MTR, NMTER, PreMTTER, PostMTTER, PPESR, PPTSR, micro-reflection level, echo delay, amplitude and group
  delay slope / ripple / mean) must match the 32767 4-nibble reference; tolerances are the measured worst case at 511 plus margin.
  Metrics based on energies below the quantization floor (~-48 dB for a 511 CM) are skipped: pre-main metrics need a reference
  PreMTTER >= -40 dB, the micro-reflection level >= -30 dBc. MTNA must equal the amplitude, and with total-energy normalization TTE
  must equal amplitude^2 within the exact rounding bound (sum of |v| + 0.25 over all coefficient values)
- 3-nibble strings decode to exactly the same coefficients as their 4-nibble twins

## v0.6.0 @avrbanac - DOCSIS PHY micro-reflection bounds

### Added
- `MicroReflectionBound`: upstream single-echo limits the plant is designed for, CM-SP-PHYv3.0 Table 5-2 (-10 dBc up to 0.5 us,
  -20 dBc up to 1.0 us, -30 dBc beyond). The limit depends on the echo delay in time, so the same tap is a different bound per channel
  width (2 T = 391 ns at 6.4 MHz but 781 ns at 3.2 MHz)
- `Signature.getPhyBound()` / `isWithinPhyBound()`: the bound for the echo delay and whether the echo level stays within it
- `PreEqResponseSummary` / `PreEqAnalysis.getResponseSummary(ChannelWidth)`: amplitude and group delay of the equalizer response as
  mean, slope and ripple (peak-to-peak, RMS) - the DOCSIS 3.1 pre-equalization summary values (CM-GL-PNM-3.1-V02 6.2.2) applied to
  the 24-tap equalizer. Group delay = -d(phase) / (2 pi df) with the main tap at t = 0 (pure main tap = 0 ns); ripple = deviation from
  the least-squares slope; flat band only (|f| <= 0.375 Rs). Group delay distortion (CM-GL-PNMP-V03 6.3.12) shows as a group delay
  slope; the equalizer values are the inverse of the channel (opposite sign)
- `EchoChannelGenerator.fromChannelResponse(H(f))` (test scope): channel from a frequency response (raised cosine spectrum x H(f));
  reproduces the time-domain single-echo strings exactly
- `testCleanString`, clean string in `TestRatioLimit` and clean-channel cases in `testResponseSummary`
- `testResponseSummary` (`TestResponseSummary` in `TestBook`): closed-form ground truth in both channel widths - echo ripples
  (group delay p-p = 2 tau r / (1 - r^2), amplitude p-p = 20 log((1 + r) / (1 - r)), within 10 %), amplitude tilt and linear group
  delay slopes (within 2 %), group delay mean of a pure dispersion channel (within 1 ns)
- `testMicroReflectionBoundLookup`, `testPhyBound` (`TestPhyBound` in `TestBook`): 28 generated echoes in both channel widths, half
  within and half above their bound

### Changed
- app window: resizable, opens at 1440 x 900 (was a fixed 1024 x 768), minimum 1024 x 768. The root layout was pinned to its preferred
  size (min / max = USE_PREF_SIZE) and could not follow the window; now it fills it. Table columns share the table width; the metrics
  panel scrolls in a small window instead of clipping
- app: metrics panel shows the equalizer response summary (amplitude mean / slope / ripple p-p, group delay mean / slope / ripple p-p)
  as a second group next to the key metrics
- app: the tap chart draws the PHY bound as a red step line (steps at 0.5 us and 1.0 us converted to taps for the selected channel
  width) instead of the arbitrary -25 / -35 dB lines that stepped after 2 taps; the signature line shows the bound and "within" /
  "EXCEEDED by x dB"
- app: echo estimate requested with near-tap count 0 (was 2); the count only matters with `onlyFarReflections`, so results are
  unchanged

### Fixed
- a clean pre-eq string (main tap only, e.g. from a short reference plant, CM-GL-PNMP-V03 6.5.1) was rejected with "division by
  zero" - obsolete since the ratio metrics are limited to +-100 dB (v0.5.1); now accepted. A flat response gives a micro-reflection
  level of -100 dBc (was log10(0)), and the echo estimate returns `EchoEstimate.noEcho` (`isPresent()` false, delay / distance 0)
  instead of throwing `TDR_CALCULATION_ERROR`, which now only means an empty search region. `Signature.hasEcho()`; the app shows
  "no echo"
- app: tap chart read the tap 16 positions after the tallest bar, which only works for main tap 8 (main tap 13 would index past tap 24
  during layout); the bound line now starts at the real main tap index

## v0.5.1 @avrbanac

### Fixed
- `junit-jupiter-engine` had no test scope and leaked onto the compile / runtime classpath of lib and app (4 JUnit artifacts in the
  app); now `<scope>test</scope>`
- surefire was not pinned: Maven < 3.9 defaults to surefire 2.12.x, which silently skips JUnit 5 tests; pinned to 3.5.4 in the root
  `pluginManagement`
- Javadoc lint (JDK 17 doclint): `<h3>` headings in `DefaultCoefficient` / `DefaultPreEqData` class Javadoc failed the javadoc run
  (now `<h2>`); documented all public constants, enum values, constructors and getters that had no comment (35 warnings -> 0)
- micro-reflection level read up to ~1.9 dB low (e.g. -21.9 dB for a -20 dB echo at 10.7 T, -21.0 dB at 6.4 T): the ICFR ripple was
  sampled with only 32 FFT points, so the true peak / valley of the ripple were missed. `Signature` now uses a zero-padded 256-point
  FFT (CM-GL-PNMP-V03 6.5.2); ground-truth error is within 0.32 dB for 0.9-15 T (worst case next to the main tap), within ~0.1 dB for
  longer echoes. Real test strings: -19.339 -> -19.205 dBc, -10.82 -> -10.745 dBc (same severities)
- dB ratio metrics could be infinite or NaN: no pre-main tap energy gave PPESR / PreMTTER / PPTSR = -Infinity, an empty tap right
  after the main tap gave PPTSR = +Infinity, both neighbours empty gave NaN. Ratios are now limited to +-100 dB (same magnitude as
  the tap energy ratio boundary); a ratio with zero energy on both sides is 0 dB. New public constant
  `DefaultPreEqData.RATIO_DB_LIMIT`
- app: strings that passed the hex / length pre-check but were rejected by the library (e.g. main tap 1, reverse taps, no post-main
  energy) threw an unhandled `PreEqException`; the window kept showing the previous string's results. Now all results are computed
  before the UI is updated, and on error the table, metrics and charts are cleared and the library's message is shown in red. The
  separate pre-check is gone (the library validates hex and length itself), so the input is no longer erased on a typo
- `PreEqFFTInputFormat.MAIN_TAP_MIDDLE` (the CableLabs CM-GL-PNMP-V03 6.5.2 layout, unused by default) had two bugs: taps were mapped
  with `i - mainTapIndex` (correct only for main tap 8 with 32 points; out of bounds for zero-padded sizes) and its output was not
  rotated (band edge instead of channel center at the start). Both fixed; this was the "mixed up" output the old Javadoc described

- MTNA (main tap nominal amplitude) was rounded *up* to the next 2^n - 1 class (with a 0.05% window below it), so sqrt(TTE) just above
  2^n jumped a whole class (factor 2, 6 dB on the ICFR level and the nominal tap ratios). With the main tap at full amplitude, any
  echo of -20 dB or stronger did that (21 of 56 generated cases wrong, e.g. 2047 -> 4095, 32767 -> 65535, which is impossible for
  16-bit coefficients); the real 511 test string was 0.01% from flipping to 1023. Now the class nearest to sqrt(TTE) on a log scale,
  limited to 511..32767 (CM-GL-PNMP-V03 Table 3, RFC 4546 16-bit range). Real test strings unchanged (2047, 511)
- ICFR frequency axis was wrong: the app spread the 32 points evenly over -channel width / 2 .. +channel width / 2 (+-3.2 MHz for
  6.4 MHz). T-spaced taps span one **symbol rate** (5.12 MHz, the rest of the channel width is roll-off) and point N / 2 is the
  channel center, so the axis was ~29 % too wide and 0 MHz fell between points; a 2.4 T echo showed ripple peaks ~2.75 MHz apart
  instead of 5.12 / 2.4 = 2.13 MHz. New `PreEqAnalysis.getInChannelFrequencyResponseFrequencies(ChannelWidth[, points])`
- app: frequency chart showed tick labels only on the lower half (hand-written label hiding fought JavaFX's own); it is now a numeric
  MHz axis (symmetric, 0.5 MHz ticks for 6.4 MHz / 0.25 MHz for 3.2 MHz, 0 always labelled)
- app: version label was hardcoded as "v0.3.3"; it now comes from `app.properties`, filtered by Maven with the project version
### Changed
- error code of `STRING_NOT_BYTE_REPRESENTATION` changed from 2000 to **1001**: it duplicated `COEFFICIENT_MISMATCH_BYTE_SIZE`
  (2000), so callers could not tell the two apart by `getErrorCode()`. Codes now group as 1xxx string input, 2xxx coefficient,
  3xxx header / analysis. Callers that compared against 2000 for non-hex input must use 1001

### Added
- `EchoChannelGenerator.Normalization` (test scope): `MAIN_TAP` (default) or `TOTAL_ENERGY` scaling of generated strings
- `PreEqAnalysis(PreEqData, PreEqFFTInputFormat)` constructor to choose the FFT input layout (default stays `FIRST_TAP_FIRST_POINT`)
- `PreEqAnalysis.getInChannelFrequencyResponseMagnitude(int points)`: ICFR magnitude from a zero-padded FFT of the given size (the
  32-point response used by the app chart is unchanged)

### Tested
- `testErrorCodesUnique`: every `ErrorClass` must have its own error code
- `testIcfrFrequencies`: ICFR spans one symbol rate centered at 0; ripple period of generated echoes = Rs / tau within 1 % (flat band;
  near the band edges the sampled roll-off aliases and shifts fractional-delay ripple by ~2 %)
- `testMtna` (`TestMtna` in `TestBook`): 56 generated strings, amplitudes 511..32767, both CM normalizations, echoes -30..-10 dB
- `testFftLayoutsEquivalent`: both FFT input layouts give identical ICFR magnitudes (main taps 6 / 8 / 13, default and 256 points)
- `testRatioLimits` (`TestRatioLimit` in `TestBook`): dB ratio metrics stay finite for zero-energy edge cases
- micro-reflection ground-truth test now also covers long echoes (7.5-15 T) and uses a 0.35 dB tolerance (was 0.5 dB, short echoes
  only); fails with the old 32-point signature

## v0.5.0 @avrbanac - TDR / echo delay rework

Behaviour change: TDR distances and signature delays differ from v0.4.x. The new method was validated against ground-truth
synthetic echoes (`EchoChannelGenerator`); the old one was not and was wrong for echoes next to the main tap.

### Added
- `TdrMethod`: `BAND_LIMITED` (default) - sinc (Whittaker-Shannon) interpolation of the complex post-main taps with the main tap
  removed, fine-grid search, parabolic refinement on evenly spaced grid points; `CABLELABS_PARABOLIC` - CM-GL-PNMP-V03 6.6.4
  (three taps in dB, local peak required), kept for comparability
- `EchoEstimate`: echo delay in T, `isResolved()`, conversion to ns and to distance for a `ChannelWidth`
- `PreEqAnalysis.getEchoEstimate(...)`, `Signature.isDelayResolved()`
- `MathUtility.parabolicPeak`, `bandLimitedValue`, `sinc`
- ground-truth tests for echo delay (0.9-15 T, error within 0.15 T below 1.5 T and 0.08 T above; CableLabs method within 0.25 T)
  and for sub-symbol echoes (0.3-0.5 T must be reported as not resolved)
- second real-world `TestBook` string (test app default: MTNA 511 CM, echo ~2.6 T, TDR 66.67 m); regression values, key metrics
  hand-checked

### Fixed
- TDR for echoes next to the main tap was ~2x too short (V2 interpolation over a 2-tap gap): e.g. a 1 T echo gave ~13 m instead of
  25.5 m. Real test string: 12.2 m -> 25.82 m
- signature delay was quantized to 32-point FFT bins (e.g. 430 ns for a 293 ns echo) and reported 0 for weaker echoes at 1 T; it now
  comes from the same echo estimate as TDR (real test string: 0 -> 198.0 ns)
- echoes too close to the main tap are now reported as not resolved (nominal 1 T, shown as "<=" in the app) instead of a falsely
  precise value
- app window invisible on Linux (KDE Wayland / XWayland): OpenJFX 11.0.2 set the non-resizable window's min = max size hints to
  1x28 px (thin vertical line); upgraded OpenJFX to 17.0.21 (latest line still supporting Java 11), hints are now 1024x768

### Removed
- `MathUtility.ParabolicInterpolation` (V1 / V2); V1 survives as `MathUtility.parabolicPeak` with evenly spaced points only
- `Signature(double[], ChannelWidth[, threshold])` constructors; `Signature` now takes an `EchoEstimate`
- ICFR peak/valley delay heuristics in `Signature`

## v0.4.1 @avrbanac

### Fixed
- 3-nibble / 4-nibble encoding detection: leading nibble mask was applied to a sign-extended byte (`0xF000`), so only upper bytes
  >= 0x80 were detected; values like `0x7FFF` (MTNA 32767 modems) were decoded as 3-nibble (main tap became -1)
- TDR test expected value changed from 21.96 to 12.2; the old value came from the pre-v0.3.4 TDR algorithm and the test had
  been failing since v0.3.4. 12.2 is a regression value only (current output), NOT a verified result; the TDR method itself
  is under review against CableLabs CM-GL-PNMP-V03

### Changed
- correctness reference is now CableLabs documentation and physics (see `docs/references`); existing test values are treated as
  unverified legacy values

- non-hex characters were silently parsed (`Character.digit` returns -1, it does not throw), so `STRING_NOT_BYTE_REPRESENTATION`
  was never raised; now validated explicitly (also odd length)
- header byte 4 is the number of reverse taps (RFC 4546), not a reserved byte; non-zero value was silently accepted, now rejected
  with new `REVERSE_TAP_COUNT_NOT_SUPPORTED` (3003)
- main tap index was not range-checked; values outside 2..23 failed with internal index-out-of-bounds messages, now rejected with
  new `MAIN_TAP_INDEX_OUT_OF_RANGE` (3004)

### Added
- pre-eq decoding test (`TestPreEqDecoding` in `TestBook`) with synthetic 3-nibble, 4-nibble and MTNA 32767 strings
- invalid pre-eq string test (`TestPreEqError` in `TestBook`) covering every header field, length and non-hex input
- `EchoChannelGenerator` (test scope): builds pre-eq strings with known ground truth from a single-echo channel model (raised
  cosine roll-off 0.25, 24 T-spaced taps, CM-SP-PHYv3.0 6.2.16-17); cross-checked against an independent Python model
- ground-truth micro-reflection test (`TestEcho` in `TestBook`): 63 synthetic echoes (1.5-5.7 T, -15/-21.5/-30 dB, 3 phases);
  MR level within 0.5 dB and CableLabs severity

### Tested
- with ground-truth strings: MR level is accurate (within ~0.1 dB) for 1.5-5.7 T; reads ~1.3 dB low at 8 T; TDR is wrong for
  echoes near the main tap (~0.5 T reported for 0.6-1.25 T); Signature delay is coarse (e.g. 430 ns reported for a 293 ns echo).
  TDR / delay to be reworked in v0.5.0
- reference documentation index (`docs/references`)

## v0.4.0 @avrbanac

### Fixed
- delay calculation

### Tested
- signature with its delay calculation (test base of 1k pre-eq strings)

## v0.3.7 @avrbanac - adding Signature MR delay feature

### Added
- delay for Signature MR

### Fixed
- small changes to Signature class structure
- update to other classes that use Signature
- updated test classes
- updated javadoc for changed classes

## v0.3.6 @avrbanac

### Fixed
- more precise ChannelWidth javadoc
- renamed MinMaxValue Signature's inner class to SignatureArray and added new methods (createTranspondedArray)

### Removed
- unnecessary import from App controller

## v0.3.5 @avrbanac

### Added
- javadoc for packages
- javadoc to methods that were missing documentation
- javadoc to test classes

### Fixed
- organized parabolic interpolation in a way that both algorithms are available for calculation
- app updated to address changes to lib
- javadoc lint errors


## v0.3.4 @avrbanac

### Added
- new parabolic interpolation method in MathUtility (gives better results)
- new method to Coefficient interface (getEnergyRatio - since the one from before is in fact nominal variant)
- documentation info on how to run APP (JavaFX module)

### Fixed
- small changes to app to address lib changes
- renamed Coefficient getEnergyRatio method to getNominalEnergyRatio (since it is calculated with MTNE and not with TTE)
- switched to simpler icons (looks a bit better with small ones)
- TDR calculation fixed (used coefficient imaginary part instead of calculated getEnergyRatio value)
- sanitized TDR results for negative tilt case and inverted concavity case

## v0.3.3 @avrbanac

### Added
- signature structure as basis for the correlation calculation (with micro-reflection and severity)
- micro-reflection severity enums
- app icons (64x64, 32x32, 16x16 sizes)
- some quality of life testing builder methods

### Tested
- new calculations

## v0.3.2 @avrbanac

### Added
- channel width enumeration for TDR analysis
- rounding for app data (table and key metrics)
- TDR calculation (time-domain reflectometry)
- math utility helper class
- selector for channel width
- TDR calculation added to application as another metrics datum
- ICFR now shows correct x-axis values
- now there is a default pre-eq string already entered (faster testing purposes)

### Fixed
- default selection in app is focused on calculate button
- removed additionally added, overlapping graphical elements from custom charts
- MTNA calculation upgraded for cases that went one scale higher than the real values should (new algorithm added and documented)
- unit tests are organized via BookTest class, making it easy to add additional testing by simply adding new tests (values) to arrays

### Tested
- new way of testing: there is a test book with all test data defined in one place
- it is now very easy to add additional test structures to test book using predefined structures

### Removed
- hardcoded values for window definition (width, height, title...); moved to separate configuration class (maybe do the properties file?)

## v0.3.1 @avrbanac

### Fixed
- moved all chart logic from controller to the specific chart class
- simplified chart structure (now generics are defined since type of data is well known)
- line chart x-axis is now properly labeled

### Removed
- revision from parent pom (kept making build problems) versions are now manually maintained

## v0.3.0 @avrbanac - 20220921

App is now functional. It is intended for the use with default implementation of 24 tap pre-eq string. At this point it is unnecessary to
support scaling for large number of taps.

### Fixed
- now using custom linechart and custom stacked barchart (with additional plot elements) instead of original FX versions

## v0.2.3 @avrbanac - corrected app graphs

### Added
- graph coloring

### Fixed
- switched from barchart to stacked barchart so that dB tap graph can be shown in negative values all the way to the zero for the main tap
- fixed broken javafx stacked barchart so that it can correctly show negative values (explained in the FixedStackedBarChart class)
- metrics are shown in hBox with two columns (vBoxes)

## v0.2.2 @avrbanac - not a module anymore, app added

### Added
- complete app view with table (parsed coefficients), metrics, bar chart (taps), and line chart (ICFR)

### Removed
- module-info.java from project

## v0.2.1 @avrbanac - app WIP

### Added
- app FX skeleton with fxml support
- main view (WIP)

### Fixed
- package change from hr.avrbanac.preequalization to hr.avrbanac.docsis to follow groupId.artifactId naming convention

## v0.2.0 @avrbanac - 20220914

Lib is now functional for pre-eq analysis (both 24-tap and ICFR plotting). Check under unreleased section of the readme file for rest of the
functionalities (missing at the moment; part of the roadmap)

## v0.1.0 @avrbanac - WIP

### Added
- documentation skeleton
- common dependencies (log and test)
- general structure and lib package root
- lib log configuration (resources)
- pre-eq exception class and struct package with structure interfaces
- default implementation classes and main parsing logic
- key metrics calculation
- analysys package with fft

### Deprecated
- nothing

### Fixed
- switched from universal 3 nibble coefficient decoding to more complex decoding for modems that use higher than 2047 MTNA
- supported 2 input formats for FFT analysis (main tap in half of the input array and sequential distribution of the taps from 0. pos)

### Removed
- nothing

### Tested
- default coefficient creation
- default pre-eq data creation with structure output
- analysis for pre-eq (FFT) - ICFR

### Security
- nothing