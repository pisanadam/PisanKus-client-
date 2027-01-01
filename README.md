# PisanKus Client

Modern arayüzlü, açık kaynak bir Minecraft: Java Edition launcher'ı. Modrinth içeriklerini doğrudan
profillerine kurar, skin editörü ve pelerin yönetimi sunar; Microsoft ya da çevrimdışı hesapla oynanır.

<p align="center">
  <a href="https://pisanadam.github.io/PisanKus-client-/"><strong>İndirme sayfası →</strong></a>
</p>

## Özellikler

- **Microsoft oturumu** — Resmî MSA → Xbox Live → XSTS → Minecraft servisleri zinciri. İlk çevrimiçi
  başlatmada Java Edition lisansı doğrulanır; daha önce hazırlanmış profiller önbellekteki hesapla
  çevrimdışı ve yalnızca tek oyunculu kullanım için başlatılabilir.
- **İzole profiller** — Her profilin kendi `mods`, `resourcepacks`, `shaderpacks`, `saves`, `datapacks`
  klasörü, kendi bellek ve JVM ayarları vardır.
- **Modrinth** — Mod, mod paketi, doku paketi, shader ve veri paketi arama; profil sürümüne/yükleyicisine göre
  filtreleme; zorunlu bağımlılıkların otomatik kurulumu. Hesap ya da API anahtarı gerekmez.
- **Mod paketi kurulumu** — Modrinth `.mrpack` paketleri açılır, `overrides` içeriği uygulanır, profilin sürümü
  ve yükleyicisi pakete göre ayarlanır.
- **Pisan Optimized** — Performans modları ve kendi modumuz **PisanClient** tek pakette: Lunar/Badlion/Feather
  tarzı özellikler, Sağ Shift ile açılan cam görünümlü mod menüsü ve ekran düzenleyici
  ([glass-mod](glass-mod/README.md)). Menüden parçacıklar değiştirilebiliyor, crosshair çizilebiliyor, seslerin
  yerine kendi MP3, MP4, WAV ya da OGG dosyanız konabiliyor, sık kullanılanlar favorilere ekleniyor. Android'de de kuruluyor; orada
  menü duraklatma ekranından açılıyor.
  26.3'te paket, Sodium'un yerine geçen kendi FPS modumuz **PisanFPS** üzerine kuruludur; PisanFPS şimdilik yalnızca bu sürümde ve
  bilgisayarda çalışır, diğer sürümlerde ve Android'de FPS'i Sodium artırır.
  En çok oynanan sürümlerde kurulur: 26.x, 1.21.11, 1.21.10, 1.21.8, 1.21.4, 1.21.1, 1.20.1 ve 1.16.5 (Fabric);
  1.12.2 ve 1.8.9 (Fabric bu sürümlerde olmadığı için Forge, kendi mod listeleriyle).
  Cam menü 26.4.1’den 1.8.9’a bu sürümlerin hepsinde gelir; 26.x’te 26.4.1, 26.4, 26.3, 26.2 ve 26.1.2’de. Bizim modun henüz
  çıkmadığı yeni sürümlerde paket menüsüz kurulur. Menünün tuşu oyunun Kontroller ekranında ve launcher'ın tuş
  atamalarında değiştirilebilir (1.12.2 ve 1.8.9'da yalnızca oyunun ekranında).
- **Paket güncellemesi** — Paketteki modların yenisi çıkınca ya da liste değişince profilde "Mod paketinize
  güncelleme geldi" yazar; "Tıkla ve güncelle" hepsini birlikte yeniler. Bir şey inmezse hiçbiri değişmez.
  Oyuncunun sildiği mod geri gelmez, kapattığı kapalı kalır, kendi eklediğine dokunulmaz.
- **Yerel içe aktarma** — Elindeki `.jar` / `.zip` dosyalarını ve dünya arşivlerini profile aktar.
- **Simge düzenleyici** — Profil simgesini bir arka plan ve bir simge seçerek oluşturun. Şekiller görsel
  dosyası değil, birim karedeki geometri; aynı tablo Android'de de duruyor, yani telefonda yapılan simge
  bilgisayarda aynı resim.
- **3B skin değiştirici** — Skin yükle, bağlantıdan uygula, klasik/ince model seç, pelerin değiştir. Model saf
  CSS 3D ile çizilir, sürüklenerek döndürülebilir.
- **Skin editörü** — İç ve dış katmanı doğrudan 3B model üzerinde ya da düz doku üzerinde boya. Kalem, silgi,
  renk seçici, boya kovası, doku fırçası, açıklaştır/koyulaştır, ayna modu, geri al/yinele. Kafa, gövde, kol ve
  bacakların iç/dış katman parçaları tek tek gizlenebilir. PNG içe aktar, kitaplığa kaydet, indir ya da hesaba
  uygula.
- **Skin geçmişi ve kitaplık** — Hesaba uygulanan her skin geçmişte saklanır; geri dönülebilir, indirilebilir,
  editörde açılabilir ya da tek tuşla sıfırlanabilir. Kitaplıktaki skinler de indirilebilir, düzenlenebilir,
  silinebilir.
- **Çevrimdışı hesap** — Microsoft oturumu açmadan istediğin kullanıcı adıyla tek oyunculu ya da
  `online-mode=false` sunucularda oyna.
- **Otomatik Java** — Sistemdeki JVM'leri tarar; sürümün gerektirdiği Java yoksa Eclipse Temurin runtime'ını
  indirir. İstenirse her profile ayrı Java ve pencere çözünürlüğü atanabilir.
- **Yükleyiciler** — Vanilla, Fabric, Quilt, NeoForge, Forge, OptiFine.
- **Sağlam indirme** — Paralel indirme havuzu, SHA-1 doğrulaması, yeniden deneme, yarım kalan dosyaların
  atlanması.
- **Taşınabilir yedekler** — Profil ve dünyaları `.tgz` PisanKus yedeği olarak dışa/içe aktarır. İçerik
  kurulumu hata verirse profil otomatik olarak işlem öncesi hâline döner; yarıda kesilen işlemler sonraki
  açılışta kurtarılır.
- **Crash analizi** — Oyun çıktısı launcher içinde akar, diske kaydedilir ve bilinen bellek, Java, mod
  bağımlılığı, Mixin, grafik, native, oturum ve ağ hataları için çözüm önerili rapor üretir.
- **On yedi dil** — Türkçe, İngilizce, Rusça, İspanyolca, Fransızca, Almanca, Çince, Japonca, Korece,
  İtalyanca, Arapça, Farsça, Azerbaycanca, Türkmence, Kazakça, Kırgızca, Özbekçe. Arayüzün tamamı —
  options.txt düzenleyicisinin ayar adları, tuş adları ve paketlerdeki mod açıklamaları dahil —
  çevrilidir. Varsayılan seçenek işletim sisteminin dilini izler; Arapça ve Farsça arayüzü sağdan
  sola çevirir.

## Platformlar

Windows, macOS (Intel + Apple Silicon) ve Linux. Paketler her güncellemede otomatik derlenir.

## Kurulum

Hazır paketler için [indirme sayfasını](https://pisanadam.github.io/PisanKus-client-/) veya
[Releases](https://github.com/pisanadam/PisanKus-client-/releases) bölümünü kullanın.

## Geliştirme

```bash
npm ci
npm run dev        # Electron + Vite geliştirme sunucusu
npm run typecheck  # TypeScript denetimi
npm test           # Güvenlik ve yardımcı işlev testleri
npm run build      # main / preload / renderer derlemesi
npm run dist       # Bulunduğun platform için kurulum paketi
```

Node.js 22+ gerekir.

### Mimari

```
src/
├── main/                    Electron ana süreci — ağ, dosya sistemi ve oyun süreci burada
│   ├── auth/microsoft.ts    MSA → XBL → XSTS → Minecraft oturum zinciri
│   ├── minecraft/
│   │   ├── versions.ts      Sürüm manifesti, kalıtım (inheritsFrom) çözümlemesi
│   │   ├── libraries.ts     Kural değerlendirmesi, classpath, native ayıklama
│   │   ├── assets.ts        Varlık indeksi ve sanal varlıklar
│   │   ├── java.ts          JVM tarama ve Temurin indirme
│   │   ├── loaders/         Fabric, Quilt, NeoForge, Forge, OptiFine kurulumu
│   │   ├── downloader.ts    Paralel indirme + SHA-1 doğrulama
│   │   ├── crash.ts         Kalıcı günlük ve crash sınıflandırması
│   │   └── launcher.ts      Online/offline argüman üretimi ve süreç yönetimi
│   ├── content/             Modrinth istemcisi, kurulum/güncelleme/mod paketi mantığı
│   ├── profileArchive.ts    Profil/dünya yedeği içe-dışa aktarma
│   ├── profileTransaction.ts Kurulum geri alma günlüğü
│   ├── skins.ts             Skin ve pelerin işlemleri
│   ├── store.ts             JSON tabanlı yerel veritabanı
│   └── ipc.ts               Renderer'a açılan tek yüzey
├── preload/                 contextBridge ile tip güvenli API
├── renderer/                React arayüzü
├── shared/i18n/             Çeviri tabloları — anahtar, Türkçe metnin kendisi
└── shared/types.ts          İki tarafın paylaştığı tipler
glass-mod/                   Oyun içi mod menüsü (Fabric modu, ayrı Gradle projesi)
resources/mods/              Onun derlenmiş jar’ları; launcher paketine buradan girer
```

Erişim jetonları hiçbir zaman renderer'a geçmez; `ipc.ts` hesapları `PublicAccount` biçimine indirger.

Çeviri anahtarı, ekranda yazan Türkçe cümlenin kendisidir: launcher Türkçe yazıldı ve metin hâlâ kodun
içinde duruyor. Uydurulmuş bir anahtar yerine cümlenin kendisi kullanılınca, karşılığı olmayan bir satır
yazıldığı gibi kalıyor — yanlış yazılmış bir anahtar yüzünden ekranın boş çıkması mümkün değil, ve yeni bir
dil eklemek bir tabloyu doldurmaktan ibaret.

## Yapılandırma

### Microsoft istemci kimliği

Varsayılan olarak genel bir istemci kimliği kullanılır. Kendi Azure uygulamanı kaydetmek istersen:

1. [Azure Portal](https://portal.azure.com) → **App registrations** → **New registration**
2. **Supported account types**: *Personal Microsoft accounts only*
3. **Redirect URI** (Mobile and desktop applications):
   `https://login.microsoftonline.com/common/oauth2/nativeclient`
4. **Authentication** → *Allow public client flows* → **Yes**
5. İstemci kimliğini **Ayarlar → Hesap** bölümüne gir (ya da `PISANKUS_MS_CLIENT_ID` ortam değişkenini kullan).

## Yayınlama

Yayınlama tamamen otomatiktir — elle sürüm çıkarmak gerekmez.

- **Paketler:** Deponun varsayılan dalına her kod gönderiminde Windows, macOS (Intel + Apple Silicon) ve
  Linux paketleri derlenir ve `latest` sürümüne yüklenir. Android paketi ayrı bir kanaldır: `android`
  etiketine yüklenir ve yalnızca `android/` altında bir şey değiştiğinde derlenir — masaüstü tarafındaki
  bir değişiklik telefona güncelleme olarak düşmesin diye. İş akışları dal adını sabit yazmaz; deponun
  varsayılan dalı neyse orada çalışırlar. Paket adları sürüm numarası içermediği için indirme bağlantıları
  sabittir:

  ```
  https://github.com/pisanadam/PisanKus-client-/releases/latest/download/PisanKusClient-win-x64.exe
  https://github.com/pisanadam/PisanKus-client-/releases/latest/download/PisanKusClient-mac-arm64.dmg
  https://github.com/pisanadam/PisanKus-client-/releases/latest/download/PisanKusClient-mac-x64.dmg
  https://github.com/pisanadam/PisanKus-client-/releases/latest/download/PisanKusClient-linux-x64.AppImage
  https://github.com/pisanadam/PisanKus-client-/releases/latest/download/PisanKusClient-linux-x64.deb
  https://github.com/pisanadam/PisanKus-client-/releases/download/android/PisanKusClient-android.apk
  ```

  İndirme sayfası bu adresleri kullanır, dolayısıyla GitHub API'sine erişilemese bile düğmeler çalışır.
  Sabitlenmiş bir sürüm istersen `v*` etiketi gönder (`git tag v1.1.0 && git push --tags`); ayrıca
  numaralandırılmış bir Release oluşturulur.

- **İndirme sayfası:** Varsayılan dala her gönderimde GitHub Pages'e dağıtılır:
  <https://pisanadam.github.io/PisanKus-client-/> — adres büyük/küçük harfe duyarlıdır.

Paketler kod imzalama sertifikasıyla imzalanmaz; Windows'ta SmartScreen, macOS'ta Gatekeeper uyarı gösterir
(sayfadaki SSS bölümünde nasıl geçileceği anlatılıyor).

## Yasal

PisanKus Client bağımsız bir projedir; Mojang Studios veya Microsoft ile bağlantılı değildir ve bu şirketler
tarafından onaylanmamıştır. Minecraft, Mojang Studios'un ticari markasıdır. Oyunu oynamak için geçerli bir
Minecraft: Java Edition lisansı gereklidir — launcher lisanssız ("cracked") girişi desteklemez.

GPL-3.0 lisansı ile dağıtılır.
