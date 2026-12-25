import * as T from 'three';
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js';

/*
 * Đi bộ trong phòng khám. Mô hình và ánh sáng được tính sẵn bằng Blender nên three.js chỉ phải hiển thị.
 * Tọa độ trong tệp này theo Blender: x sang phải, y vào trong, z lên trên, đơn vị mét.
 */

export interface RoomCall { room: number; now: string | null; next: string | null }

export interface Walk {
  setCalls(calls: RoomCall[]): void;
  /** Đi tới điểm dừng thứ {@code stop}; số lẻ là vị trí giữa hai điểm. */
  go(stop: number): void;
  destroy(): void;
}

type Point = [number, number, number];
interface Key { k: number; p: Point; l: Point; f: number }

// Điểm dừng số nguyên khớp với từng đoạn chữ; điểm lẻ là lối đi qua cửa để không xuyên tường.
const KEYS: Key[] = [
  { k: 0, p: [11.9, 2.05, 1.62], l: [3.2, 4.45, 1.2], f: 52 },
  { k: 1, p: [5.55, 2.35, 1.56], l: [1.9, 2.75, 1.16], f: 54 },
  { k: 2, p: [10.9, 1.2, 1.8], l: [6.5, 5.7, 0.92], f: 58 },
  { k: 2.5, p: [4.2, 4.6, 1.6], l: [2.9, 8, 1.4], f: 54 },
  { k: 3, p: [2.75, 6.95, 1.6], l: [1.72, 10.3, 0.92], f: 60 },
  { k: 3.45, p: [3.3, 5.2, 1.6], l: [2.7, 8, 1.3], f: 54 },
  { k: 4, p: [4.35, 3.75, 1.62], l: [2.2, 4.12, 1.0], f: 46 },
];

const vector = ([x, y, z]: Point) => new T.Vector3(x, z, -y);

let patched = false;

function patchShaders() {
  if (patched) return;
  patched = true;
  // Lightmap đã chứa toàn bộ ánh sáng khuếch tán, nên ảnh môi trường chỉ dùng cho phản chiếu.
  T.ShaderChunk.lights_fragment_maps = T.ShaderChunk.lights_fragment_maps.replace(/iblIrradiance \+= getIBLIrradiance\([^;]*;/, '');
  // Tăng tương phản và độ đậm màu cho khớp với bản kết xuất gốc.
  T.ShaderChunk.tonemapping_pars_fragment = T.ShaderChunk.tonemapping_pars_fragment.replace(
    'color = agxDefaultContrastApprox( color );',
    `color = agxDefaultContrastApprox( color );
    { float y = dot( color, vec3( .2126, .7152, .0722 ) );
      color = pow( max( color, vec3( 0. ) ), vec3( 1.42 ) ) * 1.09;
      y = dot( color, vec3( .2126, .7152, .0722 ) );
      color = max( mix( vec3( y ), color, 1.12 ), vec3( 0. ) ); }`,
  );
}

interface Info { maps: string[]; scale: number; bytes: Record<string, number> }

/** Tải mọi tệp và báo phần trăm theo số byte thật. */
async function download(base: string, onProgress: (ratio: number) => void) {
  const info = (await (await fetch(`${base}info.json`)).json()) as Info;
  const total = Object.values(info.bytes).reduce((a, b) => a + b, 0);
  let received = 0;
  const load = async (name: string) => {
    const response = await fetch(base + name);
    if (!response.ok || !response.body) throw new Error(`Không tải được ${name}`);
    const reader = response.body.getReader();
    const chunks: BlobPart[] = [];
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      chunks.push(value);
      received += value.length;
      onProgress(Math.min(1, received / total));
    }
    return new Blob(chunks);
  };
  const [glb, ...maps] = await Promise.all(['clinic.glb', ...info.maps.map((n) => `lm-${n}.webp`)].map(load));
  const lightmaps: Record<string, T.Texture> = {};
  await Promise.all(maps.map(async (blob, i) => {
    const t = new T.Texture(await createImageBitmap(blob, { colorSpaceConversion: 'none' }));
    t.colorSpace = T.SRGBColorSpace;
    t.flipY = false;
    t.channel = 1;
    t.anisotropy = 4;
    t.needsUpdate = true;
    lightmaps[info.maps[i]!] = t;
  }));
  const buffer = await glb!.arrayBuffer();
  const loader = new GLTFLoader();
  // Nạp ảnh bằng thẻ <img> thay cho fetch(blob:), để không phải nới chính sách CSP connect-src.
  loader.register((parser) => {
    (parser as unknown as { textureLoader: T.TextureLoader }).textureLoader = new T.TextureLoader(parser.options.manager);
    return { name: 'anh-trong-mo-hinh' };
  });
  const model = await loader.parseAsync(buffer, '');
  return { root: model.scene, lightmaps, scale: info.scale };
}

const SKY_VERTEX = 'varying vec2 u;void main(){u=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}';
const SKY_FRAGMENT = `varying vec2 u;void main(){float h=smoothstep(.30,.42,u.y);
  vec3 c=mix(vec3(.80,.86,.86),mix(vec3(.93,.96,.97),vec3(.80,.90,.97),smoothstep(.4,.9,u.y)),h);gl_FragColor=vec4(c,1.);}`;

/** Ngoài vách kính: nền trời sáng dần xuống mặt đất. */
function addSky(scene: T.Scene) {
  const front = new T.Mesh(
    new T.PlaneGeometry(60, 16),
    new T.ShaderMaterial({ side: T.DoubleSide, toneMapped: false, vertexShader: SKY_VERTEX, fragmentShader: SKY_FRAGMENT }),
  );
  front.position.set(7, 3, 9);
  const side = front.clone();
  side.rotation.y = Math.PI / 2;
  side.position.set(24, 3, -3);
  scene.add(front, side);
}

/** Thảm gạch bông ở sảnh: khung chữ nhật theo x, y của Blender, mỗi viên 30 cm, có một hàng gạch viền. */
const RUG = { from: [0.75, 0.75], to: [12.75, 5.55], tile: 0.3 };

/** Ảnh gạch vẽ từ tệp SVG dùng chung với giao diện, để hoa văn trong phòng và trên trang luôn là một. */
async function tileTexture(anisotropy: number) {
  const image = new Image();
  image.src = '/pattern/bong.svg';
  await image.decode();
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = 1024;
  canvas.getContext('2d')!.drawImage(image, 0, 0, 1024, 1024);
  const t = new T.CanvasTexture(canvas);
  t.colorSpace = T.SRGBColorSpace;
  t.wrapS = t.wrapT = T.RepeatWrapping;
  t.anisotropy = anisotropy;
  return t;
}

/** Trộn gạch bông vào màu sàn theo tọa độ thật, nên ánh sáng nướng sẵn và phản chiếu của sàn vẫn giữ nguyên. */
function layTiles(m: T.MeshStandardMaterial, tiles: T.Texture, laid: { value: number }) {
  m.onBeforeCompile = (shader) => {
    Object.assign(shader.uniforms, { tiles: { value: tiles }, laid, rug: { value: new T.Vector4(...RUG.from, ...RUG.to) }, size: { value: RUG.tile } });
    shader.vertexShader = shader.vertexShader.replace('#include <common>', '#include <common>\nvarying vec2 vFloor;')
      .replace('#include <project_vertex>', '#include <project_vertex>\nvec4 fw = modelMatrix * vec4(transformed, 1.); vFloor = vec2(fw.x, -fw.z);');
    shader.fragmentShader = shader.fragmentShader.replace('#include <common>', `#include <common>
      varying vec2 vFloor; uniform sampler2D tiles; uniform float laid; uniform vec4 rug; uniform float size;`)
      .replace('#include <map_fragment>', `#include <map_fragment>
      {
        vec2 inside = min(vFloor - rug.xy, rug.zw - vFloor);
        float edge = min(inside.x, inside.y);
        vec2 at = (vFloor - rug.xy) / size;
        vec2 dx = dFdx(at) * .5, dy = dFdy(at) * .5;
        vec2 cell = floor(at);
        // Mỗi viên đặt xuống khi vòng loang tới nó, lệch nhau một chút như thợ lát tay.
        float when = length((cell + .5) * size + rug.xy - vec2(3.2, 3.2)) + fract(sin(dot(cell, vec2(12.9, 78.2))) * 43758.5) * 1.4;
        float down = smoothstep(0., .7, laid - when);
        vec2 local = (fract(at) - .5) / max(down, .001) + .5;
        float whole = step(0., min(min(local.x, local.y), min(1. - local.x, 1. - local.y)));
        vec3 pattern = textureGrad(tiles, (cell + clamp(local, 0., 1.)) * .5, dx, dy).rgb;
        vec2 f = abs(fract(at) - .5);
        float grout = smoothstep(.492, .5 , max(f.x, f.y)) * .16;
        vec3 border = vec3(.012, .19, .5);
        pattern = edge < size * .4 ? border : pattern;
        diffuseColor.rgb = mix(diffuseColor.rgb, pattern * .86 * (1. - grout), step(0., edge) * whole * step(.001, down));
      }`);
  };
  m.customProgramCacheKey = () => 'gach-bong';
}

type Zone = 'lobby' | 'room';

function dress(root: T.Object3D, lightmaps: Record<string, T.Texture>, scale: number, anisotropy: number, tiles: T.Texture, laid: { value: number }) {
  const screens: Record<string, T.Mesh> = {};
  const reflective: [T.MeshStandardMaterial, Zone][] = [];
  root.traverse((o) => {
    if (!(o instanceof T.Mesh)) return;
    let top: T.Object3D = o;
    while (top.parent && top.parent !== root) top = top.parent;
    const zone = top.name;
    const m = (o.material as T.MeshStandardMaterial).clone();
    o.material = m;
    if (m.map) m.map.anisotropy = anisotropy;
    if (m.name.startsWith('floor')) layTiles(m, tiles, laid);
    if (m.name.startsWith('blue')) m.color.set(0x1284cf);
    if (zone.startsWith('call')) {
      screens[zone.slice(-1)] = o;
      return;
    }
    if (m.name === 's_brand') {
      // Biển tráng men che hẳn bóng của biển cũ đã nướng vào tường.
      o.material = new T.MeshBasicMaterial({ map: m.map, color: 0xe9eef0, toneMapped: false });
      return;
    }
    if (m.name.startsWith('light') || m.name.startsWith('led')) {
      o.material = new T.MeshBasicMaterial({ color: m.name.startsWith('led') ? 0xfff1dc : 0xffffff, toneMapped: false });
      return;
    }
    if (m.name.startsWith('glass')) {
      const glass = new T.MeshPhysicalMaterial({ color: 0xffffff, transparent: true, opacity: 0.1, roughness: 0.02 });
      o.material = glass;
      reflective.push([glass, 'lobby']);
      return;
    }
    const lightmap = lightmaps[zone];
    if (lightmap) {
      m.lightMap = lightmap;
      m.lightMapIntensity = Math.PI * scale;
      reflective.push([m, zone === 'roomF' ? 'room' : 'lobby']);
    }
    if (m.emissiveMap) m.emissiveIntensity = 0.9;
    if (m.transparent) {
      m.depthWrite = false;
      m.polygonOffset = true;
      m.polygonOffsetFactor = -2;
    }
    if (m.name.startsWith('curtain') || m.name.startsWith('leaf')) m.side = T.DoubleSide;
  });
  return { screens, reflective };
}

/** Chụp cảnh một lần tại sảnh và một lần trong phòng khám để làm ảnh phản chiếu. */
function reflect(renderer: T.WebGLRenderer, scene: T.Scene, reflective: [T.MeshStandardMaterial, Zone][]) {
  const pmrem = new T.PMREMGenerator(renderer);
  const spots: Record<Zone, Point> = { lobby: [7.5, 3.6, 1.3], room: [2, 8.6, 1.3] };
  const maps = {} as Record<Zone, T.Texture>;
  for (const zone of ['lobby', 'room'] as const) {
    const target = new T.WebGLCubeRenderTarget(256, { type: T.HalfFloatType, generateMipmaps: true, minFilter: T.LinearMipmapLinearFilter });
    const camera = new T.CubeCamera(0.1, 60, target);
    camera.position.copy(vector(spots[zone]));
    const tone = renderer.toneMapping;
    renderer.toneMapping = T.NoToneMapping;
    camera.update(renderer, scene);
    renderer.toneMapping = tone;
    maps[zone] = pmrem.fromCubemap(target.texture).texture;
    target.dispose();
  }
  pmrem.dispose();
  for (const [m, zone] of reflective) {
    m.envMap = maps[zone];
    m.envMapIntensity = 1;
    m.needsUpdate = true;
  }
  return Object.values(maps);
}

/** Vòng loang đi xa hơn góc xa nhất của thảm. */
const LAID = 13;

/** Số khung hình chậm liên tiếp để kết luận máy vẽ không kịp. */
const SLOW = 3;

interface Board { context: CanvasRenderingContext2D; texture: T.CanvasTexture }

/** Màn hình gọi số cạnh mỗi cửa. */
function makeBoards(screens: Record<string, T.Mesh>, anisotropy: number) {
  const boards: Record<string, Board> = {};
  for (const [room, mesh] of Object.entries(screens)) {
    const canvas = document.createElement('canvas');
    canvas.width = 768;
    canvas.height = 440;
    const texture = new T.CanvasTexture(canvas);
    texture.colorSpace = T.SRGBColorSpace;
    texture.flipY = false;
    texture.anisotropy = anisotropy;
    mesh.material = new T.MeshBasicMaterial({ map: texture, toneMapped: false });
    boards[room] = { context: canvas.getContext('2d')!, texture };
  }
  return boards;
}

function drawBoard({ context: c, texture }: Board, { now, next }: RoomCall) {
  const text = (value: string, x: number, y: number, size: number, weight: number, color: string) => {
    c.fillStyle = color;
    c.font = `${weight} ${size}px Mona, sans-serif`;
    c.fillText(value, x, y);
  };
  c.fillStyle = '#fff';
  c.fillRect(0, 0, 768, 440);
  c.fillStyle = '#0a78be';
  c.fillRect(0, 0, 768, 18);
  text(now ? 'Đang khám' : 'Phòng trống', 48, 82, 50, 560, '#4b6b7e');
  text(now ?? '–', 44, 236, 150, 650, '#0a5b95');
  c.fillStyle = '#cdebf9';
  c.fillRect(48, 296, 672, 3);
  text('Kế tiếp', 48, 382, 50, 500, '#4b6b7e');
  text(next ?? 'chưa có', 262, 384, 58, 620, '#0e3a57');
  texture.needsUpdate = true;
}

export async function createWalk(canvas: HTMLCanvasElement, onProgress: (ratio: number) => void): Promise<Walk> {
  patchShaders();
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const renderer = new T.WebGLRenderer({ canvas, antialias: true, powerPreference: 'high-performance' });
  renderer.toneMapping = T.AgXToneMapping;
  renderer.toneMappingExposure = 1.02;
  renderer.setPixelRatio(Math.min(devicePixelRatio || 1, 1.75));
  const scene = new T.Scene();
  scene.background = new T.Color(0xf4f8fb);
  const camera = new T.PerspectiveCamera(50, 1, 0.05, 80);

  const { root, lightmaps, scale } = await download('/model/', onProgress).catch((e: unknown) => {
    renderer.dispose();
    throw e;
  });
  const anisotropy = Math.min(8, renderer.capabilities.getMaxAnisotropy());
  const laid = { value: 0 };
  const tiles = await tileTexture(anisotropy);
  const { screens, reflective } = dress(root, lightmaps, scale, anisotropy, tiles, laid);
  scene.add(root);
  addSky(scene);
  laid.value = LAID;
  const reflections = reflect(renderer, scene, reflective);
  if (!still) laid.value = 0;
  const boards = makeBoards(screens, anisotropy);

  const stops = KEYS.map((key) => {
    const o = new T.PerspectiveCamera();
    o.position.copy(vector(key.p));
    o.lookAt(vector(key.l));
    return { k: key.k, fov: key.f, turn: o.quaternion.clone(), at: o.position.clone() };
  });
  const path = new T.CatmullRomCurve3(stops.map((s) => s.at), false, 'centripetal');
  const sway = new T.Quaternion();
  const euler = new T.Euler();
  let want = 0;
  let at = 0;
  let width = 1;
  let height = 1;
  let visible = true;
  let raf = 0;
  let last = 0;
  let settle = 2;
  let late = 0;
  let coarse = false;
  const sharp = renderer.getPixelRatio();
  const pointer = { x: 0, y: 0 };
  const eased = { x: 0, y: 0 };

  const pose = (t: number) => {
    let i = 0;
    while (i < stops.length - 2 && t > stops[i + 1]!.k) i++;
    const a = stops[i]!;
    const b = stops[i + 1]!;
    const f = Math.max(0, Math.min(1, (t - a.k) / (b.k - a.k)));
    path.getPoint((i + f) / (stops.length - 1), camera.position);
    camera.quaternion.slerpQuaternions(a.turn, b.turn, f * f * (3 - 2 * f));
    const aspect = width / height;
    const fov = a.fov + (b.fov - a.fov) * f;
    // Màn hình đứng thì mở rộng góc nhìn để vẫn thấy đủ bề ngang căn phòng.
    camera.fov = aspect >= 1.05 ? fov : Math.min(76, (2 * Math.atan(Math.tan((fov * Math.PI) / 360) * Math.min(1.35, 1.05 / aspect)) * 180) / Math.PI);
    camera.quaternion.multiply(sway.setFromEuler(euler.set(-eased.y * 0.035, -eased.x * 0.06, 0)));
    camera.updateProjectionMatrix();
  };

  // Chỉ vẽ khi có gì thay đổi; đứng yên thì không tốn pin.
  const frame = (time: number) => {
    raf = 0;
    // Tính theo đồng hồ thật, không theo số khung hình: máy chậm vẽ ít khung hơn chứ không kéo dài chuyển động.
    const dt = Math.min(0.5, Math.max(0, time - last) / 1000 || 0.016);
    if (late < SLOW) late = dt > 0.09 ? late + 1 : 0;
    last = time;
    const step = still ? 1 : 1 - Math.pow(0.006, dt);
    at += (want - at) * step;
    eased.x += (pointer.x - eased.x) * step;
    eased.y += (pointer.y - eased.y) * step;
    if (laid.value < LAID) laid.value = late < SLOW ? Math.min(LAID, laid.value + dt * 5.2) : LAID;
    pose(at);
    const moving = laid.value < LAID || Math.abs(want - at) > 2e-4 || Math.abs(pointer.x - eased.x) + Math.abs(pointer.y - eased.y) > 0.002;
    settle = moving ? 2 : settle - 1;
    // Máy không có card đồ họa: nét thấp khi đang di chuyển, dừng lại thì vẽ một khung nét đủ.
    if (coarse !== (late >= SLOW && settle > 0)) {
      coarse = !coarse;
      renderer.setPixelRatio(coarse ? sharp * 0.5 : sharp);
    }
    renderer.render(scene, camera);
    if (visible && settle > 0) raf = requestAnimationFrame(frame);
  };
  const wake = () => {
    settle = 2;
    if (visible && !raf) {
      last = performance.now();
      raf = requestAnimationFrame(frame);
    }
  };

  const resize = new ResizeObserver(() => {
    width = canvas.clientWidth || 1;
    height = canvas.clientHeight || 1;
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    wake();
  });
  resize.observe(canvas);
  const onScreen = new IntersectionObserver((entries) => {
    visible = entries[0]!.isIntersecting;
    if (visible) wake();
  });
  onScreen.observe(canvas);
  const onMove = (e: PointerEvent) => {
    pointer.x = e.clientX / innerWidth - 0.5;
    pointer.y = e.clientY / innerHeight - 0.5;
    wake();
  };
  if (!still && matchMedia('(hover: hover)').matches) addEventListener('pointermove', onMove, { passive: true });

  return {
    setCalls(calls) {
      for (const call of calls) {
        const board = boards[call.room];
        if (board) drawBoard(board, call);
      }
      wake();
    },
    go(stop) {
      want = stop;
      wake();
    },
    destroy() {
      visible = false;
      cancelAnimationFrame(raf);
      resize.disconnect();
      onScreen.disconnect();
      removeEventListener('pointermove', onMove);
      scene.traverse((o) => { if (o instanceof T.Mesh) (o.geometry as T.BufferGeometry).dispose(); });
      [...Object.values(lightmaps), ...reflections, tiles].forEach((t) => t.dispose());
      renderer.dispose();
      renderer.forceContextLoss();
    },
  };
}
