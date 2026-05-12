import { C, bulletList, card, footer, notes, slideBase, t, title } from "./shared.mjs";

export default async function slide09(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "08 / BOUNDARIES & Q&A");
  title(ctx, slide, "收束：可以演示的功能、不能夸大的边界、老师追问时的回答锚点", "答辩核心是证明实现闭环与工程判断，而不是把未来计划讲成已完成。");

  card(ctx, slide, 64, 186, 520, 336, C.white, C.line);
  t(ctx, slide, "实现边界", 94, 214, 180, 28, 22, C.red, true);
  bulletList(ctx, slide, [
    { text: "匹配：当前按 scriptId 聚合，不讲标签偏好智能匹配。", color: C.red },
    { text: "Three.js：基础轻场景，不讲完整高拟真 3D 空间。", color: C.gold },
    { text: "AI：已有候选生成、NPC 回复、记忆与校验，不讲生产级知识库治理已完成。", color: C.teal },
    { text: "性能：有本地采样证据，但 2 秒目标未完全达成。", color: C.red },
    { text: "部署：可讲本机服务与 Docker Compose 配置，不讲 K8s 已上线。", color: C.gold },
  ], 96, 266, 432, 43, 14, C.ink);

  card(ctx, slide, 630, 186, 520, 336, C.dark, C.dark);
  t(ctx, slide, "随机问答锚点", 660, 214, 200, 28, 22, C.goldSoft, true);
  bulletList(ctx, slide, [
    { text: "为什么拆 AI 服务？模型适配、记忆、校验独立演进。", color: C.gold, textColor: C.white },
    { text: "如何防幻觉？结构化上下文 + 记忆 + 一致性校验 + 隐藏线索保护。", color: C.teal, textColor: C.white },
    { text: "匹配算法是什么？票据轮询 + scriptId 队列 + 房间/会话生成。", color: C.red, textColor: C.white },
    { text: "怎么证明可运行？截图、测试、JSON 证据和 Playwright 取证。", color: C.gold, textColor: C.white },
    { text: "下一步做什么？低延迟、更多人数档位、真实 Milvus、录屏与小样本问卷。", color: C.teal, textColor: C.white },
  ], 662, 266, 430, 43, 14, C.white);

  card(ctx, slide, 64, 574, 1086, 62, C.goldSoft, C.goldSoft);
  t(ctx, slide, "结束语：本项目完成的是一个可落地、可演示、可测试的国风剧本杀平台 MVP；答辩时保持证据优先、边界清楚。", 92, 594, 1030, 22, 16, C.ink, true);

  footer(ctx, slide, 9);
  notes(slide, [
    "最后一页用于答辩收束。讲完以后可以主动说：我的项目完成了毕业设计的核心演示闭环，但我不会把仍待验证的生产能力讲成已完成。",
    "如果老师开始随机提问，可以围绕右侧五个锚点回答。每个回答都尽量先给技术事实，再给为什么这么设计。",
    "最终结束语建议是：系统实现了一个可落地的国风剧本杀 MVP，后续重点是更多人数档位、正式性能优化、真实向量库联调和演示视频补证。",
  ]);
  return slide;
}
