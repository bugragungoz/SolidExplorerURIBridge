# Solid Folder Bridge

Solid Explorer, bazı uygulamaların (ör. LocalSend "Open folder") gönderdiği SAF klasör URI'lerini
(`content://com.android.externalstorage.documents/tree/...`) doğru açmıyor. Bu küçük, izin
istemeyen Android uygulaması o URI'yi gerçek yola (`/storage/emulated/0/...`) çevirip Solid
Explorer'a `file://` + `resource/folder` olarak iletiyor.

SD kart/USB, Belgeler ve İndirilenler klasörleri de desteklenir. Android 8.0+.

## Kurulum

1. [Releases](../../releases/latest) sayfasından APK'yı indirip kur. 1.0'dan geliyorsan önce onu kaldır.
2. Uygulamayı aç. Ekran Solid Explorer'ın yüklü olup olmadığını ve klasörleri hangi uygulamanın
   açtığını gösterir.
3. Başka bir uygulama (Solid Explorer dahil) varsayılansa, düğme onun Uygulama bilgisini açar;
   oradan varsayılanları temizle.
4. **Varsayılan yap**'a bas, **Solid Folder Bridge**'i seç, **Her zaman**.
5. **Test** düğmesiyle İndirilenler klasörünün Solid Explorer'da açıldığını kontrol et.

Geri almak için: Ayarlar → Uygulamalar → Solid Folder Bridge → Varsayılan olarak aç → temizle.

## Derleme

JDK 17+ ve Android SDK (`build-tools;36.0.0`, `platforms;android-36`) gerekir. Gradle yok.

```
./build.sh test                          # birim testleri (sadece JDK)
ANDROID_HOME=/sdk/yolu ./build.sh        # build/SolidFolderBridge-<sürüm>.apk
```

APK, `~/.android/debug.keystore` ile imzalanır; `KEYSTORE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD` ortam değişkenleriyle kendi anahtarını verebilirsin.

Ne yaptığını görmek için: `adb shell setprop log.tag.SolidBridge DEBUG` ve `adb logcat -s SolidBridge`.

Solid Explorer sahibinin ürünüdür; bu proje onunla bağlantılı değildir.
