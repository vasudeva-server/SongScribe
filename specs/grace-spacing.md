Here are the tables, derived from `OpticalSpacing` + `GapKind.GRACE_HOST_REST_SS`.

**Setup.** A grace column always stems UP on a 2.8 ss stem (`NoteElement.direction`, `StemMetrics.STEM_LENGTH_SS` × `NotePartScales.GRACE.stemLength()`), so its vertical span is `[pos − 2.8, pos + 0.4]` (0.4 = half the height of a black notehead at `NotePartScales.GRACE.head()`). Relative position below is **host − grace, in staff positions** (1 sp = 0.5 ss); positive = host lower. Full range is −22…+22 (`MIN_STAFF_POSITION_SP` −10 … `MAX_STAFF_POSITION_SP` 12). "Space" = `GRACE_HOST_REST_SS` (2.0 ss) + adjustment — the uncompressed whitespace the spring holds between the grace's charged right ink edge and the host's origin.

## Downstem host

Only `oppositeStemCorrectionSs` fires (grace UP → host DOWN, sign +1, always widening), ramped by `min(overlap / 3.5, 1) × 0.5`. Host span `[pos − 0.5, pos + 3.5]` (natural, unshortened stem).

| Rel. staff pos (sp) | Optical adjustment (ss) | Space, uncompressed (ss) |
| ------------------: | ----------------------: | -----------------------: |
| −22 … −13           | 0                       | 2.000 (16.00 px)         |
| −12                 | +0.043                  | 2.043 (16.34 px)         |
| −11                 | +0.114                  | 2.114 (16.91 px)         |
| −10                 | +0.186                  | 2.186 (17.49 px)         |
| −9                  | +0.257                  | 2.257 (18.06 px)         |
| −8                  | +0.329                  | 2.329 (18.63 px)         |
| −7                  | +0.400                  | 2.400 (19.20 px)         |
| −6                  | +0.457                  | 2.457 (19.66 px)         |
| −5                  | +0.457                  | 2.457 (19.66 px)         |
| −4                  | +0.414                  | 2.414 (19.31 px)         |
| −3                  | +0.343                  | 2.343 (18.74 px)         |
| −2                  | +0.271                  | 2.271 (18.17 px)         |
| −1                  | +0.200                  | 2.200 (17.60 px)         |
| 0                   | +0.129                  | 2.129 (17.03 px)         |
| +1                  | +0.057                  | 2.057 (16.46 px)         |
| +2 … +22            | 0                       | 2.000 (16.00 px)         |

Shape of the curve: `d` is the relative position in ss. From +1 down to −4 the overlap is `0.9 − d` (grace notehead bottom vs. host notehead top), rising as the host climbs. At −5 and −6 the host spans the whole grace column, so the overlap is the full 3.2 ss of that column. From −7 downward it is the host's *stem tip* vs. the grace's stem top (`d + 6.3`), falling again — so the correction peaks at −6/−5 (host 2.5–3 ss above the grace) and dies at −13. The peak is below the `STEM_OVERLAP_SATURATION_SS` of 3.5, so a grace→downstem-host gap **never reaches the full 0.5 ss**; 0.457 is its ceiling.

## Upstem host

Both stems UP, so `oppositeStemCorrectionSs` is 0 and only `sameDirectionCorrectionSs` fires: a flat ±0.25 once `|Δ| > SAME_DIRECTION_THRESHOLD_SS` (0.5 ss = 1 sp), widening when the host is higher, narrowing when it is lower. Stem lengths are irrelevant here — only notehead positions.

| Rel. staff pos (sp) | Optical adjustment (ss) | Space, uncompressed (ss) |
| ------------------: | ----------------------: | -----------------------: |
| −22 … −2            | +0.250                  | 2.250 (18.00 px)         |
| −1 … +1             | 0                       | 2.000 (16.00 px)         |
| +2 … +22            | −0.250                  | 1.750 (14.00 px)         |

## Caveats on the third column

- **Narrowing can be swallowed by the strut.** The −0.25 rows only show up where the gap has slack above its collision floor. A host carrying an accidental pushes the note-collision strut to `prevRight + 1.0 + |leftExtent|`, which for any accidental (≈1.3 ss) already exceeds the uncorrected 2.0 rest — that gap is frozen and neither table's numbers are visible. Widening always applies.
- **Forced host stems.** Rows −12…−5 of the downstem table can be governed by the host's stem tip, so a host whose downstem is *forced* (host below the middle line) and therefore shortened by up to 1.0 ss loses up to 0.143 ss of adjustment there; at maximum shortening, −12 and −11 fall to 0. Every other row is independent of stem length.
- **Flag charging is a separate effect.** The space above is measured from whichever ink edge is charged. Where the grace's flag hangs clear of the host's left-facing band (`getRightExtentFacingSs`, refs #560) the flag is not charged, so the grace's *notehead* sits one flag-extent closer to the host than where it is charged — that is an ink discount, not an optical adjustment, and it does not appear in column 2.
- **A paired grace note has a floor.** The tables show a grace note with no glissando. A glissando reserves `SlideLayout.SlideNote.minInkSpaceToSs` between the ink of the grace note and the ink of the host: 2.132 staff spaces, and more where one of the two has ledger lines. Where that floor is larger than a value in the tables, the gap has the size of the floor.
