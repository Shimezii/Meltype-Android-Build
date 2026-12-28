# 0.22 runtime audit follow-up (validation only)

Based on the compact audit parent 58c2ca07c5f5667d9c52def211dde48e7a1c3587. Keep the in-flight package-only experiment and release branch unchanged until their results are known.

## Changes
- ReadingIndex: retain UTF-8 TSV bytes and line offsets rather than one String/backing array per row. Binary search uses unsigned UTF-8 prefixes; generated BMP kana order is compatible with the existing ordering. Candidate cost tiers, limits, particle suffixes and canonicalization are unchanged. The stream path avoids constructing a list of every row; the existence check stops on the first hit.
- Detector: open the bundled pronunciation asset as a stream; neither vocabulary nor persistent settings are changed.
- Checks: verify actual stream constructor with CRLF, missing final newline, costs and existence; real-dictionary test reads via the production stream path.
- apply.py: isolate clipboard IME integration to clipboard_ime_patch.py (113 lines moved). Compared original and inlined transformed Python AST, including string constants: identical. Python compilation passed.

## Local results (OpenJDK 21 on Linux, synthetic data)
- Existing Checks passed before and after change; updated Checks passed.
- Differential tests with 49,944 sorted synthetic rows and 20,007 queries: 160,056 comparisons of exact, weak, all and existence results, including stream and collection paths; no mismatches.
- 600,000 rows / 27,000,000-byte synthetic TSV: estimated retained heap after GC 55,969,856 -> 30,383,112 bytes (-45.7%); load 181 -> 87 ms; 90,000 lookups returned identical result counts (76,927). Three 30,000-lookup batches: old 202/194/137 ms, new 128/87/119 ms. Single process per variant, not a controlled Android benchmark; no guarantee of identical real-device timings.
- Remaining validation: full generated CMUdict index, Android/Kotlin compile and actual input smoke, ARM64 real-device RAM/startup, install and signature. Existing dictionary assets and AI model checks still mandatory. No official version bump, signature or release on this branch.

## Further code audit findings (not changed yet)
- CoreWorker sets failed permanently on an exception, so one crash or timeout disables the isolated engine until the IME is recreated. Implement bounded retry/backoff, stale-generation rejection and child cleanup with a controlled process test rather than unlimited retries.
- LocalPrediction encrypts/encodes/writes the whole model on every learn event. Measure queue latency and coalesced writes while preserving clear-generation semantics, durability and encryption.
- PreferenceMemory hashes multiple fields per candidate and sorts the entire bounded map on every learn. Profile and preserve key format and learning compatibility before changing caching or eviction.
- Lab.enrichInternal and enrichStateless share portions of candidate generation but differ in context, privacy, ranking and limits. Keep the READ_ONLY path free of learned preferences, surrounding text, shortcuts, metrics and core requests when extracting common code.
- Lab.mergeCandidates repeatedly normalizes the same input in partition; hoist into a single normalization in a later behavior-preserving pass.
- EnglishIndex uses repeated regex compilation and edit-string allocations; profile before replacing the trie/search.
- Live stores two unbounded maps for a composition. Bound by composition lifetime and retain valid deletion prefixes; test mid-composition edits.
- Clipboard built-in UI and floating implementation remain large; split independently after the package-only experiment. No model, dictionary, native library or dependency removal until runtime coverage is known.
