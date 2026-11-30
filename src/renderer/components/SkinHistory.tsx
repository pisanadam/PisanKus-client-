import { useEffect, useState, type CSSProperties } from 'react'
import type { Texture } from '../../preload'
import type { SkinHistoryEntry } from '../../shared/types'
import { api } from '../lib/api'
import { formatRelative } from '../lib/format'
import { Icon } from './Icon'
import { Confirm } from './Modal'
import { t } from '../../shared/i18n'

const SOURCE_LABEL: Record<SkinHistoryEntry['source'], string> = {
  file: 'Dosyadan',
  url: 'Bağlantıdan',
  library: 'Kitaplıktan',
  editor: 'Editörden',
  history: 'Geçmişten',
  reset: 'Varsayılan'
}

/**
 * Every skin the launcher has put on an account, newest first. Each one is a
 * copy downloaded from Mojang right after the change, so it is exactly what the
 * game showed, even after the account has moved on.
 */
export function SkinHistory({
  busy,
  canApply,
  refreshKey,
  onApply,
  onEdit,
  onSaved,
  notify
}: {
  busy: boolean
  canApply: boolean
  /** Bumped by the page after every skin change. */
  refreshKey: number
  onApply: (id: string) => void
  onEdit: (texture: Texture, entry: SkinHistoryEntry) => void
  /** Called after an entry was copied into the library. */
  onSaved: () => void
  notify: (message: unknown, kind?: 'info' | 'error') => void
}): JSX.Element {
  const [entries, setEntries] = useState<SkinHistoryEntry[]>([])
  const [confirmClear, setConfirmClear] = useState(false)
  const [working, setWorking] = useState(false)

  useEffect(() => {
    void api.skins.history().then(setEntries).catch(() => undefined)
  }, [refreshKey])

  const guard = async (action: () => Promise<void>): Promise<void> => {
    setWorking(true)
    try {
      await action()
    } catch (error) {
      notify(error, 'error')
    } finally {
      setWorking(false)
    }
  }

  return (
    <div className="settings-group">
      <div className="row row--between">
        <span className="section-title" style={{ margin: 0 }}>
          {t('Skin geçmişi')}
        </span>
        <span className="faint">{entries.length > 0 ? t('{count} kayıt', { count: entries.length }) : ''}</span>
      </div>

      {entries.length === 0 ? (
        <p className="faint">{t('Henüz skin değiştirmediniz. Uyguladığınız her skin burada saklanır.')}</p>
      ) : (
        <div className="skin-shelf">
          {entries.map((entry) => (
            <HistoryCard
              key={entry.id}
              entry={entry}
              busy={busy || working}
              canApply={canApply}
              onApply={() => onApply(entry.id)}
              onEdit={(texture) => onEdit(texture, entry)}
              onExport={() =>
                void guard(async () => {
                  if (await api.skins.exportHistory(entry.id)) notify(t('Skin indirildi.'))
                })
              }
              onSave={() =>
                void guard(async () => {
                  await api.skins.saveHistory(entry.id, `${entry.accountName} · ${new Date(entry.appliedAt).toLocaleDateString()}`)
                  notify(t('Skin kitaplığa kaydedildi.'))
                  onSaved()
                })
              }
              onRemove={() => void guard(async () => setEntries(await api.skins.removeHistory(entry.id)))}
            />
          ))}
        </div>
      )}

      <button
        className="btn btn--ghost btn--danger-text"
        disabled={entries.length === 0 || working}
        onClick={() => setConfirmClear(true)}
      >
        <Icon name="trash" size={15} />
        {t('Skin geçmişini sıfırla')}
      </button>

      {confirmClear && (
        <Confirm
          title={t('Skin geçmişini sıfırla')}
          danger
          confirmLabel={t('Sıfırla')}
          message={t('Geçmişteki {count} skin kalıcı olarak silinecek. Hesabınızdaki skin ve kitaplığınız etkilenmez.', {
            count: entries.length
          })}
          onConfirm={() =>
            void guard(async () => {
              setEntries(await api.skins.clearHistory())
              notify(t('Skin geçmişi sıfırlandı.'))
            })
          }
          onClose={() => setConfirmClear(false)}
        />
      )}
    </div>
  )
}

function HistoryCard({
  entry,
  busy,
  canApply,
  onApply,
  onEdit,
  onExport,
  onSave,
  onRemove
}: {
  entry: SkinHistoryEntry
  busy: boolean
  canApply: boolean
  onApply: () => void
  onEdit: (texture: Texture) => void
  onExport: () => void
  onSave: () => void
  onRemove: () => void
}): JSX.Element {
  const [texture, setTexture] = useState<Texture | null>(null)

  useEffect(() => {
    void api.skins.historyTexture(entry.id).then(setTexture).catch(() => undefined)
  }, [entry.id])

  return (
    <div className="skin-shelf__item">
      <button
        className="skin-shelf__art"
        style={texture ? headStyle(texture) : undefined}
        disabled={busy || !canApply}
        title={canApply ? t('Bu skine geri dön') : undefined}
        onClick={onApply}
      >
        {!texture && <div className="spinner" />}
        <span className="skin-shelf__apply">
          <Icon name="refresh" size={16} />
        </span>
      </button>

      <span className="skin-shelf__meta" title={new Date(entry.appliedAt).toLocaleString()}>
        {formatRelative(entry.appliedAt)}
        <br />
        {entry.accountName} · {t(SOURCE_LABEL[entry.source])}
      </span>

      <div className="skin-shelf__actions">
        <button
          className="skin-shelf__action"
          title={t('Editörde düzenle')}
          aria-label={t('Editörde düzenle')}
          disabled={busy || !texture}
          onClick={() => texture && onEdit(texture)}
        >
          <Icon name="edit" size={12} />
        </button>
        <button
          className="skin-shelf__action"
          title={t('Kitaplığa kaydet')}
          aria-label={t('Kitaplığa kaydet')}
          disabled={busy}
          onClick={onSave}
        >
          <Icon name="plus" size={12} />
        </button>
        <button
          className="skin-shelf__action"
          title={t('PNG olarak indir')}
          aria-label={t('PNG olarak indir')}
          disabled={busy}
          onClick={onExport}
        >
          <Icon name="download" size={12} />
        </button>
        <button
          className="skin-shelf__action skin-shelf__action--danger"
          title={t('Geçmişten sil')}
          aria-label={t('Geçmişten sil')}
          disabled={busy}
          onClick={onRemove}
        >
          <Icon name="trash" size={12} />
        </button>
      </div>
    </div>
  )
}

/** The face with its hat layer, the same cut the library uses. */
function headStyle(texture: Texture): CSSProperties {
  const pixel = 56 / 8
  return {
    backgroundImage: `url(${texture.dataUrl}), url(${texture.dataUrl})`,
    backgroundSize: `${texture.width * pixel}px ${texture.height * pixel}px`,
    backgroundPosition: `${-40 * pixel}px ${-8 * pixel}px, ${-8 * pixel}px ${-8 * pixel}px`,
    imageRendering: 'pixelated'
  }
}
