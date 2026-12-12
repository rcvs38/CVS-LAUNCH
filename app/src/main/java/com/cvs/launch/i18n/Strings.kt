package com.cvs.launch.i18n

import androidx.compose.runtime.staticCompositionLocalOf

enum class Lang(val code: String) {
    TR("tr"),
    DE("de");

    companion object {
        fun from(code: String?): Lang = entries.firstOrNull { it.code == code } ?: TR
    }
}

/**
 * Lightweight, Compose-native localization so that language changes are applied
 * instantly, without recreating the activity.
 */
class Strings(val lang: Lang) {

    private fun pick(tr: String, de: String) = if (lang == Lang.DE) de else tr

    val appName = "CVS-LAUNCH"

    // Menu
    val radio = pick("RADYO", "RADIO")
    val navi = pick("NAVİGASYON", "NAVIGATION")
    val music = pick("MÜZİK", "MUSIK")
    val phone = pick("TELEFON", "TELEFON")
    val internet = pick("İNTERNET", "INTERNET")
    val apps = pick("UYGULAMALAR", "APPS")
    val settings = pick("AYARLAR", "EINSTELLUNGEN")

    // Dashboard
    val speedUnit = pick("km/h", "km/h")
    val wingNavi = pick("NAVİ", "NAVI")
    val wingApps = pick("APPS", "APPS")
    val gpsSearching = pick("GPS ARANIYOR", "GPS SUCHT")
    val gpsReady = pick("GPS HAZIR", "GPS BEREIT")
    val heading = pick("YÖN", "RICHTUNG")
    val north = "N"
    val east = "E"
    val south = "S"
    val west = "W"
    val split = pick("BÖL", "TEILEN")
    val merge = pick("BİRLEŞTİR", "ZUSAMMEN")
    val splitPair = pick("NAVİ + MÜZİK", "NAVI + MUSIK")
    val splitScreen = pick("Bölünmüş Ekran", "Split-Screen")
    val splitHint = pick(
        "Böl: geçerli uygulamayı sistemin çoklu pencere modunda açar. Birleştir: başlatıcıyı tam ekrana döndürür.",
        "Teilen: öffnet die App im Multi-Window-Modus. Zusammen: bringt den Launcher zurück in den Vollbildmodus."
    )
    val splitPairHint = pick(
        "Sol tarafta navigasyon, sağ tarafta müzik olacak şekilde iki uygulamayı bölünmüş ekranda açar.",
        "Öffnet Navigation links und Musik rechts im Split-Screen."
    )
    val floatingBar = pick("Yüzen kontrol barı", "Schwebende Kontrollleiste")
    val floatingBarHint = pick(
        "Ekranın kenarında Böl / Birleştir düğmeleri gösterilir (diğer uygulamaların üzerinde).",
        "Zeigt Teilen/Zusammenführen-Schaltflächen über anderen Apps am Bildschirmrand."
    )
    val overlayPermissionNeeded = pick(
        "Yüzen bar için 'Diğer uygulamaların üzerinde göster' izni gerekli.",
        "Für die Leiste ist die Berechtigung 'Über anderen Apps anzeigen' nötig."
    )

    // Media
    val nowPlaying = pick("ŞİMDİ ÇALIYOR", "JETZT LÄUFT")
    val noMedia = pick("Medya oynatıcı hazır", "Mediaplayer bereit")
    val previous = pick("Önceki", "Zurück")
    val next = pick("Sonraki", "Weiter")
    val playPause = pick("Oynat / Duraklat", "Abspielen / Pause")

    // Status / weather
    val bluetooth = pick("Bluetooth", "Bluetooth")
    val wifi = pick("Wi-Fi", "WLAN")
    val hotspot = pick("Taşınabilir Hotspot", "Mobiler Hotspot")
    val quickConnect = pick("Hızlı Bağlantı", "Schnelle Verbindung")
    val quickConnectHint = pick("Wi-Fi ve İnternet paylaşımı ayarları", "Wi‑Fi‑ und Tethering‑Einstellungen")
    val autoCarHotspot = pick("Araç Bluetooth'u bağlandığında Hotspot aç", "Hotspot bei Fahrzeug-Bluetooth automatisch aktivieren")
    val autoCarHotspotHint = pick("Telefon araç Bluetooth'una bağlandığında Kişisel Erişim Noktası otomatik açılır", "Persönlichen Hotspot automatisch starten, wenn Telefon mit Fahrzeug-Bluetooth verbunden ist")
    val connected = pick("Bağlı", "Verbunden")
    val disconnected = pick("Bağlı değil", "Nicht verbunden")
    val on = pick("Açık", "Ein")
    val off = pick("Kapalı", "Aus")
    val weather = pick("Hava Durumu", "Wetter")
    val weatherClear = pick("Açık", "Klar")
    val weatherPartly = pick("Parçalı bulutlu", "Teilweise bewölkt")
    val weatherCloudy = pick("Bulutlu", "Bewölkt")
    val weatherFog = pick("Sisli", "Neblig")
    val weatherRain = pick("Yağmurlu", "Regnerisch")
    val weatherSnow = pick("Karlı", "Schneit")
    val weatherStorm = pick("Fırtınalı", "Gewitter")
    val weatherUnknown = pick("Bilinmiyor", "Unbekannt")
    val gpsPermission = pick("Konum izni gerekli", "Standortberechtigung nötig")

    // Settings
    val display = pick("Görünüm", "Anzeige")
    val language = pick("Dil", "Sprache")
    val turkish = pick("Türkçe", "Türkisch")
    val german = pick("Deutsch", "Deutsch")
    val connection = pick("Bağlantı", "Verbindung")
    val bluetoothDevices = pick("Bluetooth Cihazları", "Bluetooth-Geräte")
    val contacts = pick("Rehber / Kişiler", "Kontakte")
    val system = pick("Sistem", "System")
    val defaultLauncher = pick("Varsayılan Başlatıcı", "Standard-Launcher")
    val defaultLauncherHint = pick(
        "CVS Launcher'ı araç ana ekranı yapın; açılışta otomatik başlar.",
        "Machen Sie CVS Launcher zum Startbildschirm; startet automatisch beim Booten."
    )
    val setAsHome = pick("Ana ekran olarak ayarla", "Als Startbildschirm festlegen")
    val homeRequested = pick("Sistem onayı açıldı", "Systembestätigung geöffnet")
    val permissions = pick("İzinler", "Berechtigungen")
    val granted = pick("Verildi", "Erteilt")
    val denied = pick("Verilmedi", "Nicht erteilt")
    val grant = pick("İzin Ver", "Erlauben")
    val permissionsMissing = pick("Bazı izinler eksik", "Einige Berechtigungen fehlen")
    val multiWindow = pick("Çoklu Pencere", "Multi-Window")
    val multiWindowHint = pick(
        "Gelişmiş özellikler → Laboratuvar → Tüm uygulamalar için çoklu pencere",
        "Erweiterte Funktionen → Labs → Multi-Window für alle Apps"
    )
    val multiWindowHintGeneric = pick(
        "Sistemin kendi bölünmüş ekran menüsünü açar.",
        "Öffnet das systemeigene Split-Screen-Menü."
    )
    val admin = pick("Yönetici (Admin)", "Administrator")
    val adminHint = pick("Şifre korumalı yönetim paneli", "Passwortgeschütztes Verwaltungspanel")
    val about = pick("Hakkında", "Info")
    val version = pick("Sürüm", "Version")
    val repository = pick("Depo", "Repository")
    val updates = pick("Güncellemeler", "Updates")

    // Common
    val back = pick("Geri", "Zurück")
    val cancel = pick("İptal", "Abbrechen")
    val save = pick("Kaydet", "Speichern")
    val saved = pick("Kaydedildi", "Gespeichert")
    val delete = pick("Sil", "Löschen")
    val confirm = pick("Onayla", "Bestätigen")
    val close = pick("Kapat", "Schließen")
    val search = pick("Ara", "Suchen")
    val call = pick("Ara", "Anrufen")
    val importAction = pick("İçe Aktar", "Importieren")
    val importing = pick("İçe aktarılıyor…", "Wird importiert…")
    val imported = pick("İçe aktarıldı", "Importiert")
    val noResults = pick("Sonuç yok", "Keine Ergebnisse")
    val error = pick("Hata", "Fehler")
    val loading = pick("Yükleniyor…", "Lädt…")
    val ok = pick("Tamam", "OK")
    val chooseApp = pick("Uygulama Seç", "App wählen")
    val allApps = pick("Tüm Uygulamalar", "Alle Apps")
    val searchApps = pick("Uygulama ara…", "Apps suchen…")
    val openInSplit = pick("Bölünmüş ekranda aç", "Im Split-Screen öffnen")
    val openFullscreen = pick("Tam ekranda aç", "Im Vollbild öffnen")
    val noLaunchableApps = pick("Başlatılabilir uygulama bulunamadı", "Keine startbaren Apps gefunden")
    val noAppFound = pick("Cihazda uygun uygulama bulunamadı", "Keine passende App gefunden")
    val mediaSessionAccess = pick(
        "Medya bilgisi için bildirim erişimi gerekir; düğmeler aktif medya uygulamasını kontrol eder.",
        "Für Medieninfos ist Benachrichtigungszugriff nötig; Tasten steuern die aktive Medien-App."
    )
    // App Picker Enhancements
    val favorites = pick("Favoriler", "Favoriten")
    val internalTools = pick("Dahili Araçlar", "Interne Tools")
    val longPressToPin = pick("Uzun basarak favorilere ekle", "Lang drücken zum Pinnen")

    // Bluetooth
    val pairedDevices = pick("Eşleştirilmiş Cihazlar", "Gekoppelte Geräte")
    val savedDevices = pick("Kayıtlı Cihazlar", "Gespeicherte Geräte")
    val noSavedDevices = pick("Henüz kayıtlı cihaz yok", "Noch keine Geräte gespeichert")
    val scanAndSave = pick("Tara ve Kaydet", "Suchen und Speichern")
    val openBluetoothSettings = pick("Bluetooth Ayarları", "Bluetooth-Einstellungen")
    val forgetDevice = pick("Unut", "Entfernen")
    val forgetConfirm = pick(
        "Bu cihaz uygulama listesinden ve sistem eşleşmelerinden kaldırılsın mı?",
        "Dieses Gerät aus der App-Liste und den Systemkopplungen entfernen?"
    )
    val forgot = pick("Cihaz kaldırıldı", "Gerät entfernt")
    val unpairFailed = pick(
        "Sistemden kaldırılamadı; sistem Bluetooth ayarlarından kaldırın.",
        "Konnte nicht aus dem System entfernt werden; bitte in den Bluetooth-Einstellungen löschen."
    )
    val notConnected = pick("Bağlı değil", "Nicht verbunden")
    val savedAt = pick("Kayıt", "Gespeichert")
    val lastConnected = pick("Son bağlantı", "Zuletzt verbunden")
    val addDeviceHint = pick(
        "Telefonu sistem Bluetooth ayarlarından eşleştirin; launcher bağlı cihazları otomatik kaydeder.",
        "Koppeln Sie das Telefon in den Systemeinstellungen; der Launcher speichert verbundene Geräte automatisch."
    )
    val bluetoothDisabled = pick("Bluetooth kapalı", "Bluetooth aus")
    val enableBluetooth = pick("Bluetooth'u aç", "Bluetooth einschalten")

    // Contacts
    val importContacts = pick("Rehberi İçe Aktar", "Kontakte importieren")
    val contactsImported = pick("Kişiler içe aktarıldı", "Kontakte importiert")
    val noContacts = pick("Kayıtlı kişi yok. Önce rehberi içe aktarın.", "Keine Kontakte. Bitte zuerst importieren.")
    val searchContacts = pick("Kişi ara…", "Kontakte suchen…")
    val contactsHint = pick(
        "Telefonun rehberi ContactsContract üzerinden okunur; kişiler uygulama içine kaydedilir.",
        "Das Telefonbuch wird über ContactsContract gelesen und in der App gespeichert."
    )
    val importedAt = pick("İçe aktarma", "Importiert")
    val permissionNeeded = pick("Bu işlev için izin gerekli", "Berechtigung erforderlich")
    val callPermissionMissing = pick("Arama izni yok, çevirici açılıyor", "Keine Anrufberechtigung, Wählhilfe wird geöffnet")

    // Admin
    val adminPanel = pick("Yönetici Paneli", "Administratorpanel")
    val adminLogin = pick("Yönetici Girişi", "Administrator-Anmeldung")
    val enterPassword = pick("Şifre girin", "Passwort eingeben")
    val wrongPassword = pick("Hatalı şifre", "Falsches Passwort")
    val defaultPasswordHint = pick("İlk şifre: 1234", "Erstes Passwort: 1234")
    val changePassword = pick("Yönetici Şifresini Değiştir", "Administratorpasswort ändern")
    val currentPassword = pick("Mevcut şifre", "Aktuelles Passwort")
    val newPassword = pick("Yeni şifre", "Neues Passwort")
    val confirmPassword = pick("Yeni şifre (tekrar)", "Neues Passwort (wiederholen)")
    val passwordChanged = pick("Şifre güncellendi (şifreli olarak saklandı)", "Passwort geändert (verschlüsselt gespeichert)")
    val passwordMismatch = pick("Şifreler eşleşmiyor", "Passwörter stimmen nicht überein")
    val minPassword = pick("En az 4 karakter", "Mindestens 4 Zeichen")
    val security = pick("Güvenlik", "Sicherheit")
    val githubIntegration = pick("GitHub Entegrasyonu", "GitHub-Integration")
    val repoAddress = pick("GitHub Deposu (owner/repo)", "GitHub-Repo (owner/repo)")
    val repoHint = pick("ör. hemtacvs/CVS-LAUNCH", "z. B. hemtacvs/CVS-LAUNCH")
    val githubToken = pick("GitHub Token (isteğe bağlı)", "GitHub-Token (optional)")
    val tokenHint = pick("ghp_… (yalnız cihazda şifreli saklanır)", "ghp_… (nur verschlüsselt auf dem Gerät)")
    val saveSettings = pick("Ayarları Kaydet", "Einstellungen speichern")
    val checkUpdates = pick("Güncellemeleri Kontrol Et", "Nach Updates suchen")
    val publishUpdate = pick("Yeni Güncelleme Yayınla", "Neues Update veröffentlichen")
    val releaseVersion = pick("Sürüm etiketi", "Versions-Tag")
    val releaseNotes = pick("Sürüm notları", "Versionshinweise")
    val publishing = pick("Yayınlanıyor…", "Wird veröffentlicht…")
    val published = pick("Güncelleme GitHub'da yayınlandı", "Update auf GitHub veröffentlicht")
    val publishFailed = pick("Yayınlama başarısız", "Veröffentlichung fehlgeschlagen")
    val tokenRequired = pick("Bunun için GitHub token gerekli", "Dafür ist ein GitHub-Token nötig")
    val openGitHub = pick("GitHub'da Aç", "Auf GitHub öffnen")
    val currentVersion = pick("Mevcut sürüm", "Aktuelle Version")
    val latestVersion = pick("Son sürüm", "Neueste Version")
    val upToDate = pick("Uygulama güncel", "App ist aktuell")
    val newVersionAvailable = pick("Yeni sürüm mevcut", "Neue Version verfügbar")
    val downloadAndInstall = pick("İndir ve Kur", "Herunterladen und installieren")
    val downloading = pick("İndiriliyor", "Wird heruntergeladen")
    val downloadFailed = pick("İndirme başarısız", "Download fehlgeschlagen")
    val installStarted = pick("Kurulum başlatıldı", "Installation gestartet")
    val installPermissionNeeded = pick(
        "Kurulum için 'Bilinmeyen uygulamaları yükle' izni gerekli.",
        "Für die Installation ist die Berechtigung 'Unbekannte Apps installieren' nötig."
    )
    val grantInstallPermission = pick("İzin ver", "Berechtigung erteilen")
    val checking = pick("Kontrol ediliyor…", "Wird geprüft…")
    val checkFailed = pick("Güncelleme kontrolü başarısız", "Update-Prüfung fehlgeschlagen")
    val noRelease = pick("Yayınlanmış sürüm bulunamadı", "Keine veröffentlichte Version gefunden")
    val assetsMissing = pick("Sürümde APK dosyası yok", "Keine APK in der Version")
    val otaTitle = pick("OTA Güncelleme", "OTA-Update")
    val otaDesc = pick(
        "GitHub Releases API üzerinden yeni APK sürümü indirilir ve PackageInstaller ile kurulur.",
        "Lädt neue APK-Versionen über die GitHub Releases API und installiert sie mit dem PackageInstaller."
    )
    val publishHint = pick(
        "Sürüm yayınlamak için GitHub token girin. Alternatif: tag push edin; GitHub Actions APK'yı release'e ekler.",
        "Für die Veröffentlichung GitHub-Token eingeben. Alternativ Tag pushen; GitHub Actions hängt die APK an das Release."
    )
    val repoMissing = pick("Önce GitHub deposu ayarlayın", "Zuerst GitHub-Repository festlegen")

    // Permissions / misc
    val bluetoothPermissionNeeded = pick("Bluetooth izni gerekli", "Bluetooth-Berechtigung nötig")
    val locationPermissionNeeded = pick("Hız ve hava durumu için konum izni gerekli", "Für Tempo und Wetter ist Standort nötig")
    val contactPermissionNeeded = pick("Rehber izni gerekli", "Kontaktberechtigung nötig")
    val notifications = pick("Bildirimler", "Benachrichtigungen")
    val appDrawer = pick("UYGULAMALAR", "APPS")
    val pairFirst = pick("Önce bir telefon eşleştirin", "Zuerst ein Telefon koppeln")

    // Voice Assistant
    val voiceListening = pick("Dinliyorum...", "Ich höre zu...")
    val voiceTtsFailed = pick("Sesli asistan başlatılamadı", "Sprachassistent konnte nicht gestartet werden")
    val voicePermissionMic = pick("Mikrofon izni gerekli", "Mikrofonberechtigung erforderlich")
    val voiceFallbackNeeded = pick("Google Ses Tanıma kullanılamıyor, alternatif yöntem deneniyor", "Google Spracherkennung nicht verfügbar, alternative Methode wird versucht")
    val voiceFallbackFailed = pick("Alternatif ses tanıma da başarısız oldu", "Alternative Spracherkennung auch fehlgeschlagen")
    val voiceGreeting = pick("Sizi dinliyorum", "Wie kann ich helfen?")
    val voiceError = pick("Anlayamadım, lütfen tekrar eder misiniz?", "Ich habe das nicht verstanden, bitte wiederholen Sie es.")
    val voiceNavStarting = pick("için rota başlatılıyor", "Route wird gestartet")
    val voiceMusicPlaying = pick("çalınıyor", "wird gespielt")
    val voiceCalling = pick("aranıyor", "wird angerufen")
    val voiceMediaStopped = pick("Müzik durduruldu", "Musik gestoppt")
    val voiceMediaPaused = pick("Müzik duraklatıldı", "Musik pausiert")
    val voiceMediaResumed = pick("Müzik devam ediyor", "Musik fortgesetzt")
    val voiceMediaNext = pick("Sonraki şarkı", "Nächstes Lied")
    val voiceMediaPrevious = pick("Önceki şarkı", "Vorheriges Lied")
    val voiceRadioOpening = pick("Radyo açılıyor", "Radio wird geöffnet")
    val voiceSplitActivating = pick("Ekran ikiye bölünüyor", "Split-Screen wird aktiviert")
    val voiceMergeRestoring = pick("Ekran birleştiriliyor", "Vollbild wird wiederhergestellt")
    val voiceParkSaving = pick("Park yeri kaydediliyor", "Parkposition wird gespeichert")
    val voiceFindCar = pick("Aracınıza rota başlatılıyor", "Navigation zum Auto wird gestartet")
    val voiceSettingsOpening = pick("Ayarlar açılıyor", "Einstellungen werden geöffnet")

    // Radio
    val carFmRadio = pick("Araç Orijinal FM Radyosu", "Fahrzeug‑Original FM Radio")
    val internalFmRadio = pick("Dahili FM Radyo", "Internes FM Radio")
    val internetRadio = pick("İnternet Radyosu", "Internetradio")
    val localUsbPlayer = pick("Dahili &amp; USB Oynatıcı", "Interner &amp; USB Player")
    val fileManager = pick("Dosya Yöneticisi", "Dateimanager")

    // Parking
    val parkSave = pick("Park", "Parken")
    val parkFind = pick("Aracımı Bul", "Auto finden")
    val parkFindShort = pick("Aracım", "Auto")
    val parkTitle = pick("Park / Aracımı Bul", "Parken / Auto finden")
    val parkSaved = pick("Park yeri kaydedildi", "Parkposition gespeichert")
    val parkCleared = pick("Park yeri silindi", "Parkposition gelöscht")
    val parkNoGps = pick("GPS konumu alınamadı, kayıt yapılmadı", "GPS-Position nicht verfügbar, nichts gespeichert")
    val parkNoPermission = pick("Konum izni gerekli", "Standortberechtigung erforderlich")
    val parkGo = pick("Araca Git", "Zum Auto")
    val parkUpdate = pick("Konumu Güncelle", "Position aktualisieren")
    val parkDelete = pick("Sil", "Löschen")
    val parkSavedAt = pick("Park edildi: ", "Geparkt: ")
    val noNavigationApp = pick("Navigasyon uygulaması bulunamadı", "Keine Navigations-App gefunden")
    val locationNotReady = pick("GPS sinyali bekleniyor…", "GPS-Signal wird gesucht…")

    // Navigation App Picker
    val naviAppPickerTitle = pick("Navigasyon Uygulaması Seç", "Navigations-App wählen")
    val naviAppPickerSubtitle = pick("Hedefe gitmek için bir navigasyon uygulaması seçin", "Wählen Sie eine Navigations-App für das Ziel")
    val allAppsOption = pick("Tüm Uygulamalardan Seç", "Aus allen Apps wählen")
    val openInSideScreen = pick("Yan Ekranda Aç", "Im Nebeneinander öffnen")
    val openInSideScreenHint = pick(
        "Seçilen navigasyonu yan pencerede (split-screen) başlat. Cihaz desteklemiyorsa tam ekran açılır.",
        "Startet die gewählte Navigation im Split-Screen. Falls nicht unterstützt, wird Vollbild verwendet."
    )
    val sideScreenNotSupported = pick(
        "Cihaz yan pencereyi desteklemiyor; tam ekran açıldı.",
        "Gerät unterstützt kein Nebeneinander; Vollbild geöffnet."
    )

    // Return to Phone
    val returnToPhone = pick("Telefona Dön", "Zum Telefon")
    val returnToPhoneDesc = pick("Sistem ana ekranına dön", "Zum System-Startbildschirm")

    // Car Logo Selector
    val carLogo = pick("Araç Amblemi", "Fahrzeug‑Emblem")
    val selectCarLogo = pick("Araç Amblemi Seç", "Fahrzeug‑Emblem wählen")
    val carLogoFolder = pick("Logo Klasörü Seç", "Logo‑Ordner wählen")
    val pickFromGallery = pick("Galeriden Kendi Logonu Seç", "Eigenes Logo aus Galerie wählen")
    val defaultLogo = pick("Varsayılan", "Standard")
    val noLogo = pick("Yok", "Keins")
    val searchLogos = pick("Logo ara…", "Logos suchen…")
    val noLogosInFolder = pick("Klasörde logo bulunamadı", "Keine Logos im Ordner gefunden")
    val selectLogoFolderPrompt = pick("Logo dosyalarının olduğu klasörü seçin (PNG, JPG, WebP)", "Ordner mit Logo‑Dateien wählen (PNG, JPG, WebP)")
    val logoFolderSelected = pick("Logo klasörü seçildi", "Logo‑Ordner ausgewählt")
    val logoSelected = pick("Logo seçildi", "Logo ausgewählt")
    val logoCleared = pick("Logo kaldırıldı", "Logo entfernt")

    // Media Player
    val mediaPlayer = pick("Medya Oynatıcı", "Medienplayer")
    val selectMediaSource = pick("Medya Kaynağı Seç", "Medienquelle wählen")
    val phoneFiles = pick("Telefon Dosyaları", "Telefon‑Dateien")
    val usbOtg = pick("USB / OTG", "USB / OTG")
    val filesShort = pick("Dosyalar", "Dateien")
    val usbShort = pick("USB", "USB")
    val sourcePhone = pick("Telefon", "Telefon")
    val sourceUsb = pick("USB", "USB")
    val playlist = pick("Parça Listesi", "Titelliste")
    val centerMediaHint = pick(
        "Alt bardan Telefon Dosyaları veya USB / OTG seçin",
        "Unten Telefon-Dateien oder USB / OTG wählen"
    )
    val mediaQueueEmpty = pick("Parça listesi boş", "Titelliste leer")
    val usbReselect = pick("USB yeniden seç", "USB erneut wählen")
    val usbFolderChange = pick("Klasör Değiştir", "Ordner ändern")
    val usbScanning = pick("USB taranıyor…", "USB wird gescannt…")
    val usbNoMedia = pick("USB bellekte ses/video bulunamadı", "Keine Audio/Video-Dateien auf dem USB-Stick")
    val mediaReadError = pick("Dosya okunamadı, yeniden seçin", "Datei nicht lesbar, bitte neu wählen")
    val noMediaSelected = pick("Medya seçilmedi", "Keine Medien ausgewählt")
    val playingVideo = pick("Video oynatılıyor…", "Video wird wiedergegeben…")
    val playingAudio = pick("Ses oynatılıyor…", "Audio wird wiedergegeben…")
    val youtube = pick("YouTube", "YouTube")
    val netflix = pick("Netflix", "Netflix")
    val webFallbackNote = pick(
        "Uygulama yüklü değil; web görünümü açıldı. DRM/oturum nedeniyle oynatma kısıtlı olabilir.",
        "App nicht installiert; Web-Ansicht geöffnet. Wiedergabe kann wegen DRM/Sitzung eingeschränkt sein."
    )
    val openInBrowser = pick("Web'de Aç", "Im Web öffnen")
    val openInApp = pick("Uygulamada Aç", "In App öffnen")
    val searchYoutube = pick("YouTube'da ara…", "Auf YouTube suchen…")
    val youtubeList = pick("Liste", "Liste")
    val youtubeAppShort = pick("Uyg.", "App")
    val youtubeSearchHint = pick(
        "Bir arama yazın ve Ara'ya dokunun; sonuçlar burada listelenir.",
        "Suchbegriff eingeben und Suchen antippen; die Treffer erscheinen hier."
    )
    val webLoadError = pick("Sayfa yüklenemedi", "Seite konnte nicht geladen werden")
    val webSslError = pick("Güvenli bağlantı kurulamadı", "Sichere Verbindung fehlgeschlagen")
    // previous, next, playPause already defined above in Media section
    val play = pick("Oynat", "Abspielen")
    val pause = pick("Duraklat", "Pause")

    // Car Brands
    val brandMercedes = pick("Mercedes", "Mercedes")
    val brandBmw = pick("BMW", "BMW")
    val brandVw = pick("Volkswagen", "Volkswagen")
    val brandAudi = pick("Audi", "Audi")
    val brandOpel = pick("Opel", "Opel")
    val brandFord = pick("Ford", "Ford")
    val brandRenault = pick("Renault", "Renault")
    val brandToyota = pick("Toyota", "Toyota")
    val brandHyundai = pick("Hyundai", "Hyundai")
    val brandSeat = pick("Seat", "Seat")
    val brandSkoda = pick("Skoda", "Skoda")
    val brandFiat = pick("Fiat", "Fiat")
    val brandPeugeot = pick("Peugeot", "Peugeot")
    val brandVolvo = pick("Volvo", "Volvo")

    // Onboarding
    val onboardingTitle = pick("CVS Launcher'a Hoş Geldiniz", "Willkommen bei CVS Launcher")
    val onboardingDesc = pick("İlk açılışta bu ayarları yapmanız önerilir:", "Beim ersten Start werden diese Einstellungen empfohlen:")
    val onboardingLocation = pick("Konum İzni", "Standortberechtigung")
    val onboardingLocationDesc = pick("GPS hızı ve park yeri için gerekli", "Für GPS-Geschwindigkeit und Parkposition erforderlich")
    val onboardingLocationButton = pick("İzin Ver", "Erlauben")
    val onboardingMultiWindow = pick("Çoklu Pencere Ayarı", "Multi-Window-Einstellung")
    val onboardingMultiWindowDesc = pick("Ekran bölme (split-screen) için etkinleştirin", "Für Split-Screen aktivieren")
    val onboardingMultiWindowButton = pick("Ayarı Aç", "Einstellung öffnen")
    val onboardingNavi = pick("Navigasyon Uygulaması", "Navigations-App")
    val onboardingNaviDesc = pick("Yan ekranda açılacak navigasyonu seçin", "Wählen Sie die App für den Seitenscreen")
    val onboardingNaviButton = pick("Navigasyon Seç", "Navigation wählen")
    val onboardingDontShowAgain = pick("Bir daha gösterme", "Nicht wieder anzeigen")
    val onboardingDone = pick("Tamam", "Fertig")

    // Split screen button
    val splitScreenShort = pick("Ekran Böl", "Bildschirm teilen")

    fun weatherText(code: Int?): String = when (code) {
        null -> weatherUnknown
        0 -> weatherClear
        1, 2 -> weatherPartly
        3 -> weatherCloudy
        45, 48 -> weatherFog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> weatherRain
        71, 73, 75, 77, 85, 86 -> weatherSnow
        95, 96, 99 -> weatherStorm
        else -> weatherUnknown
    }
}

val LocalStrings = staticCompositionLocalOf { Strings(Lang.TR) }
