# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

Galaxy cihazınızın şarj durumunu ve şarj hızını hangi kontrollerin sınırladığını gösteren salt okunur bir uygulamadır. Şarj ayarlarını veya termal korumayı değiştirmez.

## Gereksinimler ve Kurulum

Android 15 (API 35) veya üzeri gerektirir (`minSdk = 35`, `targetSdk = 37`).

1. [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) veya [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases) üzerinden imzalı sürüm APK’sını yükleyin.
2. Root erişimi olmadan da Android’in sağladığı temel pil bilgilerini görebilirsiniz.
3. Ayrıntılı sıcaklık, kontrol ve ayar tabloları için **Root ile bağlan** seçeneğine dokunun ve root yöneticinizde izin verin. Xposed/Vector kaydı veya yeniden başlatma gerekmez.

Kullanılabilir veriler Galaxy modeline ve ürün yazılımına bağlıdır; okunamayan değerler başka cihazların verileriyle doldurulmaz.

## Neleri Gösterir?

- **Şarj hızı nedeni**: sürücünün bildirdiği termal kontrolü, kademeli şarjla eşleşen pil akım sınırını ve doğrudan şarjda sabit voltaj (CV) modunu ayırır; çıkarımsal nedenleri etiketler.
- **Pil ve sıcaklıklar**: pil tarafı net güç, voltaj, akım, şarj düzeyi ile pil, LRP, şarj entegresi, USB ve diğer sensör sıcaklıkları.
- **Şarj kontrolleri**: doğrudan şarj durumu ve kademesi, giriş akım sınırı (ICL), pil akım sınırı (FCC), etkin kontrol oyları ve sürücü seçimleri.
- **Termal ayarlar**: etkinleşme/toparlanma sıcaklıkları ile 45 W ve 60 W gibi LRP tablolarında ekran açık/kapalı karşılaştırması.
- **Şarj ayarları**: ad, açıklama, birim veya değere göre arama ve ham baytları inceleme.
- **Geçmiş**: mevcut oturumda 360 örneğe kadar net güç ve sıcaklık grafiği ve **JSON dışa aktar** özelliği.

## Görünüm ve Lisanslar

Material 3 açık/koyu tema ve **Bilgi** sekmesinde **Material You** dinamik renk anahtarı sunar; **Açık kaynak lisansları** ekranında tam ekran arama ve kopyalama yapılabilir.

## Desteklenen Diller

Uygulama aşağıdaki 10 dili tam olarak destekler. Android 13 ve sonrasında Android’in uygulama başına dil ayarlarından (**Ayarlar → Uygulamalar → Galaxy Charge Monitor → Dil**) uygulama dilini bağımsız olarak seçebilirsiniz.

- İngilizce (`en`)
- Japonca (`ja`)
- Korece (`ko`)
- Basitleştirilmiş Çince (`zh-CN`)
- Geleneksel Çince (`zh-TW`)
- Rusça (`ru`)
- Portekizce (Brezilya) (`pt-BR`)
- Endonezce (`id`)
- Türkçe (`tr`)
- İspanyolca (`es`)

## Değerlerin Anlamı, Güç ve Veri

- Pil voltajı × akım, pile giren/çıkan net güçtür; USB giriş gücü veya şarj aleti ölçümünden farklıdır. ICL ve FCC ölçülen akım değil yapılandırılmış sınırlardır.
- İzleme yalnızca uygulama ön plandayken çalışır; kalıcı servis veya WakeLock kullanmaz. Şarj edilmiyorken örnekleme aralığı en az 10 saniyedir.
- Ağ izni yoktur; **JSON dışa aktar** geçici dosyası kopyalama veya iptal sonrasında silinir. Hiçbir sistem veya şarj ayarına yazma yapmaz.

## Sürüm APK’sı ve Geliştirme

Sürüm APK’sı R8 küçültme, DEX sıkıştırma, gereksiz meta veri temizliği, yalnızca desteklenen 10 dilin dâhil edilmesi ve V2/V3 imzalama ile kompakt tutulur.

Derleme, doğrulama ve imzalama için [geliştirici kılavuzuna](DEVELOPMENT.md) ve [derleme ortamına](build-environment.md) bakın. Sorunları [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues) üzerinden bildirin.

[MIT License](../LICENSE) altında sunulur. Resmî bir Samsung uygulaması değildir.

[OneUI Mods uygulama kataloğu](https://github.com/OneUI-Mods)

## Geliştirmeye destek olun

Bu projeyi yararlı bulduysanız çalışmalarıma [GitHub Sponsors](https://github.com/sponsors/ryuya0124) üzerinden destek olabilirsiniz.

[![Geliştirmeye destek olun](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
