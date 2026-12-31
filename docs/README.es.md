# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

Aplicación de solo lectura que muestra el estado de carga de tu Galaxy y qué controles están limitando la velocidad de carga. No modifica ajustes de carga ni protecciones térmicas.

## Requisitos e instalación

Requiere Android 15 (API 35) o superior (`minSdk = 35`, `targetSdk = 37`).

1. Instala el APK firmado desde [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) o [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases).
2. Abre la app para ver información básica de batería de Android sin necesidad de root.
3. Para consultar temperaturas detalladas, controles y tablas de configuración, pulsa **Conectar con root** y concede acceso en tu gestor root. No requiere Xposed/Vector ni reiniciar.

Las lecturas disponibles dependen del modelo y firmware del Galaxy; nunca se rellenan datos faltantes con valores de otro dispositivo.

## Qué muestra

- **Motivo de velocidad de carga**: distingue el control térmico reportado por el controlador, el límite de corriente coincidente con la carga por etapas y el modo de voltaje constante (CV) en carga directa, etiquetando los motivos inferidos.
- **Batería y temperaturas**: potencia neta en el lado de la batería, voltaje, corriente, nivel y temperaturas de batería, LRP, CI de carga, USB y otros sensores.
- **Controles de carga**: estado y etapa de carga directa, límite de corriente de entrada (ICL), límite de corriente de batería (FCC), votos activos y selecciones del controlador.
- **Ajustes térmicos**: umbrales de activación y recuperación y comparación de pantalla encendida/apagada en tablas LRP como 45 W y 60 W.
- **Ajustes de carga**: búsqueda por nombre, descripción, unidad o valor e inspección de los bytes originales.
- **Historial**: gráficas con hasta 360 muestras de potencia neta y temperatura de la sesión actual con opción de **Exportar JSON**.

## Apariencia y licencias

Incluye temas claro y oscuro de Material 3 con interruptor **Material You** en la pestaña **Información**, así como **Licencias de código abierto** a pantalla completa con búsqueda y copia.

## Idiomas compatibles

La aplicación admite por completo los 10 idiomas siguientes. En Android 13 y posteriores, también puedes elegir el idioma de forma independiente en **Ajustes → Aplicaciones → Galaxy Charge Monitor → Idioma**.

- Inglés (`en`)
- Japonés (`ja`)
- Coreano (`ko`)
- Chino simplificado (`zh-CN`)
- Chino tradicional (`zh-TW`)
- Ruso (`ru`)
- Portugués (Brasil) (`pt-BR`)
- Indonesio (`id`)
- Turco (`tr`)
- Español (`es`)

## Interpretación, energía y datos

- Voltaje × corriente de la batería indica la potencia neta que entra o sale de la batería, distinta de la entrada USB o la lectura en el cargador; ICL y FCC son límites configurados, no corriente medida.
- La monitorización funciona solo en primer plano, sin servicios persistentes ni WakeLock; cuando no está cargando, el intervalo mínimo es de 10 segundos.
- No tiene permiso de red; el archivo temporal de **Exportar JSON** se elimina tras transferirlo o cancelar. Nunca escribe en controles de carga ni ajustes del sistema.

## APK de lanzamiento y desarrollo

El APK de lanzamiento se mantiene ligero mediante R8, compresión DEX, exclusión de metadatos innecesarios, inclusión únicamente de los 10 idiomas admitidos y firma V2/V3.

Para compilación, verificación y firma, consulta la [guía de desarrollo](DEVELOPMENT.md) y el [entorno de compilación](build-environment.md). Informa de problemas en [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues).

Publicado bajo [MIT License](../LICENSE). No es una aplicación oficial de Samsung.

[Catálogo de aplicaciones OneUI Mods](https://github.com/OneUI-Mods)

## Apoya el desarrollo

Si este proyecto te resulta útil, puedes apoyar mi trabajo a través de [GitHub Sponsors](https://github.com/sponsors/ryuya0124).

[![Apoya el desarrollo](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
