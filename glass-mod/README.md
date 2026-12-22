# PisanKus Glass

PisanPvP Optimizet paketinin oyun içi mod menüsü: Sağ Shift ile açılan, cam görünümlü menü ve ekran
düzenleyici. Özellikler AxolotlClient’ta ve Natural Motion Blur’da; bu mod yalnızca onların ayarlarını
gösterir ve değiştirir. AxolotlClient yoksa ya da bir güncellemesiyle uyuşmazsa hiçbir şeye dokunmaz,
AxolotlClient’ın kendi ekranları açılır.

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
| `mc/`, `mixin/` | Ekran değişimi, çizim |
| `assets/…/shaders`, `post_effect` | Cam efekti: bulanıklık, kırılma, kenar ışığı |
| `assets/…/lang` | Türkçe ve İngilizce. Diğer dillerde ayar adları AxolotlClient’ın kendi çevirisidir |
| `tools/fonts.py` | Yazı tipi ve simge dosyalarını üretir |

Yazı tipi [Inter](https://rsms.me/inter/) (OFL), simgeler [Lucide](https://lucide.dev) (ISC); lisansları
`LICENSES/` içinde.
