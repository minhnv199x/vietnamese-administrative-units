/**
 * Batch-normalize data-9.csv via POST /api/v1/addresses/normalize.
 *
 * Usage:
 *   node run-normalize.mjs [--limit=N] [--offset=N] [--concurrency=N] [--api=URL]
 */
import fs from "fs";
import path from "path";
import { fileURLToPath } from "url";
import readline from "readline";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const DOC = path.join(__dirname, "..");
const CSV = path.join(DOC, "data-9.csv");
const OUT_DIR = __dirname;

const args = Object.fromEntries(
  process.argv.slice(2).map((a) => {
    const m = a.match(/^--([^=]+)=(.*)$/);
    return m ? [m[1], m[2]] : [a.replace(/^--/, ""), true];
  })
);
const LIMIT = args.limit != null ? Number(args.limit) : null;
const OFFSET = args.offset != null ? Number(args.offset) : 0;
const CONCURRENCY = args.concurrency != null ? Number(args.concurrency) : 12;
const API = args.api || "http://127.0.0.1:8080/api/v1/addresses/normalize";

function parseCsvLine(line) {
  const cols = [];
  let cur = "";
  let inQuotes = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (inQuotes) {
      if (ch === '"') {
        if (line[i + 1] === '"') {
          cur += '"';
          i++;
        } else {
          inQuotes = false;
        }
      } else {
        cur += ch;
      }
    } else if (ch === '"') {
      inQuotes = true;
    } else if (ch === ",") {
      cols.push(cur);
      cur = "";
    } else {
      cur += ch;
    }
  }
  cols.push(cur);
  return cols;
}

function compactComponents(components) {
  if (!components || typeof components !== "object") return null;
  const out = {};
  for (const [k, arr] of Object.entries(components)) {
    if (!Array.isArray(arr) || arr.length === 0) continue;
    out[k] = arr.map((c) => ({
      v: c.normalizedValue || c.value || "",
      src: c.sourceText || "",
      source: c.source || "",
      bid: c.buildingId ?? null,
    }));
  }
  return Object.keys(out).length ? out : null;
}

function compactResult(row, http, body, error) {
  const rec = {
    row: row.row,
    detail: row.detail,
    full: row.full,
    ward: row.ward,
    http,
  };
  if (error) {
    rec.error = String(error).slice(0, 400);
    return rec;
  }
  rec.status = body.status || null;
  rec.normalizedDetail = body.normalizedDetailAddress || null;
  rec.normalizedFull = body.normalizedFullAddress || null;
  rec.warnings = (body.warnings || []).map((w) => w.code).filter(Boolean);
  rec.warningDetails = (body.warnings || []).map((w) => ({
    code: w.code,
    text: w.sourceText || w.text || "",
    blocks: !!w.blocksNormalized,
  }));
  rec.unresolved = (body.unresolvedComponents || []).map((u) => ({
    text: u.text,
    reason: u.reason,
    candidates: u.candidateTypes || [],
  }));
  rec.components = compactComponents(body.components);
  rec.componentTypes = (body.componentList || []).map((c) => c.type);
  rec.partialDetail = body.partialNormalized?.normalizedDetailAddress || null;
  rec.partialComponents = compactComponents(body.partialNormalized?.components);
  rec.selectedBuilding = body.selectedBuilding
    ? {
        id: body.selectedBuilding.buildingId,
        name: body.selectedBuilding.name,
        type: body.selectedBuilding.buildingType,
      }
    : null;
  rec.version = body.normalizationVersion || null;
  return rec;
}

async function loadRows() {
  const rl = readline.createInterface({
    input: fs.createReadStream(CSV, { encoding: "utf8" }),
    crlfDelay: Infinity,
  });
  const rows = [];
  let lineNo = 0;
  let header = null;
  let idx = { detail: 0, full: 1, ward: 2 };
  let dataIndex = 0;
  let totalDataRows = 0;
  for await (const line of rl) {
    lineNo++;
    if (!line.trim()) continue;
    if (!header) {
      header = parseCsvLine(line).map((h) => h.replace(/^\uFEFF/, "").trim().toLowerCase());
      idx = {
        detail: Math.max(0, header.indexOf("rawdetailaddress")),
        full: header.indexOf("rawfulladdress") >= 0 ? header.indexOf("rawfulladdress") : 1,
        ward: header.indexOf("wardcode") >= 0 ? header.indexOf("wardcode") : 2,
      };
      continue;
    }
    const cols = parseCsvLine(line);
    if (!cols.length || !cols.some((c) => String(c).trim() !== "")) continue;
    totalDataRows++;
    if (dataIndex < OFFSET) {
      dataIndex++;
      continue;
    }
    if (LIMIT != null && rows.length >= LIMIT) {
      dataIndex++;
      continue;
    }
    rows.push({
      row: dataIndex + 1,
      detail: String(cols[idx.detail] || "").trim(),
      full: String(cols[idx.full] || "").trim(),
      ward: String(cols[idx.ward] || "").trim(),
    });
    dataIndex++;
  }
  return { rows, totalDataRows };
}

async function postOne(row) {
  const payload = {
    detailAddress: row.detail,
    fullAddress: row.full || row.detail,
    wardCode: row.ward,
  };
  try {
    const res = await fetch(API, {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify(payload),
    });
    const text = await res.text();
    let body = null;
    try {
      body = text ? JSON.parse(text) : null;
    } catch {
      return compactResult(row, res.status, null, text.slice(0, 300));
    }
    if (!res.ok) {
      return compactResult(row, res.status, body, body?.message || text.slice(0, 300));
    }
    return compactResult(row, res.status, body, null);
  } catch (err) {
    return compactResult(row, 0, null, err?.message || String(err));
  }
}

async function runPool(rows, onResult) {
  let i = 0;
  const workers = Array.from({ length: CONCURRENCY }, async () => {
    while (true) {
      const idx = i++;
      if (idx >= rows.length) return;
      const rec = await postOne(rows[idx]);
      onResult(rec);
    }
  });
  await Promise.all(workers);
}

async function main() {
  fs.mkdirSync(OUT_DIR, { recursive: true });
  const t0 = Date.now();
  console.log(`Loading ${CSV} ...`);
  const { rows, totalDataRows } = await loadRows();
  console.log(`Corpus data rows: ${totalDataRows}; evaluating: ${rows.length}; concurrency=${CONCURRENCY}`);

  const outJsonl = path.join(OUT_DIR, "results.jsonl");
  const out = fs.createWriteStream(outJsonl, { encoding: "utf8" });
  const summary = {
    corpusRows: totalDataRows,
    evaluated: 0,
    http: {},
    status: {},
    warnings: {},
    blockingOnNormalized: 0,
    unresolvedWithPartial: 0,
    unresolvedNoPartial: 0,
    startedAt: new Date().toISOString(),
  };

  let done = 0;
  await runPool(rows, (rec) => {
    out.write(JSON.stringify(rec) + "\n");
    summary.evaluated++;
    summary.http[rec.http] = (summary.http[rec.http] || 0) + 1;
    const st = rec.status || (rec.http === 200 ? "UNKNOWN" : `HTTP_${rec.http}`);
    summary.status[st] = (summary.status[st] || 0) + 1;
    for (const w of rec.warnings || []) {
      summary.warnings[w] = (summary.warnings[w] || 0) + 1;
    }
    if (rec.status === "NORMALIZED" && (rec.warningDetails || []).some((w) => w.blocks)) {
      summary.blockingOnNormalized++;
    }
    if (rec.status === "UNRESOLVED") {
      if (rec.partialDetail) summary.unresolvedWithPartial++;
      else summary.unresolvedNoPartial++;
    }
    done++;
    if (done % 2000 === 0 || done === rows.length) {
      const elapsed = ((Date.now() - t0) / 1000).toFixed(1);
      const rate = (done / Math.max(0.001, (Date.now() - t0) / 1000)).toFixed(1);
      console.log(`progress ${done}/${rows.length}  ${elapsed}s  ${rate} rps`);
    }
  });

  await new Promise((resolve) => out.end(resolve));
  summary.elapsedSec = Number(((Date.now() - t0) / 1000).toFixed(1));
  summary.finishedAt = new Date().toISOString();
  summary.api = API;
  summary.concurrency = CONCURRENCY;
  fs.writeFileSync(path.join(OUT_DIR, "summary.json"), JSON.stringify(summary, null, 2));
  console.log(JSON.stringify(summary, null, 2));
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
