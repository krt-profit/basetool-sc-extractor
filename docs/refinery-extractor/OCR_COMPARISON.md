# Refinery OCR comparison

**Recommendation** — Keep PP-OCRv6 Small and the current Ollama defaults. Test a targeted
second read of missing cells first. The detector can miss a number even when the pixels
are legible. A larger recognizer cannot read a crop it never receives.

## What the two readers actually cover

**VerseKit** [locates yield tables](<https://github.com/Xharig/VerseKit/blob/1bc65b75bdd2a76cbbdb0548de8af4a3c5f7918d/crates/versekit-core/src/refinery_scan.rs#L1912-L1983>)
and reads them at several scales and contrasts. Its [row merge](<https://github.com/Xharig/VerseKit/blob/1bc65b75bdd2a76cbbdb0548de8af4a3c5f7918d/crates/versekit-core/src/refinery_scan.rs#L761-L837>)
uses vertical positions and treats competing numeric readings as ambiguous. When a cell
has no detected box it can [reconstruct its position](<https://github.com/Xharig/VerseKit/blob/1bc65b75bdd2a76cbbdb0548de8af4a3c5f7918d/crates/versekit-core/src/refinery_scan.rs#L1609-L1644>)
from neighbouring columns and row height, then try learned digit shapes.

VerseKit [reports](<https://github.com/Xharig/VerseKit/blob/1bc65b75bdd2a76cbbdb0548de8af4a3c5f7918d/CHANGELOG.md#L1236-L1245>) 190 to 207 fully correct rows out of 268
and 13 to 10 incorrect fields across 35 orders after adding digit patterns and positional
rereads. That historical result covers material, quality and yield. Its
[test harness](<https://github.com/Xharig/VerseKit/blob/1bc65b75bdd2a76cbbdb0548de8af4a3c5f7918d/crates/versekit-core/tests/refinery_test_set.rs#L18-L43>) excludes input
quantity and the REFINE switch. The extractor already uses [glyph topology](<../../src/main/kotlin/com/basetool/bpextractor/refinery/GlyphTopology.kt>)
to veto some repairs. The new opportunity is finding evidence for a missing cell.

**Tallyline [PR #152](https://github.com/tallyline-sc/tallyline/pull/152)**, head
`696c4c88`, reads commodity terminals. Its [resolver](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/recognition/src/terminal_resolver.rs#L186-L195>)
excludes refinery terminals. It uses the same [detector and recognizer weights](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/adapter-ocr/assets/small/SHA256SUMS>)
and [ONNX Runtime 1.32.0](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/adapter-ocr/assets/runtime/README.md>).
Its [commodity study](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/docs/research/paddleocr-vl18-corpus.md#L7-L56>)
used 174 prepared panels with 622 complete card appearances. The original parser
recovered 164 exact prices. Revised parsing reached 276, then character-to-image
alignment reached 501 with the same Small output. The preview associated 326 exact
prices with 399 complete candidates. These counts measure different stages.
They do not predict accuracy on refinery orders.

## Experiments in priority order

1. **Find missing cells by position.** [PanelOcr](<../../src/main/kotlin/com/basetool/bpextractor/refinery/PanelOcr.kt#L57-L88>) discards
   nonnumeric boxes and infers three columns from the largest x clusters.
   [OcrCrossCheck](<../../src/main/kotlin/com/basetool/bpextractor/refinery/OcrCrossCheck.kt#L59-L71>) needs a unique quantity to associate a row.
   Retain row coordinates and derive column bounds from reliable neighbours. Try a second
   crop only for a missing or disputed field. Require a unique row match. If quantities
   repeat, compare the surrounding row order and keep ambiguous matches for review.
   A blank yield can be intentional. Never infer zero or force a yield for an OFF row.
   Treat multiple resizes of one crop as one reader.
2. **Preserve digit positions.** [DigitOcr](<../../src/main/kotlin/com/basetool/bpextractor/refinery/DigitOcr.kt#L107-L128>) collapses the
   recognizer output to digits. Retain the frame interval for each emitted symbol,
   including any discarded non-digit. Following Tallyline's [CTC decoder](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/adapter-ocr/src/ctc.rs#L16-L65>),
   project those intervals back onto the crop and compare them with glyph boundaries.
   Use the extractor's dynamic width without right padding. Flag a broken or merged
   digit for review. A low model score alone cannot justify changing a value.
3. **Detect gaps between captures.** [Stitcher](<../../src/main/kotlin/com/basetool/bpextractor/refinery/Stitcher.kt#L42-L49>) appends disjoint
   sequences in input order. If the refinery scrollbar can be measured reliably,
   [compare the visible intervals](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/recognition/src/scroll_coverage.rs#L128-L179>)
   to flag missing starts, ends and intermediate pages. An obscured thumb means unknown
   coverage. Preserve row matching and test overlapping, reversed and duplicate captures.
4. **Rectify tilted cells only where needed.** Compare current rectangular crops with
   [perspective-corrected crops](<https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/adapter-ocr/src/detection/crop.rs#L11-L53>)
   on skewed captures. Require a reliable quadrilateral and retain an unmodified baseline.

## Evaluation

A local `OcrDigestTest` run on six synthetic four-row tables covered a 768 × 1152
baseline, 75% and 125% scale, duplicate quantities, empty yields and shifted quantity
digits. The raw grid contained 99 numeric tokens. All 63 numeric table cells matched
by visual comparison. At 75% the section label 01 became 011. Both occurrences of
quantity 801 were present in the duplicate case, but matching by quantity alone cannot
identify their respective rows. The digest checks the raw grid before association.

A separate local run used the production prompt on the base panel with thinking disabled.
All four installed vision models read the numeric table entries correctly. Qwen3-VL
8B Instruct and Gemma 4 E4B read the OFF switch as ON. Qwen 3.5 9B and Qwen 3.8 27B
read all four switches correctly. These are raw responses before the quoted-yield
correction in `Validation`. One synthetic panel cannot establish a replacement.

For a real comparison, freeze the VLM answers and replay each candidate through
[`OcrCandidateEval`](../../src/test/kotlin/com/basetool/bpextractor/refinery/OcrCandidateEval.kt)
both with and without the verification model. Split by order so overlapping screenshots
stay together. Compare exact rows, wrong accepted cells, abstentions, false review flags,
missing rows and latency per order. Check every changed value against the source pixels.
Keep the private corpus outside the repository. Adopt a change only if it recovers useful
values without adding incorrect accepted values on held-out orders.

This review used published source and reported results. Neither external application
was run. No third-party code, learned patterns or screenshots were imported.
