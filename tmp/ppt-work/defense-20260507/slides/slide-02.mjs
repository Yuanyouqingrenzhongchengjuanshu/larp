import { C, bulletList, card, footer, metric, notes, slideBase, t, title } from "./shared.mjs";

export default async function slide02(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "01 / PROJECT CLAIM");
  title(ctx, slide, "项目目标：把线下剧本杀的关键环节搬到可验证的 Web 闭环", "重点不是做营销页，而是做能创作、能组局、能互动、能收束的系统骨架。");

  const problems = [
    { label: "创作难", text: "角色、线索、剧情分支需要结构化沉淀，单靠长文本很难维护。" },
    { label: "组局难", text: "多人线上开局需要匹配票据、共享房间、角色唯一分配和状态同步。" },
    { label: "AI 不稳", text: "NPC 直接裸接大模型容易幻觉、剧透或破坏当前剧情阶段。" },
  ];
  problems.forEach((item, i) => {
    const x = 64 + i * 384;
    card(ctx, slide, x, 198, 330, 146, C.white, C.line);
    t(ctx, slide, item.label, x + 22, 222, 120, 26, 24, [C.gold, C.teal, C.red][i], true);
    t(ctx, slide, item.text, x + 22, 266, 276, 56, 15, C.ink);
  });

  card(ctx, slide, 64, 390, 1110, 164, C.dark, C.dark);
  t(ctx, slide, "答辩主张", 92, 416, 180, 28, 20, C.goldSoft, true);
  bulletList(ctx, slide, [
    { text: "系统以“创作者工作台 -> 玩家匹配与会话 -> 管理治理”作为主链路。", color: C.gold, textColor: C.white },
    { text: "AI 服务不直接决定游戏结果，而是在创作辅助、NPC 回复、记忆与一致性校验中受约束地工作。", color: C.teal, textColor: C.white },
    { text: "匹配机制当前按剧本 scriptId 聚合；兴趣标签与游戏偏好分池已经按反馈回退。", color: C.red, textColor: C.white },
  ], 94, 462, 1010, 31, 15, C.white);

  metric(ctx, slide, "论文定位", "MVP-ready", "可演示、可验证、可继续扩展", 64, 582, 330, "gold");
  metric(ctx, slide, "风险口径", "边界清楚", "不宣称生产级性能已达标", 454, 582, 330, "teal");
  metric(ctx, slide, "演示策略", "先稳后全", "优先使用已验证样例与截图", 844, 582, 330, "red");

  footer(ctx, slide, 2);
  notes(slide, [
    "这一页讲清楚项目要解决的问题。传统剧本杀线上化，不只是把文字放到网页上，还要把创作资产、匹配队列、多人会话、AI NPC 和结算状态串起来。",
    "我的实现目标是先形成一个稳定的 MVP 骨架：创作者能够维护剧本结构，玩家能够组局进入同一房间，AI 能在受控上下文中回复，结算页可以作为单局收束出口。",
    "这里特别主动说明匹配口径：当前不是标签偏好智能匹配，而是按剧本 ID 聚合匹配池。这样答辩时老师追问算法时，我们不会把已回退的功能讲成现状。",
  ]);
  return slide;
}
