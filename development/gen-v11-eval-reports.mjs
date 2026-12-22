/**
 * Phase 5 acceptance reports (v1.1 §7.5):
 * diff.csv, regression.csv, warning-summary.json, component-type-summary.json,
 * preservation-failures.csv — comparing baseline (phase1) vs candidate (v1.1).
 */
import fs from "fs";
import path from "path";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const doc = path.join(__dirname, "..", "doc");

const baselineName = process.argv[2] || "eval-data6-refactor-phase1";
const candidateName = process.argv[3] || "eval-data6-v1.1-milestone";
const outDir = path.join(doc, candidateName);
const baselineDir = path.join(doc, baselineName);

const a = fs
  .readFileSync(path.join(baselineDir, "results.jsonl"), "utf8")
  .trim()
  .split(/\n/)
  .map(JSON.parse);
const b = fs
  .readFileSync(path.join(outDir, "results.jsonl"), "utf8")
  .trim()
  .split(/\n/)
  .map(JSON.parse);

const esc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
const BLOCKING = new Set([
  "ADMIN_INPUT_CONFLICT",
  "ADMIN_MAPPING_UNRESOLVED",
  "FULL_ADDRESS_MISMATCH",
  "DUPLICATE_COMPONENT",
  "COMPONENT_TYPE_UNRESOLVED",
]);

function warnSet(r) {
  return new Set(r.warnings || []);
}

function classifyChange(x, y) {
  const dCh = (x.normalizedDetail || "") !== (y.normalizedDetail || "");
  const sCh = (x.status || "") !== (y.status || "");
  const wX = warnSet(x);
  const wY = warnSet(y);
  if (!dCh && !sCh) return null;

  const detail = y.detail || "";
  const oldD = x.normalizedDetail || "";
  const neuD = y.normalizedDetail || "";
  const paren = /\(/.test(detail);
  const flatDup =
    paren &&
    /Số nhà/.test(neuD) &&
    (neuD.match(/Số nhà/g) || []).length > (oldD.match(/Số nhà/g) || []).length;
  const timeNoise = /\d{1,2}H\d{2}/i.test(neuD) && paren;
  const orgAsBuilding =
    /\b(CTY|CÔNG TY|TRUNG TÂM|BỆNH VIỆN|PHÒNG KHÁM)\b/i.test(detail) &&
    /Tòa |Building /i.test(neuD) &&
    !/Tòa |Building /i.test(oldD);
  const lostMeaningful =
    dCh &&
    oldD.length > 0 &&
    neuD.length > 0 &&
    neuD.replace(/\s/g, "").length + 8 < oldD.replace(/\s/g, "").length &&
    !paren; // paren divert shortens primary intentionally
  const statusGate =
    !dCh &&
    sCh &&
    x.status === "NORMALIZED" &&
    y.status === "PARTIALLY_NORMALIZED" &&
    [...BLOCKING].some((c) => wY.has(c));
  const statusUpgrade =
    sCh &&
    x.status !== "NORMALIZED" &&
    y.status === "NORMALIZED" &&
    [...BLOCKING].some((c) => wY.has(c));

  let group = "UNVERIFIED";
  let level = "P2";
  let reason = "needs human review";

  if (flatDup || timeNoise || orgAsBuilding) {
    group = "REGRESSION";
    level = "P0";
    reason = flatDup
      ? "paren alternate flattened / duplicate house"
      : timeNoise
        ? "operational time flattened as address"
        : "organization forced as BUILDING/TOWER";
  } else if (statusUpgrade) {
    group = "REGRESSION";
    level = "P0";
    reason = "blocking warning still NORMALIZED";
  } else if (lostMeaningful) {
    group = "REGRESSION";
    level = "P1";
    reason = "primary detail shortened unexpectedly";
  } else if (statusGate) {
    group = "CORRECTION";
    level = "P0";
    reason = "status-gate blocking warning";
  } else if (paren && dCh && neuD.length < oldD.length) {
    group = "CORRECTION";
    level = "P0";
    reason = "paren diverted from primary (SideContent)";
  } else if (!dCh && sCh) {
    group = "STATUS_ONLY";
    level = "P1";
    reason = "status changed only";
  } else if (dCh) {
    group = "UNVERIFIED";
    level = "P2";
    reason = "detail changed — needs review";
  }

  return {
    row: y.row,
    group,
    level,
    reason,
    detail: detail.slice(0, 240),
    oldDetail: oldD,
    newDetail: neuD,
    oldStatus: x.status,
    newStatus: y.status,
    oldWarnings: (x.warnings || []).join("|"),
    newWarnings: (y.warnings || []).join("|"),
  };
}

const diffs = [];
const counts = {
  CORRECTION: 0,
  REGRESSION: 0,
  STATUS_ONLY: 0,
  UNVERIFIED: 0,
};
for (let i = 0; i < Math.min(a.length, b.length); i++) {
  const c = classifyChange(a[i], b[i]);
  if (c) {
    diffs.push(c);
    counts[c.group] = (counts[c.group] || 0) + 1;
  }
}

const header =
  "row,group,level,reason,oldStatus,newStatus,detail,oldDetail,newDetail,oldWarnings,newWarnings";
const toLine = (r) =>
  [
    r.row,
    r.group,
    r.level,
    esc(r.reason),
    r.oldStatus,
    r.newStatus,
    esc(r.detail),
    esc(r.oldDetail),
    esc(r.newDetail),
    esc(r.oldWarnings),
    esc(r.newWarnings),
  ].join(",");

fs.writeFileSync(path.join(outDir, "diff.csv"), "\uFEFF" + [header, ...diffs.map(toLine)].join("\n"), "utf8");

const regressions = diffs.filter((r) => r.group === "REGRESSION");
fs.writeFileSync(
  path.join(outDir, "regression.csv"),
  "\uFEFF" + [header, ...regressions.map(toLine)].join("\n"),
  "utf8"
);

// warning-summary: occurrences vs rows_affected + severity hint
const candidateSummary = JSON.parse(fs.readFileSync(path.join(outDir, "summary.json"), "utf8"));
const baselineSummary = JSON.parse(fs.readFileSync(path.join(baselineDir, "summary.json"), "utf8"));
const severityOf = (code) => {
  if (BLOCKING.has(code) || code === "FULL_ADDRESS_MISMATCH") return "ERROR";
  if (code.startsWith("FIELD_")) return "FATAL";
  if (
    [
      "STREET_UNVERIFIED",
      "BUILDING_UNVERIFIED",
      "SLASH_STRUCTURE_UNRESOLVED",
      "HOUSE_NUMBER_AMBIGUOUS",
      "ABBREVIATION_AMBIGUOUS",
      "COMPONENT_BOUNDARY_AMBIGUOUS",
    ].includes(code)
  )
    return "WARN";
  return "INFO";
};

const warningSummary = { metric: "warning_occurrences (from summary) + rows_affected (from results)", codes: {} };
for (const r of b) {
  const seen = new Set(r.warnings || []);
  for (const w of seen) {
    if (!warningSummary.codes[w]) {
      warningSummary.codes[w] = {
        severity: severityOf(w),
        occurrences: candidateSummary.warnings?.[w] || 0,
        rows_affected: 0,
        rows_normalized_with: 0,
      };
    }
    warningSummary.codes[w].rows_affected++;
    if (r.status === "NORMALIZED") warningSummary.codes[w].rows_normalized_with++;
  }
}
for (const [code, occ] of Object.entries(candidateSummary.warnings || {})) {
  if (!warningSummary.codes[code]) {
    warningSummary.codes[code] = {
      severity: severityOf(code),
      occurrences: occ,
      rows_affected: 0,
      rows_normalized_with: 0,
    };
  } else {
    warningSummary.codes[code].occurrences = occ;
  }
}
fs.writeFileSync(path.join(outDir, "warning-summary.json"), JSON.stringify(warningSummary, null, 2), "utf8");

fs.writeFileSync(
  path.join(outDir, "component-type-summary.json"),
  JSON.stringify(
    {
      baselineName,
      candidateName,
      baselineCounts: baselineSummary.componentTypes,
      candidateCounts: candidateSummary.componentTypes,
      delta: Object.fromEntries(
        [
          ...new Set([
            ...Object.keys(baselineSummary.componentTypes || {}),
            ...Object.keys(candidateSummary.componentTypes || {}),
          ]),
        ]
          .map((k) => [
            k,
            (candidateSummary.componentTypes?.[k] || 0) - (baselineSummary.componentTypes?.[k] || 0),
          ])
          .sort((a, b) => Math.abs(b[1]) - Math.abs(a[1]))
      ),
    },
    null,
    2
  ),
  "utf8"
);

// preservation-failures: meaningful shortening or paren content lost without SideContent signal
const preservFailures = [];
for (let i = 0; i < Math.min(a.length, b.length); i++) {
  const x = a[i];
  const y = b[i];
  if (y.http !== 200) continue;
  const oldD = x.normalizedDetail || "";
  const neuD = y.normalizedDetail || "";
  if (!oldD || !neuD) continue;
  const paren = /\(/.test(y.detail || "");
  const shortened =
    neuD.replace(/\s/g, "").length + 12 < oldD.replace(/\s/g, "").length && !paren;
  const stillFlatTime = /\d{1,2}H\d{2}/i.test(neuD) && paren;
  if (shortened || stillFlatTime) {
    preservFailures.push({
      row: y.row,
      reason: stillFlatTime ? "time still in primary" : "unexpected shortening",
      detail: (y.detail || "").slice(0, 200),
      oldDetail: oldD,
      newDetail: neuD,
      status: y.status,
    });
  }
}
const pfHeader = "row,reason,status,detail,oldDetail,newDetail";
fs.writeFileSync(
  path.join(outDir, "preservation-failures.csv"),
  "\uFEFF" +
    [
      pfHeader,
      ...preservFailures.map((r) =>
        [r.row, esc(r.reason), r.status, esc(r.detail), esc(r.oldDetail), esc(r.newDetail)].join(",")
      ),
    ].join("\n"),
  "utf8"
);

// normalized_clean redefined: NORMALIZED without ERROR/FATAL blocking warnings
let clean = 0;
let normalizedWithBlocking = 0;
for (const r of b) {
  if (r.status !== "NORMALIZED") continue;
  const ws = warnSet(r);
  const hasBlocking = [...BLOCKING].some((c) => ws.has(c));
  if (hasBlocking) normalizedWithBlocking++;
  else clean++;
}

const report = {
  baseline: baselineName,
  candidate: candidateName,
  status: {
    baseline: baselineSummary.status,
    candidate: candidateSummary.status,
  },
  elapsedSeconds: {
    baseline: baselineSummary.elapsedSeconds,
    candidate: candidateSummary.elapsedSeconds,
  },
  http: candidateSummary.http,
  changedRows: diffs.length,
  counts,
  regressionP0: regressions.filter((r) => r.level === "P0").length,
  regressionP1: regressions.filter((r) => r.level === "P1").length,
  preservationFailureCount: preservFailures.length,
  qualityDefinitions: {
    normalized_clean:
      "NORMALIZED rows with no BLOCKING warning codes (ADMIN_INPUT_CONFLICT, ADMIN_MAPPING_UNRESOLVED, FULL_ADDRESS_MISMATCH, DUPLICATE_COMPONENT, COMPONENT_TYPE_UNRESOLVED)",
    normalized_with_blocking: normalizedWithBlocking,
    normalized_clean_count: clean,
  },
  fullAddressMismatch: warningSummary.codes.FULL_ADDRESS_MISMATCH || null,
};

fs.writeFileSync(path.join(outDir, "acceptance-summary.json"), JSON.stringify(report, null, 2), "utf8");
console.log(JSON.stringify(report, null, 2));
console.log(`Wrote reports under ${outDir}`);
