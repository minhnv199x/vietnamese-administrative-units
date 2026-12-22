/**
 * Analyze normalize results for data-9.
 * Usage: node analyze.mjs
 */
import fs from "fs";
import path from "path";
import readline from "readline";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const RESULTS = path.join(__dirname, "results.jsonl");

const ADMIN_WORDS =
  /\b(phường|phuong|xã|xa|quận|quan|huyện|huyen|thị trấn|thi tran|thành phố|thanh pho|tỉnh|tinh|tp\.?|tx\.?)\b/i;
const PROVINCE_TAIL =
  /\b(hà nội|ha noi|hải phòng|hai phong|đà nẵng|da nang|hồ chí minh|ho chi minh|cần thơ|can tho|huế|hue|khánh hòa|khanh hoa|ninh bình|ninh binh|phú thọ|phu tho)\b/i;
const ABBR_LEFT =
  /\b(kđt|kdt|kcn|kdc|cc|sn|p\.|q\.|tx\.|tp\.|đ\.|d\.)\b/i;
const ORG_WORDS =
  /\b(công ty|cong ty|cty|bệnh viện|benh vien|bv |phòng khám|phong kham|trường|truong|ủy ban|uy ban|ubnd|trung tâm|trung tam)\b/i;
const ACCESS_WORDS = /^(cổng|cong|sảnh|sanh|cửa|cua)\b/i;

function fold(s) {
  return String(s || "")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .toLowerCase();
}

function tokens(s) {
  return fold(s)
    .replace(/[^\p{L}\p{Nd}/]+/gu, " ")
    .trim()
    .split(/\s+/)
    .filter(Boolean);
}

function firstVal(comp, key) {
  const arr = comp?.[key];
  return arr?.[0]?.v || "";
}

function allVals(comp, key) {
  return (comp?.[key] || []).map((c) => c.v).filter(Boolean);
}

function detectNormalizedIssues(r) {
  const issues = [];
  const d = r.detail || "";
  const n = r.normalizedDetail || "";
  const c = r.components || {};
  const street = firstVal(c, "street");
  const alley = firstVal(c, "alley");
  const lane = firstVal(c, "lane");
  const house = firstVal(c, "houseNumber");
  const building = firstVal(c, "building") || firstVal(c, "tower");
  const hamlet = firstVal(c, "hamlet");

  if (/^[A-Za-z]\s+\S+/.test(street) && (alley || lane || /ng[oõ]\s*\d+/i.test(d))) {
    issues.push("ALLEY_LETTER_AS_STREET");
  }
  if (house && /[A-Za-zÀ-ỹ]{3,}/.test(house) && !/bis|ter/i.test(house)) {
    issues.push("HOUSE_NUMBER_GLUED_WORD");
  }
  if (street && PROVINCE_TAIL.test(street)) {
    issues.push("ADMIN_LEAK_IN_STREET");
  }
  if (ADMIN_WORDS.test(n) || PROVINCE_TAIL.test(n)) {
    issues.push("ADMIN_LEAK_IN_DETAIL");
  }
  if (ABBR_LEFT.test(n)) {
    issues.push("ABBREVIATION_NOT_EXPANDED");
  }
  if (building && ACCESS_WORDS.test(r.componentListText || n) === false && ACCESS_WORDS.test(d) && /^(cổng|sảnh)/i.test(n) === false) {
    // keep for later
  }
  if (ACCESS_WORDS.test(d) && (c.building || c.tower) && !c.landmark) {
    issues.push("ACCESS_POINT_AS_BUILDING");
  }
  if (building && ORG_WORDS.test(d) && ORG_WORDS.test(building) === false && !c.organization) {
    issues.push("ORG_TYPED_AS_BUILDING");
  }
  if (c.organization && building && fold(building) === fold(firstVal(c, "organization"))) {
    issues.push("ORG_DUPLICATED_AS_BUILDING");
  }
  if (street && /^(thôn|thon|xóm|xom|ấp|ap|tổ|to)\b/i.test(street)) {
    issues.push("HAMLET_AS_STREET");
  }
  if ((alley || lane) && street && street.split(/\s+/).length === 1 && /ng[oõ]\s+\d+\s+[A-Za-zÀ-ỹ]{3,}/i.test(d) && !/\b(đường|duong|phố|pho)\b/i.test(d)) {
    issues.push("ALLEY_NAME_SPLIT_AS_STREET");
  }
  const rawTok = new Set(tokens(d));
  const outTok = new Set(tokens(n));
  const droppable = new Set([
    "so", "sn", "nha", "ngo", "ngach", "hem", "duong", "pho", "to", "thon", "xom",
    "phuong", "xa", "quan", "huyen", "tp", "thanh", "pho", "tinh", "viet", "nam",
  ]);
  let lost = 0;
  const lostToks = [];
  for (const t of rawTok) {
    if (t.length <= 1) continue;
    if (droppable.has(t)) continue;
    if (/^\d+$/.test(t)) continue;
    if (!outTok.has(t) && ![...outTok].some((o) => o.includes(t) || t.includes(o))) {
      lost++;
      lostToks.push(t);
    }
  }
  if (lost >= 2) {
    issues.push("CONTENT_DROPPED");
    r._lostToks = lostToks.slice(0, 8);
  }
  if (n && d && fold(n).replace(/\s/g, "").length + 12 < fold(d).replace(/[^\p{L}\p{Nd}]/gu, "").length * 0.45) {
    issues.push("OUTPUT_MUCH_SHORTER");
  }
  if ((c.houseNumber || []).length > 1) issues.push("DUPLICATE_HOUSE_NUMBER");
  if ((c.street || []).length > 1) issues.push("DUPLICATE_STREET");
  if (street && fold(street).split(" ").length >= 6) issues.push("STREET_TOO_LONG");
  if (!house && /^\s*(số|so|sn)?\s*\d+/i.test(d) && !c.unit && !c.plot && !c.villa && !c.townhouse) {
    issues.push("LEADING_NUMBER_NOT_HOUSE");
  }
  if (hamlet && street && fold(hamlet) === fold(street)) issues.push("HAMLET_EQUALS_STREET");
  return issues;
}

function unresolvedGroup(r) {
  const blocking = (r.warningDetails || []).filter((w) => w.blocks).map((w) => w.code);
  const uniq = [...new Set(blocking)];
  if (uniq.length === 0) {
    if ((r.unresolved || []).length) return "UNRESOLVED_SPAN_NO_BLOCKING_CODE";
    return "NO_BLOCKING_WARNING";
  }
  if (uniq.length === 1) return uniq[0];
  return uniq.sort().join("+");
}

function unresolvedPattern(r) {
  const texts = (r.unresolved || []).map((u) => u.text).filter(Boolean);
  const joined = texts.join(" | ");
  const d = r.detail || "";
  if (!texts.length && (r.warnings || []).includes("DETAIL_ADDRESS_EMPTY")) return "EMPTY_AFTER_ADMIN_STRIP";
  if ((r.warnings || []).includes("LANDMARK_ONLY")) return "LANDMARK_ONLY";
  if ((r.warnings || []).includes("HOUSE_NUMBER_AMBIGUOUS") && !(r.unresolved || []).length) return "BARE_HOUSE_NUMBER";
  if ((r.warnings || []).includes("NON_ADDRESS_CONTENT")) return "NON_ADDRESS_CONTENT";
  if ((r.warnings || []).includes("ADMIN_INPUT_CONFLICT")) return "ADMIN_CONFLICT";
  if ((r.warnings || []).includes("DUPLICATE_COMPONENT")) return "DUPLICATE_COMPONENT";
  if ((r.warnings || []).includes("COMPONENT_VALUE_IMPURE")) return "COMPONENT_VALUE_IMPURE";
  if ((r.warnings || []).includes("COMPONENT_BOUNDARY_AMBIGUOUS")) return "BOUNDARY_AMBIGUOUS";
  if (/\(.*\)/.test(d)) return "PAREN_OR_NOTE";
  if (texts.length === 1 && tokens(texts[0]).length <= 2) return "SHORT_FREE_SPAN";
  if (texts.length >= 2) return "MULTI_FREE_SPAN";
  if (ORG_WORDS.test(joined) || ORG_WORDS.test(d)) return "ORG_OR_FACILITY";
  if (/\b(thôn|thon|xóm|xom|ấp|tổ dân phố|khu)\b/i.test(d)) return "RURAL_OR_AREA_NAME";
  if (joined) return "OTHER_FREE_SPAN";
  return "OTHER";
}

async function main() {
  const rl = readline.createInterface({
    input: fs.createReadStream(RESULTS, { encoding: "utf8" }),
    crlfDelay: Infinity,
  });

  const stats = {
    total: 0,
    http: {},
    status: {},
    warnings: {},
    blockingOnNormalized: 0,
  };
  const issueCounts = {};
  const issueSamples = {};
  const unresolvedGroups = {};
  const unresolvedPatterns = {};
  const unresolvedTextFreq = {};
  const unresolvedSamples = {};
  const patternSamples = {};
  const warningOnNormalized = {};
  const componentTypeNorm = {};
  const componentTypeUnres = {};

  const flaggedNorm = [];
  const unresolvedRows = [];

  for await (const line of rl) {
    if (!line.trim()) continue;
    const r = JSON.parse(line);
    stats.total++;
    stats.http[r.http] = (stats.http[r.http] || 0) + 1;
    const st = r.status || `HTTP_${r.http}`;
    stats.status[st] = (stats.status[st] || 0) + 1;
    for (const w of r.warnings || []) stats.warnings[w] = (stats.warnings[w] || 0) + 1;

    if (r.status === "NORMALIZED") {
      if ((r.warningDetails || []).some((w) => w.blocks)) stats.blockingOnNormalized++;
      for (const w of r.warnings || []) warningOnNormalized[w] = (warningOnNormalized[w] || 0) + 1;
      for (const t of r.componentTypes || []) componentTypeNorm[t] = (componentTypeNorm[t] || 0) + 1;
      const issues = detectNormalizedIssues(r);
      if (issues.length) {
        flaggedNorm.push({
          row: r.row,
          detail: r.detail,
          normalized: r.normalizedDetail,
          issues,
          lost: r._lostToks || [],
          street: firstVal(r.components, "street"),
          alley: firstVal(r.components, "alley"),
          house: firstVal(r.components, "houseNumber"),
          building: firstVal(r.components, "building"),
          warnings: r.warnings,
        });
        for (const iss of issues) {
          issueCounts[iss] = (issueCounts[iss] || 0) + 1;
          if (!issueSamples[iss]) issueSamples[iss] = [];
          if (issueSamples[iss].length < 12) {
            issueSamples[iss].push({
              row: r.row,
              detail: r.detail,
              normalized: r.normalizedDetail,
              lost: r._lostToks || [],
            });
          }
        }
      }
    } else if (r.status === "UNRESOLVED") {
      for (const t of r.componentTypes || []) componentTypeUnres[t] = (componentTypeUnres[t] || 0) + 1;
      const g = unresolvedGroup(r);
      const p = unresolvedPattern(r);
      unresolvedGroups[g] = (unresolvedGroups[g] || 0) + 1;
      unresolvedPatterns[p] = (unresolvedPatterns[p] || 0) + 1;
      if (!unresolvedSamples[g]) unresolvedSamples[g] = [];
      if (unresolvedSamples[g].length < 10) {
        unresolvedSamples[g].push({
          row: r.row,
          detail: r.detail,
          partial: r.partialDetail,
          unresolved: r.unresolved,
          warnings: r.warnings,
        });
      }
      if (!patternSamples[p]) patternSamples[p] = [];
      if (patternSamples[p].length < 10) {
        patternSamples[p].push({
          row: r.row,
          detail: r.detail,
          partial: r.partialDetail,
          unresolved: (r.unresolved || []).map((u) => u.text),
          warnings: r.warnings,
        });
      }
      for (const u of r.unresolved || []) {
        const key = fold(u.text).slice(0, 80);
        if (!key) continue;
        unresolvedTextFreq[key] = (unresolvedTextFreq[key] || 0) + 1;
      }
      unresolvedRows.push(r.row);
    }
  }

  const topUnresolvedTexts = Object.entries(unresolvedTextFreq)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 40)
    .map(([text, count]) => ({ text, count }));

  const out = {
    stats,
    normalizedFlagged: flaggedNorm.length,
    normalizedFlagRate: stats.status.NORMALIZED
      ? Number((flaggedNorm.length / stats.status.NORMALIZED).toFixed(4))
      : 0,
    issueCounts,
    issueSamples,
    warningOnNormalized,
    componentTypeNorm,
    componentTypeUnres,
    unresolvedGroups,
    unresolvedPatterns,
    unresolvedSamples,
    patternSamples,
    topUnresolvedTexts,
  };

  fs.writeFileSync(path.join(__dirname, "analysis.json"), JSON.stringify(out, null, 2));
  fs.writeFileSync(
    path.join(__dirname, "normalized-flagged.jsonl"),
    flaggedNorm.map((x) => JSON.stringify(x)).join("\n") + (flaggedNorm.length ? "\n" : "")
  );

  const csvEsc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const flaggedCsv = [
    "row,issues,detail,normalized,lost",
    ...flaggedNorm.map((x) =>
      [x.row, x.issues.join("|"), x.detail, x.normalized, (x.lost || []).join(" ")].map(csvEsc).join(",")
    ),
  ].join("\n");
  fs.writeFileSync(path.join(__dirname, "normalized-flagged.csv"), flaggedCsv);

  console.log(JSON.stringify({
    stats,
    normalizedFlagged: flaggedNorm.length,
    issueCounts,
    unresolvedGroups,
    unresolvedPatterns,
    topUnresolvedTexts: topUnresolvedTexts.slice(0, 15),
  }, null, 2));
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
