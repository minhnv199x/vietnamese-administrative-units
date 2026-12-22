/**
 * Deeper accuracy / root-cause analysis for data-9 eval.
 */
import fs from "fs";
import path from "path";
import readline from "readline";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const RESULTS = path.join(__dirname, "results.jsonl");

function fold(s) {
  return String(s || "")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .toLowerCase();
}

function firstVal(comp, key) {
  return comp?.[key]?.[0]?.v || "";
}

function mulberry32(a) {
  return function () {
    let t = (a += 0x6d2b79f5);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const PROVINCE_IN_STREET =
  /\b(hà nội|ha noi|hải phòng|hai phong|đà nẵng|da nang|hồ chí minh|ho chi minh|cần thơ|can tho)\b/i;
const DISTRICTISH =
  /\b(hoàng mai|thanh xuân|cầu giấy|đống đa|hai bà trưng|long biên|hà đông|nam từ liêm|bắc từ liêm|gia lâm|hoài đức|thanh trì|ba đình|tây hồ|hoàn kiếm)\b/i;

function highConfidenceIssues(r) {
  const issues = [];
  const d = r.detail || "";
  const n = r.normalizedDetail || "";
  const c = r.components || {};
  const street = firstVal(c, "street");
  const alley = firstVal(c, "alley");
  const house = firstVal(c, "houseNumber");
  const building = firstVal(c, "building");

  if (/^[A-Za-z]\s+\S+/.test(street) && (alley || /ng[oõ]\s*\d+/i.test(d))) {
    issues.push("ALLEY_LETTER_AS_STREET");
  }
  if (house && /\d/.test(house) && /[A-Za-zÀ-ỹ]{3,}/.test(house) && !/bis|ter|liền kề|lien ke/i.test(house)) {
    issues.push("HOUSE_NUMBER_GLUED_WORD");
  }
  if (/^Tòa S[ỐO0-9]/i.test(n) || /^Tòa SN\d/i.test(n) || /^Tòa SỐ/i.test(n)) {
    issues.push("HOUSE_MARKER_AS_BUILDING");
  }
  if (/[-_]\s*(ngõ|ngach|ngách|xóm|thôn|đường|duong)/i.test(d) && /[-_]/.test(n)) {
    issues.push("HYPHEN_UNDERSCORE_NOT_SPLIT");
  }
  if (street && PROVINCE_IN_STREET.test(street)) {
    issues.push("PROVINCE_LEAK_IN_STREET");
  }
  if (street && DISTRICTISH.test(street) && street.split(/\s+/).length >= 4) {
    issues.push("DISTRICT_LEAK_IN_STREET");
  }
  if (/\b(CC|KĐT|KDT|KCN|SN)\b/.test(n)) {
    issues.push("ABBREVIATION_LEFT_IN_OUTPUT");
  }
  if (/\b(Cạnh SN|Đối diện SN|Cạnh số|Đối diện số)\b/i.test(n) || /^(Cạnh|Đối diện)\b/i.test(n)) {
    issues.push("RELATIVE_INSTRUCTION_KEPT");
  }
  if (/ng[oõ]\s+\d+\s+[A-Za-zÀ-ỹ]{2,}/i.test(d) && street && street.split(/\s+/).length === 1 && alley && !/\b(đường|phố)\b/i.test(d)) {
    // possible alley name split; keep as candidate
    issues.push("POSSIBLE_ALLEY_NAME_SPLIT");
  }
  if (building && /^(cổng|sảnh)\b/i.test(d) === false && /^(Cổng|Sảnh)\b/.test(n) === false) {
    // skip
  }
  if (/\d[A-Za-z]{2,}/.test(d.replace(/\s+/g, "")) && /[0-9][A-Za-zÀ-ỹ]{2,}/.test(d) && !/\s/.test(d.match(/[0-9][A-Za-zÀ-ỹ]{2,}/)?.[0] || " ")) {
    issues.push("DIGIT_LETTER_GLUED");
  }
  return issues;
}

function primaryUnresolvedCause(r) {
  const codes = [...new Set((r.warningDetails || []).filter((w) => w.blocks).map((w) => w.code))];
  const texts = (r.unresolved || []).map((u) => fold(u.text));
  const joined = texts.join(" ");
  const d = fold(r.detail);

  if (codes.includes("DETAIL_ADDRESS_EMPTY")) return "EMPTY_AFTER_STRIP";
  if (codes.includes("LANDMARK_ONLY") && codes.length === 1) return "LANDMARK_ONLY";
  if (codes.includes("HOUSE_NUMBER_AMBIGUOUS") && !codes.includes("COMPONENT_TYPE_UNRESOLVED") && !(r.unresolved || []).length) {
    return "BARE_OR_AMBIGUOUS_HOUSE_NUMBER";
  }
  if (codes.includes("NON_ADDRESS_CONTENT") && !codes.includes("COMPONENT_TYPE_UNRESOLVED")) return "NON_ADDRESS_CONTENT";
  if (codes.includes("ADMIN_INPUT_CONFLICT") && codes.length === 1) return "ADMIN_CONFLICT_ONLY";
  if (codes.includes("DUPLICATE_COMPONENT") && !codes.includes("COMPONENT_TYPE_UNRESOLVED")) return "DUPLICATE_COMPONENT";
  if (codes.includes("COMPONENT_VALUE_IMPURE") && !codes.includes("COMPONENT_TYPE_UNRESOLVED")) return "COMPONENT_VALUE_IMPURE";
  if (codes.includes("COMPONENT_BOUNDARY_AMBIGUOUS") && codes.length === 1) return "BOUNDARY_AMBIGUOUS";
  if (codes.includes("ADMIN_MAPPING_UNRESOLVED") && !codes.includes("COMPONENT_TYPE_UNRESOLVED")) return "ADMIN_MAPPING_UNRESOLVED";

  if (codes.includes("COMPONENT_TYPE_UNRESOLVED") || (r.unresolved || []).length) {
    if (texts.some((t) => t === "-" || t === "." || t === "," || t === "/")) return "PUNCTUATION_LEFTOVER";
    if (texts.some((t) => ["cu", "moi", "cuoi", "dau", "doi dien", "canh", "gan"].includes(t) || t.startsWith("cuoi") || t.startsWith("doi dien"))) {
      return "DIRECTION_OR_RELATIVE";
    }
    if (texts.some((t) => ["hbt", "hn", "hcm", "cg", "dd", "tx", "lb"].includes(t))) return "ADMIN_ABBREVIATION";
    if (texts.some((t) => t === "so" || t === "sn")) return "HOUSE_MARKER_LEFTOVER";
    if (/\b(quan|huyen|phuong|xa|tp|tinh)\b/.test(joined) || texts.some((t) => /^quan \d+$/.test(t))) return "ADMIN_NAME_LEFTOVER";
    if (texts.some((t) => t.split(" ").length <= 2) && texts.length === 1) return "SHORT_PLACE_NAME";
    if (texts.length >= 2) return "MULTI_UNKNOWN_SPAN";
    if (/\b(cong ty|benh vien|truong|phong kham|trung tam)\b/.test(d)) return "ORG_FACILITY_SPAN";
    return "UNKNOWN_FREE_SPAN";
  }
  return "OTHER";
}

async function main() {
  const rng = mulberry32(20261221);
  const reservoirNorm = [];
  const RES_N = 180;
  let seenNorm = 0;

  const highCounts = {};
  const highSamples = {};
  const unresCause = {};
  const unresCauseSamples = {};
  const unresTextByCause = {};
  let norm = 0;
  let unres = 0;
  let highFlagged = 0;
  const streetUnverifiedNorm = { yes: 0, no: 0 };
  const slashNorm = { yes: 0, no: 0 };
  let gluedDigitLetter = 0;
  let noCommaAdminLeak = 0;

  const rl = readline.createInterface({
    input: fs.createReadStream(RESULTS, { encoding: "utf8" }),
    crlfDelay: Infinity,
  });

  for await (const line of rl) {
    if (!line.trim()) continue;
    const r = JSON.parse(line);
    if (r.status === "NORMALIZED") {
      norm++;
      if ((r.warnings || []).includes("STREET_UNVERIFIED")) streetUnverifiedNorm.yes++;
      else streetUnverifiedNorm.no++;
      if ((r.warnings || []).includes("SLASH_STRUCTURE_UNRESOLVED")) slashNorm.yes++;
      else slashNorm.no++;

      seenNorm++;
      if (reservoirNorm.length < RES_N) reservoirNorm.push(r);
      else {
        const j = Math.floor(rng() * seenNorm);
        if (j < RES_N) reservoirNorm[j] = r;
      }

      const issues = highConfidenceIssues(r);
      if (issues.length) {
        highFlagged++;
        for (const iss of issues) {
          highCounts[iss] = (highCounts[iss] || 0) + 1;
          if (!highSamples[iss]) highSamples[iss] = [];
          if (highSamples[iss].length < 15) {
            highSamples[iss].push({ row: r.row, detail: r.detail, normalized: r.normalizedDetail, street: firstVal(r.components, "street"), house: firstVal(r.components, "houseNumber") });
          }
        }
      }
      if (/[0-9][A-Za-zÀ-ỹ]{2,}/.test(r.detail) && !/\d\s+[A-Za-zÀ-ỹ]/.test(r.detail.match(/[0-9][A-Za-zÀ-ỹ]{2,}[^\s,]*/)?.[0] || "")) {
        gluedDigitLetter++;
      }
      if (!/,/.test(r.detail) && PROVINCE_IN_STREET.test(firstVal(r.components, "street") || r.normalizedDetail || "")) {
        noCommaAdminLeak++;
      }
    } else if (r.status === "UNRESOLVED") {
      unres++;
      const cause = primaryUnresolvedCause(r);
      unresCause[cause] = (unresCause[cause] || 0) + 1;
      if (!unresCauseSamples[cause]) unresCauseSamples[cause] = [];
      if (unresCauseSamples[cause].length < 12) {
        unresCauseSamples[cause].push({
          row: r.row,
          detail: r.detail,
          partial: r.partialDetail,
          unresolved: (r.unresolved || []).map((u) => u.text),
          warnings: (r.warningDetails || []).filter((w) => w.blocks).map((w) => w.code),
        });
      }
      if (!unresTextByCause[cause]) unresTextByCause[cause] = {};
      for (const u of r.unresolved || []) {
        const k = fold(u.text).slice(0, 60);
        if (!k) continue;
        unresTextByCause[cause][k] = (unresTextByCause[cause][k] || 0) + 1;
      }
    }
  }

  const topTexts = {};
  for (const [cause, freq] of Object.entries(unresTextByCause)) {
    topTexts[cause] = Object.entries(freq)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 12)
      .map(([text, count]) => ({ text, count }));
  }

  const randomSample = reservoirNorm.map((r) => ({
    row: r.row,
    detail: r.detail,
    full: r.full,
    ward: r.ward,
    normalized: r.normalizedDetail,
    types: r.componentTypes,
    warnings: r.warnings,
    street: firstVal(r.components, "street"),
    house: firstVal(r.components, "houseNumber"),
    alley: firstVal(r.components, "alley"),
    building: firstVal(r.components, "building"),
    hamlet: firstVal(r.components, "hamlet"),
    org: firstVal(r.components, "organization"),
  }));

  const out = {
    norm,
    unres,
    highFlagged,
    highCounts,
    highSamples,
    streetUnverifiedNorm,
    slashNorm,
    gluedDigitLetter,
    noCommaAdminLeak,
    unresCause,
    unresCauseSamples,
    topTexts,
    randomSample,
  };
  fs.writeFileSync(path.join(__dirname, "deep-analysis.json"), JSON.stringify(out, null, 2));
  fs.writeFileSync(
    path.join(__dirname, "normalized-random-sample.json"),
    JSON.stringify(randomSample, null, 2)
  );
  console.log(JSON.stringify({
    norm, unres, highFlagged, highCounts, streetUnverifiedNorm, slashNorm, gluedDigitLetter, noCommaAdminLeak, unresCause,
  }, null, 2));
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
