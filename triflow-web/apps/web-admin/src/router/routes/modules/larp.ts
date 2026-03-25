import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      icon: 'lucide:drama',
      order: 9,
      title: '剧本杀平台',
    },
    name: 'LarpPlatform',
    path: '/larp',
    children: [
      {
        name: 'LarpHome',
        path: '/larp/home',
        component: () => import('#/views/larp/home/index.vue'),
        meta: {
          icon: 'lucide:house',
          title: '平台首页',
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:users-round',
      order: 10,
      title: '玩家端',
    },
    name: 'LarpPlayer',
    path: '/player',
    children: [
      {
        name: 'LarpPlayerLobby',
        path: '/player/lobby',
        component: () => import('#/views/larp/player/lobby/index.vue'),
        meta: {
          icon: 'lucide:layout-grid',
          title: '玩家大厅',
        },
      },
      {
        name: 'LarpPlayerScriptDetail',
        path: '/player/scripts/:scriptId',
        component: () => import('#/views/larp/player/script-detail/index.vue'),
        meta: {
          hideInMenu: true,
          title: '剧本详情',
        },
      },
      {
        name: 'LarpPlayerMatching',
        path: '/player/matching/:ticketId',
        component: () => import('#/views/larp/player/matching/index.vue'),
        meta: {
          hideInMenu: true,
          title: '匹配页',
        },
      },
      {
        name: 'LarpPlayerOpening',
        path: '/player/rooms/:roomId/opening',
        component: () => import('#/views/larp/player/opening/index.vue'),
        meta: {
          hideInMenu: true,
          title: '开局页',
        },
      },
      {
        name: 'LarpPlayerSession',
        path: '/player/sessions/:sessionId',
        component: () => import('#/views/larp/player/session/index.vue'),
        meta: {
          hideInMenu: true,
          title: '剧本房间',
        },
      },
      {
        name: 'LarpPlayerSettlement',
        path: '/player/sessions/:sessionId/settlement',
        component: () => import('#/views/larp/player/settlement/index.vue'),
        meta: {
          hideInMenu: true,
          title: '结算页',
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:scroll-text',
      order: 11,
      title: '创作端',
    },
    name: 'LarpCreator',
    path: '/creator',
    children: [
      {
        name: 'LarpCreatorScripts',
        path: '/creator/scripts',
        component: () => import('#/views/larp/creator/scripts/index.vue'),
        meta: {
          icon: 'lucide:library-big',
          title: '创作台',
        },
      },
      {
        name: 'LarpCreatorScriptCreate',
        path: '/creator/scripts/new',
        component: () => import('#/views/larp/creator/script-create/index.vue'),
        meta: {
          hideInMenu: true,
          title: '新建剧本',
        },
      },
      {
        name: 'LarpCreatorScriptDetail',
        path: '/creator/scripts/:scriptId',
        component: () => import('#/views/larp/creator/script-detail/index.vue'),
        meta: {
          hideInMenu: true,
          title: '剧本总览',
        },
      },
      {
        name: 'LarpCreatorVersionOverview',
        path: '/creator/script-versions/:versionId/overview',
        component: () => import('#/views/larp/creator/version-overview/index.vue'),
        meta: {
          hideInMenu: true,
          title: '版本总览',
        },
      },
      {
        name: 'LarpCreatorVersionRoles',
        path: '/creator/script-versions/:versionId/roles',
        component: () => import('#/views/larp/creator/version-roles/index.vue'),
        meta: {
          hideInMenu: true,
          title: '角色编辑',
        },
      },
      {
        name: 'LarpCreatorVersionPlot',
        path: '/creator/script-versions/:versionId/plot',
        component: () => import('#/views/larp/creator/version-plot/index.vue'),
        meta: {
          hideInMenu: true,
          title: '剧情编排',
        },
      },
      {
        name: 'LarpCreatorVersionClues',
        path: '/creator/script-versions/:versionId/clues',
        component: () => import('#/views/larp/creator/version-clues/index.vue'),
        meta: {
          hideInMenu: true,
          title: '线索编辑',
        },
      },
      {
        name: 'LarpCreatorVersionAiAssist',
        path: '/creator/script-versions/:versionId/ai-assist',
        component: () => import('#/views/larp/creator/version-ai-assist/index.vue'),
        meta: {
          hideInMenu: true,
          title: 'AI 辅助',
        },
      },
      {
        name: 'LarpCreatorVersionRelease',
        path: '/creator/script-versions/:versionId/release',
        component: () => import('#/views/larp/creator/version-release/index.vue'),
        meta: {
          hideInMenu: true,
          title: '发布申请',
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:shield-check',
      order: 12,
      title: '治理端',
    },
    name: 'LarpAdmin',
    path: '/admin',
    children: [
      {
        name: 'LarpAdminReviewQueue',
        path: '/admin/review-queue',
        component: () => import('#/views/larp/admin/review-queue/index.vue'),
        meta: {
          icon: 'lucide:list-todo',
          title: '审核队列',
        },
      },
      {
        name: 'LarpAdminScriptReview',
        path: '/admin/scripts/:scriptId/review',
        component: () => import('#/views/larp/admin/script-review/index.vue'),
        meta: {
          hideInMenu: true,
          title: '审核详情',
        },
      },
      {
        name: 'LarpAdminRiskEvents',
        path: '/admin/risk-events',
        component: () => import('#/views/larp/admin/risk-events/index.vue'),
        meta: {
          icon: 'lucide:triangle-alert',
          title: '风险事件',
        },
      },
      {
        name: 'LarpAdminSessionDetail',
        path: '/admin/sessions/:sessionId',
        component: () => import('#/views/larp/admin/session-detail/index.vue'),
        meta: {
          hideInMenu: true,
          title: '会话详情',
        },
      },
    ],
  },
];

export default routes;
