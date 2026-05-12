export const C = {
  bg: "#F7F4EE",
  paper: "#FFFDF8",
  ink: "#17202A",
  muted: "#5A6470",
  line: "#D8CDBB",
  gold: "#B8893E",
  goldSoft: "#EFE2C4",
  teal: "#2D8C84",
  tealSoft: "#DDEDEA",
  red: "#A55243",
  redSoft: "#F3DEDA",
  dark: "#101820",
  dark2: "#1D2B35",
  white: "#FFFFFF",
};

export const P = {
  creatorScripts: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/creator_scripts.png",
  creatorOverview: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/creator_version_overview.png",
  creatorRoles: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/creator_roles.png",
  creatorPlot: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/creator_plot.png",
  playerLobby: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/player_lobby.png",
  playerMatch: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/player_match_success_3p.png",
  playerSession: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/player_session_3p_after_action.png",
  settlement: "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/run-logs/defense-demo/player_settlement_8001.png",
};

export function slideBase(presentation, ctx, section = "DEFENSE") {
  const slide = presentation.slides.add();
  ctx.addShape(slide, { x: 0, y: 0, w: ctx.W, h: ctx.H, fill: C.bg });
  ctx.addShape(slide, { x: 0, y: 0, w: ctx.W, h: 54, fill: C.dark });
  t(ctx, slide, section, 34, 16, 360, 18, 11, C.goldSoft, true, "Microsoft YaHei UI");
  t(ctx, slide, "沉浸式国风剧本杀平台", 1060, 16, 180, 18, 11, "#CBD5DF", false, "Microsoft YaHei UI", "right");
  return slide;
}

export function t(ctx, slide, text, x, y, w, h, size = 20, color = C.ink, bold = false, face = "Microsoft YaHei UI", align = "left") {
  return ctx.addText(slide, {
    text,
    x,
    y,
    w,
    h,
    fontSize: size,
    color,
    bold,
    typeface: face,
    align,
    valign: "top",
    insets: { left: 0, right: 0, top: 0, bottom: 0 },
  });
}

export function title(ctx, slide, text, subtitle = "") {
  t(ctx, slide, text, 58, 82, 1030, 74, 30, C.ink, true, "Microsoft YaHei UI");
  if (subtitle) t(ctx, slide, subtitle, 60, 160, 930, 28, 14, C.muted);
}

export function card(ctx, slide, x, y, w, h, fill = C.paper, line = C.line) {
  return ctx.addShape(slide, {
    x,
    y,
    w,
    h,
    fill,
    line: ctx.line(line, 1),
  });
}

export function pill(ctx, slide, text, x, y, w, color = C.teal, fill = C.tealSoft) {
  card(ctx, slide, x, y, w, 30, fill, fill);
  t(ctx, slide, text, x + 12, y + 8, w - 24, 14, 10, color, true);
}

export function metric(ctx, slide, label, value, hint, x, y, w, tone = "teal") {
  const accent = tone === "gold" ? C.gold : tone === "red" ? C.red : C.teal;
  const soft = tone === "gold" ? C.goldSoft : tone === "red" ? C.redSoft : C.tealSoft;
  card(ctx, slide, x, y, w, 112, C.paper, C.line);
  ctx.addShape(slide, { x, y, w: 7, h: 112, fill: accent, line: ctx.line(accent, 0) });
  t(ctx, slide, label, x + 22, y + 18, w - 44, 18, 12, C.muted, true);
  t(ctx, slide, value, x + 22, y + 42, w - 44, 32, 28, accent, true);
  t(ctx, slide, hint, x + 22, y + 80, w - 44, 18, 10, C.muted);
  ctx.addShape(slide, { x: x + w - 34, y: y + 16, w: 18, h: 18, fill: soft, line: ctx.line(soft, 0) });
}

export function bulletList(ctx, slide, items, x, y, w, lineH = 28, size = 15, color = C.ink) {
  items.forEach((item, index) => {
    const top = y + index * lineH;
    ctx.addShape(slide, { x, y: top + 8, w: 7, h: 7, fill: item.color || C.gold, line: ctx.line(item.color || C.gold, 0) });
    t(ctx, slide, item.text || item, x + 18, top, w - 18, lineH, size, item.textColor || color, item.bold || false);
  });
}

export function flowNode(ctx, slide, label, sub, x, y, w, accent = C.teal) {
  card(ctx, slide, x, y, w, 92, C.white, C.line);
  ctx.addShape(slide, { x, y, w, h: 6, fill: accent, line: ctx.line(accent, 0) });
  t(ctx, slide, label, x + 16, y + 20, w - 32, 22, 17, C.ink, true);
  t(ctx, slide, sub, x + 16, y + 52, w - 32, 28, 11, C.muted);
}

export function arrow(ctx, slide, x, y, w, text = "->") {
  t(ctx, slide, text, x, y, w, 24, 22, C.gold, true, "Aptos", "center");
}

export async function imageFrame(ctx, slide, imagePath, x, y, w, h, label = "", fit = "contain") {
  card(ctx, slide, x, y, w, h, C.white, C.line);
  await ctx.addImage(slide, { path: imagePath, x: x + 8, y: y + 8, w: w - 16, h: h - (label ? 40 : 16), fit, alt: label || imagePath });
  if (label) t(ctx, slide, label, x + 14, y + h - 26, w - 28, 15, 10, C.muted);
}

export function notes(slide, content) {
  const text = Array.isArray(content) ? content.join("\n") : content;
  if (slide.speakerNotes?.setText) {
    slide.speakerNotes.setText(text);
  }
}

export function footer(ctx, slide, n) {
  t(ctx, slide, String(n).padStart(2, "0"), 1194, 666, 42, 18, 11, C.muted, true, "Aptos", "right");
}
