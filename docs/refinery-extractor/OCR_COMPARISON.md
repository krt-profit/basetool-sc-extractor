# Refinery OCR comparison

## Default extraction

[SetupLayout](../../src/main/kotlin/com/basetool/bpextractor/refinery/SetupLayout.kt)
uses the SETUP headers to find column positions. [SetupOcr](../../src/main/kotlin/com/basetool/bpextractor/refinery/SetupOcr.kt)
reads text with bundled PP-OCRv6 Small, retries missed cells at different heights and
uses the switch position when a positive yield does not establish selection.
[OcrAssistance](../../src/main/kotlin/com/basetool/bpextractor/refinery/OcrAssistance.kt)
sends uncertain panels only to explicitly selected readers. A matching row and
numeric evidence are required to fill a missing cell. An unreadable panel may be
recovered as a whole. Both cases retain a review warning.

[PaddleOCR-VL 1.8](https://huggingface.co/PaddlePaddle/PaddleOCR-VL-1.8)
can transcribe the panel with its OCR prompt. In a local Transformers comparison
the output omitted switch state, occasionally lost a table on a wide capture
and required more inference time than either Qwen reader. The table prompt also
left switch cells empty in the sample. Embedding this model would require a
separate parser, switch detection and validation of the chosen inference backend.
The app does not download it.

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
to veto some repairs. Positional rereads can also supply evidence for a missed cell.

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

## Diagnostic VLM-first comparisons

- [NumericTable](../../src/main/kotlin/com/basetool/bpextractor/refinery/NumericTable.kt)
  retries an isolated missing cell using its row neighbours and at least two
  column positions. For a missed middle cell, [CellGeometry](../../src/main/kotlin/com/basetool/bpextractor/refinery/CellGeometry.kt)
  interpolates the upper and lower edges when the adjacent boxes agree on the tilt.
  This is a local approximation to [quadrilateral rectification](https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/adapter-ocr/src/detection/crop.rs#L11-L53).
  Short dashes do not trigger a retry. The raw OCR
  grid stays available for runtime comparisons. [RowAlignment](../../src/main/kotlin/com/basetool/bpextractor/refinery/RowAlignment.kt)
  uses an adjacent row and another matching value to distinguish equal quantities.
- [DigitOcr](../../src/main/kotlin/com/basetool/bpextractor/refinery/DigitOcr.kt) retains
  symbol intervals, including non-digits, using the unpadded width. Like Tallyline's
  [CTC decoder](https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/adapter-ocr/src/ctc.rs#L16-L65)
  it separates identical symbols divided by a blank.
  [DigitEvidence](../../src/main/kotlin/com/basetool/bpextractor/refinery/DigitEvidence.kt)
  checks that the intervals align with the fixed-pitch text and compares the two
  interior minima of each disputed zero or eight. Each position must be clear.
  Quality needs a matching quantity and positive yield. An inert quantity needs a
  unique alternative and a neighbouring row from the same capture. A correction
  lowers confidence and raises a review warning.
- [QuotedRowRepair](../../src/main/kotlin/com/basetool/bpextractor/refinery/QuotedRowRepair.kt)
  checks a single disputed digit in a quoted, enabled row. With verification enabled,
  the verifier and OCR must
  agree on quality, quantity and yield. A changed quantity also needs a unique OCR
  candidate anchored by a neighbouring row. At least one other OCR-confirmed batch of
  the same material must be at least as large as both readings unless a stable yield recheck applies. Every such batch must
  predict the proposed yield within 1.5 units and miss the original by more than two.
  A contradictory glyph blocks the correction. A shortfall against the header alone
  cannot establish an error because the list can extend beyond the screenshot.
- With either one or two readers, [CellRecheck](../../src/main/kotlin/com/basetool/bpextractor/refinery/CellRecheck.kt)
  tests whether the same OCR reading survives a contrast change and a padded crop.
  These reads measure stability and count as one OCR source. A unique quantity and
  an adjacent matching row anchor the cells. Both amounts must match after other
  repairs before a three-digit quality can change. A visible `--` can confirm that
  the yield is absent. Amount changes require unchanged quality and the same rate
  checks as above. For yield alone, the reference batch may be as small as one third
  of the target batch. Corrections lower confidence and raise `OCR_RECHECKED`.
- At a scroll boundary two distinct matching quality and quantity pairs can anchor
  a clipped inert row with conflicting zero and eight readings. The disagreement
  stays visible in review.
- [ScrollCoverage](../../src/main/kotlin/com/basetool/bpextractor/refinery/ScrollCoverage.kt)
  compares the [visible intervals](https://github.com/tallyline-sc/tallyline/blob/696c4c88f8457e6ed5e8f480d69612e328a817ad/crates/recognition/src/scroll_coverage.rs#L128-L179)
  of the captures. Missing starts, ends and gaps between disjoint fragments
  trigger a warning when the uncovered interval exceeds one row plus tolerance.
  Dim tracks need the expected vertical extent at the right edge of the panel.
  When a bright track fades along its right edge, adjacent columns must agree on
  the thumb's pixel position. A majority of columns must span the thumb, and a
  majority of those must support each track endpoint.
  A weak or inconsistent signal leaves coverage unknown. No rows are invented.
- [MaterialNames](../../src/main/kotlin/com/basetool/bpextractor/refinery/MaterialNames.kt)
  accepts spacing and repetition repairs only for a unique known ore. The vocabulary
  comes from the [commodity catalogue](https://api.star-citizen.wiki/commodities).
  The reader preserves clipped names, including visible suffixes.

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

For further comparisons, freeze the VLM answers and replay each candidate through
[`OcrCandidateEval`](../../src/test/kotlin/com/basetool/bpextractor/refinery/OcrCandidateEval.kt)
both with and without the verification model. Split by order so overlapping screenshots
stay together. Compare exact rows, wrong accepted cells, abstentions, false review flags,
missing rows and latency per order. Check every changed value against the source pixels.
Keep the private corpus outside the repository. Adopt a change only if it recovers useful
values without adding incorrect accepted values on held-out orders.

The development set used for tuning cannot estimate accuracy on held-out orders.
The external comparisons use published source and reported results. Neither external application
was run. No third-party code, learned patterns or screenshots were imported.
