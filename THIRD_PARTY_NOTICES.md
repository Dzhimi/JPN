# Third-Party Notices / Уведомления о сторонних компонентах

## English

JPN uses and incorporates open-source software, libraries, services, and data developed by third-party authors and projects. Each component remains subject to its own copyright notices and license terms. This document identifies important upstream projects; it is not a substitute for the license files distributed with those projects and is not represented as an exhaustive software bill of materials.

### Core components

#### Xray-core
- Project: https://github.com/XTLS/Xray-core
- License: Mozilla Public License 2.0 (MPL-2.0)
- Role: proxy and networking core.

#### libXray
- Project: https://github.com/XTLS/libXray
- License: MIT
- Role: integration of Xray functionality into the Android application.
- Build revision: `5a0f7d8d1c28b34afb5727b04b26a10f6dbac7e3`.

#### VK TURN Proxy Core
- Project: https://github.com/cacggghp/vk-turn-proxy
- License: GNU General Public License v3.0 (GPL-3.0)
- Upstream revision: `e8a96967dc66f3dbd631596ea6a8b9fe03f9be69`.
- Role: TURN functionality integrated into JPN.
- The core has been substantially adapted by **Alex Dzh** for JPN. JPN-specific build-time modifications are maintained in `tools/turn-core-patch/`.
- The Android build workflow checks out the pinned upstream source, applies the JPN patcher, builds the ARM64 executable, and packages it in the application.
- The upstream license text is included in the APK at `assets/licenses/turn-core-GPL-3.0.txt`.

To inspect the corresponding TURN source, check out the pinned upstream revision and apply the patcher from this repository. The workflow `.github/workflows/android.yml` documents the build steps.

#### WireGuard
- Project: https://github.com/WireGuard/wireguard-go
- License: MIT
- Role: WireGuard tunnel functionality.

### Additional libraries and components

The application and its bundled networking components use additional third-party libraries. Important upstream projects include:

- https://github.com/bogdanfinn/tls-client
- https://github.com/bogdanfinn/fhttp
- https://github.com/pion/turn
- https://github.com/pion/dtls
- https://github.com/pion/stun
- https://github.com/gorilla/websocket
- https://github.com/google/uuid
- https://github.com/miekg/dns
- https://github.com/cbeuw/connutil
- https://github.com/xtaci/kcp-go
- https://github.com/xtaci/smux
- https://github.com/MetaCubeX/geo
- https://github.com/MetaCubeX/geoip
- https://github.com/MetaCubeX/geo-site

The upstream license and copyright notices for each dependency must be retained as required by its license. Refer to the relevant upstream repository and the pinned dependency versions used by the build.

**License note — tls-client:** the upstream `tls-client` repository's license file contains a BSD-4-Clause-style license with an advertising clause and additional conditions. Its use in the TURN component is disclosed here. Compatibility of those terms with the project's GPL-3.0 licensing has not been established by this notice; the upstream license text and conditions must not be omitted or misrepresented.

### Android libraries and services

JPN also uses Android libraries and platform services, including:

- AndroidX WorkManager — Apache License 2.0.
- AndroidX WebKit — Apache License 2.0.
- Google Play Services Code Scanner — subject to the applicable Google Play services terms and notices.

Their respective upstream notices and applicable terms remain in effect.

### GeoIP and GeoSite data

JPN downloads GeoIP and GeoSite database files from:

https://github.com/Loyalsoldier/v2ray-rules-dat

These are third-party data files. Their provenance, attribution, and licensing terms may differ from the license applicable to JPN source code. Users should consult the upstream project and the notices accompanying the data files.

### Copyright and redistribution

All third-party components remain the property of their respective copyright holders. Their inclusion in JPN does not transfer ownership to the JPN project.

Redistribution of JPN, including bundled third-party components, must comply with the applicable license terms and preserve required notices. In particular, redistribution of builds containing the GPL-3.0 TURN core must satisfy the corresponding source and other requirements of GPL-3.0.

---

## Русский

JPN использует и включает в себя программное обеспечение с открытым исходным кодом, библиотеки, сервисы и данные, разработанные сторонними авторами и проектами. Каждый компонент продолжает распространяться на условиях собственной лицензии и с сохранением соответствующих уведомлений об авторских правах. Этот документ перечисляет важные сторонние проекты; он не заменяет файлы лицензий, распространяемые вместе с этими проектами, и не является исчерпывающим перечнем всех программных зависимостей.

### Основные компоненты

#### Xray-core
- Проект: https://github.com/XTLS/Xray-core
- Лицензия: Mozilla Public License 2.0 (MPL-2.0)
- Назначение: прокси- и сетевое ядро.

#### libXray
- Проект: https://github.com/XTLS/libXray
- Лицензия: MIT
- Назначение: интеграция функциональности Xray в Android-приложение.
- Версия исходного кода для сборки: `5a0f7d8d1c28b34afb5727b04b26a10f6dbac7e3`.

#### VK TURN Proxy Core
- Проект: https://github.com/cacggghp/vk-turn-proxy
- Лицензия: GNU General Public License версии 3.0 (GPL-3.0)
- Используемая версия: `e8a96967dc66f3dbd631596ea6a8b9fe03f9be69`.
- Назначение: TURN-функциональность, интегрированная в JPN.
- Ядро было существенно адаптировано **Alex Dzh** для JPN. Изменения, применяемые при сборке специально для JPN, находятся в `tools/turn-core-patch/`.
- Сценарий сборки Android получает закреплённую версию исходного кода, применяет патчи JPN, собирает ARM64-исполняемый файл и включает его в приложение.
- Текст оригинальной лицензии включается в APK по пути `assets/licenses/turn-core-GPL-3.0.txt`.

Чтобы получить соответствующий исходный код TURN, необходимо checkout-нуть указанную версию upstream-проекта и применить патчер из этого репозитория. Этапы сборки описаны в `.github/workflows/android.yml`.

#### WireGuard
- Проект: https://github.com/WireGuard/wireguard-go
- Лицензия: MIT
- Назначение: функциональность WireGuard-туннелей.

### Дополнительные библиотеки и компоненты

Приложение и включённые в него сетевые компоненты используют дополнительные сторонние библиотеки. Среди важных upstream-проектов:

- https://github.com/bogdanfinn/tls-client
- https://github.com/bogdanfinn/fhttp
- https://github.com/pion/turn
- https://github.com/pion/dtls
- https://github.com/pion/stun
- https://github.com/gorilla/websocket
- https://github.com/google/uuid
- https://github.com/miekg/dns
- https://github.com/cbeuw/connutil
- https://github.com/xtaci/kcp-go
- https://github.com/xtaci/smux
- https://github.com/MetaCubeX/geo
- https://github.com/MetaCubeX/geoip
- https://github.com/MetaCubeX/geo-site

Оригинальные лицензии и уведомления об авторских правах каждой зависимости должны сохраняться в объёме, предусмотренном соответствующей лицензией. Следует обращаться к соответствующим upstream-репозиториям и закреплённым в сборке версиям зависимостей.

**Примечание о лицензии tls-client:** файл лицензии upstream-проекта `tls-client` содержит текст, основанный на BSD-4-Clause, с рекламной оговоркой и дополнительными условиями. Использование этой библиотеки в TURN-компоненте раскрыто в данном документе. Совместимость этих условий с лицензированием проекта по GPL-3.0 данным уведомлением не устанавливается; оригинальный текст лицензии и её условия нельзя опускать или представлять неверно.

### Библиотеки и сервисы Android

JPN также использует библиотеки и сервисы Android, включая:

- AndroidX WorkManager — Apache License 2.0.
- AndroidX WebKit — Apache License 2.0.
- Google Play Services Code Scanner — распространяется с учётом применимых условий и уведомлений Google Play services.

Соответствующие оригинальные уведомления и условия продолжают действовать.

### Данные GeoIP и GeoSite

JPN загружает файлы баз GeoIP и GeoSite из проекта:

https://github.com/Loyalsoldier/v2ray-rules-dat

Это сторонние файлы данных. Их происхождение, требования к указанию авторства и условия лицензирования могут отличаться от лицензии исходного кода JPN. Пользователям следует ознакомиться с upstream-проектом и уведомлениями, сопровождающими файлы данных.

### Авторские права и распространение

Все сторонние компоненты остаются собственностью соответствующих правообладателей. Их включение в JPN не означает передачи прав собственности проекту JPN.

Распространение JPN, включая сборки со сторонними компонентами, должно соответствовать применимым условиям лицензий и сохранять необходимые уведомления. В частности, распространение сборок, содержащих TURN-ядро под GPL-3.0, должно выполнять требования GPL-3.0 к предоставлению соответствующего исходного кода и прочие применимые требования.
