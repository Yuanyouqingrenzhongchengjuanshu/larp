import { C, card, footer, metric, notes, slideBase, t, title } from "./shared.mjs";

export default async function slide08(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "07 / VERIFICATION");
  title(ctx, slide, "验证证据：功能链路已可演示，性能目标保持阶段性口径", "答辩时主动区分“验证通过”和“生产级达标”。");

  metric(ctx, slide, "Web 主链路", "63/63", "Vitest 覆盖创作者、玩家、管理端", 64, 184, 250, "teal");
  metric(ctx, slide, "Java 业务测试", "38/38", "玩家主流程、持久化、内部 AI 目标用例", 344, 184, 250, "gold");
  metric(ctx, slide, "四人样例匹配", "4.61s", "夜巡血簿单次 smoke，角色唯一", 624, 184, 250, "red");
  metric(ctx, slide, "AI 回复预算", "p95 10.20s", "当前未达 <=2s，需优化", 904, 184, 250, "red");

  card(ctx, slide, 64, 350, 1090, 210, C.white, C.line);
  t(ctx, slide, "证据文件", 92, 374, 150, 22, 20, C.ink, true);
  const files = [
    ["Playwright 截图", "output/run-logs/defense-demo/*.png", "页面可视化取证"],
    ["三人终局/结算", "output/lamp-contract-ending-evidence-result.json", "endingType=真相成立，创作者图含 node-ending"],
    ["四人匹配 smoke", "output/night-watch-four-player-smoke-result.json", "4 名玩家同房间，uniqueRoleCount=4"],
    ["Three.js 场景", "output/browser-lamp-contract-three-scene/*summary.json", "canvasHasNonEmptyPixels=true"],
    ["AI 预算采样", "output/larp-ai-response-budget-result.json", "p50=2811ms，p95=10200ms"],
  ];
  files.forEach((row, i) => {
    const y = 418 + i * 26;
    t(ctx, slide, row[0], 96, y, 160, 18, 11, C.gold, true);
    t(ctx, slide, row[1], 272, y, 430, 18, 10.5, C.ink, false, "Aptos");
    t(ctx, slide, row[2], 722, y, 360, 18, 11, C.muted);
  });

  card(ctx, slide, 64, 592, 1090, 46, C.tealSoft, C.tealSoft);
  t(ctx, slide, "结论：项目已具备毕业答辩演示级闭环；后续需要补 5-8 人覆盖、正式并发压测、真实 Milvus 联调和低延迟优化。", 92, 606, 1030, 18, 13, C.ink, true);

  footer(ctx, slide, 8);
  notes(slide, [
    "这一页要把验证讲扎实。不要只说我跑过了，而是指出证据文件和结果。",
    "Web 前端 63 项、Java 业务 38 项是最近已有的关键测试口径。四人匹配是单次 smoke，不能扩大为所有人数档位都稳定达标。",
    "AI 回复预算需要主动承认 p95 没达到 2 秒目标，这反而能体现论文结论严谨：当前是本地演示采样，生产性能还需要继续优化。",
  ]);
  return slide;
}
