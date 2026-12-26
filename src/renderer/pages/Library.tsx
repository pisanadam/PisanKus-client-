import { useEffect, useMemo, useState } from 'react'
import type { LoaderId, Profile, VersionSummary } from '../../shared/types'
import type { MrPackFile } from '../../preload'
import { ProfileIcon } from '../components/ProfileIcon'
import { Icon } from '../components/Icon'
import { Modal } from '../components/Modal'
import { api } from '../lib/api'
import { formatPlaytime, formatRelative, loaderLabel } from '../lib/format'
import { useApp } from '../state/AppContext'
import { pendingPackUpdate } from '../../shared/packUpdate'
import { t } from '../../shared/i18n'

const LOADERS: LoaderId[] = ['vanilla', 'fabric', 'quilt', 'neoforge', 'forge', 'optifine']
const ICONS = ['🎮', '⛏️', '🌲', '🔥', '🧪', '🏰', '🚀', '🐉', '💎', '🌌', '🍄', '⚙️']

export function Library({ onOpenProfile }: { onOpenProfile: (id: string) => void }): JSX.Element {
  const { profiles, refreshProfiles, gameStates, notify } = useApp()
  const [creating, setCreating] = useState(false)
  const [query, setQuery] = useState('')
  const [busyId, setBusyId] = useState<string | null>(null)
  /** A picked .mrpack, waiting for the player to confirm what will be made. */
  const [pendingPack, setPendingPack] = useState<MrPackFile | null>(null)
  const [packName, setPackName] = useState('')

  const filtered = useMemo(() => {
    const needle = query.trim().toLocaleLowerCase('tr')
    const matching = needle
      ? profiles.filter(
          (profile) =>
            profile.name.toLocaleLowerCase('tr').includes(needle) || profile.gameVersion.includes(needle)
        )
      : profiles
    return [...matching].sort((a, b) => (b.lastPlayed ?? b.createdAt) - (a.lastPlayed ?? a.createdAt))
  }, [profiles, query])

  const launch = async (profile: Profile): Promise<void> => {
    setBusyId(profile.id)
    try {
      await api.game.launch(profile.id)
    } catch (error) {
      notify(error, 'error')
    } finally {
      setBusyId(null)
    }
  }

  const stop = async (profile: Profile): Promise<void> => {
    await api.game.kill(profile.id)
  }

  return (
    <div className="page">
      <header className="page__header">
        <div>
          <h1 className="page__title">{t('Kitaplık')}</h1>
          <p className="page__subtitle">
            {t('{count} profil · her biri kendi mod, dünya ve ayar klasörüne sahip', {
              count: profiles.length
            })}
          </p>
        </div>
        <div className="topbar__spacer" />
        <div className="search" style={{ maxWidth: 260 }}>
          <span className="search__icon">
            <Icon name="search" size={16} />
          </span>
          <input
            className="input"
            placeholder="Profil ara…"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </div>
        <button
          className="btn"
          onClick={async () => {
            try {
              const imported = await api.profiles.importBackup()
              if (!imported) return
              await refreshProfiles()
              notify(t('{name} yedeği içe aktarıldı.', { name: imported.name }))
              onOpenProfile(imported.id)
            } catch (error) {
              notify(error, 'error')
            }
          }}
        >
          <Icon name="download" size={17} />
          {t('Yedek içe aktar')}
        </button>
        {/* Packs get passed around as files — exported from another launcher,
            sent by a friend — and there was no way in for any of them. */}
        <button
          className="btn"
          onClick={async () => {
            try {
              const picked = await api.content.pickMrPack()
              if (picked) setPendingPack(picked)
            } catch (error) {
              notify(error, 'error')
            }
          }}
        >
          <Icon name="package" size={17} />
          {t('Mod paketi dosyası')}
        </button>
        <button className="btn btn--primary" onClick={() => setCreating(true)}>
          <Icon name="plus" size={17} />
          Yeni profil
        </button>
      </header>

      {filtered.length === 0 ? (
        <div className="empty">
          <div className="empty__icon">🎮</div>
          <div className="empty__title">{profiles.length === 0 ? t('Henüz profil yok') : t('Eşleşen profil yok')}</div>
          <p>
            {profiles.length === 0
              ? t('Bir profil oluşturun; mod yükleyicisi, sürüm ve bellek ayarları profile özel tutulur.')
              : t('Arama terimini değiştirmeyi deneyin.')}
          </p>
          {profiles.length === 0 && (
            <button className="btn btn--primary" onClick={() => setCreating(true)}>
              <Icon name="plus" size={17} />
              {t('İlk profili oluştur')}
            </button>
          )}
        </div>
      ) : (
        <div className="grid grid--profiles">
          {filtered.map((profile) => {
            const state = gameStates[profile.id]
            const running = state === 'running' || state === 'preparing'
            return (
              <div key={profile.id} className="profile-card">
                <button
                  className="profile-card__art"
                  onClick={() => onOpenProfile(profile.id)}
                  aria-label={t('{name} profilini aç', { name: profile.name })}
                >
                  <ProfileIcon profile={profile} size={46} />
                  {running && (
                    <span className="profile-card__running">
                      <span className="nav-item__dot" style={{ width: 6, height: 6, background: 'currentColor' }} />
                      {state === 'preparing' ? t('Hazırlanıyor') : t('Çalışıyor')}
                    </span>
                  )}
                </button>

                <div className="profile-card__body">
                  <div className="profile-card__name">{profile.name}</div>
                  <div className="profile-card__meta">
                    {profile.preparing ? (
                      <>
                        <div className="spinner" style={{ width: 12, height: 12 }} />
                        <span>{t('Hazırlanıyor…')}</span>
                      </>
                    ) : (
                      <>
                        <span>{profile.gameVersion}</span>
                        <span>·</span>
                        <span>{loaderLabel(profile.loader)}</span>
                      </>
                    )}
                    {profile.content.length > 0 && (
                      <>
                        <span>·</span>
                        <span>{t('{count} içerik', { count: profile.content.length })}</span>
                      </>
                    )}
                  </div>
                  <div className="faint">
                    {profile.lastPlayed
                      ? t('Son oynama {when} · {playtime}', {
                          when: formatRelative(profile.lastPlayed),
                          playtime: formatPlaytime(profile.totalPlaytimeMs)
                        })
                      : t('Hiç oynanmadı')}
                  </div>
                  {pendingPackUpdate(profile) && (
                    <button className="pack-badge" onClick={() => onOpenProfile(profile.id)}>
                      <Icon name="refresh" size={13} />
                      {t('Mod paketinize güncelleme geldi')}
                    </button>
                  )}
                </div>

                <div className="profile-card__actions">
                  {running ? (
                    <button className="btn btn--danger btn--sm" onClick={() => void stop(profile)}>
                      <Icon name="stop" size={15} />
                      Durdur
                    </button>
                  ) : (
                    <button
                      className="btn btn--primary btn--sm"
                      onClick={() => void launch(profile)}
                      // Half a pack on disk cannot be launched, and the version
                      // is not even known until the pack declares it.
                      disabled={busyId === profile.id || profile.preparing}
                      title={profile.preparing ? t('Paket hâlâ indiriliyor') : undefined}
                    >
                      <Icon name="play" size={15} />
                      {t('Oyna')}
                    </button>
                  )}
                  <button className="btn btn--sm" onClick={() => onOpenProfile(profile.id)}>
                    {t('Yönet')}
                  </button>
                </div>
              </div>
            )
          })}
        </div>
      )}

      {pendingPack && (
        <Modal
          title={t('Mod paketi dosyasından kur')}
          onClose={() => setPendingPack(null)}
          footer={
            <>
              <button className="btn" onClick={() => setPendingPack(null)}>
                {t('Vazgeç')}
              </button>
              <button
                className="btn btn--primary"
                onClick={async () => {
                  const pack = pendingPack
                  const name = packName
                  setPendingPack(null)
                  setPackName('')
                  try {
                    // Answers as soon as the profile exists; the files land in
                    // the background and the profile page shows the progress.
                    const profile = await api.content.installMrPackFile({ filePath: pack.filePath, name })
                    await refreshProfiles()
                    onOpenProfile(profile.id)
                  } catch (error) {
                    notify(error, 'error')
                  }
                }}
              >
                <Icon name="download" size={16} />
                {t('Kur')}
              </button>
            </>
          }
        >
          <div className="field">
            <label className="field__label" htmlFor="mrpack-name">
              {t('Profil adı')}
            </label>
            <input
              id="mrpack-name"
              className="input"
              value={packName}
              placeholder={pendingPack.name}
              onChange={(event) => setPackName(event.target.value)}
            />
          </div>

          {/* Everything below is read out of the pack itself, not guessed: the
              profile is created with exactly these. */}
          <div className="list">
            <div className="list__row list__row--fact">
              <span className="list__title">{t('Minecraft sürümü')}</span>
              <span className="list__sub">{pendingPack.gameVersion}</span>
            </div>
            <div className="list__row list__row--fact">
              <span className="list__title">{t('Mod yükleyicisi')}</span>
              <span className="list__sub">
                {loaderLabel(pendingPack.loader)}
                {pendingPack.loaderVersion ? ` ${pendingPack.loaderVersion}` : ''}
              </span>
            </div>
            <div className="list__row list__row--fact">
              <span className="list__title">{t('İçindekiler')}</span>
              <span className="list__sub">{t('{count} dosya', { count: pendingPack.fileCount })}</span>
            </div>
          </div>
        </Modal>
      )}

      {creating && (
        <CreateProfileModal
          onClose={() => setCreating(false)}
          onCreated={async (profile) => {
            await refreshProfiles()
            setCreating(false)
            onOpenProfile(profile.id)
          }}
        />
      )}
    </div>
  )
}

function CreateProfileModal({
  onClose,
  onCreated
}: {
  onClose: () => void
  onCreated: (profile: Profile) => void | Promise<void>
}): JSX.Element {
  const { notify } = useApp()
  const [versions, setVersions] = useState<VersionSummary[]>([])
  const [showSnapshots, setShowSnapshots] = useState(false)
  const [loaderVersions, setLoaderVersions] = useState<{ version: string; stable: boolean }[]>([])

  const [name, setName] = useState('')
  const [gameVersion, setGameVersion] = useState('')
  const [loader, setLoader] = useState<LoaderId>('fabric')
  const [loaderVersion, setLoaderVersion] = useState('')
  const [icon, setIcon] = useState(ICONS[0])
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    void (async () => {
      try {
        const list = await api.versions.list()
        setVersions(list)
        setGameVersion(list.find((version) => version.type === 'release')?.id ?? list[0]?.id ?? '')
      } catch (error) {
        notify(error, 'error')
      }
    })()
  }, [notify])

  // Loader versions depend on the selected game version, so refetch on change.
  useEffect(() => {
    if (!gameVersion || loader === 'vanilla') {
      setLoaderVersions([])
      setLoaderVersion('')
      return
    }
    let cancelled = false
    void (async () => {
      try {
        const list = await api.versions.loaders(loader, gameVersion)
        if (cancelled) return
        setLoaderVersions(list)
        setLoaderVersion(list.find((entry) => entry.stable)?.version ?? list[0]?.version ?? '')
      } catch {
        if (!cancelled) setLoaderVersions([])
      }
    })()
    return () => {
      cancelled = true
    }
  }, [loader, gameVersion])

  const visibleVersions = useMemo(
    () => versions.filter((version) => showSnapshots || version.type === 'release'),
    [versions, showSnapshots]
  )

  const submit = async (): Promise<void> => {
    if (!name.trim() || !gameVersion) return
    setSaving(true)
    try {
      const profile = await api.profiles.create({
        name: name.trim(),
        gameVersion,
        loader,
        loaderVersion: loader === 'vanilla' ? undefined : loaderVersion || undefined,
        icon
      })
      await onCreated(profile)
    } catch (error) {
      notify(error, 'error')
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      title="Yeni profil"
      onClose={onClose}
      footer={
        <>
          <button className="btn" onClick={onClose}>
            {t('Vazgeç')}
          </button>
          <button
            className="btn btn--primary"
            onClick={() => void submit()}
            disabled={saving || !name.trim() || !gameVersion}
          >
            {saving ? t('Oluşturuluyor…') : t('Oluştur')}
          </button>
        </>
      }
    >
      <div className="field">
        <label className="field__label" htmlFor="profile-name">
          {t('Profil adı')}
        </label>
        <input
          id="profile-name"
          className="input"
          value={name}
          onChange={(event) => setName(event.target.value)}
          placeholder={t('Örn. Hayatta Kalma 1.21')}
          autoFocus
        />
      </div>

      <div className="field">
        <span className="field__label">Simge</span>
        <div className="chips">
          {ICONS.map((candidate) => (
            <button
              key={candidate}
              className="chip"
              aria-pressed={icon === candidate}
              onClick={() => setIcon(candidate)}
            >
              {candidate}
            </button>
          ))}
        </div>
      </div>

      <div className="field">
        <span className="field__label">{t('Mod yükleyicisi')}</span>
        <div className="chips">
          {LOADERS.map((candidate) => (
            <button
              key={candidate}
              className="chip"
              aria-pressed={loader === candidate}
              onClick={() => setLoader(candidate)}
            >
              {loaderLabel(candidate)}
            </button>
          ))}
        </div>
      </div>

      <div className="field">
        <div className="row row--between">
          <label className="field__label" htmlFor="game-version">
            {t('Minecraft sürümü')}
          </label>
          <button className="btn btn--ghost btn--sm" onClick={() => setShowSnapshots((value) => !value)}>
            {showSnapshots ? t('Anlık görüntüleri gizle') : t('Anlık görüntüleri göster')}
          </button>
        </div>
        <select
          id="game-version"
          className="select"
          value={gameVersion}
          onChange={(event) => setGameVersion(event.target.value)}
        >
          {visibleVersions.map((version) => (
            <option key={version.id} value={version.id}>
              {version.id}
              {version.type !== 'release' ? ` (${version.type})` : ''}
            </option>
          ))}
        </select>
      </div>

      {loader !== 'vanilla' && (
        <div className="field">
          <label className="field__label" htmlFor="loader-version">
            {t('{loader} sürümü', { loader: loaderLabel(loader) })}
          </label>
          {loaderVersions.length === 0 ? (
            <p className="field__hint">
              {t('Bu Minecraft sürümü için {loader} bulunamadı. Farklı bir sürüm veya yükleyici seçin.', {
                loader: loaderLabel(loader)
              })}
            </p>
          ) : (
            <select
              id="loader-version"
              className="select"
              value={loaderVersion}
              onChange={(event) => setLoaderVersion(event.target.value)}
            >
              {loaderVersions.map((entry) => (
                <option key={entry.version} value={entry.version}>
                  {entry.version}
                  {entry.stable ? '' : ' ' + t('(kararsız)')}
                </option>
              ))}
            </select>
          )}
        </div>
      )}
    </Modal>
  )
}
