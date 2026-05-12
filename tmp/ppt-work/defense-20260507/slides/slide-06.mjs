import { C, footer, imageFrame, notes, slideBase, t, title } from "./shared.mjs";
import { P } from "./shared.mjs";

export default async function slide06(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "05 / PLAYER LOOP");
  title(ctx, slide, "玩家链路：大厅选本、按剧本匹配、同房间会话、结算页收束", "演示用 jack / mask / chen 三个账号进入《灯影旧契》。");

  await imageFrame(ctx, slide, P.playerMatch, 64, 182, 520, 220, "匹配成功：3/3，房间 7001，候选玩家已接受", "contain");
  await imageFrame(ctx, slide, P.playerSession, 64, 424, 520, 220, "会话页：玩家气泡、行动类型、Three.js 轻场景、NPC/线索侧栏", "contain");

  const steps = [
    ["大厅", "浏览可匹配剧本"],
    ["详情", "查看《灯影旧契》并发起匹配"],
    ["匹配", "按 scriptId 聚合，3 人成局"],
    ["房间", "进入共享会话与角色视角"],
    ["局内", "说话 / 调查 / 使用线索"],
    ["结算", "查看阵营、角色结果和反馈"],
  ];
  steps.forEach((step, i) => {
    const x = 640 + (i % 2) * 266;
    const y = 196 + Math.floor(i / 2) * 130;
    ctx.addShape(slide, { x, y, w: 230, h: 78, fill: C.white, line: ctx.line(C.line, 1) });
    t(ctx, slide, step[0], x + 18, y + 16, 100, 22, 20, i % 2 ? C.teal : C.gold, true);
    t(ctx, slide, step[1], x + 18, y + 46, 186, 18, 11, C.muted);
    if (i < steps.length - 1) t(ctx, slide, "->", x + 224, y + 26, 34, 22, 20, C.gold, true, "Aptos", "center");
  });

  t(ctx, slide, "演示口径", 642, 590, 120, 22, 18, C.red, true);
  t(ctx, slide, "当前匹配不是兴趣标签/游戏偏好分池；多人同局、共享房间与唯一角色分配仍保留。", 642, 620, 520, 22, 14, C.ink);

  footer(ctx, slide, 6);
  notes(slide, [
    "玩家演示时建议开三个浏览器上下文，分别登录 jack、mask、chen。",
    "三个账号都选择《灯影旧契》并发起匹配，匹配页会出现人数凑齐和房间信息。现场房间号可能递增，所以讲解时说房间号是系统生成，截图中的 7001 是本次取证样例。",
    "进入会话后，重点展示三件事：聊天气泡、右侧 Three.js 轻场景、NPC 和线索列表。动作类型可以切换说话、调查、使用线索。",
  ]);
  return slide;
}
