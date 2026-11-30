import { useState } from 'react'
import { Icon } from '../components/Icon'
import { Confirm, Modal } from '../components/Modal'
import { OfflineAccountDialog } from '../components/OfflineAccountDialog'
import { SkinHead } from '../components/SkinViewer'
import { api } from '../lib/api'
import { formatRelative } from '../lib/format'
import { useApp } from '../state/AppContext'
import { t } from '../../shared/i18n'

export function Accounts(): JSX.Element {
  const { accounts, activeAccount, refreshAccounts, signIn, signingIn, authError, notify } = useApp()
  const [pendingRemove, setPendingRemove] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<string | null>(null)
  const [adding, setAdding] = useState<'choose' | 'offline' | null>(null)

  const removing = accounts.find((account) => account.id === pendingRemove)

  return (
    <div className="page">
      <header className="page__header">
        <div>
          <h1 className="page__title">{t('Hesaplar')}</h1>
          <p className="page__subtitle">
            {t('Microsoft veya çevrimdışı hesaplar ekleyip aralarında geçiş yapabilirsiniz')}
          </p>
        </div>
        <div className="topbar__spacer" />
        <button className="btn btn--primary" onClick={() => setAdding('choose')} disabled={signingIn}>
          {signingIn ? <div className="spinner" /> : <Icon name="plus" size={17} />}
          {t('Hesap ekle')}
        </button>
      </header>

      {authError && <div className="gate__error" style={{ marginBottom: 18 }}>{authError}</div>}

      <div className="list" style={{ maxWidth: 760 }}>
        {accounts.map((account) => {
          const active = account.id === activeAccount?.id
          return (
            <div key={account.id} className="list__row">
              <SkinHead skinUrl={account.skinUrl} size={38} name={account.name} />

              <div className="list__main">
                <div className="list__title">
                  {account.name}
                  {active && (
                    <span className="badge badge--accent" style={{ marginLeft: 8 }}>
                      {t('etkin')}
                    </span>
                  )}
                  {account.offline && (
                    <span className="badge" style={{ marginLeft: 8 }}>
                      {t('çevrimdışı')}
                    </span>
                  )}
                  {account.expired && !account.offline && (
                    <span className="badge badge--warning" style={{ marginLeft: 8 }}>
                      {t('oturum yenilenmeli')}
                    </span>
                  )}
                </div>
                <div className="list__sub">{t('Eklenme {when}', { when: formatRelative(account.addedAt) })}</div>
              </div>

              {!active && (
                <button
                  className="btn btn--sm"
                  onClick={async () => {
                    await api.auth.setActive(account.id)
                    await refreshAccounts()
                  }}
                >
                  {t('Etkinleştir')}
                </button>
              )}

              {!account.offline && (
              <button
                className="btn btn--sm"
                disabled={busyId === account.id}
                onClick={async () => {
                  setBusyId(account.id)
                  try {
                    await api.auth.refresh(account.id)
                    await refreshAccounts()
                    notify(t('Oturum yenilendi.'))
                  } catch (error) {
                    notify(error, 'error')
                  } finally {
                    setBusyId(null)
                  }
                }}
              >
                {busyId === account.id ? <div className="spinner" /> : <Icon name="refresh" size={14} />}
                {t('Yenile')}
              </button>
              )}

              <button
                className="btn btn--ghost btn--icon"
                aria-label={t('Hesabı kaldır')}
                onClick={() => setPendingRemove(account.id)}
              >
                <Icon name="trash" size={16} />
              </button>
            </div>
          )
        })}
      </div>

      {adding === 'choose' && (
        <Modal title={t('Hesap ekle')} onClose={() => setAdding(null)}>
          <div className="list">
            <button
              className="list__row"
              style={{ textAlign: 'left', cursor: 'pointer' }}
              onClick={() => {
                setAdding(null)
                void signIn()
              }}
            >
              <Icon name="globe" size={22} />
              <div className="list__main">
                <div className="list__title">{t('Microsoft hesabı')}</div>
                <div className="list__sub">{t('Minecraft: Java Edition sahibi olduğunuz hesapla oturum açın')}</div>
              </div>
            </button>
            <button
              className="list__row"
              style={{ textAlign: 'left', cursor: 'pointer' }}
              onClick={() => setAdding('offline')}
            >
              <Icon name="user" size={22} />
              <div className="list__main">
                <div className="list__title">{t('Çevrimdışı hesap')}</div>
                <div className="list__sub">{t('Oturum açmadan, istediğiniz kullanıcı adıyla oynayın')}</div>
              </div>
            </button>
          </div>
        </Modal>
      )}

      {adding === 'offline' && <OfflineAccountDialog onClose={() => setAdding(null)} />}

      {removing && (
        <Confirm
          title={t('Hesabı kaldır')}
          danger
          confirmLabel={t('Kaldır')}
          message={
            t('{name} hesabının oturumu bu cihazdan silinecek. Profilleriniz ve dosyalarınız etkilenmez.', {
              name: removing.name
            })
          }
          onConfirm={async () => {
            await api.auth.remove(removing.id)
            await refreshAccounts()
          }}
          onClose={() => setPendingRemove(null)}
        />
      )}
    </div>
  )
}
