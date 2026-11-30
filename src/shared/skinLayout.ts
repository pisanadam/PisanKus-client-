/**
 * The geometry of a 64×64 Minecraft skin, and the pixel operations the skin
 * editor performs on it. Kept free of the DOM so it can be tested directly.
 */

export const SKIN_SIZE = 64

export type PartId = 'head' | 'body' | 'rightArm' | 'leftArm' | 'rightLeg' | 'leftLeg'
export type Layer = 'base' | 'overlay'
export type FaceName = 'top' | 'bottom' | 'right' | 'front' | 'left' | 'back'

export const PART_IDS: PartId[] = ['head', 'body', 'rightArm', 'leftArm', 'rightLeg', 'leftLeg']
export const FACES: FaceName[] = ['top', 'bottom', 'right', 'front', 'left', 'back']

export interface PartBox {
  part: PartId
  layer: Layer
  /** Size in skin pixels. */
  width: number
  height: number
  depth: number
  /** Texture origin of the box's unwrap. */
  u: number
  v: number
}

export interface Rect {
  u: number
  v: number
  w: number
  h: number
}

/** The texture origins of every part, base layer first. */
const ORIGINS: Record<PartId, { base: [number, number]; overlay: [number, number] }> = {
  head: { base: [0, 0], overlay: [32, 0] },
  body: { base: [16, 16], overlay: [16, 32] },
  rightArm: { base: [40, 16], overlay: [40, 32] },
  leftArm: { base: [32, 48], overlay: [48, 48] },
  rightLeg: { base: [0, 16], overlay: [0, 32] },
  leftLeg: { base: [16, 48], overlay: [0, 48] }
}

function partSize(part: PartId, slim: boolean): [number, number, number] {
  switch (part) {
    case 'head':
      return [8, 8, 8]
    case 'body':
      return [8, 12, 4]
    case 'rightArm':
    case 'leftArm':
      return [slim ? 3 : 4, 12, 4]
    default:
      return [4, 12, 4]
  }
}

export function partBox(part: PartId, layer: Layer, slim: boolean): PartBox {
  const [width, height, depth] = partSize(part, slim)
  const [u, v] = ORIGINS[part][layer]
  return { part, layer, width, height, depth, u, v }
}

/** All twelve boxes of a modern skin. */
export function allBoxes(slim: boolean): PartBox[] {
  const boxes: PartBox[] = []
  for (const layer of ['base', 'overlay'] as Layer[]) {
    for (const part of PART_IDS) boxes.push(partBox(part, layer, slim))
  }
  return boxes
}

/**
 * Standard Minecraft UV unwrap for a box: the four sides sit in one row with
 * top and bottom above them.
 */
export function faceRect(box: { width: number; height: number; depth: number; u: number; v: number }, face: FaceName): Rect {
  const { width: w, height: h, depth: d, u, v } = box
  switch (face) {
    case 'top':
      return { u: u + d, v, w, h: d }
    case 'bottom':
      return { u: u + d + w, v, w, h: d }
    case 'right':
      return { u, v: v + d, w: d, h }
    case 'front':
      return { u: u + d, v: v + d, w, h }
    case 'left':
      return { u: u + d + w, v: v + d, w: d, h }
    case 'back':
      return { u: u + d + w + d, v: v + d, w, h }
  }
}

export interface Region {
  box: PartBox
  face: FaceName
  rect: Rect
}

function inside(rect: Rect, x: number, y: number): boolean {
  return x >= rect.u && x < rect.u + rect.w && y >= rect.v && y < rect.v + rect.h
}

/** The face a texel belongs to, or null for the unused parts of the sheet. */
export function regionAt(x: number, y: number, slim: boolean): Region | null {
  for (const box of allBoxes(slim)) {
    for (const face of FACES) {
      const rect = faceRect(box, face)
      if (inside(rect, x, y)) return { box, face, rect }
    }
  }
  return null
}

// --------------------------------------------------------------- mirroring

const MIRROR_PART: Record<PartId, PartId> = {
  head: 'head',
  body: 'body',
  rightArm: 'leftArm',
  leftArm: 'rightArm',
  rightLeg: 'leftLeg',
  leftLeg: 'rightLeg'
}

const MIRROR_FACE: Record<FaceName, FaceName> = {
  top: 'top',
  bottom: 'bottom',
  front: 'front',
  back: 'back',
  right: 'left',
  left: 'right'
}

/**
 * The texel that mirrors (x, y) across the model's vertical centre line: the
 * same spot on the other arm or leg, or the other half of the head and body.
 */
export function mirrorTexel(x: number, y: number, slim: boolean): [number, number] | null {
  const region = regionAt(x, y, slim)
  if (!region) return null
  const target = partBox(MIRROR_PART[region.box.part], region.box.layer, slim)
  const rect = faceRect(target, MIRROR_FACE[region.face])
  const localX = x - region.rect.u
  const localY = y - region.rect.v
  return [rect.u + rect.w - 1 - localX, rect.v + localY]
}

// ------------------------------------------------------------------ pixels

export type Rgba = [number, number, number, number]

export function getPixel(pixels: Uint8ClampedArray, x: number, y: number): Rgba {
  const i = (y * SKIN_SIZE + x) * 4
  return [pixels[i], pixels[i + 1], pixels[i + 2], pixels[i + 3]]
}

export function setPixel(pixels: Uint8ClampedArray, x: number, y: number, color: Rgba): void {
  if (x < 0 || y < 0 || x >= SKIN_SIZE || y >= SKIN_SIZE) return
  const i = (y * SKIN_SIZE + x) * 4
  pixels[i] = color[0]
  pixels[i + 1] = color[1]
  pixels[i + 2] = color[2]
  pixels[i + 3] = color[3]
}

function same(a: Rgba, b: Rgba): boolean {
  // Fully transparent pixels count as one colour whatever their RGB says.
  if (a[3] === 0 && b[3] === 0) return true
  return a[0] === b[0] && a[1] === b[1] && a[2] === b[2] && a[3] === b[3]
}

/**
 * Fills the connected area of one colour around (x, y), without leaving `bounds`
 * — a single face, so a fill never spills onto a neighbouring face that only
 * happens to sit next to it on the sheet.
 */
export function floodFill(pixels: Uint8ClampedArray, x: number, y: number, color: Rgba, bounds: Rect): number {
  const target = getPixel(pixels, x, y)
  if (same(target, color)) return 0
  const stack: [number, number][] = [[x, y]]
  const seen = new Set<number>()
  let filled = 0
  while (stack.length > 0) {
    const [cx, cy] = stack.pop()!
    if (!inside(bounds, cx, cy)) continue
    const key = cy * SKIN_SIZE + cx
    if (seen.has(key)) continue
    seen.add(key)
    if (!same(getPixel(pixels, cx, cy), target)) continue
    setPixel(pixels, cx, cy, color)
    filled++
    stack.push([cx + 1, cy], [cx - 1, cy], [cx, cy + 1], [cx, cy - 1])
  }
  return filled
}

/** Lightens (amount > 0) or darkens (amount < 0) a colour, keeping its alpha. */
export function shade(color: Rgba, amount: number): Rgba {
  const apply = (channel: number): number =>
    Math.round(amount >= 0 ? channel + (255 - channel) * amount : channel * (1 + amount))
  return [apply(color[0]), apply(color[1]), apply(color[2]), color[3]]
}

/** Every texel on the straight line between two texels, ends included. */
export function line(x0: number, y0: number, x1: number, y1: number): [number, number][] {
  const points: [number, number][] = []
  const dx = Math.abs(x1 - x0)
  const dy = -Math.abs(y1 - y0)
  const sx = x0 < x1 ? 1 : -1
  const sy = y0 < y1 ? 1 : -1
  let error = dx + dy
  let x = x0
  let y = y0
  for (;;) {
    points.push([x, y])
    if (x === x1 && y === y1) break
    const doubled = 2 * error
    if (doubled >= dy) {
      error += dy
      x += sx
    }
    if (doubled <= dx) {
      error += dx
      y += sy
    }
  }
  return points
}

export function hexToRgba(hex: string): Rgba {
  const match = /^#?([0-9a-f]{6})$/i.exec(hex.trim())
  const value = match ? Number.parseInt(match[1], 16) : 0
  return [(value >> 16) & 255, (value >> 8) & 255, value & 255, 255]
}

export function rgbaToHex(color: Rgba): string {
  return `#${color
    .slice(0, 3)
    .map((channel) => channel.toString(16).padStart(2, '0'))
    .join('')}`
}

// ----------------------------------------------------------- legacy skins

/** Copies a rectangle, optionally mirrored horizontally. */
function copyRect(
  pixels: Uint8ClampedArray,
  from: Rect,
  toU: number,
  toV: number,
  mirror: boolean
): void {
  for (let y = 0; y < from.h; y++) {
    for (let x = 0; x < from.w; x++) {
      const color = getPixel(pixels, from.u + x, from.v + y)
      setPixel(pixels, toU + (mirror ? from.w - 1 - x : x), toV + y, color)
    }
  }
}

/**
 * Turns a 64×32 skin into the 64×64 layout, the way the game itself does: the
 * left arm and leg are the right ones mirrored, with the side faces swapped.
 * `pixels` must already be 64×64 with the old sheet in its top half.
 */
export function upgradeLegacy(pixels: Uint8ClampedArray): void {
  const pairs: [PartId, PartId][] = [
    ['rightLeg', 'leftLeg'],
    ['rightArm', 'leftArm']
  ]
  for (const [fromPart, toPart] of pairs) {
    const from = partBox(fromPart, 'base', false)
    const to = partBox(toPart, 'base', false)
    for (const face of FACES) {
      const source = faceRect(from, face)
      const target = faceRect(to, MIRROR_FACE[face])
      copyRect(pixels, source, target.u, target.v, true)
    }
  }
}

/** A plain starting skin: skin-tone head and hands, a shirt and trousers. */
export function templateSkin(slim: boolean): Uint8ClampedArray {
  const pixels = new Uint8ClampedArray(SKIN_SIZE * SKIN_SIZE * 4)
  const colors: Record<PartId, string> = {
    head: '#c8996f',
    body: '#2fa3a3',
    rightArm: '#c8996f',
    leftArm: '#c8996f',
    rightLeg: '#3c3f9c',
    leftLeg: '#3c3f9c'
  }
  for (const part of PART_IDS) {
    const box = partBox(part, 'base', slim)
    const base = hexToRgba(colors[part])
    for (const face of FACES) {
      const rect = faceRect(box, face)
      for (let y = rect.v; y < rect.v + rect.h; y++) {
        for (let x = rect.u; x < rect.u + rect.w; x++) {
          // A faint, fixed grain so the template does not read as flat plastic.
          const hash = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453
          const wobble = (hash - Math.floor(hash) - 0.5) * 0.1
          setPixel(pixels, x, y, shade(base, wobble))
        }
      }
    }
  }
  return pixels
}
