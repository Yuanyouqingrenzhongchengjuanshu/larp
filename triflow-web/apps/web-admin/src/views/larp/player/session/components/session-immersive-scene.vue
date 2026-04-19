<script setup lang="ts">
import type { LarpId } from '#/api/larp/types';

import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import * as THREE from 'three';

interface SceneNpc {
  npcRoleId: LarpId;
  roleName: string;
  shortIntro?: string;
}

interface SceneClue {
  clueId: LarpId;
  title: string;
  status: string;
}

interface Props {
  camp?: string;
  clues?: SceneClue[];
  npcs?: SceneNpc[];
  objective?: string;
  roleName?: string;
  stageId?: string;
  stageName?: string;
}

const props = withDefaults(defineProps<Props>(), {
  camp: '',
  clues: () => [],
  npcs: () => [],
  objective: '',
  roleName: '',
  stageId: '',
  stageName: '',
});

const canvasRef = ref<HTMLCanvasElement | null>(null);
const sceneRootRef = ref<HTMLElement | null>(null);
const renderMode = ref<'fallback' | 'three'>('fallback');
const renderError = ref('');

const visibleClues = computed(() => props.clues.slice(0, 4));
const visibleNpcs = computed(() => props.npcs.slice(0, 3));
const sceneMetrics = computed(() => [
  { label: 'NPC', value: visibleNpcs.value.length },
  { label: '线索', value: visibleClues.value.length },
  { label: '角色', value: props.roleName ? 1 : 0 },
]);
const sceneTitle = computed(() => {
  if (props.stageName?.includes('对质') || props.stageId?.includes('confrontation')) {
    return '祠堂对质场';
  }
  if (props.stageName?.includes('调查') || props.stageId?.includes('investigation')) {
    return '灯影巷调查场';
  }
  return '灯影巷开局场';
});
const sceneSubtitle = computed(() => props.objective || '以 3D 点位展示当前阶段、NPC 与线索位置。');

let animationFrameId = 0;
let resizeObserver: ResizeObserver | null = null;
let renderer: THREE.WebGLRenderer | null = null;
let scene: THREE.Scene | null = null;
let camera: THREE.PerspectiveCamera | null = null;
let lanternGroup: THREE.Group | null = null;
let markerGroup: THREE.Group | null = null;

function createMaterial(color: number, roughness = 0.8) {
  return new THREE.MeshStandardMaterial({
    color,
    metalness: 0.08,
    roughness,
  });
}

function createLantern(x: number, z: number, scale = 1) {
  const group = new THREE.Group();
  const pole = new THREE.Mesh(
    new THREE.CylinderGeometry(0.025 * scale, 0.025 * scale, 1.55 * scale, 12),
    createMaterial(0x3e2418),
  );
  pole.position.y = 0.75 * scale;

  const lantern = new THREE.Mesh(
    new THREE.SphereGeometry(0.16 * scale, 18, 12),
    new THREE.MeshStandardMaterial({
      color: 0xf2a344,
      emissive: 0xd46b20,
      emissiveIntensity: 1.25,
      roughness: 0.45,
    }),
  );
  lantern.scale.y = 1.25;
  lantern.position.set(0, 1.45 * scale, 0);

  const light = new THREE.PointLight(0xffb15c, 1.2, 4);
  light.position.set(0, 1.45 * scale, 0);

  group.add(pole, lantern, light);
  group.position.set(x, 0, z);
  return group;
}

function createMarker(color: number, x: number, z: number, height: number, scale = 1) {
  const group = new THREE.Group();
  const base = new THREE.Mesh(
    new THREE.CylinderGeometry(0.09 * scale, 0.12 * scale, 0.08 * scale, 18),
    createMaterial(0x21140f, 0.9),
  );
  base.position.y = 0.04 * scale;

  const marker = new THREE.Mesh(
    new THREE.OctahedronGeometry(0.12 * scale, 0),
    new THREE.MeshStandardMaterial({
      color,
      emissive: color,
      emissiveIntensity: 0.55,
      roughness: 0.35,
    }),
  );
  marker.position.y = height;

  const halo = new THREE.Mesh(
    new THREE.TorusGeometry(0.15 * scale, 0.012 * scale, 18, 32),
    new THREE.MeshBasicMaterial({
      color,
      transparent: true,
      opacity: 0.48,
    }),
  );
  halo.rotation.x = -Math.PI / 2;
  halo.position.y = 0.08 * scale;

  group.add(base, marker, halo);
  group.position.set(x, 0.02, z);
  return group;
}

function createPavingStones() {
  const group = new THREE.Group();
  const stoneMaterial = createMaterial(0x64452d, 0.94);

  for (let index = 0; index < 11; index += 1) {
    const width = 0.82 + Math.sin(index * 1.7) * 0.12;
    const depth = 0.34 + Math.cos(index * 1.3) * 0.05;
    const stone = new THREE.Mesh(new THREE.BoxGeometry(width, 0.035, depth), stoneMaterial);
    stone.position.set(index % 2 === 0 ? -0.08 : 0.08, 0.005, 2.25 - index * 0.43);
    stone.rotation.y = (index % 2 === 0 ? -1 : 1) * 0.045;
    group.add(stone);
  }

  return group;
}

function createEvidenceDesk() {
  const group = new THREE.Group();
  const deskMaterial = createMaterial(0x5a3422, 0.82);
  const top = new THREE.Mesh(new THREE.BoxGeometry(0.9, 0.08, 0.42), deskMaterial);
  top.position.set(0, 0.38, -0.86);

  const legGeometry = new THREE.BoxGeometry(0.06, 0.36, 0.06);
  for (const x of [-0.34, 0.34]) {
    for (const z of [-0.14, 0.14]) {
      const leg = new THREE.Mesh(legGeometry, deskMaterial);
      leg.position.set(x, 0.18, -0.86 + z);
      group.add(leg);
    }
  }

  const contract = new THREE.Mesh(
    new THREE.BoxGeometry(0.34, 0.018, 0.22),
    new THREE.MeshStandardMaterial({
      color: 0xe8c98f,
      roughness: 0.76,
    }),
  );
  contract.position.set(-0.14, 0.435, -0.86);
  contract.rotation.y = -0.18;

  const seal = new THREE.Mesh(
    new THREE.CylinderGeometry(0.045, 0.045, 0.018, 20),
    new THREE.MeshStandardMaterial({
      color: 0xb25f4e,
      emissive: 0x48170f,
      emissiveIntensity: 0.2,
      roughness: 0.5,
    }),
  );
  seal.position.set(0.15, 0.45, -0.78);
  seal.rotation.x = Math.PI / 2;

  group.add(top, contract, seal);
  return group;
}

function createBackdrop() {
  const group = new THREE.Group();
  const wall = new THREE.Mesh(
    new THREE.BoxGeometry(3.25, 1.55, 0.16),
    createMaterial(0x34231a, 0.9),
  );
  wall.position.set(0, 0.74, -1.78);

  const plaque = new THREE.Mesh(
    new THREE.BoxGeometry(0.86, 0.34, 0.035),
    new THREE.MeshStandardMaterial({
      color: 0xb68035,
      emissive: 0x2d1608,
      emissiveIntensity: 0.18,
      roughness: 0.58,
    }),
  );
  plaque.position.set(0, 1.18, -1.68);

  const railMaterial = createMaterial(0x21140f, 0.86);
  for (const x of [-1.24, 1.24]) {
    const rail = new THREE.Mesh(new THREE.BoxGeometry(0.1, 1.3, 0.12), railMaterial);
    rail.position.set(x, 0.7, -1.58);
    group.add(rail);
  }

  group.add(wall, plaque);
  return group;
}

function createShrine() {
  const group = new THREE.Group();
  const material = createMaterial(0x46291c);
  const columnGeometry = new THREE.BoxGeometry(0.13, 1.35, 0.13);
  const beamGeometry = new THREE.BoxGeometry(1.45, 0.16, 0.18);
  const roofGeometry = new THREE.ConeGeometry(0.9, 0.26, 4);

  const leftColumn = new THREE.Mesh(columnGeometry, material);
  leftColumn.position.set(-0.55, 0.68, -1.35);
  const rightColumn = new THREE.Mesh(columnGeometry, material);
  rightColumn.position.set(0.55, 0.68, -1.35);
  const beam = new THREE.Mesh(beamGeometry, material);
  beam.position.set(0, 1.34, -1.35);
  const roof = new THREE.Mesh(roofGeometry, createMaterial(0x643824));
  roof.position.set(0, 1.62, -1.35);
  roof.rotation.y = Math.PI / 4;

  group.add(leftColumn, rightColumn, beam, roof);
  return group;
}

function createStreetScene() {
  scene = new THREE.Scene();
  scene.background = new THREE.Color(0x1a120d);
  scene.fog = new THREE.Fog(0x1a120d, 4.8, 10.2);

  camera = new THREE.PerspectiveCamera(42, 1, 0.1, 30);
  camera.position.set(0.18, 2.65, 5.35);
  camera.lookAt(0, 0.5, -0.3);

  scene.add(new THREE.AmbientLight(0xf5d8a2, 0.38));

  const moonLight = new THREE.DirectionalLight(0xb7d7ff, 1.35);
  moonLight.position.set(-2.5, 5, 3);
  scene.add(moonLight);

  const floor = new THREE.Mesh(
    new THREE.PlaneGeometry(7.5, 7.5, 1, 1),
    createMaterial(0x241812, 0.95),
  );
  floor.rotation.x = -Math.PI / 2;
  floor.position.y = -0.02;
  scene.add(floor);

  const path = new THREE.Mesh(
    new THREE.PlaneGeometry(1.25, 6.8, 1, 1),
    new THREE.MeshStandardMaterial({
      color: 0x4a3020,
      roughness: 0.9,
    }),
  );
  path.rotation.x = -Math.PI / 2;
  path.position.y = -0.015;
  scene.add(path);
  scene.add(createPavingStones());

  const wallMaterial = createMaterial(0x2f2119);
  for (const x of [-2.35, 2.35]) {
    const wall = new THREE.Mesh(new THREE.BoxGeometry(0.75, 1.25, 5.8), wallMaterial);
    wall.position.set(x, 0.58, -0.25);
    scene.add(wall);
  }

  scene.add(createBackdrop());
  scene.add(createShrine());
  scene.add(createEvidenceDesk());

  lanternGroup = new THREE.Group();
  lanternGroup.add(
    createLantern(-1.25, 1.3, 0.95),
    createLantern(1.25, 0.2, 0.78),
    createLantern(-1.45, -1.7, 0.7),
  );
  scene.add(lanternGroup);

  markerGroup = new THREE.Group();
  scene.add(markerGroup);
  rebuildMarkers();
}

function rebuildMarkers() {
  if (!markerGroup) {
    return;
  }
  markerGroup.clear();

  const npcPositions: Array<[number, number]> = [
    [-0.72, -0.7],
    [0.72, -0.98],
    [0, -1.95],
  ];
  if (props.roleName) {
    markerGroup.add(createMarker(0xd86645, 0, 1.56, 0.34, 1.12));
  }
  visibleNpcs.value.forEach((_, index) => {
    const [x, z] = npcPositions[index] ?? [0, -0.7 - index * 0.45];
    markerGroup?.add(createMarker(0xd7a74d, x, z, 0.38));
  });

  const cluePositions: Array<[number, number]> = [
    [-0.42, 1.05],
    [0.42, 0.72],
    [-0.65, 0.18],
    [0.65, -0.25],
  ];
  visibleClues.value.forEach((_, index) => {
    const [x, z] = cluePositions[index] ?? [0, 0.4 - index * 0.34];
    markerGroup?.add(createMarker(0x75c7bd, x, z, 0.27));
  });
}

function resizeRenderer() {
  if (!renderer || !camera || !sceneRootRef.value) {
    return;
  }
  const { clientHeight, clientWidth } = sceneRootRef.value;
  const width = Math.max(clientWidth, 240);
  const height = Math.max(clientHeight, 170);
  renderer.setSize(width, height, false);
  camera.aspect = width / height;
  camera.updateProjectionMatrix();
}

function renderLoop() {
  if (!renderer || !scene || !camera) {
    return;
  }
  const time = window.performance.now() / 1000;
  if (lanternGroup) {
    lanternGroup.children.forEach((child, index) => {
      child.rotation.y = Math.sin(time * 0.75 + index) * 0.08;
    });
  }
  if (markerGroup) {
    markerGroup.children.forEach((child, index) => {
      child.position.y = Math.sin(time * 1.45 + index * 0.7) * 0.025;
    });
  }
  renderer.render(scene, camera);
  animationFrameId = window.requestAnimationFrame(renderLoop);
}

function initThreeScene() {
  if (!canvasRef.value || typeof window === 'undefined') {
    return;
  }

  try {
    const context = canvasRef.value.getContext('webgl2', {
      alpha: true,
      antialias: true,
      powerPreference: 'low-power',
      preserveDrawingBuffer: true,
    }) ?? canvasRef.value.getContext('webgl', {
      alpha: true,
      antialias: true,
      powerPreference: 'low-power',
      preserveDrawingBuffer: true,
    });
    if (!context) {
      renderError.value = 'WebGL context unavailable';
      return;
    }

    renderer = new THREE.WebGLRenderer({
      alpha: true,
      antialias: true,
      canvas: canvasRef.value,
      context,
      powerPreference: 'low-power',
      preserveDrawingBuffer: true,
    });
    renderer.setClearAlpha(0);
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.8));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.08;
    createStreetScene();
    resizeRenderer();
    renderMode.value = 'three';
    renderLoop();

    if (typeof ResizeObserver !== 'undefined' && sceneRootRef.value) {
      resizeObserver = new ResizeObserver(resizeRenderer);
      resizeObserver.observe(sceneRootRef.value);
    }
  } catch (error) {
    renderMode.value = 'fallback';
    renderError.value = error instanceof Error ? error.message : 'WebGL 初始化失败';
    disposeThreeScene();
  }
}

function disposeThreeObject(object: THREE.Object3D) {
  object.traverse((item) => {
    if (item instanceof THREE.Mesh) {
      item.geometry.dispose();
      const materials = Array.isArray(item.material) ? item.material : [item.material];
      materials.forEach((material) => material.dispose());
    }
  });
}

function disposeThreeScene() {
  if (animationFrameId) {
    window.cancelAnimationFrame(animationFrameId);
    animationFrameId = 0;
  }
  resizeObserver?.disconnect();
  resizeObserver = null;

  if (scene) {
    disposeThreeObject(scene);
    scene.clear();
  }
  renderer?.dispose();
  renderer = null;
  scene = null;
  camera = null;
  lanternGroup = null;
  markerGroup = null;
}

watch([visibleClues, visibleNpcs], () => {
  rebuildMarkers();
}, { deep: true });

onMounted(() => {
  initThreeScene();
});

onUnmounted(() => {
  disposeThreeScene();
});
</script>

<template>
  <section
    data-testid="session-immersive-scene"
    class="session-immersive-scene"
  >
    <div class="session-immersive-scene__header">
      <div class="session-immersive-scene__heading">
        <span
          aria-hidden="true"
          class="session-immersive-scene__seal"
        ></span>
        <div>
          <p class="session-immersive-scene__eyebrow">Three.js 轻场景</p>
          <h3
            data-testid="session-immersive-scene-stage"
            class="session-immersive-scene__title"
          >
            {{ sceneTitle }} · {{ stageName || '阶段加载中' }}
          </h3>
        </div>
      </div>
      <span class="session-immersive-scene__status">
        {{ renderMode === 'three' ? 'WebGL 渲染' : '降级视图' }}
      </span>
    </div>

    <div
      aria-label="场景摘要"
      class="session-immersive-scene__metrics"
    >
      <span
        v-for="metric in sceneMetrics"
        :key="metric.label"
      >
        <strong>{{ metric.value }}</strong>
        {{ metric.label }}
      </span>
    </div>

    <div
      ref="sceneRootRef"
      class="session-immersive-scene__viewport"
    >
      <canvas
        ref="canvasRef"
        aria-label="玩家局内 Three.js 沉浸式轻场景"
        class="session-immersive-scene__canvas"
        data-testid="session-immersive-scene-canvas"
      />
      <div class="session-immersive-scene__viewport-bar">
        <span>场景窗口</span>
        <strong>{{ sceneTitle }}</strong>
      </div>
      <div class="session-immersive-scene__scene-label session-immersive-scene__scene-label--npc">
        NPC 动态点位
      </div>
      <div class="session-immersive-scene__scene-label session-immersive-scene__scene-label--clue">
        线索热区
      </div>
      <div class="session-immersive-scene__mist"></div>
      <div
        v-if="renderMode === 'fallback'"
        class="session-immersive-scene__fallback"
      >
        <span>WebGL 不可用，保留场景点位摘要</span>
        <small v-if="renderError">{{ renderError }}</small>
      </div>
    </div>

    <p class="session-immersive-scene__summary">
      {{ sceneSubtitle }}
    </p>

    <div class="session-immersive-scene__legend">
      <div class="session-immersive-scene__chip">
        <span class="session-immersive-scene__dot session-immersive-scene__dot--role"></span>
        <span>{{ roleName || '当前角色' }}</span>
      </div>
      <div
        v-if="camp"
        class="session-immersive-scene__chip"
      >
        <span class="session-immersive-scene__dot session-immersive-scene__dot--camp"></span>
        <span>{{ camp }}</span>
      </div>
    </div>

    <div class="session-immersive-scene__points">
      <article
        v-for="npc in visibleNpcs"
        :key="`npc-${npc.npcRoleId}`"
        class="session-immersive-scene__point"
      >
        <span class="session-immersive-scene__point-kind">NPC</span>
        <span class="session-immersive-scene__point-copy">
          <strong>{{ npc.roleName }}</strong>
          <small>{{ npc.shortIntro || '可交互角色' }}</small>
        </span>
      </article>
      <article
        v-for="clue in visibleClues"
        :key="`clue-${clue.clueId}`"
        class="session-immersive-scene__point session-immersive-scene__point--clue"
      >
        <span class="session-immersive-scene__point-kind">线索</span>
        <span class="session-immersive-scene__point-copy">
          <strong>{{ clue.title }}</strong>
          <small>{{ clue.status || '已同步' }}</small>
        </span>
      </article>
      <p
        v-if="!visibleNpcs.length && !visibleClues.length"
        class="session-immersive-scene__empty"
      >
        等待剧情点位同步
      </p>
    </div>
  </section>
</template>

<style scoped lang="scss">
.session-immersive-scene {
  position: relative;
  padding: 14px;
  margin-bottom: 16px;
  overflow: hidden;
  color: var(--larp-text-primary);
  background:
    radial-gradient(circle at 14% 0%, hsl(var(--larp-theme-primary-500) / 0.16), transparent 38%),
    linear-gradient(180deg, var(--larp-panel-bg) 0%, var(--larp-panel-bg-strong) 100%);
  border: 1px solid var(--larp-panel-border);
  border-radius: 22px;
  box-shadow:
    0 18px 42px -30px hsl(var(--larp-theme-primary-900) / 0.48),
    inset 0 1px 0 rgba(255, 250, 242, 0.42);

  &::before {
    position: absolute;
    inset: 0;
    pointer-events: none;
    content: '';
    background-image:
      linear-gradient(hsl(var(--larp-theme-primary-700) / 0.04) 1px, transparent 1px),
      linear-gradient(90deg, hsl(var(--larp-theme-primary-700) / 0.035) 1px, transparent 1px);
    background-size: 22px 22px;
    mask-image: linear-gradient(to bottom, black, transparent 72%);
  }
}

.session-immersive-scene__header {
  position: relative;
  z-index: 1;
  display: flex;
  gap: 12px;
  align-items: flex-start;
  justify-content: space-between;
}

.session-immersive-scene__heading {
  display: flex;
  min-width: 0;
  gap: 10px;
  align-items: flex-start;
}

.session-immersive-scene__seal {
  position: relative;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  overflow: hidden;
  background:
    radial-gradient(circle at 42% 34%, rgba(255, 246, 222, 0.56), transparent 34%),
    conic-gradient(
      from 220deg,
      hsl(var(--larp-theme-primary-300)),
      hsl(var(--larp-theme-primary-600)),
      hsl(var(--larp-theme-primary-400)),
      hsl(var(--larp-theme-primary-300))
    );
  border: 1px solid hsl(var(--larp-theme-primary-200) / 0.48);
  border-radius: 12px;
  box-shadow:
    0 12px 22px -18px hsl(var(--larp-theme-primary-700) / 0.82),
    inset 0 1px 0 rgba(255, 248, 232, 0.48);

  &::after {
    position: absolute;
    inset: 9px 11px;
    content: '';
    border: 1px solid rgba(45, 29, 13, 0.42);
    border-radius: 999px;
    transform: rotate(-18deg);
  }
}

.session-immersive-scene__eyebrow {
  font-size: 10px;
  font-weight: 700;
  color: var(--larp-gold-strong);
  letter-spacing: 0.18em;
}

.session-immersive-scene__title {
  min-width: 0;
  margin-top: 4px;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.45;
}

.session-immersive-scene__status {
  flex: 0 0 auto;
  padding: 4px 9px;
  font-size: 10px;
  font-weight: 700;
  color: var(--larp-gold-strong);
  background: var(--larp-gold-soft);
  border: 1px solid var(--larp-panel-border-strong);
  border-radius: 999px;
}

.session-immersive-scene__metrics {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 7px;
  margin-top: 12px;

  span {
    display: flex;
    gap: 4px;
    align-items: baseline;
    justify-content: center;
    min-width: 0;
    padding: 7px 6px;
    font-size: 11px;
    color: var(--larp-text-secondary);
    background: hsl(var(--larp-theme-primary-500) / 0.08);
    border: 1px solid var(--larp-panel-border);
    border-radius: 12px;
  }

  strong {
    font-size: 15px;
    color: var(--larp-text-primary);
  }
}

.session-immersive-scene__viewport {
  position: relative;
  z-index: 1;
  height: 204px;
  margin-top: 12px;
  overflow: hidden;
  background:
    radial-gradient(circle at 50% 86%, hsl(var(--larp-theme-primary-500) / 0.2), transparent 50%),
    radial-gradient(circle at 15% 18%, rgba(117, 199, 189, 0.12), transparent 26%),
    linear-gradient(180deg, rgba(34, 24, 18, 0.92), rgba(15, 11, 9, 0.98));
  border: 1px solid var(--larp-panel-border-strong);
  border-radius: 18px;
  box-shadow:
    inset 0 0 0 1px rgba(255, 242, 214, 0.08),
    inset 0 -34px 48px rgba(0, 0, 0, 0.36);

  &::after {
    position: absolute;
    inset: 0;
    pointer-events: none;
    content: '';
    background:
      linear-gradient(180deg, rgba(255, 236, 198, 0.08), transparent 34%),
      radial-gradient(circle at 50% 50%, transparent 54%, rgba(0, 0, 0, 0.36) 100%);
  }
}

.session-immersive-scene__canvas {
  display: block;
  width: 100%;
  height: 100%;
}

.session-immersive-scene__mist {
  position: absolute;
  inset: auto -15% 0;
  height: 54px;
  pointer-events: none;
  background: linear-gradient(to top, rgba(14, 9, 7, 0.92), transparent);
}

.session-immersive-scene__viewport-bar,
.session-immersive-scene__scene-label {
  position: absolute;
  z-index: 2;
  pointer-events: none;
}

.session-immersive-scene__viewport-bar {
  top: 10px;
  right: 10px;
  left: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 8px;
  font-size: 10px;
  color: rgba(255, 241, 213, 0.7);
  background: rgba(22, 14, 10, 0.54);
  border: 1px solid rgba(255, 238, 205, 0.12);
  border-radius: 999px;
  backdrop-filter: blur(8px);

  strong {
    max-width: 120px;
    overflow: hidden;
    color: #ffe5ae;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.session-immersive-scene__scene-label {
  padding: 4px 7px;
  font-size: 10px;
  color: #ffe5ae;
  background: rgba(27, 17, 11, 0.6);
  border: 1px solid rgba(255, 229, 174, 0.16);
  border-radius: 999px;
  box-shadow: 0 10px 18px -16px rgba(0, 0, 0, 0.8);

  &--npc {
    top: 72px;
    left: 15px;
  }

  &--clue {
    right: 14px;
    bottom: 42px;
    color: #c6fff3;
    border-color: rgba(117, 199, 189, 0.22);
  }
}

.session-immersive-scene__fallback {
  position: absolute;
  z-index: 3;
  inset: 12px;
  display: grid;
  place-content: center;
  padding: 12px;
  font-size: 12px;
  line-height: 1.6;
  color: #f7e2b6;
  text-align: center;
  background: rgba(18, 12, 8, 0.76);
  border: 1px dashed rgba(247, 226, 182, 0.32);
  border-radius: 14px;

  small {
    display: block;
    max-width: 200px;
    margin-top: 4px;
    overflow: hidden;
    color: rgba(247, 226, 182, 0.64);
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.session-immersive-scene__summary {
  position: relative;
  z-index: 1;
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--larp-text-secondary);
}

.session-immersive-scene__legend {
  position: relative;
  z-index: 1;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.session-immersive-scene__chip {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  min-width: 0;
  padding: 5px 8px;
  font-size: 11px;
  color: var(--larp-text-primary);
  background: hsl(var(--larp-theme-primary-500) / 0.08);
  border: 1px solid var(--larp-panel-border);
  border-radius: 999px;
}

.session-immersive-scene__dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  box-shadow: 0 0 12px currentColor;

  &--role {
    color: var(--larp-danger-text);
    background: currentColor;
  }

  &--camp {
    color: var(--larp-success-text);
    background: currentColor;
  }
}

.session-immersive-scene__points {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: 1fr;
  gap: 8px;
  margin-top: 10px;
}

.session-immersive-scene__point {
  display: flex;
  gap: 8px;
  align-items: center;
  min-width: 0;
  padding: 8px 10px;
  background: var(--larp-page-bg);
  border: 1px solid var(--larp-panel-border);
  border-radius: 13px;

  &--clue {
    background: linear-gradient(180deg, hsl(var(--larp-theme-primary-500) / 0.06), transparent), var(--larp-page-bg);
  }
}

.session-immersive-scene__point-copy {
  display: grid;
  min-width: 0;
  gap: 2px;

  strong,
  small {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  strong {
    font-size: 12px;
    font-weight: 700;
    color: var(--larp-text-primary);
  }

  small {
    font-size: 10px;
    color: var(--larp-text-muted);
  }
}

.session-immersive-scene__point-kind {
  flex: 0 0 auto;
  padding: 2px 6px;
  font-size: 10px;
  font-weight: 700;
  color: var(--larp-gold-strong);
  background: var(--larp-gold-soft);
  border-radius: 999px;
}

.session-immersive-scene__point--clue .session-immersive-scene__point-kind {
  color: var(--larp-success-text);
  background: var(--larp-success-bg);
}

.session-immersive-scene__empty {
  padding: 10px;
  font-size: 12px;
  color: var(--larp-text-muted);
  text-align: center;
  border: 1px dashed var(--larp-panel-border);
  border-radius: 13px;
}
</style>
