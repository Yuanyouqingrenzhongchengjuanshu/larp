import { C, arrow, card, footer, flowNode, notes, slideBase, t, title } from "./shared.mjs";

export default async function slide03(presentation, ctx) {
  const slide = slideBase(presentation, ctx, "02 / ARCHITECTURE");
  title(ctx, slide, "系统架构：Web 多角色工作台 + Spring Boot 业务核心 + FastAPI AI 约束层", "把玩家实时体验、剧本资产维护和 AI 能力拆成明确边界，便于测试与答辩说明。");

  flowNode(ctx, slide, "Web 前端", "Vue 3 / Element Plus / Three.js", 68, 220, 210, C.gold);
  flowNode(ctx, slide, "业务服务", "Spring Boot / larp-business", 342, 220, 250, C.teal);
  flowNode(ctx, slide, "数据层", "MySQL 持久化 / Redis 匹配缓存", 668, 220, 250, C.red);
  flowNode(ctx, slide, "AI 服务", "FastAPI / NPC / Memory / Check", 668, 398, 250, C.teal);
  flowNode(ctx, slide, "模型与检索", "LLM provider / InMemory / Milvus adapter", 986, 398, 220, C.gold);

  arrow(ctx, slide, 288, 252, 44);
  arrow(ctx, slide, 606, 252, 44);
  arrow(ctx, slide, 610, 430, 44);
  arrow(ctx, slide, 928, 430, 44);
  t(ctx, slide, "REST API", 294, 288, 78, 16, 10, C.muted, true, "Aptos", "center");
  t(ctx, slide, "实体 / VO / DTO", 594, 288, 98, 16, 10, C.muted, true, "Aptos", "center");
  t(ctx, slide, "internal AI", 590, 466, 110, 16, 10, C.muted, true, "Aptos", "center");

  card(ctx, slide, 68, 390, 520, 150, C.white, C.line);
  t(ctx, slide, "三类用户入口", 92, 416, 160, 24, 19, C.ink, true);
  t(ctx, slide, "创作者：剧本主档、角色、剧情、线索、发布申请\n玩家：大厅、剧本详情、匹配、房间、会话、结算\n管理端：审核队列、风险事件、会话详情", 92, 456, 450, 70, 15, C.ink);

  card(ctx, slide, 68, 574, 1140, 54, C.tealSoft, C.tealSoft);
  t(ctx, slide, "关键设计边界：AI 通过结构化上下文、记忆和一致性校验参与创作/互动；匹配池只按 scriptId 聚合，避免把偏好标签回退项误讲成当前能力。", 92, 590, 1060, 22, 14, C.ink, true);

  footer(ctx, slide, 3);
  notes(slide, [
    "这一页我会用架构图说明为什么分成三层。前端承担多角色工作台和轻量沉浸场景；Spring Boot 承担核心业务状态；FastAPI 承担 AI 请求、记忆和一致性检查。",
    "拆出 AI 服务的好处是：模型提供方、向量库适配、AI 风险处理可以独立演化，不会把大模型细节塞进 Java 业务服务。",
    "Redis 主要服务匹配和临时状态；MySQL 负责剧本、角色、线索、会话、时间线等持久化数据。",
  ]);
  return slide;
}
