import { useState } from 'react'
import { useApp } from '../state/AppContext'
import { OfflineAccountDialog } from './OfflineAccountDialog'
import { t } from '../../shared/i18n'

/**
 * Nothing else in the launcher renders until an account exists: either a
 * Microsoft account with a Minecraft entitlement, or an offline one that only
 * carries a player name.
 */
export function LoginGate(): JSX.Element {
  const { signIn, signingIn, authError } = useApp()
  const [offline, setOffline] = useState(false)

  return (
    <div className="gate">
      <div className="gate__panel">
        <div className="gate__mark">PK</div>

        <div>
          <h1 className="gate__title">PisanKus Client</h1>
          <p className="gate__text">
            {t('Devam etmek için Minecraft: Java Edition sahibi olduğunuz Microsoft hesabıyla oturum açın.')}
          </p>
        </div>

        {authError && <div className="gate__error">{authError}</div>}

        <button className="btn btn--microsoft" onClick={() => void signIn()} disabled={signingIn}>
          {signingIn ? (
            <>
              <div className="spinner" />
              {t('Oturum açılıyor…')}
            </>
          ) : (
            <>
              <span className="ms-logo" aria-hidden="true">
                <i />
                <i />
                <i />
                <i />
              </span>
              {t('Microsoft ile oturum aç')}
            </>
          )}
        </button>

        <button className="btn" onClick={() => setOffline(true)} disabled={signingIn}>
          {t('Çevrimdışı hesapla devam et')}
        </button>

        <p className="faint">
          {t('Oturum bilgileriniz yalnızca cihazınızda saklanır. PisanKus Client hiçbir veriyi kendi sunucularına göndermez.')}
        </p>
      </div>
      {offline && <OfflineAccountDialog onClose={() => setOffline(false)} />}
    </div>
  )
}
