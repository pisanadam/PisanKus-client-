# PisanKus Glass

PisanPvP Optimizet paketinin oyun içi mod menüsü: Sağ Shift ile açılan, cam görünümlü menü ve ekran
düzenleyici. Özelliklerin çoğu AxolotlClient’ta ve Natural Motion Blur’da; mod onların ayarlarını gösterir ve
değiştirir. AxolotlClient yoksa ya da bir güncellemesiyle uyuşmazsa hiçbir şeye dokunmaz, AxolotlClient’ın
kendi ekranları açılır.

Modun kendi eklediği özellikler:

- **Parçacık değiştirme** — bir parçacığın yerine başkası çıkar (`mc/ParticleSwap`). AxolotlClient’ın rengi ve
  gizlemesi eski parçacığa göre işlemeye devam eder.
- **Ses değiştirme** — 34 ses grubu için başka bir ses, ses seviyesi ve ton (`model/SoundGroup`). Yalnızca
  oyunun kendi sesleri değişir; sunucunun kaynak paketinden gelenlere dokunulmaz.
- **Crosshair çizimi** — 15×15 çizim ızgarası ve hazır ayarlar (`ui/PixelEditor`, `model/Crosshairs`). Çizimi
  AxolotlClient gösterir.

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
./gradlew ship
```

Bütün Minecraft sürümlerini derler ve jar’ları `../resources/mods` klasörüne koyar. Launcher paketi oradan
alır; paket kurulurken profile kopyalar, launcher güncellendiyse oyunu başlatmadan önce eski kopyayı yeniler.
Jar’lar depoda tutulur, yani kaynak değiştiğinde `ship` çalıştırıp onları da commit edin.

## Yeni bir Minecraft sürümü eklemek

1. AxolotlClient’ın o sürüme çıkmış olması gerekir.
2. En yeni `v…` klasörünü kopyalayın, `build.gradle` içindeki sürümleri değiştirin, `settings.gradle`’a ekleyin.
3. Kaynak tektir (`src/main`) ve en yeni sürümün adlarıyla yazılıdır. Bir ad değiştiyse eski sürümlerin `port`
   tablosuna eklenir.

## Parçalar

| Klasör | Ne |
| --- | --- |
| `ui/` | Menünün kendisi: düzen, animasyon, giriş. Minecraft’a bağlı değil |
| `axolotl/` | AxolotlClient’ın ayar ağacını menüye çevirir |
| `model/` | Ayarların menüdeki hâli, parçacık ve ses değişiklikleri, hazır crosshair’ler |
| `mc/`, `mixin/` | Ekran değişimi, çizim, parçacık ve seslere müdahale |
| `assets/…/shaders`, `post_effect` | Cam efekti: bulanıklık, kırılma, kenar ışığı |
| `assets/…/lang` | Türkçe ve İngilizce. Diğer dillerde ayar adları AxolotlClient’ın kendi çevirisidir |
| `tools/fonts.py` | Yazı tipi ve simge dosyalarını üretir |

Yazı tipi [Inter](https://rsms.me/inter/) (OFL), simgeler [Lucide](https://lucide.dev) (ISC); lisansları
`LICENSES/` içinde.
