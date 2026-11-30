import { useCallback, useEffect, useState, type CSSProperties } from 'react'
import type { LocalSkin, SkinInfo, Texture } from '../../preload'
import { Icon } from '../components/Icon'
import { SkinEditor } from '../components/SkinEditor'
import { SkinHistory } from '../components/SkinHistory'
import { SkinLibrary } from '../components/SkinLibrary'
import { SkinViewer } from '../components/SkinViewer'
import { api } from '../lib/api'
import { useTexture } from '../lib/useTexture'
import { useApp } from '../state/AppContext'
import { t } from '../../shared/i18n'

/** A skin chosen but not yet sent to Mojang. */
type Pending =
  | { kind: 'file'; file: LocalSkin }
  | { kind: 'url'; url: string }

export function Skins(): JSX.Element {
  const { activeAccount, refreshAccounts, notify } = useApp()
  const [info, setInfo] = useState<SkinInfo | null>(null)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [variant, setVariant] = useState<'classic' | 'slim'>('classic')
  const [urlInput, setUrlInput] = useState('')
  const [pending, setPending] = useState<Pending | null>(null)
  const [editor, setEditor] = useState<{ texture?: Texture; slim: boolean; name?: string } | null>(null)
  /** Bumped whenever the library or the history may have changed elsewhere. */
  const [refreshKey, setRefreshKey] = useState(0)
  const bump = useCallback(() => setRefreshKey((value) => value + 1), [])

  const load = useCallback(async () => {
    if (!activeAccount || activeAccount.offline) return
    setLoading(true)
    try {
      const loaded = await api.skins.get(activeAccount.id)
      setInfo(loaded)
      setVariant(loaded.variant)
    } catch (error) {
      notify(error, 'error')
    } finally {
      setLoading(false)
    }
  }, [activeAccount, notify])

  useEffect(() => {
    void load()
  }, [load])

  /** Every mutation refreshes both the viewer and the cached account avatar. */
  const mutate = async (action: () => Promise<SkinInfo | null>): Promise<void> => {
    setBusy(true)
    try {
      const updated = await action()
      if (updated) {
        setInfo(updated)
        setVariant(updated.variant)
        setPending(null)
        bump()
        await refreshAccounts()
        notify(t('Skin güncellendi.'))
      }
    } catch (error) {
      notify(error, 'error')
    } finally {
      setBusy(false)
    }
  }

  if (!activeAccount) {
    return (
      <div className="page">
        <div className="empty">
          <div className="empty__title">{t('Hesap seçili değil')}</div>
        </div>
      </div>
    )
  }

  if (editor) {
    return (
      <div className="page">
        <SkinEditor
          initial={editor.texture}
          initialSlim={editor.slim}
          initialName={editor.name}
          onApplied={() => {
            bump()
            void load()
            void refreshAccounts()
          }}
          onSaved={bump}
          onClose={() => setEditor(null)}
        />
      </div>
    )
  }

  /** Opens the editor on the account's current skin, or a template without one. */
  const openEditor = async (): Promise<void> => {
    try {
      if (pending?.kind === 'file') {
        setEditor({ texture: pending.file.texture, slim: variant === 'slim', name: pending.file.name.replace(/\.png$/i, '') })
        return
      }
      const texture = info?.skinUrl ? await api.skins.texture(info.skinUrl) : undefined
      setEditor({ texture, slim: variant === 'slim', name: texture ? activeAccount.name : undefined })
    } catch (error) {
      notify(error, 'error')
      setEditor({ slim: variant === 'slim' })
    }
  }

  const editorButton = (
    <button className="btn btn--primary" onClick={() => void openEditor()}>
      <Icon name="edit" size={16} />
      {t('Skin editörü')}
    </button>
  )

  if (activeAccount.offline) {
    return (
      <div className="page">
        <header className="page__header">
          <div>
            <h1 className="page__title">{t('Skin')}</h1>
            <p className="page__subtitle">
              {t('Çevrimdışı hesaplarda skin değiştirilemez')} · {t('Skin ve pelerin yalnızca Microsoft hesaplarında kullanılabilir.')}
            </p>
          </div>
          <div className="topbar__spacer" />
          {editorButton}
        </header>
        <div className="stack" style={{ maxWidth: 760 }}>
          <p className="faint">
            {t('Editörde skin çizip kitaplığa kaydedebilir ya da PNG olarak indirebilirsiniz.')}
          </p>
          <SkinLibrary
            currentVariant={variant}
            busy={busy}
            notify={notify}
            canApply={false}
            refreshKey={refreshKey}
            onApply={() => undefined}
            onEdit={(texture, skin) => setEditor({ texture, slim: skin.variant === 'slim', name: skin.name })}
          />
        </div>
      </div>
    )
  }

  const activeCape = info?.capes.find((cape) => cape.active)

  const apply = (): void => {
    if (!pending) return
    void mutate(() =>
      pending.kind === 'file'
        ? api.skins.upload(activeAccount.id, pending.file.path, variant)
        : api.skins.setUrl(activeAccount.id, pending.url, variant)
    )
  }

  return (
    <div className="page">
      <header className="page__header">
        <div>
          <h1 className="page__title">{t('Skin')}</h1>
          <p className="page__subtitle">
            {t('{name} · seçtiğiniz skini önce burada görün, sonra uygulayın', { name: activeAccount.name })}
          </p>
        </div>
        <div className="topbar__spacer" />
        {editorButton}
      </header>

      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(300px, 1fr) minmax(320px, 420px)', gap: 22 }}>
        <div className="stack">
          <SkinViewer
            skinUrl={pending?.kind === 'url' ? undefined : info?.skinUrl}
            skinTexture={pending?.kind === 'file' ? pending.file.texture : undefined}
            capeUrl={activeCape?.url}
            slim={variant === 'slim'}
            scale={10}
            loading={loading}
          />
          {pending && (
            <div className="preview-bar">
              <Icon name="image" size={15} />
              <span className="preview-bar__text">
                {t('{source} · önizleme, henüz uygulanmadı', {
                  source: pending.kind === 'file' ? pending.file.name : t('Bağlantıdaki skin')
                })}
              </span>
              <button className="btn btn--sm btn--ghost" onClick={() => setPending(null)} disabled={busy}>
                {t('Vazgeç')}
              </button>
            </div>
          )}

          <SkinLibrary
            currentSkinUrl={info?.skinUrl}
            currentVariant={variant}
            busy={busy}
            notify={notify}
            refreshKey={refreshKey}
            onApply={(id) => void mutate(() => api.skins.applySaved(activeAccount.id, id))}
            onEdit={(texture, skin) => setEditor({ texture, slim: skin.variant === 'slim', name: skin.name })}
          />

          <SkinHistory
            busy={busy}
            canApply
            refreshKey={refreshKey}
            notify={notify}
            onSaved={bump}
            onApply={(id) => void mutate(() => api.skins.applyHistory(activeAccount.id, id))}
            onEdit={(texture, entry) =>
              setEditor({ texture, slim: entry.variant === 'slim', name: `${entry.accountName} skin` })
            }
          />
        </div>

        <div className="stack-lg">
          <div className="settings-group">
            <div className="section-title">Model</div>
            <div className="chips">
              <button
                className="chip"
                aria-pressed={variant === 'classic'}
                onClick={() => setVariant('classic')}
                disabled={busy}
              >
                {t('Klasik (geniş kol)')}
              </button>
              <button
                className="chip"
                aria-pressed={variant === 'slim'}
                onClick={() => setVariant('slim')}
                disabled={busy}
              >
                {t('İnce (Alex)')}
              </button>
            </div>
            <p className="faint">
              {t('Model seçimi skini uygularken gönderilir. Önizlemeyi sürükleyerek modeli döndürebilirsiniz.')}
            </p>
          </div>

          <div className="settings-group">
            <div className="section-title">{t('Skin değiştir')}</div>

            <button
              className="btn"
              disabled={busy}
              onClick={async () => {
                try {
                  const picked = await api.skins.pickFile()
                  if (picked) setPending({ kind: 'file', file: picked })
                } catch (error) {
                  notify(error, 'error')
                }
              }}
            >
              <Icon name="image" size={16} />
              {t('PNG dosyası seç')}
            </button>
            <p className="faint">{t('64×64 (veya eski biçim 64×32) boyutunda, en fazla 24 KB bir PNG seçin.')}</p>

            <div className="field">
              <label className="field__label" htmlFor="skin-url">
                {t('Bağlantıdan uygula')}
              </label>
              <div className="row">
                <input
                  id="skin-url"
                  className="input"
                  placeholder="https://…/skin.png"
                  value={urlInput}
                  onChange={(event) => setUrlInput(event.target.value)}
                />
                <button
                  className="btn"
                  disabled={busy || !/^https?:\/\//i.test(urlInput)}
                  onClick={() => {
                    setPending({ kind: 'url', url: urlInput.trim() })
                    setUrlInput('')
                  }}
                >
                  {t('Seç')}
                </button>
              </div>
              <p className="faint">
                {t('Bağlantıdaki skin önizlenemez; Mojang dosyayı kendisi indirir. Uygula’ya bastıktan sonra modelde görünür.')}
              </p>
            </div>

            {/* Always visible rather than appearing only once something is chosen:
                an action that materialises somewhere else on the page is an
                action nobody finds. */}
            <button
              className="btn btn--primary btn--block"
              disabled={busy || !pending}
              onClick={apply}
            >
              {busy ? <div className="spinner" /> : <Icon name="check" size={16} />}
              {t('Uygula')}
            </button>
            <p className="faint">
              {pending
                ? pending.kind === 'file'
                  ? t('Seçilen: {name} — modelde önizliyorsunuz.', { name: pending.file.name })
                  : t('Bağlantı seçildi. Uygula\u2019ya basınca Mojang dosyayı indirip uygulayacak.')
                  : t('Önce yukarıdan bir PNG dosyası ya da bağlantı seçin.')}
            </p>

            <button
              className="btn btn--ghost"
              disabled={busy}
              onClick={() => void mutate(() => api.skins.reset(activeAccount.id))}
            >
              <Icon name="refresh" size={16} />
              {t('Varsayılan skine dön')}
            </button>
          </div>

          <div className="settings-group">
            <div className="section-title">{t('Pelerinler')}</div>
            {loading ? (
              <div className="spinner" />
            ) : info && info.capes.length > 0 ? (
              <>
                <div className="capes">
                  <button
                    className="cape-card"
                    aria-pressed={!activeCape}
                    disabled={busy}
                    onClick={() => void mutate(() => api.skins.setCape(activeAccount.id, null))}
                  >
                    <span className="cape-card__art cape-card__art--none">
                      <Icon name="close" size={18} />
                    </span>
                    <span className="cape-card__name">{t('Pelerinsiz')}</span>
                  </button>

                  {info.capes.map((cape) => (
                    <CapeCard
                      key={cape.id}
                      alias={cape.alias}
                      url={cape.url}
                      active={cape.active}
                      disabled={busy}
                      onSelect={() => void mutate(() => api.skins.setCape(activeAccount.id, cape.id))}
                    />
                  ))}
                </div>
                <p className="faint">{t('Seçtiğiniz pelerin hem modelde hem oyunda anında görünür.')}</p>
              </>
            ) : (
              <p className="faint">{t('Bu hesaba tanımlı pelerin bulunmuyor.')}</p>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}

/**
 * One cape in the picker. The art is the cape's own front panel, cut out of the
 * texture the same way the model does it, so the card shows the actual design
 * rather than the raw unwrapped sheet.
 */
function CapeCard({
  alias,
  url,
  active,
  disabled,
  onSelect
}: {
  alias: string
  url: string
  active: boolean
  disabled: boolean
  onSelect: () => void
}): JSX.Element {
  const texture = useCapeTexture(url)

  return (
    <button className="cape-card" aria-pressed={active} disabled={disabled} onClick={onSelect}>
      <span className="cape-card__art" style={texture}>
        {!texture && <div className="spinner" />}
      </span>
      <span className="cape-card__name">{alias}</span>
      {active && <span className="cape-card__tick"><Icon name="check" size={13} /></span>}
    </button>
  )
}

/** Crops the 10×16 front panel out of a cape sheet, scaled to the card. */
function useCapeTexture(url: string): CSSProperties | undefined {
  const texture = useTexture(url)
  if (!texture) return undefined

  // The panel sits at (1,1) and the card is 10 cape-pixels wide.
  const pixel = CAPE_CARD_WIDTH / 10
  return {
    backgroundImage: `url(${texture.dataUrl})`,
    backgroundSize: `${texture.width * pixel}px ${texture.height * pixel}px`,
    backgroundPosition: `${-1 * pixel}px ${-1 * pixel}px`,
    imageRendering: 'pixelated'
  }
}

const CAPE_CARD_WIDTH = 50
