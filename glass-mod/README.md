# PisanKus Glass

PisanPvP Optimizet paketinin oyun içi mod menüsü: Sağ Shift ile açılan, cam görünümlü menü ve ekran
düzenleyici. Özelliklerin çoğu AxolotlClient’ta ve Natural Motion Blur’da; mod onların ayarlarını gösterir ve
değiştirir. AxolotlClient yoksa ya da bir güncellemesiyle uyuşmazsa hiçbir şeye dokunmaz, AxolotlClient’ın
kendi ekranları açılır.

1.12.2 ve 1.8.9’da AxolotlClient yerine Forge modları vardır; menü orada onların ortak kütüphanesi OneConfig’in
ayarlarını gösterir. OneConfig bir ayarın ilk değerini saklamadığı için bu iki sürümde OneConfig ayarlarının
sıfırlama düğmesi yoktur.

Modun kendi eklediği özellikler:

- **Parçacık değiştirme** — bir parçacığın yerine başkası çıkar (`mc/ParticleSwap`). AxolotlClient’ın rengi ve
  gizlemesi eski parçacığa göre işlemeye devam eder.
- **Ses değiştirme** — 34 ses grubu için başka bir ses, ses seviyesi ve ton (`model/SoundGroup`). Yalnızca
  oyunun kendi sesleri değişir; sunucunun kaynak paketinden gelenlere dokunulmaz.
- **Crosshair çizimi** — 15×15 çizim ızgarası ve hazır ayarlar (`ui/PixelEditor`, `model/Crosshairs`). Çizimi
  AxolotlClient, 1.8.9’da PolyCrosshair gösterir. 1.12.2’de yoktur.

İlk ikisi `config/pisankus-glass-effects.json` dosyasında saklanır.

## Telefonda

Android’deki launcher aynı jar’ları taşır. Oyunun bir telefonda çalıştığı `os.version`’dan anlaşılır; o zaman
menü büyür, parmakla kaydırılır ve duraklatma ekranına menüyü açan bir düğme gelir, çünkü Sağ Shift yoktur.
Menü açıkken uygulama dokunmatik tuşlarını gizler: `mc/Phone` uygulamaya haber verir, karşılığı
`CallbackBridge.notifyLauncher`’dadır. Bilgisayarda denemek için oyunu `-Dos.version=Android-test` ile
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
| 26.3, 26.2, 26.1.2, 1.21.11, 1.21.10, 1.21.8 | Cam, oyunun kendi efekt sistemiyle çizilir |
| 1.21.4, 1.21.1, 1.20.1 | Aynı gölgelendiriciler, kendi OpenGL çizicimizle (`src/older`) |
| 1.16.5 | Java 8 ve OpenGL 2.1 (`src/java8`) |
| 1.12.2, 1.8.9 | 1.16.5’teki çizici, Forge ve OneConfig (`src/forge`) |

Son üçü Java 17 diliyle yazılır, derlendikten sonra [JvmDowngrader](https://github.com/unimined/JvmDowngrader)
ile Java 8’e çevrilir.

Kaynak tektir (`src/main`) ve en yeni sürüme göre yazılıdır. Farklar derlemeden önce `port.gradle`’da çözülür:

- `names` tablosu: sürümler arasında adı değişen sınıf ve metotlar.
- Kaynaktaki `//? >=1.21.9` … `//? else` … `//? end` blokları: gerçekten farklı olan satırlar. Eski sürümün
  satırları `//~` ile başlar. `//? axolotl>=3.2` Minecraft’a değil AxolotlClient’ın sürümüne bakar.
- `src/older`, `src/old_fabric`, `src/java8`: eski sürümlerde aynı adlı dosyanın yerine geçenler; bir de yalnızca onlara gerekenler (1.16.5’te `ConnectScreenMixin`: başlatıcıdan doğrudan sunucuya girerken bağlantı, yüklemenin bitmesini bekler).
- `src/forge`: Forge sürümlerinde Minecraft’a ve modlara bağlı olan her şey. `ui/` ve `model/` ortaktır.

Yeni bir sürüm eklemek için:

1. AxolotlClient’ın o sürüme çıkmış olması gerekir.
2. En yakın `v…` klasörünü kopyalayın, `build.gradle` içindeki sürümleri değiştirin, `settings.gradle`’a ekleyin.
3. Derleme hataları hangi adın ya da satırın değiştiğini söyler; kaynağı yeni sürüme göre düzeltip eskisini
   yukarıdaki yollardan biriyle koruyun.

## Parçalar

| Klasör | Ne |
| --- | --- |
| `ui/` | Menünün kendisi: düzen, animasyon, giriş. Minecraft’a bağlı değil |
| `axolotl/` | AxolotlClient’ın ayar ağacını menüye çevirir |
| `model/` | Ayarların menüdeki hâli, parçacık ve ses değişiklikleri, hazır crosshair’ler |
| `mc/`, `mixin/` | Ekran değişimi, çizim, parçacık ve seslere müdahale |
| `src/older`, `src/java8` | 1.21.6 ve 1.17 öncesi için çizici ve tuval |
| `src/forge/…/polyfrost` | OneConfig’in ayar ağacını menüye çevirir |
| `assets/…/shaders`, `post_effect` | Cam efekti: bulanıklık, kırılma, kenar ışığı |
| `assets/…/lang` | Türkçe ve İngilizce. Diğer dillerde ayar adları AxolotlClient’ın kendi çevirisidir. OneConfig modları yalnızca İngilizce olduğu için onların Türkçesi `lang/poly` içindedir |
| `tools/fonts.py` | Yazı tipi ve simge dosyalarını üretir |

Yazı tipi [Inter](https://rsms.me/inter/) (OFL), simgeler [Lucide](https://lucide.dev) (ISC); lisansları
`LICENSES/` içinde. Son üç sürümün jar’ında JvmDowngrader’ın Java 8 eklentileri de vardır (LGPL 2.1).
