# Solid Folder Bridge

[![CI](https://github.com/bugragungoz/SolidExplorerURIBridge/actions/workflows/ci.yml/badge.svg)](https://github.com/bugragungoz/SolidExplorerURIBridge/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/bugragungoz/SolidExplorerURIBridge)](https://github.com/bugragungoz/SolidExplorerURIBridge/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

Diğer uygulamalardaki "Klasörü aç" düğmelerinin
[Solid Explorer](https://play.google.com/store/apps/details?id=pl.solidexplorer2)'da doğru
klasörü açmasını sağlayan, hiçbir izin istemeyen ~20 KB'lık bir Android uygulaması.

[English](README.md)

## Sorun

LocalSend gibi uygulamalar bir klasörü açmak için Android'e Storage Access Framework (SAF) URI'si
gönderir:

```
content://com.android.externalstorage.documents/tree/primary%3ADownload%2FLocalSend
MIME türü: vnd.android.document/directory
```

Solid Explorer bu isteği kabul eder ama klasöre gitmez. Oysa `resource/folder` MIME türüyle
gönderilen düz bir yolu (`file:///storage/emulated/0/Download/LocalSend`) sorunsuz açar.

## Nasıl çalışır

```mermaid
flowchart LR
    A["Herhangi bir uygulama<br/>“Klasörü aç”"] -- "content://…/tree/primary%3ADownload<br/>vnd.android.document/directory" --> B["Solid Folder Bridge<br/>görünmez, anında kapanır"]
    B -- "file:///storage/emulated/0/Download<br/>resource/folder" --> C["Solid Explorer"]
```

Köprü, penceresi olmayan bir activity'dir (`Theme.NoDisplay`). URI'yi yalnızca metin işleyerek
yola çevirir: disk erişimi, veritabanı ya da Android servislerine ek bir çağrı yoktur. Solid
Explorer'ı başlatır ve ekrana hiçbir şey çizilmeden `onCreate` içinde kapanır.

| Gelen URI | Açılan klasör |
| --- | --- |
| `…externalstorage.documents/tree/primary%3ADownload` | `/storage/emulated/0/Download` |
| `…/tree/primary%3ADownload/document/primary%3ADownload%2FSub` | `/storage/emulated/0/Download/Sub` |
| `…/document/1A2B-3C4D%3ADCIM` (SD kart, USB bellek) | `/storage/1A2B-3C4D/DCIM` |
| `…/document/home%3AWork` | `/storage/emulated/0/Documents/Work` |
| `…/root/primary` | `/storage/emulated/0` |
| `…downloads.documents/document/raw%3A%2Fstorage%2F…` | içindeki yol |
| `file:///storage/emulated/0/Download/` | `/storage/emulated/0/Download` |

Eğik çizgileri kodlanmamış URI'leri de işler ve o anki kullanıcının depolama alanını kullanır;
bu yüzden iş profillerinde ve ikincil kullanıcılarda da çalışır.

URI yerel bir klasör değilse (örneğin bir bulut sağlayıcı), Solid Explorer'a olduğu gibi iletilir.
Köprüye verilen okuma/yazma izni de aktarılır, fazlası istenmez. Solid Explorer yüklü değilse köprü
bunu bildirir ve sessizce başarısız olmak yerine "Birlikte aç" listesini gösterir.

## Kurulum

1. APK'yı [Releases](https://github.com/bugragungoz/SolidExplorerURIBridge/releases/latest)
   sayfasından indirin. Yanındaki `SHA256SUMS.txt` ile indirmeyi doğrulayabilirsiniz.
2. **1.0 sürümünden mi geçiyorsunuz?** Önce onu kaldırın. Paket adı `com.local.solidbridge`
   idi ve her 1.0 derlemesi yeni, rastgele bir anahtarla imzalandığı için üzerine
   güncellenemez.
3. **Solid Folder Bridge**'i açın ve ekrandaki üç adımı izleyin.

### Ayarlar

Uygulama neyin hazır olduğunu ve ne kaldığını gösterir:

1. **Solid Explorer** yüklü olmalı.
2. **Klasörleri açan varsayılan uygulama.** Varsayılan Solid Explorer (ya da başka bir uygulama)
   ise istek köprüye hiç ulaşmaz. Düğme o uygulamanın Uygulama bilgisi sayfasını açar:
   **Varsayılan olarak aç** (Samsung: **Varsayılan olarak ayarla**) altında varsayılanları
   temizleyin. Sonra **Varsayılan yap**'a dokunun, **Solid Folder Bridge**'i seçin ve
   **Her zaman**'a dokunun.
3. **Test**, İndirilenler klasörünü diğer uygulamalar gibi açar. Klasör Solid Explorer'da
   açılmalıdır.

Geri almak için: *Ayarlar → Uygulamalar → Solid Folder Bridge → Varsayılan olarak aç →
varsayılanları temizle* ya da uygulamayı kaldırın.

## Derleme

JDK 17 veya üstü ve şu paketlerin kurulu olduğu Android SDK gerekir:

```bash
sdkmanager "build-tools;36.0.0" "platforms;android-36"
```

```bash
./build.sh test
```

```bash
ANDROID_HOME=/android-sdk/yolu ./build.sh
```

APK `build/SolidFolderBridge-<sürüm>.apk` olarak oluşur. Derleme birkaç saniye sürer.

Gradle kullanılmaz: `build.sh` SDK araçlarını doğrudan çağırır (`aapt2` → `javac` → `d8` →
`zipalign` → `apksigner`). Böylece uygulamanın hiçbir bağımlılığı olmaz ve her adım tek bir kısa
betikte görülür. `./build.sh test` için yalnızca JDK yeterlidir.

| Değişken | Varsayılan | Görevi |
| --- | --- | --- |
| `ANDROID_HOME` / `ANDROID_SDK_ROOT` | yok | Android SDK konumu |
| `BUILD_TOOLS_VERSION` | `36.0.0` | kullanılacak build-tools |
| `COMPILE_SDK` | `36` | derlemede kullanılan platform |
| `KEYSTORE` | yok | sürüm anahtar deposu. Verilmezse standart hata ayıklama anahtarı `~/.android/debug.keystore` kullanılır (yoksa oluşturulur) |
| `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | yok, `solidbridge`, depo parolası | `KEYSTORE` için |

## Sürümler ve imzalama

Android bir güncellemeyi yalnızca yüklü uygulamayla aynı anahtarla imzalanmışsa kurar; bu yüzden
sürümler hep aynı anahtarla imzalanmalıdır.

**Bir kerelik kurulum.** Bir anahtar oluşturun ve yedeğini deponun dışında saklayın. Anahtar
kaybolursa kullanıcılar güncelleme almak için uygulamayı kaldırmak zorunda kalır.

```bash
keytool -genkeypair -keystore solidbridge-release.jks -alias solidbridge -keyalg RSA -keysize 4096 -validity 10000
```

*Settings → Secrets and variables → Actions* altına şu depo gizli değerlerini ekleyin:

| Secret | Değer |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 solidbridge-release.jks` çıktısı (macOS: `base64 -i solidbridge-release.jks`) |
| `SIGNING_STORE_PASSWORD` | anahtar deposu parolası |
| `SIGNING_KEY_ALIAS` | `solidbridge` |
| `SIGNING_KEY_PASSWORD` | anahtar parolası (genellikle aynısı) |

**Her sürümde.** `AndroidManifest.xml` içindeki `versionCode` ve `versionName` değerlerini
artırın, [CHANGELOG.md](CHANGELOG.md)'ye bir girdi ekleyin, commit'leyin ve eşleşen etiketi
gönderin:

```bash
git tag v2.0.0
```

```bash
git push origin v2.0.0
```

CI etiketin `versionName` ile eşleştiğini denetler, testleri çalıştırır, APK'yı derleyip imzalar
ve sağlama toplamlarıyla birlikte bir GitHub sürümü yayımlar. İmzalama gizli değerleri eksikse APK yine
derlenir ama yayımlanmaz; onu elle bir sürüme yükleyebilirsiniz. Push ve pull request'ler de derlenip test edilir; APK'ları
workflow artifact'ı olarak indirilebilir.

## Sorun giderme

- **Klasör Solid Explorer'ın başlangıç ekranında ya da yanlış yerde açılıyor.** Köprü
  uygulamasını açıp 2. adımı kontrol edin: büyük olasılıkla varsayılan hâlâ başka bir uygulama.
- **Köprünün ne yaptığını görmek için** USB hata ayıklama açıkken:

  ```bash
  adb shell setprop log.tag.SolidBridge DEBUG
  ```

  ```bash
  adb logcat -s SolidBridge
  ```

  İletilen her klasör için bir satır yazılır: gelen URI, MIME türü ve oluşan yol. Lütfen
  [hata bildirimlerinize](https://github.com/bugragungoz/SolidExplorerURIBridge/issues/new/choose)
  bu satırı ekleyin.

## Proje yapısı

```
AndroidManifest.xml
build.sh                  Gradle'sız derleme, test ve imzalama
src/…/TrampolineActivity  köprü: isteği alır, iletir, kapanır
src/…/PathResolver        URI → yol; düz Java, JVM'de birim testli
src/…/SetupActivity       başlatıcıdan açılan ekran
test/…/PathResolverTest   birim testleri (./build.sh test)
res/                      arayüz, metinler (İngilizce, Türkçe), tema, simge
```

## Gizlilik

Uygulama hiçbir izin istemez, ağa erişmez ve hiçbir şey saklamaz. Yalnızca kendisine verilen
klasör URI'sini okur ve iletir.

---

Solid Explorer, sahibinin ürünüdür. Bu proje Solid Explorer geliştiricileriyle bağlantılı
değildir ve onlar tarafından onaylanmamıştır.
