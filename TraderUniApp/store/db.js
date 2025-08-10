import { ref } from "vue";

export const ProductType = {
  Laptop: "Laptop",
  Phone: "Phone",
  GameConsole: "GameConsole",
  Camera: "Camera",
};

const KEY = "notebook_trader_items_v1";

export const items = ref(load());

export function saveItem(item) {
  // upsert by id
  const idx = items.value.findIndex((i) => i.id === item.id);
  if (idx >= 0) items.value[idx] = item;
  else items.value.unshift(item);
  persist();
}

export function clear() {
  items.value = [];
  persist();
}

function persist() {
  try {
    uni.setStorageSync(KEY, JSON.stringify(items.value));
  } catch (e) {
    console.error(e);
  }
}
function load() {
  try {
    const s = uni.getStorageSync(KEY);
    if (s) return JSON.parse(s);
  } catch (e) {}
  return [];
}

export function exportToCsv() {
  const header = [
    "型号",
    "产品类型",
    "成本",
    "实际成交价",
    "进货运费",
    "发货运费",
    "总运费",
    "手续费",
    "当面交易免手续费",
    "转回高",
    "到手利润",
    "是否售出",
    "成交月份",
    "标价",
    "CPU",
    "显卡",
    "内存+储存",
  ];
  const rows = items.value.map((i) => {
    const totalShipping =
      Number(i.inboundShipping || 0) + Number(i.outboundShipping || 0);
    const fee = i.feeWaived ? 0 : Number(i.salePrice || 0) * 0.006;
    const netProfit =
      (Number(i.salePrice || 0) - Number(i.cost || 0) - totalShipping - fee) *
      0.3;
    const rebate = Number(i.salePrice || 0) - fee - netProfit;
    return [
      i.modelName,
      i.productType,
      num(i.cost),
      num(i.salePrice),
      num(i.inboundShipping),
      num(i.outboundShipping),
      num(totalShipping),
      num(fee),
      i.feeWaived ? "是" : "否",
      num(rebate),
      num(netProfit),
      i.sold ? "是" : "否",
      i.dealMonth || "",
      i.listPrice != null ? num(i.listPrice) : "",
      i.cpu || "",
      i.gpu || "",
      i.memoryStorage || "",
    ];
  });
  const csv = [header, ...rows]
    .map((r) => r.map(escapeCsv).join(","))
    .join("\n");
  if (typeof plus !== "undefined" && plus.io) {
    const fileName = `交易明细_${Date.now()}.csv`;
    plus.io.requestFileSystem(
      plus.io.PUBLIC_DOWNLOADS,
      (fs) => {
        fs.root.getFile(
          fileName,
          { create: true },
          (fe) => {
            fe.createWriter((w) => {
              w.write(csv);
              uni.showToast({ title: `已导出到下载/${fileName}` });
            });
          },
          (err) => uni.showToast({ title: "写入失败", icon: "error" })
        );
      },
      (err) => uni.showToast({ title: "无权限", icon: "error" })
    );
  } else {
    // H5 fallback
    const a = document.createElement("a");
    a.href = "data:text/csv;charset=utf-8," + encodeURIComponent(csv);
    a.download = "交易明细.csv";
    a.click();
  }
}

export function importCsvText(text) {
  if (!text) return 0;
  const lines = text.split(/\r?\n/).filter((l) => l.trim().length > 0);
  if (lines.length === 0) return 0;
  const header = splitCsv(lines[0]);
  const hasHeader = header.some((h) => h.includes("型号"));
  const idxMap = hasHeader ? headerIndex(header) : {};
  let count = 0;
  for (let i = hasHeader ? 1 : 0; i < lines.length; i++) {
    const row = splitCsv(lines[i]);
    const item = hasHeader
      ? fromRowWithHeader(row, idxMap)
      : fromRowByPosition(row);
    if (item) {
      saveItem(item);
      count++;
    }
  }
  return count;
}

export function importFromDownloadsSheet(cb) {
  if (typeof plus === "undefined" || !plus.io) {
    cb(false, 0);
    return;
  }
  plus.io.requestFileSystem(
    plus.io.PUBLIC_DOWNLOADS,
    (fs) => {
      fs.root.getFile(
        "Sheet1.csv",
        { create: false },
        (fe) => {
          fe.file((file) => {
            const reader = new plus.io.FileReader();
            reader.onloadend = (e) => {
              const text = e.target.result;
              const n = importCsvText(text);
              cb(true, n);
            };
            reader.readAsText(file, "utf-8");
          });
        },
        (err) => cb(false, 0)
      );
    },
    (err) => cb(false, 0)
  );
}

function headerIndex(cols) {
  const m = {};
  cols.forEach((c, i) => (m[c] = i));
  return m;
}
function col(row, idxMap, ...names) {
  for (const n of names) {
    if (idxMap[n] != null) {
      const v = row[idxMap[n]];
      if (v != null && String(v).trim() !== "") return String(v).trim();
    }
  }
  return null;
}

function fromRowWithHeader(row, idx) {
  const model = col(row, idx, "型号", "型号（红色记录代表有退货）");
  if (!model) return null;
  const type =
    parseProductType(col(row, idx, "产品类型")) || inferTypeByModel(model);
  const cost = parseFlexibleNumber(col(row, idx, "成本")) || 0;
  const sale = parseFlexibleNumber(col(row, idx, "实际成交价")) || 0;
  const totalShipCsv = parseFlexibleNumber(col(row, idx, "总运费"));
  const inShip = parseFlexibleNumber(col(row, idx, "进货运费")) || 0;
  const outShip = parseFlexibleNumber(col(row, idx, "发货运费")) || 0;
  const inbound =
    totalShipCsv != null && inShip === 0 && outShip === 0
      ? totalShipCsv
      : inShip;
  const outbound =
    totalShipCsv != null && inShip === 0 && outShip === 0 ? 0 : outShip;
  const feeWaived =
    parseBoolean(col(row, idx, "当面交易免手续费", "当面交易", "免手续费")) ||
    false;
  const sold = parseBoolean(col(row, idx, "是否售出")) ?? true;
  const month = col(row, idx, "成交月份") || "";
  const listPrice = parseFlexibleNumber(col(row, idx, "标价"));
  const cpu = col(row, idx, "cpu", "CPU") || "";
  const gpu = col(row, idx, "显卡") || "";
  const ms = col(row, idx, "内存+储存") || "";
  return {
    id: Date.now() + Math.random(),
    modelName: model,
    productType: type,
    cost,
    salePrice: sale,
    inboundShipping: inbound,
    outboundShipping: outbound,
    feeWaived,
    sold,
    dealMonth: month,
    listPrice,
    cpu,
    gpu,
    memoryStorage: ms,
  };
}

function fromRowByPosition(row) {
  const model = (row[0] || "").trim();
  if (!model) return null;
  const type = parseProductType(row[1]) || inferTypeByModel(model);
  const cost = parseFlexibleNumber(row[2]) || 0;
  const sale = parseFlexibleNumber(row[3]) || 0;
  const totalShip = parseFlexibleNumber(row[4]);
  const inShip = parseFlexibleNumber(row[7]) || 0;
  const outShip = parseFlexibleNumber(row[8]) || 0;
  const inbound =
    totalShip != null && inShip === 0 && outShip === 0 ? totalShip : inShip;
  const outbound =
    totalShip != null && inShip === 0 && outShip === 0 ? 0 : outShip;
  const sold = parseBoolean(row[9]) ?? true;
  const month = (row[10] || "").trim();
  const listPrice = parseFlexibleNumber(row[11]);
  const cpu = (row[12] || "").trim();
  const gpu = (row[13] || "").trim();
  const ms = (row[14] || "").trim();
  return {
    id: Date.now() + Math.random(),
    modelName: model,
    productType: type,
    cost,
    salePrice: sale,
    inboundShipping: inbound,
    outboundShipping: outbound,
    feeWaived: false,
    sold,
    dealMonth: month,
    listPrice,
    cpu,
    gpu,
    memoryStorage: ms,
  };
}

function num(n) {
  return Number(n || 0).toFixed(2);
}
function escapeCsv(s) {
  s = String(s ?? "");
  if (/[",\n]/.test(s)) return '"' + s.replace(/"/g, '""') + '"';
  return s;
}

function parseFlexibleNumber(text) {
  if (text == null) return null;
  const cleaned = String(text)
    .trim()
    .replace("（退货）", "")
    .replace("（已售出）", "")
    .replace("（游戏机）", "")
    .replace("（手机）", "")
    .replace("（相机）", "")
    .replace("（", "(")
    .replace("）", ")")
    .replace(/\s+/g, "");
  if (cleaned.includes("+"))
    return cleaned
      .split("+")
      .reduce((s, a) => s + (parseFloat(a.replace(/[^\d.]/g, "")) || 0), 0);
  const tokens = cleaned.split(" ");
  if (tokens.length > 1) {
    const last = tokens[tokens.length - 1].replace(/[^\d.]/g, "");
    if (last) return parseFloat(last);
  }
  const num = cleaned.replace(/[^\d.]/g, "");
  return num ? parseFloat(num) : null;
}

function parseBoolean(text) {
  if (text == null) return null;
  const v = String(text).trim().toLowerCase();
  if (["是", "已售", "true", "1", "y", "yes"].includes(v)) return true;
  if (["否", "未售", "false", "0", "n", "no"].includes(v)) return false;
  return null;
}
function parseProductType(text) {
  if (!text) return null;
  const t = String(text).toLowerCase();
  if (t.includes("笔记本") || t.includes("laptop")) return ProductType.Laptop;
  if (t.includes("手机") || t.includes("iphone") || t.includes("phone"))
    return ProductType.Phone;
  if (
    t.includes("游戏机") ||
    t.includes("switch") ||
    t.includes("ps4") ||
    t.includes("ps5")
  )
    return ProductType.GameConsole;
  if (
    t.includes("相机") ||
    t.includes("camera") ||
    t.includes("尼康") ||
    t.includes("佳能")
  )
    return ProductType.Camera;
  return null;
}
function inferTypeByModel(model) {
  const m = String(model).toLowerCase();
  if (/iphone|rog7|一加|oppo|redmi|红魔|华为|pura/.test(m))
    return ProductType.Phone;
  if (/switch|ps4|ps5|xbox|retroid|游戏机/.test(m))
    return ProductType.GameConsole;
  if (/相机|nikon|canon|尼康|佳能/.test(m)) return ProductType.Camera;
  return ProductType.Laptop;
}
