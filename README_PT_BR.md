<h1 align="center">ZenithW Android</h1>

<p align="center">Salve suas mídias. Sem complicação.<br>Baixador de mídia Android de código aberto com ferramentas locais de processamento.</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2"><img src="https://img.shields.io/badge/Vers%C3%A3o-3.1.2-2563EB?style=flat-square" alt="Versão 3.1.2"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**Idiomas do README:** [English](README.md) · [Türkçe](tr-readme.md) · [Deutsch](README_DE.md) · [Français](README_FR.md) · [Русский](README_RU.md) · [Tiếng Việt](README_VI.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Azərbaycan dili](README_AZ.md) · [हिन्दी](README_HI.md) · [Português (Brasil)](README_PT_BR.md) · [Español](README_ES.md) · [Bahasa Indonesia](README_ID.md)

---

ZenithW Android é um aplicativo nativo para Android desenvolvido com **Kotlin e Jetpack Compose**. Ele usa yt-dlp para baixar vídeos e áudios de fontes compatíveis e FFmpeg para processar, diretamente no dispositivo, os arquivos de mídia escolhidos por você. Os downloads usam a própria conexão de rede do dispositivo.

## Principais recursos

- **Download de vídeo e áudio:** escolha formatos, resoluções, qualidade de áudio e codecs realmente oferecidos pela fonte.
- **Playlists e fila:** adicione vários links, selecione itens individuais de playlists e gerencie prioridades e downloads simultâneos.
- **Legendas e metadados:** baixe legendas disponíveis, inclusive automáticas quando fornecidas pela fonte; incorpore capas, capítulos e metadados compatíveis.
- **SponsorBlock:** processamento opcional de categorias de segmentos patrocinados quando os dados da fonte estiverem disponíveis.
- **Ferramentas locais de mídia:** remux de MP4/MKV, silenciar e cortar vídeos, extrair áudio e criar GIFs e WebP animados.
- **Ferramentas de legenda:** converter SRT/VTT, ajustar sincronização, adicionar faixas compatíveis ou gravar legendas no vídeo quando houver encoder/filtro disponível.
- **Biblioteca:** pesquisa, filtros, favoritos, coleções, compartilhamento, exportação e histórico.
- **Configurações:** perfis de download, sugestões opcionais do Smart Mode, nomes de arquivos, rede e temas.
- **Sessões:** importe cookies no formato Netscape ou salve uma sessão do navegador. Os dados da sessão são criptografados pelo Android Keystore.

### Novidades da versão 3.1.2
- Painel de download mais simples e entrada de vários links.
- Conversão e redimensionamento de imagens, além de mais contêineres para remux compatível.
- Transferência de metadados mais rápida e cookies limitados à fonte correspondente.
- A busca por atualizações baixa a versão oficial e abre o instalador Android.

## Privacy

Não é necessário ter uma conta ZenithW. O aplicativo não inclui anúncios nem SDKs de analytics e não depende de um serviço pago de download em nuvem da ZenithW. Os downloads usam a conexão do próprio dispositivo; o processamento local de mídia acontece no aparelho. Mantenha cookies e dados de sessão em sigilo.

## Download e instalação

Acesse a [versão mais recente no GitHub](https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2) e baixe o APK correspondente à arquitetura do seu dispositivo. Requer **Android 7.0 ou superior (API 24+)**.

- `arm64-v8a`: a maioria dos celulares e tablets Android modernos.
- `armeabi-v7a`: dispositivos ARM de 32 bits compatíveis.
- `x86_64`: dispositivos e emuladores x86-64 compatíveis.

Confira o SHA-256 do APK usando o arquivo `SHA256SUMS.txt` incluído na versão.

## Idiomas do aplicativo

A interface do aplicativo oferece atualmente **turco, inglês, alemão, francês e russo**. A existência deste README em português não significa que a interface do app já esteja traduzida para português. O idioma da documentação e o idioma disponível dentro do aplicativo são coisas diferentes.

## Limitações

Os formatos disponíveis dependem da fonte e das regras de acesso. Streams protegidos por DRM não são compatíveis e não há garantia de que todos os links funcionarão. A compatibilidade nativa completa com dispositivos que usam **páginas de memória de 16 KB** ainda não foi verificada. O corte por cópia de stream depende de keyframes; cortes precisos exigem reencodificação.

## Compilar a partir do código-fonte

Requer JDK 17, Android SDK Platform 36 e Build Tools 36.0.0.

```bash
python3 scripts/package_native_curl.py
./gradlew --no-daemon :app:assembleDebug
```

[Código-fonte no GitHub](https://github.com/boranseasonnew/zenithw-android) · [Versões](https://github.com/boranseasonnew/zenithw-android/releases) · [Relatar um problema](https://github.com/boranseasonnew/zenithw-android/issues)

O projeto é distribuído sob a licença **AGPL-3.0-only**. Componentes de terceiros mantêm suas próprias licenças; consulte [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Baixe somente conteúdo que você possui ou tem autorização para salvar.
