import { C, card, footer, imageFrame, notes, slideBase, t, title } from "./shared.mjs";
import { P } from "./shared.mjs";

export default async function slide05(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "04 / AI CREATION");
  title(ctx, slide, "AI 辅助创作：只生成候选，创作者选择性采纳", "AI 在页内作为辅助工具，不直接覆盖已有剧情资产。");

  await imageFrame(ctx, slide, P.creatorPlot, 56, 182, 560, 420, "剧情编排页：AI 辅助剧情 + 节点/分支编辑", "cover");
  await imageFrame(ctx, slide, P.creatorRoles, 650, 182, 560, 420, "角色设定页：AI 补全、删除角色、底部添加按钮", "cover");

  card(ctx, slide, 70, 624, 346, 54, C.tealSoft, C.tealSoft);
  t(ctx, slide, "流程：点击“AI 辅助剧情” -> 输入模糊意图 -> 生成候选节点/分支 -> 决定采纳或关闭。", 86, 640, 314, 18, 11, C.ink, true);
  card(ctx, slide, 466, 624, 346, 54, C.goldSoft, C.goldSoft);
  t(ctx, slide, "角色：点击“AI 补全此角色” -> 生成公开/私有设定、目标、禁忌 -> 采纳到当前角色。", 482, 640, 314, 18, 11, C.ink, true);
  card(ctx, slide, 862, 624, 346, 54, C.redSoft, C.redSoft);
  t(ctx, slide, "UX 修正：每个角色卡有“删除角色”；“添加玩家角色 / 添加 AI NPC”在底部，滚动后也方便。", 878, 640, 314, 18, 11, C.ink, true);

  footer(ctx, slide, 5);
  notes(slide, [
    "这一页是创作端演示的重点。AI 不替代创作者，只提供候选。创作者可以选择采纳，也可以关闭。",
    "剧情页的演示动作是：点“AI 辅助剧情”，输入类似“把调查阶段补一个账册矛盾分支”，系统出现候选节点和分支后，再说明是否采纳。",
    "角色页可以演示两个细节：一是“AI 补全此角色”生成公开设定、私有设定、说话风格、目标和禁忌；二是每个角色都有删除按钮，添加按钮在页面底部，这是根据前面反馈优化过的体验点。",
  ]);
  return slide;
}
