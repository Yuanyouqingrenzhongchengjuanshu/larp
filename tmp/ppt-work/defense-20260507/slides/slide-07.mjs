import { C, card, footer, imageFrame, notes, slideBase, t, title } from "./shared.mjs";
import { P } from "./shared.mjs";

export default async function slide07(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "06 / LIVE DEMO SCRIPT");
  title(ctx, slide, "现场演示剧本：先讲创作，再跑玩家，再落到结算页", "把随机风险压低：优先使用已验证样例和截图，现场变动只作为补充。");

  const rows = [
    ["创作者", "进入版本总览 -> 角色设定 -> 剧情编排", "展示保存读回、底部添加角色、删除角色、AI 候选采纳"],
    ["AI 创作", "点击 AI 辅助剧情 / AI 补全此角色", "输入模糊意图，生成候选；强调“人工采纳，不自动覆盖”"],
    ["玩家 1", "说话：我先观察四周，再向关键 NPC 追问最不合理的细节。", "出现玩家气泡，时间线记录动作"],
    ["玩家 2", "调查：我检查旧账残页和灯牌，找出时间线矛盾。", "侧栏线索状态变化，阶段推进到调查"],
    ["玩家 3", "使用线索：公开旧契残页、三更口供和账册撕痕。", "推进祠堂对质，点击“查看结算页”"],
  ];
  rows.forEach((row, i) => {
    const y = 184 + i * 82;
    card(ctx, slide, 64, y, 700, 64, i % 2 ? C.white : C.paper, C.line);
    t(ctx, slide, row[0], 84, y + 18, 90, 20, 15, i < 2 ? C.gold : C.teal, true);
    t(ctx, slide, row[1], 190, y + 12, 300, 36, 12, C.ink);
    t(ctx, slide, row[2], 512, y + 12, 226, 36, 11, C.muted);
  });

  await imageFrame(ctx, slide, P.settlement, 804, 184, 370, 392, "结算页：ENDING TYPE / 阵营结果 / 角色结果 / 单局反馈", "cover");
  card(ctx, slide, 804, 598, 370, 56, C.redSoft, C.redSoft);
  t(ctx, slide, "边界说明：结算接口已验证“真相成立”样例；实时会话 runtime 保持在 stage-confrontation，通过 settlementReady/结算页收束。", 820, 614, 338, 26, 10.5, C.ink, true);

  footer(ctx, slide, 7);
  notes(slide, [
    "这一页是我现场操作时的备忘。先走创作者，再走玩家，最后打开结算页。",
    "玩家三段话可以按这页照着输入：玩家 1 负责观察并追问，玩家 2 负责调查线索，玩家 3 负责使用线索公开证据。这样能自然推进到调查和对质。",
    "如果现场时间紧，可以只做玩家 1 的动作，然后切到已取证截图和结算页。解释时要保留边界：当前运行时以 stage-confrontation 加结算页作为可演示终局，不说 currentStageId 已跳到 node-ending。",
  ]);
  return slide;
}
