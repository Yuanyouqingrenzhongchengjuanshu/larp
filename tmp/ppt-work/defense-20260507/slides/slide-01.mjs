import { C, P, footer, imageFrame, metric, notes, pill, slideBase, t } from "./shared.mjs";

export default async function slide01(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "GRADUATION DEFENSE");

  t(ctx, slide, "沉浸式国风剧本杀平台", 60, 104, 590, 58, 38, C.ink, true);
  t(ctx, slide, "的设计与实现", 60, 160, 420, 48, 32, C.ink, true);
  t(ctx, slide, "答辩汇报 · 项目演示 · 随机问答准备", 62, 226, 520, 26, 16, C.muted);
  pill(ctx, slide, "Vue 3 + Spring Boot + FastAPI + MySQL + Redis", 62, 276, 430, C.teal, C.tealSoft);
  pill(ctx, slide, "样例剧本：灯影旧契 / 夜巡血簿", 62, 316, 308, C.gold, C.goldSoft);

  metric(ctx, slide, "核心交付", "三端闭环", "创作者 / 玩家 / 管理端主链路", 62, 410, 172, "gold");
  metric(ctx, slide, "演示证据", "3 人同局", "灯影旧契房间与会话截图", 252, 410, 172, "teal");
  metric(ctx, slide, "样例扩展", "4 人成局", "夜巡血簿 smoke 证据", 442, 410, 172, "red");

  await imageFrame(ctx, slide, P.playerSession, 710, 88, 500, 560, "玩家会话页：聊天、轻场景、NPC 与线索同步", "cover");
  footer(ctx, slide, 1);
  notes(slide, [
    "各位老师好，我汇报的题目是《沉浸式国风剧本杀平台的设计与实现》。",
    "这次答辩我会按三段讲：第一，系统为什么这样设计；第二，现场演示创作者和玩家主链路；第三，说明测试证据、实现边界和后续优化。",
    "这里先说明口径：当前项目是毕业设计 MVP，可演示创作、匹配、会话和结算闭环，不把生产级高并发、完整 3D 空间或全部人数档位说成已完成。",
  ]);
  return slide;
}
