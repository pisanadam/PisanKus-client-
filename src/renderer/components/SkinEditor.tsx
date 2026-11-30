import { useCallback, useEffect, useMemo, useRef, useState, type CSSProperties, type PointerEvent as ReactPointerEvent } from 'react'
import type { Texture } from '../../preload'
import {
  FACES,
  PART_IDS,
  SKIN_SIZE,
  faceRect,
  floodFill,
  getPixel,
  hexToRgba,
  line,
  mirrorTexel,
  partBox,
  regionAt,
  rgbaToHex,
  setPixel,
  shade,
  templateSkin,
  upgradeLegacy,
  type FaceName,
  type Layer,
  type PartBox,
  type PartId,
  type Rect,
  type Rgba
} from '../../shared/skinLayout'
import { api } from '../lib/api'
import { useApp } from '../state/AppContext'
import { Icon, type IconName } from './Icon'
import { Confirm } from './Modal'
import { t } from '../../shared/i18n'

type Tool = 'pencil' | 'eraser' | 'picker' | 'fill' | 'noise' | 'shade' | 'rotate'
type Target = 'both' | 'base' | 'overlay'

const TOOLS: { id: Tool; label: string; key: string; icon: IconName }[] = [
  { id: 'pencil', label: 'Kalem', key: 'B', icon: 'pencil' },
  { id: 'eraser', label: 'Silgi', key: 'E', icon: 'eraser' },
  { id: 'picker', label: 'Renk seçici', key: 'I', icon: 'picker' },
  { id: 'fill', label: 'Boya kovası', key: 'G', icon: 'bucket' },
  { id: 'noise', label: 'Doku fırçası', key: 'N', icon: 'noise' },
  { id: 'shade', label: 'Açıklaştır / koyulaştır', key: 'S', icon: 'contrast' },
  { id: 'rotate', label: 'Döndür', key: 'R', icon: 'rotate' }
]

const PALETTE = [
  '#000000', '#3f3f3f', '#7f7f7f', '#bfbfbf', '#ffffff', '#c8996f', '#8d5a3b', '#4a2f22',
  '#e53935', '#fb8c00', '#fdd835', '#43a047', '#14b8b8', '#1e88e5', '#3c3f9c', '#8e24aa'
]

const PART_LABEL: Record<PartId, string> = {
  head: 'Kafa',
  body: 'Gövde',
  rightArm: 'Sağ kol',
  leftArm: 'Sol kol',
  rightLeg: 'Sağ bacak',
  leftLeg: 'Sol bacak'
}

const HISTORY_LIMIT = 100

export interface SkinEditorProps {
  /** Texture to start from; a plain template when absent. */
  initial?: Texture
  initialSlim?: boolean
  initialName?: string
  /** Called after the skin was put on the account. */
  onApplied?: () => void
  /** Called after the skin was added to the library. */
  onSaved?: () => void
  onClose: () => void
}

/** Reads any skin texture into a 64×64 RGBA buffer, upgrading the old layout. */
async function decode(texture: Texture): Promise<Uint8ClampedArray> {
  const image = new Image()
  image.src = texture.dataUrl
  await image.decode()
  const canvas = document.createElement('canvas')
  canvas.width = SKIN_SIZE
  canvas.height = SKIN_SIZE
  const context = canvas.getContext('2d')!
  context.drawImage(image, 0, 0)
  const pixels = new Uint8ClampedArray(context.getImageData(0, 0, SKIN_SIZE, SKIN_SIZE).data)
  if (image.naturalHeight < SKIN_SIZE) upgradeLegacy(pixels)
  return pixels
}

const key = (layer: Layer, part: PartId): string => `${layer}:${part}`

export function SkinEditor({
  initial,
  initialSlim = false,
  initialName,
  onApplied,
  onSaved,
  onClose
}: SkinEditorProps): JSX.Element {
  const { activeAccount, notify } = useApp()
  const pixels = useRef<Uint8ClampedArray>(templateSkin(initialSlim))
  const undoStack = useRef<Uint8ClampedArray[]>([])
  const redoStack = useRef<Uint8ClampedArray[]>([])
  const [revision, setRevision] = useState(0)
  const [dataUrl, setDataUrl] = useState<string>('')
  const [ready, setReady] = useState(!initial)
  const [dirty, setDirty] = useState(false)

  const [tool, setTool] = useState<Tool>('pencil')
  const lastPaintTool = useRef<Tool>('pencil')
  const [color, setColor] = useState('#14b8b8')
  const [recent, setRecent] = useState<string[]>([])
  const [brush, setBrush] = useState(1)
  const [mirror, setMirror] = useState(false)
  const [lighten, setLighten] = useState(false)
  const [slim, setSlim] = useState(initialSlim)
  const [hidden, setHidden] = useState<Set<string>>(new Set())
  const [target, setTarget] = useState<Target>('both')
  const [grid, setGrid] = useState(true)
  const [scale, setScale] = useState(11)
  const [rotation, setRotation] = useState({ x: -10, y: 28 })
  const [name, setName] = useState(initialName ?? t('Yeni skin'))
  const [busy, setBusy] = useState<null | 'save' | 'export' | 'apply'>(null)
  const [confirmClose, setConfirmClose] = useState(false)
  const [hover, setHover] = useState<{ x: number; y: number } | null>(null)

  const encoder = useRef<HTMLCanvasElement | null>(null)
  const frame = useRef<number | null>(null)

  /** Re-encodes the texture at most once a frame, however fast the strokes come. */
  const publish = useCallback(() => {
    if (frame.current !== null) return
    frame.current = requestAnimationFrame(() => {
      frame.current = null
      encoder.current ??= Object.assign(document.createElement('canvas'), { width: SKIN_SIZE, height: SKIN_SIZE })
      const context = encoder.current.getContext('2d')!
      context.putImageData(new ImageData(new Uint8ClampedArray(pixels.current), SKIN_SIZE, SKIN_SIZE), 0, 0)
      setDataUrl(encoder.current.toDataURL('image/png'))
      setRevision((value) => value + 1)
    })
  }, [])

  useEffect(() => {
    let cancelled = false
    if (initial) {
      decode(initial)
        .then((decoded) => {
          if (cancelled) return
          pixels.current = decoded
          setReady(true)
          publish()
        })
        .catch((error) => {
          notify(error, 'error')
          setReady(true)
          publish()
        })
    } else {
      publish()
    }
    return () => {
      cancelled = true
      if (frame.current !== null) cancelAnimationFrame(frame.current)
    }
    // The starting texture is read once; later prop changes are not edits.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // ------------------------------------------------------------- history

  const snapshot = (): void => {
    undoStack.current.push(new Uint8ClampedArray(pixels.current))
    if (undoStack.current.length > HISTORY_LIMIT) undoStack.current.shift()
    redoStack.current = []
  }

  const undo = useCallback(() => {
    const previous = undoStack.current.pop()
    if (!previous) return
    redoStack.current.push(pixels.current)
    pixels.current = previous
    setDirty(true)
    publish()
  }, [publish])

  const redo = useCallback(() => {
    const next = redoStack.current.pop()
    if (!next) return
    undoStack.current.push(pixels.current)
    pixels.current = next
    setDirty(true)
    publish()
  }, [publish])

  // ------------------------------------------------------------ painting

  const isVisible = useCallback(
    (box: PartBox) => !hidden.has(key(box.layer, box.part)),
    [hidden]
  )
  const isTarget = useCallback((box: PartBox) => target === 'both' || target === box.layer, [target])

  const stroke = useRef<{ last: { x: number; y: number; face: string } | null; touched: Set<number>; changed: boolean } | null>(
    null
  )

  const rememberColor = (hex: string): void => {
    setRecent((current) => [hex, ...current.filter((entry) => entry !== hex)].slice(0, 10))
  }

  /** Applies the current tool to one texel (and its mirror), within its face. */
  const paintTexel = (x: number, y: number): void => {
    const state = stroke.current
    if (!state) return
    const region = regionAt(x, y, slim)
    if (!region || !isVisible(region.box) || !isTarget(region.box)) return

    const spots: [number, number, Rect][] = []
    const half = Math.floor((brush - 1) / 2)
    for (let dy = -half; dy < brush - half; dy++) {
      for (let dx = -half; dx < brush - half; dx++) {
        const px = x + dx
        const py = y + dy
        const r = region.rect
        if (px >= r.u && px < r.u + r.w && py >= r.v && py < r.v + r.h) spots.push([px, py, r])
      }
    }
    if (mirror) {
      for (const [px, py] of [...spots]) {
        const mirrored = mirrorTexel(px, py, slim)
        const mirroredRegion = mirrored && regionAt(mirrored[0], mirrored[1], slim)
        if (mirrored && mirroredRegion && isVisible(mirroredRegion.box)) spots.push([mirrored[0], mirrored[1], mirroredRegion.rect])
      }
    }

    const base = hexToRgba(color)
    for (const [px, py] of spots) {
      const index = py * SKIN_SIZE + px
      const before = getPixel(pixels.current, px, py)
      let after: Rgba
      switch (tool) {
        case 'eraser':
          after = [0, 0, 0, 0]
          break
        case 'noise':
          after = shade(base, (Math.random() - 0.5) * 0.24)
          break
        case 'shade':
          // Once per texel per stroke, or dragging back and forth would burn it black.
          if (state.touched.has(index) || before[3] === 0) continue
          state.touched.add(index)
          after = shade(before, lighten ? 0.12 : -0.12)
          break
        default:
          after = base
      }
      if (after.every((channel, i) => channel === before[i])) continue
      setPixel(pixels.current, px, py, after)
      state.changed = true
    }
  }

  /** Starts a stroke at a texel. Returns false for tools that are not strokes. */
  const begin = (x: number, y: number, face: string): void => {
    const region = regionAt(x, y, slim)
    if (!region || !isVisible(region.box) || !isTarget(region.box)) return

    if (tool === 'picker') {
      const picked = getPixel(pixels.current, x, y)
      if (picked[3] > 0) {
        const hex = rgbaToHex(picked)
        setColor(hex)
        rememberColor(hex)
      }
      setTool(lastPaintTool.current)
      return
    }

    snapshot()
    if (tool === 'fill') {
      let changed = floodFill(pixels.current, x, y, hexToRgba(color), region.rect) > 0
      if (mirror) {
        const mirrored = mirrorTexel(x, y, slim)
        const mirroredRegion = mirrored && regionAt(mirrored[0], mirrored[1], slim)
        if (mirrored && mirroredRegion && isVisible(mirroredRegion.box)) {
          changed = floodFill(pixels.current, mirrored[0], mirrored[1], hexToRgba(color), mirroredRegion.rect) > 0 || changed
        }
      }
      if (changed) {
        rememberColor(color)
        setDirty(true)
        publish()
      } else {
        undoStack.current.pop()
      }
      return
    }

    stroke.current = { last: { x, y, face }, touched: new Set(), changed: false }
    paintTexel(x, y)
    publish()
  }

  const extend = (x: number, y: number, face: string): void => {
    const state = stroke.current
    if (!state) return
    // Interpolated only on the same face: a straight line between two faces of
    // a 3D model would cut across texels that are nowhere near the cursor.
    const points = state.last && state.last.face === face ? line(state.last.x, state.last.y, x, y).slice(1) : [[x, y]]
    for (const [px, py] of points) paintTexel(px, py)
    state.last = { x, y, face }
    publish()
  }

  const end = useCallback(() => {
    const state = stroke.current
    stroke.current = null
    if (!state) return
    if (state.changed) {
      setDirty(true)
      if (tool !== 'eraser' && tool !== 'shade') rememberColor(color)
    } else {
      undoStack.current.pop()
    }
  }, [color, tool])

  useEffect(() => {
    window.addEventListener('pointerup', end)
    return () => window.removeEventListener('pointerup', end)
  }, [end])

  const chooseTool = (next: Tool): void => {
    if (next !== 'picker' && next !== 'rotate') lastPaintTool.current = next
    else if (tool !== 'picker' && tool !== 'rotate') lastPaintTool.current = tool
    setTool(next)
  }

  // ----------------------------------------------------------- shortcuts

  useEffect(() => {
    const onKey = (event: KeyboardEvent): void => {
      const field = event.target as HTMLElement
      if (field.tagName === 'INPUT' || field.tagName === 'TEXTAREA') return
      const mod = event.ctrlKey || event.metaKey
      if (mod && event.key.toLowerCase() === 'z') {
        event.preventDefault()
        if (event.shiftKey) redo()
        else undo()
        return
      }
      if (mod && event.key.toLowerCase() === 'y') {
        event.preventDefault()
        redo()
        return
      }
      if (mod || event.altKey) return
      const match = TOOLS.find((entry) => entry.key.toLowerCase() === event.key.toLowerCase())
      if (match) chooseTool(match.id)
      else if (event.key.toLowerCase() === 'm') setMirror((value) => !value)
      else if (event.key === '+' || event.key === '=') setScale((value) => Math.min(20, value + 1))
      else if (event.key === '-') setScale((value) => Math.max(5, value - 1))
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  // ------------------------------------------------------------- actions

  const toggle = (layer: Layer, part: PartId): void => {
    setHidden((current) => {
      const next = new Set(current)
      const id = key(layer, part)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const toggleLayer = (layer: Layer): void => {
    setHidden((current) => {
      const next = new Set(current)
      const allHidden = PART_IDS.every((part) => next.has(key(layer, part)))
      for (const part of PART_IDS) {
        if (allHidden) next.delete(key(layer, part))
        else next.add(key(layer, part))
      }
      return next
    })
  }

  const clearLayer = (layer: Layer): void => {
    snapshot()
    for (const part of PART_IDS) {
      const box = partBox(part, layer, slim)
      for (const face of FACES) {
        const rect = faceRect(box, face)
        for (let y = rect.v; y < rect.v + rect.h; y++) {
          for (let x = rect.u; x < rect.u + rect.w; x++) setPixel(pixels.current, x, y, [0, 0, 0, 0])
        }
      }
    }
    setDirty(true)
    publish()
  }

  const importFile = async (): Promise<void> => {
    try {
      const picked = await api.skins.pickFile()
      if (!picked) return
      const decoded = await decode(picked.texture)
      snapshot()
      pixels.current = decoded
      setName(picked.name.replace(/\.png$/i, ''))
      setDirty(true)
      publish()
    } catch (error) {
      notify(error, 'error')
    }
  }

  const startOver = (): void => {
    snapshot()
    pixels.current = templateSkin(slim)
    setDirty(true)
    publish()
  }

  const run = async (kind: 'save' | 'export' | 'apply'): Promise<void> => {
    if (!dataUrl) return
    setBusy(kind)
    try {
      const variant = slim ? 'slim' : 'classic'
      if (kind === 'save') {
        await api.skins.saveData(dataUrl, name.trim() || t('Yeni skin'), variant)
        setDirty(false)
        notify(t('Skin kitaplığa kaydedildi.'))
        onSaved?.()
      } else if (kind === 'export') {
        if (await api.skins.exportData(dataUrl, name.trim() || 'skin')) notify(t('Skin indirildi.'))
      } else if (activeAccount && !activeAccount.offline) {
        await api.skins.uploadData(activeAccount.id, dataUrl, variant)
        setDirty(false)
        notify(t('Skin güncellendi.'))
        onApplied?.()
      }
    } catch (error) {
      notify(error, 'error')
    } finally {
      setBusy(null)
    }
  }

  const canApply = Boolean(activeAccount && !activeAccount.offline)
  const texture: Texture | null = dataUrl ? { dataUrl, width: SKIN_SIZE, height: SKIN_SIZE } : null

  return (
    <div className="skin-editor">
      <div className="skin-editor__bar">
        <button className="btn btn--ghost btn--icon" aria-label={t('Kapat')} onClick={() => (dirty ? setConfirmClose(true) : onClose())}>
          <Icon name="close" size={17} />
        </button>
        <input
          className="input skin-editor__name"
          value={name}
          maxLength={64}
          aria-label={t('Skin adı')}
          onChange={(event) => setName(event.target.value)}
        />
        {dirty && <span className="badge badge--warning">{t('kaydedilmedi')}</span>}
        <div className="topbar__spacer" />
        <button className="btn btn--sm" onClick={() => void importFile()} disabled={busy !== null}>
          <Icon name="folder" size={14} />
          {t('İçe aktar')}
        </button>
        <button className="btn btn--sm" onClick={startOver} disabled={busy !== null}>
          <Icon name="refresh" size={14} />
          {t('Baştan başla')}
        </button>
        <button className="btn btn--sm" onClick={() => void run('export')} disabled={busy !== null || !texture}>
          {busy === 'export' ? <div className="spinner" /> : <Icon name="download" size={14} />}
          {t('İndir')}
        </button>
        <button className="btn btn--sm" onClick={() => void run('save')} disabled={busy !== null || !texture}>
          {busy === 'save' ? <div className="spinner" /> : <Icon name="plus" size={14} />}
          {t('Kitaplığa kaydet')}
        </button>
        <button
          className="btn btn--sm btn--primary"
          onClick={() => void run('apply')}
          disabled={busy !== null || !texture || !canApply}
          title={canApply ? undefined : t('Skin yalnızca Microsoft hesaplarına uygulanabilir')}
        >
          {busy === 'apply' ? <div className="spinner" /> : <Icon name="check" size={14} />}
          {t('Hesaba uygula')}
        </button>
      </div>

      <div className="skin-editor__body">
        <div className="skin-editor__tools" role="toolbar" aria-label={t('Araçlar')}>
          {TOOLS.map((entry) => (
            <button
              key={entry.id}
              className="skin-editor__tool"
              aria-pressed={tool === entry.id}
              title={`${t(entry.label)} (${entry.key})`}
              aria-label={t(entry.label)}
              onClick={() => chooseTool(entry.id)}
            >
              <Icon name={entry.icon} size={19} />
            </button>
          ))}
          <div className="skin-editor__divider" />
          <button className="skin-editor__tool" title={`${t('Geri al')} (Ctrl+Z)`} aria-label={t('Geri al')} onClick={undo}>
            <Icon name="undo" size={19} />
          </button>
          <button className="skin-editor__tool" title={`${t('Yinele')} (Ctrl+Y)`} aria-label={t('Yinele')} onClick={redo}>
            <Icon name="redo" size={19} />
          </button>
          <div className="skin-editor__divider" />
          <button
            className="skin-editor__tool"
            aria-label={t('Uzaklaştır')}
            title={`${t('Uzaklaştır')} (-)`}
            onClick={() => setScale((value) => Math.max(5, value - 1))}
          >
            <Icon name="zoomOut" size={19} />
          </button>
          <button
            className="skin-editor__tool"
            aria-label={t('Yakınlaştır')}
            title={`${t('Yakınlaştır')} (+)`}
            onClick={() => setScale((value) => Math.min(20, value + 1))}
          >
            <Icon name="zoomIn" size={19} />
          </button>
        </div>

        <Stage3D
          texture={texture}
          slim={slim}
          scale={scale}
          rotation={rotation}
          setRotation={setRotation}
          setScale={setScale}
          tool={tool}
          hidden={hidden}
          target={target}
          ready={ready}
          onBegin={begin}
          onExtend={extend}
        >
          <div className="skin-editor__layers">
            <LayerFigure
              title={t('İç katman')}
              layer="base"
              texture={texture}
              slim={slim}
              hidden={hidden}
              onToggle={toggle}
              onToggleAll={() => toggleLayer('base')}
            />
            <LayerFigure
              title={t('Dış katman')}
              layer="overlay"
              texture={texture}
              slim={slim}
              hidden={hidden}
              onToggle={toggle}
              onToggleAll={() => toggleLayer('overlay')}
            />
          </div>
        </Stage3D>

        <aside className="skin-editor__side">
          <section className="skin-editor__panel">
            <div className="section-title">{t('Renk')}</div>
            <div className="row" style={{ gap: 8 }}>
              <input
                type="color"
                className="skin-editor__color"
                value={color}
                aria-label={t('Renk')}
                onChange={(event) => setColor(event.target.value)}
              />
              <input
                className="input"
                value={color}
                maxLength={7}
                aria-label="HEX"
                onChange={(event) => {
                  const value = event.target.value.startsWith('#') ? event.target.value : `#${event.target.value}`
                  if (/^#[0-9a-f]{0,6}$/i.test(value)) setColor(value.toLowerCase())
                }}
                style={{ width: 96, fontFamily: 'monospace' }}
              />
            </div>
            <div className="skin-editor__swatches">
              {[...recent, ...PALETTE.filter((entry) => !recent.includes(entry))].slice(0, 24).map((entry) => (
                <button
                  key={entry}
                  className="skin-editor__swatch"
                  style={{ background: entry }}
                  aria-label={entry}
                  aria-pressed={entry === color}
                  onClick={() => {
                    setColor(entry)
                    if (tool === 'eraser' || tool === 'picker' || tool === 'rotate') chooseTool('pencil')
                  }}
                />
              ))}
            </div>
          </section>

          <section className="skin-editor__panel">
            <div className="section-title">{t('Fırça')}</div>
            <div className="chips">
              {[1, 2, 3].map((size) => (
                <button key={size} className="chip" aria-pressed={brush === size} onClick={() => setBrush(size)}>
                  {size}×{size}
                </button>
              ))}
            </div>
            <div className="chips">
              <button className="chip" aria-pressed={mirror} onClick={() => setMirror((value) => !value)} title="M">
                {t('Ayna modu')}
              </button>
              {tool === 'shade' && (
                <button className="chip" aria-pressed={lighten} onClick={() => setLighten((value) => !value)}>
                  {lighten ? t('Açıklaştır') : t('Koyulaştır')}
                </button>
              )}
            </div>
          </section>

          <section className="skin-editor__panel">
            <div className="section-title">{t('Boyanan katman')}</div>
            <div className="chips">
              <button className="chip" aria-pressed={target === 'both'} onClick={() => setTarget('both')}>
                {t('Hepsi')}
              </button>
              <button className="chip" aria-pressed={target === 'base'} onClick={() => setTarget('base')}>
                {t('İç')}
              </button>
              <button className="chip" aria-pressed={target === 'overlay'} onClick={() => setTarget('overlay')}>
                {t('Dış')}
              </button>
            </div>
            <p className="faint">{t('İç seçiliyken tıklamalar dış katmandan geçer, alttaki gövdeyi boyar.')}</p>
            <div className="chips">
              <button className="chip" onClick={() => clearLayer('overlay')}>
                {t('Dış katmanı temizle')}
              </button>
            </div>
          </section>

          <section className="skin-editor__panel">
            <div className="row row--between">
              <span className="section-title" style={{ margin: 0 }}>
                {t('Doku')}
              </span>
              <span className="faint">{hover ? `${hover.x}, ${hover.y}` : '64×64'}</span>
            </div>
            <FlatCanvas
              pixels={pixels}
              revision={revision}
              slim={slim}
              hidden={hidden}
              target={target}
              grid={grid}
              tool={tool}
              onBegin={begin}
              onExtend={extend}
              onHover={setHover}
            />
            <div className="chips">
              <button className="chip" aria-pressed={grid} onClick={() => setGrid((value) => !value)}>
                {t('Izgara')}
              </button>
              <button className="chip" aria-pressed={!slim} onClick={() => setSlim(false)}>
                {t('Klasik')}
              </button>
              <button className="chip" aria-pressed={slim} onClick={() => setSlim(true)}>
                {t('İnce')}
              </button>
            </div>
          </section>
        </aside>
      </div>

      {confirmClose && (
        <Confirm
          title={t('Editörü kapat')}
          danger
          confirmLabel={t('Kaydetmeden kapat')}
          message={t('Kaydedilmemiş değişiklikler kaybolacak.')}
          onConfirm={onClose}
          onClose={() => setConfirmClose(false)}
        />
      )}
    </div>
  )
}

// ------------------------------------------------------------- 3D stage

interface ModelBox extends PartBox {
  x: number
  y: number
  z: number
  inflate: number
}

function modelBoxes(slim: boolean): ModelBox[] {
  const armWidth = slim ? 3 : 4
  const armOffset = 4 + armWidth / 2
  const place: Record<PartId, [number, number]> = {
    head: [0, 4],
    body: [0, 14],
    rightArm: [-armOffset, 14],
    leftArm: [armOffset, 14],
    rightLeg: [-2, 26],
    leftLeg: [2, 26]
  }
  const boxes: ModelBox[] = []
  for (const layer of ['base', 'overlay'] as Layer[]) {
    for (const part of PART_IDS) {
      const [x, y] = place[part]
      boxes.push({
        ...partBox(part, layer, slim),
        x,
        y,
        z: 0,
        inflate: layer === 'overlay' ? (part === 'head' ? 0.5 : 0.25) : 0
      })
    }
  }
  return boxes
}

/** The player's right side faces the viewer's left, so `right` sits on −X. */
function faceTransform(face: FaceName, w: number, h: number, d: number): string {
  const centre = 'translate(-50%, -50%)'
  switch (face) {
    case 'front':
      return `${centre} translateZ(${d / 2}px)`
    case 'back':
      return `${centre} rotateY(180deg) translateZ(${d / 2}px)`
    case 'right':
      return `${centre} rotateY(-90deg) translateZ(${w / 2}px)`
    case 'left':
      return `${centre} rotateY(90deg) translateZ(${w / 2}px)`
    case 'top':
      return `${centre} rotateX(90deg) translateZ(${h / 2}px)`
    case 'bottom':
      return `${centre} rotateX(-90deg) translateZ(${h / 2}px)`
  }
}

function faceSize(face: FaceName, w: number, h: number, d: number): [number, number] {
  if (face === 'front' || face === 'back') return [w, h]
  if (face === 'right' || face === 'left') return [d, h]
  return [w, d]
}

function Stage3D({
  texture,
  slim,
  scale,
  rotation,
  setRotation,
  setScale,
  tool,
  hidden,
  target,
  ready,
  onBegin,
  onExtend,
  children
}: {
  texture: Texture | null
  slim: boolean
  scale: number
  rotation: { x: number; y: number }
  setRotation: (update: (current: { x: number; y: number }) => { x: number; y: number }) => void
  setScale: (update: (current: number) => number) => void
  tool: Tool
  hidden: Set<string>
  target: Target
  ready: boolean
  onBegin: (x: number, y: number, face: string) => void
  onExtend: (x: number, y: number, face: string) => void
  children: React.ReactNode
}): JSX.Element {
  const rotating = useRef<{ x: number; y: number } | null>(null)
  const painting = useRef(false)

  useEffect(() => {
    const move = (event: PointerEvent): void => {
      if (!rotating.current) return
      const dx = event.clientX - rotating.current.x
      const dy = event.clientY - rotating.current.y
      rotating.current = { x: event.clientX, y: event.clientY }
      setRotation((current) => ({ x: Math.max(-80, Math.min(80, current.x - dy * 0.4)), y: current.y + dx * 0.5 }))
    }
    const up = (): void => {
      rotating.current = null
      painting.current = false
    }
    window.addEventListener('pointermove', move)
    window.addEventListener('pointerup', up)
    return () => {
      window.removeEventListener('pointermove', move)
      window.removeEventListener('pointerup', up)
    }
  }, [setRotation])

  /** The texel under the pointer, from the face's own (untransformed) coordinates. */
  const texelOf = (event: ReactPointerEvent<HTMLDivElement>): { x: number; y: number; face: string } | null => {
    const element = event.currentTarget
    const u = Number(element.dataset.u)
    const v = Number(element.dataset.v)
    const w = Number(element.dataset.w)
    const h = Number(element.dataset.h)
    const localX = event.nativeEvent.offsetX / element.offsetWidth
    const localY = event.nativeEvent.offsetY / element.offsetHeight
    if (!(localX >= 0 && localX <= 1 && localY >= 0 && localY <= 1)) return null
    return {
      x: u + Math.min(w - 1, Math.floor(localX * w)),
      y: v + Math.min(h - 1, Math.floor(localY * h)),
      face: element.dataset.key ?? ''
    }
  }

  const paints = tool !== 'rotate'

  return (
    <div
      className="skin-editor__stage"
      style={{ perspective: '1100px', cursor: paints ? 'crosshair' : 'grab' }}
      onContextMenu={(event) => event.preventDefault()}
      onWheel={(event) => setScale((value) => Math.max(5, Math.min(20, value + (event.deltaY < 0 ? 1 : -1))))}
      onPointerDown={(event) => {
        // Faces handle their own left clicks; everything else turns the model.
        if (event.defaultPrevented) return
        rotating.current = { x: event.clientX, y: event.clientY }
      }}
    >
      {children}
      {!ready || !texture ? (
        <div className="spinner" />
      ) : (
        <div
          className="skin-model"
          style={{ width: 0, height: 32 * scale, transform: `rotateX(${rotation.x}deg) rotateY(${rotation.y}deg)` }}
        >
          {modelBoxes(slim).map((box) => {
            if (hidden.has(key(box.layer, box.part))) return null
            const passive = target !== 'both' && target !== box.layer
            const w = (box.width + box.inflate * 2) * scale
            const h = (box.height + box.inflate * 2) * scale
            const d = (box.depth + box.inflate * 2) * scale
            return (
              <div
                key={key(box.layer, box.part)}
                className={box.layer === 'overlay' ? 'skin-part skin-part--overlay' : 'skin-part'}
                style={{
                  width: 0,
                  height: 0,
                  left: '50%',
                  top: 0,
                  transform: `translate3d(${box.x * scale}px, ${box.y * scale}px, ${box.z * scale}px)`,
                  opacity: passive ? 0.35 : 1,
                  pointerEvents: passive ? 'none' : undefined
                }}
              >
                {FACES.map((face) => {
                  const rect = faceRect(box, face)
                  const [faceW, faceH] = faceSize(face, w, h, d)
                  const pixelU = faceW / rect.w
                  const pixelV = faceH / rect.h
                  const style: CSSProperties = {
                    width: faceW,
                    height: faceH,
                    transform: faceTransform(face, w, h, d),
                    backgroundImage: `url(${texture.dataUrl})`,
                    backgroundSize: `${SKIN_SIZE * pixelU}px ${SKIN_SIZE * pixelV}px`,
                    backgroundPosition: `${-rect.u * pixelU}px ${-rect.v * pixelV}px`
                  }
                  return (
                    <div
                      key={face}
                      className="skin-face"
                      style={style}
                      data-u={rect.u}
                      data-v={rect.v}
                      data-w={rect.w}
                      data-h={rect.h}
                      data-key={`${box.layer}:${box.part}:${face}`}
                      onPointerDown={(event) => {
                        if (!paints || event.button !== 0) return
                        event.preventDefault()
                        const texel = texelOf(event)
                        if (!texel) return
                        painting.current = true
                        onBegin(texel.x, texel.y, texel.face)
                      }}
                      onPointerMove={(event) => {
                        if (!painting.current || !(event.buttons & 1)) return
                        const texel = texelOf(event)
                        if (texel) onExtend(texel.x, texel.y, texel.face)
                      }}
                    />
                  )
                })}
              </div>
            )
          })}
        </div>
      )}
      <div className="skin-editor__hint faint">
        {paints ? t('Sol tık: boya · sağ tık ya da boşluğu sürükle: döndür · tekerlek: yakınlaştır') : t('Sürükleyerek döndürün')}
      </div>
    </div>
  )
}

// ---------------------------------------------------- part visibility

/** A flat front view of one layer; clicking a part hides or shows it. */
function LayerFigure({
  title,
  layer,
  texture,
  slim,
  hidden,
  onToggle,
  onToggleAll
}: {
  title: string
  layer: Layer
  texture: Texture | null
  slim: boolean
  hidden: Set<string>
  onToggle: (layer: Layer, part: PartId) => void
  onToggleAll: () => void
}): JSX.Element {
  const pixel = 4
  const arm = slim ? 3 : 4
  const width = (arm * 2 + 8) * pixel
  const place: Record<PartId, [number, number]> = {
    head: [arm + 0, 0],
    body: [arm, 8],
    rightArm: [0, 8],
    leftArm: [arm + 8, 8],
    rightLeg: [arm, 20],
    leftLeg: [arm + 4, 20]
  }
  const allHidden = PART_IDS.every((part) => hidden.has(key(layer, part)))

  return (
    <div className="layer-figure">
      <button className="layer-figure__title" onClick={onToggleAll} title={t('Tüm katmanı gizle / göster')}>
        {title}
        <span aria-hidden="true">{allHidden ? '○' : '●'}</span>
      </button>
      <div className="layer-figure__body" style={{ width, height: 32 * pixel }}>
        {PART_IDS.map((part) => {
          const box = partBox(part, layer, slim)
          const rect = faceRect(box, 'front')
          const [x, y] = place[part]
          const off = hidden.has(key(layer, part))
          return (
            <button
              key={part}
              className="layer-figure__part"
              aria-pressed={!off}
              aria-label={`${title}: ${t(PART_LABEL[part])}`}
              title={`${t(PART_LABEL[part])} — ${off ? t('gizli') : t('görünür')}`}
              onClick={() => onToggle(layer, part)}
              style={{
                left: x * pixel,
                top: y * pixel,
                width: rect.w * pixel,
                height: rect.h * pixel,
                backgroundImage: texture ? `url(${texture.dataUrl})` : undefined,
                backgroundSize: `${SKIN_SIZE * pixel}px ${SKIN_SIZE * pixel}px`,
                backgroundPosition: `${-rect.u * pixel}px ${-rect.v * pixel}px`,
                opacity: off ? 0.22 : 1
              }}
            />
          )
        })}
      </div>
    </div>
  )
}

// ------------------------------------------------------------ flat sheet

function FlatCanvas({
  pixels,
  revision,
  slim,
  hidden,
  target,
  grid,
  tool,
  onBegin,
  onExtend,
  onHover
}: {
  pixels: React.MutableRefObject<Uint8ClampedArray>
  revision: number
  slim: boolean
  hidden: Set<string>
  target: Target
  grid: boolean
  tool: Tool
  onBegin: (x: number, y: number, face: string) => void
  onExtend: (x: number, y: number, face: string) => void
  onHover: (texel: { x: number; y: number } | null) => void
}): JSX.Element {
  const canvas = useRef<HTMLCanvasElement>(null)
  const painting = useRef(false)
  const cell = 6
  const size = SKIN_SIZE * cell

  const regions = useMemo(
    () =>
      (['base', 'overlay'] as Layer[]).flatMap((layer) =>
        PART_IDS.map((part) => ({ layer, part, box: partBox(part, layer, slim) }))
      ),
    [slim]
  )

  useEffect(() => {
    const context = canvas.current?.getContext('2d')
    if (!context) return
    context.clearRect(0, 0, size, size)

    // Checkerboard so transparent texels read as transparent.
    for (let y = 0; y < SKIN_SIZE; y++) {
      for (let x = 0; x < SKIN_SIZE; x++) {
        context.fillStyle = (x + y) % 2 === 0 ? 'rgba(128,128,128,0.16)' : 'rgba(128,128,128,0.06)'
        context.fillRect(x * cell, y * cell, cell, cell)
      }
    }

    const data = pixels.current
    for (let y = 0; y < SKIN_SIZE; y++) {
      for (let x = 0; x < SKIN_SIZE; x++) {
        const i = (y * SKIN_SIZE + x) * 4
        if (data[i + 3] === 0) continue
        context.fillStyle = `rgba(${data[i]},${data[i + 1]},${data[i + 2]},${data[i + 3] / 255})`
        context.fillRect(x * cell, y * cell, cell, cell)
      }
    }

    // Unused texels and locked parts are dimmed.
    const used = new Uint8Array(SKIN_SIZE * SKIN_SIZE)
    for (const { layer, part, box } of regions) {
      const locked = hidden.has(key(layer, part)) || (target !== 'both' && target !== layer)
      for (const face of FACES) {
        const rect = faceRect(box, face)
        for (let y = rect.v; y < rect.v + rect.h; y++) {
          for (let x = rect.u; x < rect.u + rect.w; x++) used[y * SKIN_SIZE + x] = locked ? 2 : 1
        }
      }
    }
    context.fillStyle = 'rgba(0,0,0,0.55)'
    for (let index = 0; index < used.length; index++) {
      if (used[index] === 1) continue
      context.fillRect((index % SKIN_SIZE) * cell, Math.floor(index / SKIN_SIZE) * cell, cell, cell)
    }

    if (grid) {
      context.strokeStyle = 'rgba(255,255,255,0.07)'
      context.lineWidth = 1
      context.beginPath()
      for (let i = 0; i <= SKIN_SIZE; i++) {
        context.moveTo(i * cell + 0.5, 0)
        context.lineTo(i * cell + 0.5, size)
        context.moveTo(0, i * cell + 0.5)
        context.lineTo(size, i * cell + 0.5)
      }
      context.stroke()
    }

    // Face outlines, so the unwrap is readable.
    context.strokeStyle = 'rgba(20,184,184,0.55)'
    for (const { box } of regions) {
      for (const face of FACES) {
        const rect = faceRect(box, face)
        context.strokeRect(rect.u * cell + 0.5, rect.v * cell + 0.5, rect.w * cell - 1, rect.h * cell - 1)
      }
    }
  }, [revision, regions, hidden, target, grid, pixels, size])

  const texelAt = (event: React.PointerEvent<HTMLCanvasElement>): { x: number; y: number } | null => {
    const bounds = event.currentTarget.getBoundingClientRect()
    const x = Math.floor(((event.clientX - bounds.left) / bounds.width) * SKIN_SIZE)
    const y = Math.floor(((event.clientY - bounds.top) / bounds.height) * SKIN_SIZE)
    if (x < 0 || y < 0 || x >= SKIN_SIZE || y >= SKIN_SIZE) return null
    return { x, y }
  }

  return (
    <canvas
      ref={canvas}
      className="skin-editor__flat"
      width={size}
      height={size}
      style={{ cursor: tool === 'rotate' ? 'not-allowed' : 'crosshair' }}
      onPointerDown={(event) => {
        if (event.button !== 0 || tool === 'rotate') return
        const texel = texelAt(event)
        if (!texel) return
        event.currentTarget.setPointerCapture(event.pointerId)
        painting.current = true
        onBegin(texel.x, texel.y, 'flat')
      }}
      onPointerMove={(event) => {
        const texel = texelAt(event)
        onHover(texel)
        if (painting.current && texel && event.buttons & 1) onExtend(texel.x, texel.y, 'flat')
      }}
      onPointerUp={() => {
        painting.current = false
      }}
      onPointerLeave={() => onHover(null)}
    />
  )
}
