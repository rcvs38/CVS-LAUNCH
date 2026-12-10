# CVS-LAUNCH · Android Araç İçi Multimedya (Car Launcher)

Saf Android (Kotlin + Jetpack Compose) tabanlı, yalnızca Android cihazlarda çalışan araç içi
multimedya başlatıcısı. Turkuaz (#38E4F2) zemin, koyu zümrüt yeşili (#0B533B) paneller ve
parlak siyah ince çerçevelerle tasarlandı.

## Özellikler

- **Kokpit düzeni:** Ortada dairesel hız/yön göstergesi, solda RADYO · NAVİGASYON · MÜZİK,
  sağda TELEFON · İNTERNET · UYGULAMALAR, üstte durum ikonları + saat + hava durumu,
  altta medya oynatıcı ve ayarlar kısayolu.
- **Gerçek zamanlı bilgiler:** GPS hızı (km/h), yön/pusula, pil, Wi-Fi, Bluetooth durumu,
  Open-Meteo hava durumu (konum izni varsa).
- **Çoklu dil:** Ayarlar → Dil: Türkçe / Deutsch. Seçim anında tüm arayüze uygulanır ve kalıcıdır.
- **Çalışan kısayollar:** Radyo, navigasyon, müzik, telefon, internet ve tüm uygulamalar;
  cihazda bilinen paketler aranır, bulunamazsa uygulama seçici açılır. Uygulama çekmecesinde
  her uygulama normal veya **bölünmüş ekranda** açılabilir.
- **Bölünmüş ekran:** `BÖL` navigasyon + müzik çiftini çoklu pencerede açar; `BİRLEŞTİR`
  başlatıcıyı tam ekrana döndürür. Ayrıca isteğe bağlı **yüzen kontrol barı** (diğer uygulamaların
  üzerinde) Böl/Birleştir/Ana ekran düğmeleri sunar.
- **Bluetooth + rehber:** Eşleşen/bağlanan telefonlar yerel veritabanına kaydedilir,
  tek dokunuşla silinir (uygulama kaydı + sistem eşleşmesi). Telefon rehberi `ContactsContract`
  üzerinden içe aktarılır, aranır ve doğrudan aranabilir.
- **Yönetici paneli:** Varsayılan şifre **1234**; şifre değiştirme, PBKDF2 + 
  EncryptedSharedPreferences ile şifreli saklama.
- **OTA güncelleme:** GitHub Releases API ile sürüm kontrolü, APK indirme ve `PackageInstaller`
  ile uygulama içi kurulum. Yönetici panelinden repo adresi, token ve yeni sürüm yayınlama.
- **GitHub hazır:** `.gitignore`, Gradle wrapper ve GitHub Actions (derleme + tag'de release).

## Derleme ve USB (ADB) ile kurulum

Gereksinimler: JDK 17, Android SDK 35, Android platform-tools.

```powershell
# 1) Derle
.\gradlew.bat :app:assembleDebug

# 2) Kabloyla bağlı cihaza yükle
adb install -r app\build\outputs\apk\debug\app-debug.apk

# 3) Başlat
adb shell am start -n com.cvs.launch/.MainActivity
```

Cihazda araç ana ekranı yapmak için: **Ayarlar → Sistem → Varsayılan Başlatıcı → Ana ekran
olarak ayarla** (Android 10+ RoleManager akışı açılır). Bluetooth ve konum izinleri ilk açılışta
istenir; izinler Ayarlar ekranından yeniden talep edilebilir.

Release derlemesi (imzalama varsayılan olarak debug anahtarıyla yapılır; üretim için
`app/build.gradle.kts` içinde kendi keystore'unuzu tanımlayın):

```powershell
.\gradlew.bat :app:assembleRelease
```

## GitHub entegrasyonu

1. Depoyu GitHub'a push edin (`git init`, `git remote add origin ...`, `git push -u origin main`).
2. Ayarlar → Yönetici (1234) → **GitHub Entegrasyonu**: `owner/repo` girin (ör.
   `hemtacvs/CVS-LAUNCH`) ve kaydedin. Token yalnızca yayınlama içindir, cihazda şifreli saklanır.
3. Sürüm yayınlama:
   - **GitHub Actions ile:** `git tag v1.0.1 && git push origin v1.0.1` → APK otomatik olarak
     release'e eklenir.
   - **Uygulamadan:** Admin → *Yeni Güncelleme Yayınla* → sürüm etiketi/notları girin ve
     GitHub token ile yayınlayın (mevcut APK release asset'i olarak yüklenir).
4. Cihazlarda Admin → **Güncellemeleri Kontrol Et** → yeni sürüm varsa *İndir ve Kur*.

> OTA kurulumunun çalışması için uygulamanın "Bilinmeyen uygulamaları yükle" izni verilmiş
> olmalıdır (Admin ekranındaki düğme ilgili sistem ayarını açar). Güncelleme APK'sı mevcut
> uygulamayla **aynı imzaya** sahip olmalıdır.

## Bölünmüş ekran notu

Launcher, uygulamaları `ActivityOptions` + `FLAG_ACTIVITY_LAUNCH_ADJACENT` ve platformun
çoklu pencere modu ile açar. Üretici (Samsung, Xiaomi, head-unit firmware) çoklu pencereyi
kısıtlıyorsa sistem normal tam ekran açar; bu durumda yüzen kontrol barından `Birleştir` ile
tekrar ana ekrana dönülür. Android'in gizli `ActivityTaskManager` API'leri kullanılmaz; bu
nedenle hiçbir özel izin/root gerekmez.

## İzinler (AndroidManifest.xml)

İnternet/ağ, Bluetooth (CONNECT/SCAN + eski sürümler), READ_CONTACTS, CALL_PHONE,
READ_PHONE_STATE, konum (GPS hızı/hava durumu), REQUEST_INSTALL_PACKAGES (OTA),
SYSTEM_ALERT_WINDOW + foreground service (yüzen bar), POST_NOTIFICATIONS, boot receiver,
QUERY_ALL_PACKAGES (uygulama çekmecesi).

## Proje yapısı

```
app/src/main/java/com/cvs/launch
├── MainActivity.kt            # Launcher activity, izin/Bluetooth yaşam döngüsü
├── CVSApp.kt                  # Ekran yönlendirme, dil, ortak eylemler
├── core/                      # AppLauncher, SplitScreenController, OTA, GitHub, medya, hava
├── data/                      # AppPrefs, AdminStore (şifreli), BT cihazları, rehber
├── i18n/                      # TR/DE anlık çeviri
├── services/                  # Yüzen kontrol barı + boot receiver
├── ui/                        # Kokpit, ayarlar, Bluetooth, rehber, admin ekranları
└── util/                      # İzinler, biçimlendirme
```

## Varsayılan şifre

`1234` — Yönetici paneline ilk girişten sonra **Yönetici Şifresini Değiştir** ile değiştirin.
