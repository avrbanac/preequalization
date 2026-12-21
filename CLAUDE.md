# CLAUDE.md

Guidance for Claude Code when working in this repository.

## What this is

A Java library that parses **DOCSIS 2.0 / 3.0 upstream pre-equalization (PreEq) strings** from cable modems and computes line-quality KPIs from them. The strings are collected over SNMP (`docsIfCmStatusEqualizationData`, `docsIf3CmStatusUsTable`, and the CMTS equivalents). A small JavaFX app is included to test the library visually. The project is MIT-licensed. The author says in the README that they are not a DOCSIS expert, and several algorithms are empirical or were reverse-engineered from third-party CableLabs tooling.

Scope is deliberately narrow: only the **24-tap, 1-coefficient-per-symbol** format is supported. DOCSIS 1.x (T/2, T/4 spacing) and 3.1 are out of scope.

## Build & run

Maven multi-module project, Java 11 target. The repo has no Maven wrapper, so you need `mvn` on PATH.

```bash
mvn clean install                 # build lib + app, run tests
mvn -pl lib test                  # lib tests only
mvn -pl lib test -Dtest=PreEqDataTest#testTDR   # single test method
cd app && mvn clean javafx:run    # run the JavaFX test app (lib must be installed first)
```

- The app needs the JavaFX runtime. Use `javafx:run`; launching `PreEqualizationApplication` directly from the IDE fails unless the JavaFX SDK modules are passed as VM options (see `app/README.md`).
- Surefire is pinned to 3.5.4 in the root `pluginManagement` (older Maven defaults to surefire 2.12.x, which silently skips JUnit 5 tests). JUnit is test-scoped.
- Javadoc lint is clean for both modules: `mvn -pl lib javadoc:javadoc -Ddoclint=all` must report no warnings or errors. Class-level Javadoc headings start at `<h2>` (JDK 17 doclint rejects `<h3>`).

## Versioning & changelog

- The version is hardcoded in **four places** and must be bumped together: root `pom.xml`, `lib/pom.xml` (parent), `app/pom.xml` (parent **and** the `lib` dependency version). `${revision}` was removed in v0.3.1 because it caused build problems.
- The app's version label comes from `app/src/main/resources/app.properties`, filtered by Maven (`${project.version}`); never hardcode it.
- Every change gets an entry in `CHANGELOG.md` (Keep a Changelog style; sections Added / Fixed / Removed / Tested). The entry goes under a new `## vX.Y.Z @avrbanac` header, and lib and app share one changelog.
- `## Unreleased / TODO` in the CHANGELOG holds planned work (the correlation algorithm was implemented in v0.7.0).

## Architecture

```
lib/  hr.avrbanac.docsis.lib
├── PreEqException          RuntimeException; static singleton instances per ErrorClass + String-wrapping ctor
├── struct/                 parsing + key metrics
│   ├── PreEqData           = PreEqHeader + PreEqMetrics + coefficients
│   ├── DefaultPreEqData    the only impl: 24 taps, ALL metrics computed eagerly in the constructor
│   ├── Coefficient
│   └── DefaultCoefficient  4 bytes -> (real, imag), 3- or 4-nibble 2's complement decoding
├── analysis/
│   ├── PreEqAnalysis       FFT -> ICFR (lazy + cached), echo estimate / TDR, Signature factory
│   ├── TdrMethod           BAND_LIMITED (default, sinc interpolation of complex taps) / CABLELABS_PARABOLIC (PNMP 6.6.4)
│   ├── EchoEstimate        echo delay in T + resolved flag; -> ns / meters for a ChannelWidth
│   ├── PreEqResponseSummary amplitude + group delay mean / slope / ripple of the equalizer response (DOCSIS 3.1 summary values)
│   ├── Signature           micro-reflection level (ICFR ripple, PNMP App. IV), severity, delay (from EchoEstimate)
│   ├── ChannelWidth        CW_US_3_2 / CW_US_6_4 (symbol rate, period, max delay), VoP=0.87, c
│   ├── MicroReflectionSeverity(+Threshold)  GOOD/MARGINAL/BAD × LOW/MEDIUM(CableLabs)/HIGH
│   ├── MicroReflectionBound DOCSIS PHY Table 5-2 echo limits by delay (-10/-20/-30 dBc at ≤0.5/≤1.0/>1.0 µs)
│   ├── PreEqFFTInputFormat FIRST_TAP_FIRST_POINT (default) / MAIN_TAP_MIDDLE (PNMP 6.5.2); same magnitude, output half-swapped
│   ├── PreEqCorrelation    CM signature matching (PNMP 6.7.6.2 FD division): compare, matchMatrix, groups; CorrelationResult
│   └── CorrelationBond     NONE / WEAK (≥18 dB) / STRONG (≥25 dB) match
└── util/
    ├── MathUtility         parabolicPeak (PNMP 6.6.4, evenly spaced points only), bandLimitedValue / sinc, FFT size, TDR speed factor
    └── ParsingUtility      hex<->bytes, input validation, metrics pretty-print

app/  hr.avrbanac.docsis.app   (OpenJFX 17.0.21, FXML; 17 is the last line that runs on Java 11)
├── PreEqualizationApplication  entry point; loads /views/preeq-view.fxml
├── PreEqualizationController   single controller; onCalculateClick() drives everything
├── TapBarChart                 StackedBarChart subclass (patches JavaFX's "negative" CSS class); red line = PHY bound per channel width
├── ICFRLineChart               ICFR plot, numeric MHz x-axis from getInChannelFrequencyResponseFrequencies (span = symbol rate)
├── TableCoefficient            table row POJO
└── PreEqAppConfiguration       window size (1440×900, min 1024×768, resizable), title, resource paths (constants)
```

### Data flow

`raw string` → `DefaultPreEqData(String)` (normalize: lowercase, strip `:` and spaces; validate 200 hex chars; header bytes per RFC 4546 = main tap index (must be 2..23), taps per symbol (must be 1), forward tap count (must be 24), reverse tap count (must be 0); decode coefficients; compute metrics) → `PreEqAnalysis(preEqData)` → `getInChannelFrequencyResponseMagnitude()` / `getEchoEstimate(nearTaps, onlyFar[, method])` / `getTDR(channelWidth, nearTaps, onlyFar[, method])` / `getSignature(channelWidth[, threshold])`.

### Key metrics (all on `PreEqMetrics`)
Energy values are `long`: MTE, MTNA, MTNE, preMTE, postMTE, TTE. Ratio values are `double` in dB: MTC, MTR, NMTER, preMTTER, postMTTER, PPESR, PPTSR. Field naming uses a type prefix: `lXXX` for long and `dXXX` for double.

## Conventions & gotchas

- **Tap index vs array index**: `getMainTapIndex()` and `Coefficient.getIndex()` are 1-based tap numbers. Use `index - 1` to access the list. Getting this wrong is the most common source of off-by-one bugs here.
- **Nibble encoding** is decided once per string in `DefaultPreEqData.is3NibbleEncoding`. A string uses 3-nibble decoding only if no coefficient's leading nibble is set; otherwise it uses 4-nibble decoding (CableLabs CM-GL-PNMP-V03 §6.2). The mask `0xF0` is applied to the upper byte of each value; until v0.4.1 it was `0xF000` against a sign-extended `byte`, which misread MTNA-32767 strings.
- **MTNA** (`calculateMTNA`) is the amplitude class 2ⁿ−1 nearest to √TTE on a log scale (n = round(log₂ √TTE), clamped to 9..15, i.e. 511..32767). Until v0.5.1 it rounded *up*, so √TTE just above 2ⁿ jumped a class (×2, 6 dB). MTNA scales the ICFR level and the nominal tap ratios; MTR/MTC and the other ratios don't use it. `EchoChannelGenerator.Normalization` builds strings for both CM conventions (main tap at full amplitude / total energy = amplitude²).
- A clean string (main tap only) is valid: ratios go to their ±100 dB limits, the echo estimate is `EchoEstimate.noEcho` (`isPresent()` false) and `Signature.hasEcho()` is false. Main tap index must be 2..23 (`MAIN_TAP_INDEX_OUT_OF_RANGE`), because PPTSR and the pre/post metrics need taps on both sides. All non-`PreEqException` errors are wrapped into `PreEqException`.
- The `PreEqException` constants are **shared singleton instances** with a fixed stack trace. Don't rely on their stack traces. Add new error types as an `ErrorClass` entry plus a static constant.
- **Echo delay / TDR** (v0.5.0): delays are in symbol periods T inside `EchoEstimate`; distance = delay × c × 0.87 / symRate / 2 (round trip, PNMP 6.6.2). Echoes estimated below 0.9 T are `resolved = false` with a nominal 1 T delay; show them as an upper bound. Measured accuracy of `BAND_LIMITED` (ground-truth tests): ≤ 0.12 T for 0.9–1.5 T, ≤ 0.08 T beyond. Never interpolate unevenly spaced points with `parabolicPeak` (that was the pre-0.5.0 TDR bug).
- **ICFR frequency axis**: T-spaced taps span one **symbol rate** (±2.56 MHz in a 6.4 MHz channel), not the channel width; point k is at (k − N/2)·Rs/N (`getInChannelFrequencyResponseFrequencies`). An echo of τ T gives a ripple period of Rs/τ.
- **Near vs far echoes** are defined by delay in time, not tap count: `MicroReflectionBound` (PHY Table 5-2). One T is 195 ns at 6.4 MHz but 391 ns at 3.2 MHz. The `nearPostMainTapCount` parameter of `getEchoEstimate` / `getTDR` only matters with `onlyFarReflections = true`; everything else passes 0.
- **Response summary** (`getResponseSummary`): computed with the main tap at t = 0 (group delay relative to the main path), flat band only (|f| ≤ 0.375 Rs). Values describe the *equalizer*; the channel is the inverse (slopes have the opposite sign). `EchoChannelGenerator.fromChannelResponse(H(f))` builds ground-truth strings for any channel response.
- `Signature` delay comes from `getEchoEstimate(0, false)`; the micro-reflection level comes from the peak-to-peak ripple of a zero-padded **256-point** ICFR (`getInChannelFrequencyResponseMagnitude(256)`). The default 32-point ICFR (app chart, `TestBook` arrays) undersamples the ripple of echoes beyond a few T, so never derive levels from it.
- The code style keeps `final` on all parameters and locals where possible. Constructor parameters go one per line. Every public method and class gets full Javadoc; use `{@inheritDoc}` on impls. Javadoc lint is clean again since v0.5.1 (see Build & run); keep it that way.
- Line width is about 140 characters.
- The logging API is SLF4J, backed by log4j2 (`log4j2.xml` in main, `log4j2-test.xml` with a bare `%msg%n` pattern for tests).

## Tests

All lib tests live in `PreEqDataTest` and are **data-driven from `TestBook`**. `TestBook` is a static registry of:
- `TestPreEqStructure` (built with a Builder): input string, expected header, long metrics, dB metrics rounded to 3 decimals, TDR rounded to 2, the full 32-point ICFR array rounded to 4, and the signature (MR rounded to 3, severity name, delay),
- `TestCoefficientStructure`: raw bytes → expected real/imag,
- `TestParabolicInterpolation`: three evenly spaced points → expected x of `MathUtility.parabolicPeak` (CableLabs example 9.8125).
- `TestPreEqDecoding`, `TestPreEqError`: 3/4-nibble decoding cases and invalid strings → expected `ErrorClass`.
- `TestEcho`: ground-truth echoes for `EchoChannelGenerator` (MR level / severity, echo delay, sub-symbol echoes).
- `TestCorrelation` + grouping CMs: CM response matching (closed form 10·log((1−|a|²)/|b−a|²) for the same echo delay; in-home echoes with close-in zeroing).
- `TestChannel`: channels (H(f)) for `testAmplitudeInvariance` — ratio metrics must not depend on amplitude class (511…32767), normalization or 3/4-nibble encoding (`EchoChannelGenerator.Encoding`); metrics below the ~−48 dB quantization floor of a 511 CM are skipped.

To add coverage, add a new entry to `TestBook` instead of writing a new test method.

**Source of truth.** Correctness is judged against the CableLabs documentation in `docs/references` (mainly CM-GL-PNMP-V03) and physics, not against past outputs. The existing real-world `TestBook` values came from the code itself or from a third-party pre-eq tool that is known to be buggy (non-deterministic results). Treat them as **unverified regression values**; the TDR value is explicitly marked as such. Prefer synthetic test strings with known ground truth: `EchoChannelGenerator` (test scope) builds a pre-eq string from a single echo of given delay (in T, fractional allowed), level (dB) and phase; `TestEcho` entries in `TestBook` use it. An expected value may change when the new value is backed by a doc section or a physics argument; cite it in the CHANGELOG.

The app has no tests.
