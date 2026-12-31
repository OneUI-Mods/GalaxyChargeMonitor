# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

Aplicativo somente leitura que mostra o status de carregamento do seu Galaxy e quais controles estão limitando a velocidade de carga. Não altera configurações de carga nem proteções térmicas.

## Requisitos e configuração

Requer Android 15 (API 35) ou superior (`minSdk = 35`, `targetSdk = 37`).

1. Instale o APK assinado pelo [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) ou [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases).
2. Abra o app para ver informações básicas da bateria fornecidas pelo Android sem precisar de root.
3. Para temperaturas detalhadas, controles e tabelas de configuração, toque em **Conectar com root** e conceda acesso no gerenciador de root. Não requer Xposed/Vector nem reinicialização.

Os dados disponíveis dependem do modelo e firmware do Galaxy; valores indisponíveis nunca são preenchidos com dados de outro aparelho.

## O que é exibido

- **Motivo da velocidade de carga**: diferencia controle térmico reportado pelo driver, limite de corrente da bateria alinhado ao carregamento em estágios e modo de tensão constante (CV) no carregamento direto, sinalizando inferências.
- **Bateria e temperaturas**: potência líquida no lado da bateria, tensão, corrente, carga e temperaturas da bateria, LRP, CI carregador, USB e outros sensores.
- **Controles de carga**: estado e estágio do carregamento direto, limite de corrente de entrada (ICL), limite de corrente da bateria (FCC), votos ativos e escolhas do driver.
- **Configurações térmicas**: temperaturas de ativação e recuperação e comparação de tela ligada/desligada em tabelas LRP como 45 W e 60 W.
- **Configurações de carga**: busca por nome, descrição, unidade ou valor com visualização dos bytes originais.
- **Histórico**: gráficos com até 360 amostras de potência líquida e temperatura da sessão atual, com opção de **Exportar JSON**.

## Aparência e licenças

Oferece temas claro e escuro em Material 3 com **Material You** na aba **Informações**, além de **Licenças de código aberto** em tela cheia com busca e cópia.

## Idiomas suportados

O aplicativo oferece suporte completo aos 10 idiomas abaixo. No Android 13 e superior, você também pode definir o idioma individualmente em **Configurações → Aplicativos → Galaxy Charge Monitor → Idioma**.

- Inglês (`en`)
- Japonês (`ja`)
- Coreano (`ko`)
- Chinês simplificado (`zh-CN`)
- Chinês tradicional (`zh-TW`)
- Russo (`ru`)
- Português (Brasil) (`pt-BR`)
- Indonésio (`id`)
- Turco (`tr`)
- Espanhol (`es`)

## Interpretação, energia e dados

- Tensão × corrente da bateria corresponde à potência líquida da bateria, diferente da potência de entrada USB ou medida no carregador; ICL e FCC são limites configurados, não corrente real.
- O monitoramento ocorre apenas em primeiro plano, sem serviço persistente nem WakeLock; sem carregar, o intervalo mínimo é de 10 segundos.
- Não possui permissão de rede; o arquivo temporário de **Exportar JSON** é apagado após a transferência ou cancelamento. Nunca grava em controles de carga ou configurações do sistema.

## APK de lançamento e desenvolvimento

O APK de lançamento permanece compacto usando R8, compressão de DEX, exclusão de metadados desnecessários, filtragem para os 10 idiomas suportados e assinatura V2/V3.

Para compilação, verificação e assinatura, consulte o [guia de desenvolvimento](DEVELOPMENT.md) e o [ambiente de compilação](build-environment.md). Relate problemas em [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues).

Distribuído sob a [MIT License](../LICENSE). Este não é um aplicativo oficial da Samsung.

[Catálogo de aplicativos OneUI Mods](https://github.com/OneUI-Mods)

## Apoie o desenvolvimento

Se este projeto é útil para você, considere apoiar meu trabalho pelo [GitHub Sponsors](https://github.com/sponsors/ryuya0124).

[![Apoie o desenvolvimento](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
