import type { ReactNode } from 'react';
import type { Bloom, Fruit, LeafPattern, LeafShape, PlantLook, PotStyle } from './look';

/*
 * Bitki çizim motoru. Her tür bir "görünüm tarifi" (PlantLook) ile tanımlanır: büyüme biçimi, yaprak şekli ve rengi,
 * çiçek/meyve ve saksı. Çizimler aynı 120×120 tuvali, aynı saksı ölçüsünü ve aynı renk paletini kullanır; böylece
 * hepsi aynı elden çıkmış gibi görünür ama her tür kendine özgüdür. Dış görsel yoktur (CSP ile uyumlu).
 */

type Point = [number, number];
type Palette = { base: string; light: string; dark: string };

/** Bitkinin saksıdan çıktığı nokta. */
const BASE: Point = [60, 78];
const CREAM = '#f1e9cf';
const STEM = '#2f6b3a';
const BARK = '#8a5a3b';

export const palettes: Record<PlantLook['color'], Palette> = {
  green: { base: '#4f9a5b', light: '#8cc78a', dark: '#2f6b3a' },
  deep: { base: '#2f7d48', light: '#55a065', dark: '#1d5030' },
  lime: { base: '#86bd4d', light: '#b5d977', dark: '#56862d' },
  silver: { base: '#8faf9b', light: '#bcd2c4', dark: '#5d7d6a' },
  blue: { base: '#76a3a6', light: '#a6c8c6', dark: '#4c7779' },
  purple: { base: '#7e4f8c', light: '#a97db5', dark: '#4f2d5c' },
  red: { base: '#b4513f', light: '#dc8a6c', dark: '#7a2f24' },
  gold: { base: '#9fb544', light: '#d6d27a', dark: '#6b7c28' },
};

const potColors: Record<PotStyle['color'], string> = {
  terracotta: '#c8714b',
  sand: '#d9a066',
  cream: '#e6d8bd',
  slate: '#6c8ea4',
  plum: '#b86b8f',
  charcoal: '#5f5b57',
  sage: '#8fa98a',
  mustard: '#d1a43c',
};

/** Açı 0 = yukarı; saat yönünde artar. */
function toward([x, y]: Point, angle: number, distance: number): Point {
  const r = (angle * Math.PI) / 180;
  return [round(x + Math.sin(r) * distance), round(y - Math.cos(r) * distance)];
}

const round = (n: number) => Math.round(n * 10) / 10;

/** Ucu (0,-len) yönünde, sapı (0,0) noktasında olan yaprak yolu. */
function leafPath(shape: LeafShape, len: number, w: number): string {
  const l = len;
  switch (shape) {
    case 'lance':
      return `M0 0C${w} ${-l * 0.3} ${w * 0.55} ${-l * 0.8} 0 ${-l}C${-w * 0.55} ${-l * 0.8} ${-w} ${-l * 0.3} 0 0Z`;
    case 'heart':
      return `M0 ${-l * 0.1}C${w * 0.6} ${l * 0.08} ${w * 1.35} ${-l * 0.28} ${w * 0.75} ${-l * 0.62}C${w * 0.45} ${-l * 0.82} ${w * 0.12} ${-l * 0.92} 0 ${-l}`
        + `C${-w * 0.12} ${-l * 0.92} ${-w * 0.45} ${-l * 0.82} ${-w * 0.75} ${-l * 0.62}C${-w * 1.35} ${-l * 0.28} ${-w * 0.6} ${l * 0.08} 0 ${-l * 0.1}Z`;
    case 'round':
      return `M0 0C${w * 1.3} ${-l * 0.02} ${w * 1.3} ${-l} 0 ${-l}C${-w * 1.3} ${-l} ${-w * 1.3} ${-l * 0.02} 0 0Z`;
    case 'fleshy':
      return `M${-w} 0Q${-w * 0.75} ${-l * 0.55} 0 ${-l}Q${w * 0.75} ${-l * 0.55} ${w} 0Z`;
    case 'split': {
      // Deve tabanı: kalp yaprak, içinde boşluklar (evenodd ile delik olarak görünür).
      const holes = [0.35, 0.55, 0.75].flatMap((t, i) => {
        const y = -l * t;
        const dx = w * (0.5 - i * 0.06);
        const rx = w * 0.24;
        const ry = l * 0.032;
        return [-dx, dx].map((x) => `M${round(x - rx)} ${round(y)}a${round(rx)} ${round(ry)} 0 1 0 ${round(rx * 2)} 0a${round(rx)} ${round(ry)} 0 1 0 ${round(-rx * 2)} 0Z`);
      });
      return leafPath('heart', len, w) + holes.join('');
    }
    case 'needle':
      return `M0 0L0 ${-l}`;
    case 'oval':
    default:
      return `M0 0C${w} ${-l * 0.2} ${w} ${-l * 0.75} 0 ${-l}C${-w} ${-l * 0.75} ${-w} ${-l * 0.2} 0 0Z`;
  }
}

function Leaf({ at, angle, len, w, shape, fill, pattern, pal }: {
  at: Point; angle: number; len: number; w: number; shape: LeafShape; fill: string; pattern?: LeafPattern; pal: Palette;
}) {
  const d = leafPath(shape, len, w);
  const transform = `translate(${at[0]} ${at[1]}) rotate(${round(angle)})`;
  if (shape === 'needle') {
    return <path d={d} transform={transform} stroke={fill} strokeWidth={w} strokeLinecap="round" />;
  }
  return (
    <g transform={transform}>
      <path d={d} fill={pattern === 'edge' ? CREAM : fill} fillRule="evenodd" />
      {pattern === 'edge' && <path d={leafPath(shape, len * 0.85, w * 0.62)} fill={fill} transform={`translate(0 ${-len * 0.06})`} />}
      {pattern === 'center' && <path d={leafPath(shape, len * 0.8, w * 0.32)} fill={CREAM} opacity="0.85" transform={`translate(0 ${-len * 0.08})`} />}
      {pattern === 'pink' && <path d={leafPath(shape, len * 0.75, w * 0.5)} fill="#ef9fb6" transform={`translate(0 ${-len * 0.1})`} />}
      {pattern === 'vein' && <path d={`M0 0L0 ${-len * 0.88}`} stroke={CREAM} strokeWidth="1.2" opacity="0.8" />}
      {pattern === 'stripes' && [0.3, 0.45, 0.6, 0.75].map((t) => (
        <path key={t} d={`M${-w * 0.55} ${-len * (t - 0.06)}L0 ${-len * t}L${w * 0.55} ${-len * (t - 0.06)}`} stroke={pal.dark} strokeWidth="1.4" fill="none" opacity="0.75" />
      ))}
      {pattern === 'bands' && [0.2, 0.38, 0.56, 0.74].map((t) => (
        <path key={t} d={`M${-w * 0.6} ${-len * t}q${w * 0.6} ${-2} ${w * 1.2} 0`} stroke={pal.light} strokeWidth="1.6" fill="none" opacity="0.8" />
      ))}
      {pattern === 'spots' && [[0.3, -0.35], [0.45, 0.3], [0.62, -0.2], [0.72, 0.25]].map(([t, x]) => (
        <circle key={t} cx={w * x} cy={-len * t} r={Math.max(1.1, w * 0.13)} fill={CREAM} opacity="0.9" />
      ))}
    </g>
  );
}

/* ---------- Çiçekler ve meyveler ---------- */

function BloomAt({ at, bloom, scale = 1 }: { at: Point; bloom: Bloom; scale?: number }) {
  const [x, y] = at;
  const s = scale * (bloom.size ?? 1);
  const c = bloom.color;
  const center = bloom.center ?? '#f7c948';
  switch (bloom.shape) {
    case 'star':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          {[0, 72, 144, 216, 288].map((r) => <path key={r} d="M0 0L-2.6 -4.5L0 -8.5L2.6 -4.5Z" fill={c} transform={`rotate(${r})`} />)}
          <circle r="1.8" fill={center} />
        </g>
      );
    case 'cup':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          <path d="M-6 -9C-7 -2 -4 3 0 3C4 3 7 -2 6 -9L3 -6L0 -10L-3 -6Z" fill={c} />
          <path d="M0 -10L-3 -6L0 3" stroke="#fff" strokeWidth="0.8" opacity="0.35" fill="none" />
        </g>
      );
    case 'bell':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          <path d="M0 -6V-2" stroke={STEM} strokeWidth="1" />
          <path d="M-4.5 6C-4.5 0 -3 -2.5 0 -2.5C3 -2.5 4.5 0 4.5 6L2 4.5L0 6.5L-2 4.5Z" fill={c} />
          <path d="M0 6V9" stroke={center} strokeWidth="1.2" strokeLinecap="round" />
        </g>
      );
    case 'pom':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          {[[0, 0], [-4, -2], [4, -2], [-3, 3], [3, 3], [0, -5], [0, 5]].map(([dx, dy], i) => (
            <circle key={i} cx={dx} cy={dy} r="3" fill={c} opacity={i % 2 ? 0.85 : 1} />
          ))}
          <circle cx="-1" cy="-1" r="1" fill="#fff" opacity="0.5" />
        </g>
      );
    case 'spike':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          {[0, -3.5, -7, -10.5, -14].map((dy, i) => (
            <g key={dy}>
              <ellipse cx={-1.6} cy={dy} rx="2" ry="1.7" fill={c} opacity={i % 2 ? 0.8 : 1} />
              <ellipse cx={1.6} cy={dy - 1.6} rx="2" ry="1.7" fill={c} opacity={i % 2 ? 1 : 0.8} />
            </g>
          ))}
        </g>
      );
    case 'rose':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          <circle r="6" fill={c} />
          <path d="M-3 0a3 3 0 1 1 3 3M-1 -1a1.4 1.4 0 1 1 1.4 1.4" stroke="#000" strokeOpacity="0.22" strokeWidth="1" fill="none" />
        </g>
      );
    case 'spathe':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          <path d="M0 4C-6 0 -6 -9 0 -14C6 -9 6 0 0 4Z" fill={c} />
          <path d="M0 2V-7" stroke={center} strokeWidth="2.2" strokeLinecap="round" />
        </g>
      );
    case 'bract':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          {[0, 60, 120, 180, 240, 300].map((r) => <path key={r} d="M0 0L-2.4 -5L0 -10L2.4 -5Z" fill={c} transform={`rotate(${r})`} />)}
          <circle r="2" fill={center} />
        </g>
      );
    case 'orchid':
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          {[-60, 60, 180].map((r) => <ellipse key={r} cx="0" cy="-4" rx="3.2" ry="4.2" fill={c} transform={`rotate(${r})`} />)}
          {[0, 120, 240].map((r) => <ellipse key={r} cx="0" cy="-4.5" rx="2" ry="4" fill={c} opacity="0.8" transform={`rotate(${r})`} />)}
          <circle r="1.8" fill={center} />
        </g>
      );
    case 'daisy':
    default:
      return (
        <g transform={`translate(${x} ${y}) scale(${s})`}>
          {[0, 45, 90, 135, 180, 225, 270, 315].map((r) => <ellipse key={r} cx="0" cy="-4.4" rx="2" ry="3.8" fill={c} transform={`rotate(${r})`} />)}
          <circle r="2.6" fill={center} />
        </g>
      );
  }
}

function FruitAt({ at, fruit, i }: { at: Point; fruit: Fruit; i: number }) {
  const [x, y] = at;
  const c = fruit.color;
  switch (fruit.shape) {
    case 'long':
      return (
        <g transform={`translate(${x} ${y}) rotate(${i % 2 ? 12 : -10})`}>
          <path d="M0 -2C3 -2 3.5 4 2 12C1 16 -1 16 -2 12C-3.5 4 -3 -2 0 -2Z" fill={c} />
          <path d="M-2 -2.5h4" stroke={STEM} strokeWidth="2" strokeLinecap="round" />
        </g>
      );
    case 'berry':
      return (
        <g transform={`translate(${x} ${y})`}>
          {[[0, 4], [-3, 7], [3, 7], [0, 10]].map(([dx, dy], k) => <circle key={k} cx={dx} cy={dy} r="2.4" fill={c} />)}
        </g>
      );
    case 'heart':
      return (
        <g transform={`translate(${x} ${y + 4})`}>
          <path d="M0 9C-5 4 -5 -1 -2.5 -2C-1 -2.5 0 -1.5 0 -1.5C0 -1.5 1 -2.5 2.5 -2C5 -1 5 4 0 9Z" fill={c} />
          <path d="M-3 -2.5l3 1.5 3-1.5" stroke={STEM} strokeWidth="1.6" fill="none" strokeLinecap="round" />
          {[[-1.5, 2], [1.5, 2], [0, 5]].map(([dx, dy], k) => <circle key={k} cx={dx} cy={dy} r="0.5" fill="#f7e08a" />)}
        </g>
      );
    case 'round':
    default: {
      const r = fruit.size ?? 6;
      return (
        <g transform={`translate(${x} ${y + r * 0.6})`}>
          <circle r={r} fill={c} />
          <circle cx={-r * 0.35} cy={-r * 0.35} r={r * 0.28} fill="#fff" opacity="0.35" />
          <path d={`M-2 ${-r}l2 1.5 2-1.5`} stroke={STEM} strokeWidth="1.5" fill="none" strokeLinecap="round" />
        </g>
      );
    }
  }
}

/* ---------- Büyüme biçimleri ---------- */

type Drawn = { back: ReactNode; front?: ReactNode; tips: Point[] };

const leafSize = (look: PlantLook) => (look.leafSize ?? 1);
const fillAt = (pal: Palette, i: number) => (i % 2 ? pal.light : pal.base);

/** Birkaç dal, üzerinde karşılıklı yapraklar (fesleğen, nane, sardunya, domates…). */
function stems(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 3;
  const h = 40 * (look.height ?? 1);
  const spread = n === 1 ? [0] : Array.from({ length: n }, (_, i) => -24 + (48 * i) / (n - 1));
  const shape = look.leaf ?? 'oval';
  const len = 12 * leafSize(look);
  const w = shape === 'needle' ? 1.6 : len * 0.45;
  const nodes: ReactNode[] = [];
  const tips: Point[] = [];
  spread.forEach((a, s) => {
    const tip = toward(BASE, a, h - Math.abs(a) * 0.25);
    tips.push(tip);
    nodes.push(<path key={`s${s}`} d={`M${BASE[0]} ${BASE[1]}L${tip[0]} ${tip[1]}`} stroke={STEM} strokeWidth="2.6" strokeLinecap="round" />);
    const pairs = shape === 'needle' ? [0.3, 0.42, 0.54, 0.66, 0.78, 0.9] : [0.38, 0.6, 0.8];
    pairs.forEach((t, k) => {
      const at = toward(BASE, a, (h - Math.abs(a) * 0.25) * t);
      const spreadAngle = shape === 'needle' ? 38 : 58;
      [-1, 1].forEach((side) => nodes.push(
        <Leaf key={`l${s}-${k}-${side}`} at={at} angle={a + side * spreadAngle} len={len * (1 - t * 0.25)} w={w} shape={shape}
          fill={fillAt(pal, k + s + (side > 0 ? 1 : 0))} pattern={look.pattern} pal={pal} />,
      ));
    });
    if (!look.bloom) {
      nodes.push(<Leaf key={`t${s}`} at={tip} angle={a} len={len * 0.8} w={w} shape={shape} fill={pal.light} pattern={look.pattern} pal={pal} />);
    }
  });
  return { back: nodes, tips };
}

/** Yapraklar tek noktadan yelpaze gibi açılır (çilek, menekşe, aloe, ekeverya, bromelya…). */
function rosette(look: PlantLook, pal: Palette): Drawn {
  if (look.dome) return dome(look, pal);
  const n = look.count ?? 9;
  const shape = look.leaf ?? 'oval';
  const spreadDeg = look.spread ?? 75;
  const len = 34 * leafSize(look) * (look.height ?? 1);
  const w = len * (shape === 'fleshy' ? 0.2 : shape === 'round' ? 0.42 : 0.36);
  const nodes: ReactNode[] = [];
  const base: Point = [60, 76];
  // Arkadaki uzun sıra, öndeki kısa sıra: derinlik verir.
  for (let i = 0; i < n; i++) {
    const a = -spreadDeg + (2 * spreadDeg * i) / Math.max(1, n - 1);
    const l = len * (1 - Math.abs(a) / (spreadDeg * 3.2));
    nodes.push(<Leaf key={`b${i}`} at={base} angle={a} len={l} w={w} shape={shape} fill={fillAt(pal, i)} pattern={look.pattern} pal={pal} />);
  }
  const inner = Math.max(3, Math.round(n / 2));
  for (let i = 0; i < inner; i++) {
    const a = -spreadDeg * 0.6 + (1.2 * spreadDeg * i) / Math.max(1, inner - 1);
    nodes.push(<Leaf key={`f${i}`} at={base} angle={a} len={len * 0.6} w={w * 0.85} shape={shape} fill={i % 2 ? pal.dark : pal.base} pattern={look.pattern} pal={pal} />);
  }
  const top = len * 0.95;
  const tips: Point[] = look.bloomOnStalk
    ? [[54, base[1] - top - 8], [66, base[1] - top - 4]]
    : [[60, base[1] - len * 0.45], [50, base[1] - len * 0.6], [70, base[1] - len * 0.6]];
  const stalks = look.bloomOnStalk && look.bloom
    ? tips.map(([x, y], i) => <path key={`st${i}`} d={`M60 ${base[1] - 6}Q${(60 + x) / 2} ${y + 10} ${x} ${y}`} stroke={STEM} strokeWidth="1.8" fill="none" />)
    : null;
  return { back: <>{stalks}{nodes}</>, tips };
}

/** Alçak, geniş rozet: yapraklar saksı ağzının üstünde kubbe gibi her yöne açılır (ekeverya, menekşe, çilek). */
function dome(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 9;
  const shape = look.leaf ?? 'round';
  const len = 20 * leafSize(look);
  const w = len * (shape === 'round' ? 0.42 : shape === 'fleshy' ? 0.26 : 0.36);
  const center: Point = [60, 73];
  const nodes: ReactNode[] = [];
  const rings: [number, number, number][] = [[n, 1, 100], [Math.max(3, n - 3), 0.72, 80], [3, 0.45, 40]];
  let i = 0;
  rings.forEach(([count, scale, spreadDeg], r) => {
    for (let k = 0; k < count; k++) {
      const a = -spreadDeg + (2 * spreadDeg * k) / Math.max(1, count - 1);
      nodes.push(<Leaf key={`d${i}`} at={center} angle={a} len={len * scale} w={w * scale} shape={shape}
        fill={r === 1 ? pal.dark : fillAt(pal, k + r)} pattern={look.pattern} pal={pal} />);
      i++;
    }
  });
  const tips: Point[] = look.bloomOnStalk
    ? [[52, 40], [68, 44]]
    : [[60, center[1] - len * 0.55], [49, center[1] - len * 0.5], [71, center[1] - len * 0.5]];
  const stalks = look.bloomOnStalk && look.bloom
    ? tips.map(([x, y], k) => <path key={`st${k}`} d={`M60 ${center[1]}Q${(60 + x) / 2} ${y + 10} ${x} ${y}`} stroke={STEM} strokeWidth="1.8" fill="none" />)
    : null;
  return { back: <>{stalks}{nodes}</>, tips };
}

/** Uzun, ince, kavisli şerit yapraklar (kurdele çiçeği, frenk soğanı, lale/sümbül yaprakları, süs otu). */
function straps(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 7;
  const h = 44 * (look.height ?? 1);
  const arch = look.spread ?? 30;
  const width = 3.6 * leafSize(look);
  const nodes: ReactNode[] = [];
  for (let i = 0; i < n; i++) {
    const t = n === 1 ? 0.5 : i / (n - 1);
    const dir = t - 0.5;
    const end: Point = [round(60 + dir * arch * 2.2), round(78 - h * (1 - Math.abs(dir) * 0.9))];
    const ctrl: Point = [round(60 + dir * arch * 0.5), round(78 - h * 1.05)];
    const d = `M${60 + dir * 6} 78Q${ctrl[0]} ${ctrl[1]} ${end[0]} ${end[1]}`;
    nodes.push(<path key={i} d={d} stroke={fillAt(pal, i)} strokeWidth={width} strokeLinecap="round" fill="none" />);
    if (look.pattern === 'center') nodes.push(<path key={`c${i}`} d={d} stroke={CREAM} strokeWidth={width * 0.35} strokeLinecap="round" fill="none" />);
    if (look.pattern === 'edge') nodes.push(<path key={`c${i}`} d={d} stroke={pal.dark} strokeWidth={width * 0.4} strokeLinecap="round" fill="none" />);
  }
  const tips: Point[] = [];
  if (look.bloom) {
    const stalkCount = look.bloomCount ?? 1;
    for (let s = 0; s < stalkCount; s++) {
      const x = stalkCount === 1 ? 60 : 52 + (16 * s) / (stalkCount - 1);
      const top: Point = [x, round(78 - h - 6 - (s % 2) * 5)];
      tips.push(top);
      nodes.push(<path key={`st${s}`} d={`M${x} 78L${top[0]} ${top[1]}`} stroke={STEM} strokeWidth="2" />);
    }
  }
  return { back: nodes, tips };
}

/** Dik, geniş kılıç yapraklar (paşa kılıcı, kuşdili, aspidistra). */
function swords(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 5;
  const h = 50 * (look.height ?? 1);
  const w = 7 * leafSize(look);
  const nodes: ReactNode[] = [];
  const order = Array.from({ length: n }, (_, i) => i).sort((a, b) => Math.abs(b - (n - 1) / 2) - Math.abs(a - (n - 1) / 2));
  order.forEach((i) => {
    const t = n === 1 ? 0.5 : i / (n - 1);
    const a = (t - 0.5) * (look.spread ?? 34);
    const l = h * (1 - Math.abs(t - 0.5) * 0.45);
    nodes.push(<Leaf key={i} at={[60 + (t - 0.5) * 10, 78]} angle={a} len={l} w={w} shape={look.leaf ?? 'lance'} fill={fillAt(pal, i)} pattern={look.pattern} pal={pal} />);
  });
  const tips: Point[] = look.bloom ? [[72, round(78 - h * 0.85)]] : [];
  return { back: nodes, tips };
}

/** Ortada bir gövde, gövde boyunca sırayla dizilen yapraklar (kauçuk, zamia, keman yapraklı incir, draséna). */
function stalk(look: PlantLook, pal: Palette): Drawn {
  const count = look.stalks ?? 1;
  const h = 52 * (look.height ?? 1);
  const shape = look.leaf ?? 'oval';
  const len = 17 * leafSize(look);
  const w = len * (shape === 'round' ? 0.45 : shape === 'lance' ? 0.3 : 0.42);
  const leavesPer = look.count ?? 5;
  const nodes: ReactNode[] = [];
  const tips: Point[] = [];
  const angles = count === 1 ? [0] : Array.from({ length: count }, (_, i) => -14 + (28 * i) / (count - 1));
  angles.forEach((a, s) => {
    const top = toward(BASE, a, h - s * 4);
    tips.push(top);
    nodes.push(<path key={`s${s}`} d={`M${BASE[0]} ${BASE[1]}L${top[0]} ${top[1]}`} stroke={look.trunk ? BARK : STEM} strokeWidth={look.trunk ? 4 : 2.4} strokeLinecap="round" />);
    for (let k = 0; k < leavesPer; k++) {
      const t = 0.32 + (0.68 * k) / Math.max(1, leavesPer - 1);
      const at = toward(BASE, a, (h - s * 4) * t);
      const side = (k + s) % 2 ? 1 : -1;
      const tilt = k === leavesPer - 1 ? 0 : side * (68 - t * 30);
      nodes.push(<Leaf key={`l${s}-${k}`} at={at} angle={a + tilt} len={len * (1.1 - t * 0.35)} w={w * (1.1 - t * 0.3)} shape={shape}
        fill={fillAt(pal, k + s)} pattern={look.pattern} pal={pal} />);
    }
  });
  return { back: nodes, tips };
}

/** Her yaprak topraktan çıkan uzun bir sapın ucunda (kalatea, barış çiçeği, alokazya, antoryum, deve tabanı). */
function petioles(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 4;
  const h = 34 * (look.height ?? 1);
  const shape = look.leaf ?? 'heart';
  const len = 24 * leafSize(look);
  const w = len * (shape === 'lance' ? 0.3 : shape === 'oval' ? 0.38 : 0.48);
  const nodes: ReactNode[] = [];
  const spreadDeg = look.spread ?? 48;
  const order = Array.from({ length: n }, (_, i) => i).sort((a, b) => Math.abs(b - (n - 1) / 2) - Math.abs(a - (n - 1) / 2));
  order.forEach((i) => {
    const t = n === 1 ? 0.5 : i / (n - 1);
    const a = (t - 0.5) * 2 * spreadDeg;
    const reach = h * (1 - Math.abs(t - 0.5) * 0.5);
    const at = toward(BASE, a, reach);
    nodes.push(<path key={`p${i}`} d={`M${BASE[0]} ${BASE[1]}L${at[0]} ${at[1]}`} stroke={STEM} strokeWidth="2" />);
    nodes.push(<Leaf key={`l${i}`} at={at} angle={a * 1.25} len={len} w={w} shape={shape} fill={fillAt(pal, i)} pattern={look.pattern} pal={pal} />);
  });
  const tips: Point[] = [];
  if (look.bloom) {
    const top: Point = [64, round(78 - h - 10)];
    tips.push(top);
    nodes.push(<path key="bs" d={`M60 78Q62 ${top[1] + 20} ${top[0]} ${top[1]}`} stroke={STEM} strokeWidth="1.8" fill="none" />);
  }
  return { back: nodes, tips };
}

/** Saksıdan aşağı sarkan dallar (salon sarmaşığı, inci dizisi, telgraf çiçeği, sarmaşık). */
function trailing(look: PlantLook, pal: Palette): Drawn {
  const shape = look.leaf ?? 'heart';
  const len = 10 * leafSize(look);
  const w = shape === 'needle' ? 1.4 : len * 0.5;
  const vines: [Point, Point, Point][] = [
    [[42, 80], [30, 92], [34, 114]],
    [[78, 80], [92, 92], [86, 112]],
    [[54, 82], [46, 100], [50, 118]],
    [[68, 82], [74, 98], [70, 116]],
  ].slice(0, look.count ?? 4) as [Point, Point, Point][];
  const front: ReactNode[] = [];
  const back: ReactNode[] = [];
  vines.forEach(([s, c, e], v) => {
    front.push(<path key={`v${v}`} d={`M${s[0]} ${s[1]}Q${c[0]} ${c[1]} ${e[0]} ${e[1]}`} stroke={STEM} strokeWidth="1.6" fill="none" />);
    [0.25, 0.5, 0.75, 1].forEach((t, k) => {
      const x = round((1 - t) ** 2 * s[0] + 2 * (1 - t) * t * c[0] + t ** 2 * e[0]);
      const y = round((1 - t) ** 2 * s[1] + 2 * (1 - t) * t * c[1] + t ** 2 * e[1]);
      if (look.pearls) {
        front.push(<circle key={`p${v}-${k}`} cx={x} cy={y} r="2.8" fill={fillAt(pal, k)} />);
        front.push(<circle key={`q${v}-${k}`} cx={x + 2.5} cy={y - 3} r="2.4" fill={fillAt(pal, k + 1)} />);
      } else {
        const side = k % 2 ? 1 : -1;
        front.push(<Leaf key={`l${v}-${k}`} at={[x, y]} angle={180 + side * 50} len={len} w={w} shape={shape} fill={fillAt(pal, k + v)} pattern={look.pattern} pal={pal} />);
      }
    });
  });
  // Saksının üstünde küçük bir tepe.
  [-40, -14, 14, 40].forEach((a, i) => {
    if (look.pearls) {
      const p = toward(BASE, a, 9);
      back.push(<circle key={`t${i}`} cx={p[0]} cy={p[1]} r="3" fill={fillAt(pal, i)} />);
    } else {
      back.push(<Leaf key={`t${i}`} at={[60, 78]} angle={a} len={len * 1.25} w={w * 1.1} shape={shape} fill={fillAt(pal, i)} pattern={look.pattern} pal={pal} />);
    }
  });
  return { back, front, tips: [[48, 66], [72, 66]] };
}

/** Eğrelti: yaprakçıklarla dolu, yelpaze gibi açılan uzun yapraklar. */
function fern(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 5;
  const h = 46 * (look.height ?? 1);
  const leaflet = 5 * leafSize(look);
  const nodes: ReactNode[] = [];
  for (let i = 0; i < n; i++) {
    const a = n === 1 ? 0 : -60 + (120 * i) / (n - 1);
    const l = h * (1 - Math.abs(a) / 220);
    const steps = 6;
    nodes.push(
      <g key={i} transform={`rotate(${round(a)} 60 78)`}>
        <path d={`M60 78V${78 - l}`} stroke={pal.dark} strokeWidth="1.8" />
        {Array.from({ length: steps }, (_, k) => {
          const y = 78 - l * (0.25 + (0.72 * k) / steps);
          const s = leaflet * (1 - k / (steps * 1.6));
          return (
            <g key={k}>
              <ellipse cx={60 - s} cy={y} rx={s} ry={s * 0.45} fill={pal.base} transform={`rotate(-20 ${60 - s} ${y})`} />
              <ellipse cx={60 + s} cy={y} rx={s} ry={s * 0.45} fill={pal.light} transform={`rotate(20 ${60 + s} ${y})`} />
            </g>
          );
        })}
      </g>,
    );
  }
  return { back: nodes, tips: [] };
}

/** Palmiye: uzun saplar ve uçlarında ince yaprakçıklı, kavisli yapraklar. */
function palm(look: PlantLook, pal: Palette): Drawn {
  const n = look.count ?? 4;
  const h = 48 * (look.height ?? 1);
  const nodes: ReactNode[] = [];
  for (let i = 0; i < n; i++) {
    const a = n === 1 ? 0 : -42 + (84 * i) / (n - 1);
    const end = toward(BASE, a * 1.3, h * (1 - Math.abs(a) / 160));
    const ctrl = toward(BASE, a * 0.5, h * 0.8);
    const d = `M60 78Q${ctrl[0]} ${ctrl[1]} ${end[0]} ${end[1]}`;
    nodes.push(<path key={`r${i}`} d={d} stroke={look.trunk ? BARK : pal.dark} strokeWidth="1.8" fill="none" />);
    for (let k = 1; k <= 6; k++) {
      const t = 0.35 + k * 0.1;
      const x = round((1 - t) ** 2 * 60 + 2 * (1 - t) * t * ctrl[0] + t ** 2 * end[0]);
      const y = round((1 - t) ** 2 * 78 + 2 * (1 - t) * t * ctrl[1] + t ** 2 * end[1]);
      const dir = a * 1.3;
      [-1, 1].forEach((side) => nodes.push(
        <Leaf key={`f${i}-${k}-${side}`} at={[x, y]} angle={dir + side * 62} len={10 - k * 0.6} w={1.8} shape="lance" fill={fillAt(pal, k + (side > 0 ? 1 : 0))} pal={pal} />,
      ));
    }
  }
  return { back: nodes, tips: [] };
}

/** Ağaç: kahverengi gövde, yaprak kümelerinden yuvarlak bir taç (limon, zeytin, defne, nar). */
function tree(look: PlantLook, pal: Palette): Drawn {
  const h = 34 * (look.height ?? 1);
  const center: Point = [60, round(78 - h - 10)];
  const r = 17 * (look.spread ? look.spread / 30 : 1);
  const shape = look.leaf ?? 'oval';
  const len = 10 * leafSize(look);
  const w = shape === 'lance' ? len * 0.22 : len * 0.42;
  const nodes: ReactNode[] = [
    <path key="trunk" d={`M60 78C59 70 61 62 ${center[0]} ${center[1] + 6}`} stroke={BARK} strokeWidth="4.5" strokeLinecap="round" fill="none" />,
    <path key="br1" d={`M60 ${78 - h * 0.7}l-8 -7M60 ${78 - h * 0.85}l7 -6`} stroke={BARK} strokeWidth="2.4" strokeLinecap="round" />,
  ];
  const rings: [number, number][] = [[0.95, 12], [0.55, 8], [0.12, 3]];
  let i = 0;
  rings.forEach(([rr, count]) => {
    for (let k = 0; k < count; k++) {
      const a = (360 * k) / count + rr * 40;
      const at = toward(center, a, r * rr);
      nodes.push(<Leaf key={`l${i}`} at={at} angle={a} len={len} w={w} shape={shape} fill={i % 3 === 0 ? pal.dark : fillAt(pal, i)} pattern={look.pattern} pal={pal} />);
      i++;
    }
  });
  const tips: Point[] = [[center[0] - 9, center[1] - 2], [center[0] + 8, center[1] + 4], [center[0], center[1] + 10], [center[0] + 3, center[1] - 10]];
  return { back: nodes, tips };
}

/** Sütun kaktüs; kolları ve dikenleri tarife göre değişir. */
function column(look: PlantLook, pal: Palette): Drawn {
  const h = 48 * (look.height ?? 1);
  const w = 20 * (look.leafSize ?? 1);
  const arms = look.count ?? 2;
  const top = 78 - h;
  const nodes: ReactNode[] = [
    <rect key="body" x={60 - w / 2} y={top} width={w} height={h + 2} rx={w / 2} fill={pal.base} />,
    <path key="rib" d={`M60 ${top + 4}V76M${60 - w * 0.25} ${top + 6}V76M${60 + w * 0.25} ${top + 6}V76`} stroke={pal.dark} strokeWidth="1.2" opacity="0.45" />,
  ];
  if (arms >= 1) nodes.push(<path key="a1" d={`M${60 - w / 2} ${top + h * 0.6}h-7a6 6 0 0 1-6-6v-${h * 0.22}`} stroke={pal.base} strokeWidth={w * 0.45} strokeLinecap="round" fill="none" />);
  if (arms >= 2) nodes.push(<path key="a2" d={`M${60 + w / 2} ${top + h * 0.45}h7a6 6 0 0 0 6-6v-${h * 0.16}`} stroke={pal.light} strokeWidth={w * 0.45} strokeLinecap="round" fill="none" />);
  for (let k = 0; k < 6; k++) {
    nodes.push(<circle key={`sp${k}`} cx={60 + ((k % 3) - 1) * w * 0.28} cy={top + 8 + k * (h / 7)} r="0.9" fill={look.pattern === 'spots' ? CREAM : '#f4ecd6'} />);
  }
  return { back: nodes, tips: [[60, top - 1]] };
}

/** Top kaktüs; birden fazla top yan yana olabilir. */
function globe(look: PlantLook, pal: Palette): Drawn {
  const balls: [number, number, number][] = ([[60, 62, 16], [44, 70, 9], [76, 70, 10]] as [number, number, number][]).slice(0, look.count ?? 1);
  const nodes: ReactNode[] = [];
  const tips: Point[] = [];
  balls.forEach(([x, y, r], i) => {
    nodes.push(<circle key={`b${i}`} cx={x} cy={y} r={r} fill={i ? pal.light : pal.base} />);
    nodes.push(<path key={`r${i}`} d={`M${x} ${y - r + 2}V${y + r - 2}M${x - r * 0.5} ${y - r * 0.8}Q${x - r * 0.7} ${y} ${x - r * 0.5} ${y + r * 0.8}M${x + r * 0.5} ${y - r * 0.8}Q${x + r * 0.7} ${y} ${x + r * 0.5} ${y + r * 0.8}`}
      stroke={pal.dark} strokeWidth="1" opacity="0.45" fill="none" />);
    for (let k = 0; k < 5; k++) {
      const p = toward([x, y], k * 72 + 20, r * 0.6);
      nodes.push(<circle key={`s${i}-${k}`} cx={p[0]} cy={p[1]} r="0.9" fill={look.pattern === 'spots' ? '#fff' : CREAM} />);
    }
    tips.push([x, y - r]);
  });
  return { back: nodes, tips };
}

/** Kulak kaktüs (Opuntia): üst üste binen yassı yapraklar. */
function paddles(look: PlantLook, pal: Palette): Drawn {
  const pads: [number, number, number, number][] = [[60, 60, 0, 1], [46, 42, -28, 0.75], [74, 40, 26, 0.7], [60, 30, 4, 0.55]];
  const nodes = pads.slice(0, look.count ?? 4).map(([x, y, r, s], i) => (
    <g key={i} transform={`translate(${x} ${y}) rotate(${r}) scale(${s})`}>
      <ellipse rx="12" ry="18" fill={i % 2 ? pal.light : pal.base} />
      {[[-4, -6], [4, -2], [-3, 5], [5, 9], [0, -12]].map(([dx, dy], k) => <circle key={k} cx={dx} cy={dy} r="1" fill={CREAM} />)}
    </g>
  ));
  return { back: nodes, tips: [[48, 26], [72, 24]] };
}

/** Kalın, dallanan gövde ve etli yuvarlak yapraklar (para ağacı, fil ayağı benzeri sukulentler). */
function jade(look: PlantLook, pal: Palette): Drawn {
  const h = 40 * (look.height ?? 1);
  const branches: [number, number][] = [[-30, 0.95], [0, 1], [32, 0.9]];
  const nodes: ReactNode[] = [];
  const tips: Point[] = [];
  branches.forEach(([a, s], i) => {
    const fork = toward(BASE, 0, h * 0.35);
    const end = toward(fork, a, h * 0.65 * s);
    nodes.push(<path key={`b${i}`} d={`M60 78L${fork[0]} ${fork[1]}L${end[0]} ${end[1]}`} stroke={look.trunk ? BARK : '#7d8a4a'} strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" fill="none" />);
    [-55, 0, 55].forEach((da, k) => nodes.push(
      <Leaf key={`l${i}-${k}`} at={end} angle={a + da} len={10 * leafSize(look)} w={4.2 * leafSize(look)} shape="round" fill={fillAt(pal, i + k)} pattern={look.pattern} pal={pal} />,
    ));
    const mid = toward(fork, a, h * 0.35 * s);
    [-70, 70].forEach((da, k) => nodes.push(
      <Leaf key={`m${i}-${k}`} at={mid} angle={a + da} len={8 * leafSize(look)} w={3.5 * leafSize(look)} shape="round" fill={fillAt(pal, i + k + 1)} pattern={look.pattern} pal={pal} />,
    ));
    tips.push(end);
  });
  return { back: nodes, tips };
}

/** Orkide: dipte geniş yapraklar, kavisli bir sap boyunca çiçekler. */
function orchid(look: PlantLook, pal: Palette): Drawn {
  const nodes: ReactNode[] = [
    <path key="stalk" d="M62 76C64 50 70 34 86 26" stroke={STEM} strokeWidth="1.8" fill="none" />,
    <path key="stake" d="M58 78V30" stroke="#b08a5a" strokeWidth="1.4" opacity="0.8" />,
  ];
  [-72, 70, -40, 44].forEach((a, i) => nodes.push(
    <Leaf key={i} at={[60, 77]} angle={a} len={22 * leafSize(look) - i * 2} w={8} shape={look.leaf ?? 'oval'} fill={fillAt(pal, i)} pattern={look.pattern} pal={pal} />,
  ));
  return { back: nodes, tips: [[66, 46], [72, 36], [80, 29], [88, 25]] };
}

const forms: Record<PlantLook['form'], (look: PlantLook, pal: Palette) => Drawn> = {
  stems, rosette, straps, swords, stalk, petioles, trailing, fern, palm, tree, column, globe, paddles, jade, orchid,
};

function Pot({ style }: { style?: PotStyle }) {
  const color = potColors[style?.color ?? 'terracotta'];
  const shape = style?.shape ?? 'classic';
  if (shape === 'bowl') {
    return (
      <g>
        <path d="M30 80h60c0 18-12 32-30 32S30 98 30 80z" fill={color} />
        <rect x="28" y="76" width="64" height="7" rx="3.5" fill={color} />
        <rect x="28" y="76" width="64" height="3" rx="1.5" fill="#fff" opacity="0.2" />
      </g>
    );
  }
  if (shape === 'tall') {
    return (
      <g>
        <path d="M40 80h40l-3 32a3 3 0 0 1-3 2.6H46a3 3 0 0 1-3-2.6z" fill={color} />
        <rect x="38" y="76" width="44" height="7" rx="2" fill={color} />
        <path d="M41 92h38" stroke="#fff" strokeWidth="2" opacity="0.18" />
        <rect x="38" y="76" width="44" height="3" rx="1.5" fill="#fff" opacity="0.18" />
      </g>
    );
  }
  if (shape === 'hanging') {
    return (
      <g>
        <path d="M44 78L56 6M76 78L64 6" stroke="#b08a5a" strokeWidth="1" opacity="0.7" />
        <path d="M36 80h48c0 14-9 22-24 22S36 94 36 80z" fill={color} />
        <rect x="34" y="76" width="52" height="7" rx="3.5" fill={color} />
        <rect x="34" y="76" width="52" height="3" rx="1.5" fill="#fff" opacity="0.2" />
      </g>
    );
  }
  return (
    <g>
      <path d="M38 82h44l-5 28a4 4 0 0 1-4 3H47a4 4 0 0 1-4-3z" fill={color} />
      <rect x="34" y="76" width="52" height="10" rx="3" fill={color} />
      <rect x="34" y="76" width="52" height="4" rx="2" fill="#fff" opacity="0.18" />
    </g>
  );
}

/** Tarifi SVG'ye çevirir. */
export function drawPlant(look: PlantLook): ReactNode {
  const pal = palettes[look.color];
  const drawn = forms[look.form](look, pal);
  const { bloom, fruit } = look;
  const bloomTips = bloom ? drawn.tips.slice(0, look.bloomCount ?? drawn.tips.length) : [];
  return (
    <>
      {drawn.back}
      {bloomTips.map((t, i) => <BloomAt key={`bl${i}`} at={t} bloom={bloom!} scale={look.form === 'orchid' ? 0.9 - i * 0.1 : 1} />)}
      {fruit && drawn.tips.slice(0, look.fruitCount ?? drawn.tips.length).map((t, i) => <FruitAt key={`fr${i}`} at={t} fruit={fruit} i={i} />)}
      <Pot style={look.pot} />
      {drawn.front}
    </>
  );
}
