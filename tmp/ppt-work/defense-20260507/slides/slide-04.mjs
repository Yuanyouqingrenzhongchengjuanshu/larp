import { C, bulletList, footer, imageFrame, notes, slideBase, t, title } from "./shared.mjs";
import { P } from "./shared.mjs";

export default async function slide04(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "03 / CREATOR WORKFLOW");
  title(ctx, slide, "创作者工作台：从主档到发布申请的结构化创作链路", "演示选择已验证样例《灯影旧契》，现场不依赖临时造数。");

  await imageFrame(ctx, slide, P.creatorOverview, 64, 188, 670, 410, "版本总览：完成度、剧情节点、分支、发布状态与缺口", "contain");
  t(ctx, slide, "稳定演示路径", 784, 188, 250, 26, 24, C.ink, true);
  bulletList(ctx, slide, [
    { text: "1. 登录 root/root，进入“创作台”", color: C.gold },
    { text: "2. 打开《灯影旧契》的剧本总览与版本工作台", color: C.gold },
    { text: "3. 在版本总览确认完成度、节点数、分支数和发布状态", color: C.teal },
    { text: "4. 进入角色设定、剧情编排、线索定义、发布申请", color: C.teal },
    { text: "5. 说明当前版本可保存、可读回、可继续流转", color: C.red },
  ], 786, 244, 360, 46, 15, C.ink);

  t(ctx, slide, "可答辩点", 784, 500, 250, 22, 18, C.gold, true);
  t(ctx, slide, "创作者端不是单个表单，而是一个版本化工作台。剧本主档、角色、剧情节点、分支、线索和发布申请分别管理，降低后续扩展成本。", 786, 532, 370, 68, 14, C.muted);

  footer(ctx, slide, 4);
  notes(slide, [
    "演示创作者端时，我会先进入版本总览页。这个页面适合作为总入口，因为老师能直接看到完成度、剧情节点、分支和发布状态。",
    "我会说明这里不是临时静态页面，后面进入角色、剧情、线索、发布页后保存的内容可以回到总览页读回。",
    "如果老师追问为什么要有版本，回答是：剧本创作会反复迭代，版本化可以把主档和某次具体草稿分开，便于审核、回滚和后续扩展。",
  ]);
  return slide;
}
