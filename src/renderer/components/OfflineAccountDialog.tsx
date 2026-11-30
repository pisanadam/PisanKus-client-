import { useState } from 'react'
import { Modal } from './Modal'
import { api } from '../lib/api'
import { errorMessage } from '../lib/format'
import { useApp } from '../state/AppContext'
import { t } from '../../shared/i18n'

const NAME = /^[A-Za-z0-9_]{3,16}$/

/** Asks for a player name and adds an account that launches without signing in. */
export function OfflineAccountDialog({ onClose }: { onClose: () => void }): JSX.Element {
  const { refreshAccounts, notify } = useApp()
  const [name, setName] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const valid = NAME.test(name.trim())

  const submit = async (): Promise<void> => {
    if (!valid || busy) return
    setBusy(true)
    setError(null)
    try {
      const account = await api.auth.addOffline(name.trim())
      await refreshAccounts()
      notify(t('{name} çevrimdışı hesabı eklendi.', { name: account.name }))
      onClose()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={t('Çevrimdışı hesap ekle')}
      onClose={onClose}
      footer={
        <>
          <button className="btn" onClick={onClose}>
            {t('Vazgeç')}
          </button>
          <button className="btn btn--primary" disabled={!valid || busy} onClick={() => void submit()}>
            {busy && <div className="spinner" />}
            {t('Ekle')}
          </button>
        </>
      }
    >
      <form
        className="field"
        onSubmit={(event) => {
          event.preventDefault()
          void submit()
        }}
      >
        <label className="field__label" htmlFor="offline-name">
          {t('Kullanıcı adı')}
        </label>
        <input
          id="offline-name"
          className="input"
          autoFocus
          maxLength={16}
          spellCheck={false}
          autoComplete="off"
          placeholder="Steve"
          value={name}
          onChange={(event) => setName(event.target.value)}
        />
        <div className="faint" style={{ marginTop: 8 }}>
          {t('3–16 karakter; yalnızca harf, rakam ve alt çizgi.')}
        </div>
      </form>
      <p className="muted" style={{ marginTop: 14 }}>
        {t('Çevrimdışı hesapla tek oyunculu dünyalarda ve çevrimdışı moddaki (online-mode=false) sunucularda oynayabilirsiniz. Microsoft doğrulaması isteyen sunuculara girilemez ve skin değiştirilemez.')}
      </p>
      {error && <div className="gate__error" style={{ marginTop: 12 }}>{error}</div>}
    </Modal>
  )
}
