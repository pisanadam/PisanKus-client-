import { useEffect, useMemo, useState } from 'react'
import { ProfileIcon } from './components/ProfileIcon'
import { Icon, type IconName } from './components/Icon'
import { LoginGate } from './components/LoginGate'
import { SkinHead } from './components/SkinViewer'
import { TaskTray } from './components/TaskTray'
import { UpdateBanner } from './components/UpdateBanner'
import { Welcome } from './components/Welcome'
import { Accounts } from './pages/Accounts'
import { Discover } from './pages/Discover'
import { Library } from './pages/Library'
import { Screenshots } from './pages/Screenshots'
import { Stats } from './pages/Stats'
import { ProfileDetail } from './pages/ProfileDetail'
import { Settings } from './pages/Settings'
import { Skins } from './pages/Skins'
import { api } from './lib/api'
import { useApp } from './state/AppContext'
import { pendingPackUpdate } from '../shared/packUpdate'
import { t } from '../shared/i18n'
import type { ContentKind } from '../shared/types'

type Route =
  | { page: 'library' }
  | { page: 'discover'; profileId?: string; kind?: ContentKind }
  | { page: 'skins' }
  | { page: 'screenshots' }
  | { page: 'stats' }
  | { page: 'accounts' }
  | { page: 'settings' }
  | { page: 'profile'; profileId: string; tab?: 'logs'; tabRequestKey?: number }

const NAV: { page: Route['page']; label: string; icon: IconName }[] = [
  { page: 'library', label: 'Kitaplık', icon: 'grid' },
  { page: 'discover', label: 'Keşfet', icon: 'compass' },
  { page: 'skins', label: 'Skin', icon: 'sparkle' },
  { page: 'screenshots', label: 'Ekran görüntüleri', icon: 'image' },
  { page: 'stats', label: 'İstatistikler', icon: 'chart' },
  { page: 'accounts', label: 'Hesaplar', icon: 'user' },
  { page: 'settings', label: 'Ayarlar', icon: 'settings' }
]

export function App(): JSX.Element {
  const {
    ready,
    startupError,
    settings,
    saveSettings,
    accounts,
    activeAccount,
    profiles,
    gameStates,
    crashOpenRequest,
    clearCrashOpenRequest,
    refreshProfiles,
    launchRequest,
    clearLaunchRequest,
    notify
  } = useApp()
  const [route, setRoute] = useState<Route>({ page: 'library' })
  // Kept locally as well so the panel can animate out before the flag round-trips.
  const [welcomed, setWelcomed] = useState(false)

  useEffect(() => {
    if (!crashOpenRequest) return
    setRoute({
      page: 'profile',
      profileId: crashOpenRequest.profileId,
      tab: 'logs',
      tabRequestKey: crashOpenRequest.nonce
    })
    clearCrashOpenRequest()
  }, [crashOpenRequest, clearCrashOpenRequest])

  /**
   * A profile a desktop shortcut asked to start.
   *
   * The page is opened first and the game started after, so the download bar
   * and any failure land somewhere the player is already looking — a shortcut
   * that silently did nothing would be indistinguishable from a broken one.
   */
  useEffect(() => {
    if (!launchRequest) return
    const { profileId } = launchRequest
    clearLaunchRequest()
    setRoute({ page: 'profile', profileId })
    void api.game.launch(profileId).catch((error) => notify(error, 'error'))
  }, [launchRequest, clearLaunchRequest, notify])

  /**
   * The profiles the sidebar shows, newest-played first.
   *
   * The list is a shortlist, not the library, and it was in whatever order the
   * profiles happened to be stored in — so the profile someone plays every
   * evening could sit at the bottom, or past the cut and not appear at all.
   * `lastPlayed` is stamped when the game starts, so a running profile is
   * always at the top of this by definition.
   *
   * Above the early returns below, and not next to the sidebar that uses it: a
   * hook that only runs on some renders changes how many hooks the component
   * has, and React tears the whole tree down the render that happens on. That
   * is a launcher that opens to a black window.
   */
  const recent = useMemo(
    () =>
      [...profiles]
        .sort((left, right) => {
          // A pinned profile is one someone said they always want here, which
          // outranks how recently anything was played.
          if (Boolean(left.pinned) !== Boolean(right.pinned)) return left.pinned ? -1 : 1
          return (right.lastPlayed ?? right.createdAt) - (left.lastPlayed ?? left.createdAt)
        })
        .slice(0, 8),
    [profiles]
  )

  if (!ready) {
    return (
      <div className="gate">
        <div className="spinner" style={{ width: 26, height: 26 }} />
      </div>
    )
  }

  if (startupError || !settings) {
    return (
      <div className="gate">
        <div className="gate__panel">
          <div className="gate__mark">PK</div>
          <div>
            <h1 className="gate__title">{t('Başlatma tamamlanamadı')}</h1>
            <p className="gate__text">
              {t('Launcher verileri okunamadı. Uygulamayı yeniden başlatın; sorun sürerse aşağıdaki hatayı paylaşın.')}
            </p>
          </div>
          <div className="gate__error">{startupError ?? t('Ayarlar yüklenemedi.')}</div>
        </div>
      </div>
    )
  }

  // First launch after installation, before the sign-in gate.
  if (!settings.welcomeSeen && !welcomed) {
    return (
      <Welcome
        soundEnabled={settings.soundEffects}
        onDone={(patch) => {
          setWelcomed(true)
          void saveSettings({ ...patch, welcomeSeen: true })
        }}
      />
    )
  }

  // Microsoft authentication is a hard requirement — no account, no launcher.
  if (accounts.length === 0) return <LoginGate />

  const togglePin = async (profile: (typeof profiles)[number]): Promise<void> => {
    await api.profiles.update(profile.id, { pinned: !profile.pinned })
    await refreshProfiles()
  }

  const runningCount = Object.values(gameStates).filter((status) => status === 'running').length

  return (
    <div className="app">
      <aside className="sidebar">
        <UpdateBanner />

        <div className="brand">
          <div className="brand__mark">PK</div>
          <div>
            <div className="brand__name">PisanKus Client</div>
            <div className="brand__tag">Minecraft Launcher</div>
          </div>
        </div>

        {NAV.map((entry) => (
          <button
            key={entry.page}
            className="nav-item"
            aria-current={route.page === entry.page}
            onClick={() => setRoute({ page: entry.page } as Route)}
          >
            <Icon name={entry.icon} size={18} />
            {t(entry.label)}
            {entry.page === 'library' && profiles.length > 0 && (
              <span className="nav-item__badge">{profiles.length}</span>
            )}
          </button>
        ))}

        {profiles.length > 0 && (
          <>
            <div className="nav-section">{t('Profiller')}</div>
            {recent.map((profile) => {
              const running = gameStates[profile.id] === 'running' || gameStates[profile.id] === 'preparing'
              return (
                // The pin cannot live inside the row: the row is the button
                // that opens the profile, and a button inside a button is
                // neither valid markup nor separately clickable.
                <div className="nav-profile" key={profile.id}>
                  <button
                    className={running ? 'nav-item nav-item--running' : 'nav-item'}
                    aria-current={route.page === 'profile' && route.profileId === profile.id}
                    onClick={() => setRoute({ page: 'profile', profileId: profile.id })}
                  >
                    <ProfileIcon profile={profile} size={19} />
                    <span
                      style={{
                        overflow: 'hidden',
                        textOverflow: 'ellipsis',
                        whiteSpace: 'nowrap',
                        minWidth: 0,
                        flex: 1,
                        textAlign: 'left'
                      }}
                    >
                      {profile.name}
                    </span>
                    {profile.preparing ? (
                      <div className="spinner" style={{ width: 13, height: 13 }} />
                    ) : (
                      running && <span className="nav-item__dot" />
                    )}
                    {!running && pendingPackUpdate(profile) && (
                      <span className="nav-item__update" title={t('Mod paketinize güncelleme geldi')}>
                        <Icon name="refresh" size={13} />
                      </span>
                    )}
                  </button>
                  <button
                    className="nav-profile__pin"
                    aria-pressed={profile.pinned === true}
                    title={profile.pinned ? t('Sabitlemeyi kaldır') : t('Yukarıda sabitle')}
                    aria-label={profile.pinned ? t('Sabitlemeyi kaldır') : t('Yukarıda sabitle')}
                    onClick={() => void togglePin(profile)}
                  >
                    <Icon name="pin" size={13} />
                  </button>
                </div>
              )
            })}
          </>
        )}

        <div className="sidebar__spacer" />

        <button className="account-chip" onClick={() => setRoute({ page: 'accounts' })}>
          <SkinHead skinUrl={activeAccount?.skinUrl} size={26} name={activeAccount?.name} />
          <span style={{ flex: 1, textAlign: 'left', overflow: 'hidden', textOverflow: 'ellipsis' }}>
            {activeAccount?.name ?? 'Hesap'}
          </span>
          {runningCount > 0 && <span className="nav-item__dot" style={{ margin: 0 }} />}
        </button>
      </aside>

      <main className="main">
        {route.page === 'library' && (
          <Library onOpenProfile={(profileId) => setRoute({ page: 'profile', profileId })} />
        )}

        {/* A profileId on the route means the store was opened from inside that
            profile, so it is the fixed install target rather than a suggestion. */}
        {route.page === 'discover' && (
          <Discover lockedProfileId={route.profileId} initialKind={route.kind} />
        )}

        {route.page === 'profile' && (
          <ProfileDetail
            profileId={route.profileId}
            initialTab={route.tab}
            initialTabRequestKey={route.tabRequestKey}
            onBack={() => setRoute({ page: 'library' })}
            onBrowse={(profileId, kind) => setRoute({ page: 'discover', profileId, kind })}
          />
        )}

        {route.page === 'skins' && <Skins />}
        {route.page === 'screenshots' && <Screenshots />}
        {route.page === 'stats' && <Stats />}
        {route.page === 'accounts' && <Accounts />}
        {route.page === 'settings' && <Settings />}
      </main>

      <TaskTray />
    </div>
  )
}
