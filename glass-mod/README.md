# PisanClient

Pisan Optimized paketinin oyun içi modu: Lunar, Badlion ve Feather’daki türden özellikler, Sağ Shift ile açılan cam
görünümlü menü ve ekran düzenleyici. Hepsi baştan yazıldı; başka bir istemcinin kodu yok ve başka bir mod gerekmez.
Hile sayılacak hiçbir şey (hedef gösterme, otomatik vurma, duvar arkasını gösterme) eklenmez.

- **Ekran** — tuşlar, CPS, FPS, ping, koordinat, pusula, zırh, iksir etkileri, menzil, kombo, kronometre… Oyunun kendi
  parçaları da (can çubuğu, skor tablosu, boss çubuğu, sohbet) taşınabilir.
- **PvP ve görüntü** — zoom, serbest bakış, vuruş rengi, çarpışma kutuları, crosshair çizimi, alçak ateş ve kalkan, tam
  parlaklık, hava ve saat, işaretler, TNT sayacı…
- **Favorilerim** — bir kartın yıldızı onu ayrı bir sekmeye de koyar.
- **Parçacık değiştirme** — bir parçacığın yerine başkası çıkar (`mc/ParticleSwap`).
- **Ses değiştirme** — 34 ses grubu için oyunun başka bir sesi ya da oyuncunun kendi MP3, MP4, M4A, AAC, WAV veya OGG
  dosyası; ses seviyesi, ton, başlangıç ve süre (`model/SoundGroup`, `model/OwnSounds`, `model/sound/`). Dosyalar profilin
  `pisankus-sounds` klasöründe durur. Sunucunun kaynak paketinden gelen seslere dokunulmaz.

Motion blur’u pakette Natural Motion Blur yapar, menü onun ayarlarını gösterir. O mod 1.20.1’de çalışmadığı için orada
kendi motion blur’umuz vardır (`mc/Trail`).

Ayarlar `config/pisanclient.json`, parçacık ve sesler `config/pisankus-glass-effects.json` dosyasındadır. Modun kimliği ve
jar’ların adı eskisi gibi `pisankus_glass` ve `pisankus-glass`: başlatıcı eski kopyaları bu addan tanır.

1.12.2 ve 1.8.9’da bu özellikleri Forge modları verir; menü orada onların ortak kütüphanesi OneConfig’in ayarlarını
gösterir, parçacık ve ses değiştirme yine bizimdir. OneConfig bir ayarın ilk değerini saklamadığı için bu iki sürümde
OneConfig ayarlarının sıfırlama düğmesi yoktur.

## Telefonda

Android’deki launcher aynı jar’ları taşır. Oyunun bir telefonda çalıştığı `os.version`’dan anlaşılır; o zaman
menü büyür, parmakla kaydırılır ve duraklatma ekranına menüyü açan bir düğme gelir, çünkü Sağ Shift yoktur.
Menü açıkken uygulama dokunmatik tuşlarını gizler: `mc/Phone` uygulamaya haber verir, karşılığı
`CallbackBridge.notifyLauncher`’dadır. Ses dosyasını da uygulama seçtirir ve klasöre koyar (`PisanKusSounds`). Bilgisayarda denemek için oyunu `-Dos.version=Android-test` ile
başlatın.

## Derleme

JDK 25 gerekir.

```bash
./gradlew ship            # Fabric sürümleri
./gradlew -p forge ship   # 1.12.2 ve 1.8.9
```

Minecraft sürümlerini derler ve jar’ları `../resources/mods` klasörüne koyar. İki ayrı derleme olmasının sebebi,
Forge’u ve Fabric’i bilen Gradle eklentilerinin aynı derlemede birlikte çalışmaması. Mod sürümü ikisinin de
`gradle.properties` dosyasında yazar. Launcher paketi oradan
alır; paket kurulurken profile kopyalar, launcher güncellendiyse oyunu başlatmadan önce eski kopyayı yeniler.
Jar’lar depoda tutulur, yani kaynak değiştiğinde `ship` çalıştırıp onları da commit edin.

## Sürümler

| Minecraft | Not |
| --- | --- |
| 26.4.1, 26.4, 26.3, 26.2, 26.1.2, 1.21.11, 1.21.10, 1.21.8 | Cam, oyunun kendi efekt sistemiyle çizilir |
| 1.21.4, 1.21.1, 1.20.1 | Aynı gölgelendiriciler, kendi OpenGL çizicimizle (`src/older`) |
| 1.16.5 | Java 8 ve OpenGL 2.1 (`src/java8`) |
| 1.12.2, 1.8.9 | 1.16.5’teki çizici, Forge ve OneConfig (`src/forge`) |

Son üçü Java 17 diliyle yazılır, derlendikten sonra [JvmDowngrader](https://github.com/unimined/JvmDowngrader)
ile Java 8’e çevrilir.

Kaynak tektir (`src/main`) ve en yeni sürüme göre yazılıdır. Farklar derlemeden önce `port.gradle`’da çözülür:

- `names` tablosu: sürümler arasında adı değişen sınıf ve metotlar.
- Kaynaktaki `//? >=1.21.9` … `//? else` … `//? end` blokları: gerçekten farklı olan satırlar. Eski sürümün
  satırları `//~` ile başlar.
- `src/older`, `src/old_fabric`, `src/java8`: eski sürümlerde aynı adlı dosyanın yerine geçenler; bir de yalnızca onlara gerekenler (1.16.5’te `ConnectScreenMixin`: başlatıcıdan doğrudan sunucuya girerken bağlantı, yüklemenin bitmesini bekler).
- `src/forge`: Forge sürümlerinde Minecraft’a ve modlara bağlı olan her şey. `ui/` ve `model/` ortaktır.

Yeni bir sürüm eklemek için:

1. En yakın `v…` klasörünü kopyalayın, `build.gradle` içindeki sürümleri değiştirin, `settings.gradle`’a ekleyin.
2. Derleme hataları hangi adın ya da satırın değiştiğini söyler; kaynağı yeni sürüme göre düzeltip eskisini
   yukarıdaki yollardan biriyle koruyun.

## Parçalar

| Klasör | Ne |
| --- | --- |
| `ui/` | Menünün kendisi: düzen, animasyon, giriş. Minecraft’a bağlı değil |
| `model/` | Özellikler ve ayarları, ekran parçaları (`hud/`), sesler (`sound/`), hazır crosshair’ler. Minecraft’a bağlı değil |
| `mc/`, `mixin/` | Özelliklerin oyuna bağlandığı yer: çizim, tuşlar, kamera, parçacık ve sesler |
| `src/older`, `src/java8` | 1.21.6 ve 1.17 öncesi için çizici ve tuval |
| `src/forge/…/polyfrost` | OneConfig’in ayar ağacını menüye çevirir |
| `assets/…/shaders`, `post_effect` | Cam efekti: bulanıklık, kırılma, kenar ışığı |
| `assets/…/lang` | Türkçe ve İngilizce. Diğer dillerde İngilizcesi görünür. OneConfig modları yalnızca İngilizce olduğu için onların Türkçesi `lang/poly` içindedir |
| `tools/fonts.py` | Yazı tipi ve simge dosyalarını üretir |

Yazı tipi [Inter](https://rsms.me/inter/) (OFL), simgeler [Lucide](https://lucide.dev) (ISC); lisansları
`LICENSES/` içinde. MP3’ü JLayer (LGPL 2.1), MP4 ve AAC’yi javasound-aac (Apache 2.0) çözer; ikisi de derlenirken jar’ın içinde `com/pisankus/glass/lib` altına taşınır (`port.gradle`), başka bir modun getirdiği kopyayla çakışmasınlar. Son üç sürümün jar’ında JvmDowngrader’ın Java 8 eklentileri de vardır (LGPL 2.1).
