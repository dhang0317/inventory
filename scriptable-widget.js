// AI App Hub - iOS / iPadOS Scriptable 主畫面小工具
// 同步自 Firestore (inventory-a86f7 / apps)
// 選用功能：長按小工具 → 編輯小工具 → 在 Parameter 輸入分類名稱（例如「學習」），即可只顯示該分類

const PROJECT_ID = "inventory-a86f7";
const COLLECTION = "apps";
const HUB_URL = "https://dhang0317.github.io/inventory/";
const FIRESTORE_URL = `https://firestore.googleapis.com/v1/projects/${PROJECT_ID}/databases/(default)/documents/${COLLECTION}?pageSize=50`;

const CACHE_FILE = "ai_app_hub_widget_cache.json";
const CATEGORY_FILTER = (args.widgetParameter || "").trim();

// 解析 Firestore REST API 欄位
function readField(fields, key) {
  if (!fields || !fields[key]) return undefined;
  const v = fields[key];
  if ("stringValue" in v) return v.stringValue;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return Number(v.doubleValue);
  return undefined;
}

function normalizeUrl(raw) {
  const s = String(raw || "").trim();
  if (!s) return HUB_URL;
  return /^https?:\/\//i.test(s) ? s : "https://" + s;
}

function shortDomain(url) {
  try {
    return url.replace(/^https?:\/\//i, "").replace(/^www\./i, "").split("/")[0];
  } catch (_) {
    return "";
  }
}

async function fetchApps() {
  const fm = FileManager.local();
  const cachePath = fm.joinPath(fm.cacheDirectory(), CACHE_FILE);

  try {
    const req = new Request(FIRESTORE_URL);
    req.timeoutInterval = 8;
    const data = await req.loadJSON();
    const docs = Array.isArray(data.documents) ? data.documents : [];

    const apps = docs.map((d) => {
      const f = d.fields || {};
      return {
        id: d.name.split("/").pop(),
        name: readField(f, "name") || "未命名",
        url: normalizeUrl(readField(f, "url")),
        category: (readField(f, "category") || "").trim(),
        note: (readField(f, "note") || "").trim(),
        order: readField(f, "order"),
        createdAt: readField(f, "createdAt") || 0
      };
    });

    apps.sort((a, b) => {
      const hasA = typeof a.order === "number" && !Number.isNaN(a.order);
      const hasB = typeof b.order === "number" && !Number.isNaN(b.order);
      if (hasA && hasB && a.order !== b.order) return a.order - b.order;
      if (hasA !== hasB) return hasA ? -1 : 1;
      return (b.createdAt || 0) - (a.createdAt || 0);
    });

    fm.writeString(cachePath, JSON.stringify(apps));
    return apps;
  } catch (err) {
    if (fm.fileExists(cachePath)) {
      try {
        return JSON.parse(fm.readString(cachePath));
      } catch (_) {}
    }
    return [];
  }
}

async function loadFavicon(url) {
  try {
    const req = new Request(
      `https://www.google.com/s2/favicons?domain_url=${encodeURIComponent(url)}&sz=64`
    );
    req.timeoutInterval = 3;
    return await req.loadImage();
  } catch (_) {
    return null;
  }
}

function addLetterBadge(parent, name, size) {
  const box = parent.addStack();
  box.size = new Size(size, size);
  box.cornerRadius = Math.round(size * 0.28);
  box.backgroundColor = new Color("#1A1A1A");
  box.borderColor = new Color("#2A2A2A");
  box.borderWidth = 1;
  box.centerAlignContent();
  const txt = box.addText((name || "A").trim().charAt(0).toUpperCase());
  txt.font = Font.semiboldSystemFont(Math.round(size * 0.45));
  txt.textColor = new Color("#A1A1AA");
}

async function createWidget() {
  const widget = new ListWidget();
  widget.backgroundColor = new Color("#000000");
  widget.setPadding(14, 14, 14, 14);
  widget.url = HUB_URL;

  const allApps = await fetchApps();
  const apps = CATEGORY_FILTER
    ? allApps.filter((a) => a.category === CATEGORY_FILTER)
    : allApps;

  const family = config.widgetFamily || "medium";

  // 頂部標題列
  const header = widget.addStack();
  header.layoutHorizontally();
  header.centerAlignContent();

  const title = header.addText(CATEGORY_FILTER ? `AI App Hub · ${CATEGORY_FILTER}` : "AI App Hub");
  title.font = Font.boldSystemFont(family === "small" ? 13 : 14);
  title.textColor = new Color("#FFFFFF");
  title.lineLimit = 1;

  header.addSpacer();

  if (family !== "small") {
    const badge = header.addText(`${apps.length}`);
    badge.font = Font.mediumSystemFont(11);
    badge.textColor = new Color("#71717A");
  }

  widget.addSpacer(10);

  if (apps.length === 0) {
    widget.addSpacer();
    const empty = widget.addText("目前沒有任何 App");
    empty.font = Font.systemFont(12);
    empty.textColor = new Color("#71717A");
    empty.centerAlignText();
    widget.addSpacer();
    return widget;
  }

  // 小尺寸：顯示前 3 個清單
  if (family === "small") {
    const list = apps.slice(0, 3);
    for (let i = 0; i < list.length; i++) {
      const app = list[i];
      const row = widget.addStack();
      row.layoutHorizontally();
      row.centerAlignContent();
      row.backgroundColor = new Color("#111111");
      row.cornerRadius = 10;
      row.setPadding(6, 8, 6, 8);
      row.borderColor = new Color("#262626");
      row.borderWidth = 1;

      const nameTxt = row.addText(app.name);
      nameTxt.font = Font.mediumSystemFont(12);
      nameTxt.textColor = new Color("#F4F4F5");
      nameTxt.lineLimit = 1;
      row.addSpacer();

      if (i < list.length - 1) widget.addSpacer(6);
    }
    widget.addSpacer();
    return widget;
  }

  // 中尺寸 (2x2 = 4個) / 大尺寸 (2x4 = 8個)，每格皆可直接點擊開啟對應網址
  const rowsCount = family === "large" ? 4 : 2;
  const colsCount = 2;
  const visibleApps = apps.slice(0, rowsCount * colsCount);

  // 並行抓取圖示以加快渲染
  const icons = await Promise.all(visibleApps.map((a) => loadFavicon(a.url)));

  for (let r = 0; r < rowsCount; r++) {
    const rowStack = widget.addStack();
    rowStack.layoutHorizontally();

    for (let c = 0; c < colsCount; c++) {
      const idx = r * colsCount + c;
      const app = visibleApps[idx];

      if (app) {
        const card = rowStack.addStack();
        card.layoutHorizontally();
        card.centerAlignContent();
        card.backgroundColor = new Color("#111111");
        card.cornerRadius = 12;
        card.borderColor = new Color("#262626");
        card.borderWidth = 1;
        card.setPadding(10, 10, 10, 10);
        card.url = app.url;

        const iconImg = icons[idx];
        if (iconImg) {
          const iconBox = card.addStack();
          iconBox.size = new Size(28, 28);
          iconBox.cornerRadius = 8;
          iconBox.backgroundColor = new Color("#1A1A1A");
          iconBox.centerAlignContent();
          const imgEl = iconBox.addImage(iconImg);
          imgEl.imageSize = new Size(18, 18);
          imgEl.cornerRadius = 4;
        } else {
          addLetterBadge(card, app.name, 28);
        }

        card.addSpacer(8);

        const info = card.addStack();
        info.layoutVertically();

        const nameTxt = info.addText(app.name);
        nameTxt.font = Font.semiboldSystemFont(12);
        nameTxt.textColor = new Color("#F4F4F5");
        nameTxt.lineLimit = 1;

        const subTxt = info.addText(app.category || shortDomain(app.url));
        subTxt.font = Font.systemFont(10);
        subTxt.textColor = new Color("#71717A");
        subTxt.lineLimit = 1;

        card.addSpacer();
      } else {
        const spacerCard = rowStack.addStack();
        spacerCard.addSpacer();
      }

      if (c < colsCount - 1) rowStack.addSpacer(8);
    }

    if (r < rowsCount - 1) widget.addSpacer(8);
  }

  return widget;
}

const widget = await createWidget();

if (config.runsInWidget) {
  Script.setWidget(widget);
} else {
  await widget.presentMedium();
}
Script.complete();
