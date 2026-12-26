import { useState } from 'react'
import type { Profile } from '../../shared/types'
import { pendingPackUpdate } from '../../shared/packUpdate'
import { api } from '../lib/api'
import { Icon } from './Icon'
import { useApp } from '../state/AppContext'
import { t } from '../../shared/i18n'

/**
 * Says that the pack a profile was made with has an update, and installs it.
 *
 * Draws nothing when there is none, so it can sit wherever a profile is shown.
 */
export function PackUpdateNotice({ profile, named }: { profile: Profile; named?: boolean }): JSX.Element | null {
  const { gameStates, tasks, notify, refreshProfiles } = useApp()
  const [asked, setAsked] = useState(false)
  const update = pendingPackUpdate(profile)

  // The task is what survives leaving the page and coming back; the click is
  // what covers the moment before the first progress arrives.
  const task = tasks.find((entry) => entry.id === `pack-${profile.id}` && entry.state === 'running')
  const busy = asked || Boolean(task)
  if (!update && !busy) return null

  const playing = ['preparing', 'running'].includes(gameStates[profile.id] ?? '')
  const names = update ? [...update.added, ...update.updated].map((change) => change.name) : []

  const install = async (): Promise<void> => {
    setAsked(true)
    try {
      await api.content.updatePack(profile.id)
      notify(t('{name} güncel.', { name: profile.name }))
    } catch (error) {
      notify(error, 'error')
    } finally {
      await refreshProfiles()
      setAsked(false)
    }
  }

  return (
    <div className="pack-update" role="status">
      <Icon name="refresh" size={18} />
      <div className="pack-update__text">
        <div className="pack-update__title">
          {t('Mod paketinize güncelleme geldi')}
          {named && ` — ${profile.name}`}
        </div>
        {busy ? (
          <div className="faint">{task?.detail ?? t('Paket hazırlanıyor…')}</div>
        ) : (
          update && (
            <>
              <div className="faint" title={names.join(', ')}>
                {[
                  update.added.length > 0 && t('{count} yeni mod', { count: update.added.length }),
                  update.updated.length > 0 && t('{count} mod yenilenecek', { count: update.updated.length }),
                  update.removed.length > 0 && t('{count} mod çıkarılacak', { count: update.removed.length })
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </div>
              <div className="faint">
                {t('Dünyalarınız ve ayarlarınız durur; kapattığınız modlar kapalı kalır.')}
              </div>
            </>
          )
        )}
      </div>
      <button
        className="btn btn--primary"
        disabled={busy || playing}
        title={playing ? t('Önce oyunu kapatın.') : undefined}
        onClick={() => void install()}
      >
        {busy ? <div className="spinner" /> : <Icon name="download" size={16} />}
        {busy ? t('Güncelleniyor…') : t('Tıkla ve güncelle')}
      </button>
    </div>
  )
}
