import { spawn, type ChildProcess } from 'node:child_process'
import { EventEmitter } from 'node:events'
import fsp from 'node:fs/promises'
import path from 'node:path'
import type { Account, GameLogLine, GameState, Profile, Settings, TaskProgress } from '../../shared/types'
import { assetsRoot, materialiseVirtualAssets, resolveAssets } from './assets'
import { assertLocalFiles, downloadAll, type DownloadItem } from './downloader'
import { ensureJava, requireInstalledJava } from './java'
import { currentOs, extractNatives, resolveLibraries, rulesAllow } from './libraries'
import { installLoader } from './loaders'
import { loaderPatchesClient, runInstallerProcessors } from './loaders/forgeProcessors'
import {
  applyManagedOptions,
  clientDataVersion,
  describeProfileOptions,
  seedProfileOptions
} from './options'
import { resolveVersion, type Rule, type VersionJson } from './versions'
import { classifyGameExit } from './gameLifecycle'
import { seedProfileServers } from './servers'
import { dropEmptyOptions } from './launchArgs'

const LAUNCHER_NAME = 'PisanKusClient'
const LAUNCHER_VERSION = '1.0.0'

type ArgumentEntry = string | { rules: Rule[]; value: string | string[] }

/** Expands `${placeholder}` tokens Mojang uses throughout the argument templates. */
function substitute(template: string, values: Record<string, string>): string {
  return template.replace(/\$\{(\w+)\}/g, (match, key: string) => values[key] ?? match)
}

function flattenArguments(
  entries: ArgumentEntry[] | undefined,
  values: Record<string, string>,
  features: Record<string, boolean>
): string[] {
  const output: string[] = []
  for (const entry of entries ?? []) {
    if (typeof entry === 'string') {
      output.push(substitute(entry, values))
      continue
    }
    if (!rulesAllow(entry.rules, features)) continue
    const value = Array.isArray(entry.value) ? entry.value : [entry.value]
    output.push(...value.map((item) => substitute(item, values)))
  }
  return output
}

export interface LaunchContext {
  profile: Profile
  account: Account
  settings: Settings
  onProgress: (task: TaskProgress) => void
  onLog: (line: GameLogLine) => void
  onState: (state: GameState) => void
  /** Resolved runtime details used by the successful-run crash snapshot. */
  onRuntimeReady?: (runtime: { javaPath: string; javaMajorVersion?: number; memoryMb: number }) => void
  /** Never refreshes auth or downloads; suitable for cached single-player use. */
  offline?: boolean
  /** Opens multiplayer directly instead of stopping at the title screen. */
  serverAddress?: string
  signal?: AbortSignal
}

export class GameSession extends EventEmitter {
  private userStopRequested = false

  constructor(readonly profileId: string, private readonly child: ChildProcess) {
    super()
  }

  get pid(): number | undefined {
    return this.child.pid
  }

  get stopRequested(): boolean {
    return this.userStopRequested
  }

  kill(): void {
    this.userStopRequested = true
    this.child.kill('SIGTERM')
    // Minecraft occasionally ignores SIGTERM while shutting down a world.
    setTimeout(() => {
      // `child.killed` only means a signal was sent; it does not mean the
      // process exited. The exit fields stay null while it is actually alive.
      if (this.child.exitCode === null && this.child.signalCode === null) {
        this.child.kill('SIGKILL')
      }
    }, 5000)
  }
}

/**
 * Prepares everything a profile needs (loader, version json, libraries, assets,
 * natives, Java) and then starts the game.
 */
export async function launch(context: LaunchContext): Promise<GameSession> {
  const {
    profile,
    account,
    settings,
    onProgress,
    onLog,
    onState,
    onRuntimeReady,
    offline = false,
    serverAddress,
    signal
  } = context
  const dataDir = settings.dataDir
  const taskId = `launch-${profile.id}`

  const report = (label: string, progress: number, detail?: string): void =>
    onProgress({ id: taskId, label, progress, detail, state: 'running' })

  const log = (line: string): void =>
    onLog({ profileId: profile.id, stream: 'launcher', line, at: Date.now() })

  onState({ profileId: profile.id, status: 'preparing' })

  try {
    report('Yükleyici hazırlanıyor', -1)
    const versionId = await installLoader(
      dataDir,
      profile.loader,
      profile.gameVersion,
      profile.loaderVersion,
      (detail) => report('Yükleyici hazırlanıyor', -1, detail),
      offline
    )
    log(`Sürüm: ${versionId}`)
    if (offline) log('Çevrimdışı mod: ağ indirmeleri ve oturum yenileme kapalı.')

    report('Sürüm bilgisi çözümleniyor', -1)
    const version = await resolveVersion(dataDir, versionId, offline)

    const clientJar = path.join(dataDir, 'versions', profile.gameVersion, `${profile.gameVersion}.jar`)
    const downloads: DownloadItem[] = []

    if (version.downloads?.client) {
      downloads.push({
        url: version.downloads.client.url,
        destination: clientJar,
        sha1: version.downloads.client.sha1,
        size: version.downloads.client.size
      })
    }

    const libraries = resolveLibraries(version, dataDir)
    downloads.push(...libraries.downloads)

    report('Varlık listesi alınıyor', -1)
    const assets = await resolveAssets(version, dataDir, offline)
    downloads.push(...assets.downloads)

    if (version.logging?.client) {
      downloads.push({
        url: version.logging.client.file.url,
        destination: path.join(dataDir, 'assets', 'log_configs', version.logging.client.file.id),
        sha1: version.logging.client.file.sha1,
        size: version.logging.client.file.size
      })
    }

    if (offline) {
      report('Yerel dosyalar denetleniyor', 0, `${downloads.length} dosya`)
      await assertLocalFiles(downloads, (completed, total, current) =>
        report('Yerel dosyalar denetleniyor', total === 0 ? 1 : completed / total, `${completed}/${total} · ${current}`)
      )
    } else {
      report('Dosyalar indiriliyor', 0, `${downloads.length} dosya`)
      await downloadAll(downloads, {
        concurrency: settings.concurrentDownloads,
        signal,
        onProgress: (completed, total, current) =>
          report('Dosyalar indiriliyor', completed / total, `${completed}/${total} · ${current}`)
      })
    }

    report('Yerel kütüphaneler açılıyor', -1)
    const nativesDir = path.join(dataDir, 'versions', versionId, 'natives')
    await extractNatives(libraries.natives, nativesDir)
    await materialiseVirtualAssets(assets, dataDir, profile.directory)

    report('Java hazırlanıyor', -1)
    const javaPath =
      profile.javaPath ??
      settings.javaPath ??
      (offline
        ? await requireInstalledJava(dataDir, version.javaVersion?.majorVersion ?? 21)
        : await ensureJava(dataDir, version.javaVersion?.majorVersion ?? 21, (detail) =>
            report('Java hazırlanıyor', -1, detail)
          ))
    log(`Java: ${javaPath}`)

    // Forge and NeoForge build the jars they launch from out of Mojang's client
    // jar, using a chain of tools their installer only describes. It runs here
    // because the client jar is its input, and it is skipped in a moment when
    // the results are already on disk.
    report('Yükleyici hazırlanıyor', -1)
    await runInstallerProcessors(dataDir, versionId, profile.gameVersion, javaPath, (detail) =>
      report('Yükleyici hazırlanıyor', -1, detail)
    )

    await fsp.mkdir(profile.directory, { recursive: true })

    // Seeds the configured template the first time a profile is launched, and
    // stamps the data version onto a file that was written before the game had
    // ever run. Neither can be done when the profile is created: the number
    // lives inside the client jar, and without it Minecraft discards the file.
    const dataVersion = await clientDataVersion(clientJar)
    await seedProfileOptions(profile.directory, settings.minecraftOptions, dataVersion)

    // The settings the player chose in the launcher go on last, after anything
    // the game wrote when it last quit. One write at save time does not survive
    // that; this is what makes them the settings the game actually starts with.
    const corrected = await applyManagedOptions(profile.directory, profile.managedOptions, dataVersion)
    log(await describeProfileOptions(profile.directory))

    // The same courtesy for the multiplayer list: a new profile starts with no
    // servers.dat at all, and typing the same addresses into every profile is
    // the kind of work a launcher should absorb. Adds only what is missing, so a
    // server removed on purpose stays removed.
    const seededServers = await seedProfileServers(profile.directory, settings.minecraftServers ?? [])
    if (seededServers > 0) log(`Sunucu listesine eklendi: ${seededServers}`)
    if (corrected > 0) log(`Launcher ayarları yeniden uygulandı: ${corrected} anahtar`)

    // Mojang's own client jar goes on the classpath for vanilla and for the
    // Fabric-shaped loaders, which run the game straight out of it.
    //
    // Forge and NeoForge from 1.17 on must not have it. They launch from the
    // jars their installer builds — `client-<mcp>-srg.jar` and `-extra.jar` —
    // and adding the untouched one puts `net.minecraft.server` on the module
    // path twice. Java refuses to build a layer with two suppliers for the same
    // package, and the game dies before the title screen with a message naming
    // neither Minecraft nor the mod that seems to be involved:
    //
    //   java.lang.module.ResolutionException: Modules _1._20._1 and minecraft
    //   export package net.minecraft.server to module …kotlinforforge.kfflib
    //
    // (`_1._20._1` is what Java calls a jar named `1.20.1.jar`.)
    const patchedByLoader =
      (profile.loader === 'forge' || profile.loader === 'neoforge') && (await loaderPatchesClient(dataDir, versionId))
    const classpath = patchedByLoader ? libraries.classpath : [...libraries.classpath, clientJar]
    // An offline account has no token even when the network is up.
    const noSession = offline || account.offline === true
    const values: Record<string, string> = {
      auth_player_name: account.name,
      auth_uuid: account.id,
      auth_access_token: noSession ? '0' : account.accessToken,
      auth_xuid: account.offline ? '' : account.xuid ?? '',
      auth_session: `token:${noSession ? '0' : account.accessToken}:${account.id}`,
      // An offline account has no Microsoft identity to claim.
      user_type: account.offline ? 'legacy' : 'msa',
      user_properties: '{}',
      clientid: settings.msClientId,
      version_name: versionId,
      version_type: version.type,
      game_directory: profile.directory,
      assets_root: assetsRoot(assets, dataDir),
      game_assets: assetsRoot(assets, dataDir),
      assets_index_name: assets.indexId,
      natives_directory: nativesDir,
      launcher_name: LAUNCHER_NAME,
      launcher_version: LAUNCHER_VERSION,
      classpath: classpath.join(path.delimiter),
      classpath_separator: path.delimiter,
      library_directory: path.join(dataDir, 'libraries'),
      resolution_width: String(profile.resolution?.width ?? 1280),
      resolution_height: String(profile.resolution?.height ?? 720),
      quickPlayMultiplayer: serverAddress ?? ''
    }

    const features = {
      is_demo_user: false,
      has_custom_resolution: profile.resolution != null,
      has_quick_plays_support: serverAddress != null,
      is_quick_play_singleplayer: false,
      is_quick_play_multiplayer: serverAddress != null,
      is_quick_play_realms: false
    }

    const memory = profile.memoryMb || settings.defaultMemoryMb
    onRuntimeReady?.({
      javaPath,
      javaMajorVersion: version.javaVersion?.majorVersion,
      memoryMb: memory
    })
    const extraJvmArgs = (profile.jvmArgs ?? settings.jvmArgs).split(/\s+/).filter(Boolean)

    const jvmArgs = [
      `-Xmx${memory}M`,
      `-Xms${Math.min(512, memory)}M`,
      ...extraJvmArgs,
      ...flattenArguments(version.arguments?.jvm as ArgumentEntry[], values, features)
    ]

    // Pre-1.13 versions have no `arguments.jvm` block at all.
    if (!version.arguments?.jvm?.length) {
      jvmArgs.push(`-Djava.library.path=${nativesDir}`, '-cp', values.classpath)
    }
    if (currentOs() === 'osx') jvmArgs.push('-XstartOnFirstThread')

    // From 26.3 the jvm template points each consumer at its own subfolder of the
    // natives directory (`${natives_directory}/java`, `/lwjgl`, `/jna`, `/netty`)
    // instead of the directory itself. None of them create the folder, so LWJGL
    // reported `java.library.path : <not a directory>` and failed to load
    // lwjgl.dll. Create whatever the template actually asked for.
    for (const arg of jvmArgs) {
      const value = /^-D[\w.]+=(.+)$/.exec(arg)?.[1]
      if (!value) continue
      // The template joins with `/` even on Windows, so compare through `path`
      // rather than by prefix.
      const relative = path.relative(nativesDir, value)
      if (!relative.startsWith('..') && !path.isAbsolute(relative)) {
        await fsp.mkdir(value, { recursive: true })
      }
    }

    // Pre-1.13 versions carry `minecraftArguments`, newer ones `arguments.game`.
    // A loader installed on top of an old version writes the modern block even
    // so — OptiFine's `--tweakClass` is the case here — and dropping it would
    // start launchwrapper with nothing to load, so the two are joined rather
    // than chosen between. Only one of them is ever populated by vanilla, so
    // nothing is duplicated.
    const gameArgs = [
      ...(version.minecraftArguments
        ? version.minecraftArguments.split(' ').map((arg) => substitute(arg, values))
        : []),
      ...flattenArguments(version.arguments?.game as ArgumentEntry[], values, features)
    ]

    // New Minecraft versions add their own --quickPlayMultiplayer argument
    // when the feature flag above is on. Older versions understand the
    // classic --server/--port pair instead.
    if (serverAddress && !gameArgs.includes('--quickPlayMultiplayer')) {
      const bracketed = /^\[([^\]]+)](?::(\d+))?$/.exec(serverAddress)
      const plain = bracketed ? null : /^([^:]+):(\d+)$/.exec(serverAddress)
      const host = bracketed?.[1] ?? plain?.[1] ?? serverAddress
      const port = bracketed?.[2] ?? plain?.[2]
      gameArgs.push('--server', host)
      if (port) gameArgs.push('--port', port)
    }

    // An option whose value came out empty is worse than one that is absent.
    // `--xuid` is the case that bites: an account signed in before the launcher
    // read the Xbox id has none, and passing the flag with nothing after it
    // makes the client announce an Xbox identity of "" — which servers reject
    // at the join handshake, long after the launcher has reported success.
    const dropped = dropEmptyOptions(gameArgs, ['--xuid', '--clientId', '--userProperties'])
    if (dropped.length > 0) log(`Boş bırakılan argümanlar atlandı: ${dropped.join(', ')}`)

    const args = [...jvmArgs, version.mainClass, ...gameArgs]

    log(`Başlatılıyor: ${path.basename(javaPath)} ${version.mainClass}`)
    // The game arguments, without the JVM block: a session that starts fine but
    // is refused by servers is almost always one of these being wrong, and
    // without them in the log there is nothing to compare against a launcher
    // that works. The token is masked here rather than on the way to disk,
    // because this line is also shown live in the launcher's own log tab — and
    // that is exactly the text a player copies when asking for help.
    log(
      `Oyun argümanları: ${gameArgs
        .map((arg, index) => (gameArgs[index - 1] === '--accessToken' ? '[gizlendi]' : arg))
        .join(' ')}`
    )
    onProgress({ id: taskId, label: 'Oyun başlatıldı', progress: 1, state: 'done' })

    // Detached, so the game keeps running when the launcher is closed. Without
    // its own process group the JVM would be torn down with the parent, and
    // quitting the launcher mid-session would kill the game.
    const child = spawn(javaPath, args, {
      cwd: profile.directory,
      windowsHide: true,
      detached: true
    })
    // The launcher no longer waits on it; the pipes below are read while the
    // launcher is alive and simply end when it goes away.
    child.unref()
    const session = new GameSession(profile.id, child)
    let processTerminal = false

    const emit = (stream: 'stdout' | 'stderr', chunk: Buffer): void => {
      for (const line of String(chunk).split(/\r?\n/)) {
        if (line.trim()) onLog({ profileId: profile.id, stream, line, at: Date.now() })
      }
    }
    child.stdout.on('data', (chunk: Buffer) => emit('stdout', chunk))
    child.stderr.on('data', (chunk: Buffer) => emit('stderr', chunk))

    child.on('error', (error) => {
      if (processTerminal) return
      processTerminal = true
      onLog({ profileId: profile.id, stream: 'launcher', line: `Hata: ${error.message}`, at: Date.now() })
      onState({ profileId: profile.id, status: 'crashed' })
    })

    child.on('close', (code, closeSignal) => {
      if (processTerminal) return
      processTerminal = true
      onState({
        profileId: profile.id,
        status: classifyGameExit(code, closeSignal, session.stopRequested),
        exitCode: code ?? undefined,
        signal: closeSignal ?? undefined
      })
    })

    onState({ profileId: profile.id, status: 'running', pid: child.pid })
    return session
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error)
    if (signal?.aborted) {
      log('Başlatma kullanıcı tarafından durduruldu.')
      onProgress({ id: taskId, label: 'Başlatma durduruldu', progress: 1, state: 'done' })
      onState({ profileId: profile.id, status: 'exited' })
      throw error
    }
    log(`Başlatma başarısız: ${message}`)
    onProgress({ id: taskId, label: 'Başlatma başarısız', progress: 0, state: 'error', error: message })
    onState({ profileId: profile.id, status: 'crashed' })
    throw error
  }
}

/** Downloads everything a profile needs without starting the game. */
export async function prepareOnly(
  profile: Profile,
  settings: Settings,
  onProgress: (task: TaskProgress) => void,
  signal?: AbortSignal
): Promise<VersionJson> {
  const taskId = `prepare-${profile.id}`
  const versionId = await installLoader(settings.dataDir, profile.loader, profile.gameVersion, profile.loaderVersion)
  const version = await resolveVersion(settings.dataDir, versionId)
  const libraries = resolveLibraries(version, settings.dataDir)
  const assets = await resolveAssets(version, settings.dataDir)

  const downloads = [...libraries.downloads, ...assets.downloads]
  if (version.downloads?.client) {
    downloads.push({
      url: version.downloads.client.url,
      destination: path.join(settings.dataDir, 'versions', profile.gameVersion, `${profile.gameVersion}.jar`),
      sha1: version.downloads.client.sha1,
      size: version.downloads.client.size
    })
  }
  if (version.logging?.client) {
    downloads.push({
      url: version.logging.client.file.url,
      destination: path.join(settings.dataDir, 'assets', 'log_configs', version.logging.client.file.id),
      sha1: version.logging.client.file.sha1,
      size: version.logging.client.file.size
    })
  }

  await downloadAll(downloads, {
    concurrency: settings.concurrentDownloads,
    signal,
    onProgress: (completed, total, current) =>
      onProgress({
        id: taskId,
        label: `${profile.name} indiriliyor`,
        progress: completed / total,
        detail: `${completed}/${total} · ${current}`,
        state: 'running'
      })
  })

  const nativesDir = path.join(settings.dataDir, 'versions', versionId, 'natives')
  await extractNatives(libraries.natives, nativesDir)
  await materialiseVirtualAssets(assets, settings.dataDir, profile.directory)

  if (!profile.javaPath && !settings.javaPath) {
    await ensureJava(settings.dataDir, version.javaVersion?.majorVersion ?? 21, (detail) =>
      onProgress({
        id: taskId,
        label: `${profile.name} hazırlanıyor`,
        progress: -1,
        detail,
        state: 'running'
      })
    )
  }

  const clientJar = path.join(
    settings.dataDir,
    'versions',
    profile.gameVersion,
    `${profile.gameVersion}.jar`
  )
  await fsp.mkdir(profile.directory, { recursive: true })
  await seedProfileOptions(
    profile.directory,
    settings.minecraftOptions,
    await clientDataVersion(clientJar)
  )

  onProgress({ id: taskId, label: `${profile.name} hazır`, progress: 1, state: 'done' })
  return version
}
