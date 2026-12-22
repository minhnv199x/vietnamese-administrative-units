import fs from "fs";
import path from "path";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const doc = path.join(__dirname, "..", "doc");
const a = fs.readFileSync(path.join(doc, "eval-data6-v1.0.13", "results.jsonl"), "utf8").trim().split(/\n/).map(JSON.parse);
const b = fs.readFileSync(path.join(doc, "eval-data6-refactor-phase1", "results.jsonl"), "utf8").trim().split(/\n/).map(JSON.parse);

const rows = [];
const counts = { CORRECTION: 0, REGRESSION: 0, PRESERVATION_IMPROVEMENT: 0, STATUS_ONLY: 0, UNVERIFIED: 0 };

function propose(x, y) {
  const dCh = (x.normalizedDetail || "") !== (y.normalizedDetail || "");
  const sCh = (x.status || "") !== (y.status || "");
  if (!dCh && !sCh) return null;
  const detail = y.detail || "";
  const oldD = x.normalizedDetail || "";
  const neuD = y.normalizedDetail || "";
  const oldW = new Set(x.warnings || []);
  const neuW = new Set(y.warnings || []);
  const paren = /\(/.test(detail);
  const parenCleared = oldW.has("PARENTHETICAL_NOTE_REMOVED") && !neuW.has("PARENTHETICAL_NOTE_REMOVED");
  const towerSplit =
    /Tòa [^,]+, Tòa /.test(oldD) && !/Tòa [^,]+, Tòa /.test(neuD) && /T[ÒO]A/i.test(detail);
  const statusOnly = !dCh && sCh;
  const conflictGate =
    statusOnly &&
    oldW.has("ADMIN_INPUT_CONFLICT") &&
    neuW.has("ADMIN_INPUT_CONFLICT") &&
    x.status === "NORMALIZED" &&
    y.status === "PARTIALLY_NORMALIZED";
  const flatDup =
    paren &&
    /Số nhà/.test(neuD) &&
    (neuD.match(/Số nhà/g) || []).length > (oldD.match(/Số nhà/g) || []).length;
  const timeNoise = /\d{1,2}H\d{2}/i.test(neuD) && /\(/.test(detail);
  const parts = neuD.split(", ").map((s) => s.trim());
  const cuoiAlone = parts.includes("CUỐI") || parts.includes("Cuối");

  let group = "UNVERIFIED";
  let level = "P2";
  let reason = "needs human review (agent proposal only)";
  if (conflictGate) {
    group = "CORRECTION";
    level = "P0";
    reason = "status-gate ADMIN_INPUT_CONFLICT (INV-09)";
  } else if (towerSplit) {
    group = "CORRECTION";
    level = "P0";
    reason = "compound tower no longer split";
  } else if (timeNoise || flatDup) {
    group = "REGRESSION";
    level = "P0";
    reason = timeNoise
      ? "operational time flattened as address"
      : "paren alternate flattened / duplicate house";
  } else if (parenCleared && dCh) {
    group = "PRESERVATION_IMPROVEMENT";
    level = "P0";
    reason = "paren preserved; semantics may still be flat";
  } else if (cuoiAlone) {
    group = "PRESERVATION_IMPROVEMENT";
    level = "P1";
    reason = "CUOI kept but not typed as ACCESS";
  } else if (statusOnly) {
    group = "STATUS_ONLY";
    level = "P1";
    reason = "status changed only";
  }

  counts[group]++;
  return {
    row: y.row,
    group,
    level,
    reason,
    detail: detail.slice(0, 200),
    oldDetail: oldD,
    newDetail: neuD,
    oldStatus: x.status,
    newStatus: y.status,
    oldWarnings: (x.warnings || []).join("|"),
    newWarnings: (y.warnings || []).join("|"),
  };
}

for (let i = 0; i < a.length; i++) {
  const p = propose(a[i], b[i]);
  if (p) rows.push(p);
}

const esc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
const header =
  "row,group,level,reason,oldStatus,newStatus,detail,oldDetail,newDetail,oldWarnings,newWarnings";
const lines = [
  header,
  ...rows.map((r) =>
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
    ].join(",")
  ),
];
fs.writeFileSync(path.join(__dirname, "change-impact-review.csv"), "\uFEFF" + lines.join("\n"), "utf8");

const p0reg = rows.filter((r) => r.group === "REGRESSION" && r.level === "P0");
const p0corr = rows.filter((r) => r.group === "CORRECTION" && r.level === "P0");
const md = `# Change impact review (agent proposals)

**Baseline:** eval-data6-v1.0.13  
**Candidate:** eval-data6-refactor-phase1  
**Note:** Labels below are **agent proposals**, not ground truth. P0 rows need human review (plan v1.1 §Giai đoạn 1).

## Totals (changed rows only)

| Group | Count |
|-------|------:|
| CORRECTION (proposed) | ${counts.CORRECTION} |
| REGRESSION (proposed) | ${counts.REGRESSION} |
| PRESERVATION_IMPROVEMENT | ${counts.PRESERVATION_IMPROVEMENT} |
| STATUS_ONLY | ${counts.STATUS_ONLY} |
| UNVERIFIED | ${counts.UNVERIFIED} |
| **Total changed** | **${rows.length}** |

## P0 proposed regressions (${p0reg.length})

Examples:
${p0reg
  .slice(0, 15)
  .map(
    (r) =>
      `- row ${r.row}: ${r.reason}\\n  - in: \`${r.detail.replace(/`/g, "'")}\`\\n  - old: \`${(r.oldDetail || "").replace(/`/g, "'")}\`\\n  - new: \`${(r.newDetail || "").replace(/`/g, "'")}\``
  )
  .join("\\n")}

## P0 proposed corrections (${p0corr.length})

Examples:
${p0corr
  .slice(0, 15)
  .map(
    (r) =>
      `- row ${r.row}: ${r.reason}\\n  - in: \`${r.detail.replace(/`/g, "'")}\``
  )
  .join("\\n")}

## Full table

See \`change-impact-review.csv\`.
`;
fs.writeFileSync(path.join(__dirname, "change-impact-review.md"), md.replace(/\\n/g, "\n"), "utf8");
console.log(
  JSON.stringify(
    {
      totalChanged: rows.length,
      counts,
      p0RegressionCount: p0reg.length,
      p0CorrectionCount: p0corr.length,
    },
    null,
    2
  )
);
