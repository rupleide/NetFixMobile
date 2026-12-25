package com.rupleide.netfix.core.whatsnew

enum class WhatsNewTarget { None, Help, YoutubeTab, TelegramTab, SettingsLaunch, SettingsDns, SettingsLook, SettingsTop, SettingsCompat }

data class WhatsNewItem(
    val id: String,
    val title: String,
    val text: String,
    val target: WhatsNewTarget = WhatsNewTarget.None,
    val openLabel: String = "Открыть"
)

data class WhatsNewRelease(val version: String, val items: List<WhatsNewItem>)

object WhatsNewIds {
    const val HELP = "help"
    const val AI_APPS = "ai_apps"
    const val SCAN = "scan_video"
    const val TV = "tv"
    const val TUNNEL_DNS = "tunnel_dns"
    const val SECURE_DNS = "secure_dns"
    const val CF_SERVERS = "cf_servers"
    const val SORTING = "sorting"
    const val COMPAT = "compat"
    const val DISCORD = "discord_scan"
    const val TELEGRAM = "telegram_stable"
    const val ROOT = "root_mode"
    const val HOME = "home_status"
    const val CLOUDFLARE = "cf_unfreeze"
    const val YOUTUBE_APP = "youtube_app"
    const val BACKUP = "backup_settings"
    const val POLISH = "polish"
    const val BATTERY = "battery_saver"
    const val VIDEO_START = "video_fast_start"
    const val WHATS_NEW = "whats_new"
    const val TG_DIRECT = "tg_direct"
    const val TG_BLOCKS = "tg_blocks"
    const val TG_WAKE = "tg_wake"
    const val TG_DC_ADDRESSES = "tg_dc_addresses"
    const val HELP_TELEGRAM = "help_telegram"
    const val FIXES_106 = "fixes_106"
    const val TG_NO_POPUP = "tg_no_popup"
    const val TG_FAILOVER = "tg_failover"
    const val TG_STALE_PROXY = "tg_stale_proxy"
    const val CLEAN_UPDATE = "clean_update"
    const val AI_DNS = "ai_dns"
    const val FIXES_107 = "fixes_107"
    const val VIDEO_107 = "video_107"
    const val VIDEO_FALLBACK_107 = "video_fallback_107"
    const val TV_REMOTE_107 = "tv_remote_107"
    const val RECONNECT_107 = "reconnect_107"
    const val PLAY_PROTECT_107 = "play_protect_107"
    const val SHARE_107 = "share_strategy_107"
    const val COMMUNITY_107 = "community_strategies_107"
    const val TV_YOUTUBE_107 = "tv_youtube_107"
    const val TG_RECONNECT_107 = "tg_reconnect_107"
    const val ROUTE_108 = "route_108"
    const val BREAK_108 = "break_108"
    const val AI_108 = "ai_108"
    const val SCAN_108 = "scan_108"
    const val WATCH_108 = "watch_108"
    const val SITES_108 = "sites_108"
    const val CODE_108 = "code_108"
    const val NEW_YEAR_108 = "new_year_108"
    const val DNS_108 = "dns_108"
    const val HELP_108 = "help_108"
    const val FIXES_108 = "fixes_108"
}

object WhatsNew {
    val releases: List<WhatsNewRelease> = listOf(
        WhatsNewRelease(
            version = "1.0.8",
            items = listOf(
                WhatsNewItem(
                    id = WhatsNewIds.ROUTE_108,
                    title = "YouTube через Cloudflare",
                    text = "Видео не идёт? На вкладке «Ютуб» выберите Cloudflare, подбор не нужен. На ТВ его предложит первая настройка.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть «Ютуб»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.BREAK_108,
                    title = "«Пробить YouTube»",
                    text = "Внизу вкладки «Ютуб» нажмите «Если ничего не помогло». NetFix до 15 минут ищет рабочий вариант, а при неудаче вернёт ваши настройки.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть «Ютуб»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.AI_108,
                    title = "ChatGPT и Gemini одной кнопкой",
                    text = "На телефоне откройте «Настройки» и нажмите «Нейросети». NetFix сам подберёт DNS и покажет, какие сайты открылись.",
                    target = WhatsNewTarget.SettingsTop,
                    openLabel = "Открыть «Настройки»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.SCAN_108,
                    title = "Подбор быстрее",
                    text = "Добавлено больше 30 способов, а сайты и видео проверяются отдельно. Сколько способов проверить, выбираете вы.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть «Ютуб»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.WATCH_108,
                    title = "NetFix следит за YouTube",
                    text = "Если обычный способ стал работать хуже, придёт уведомление. Включите «Автосмену способа», и NetFix сменит его сам.",
                    target = WhatsNewTarget.SettingsLaunch,
                    openLabel = "Открыть настройку"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.SITES_108,
                    title = "Свои сайты и приложения",
                    text = "В «Обходе приложений» появился режим «Все, кроме». В «Сайтах» можно указать, какие адреса не трогать или открывать.",
                    target = WhatsNewTarget.SettingsLaunch,
                    openLabel = "Открыть настройку"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.CODE_108,
                    title = "Способ по QR или коду",
                    text = "Откройте способ и нажмите «Поделиться способом». Свой способ теперь можно изменить и скопировать.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть «Ютуб»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.NEW_YEAR_108,
                    title = "Новогодняя тема",
                    text = "Снег на главном экране, а на телефоне ещё и гирлянда, с 15 декабря по 14 января. Выключить можно в «Настройках».",
                    target = WhatsNewTarget.SettingsLook,
                    openLabel = "Открыть настройку"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.HELP_108,
                    title = "Помощник точнее",
                    text = "Уточняет, что именно не работает, и показывает, что помогло. Отчёт можно сразу отправить в поддержку.",
                    target = WhatsNewTarget.Help,
                    openLabel = "Открыть помощник"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.DNS_108,
                    title = "Запасной DNS",
                    text = "Можно сохранить до пяти своих DNS. Если выбранный замолчит, NetFix возьмёт следующий.",
                    target = WhatsNewTarget.SettingsDns,
                    openLabel = "Открыть настройки DNS"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.FIXES_108,
                    title = "Мелкие исправления",
                    text = "Вкладки стали проще, обход надёжнее запускается после сбоя сети, прокси быстрее меняет молчащий сервер. Появились проверка серверов видео и логи Telegram."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.COMPAT,
                    title = "Нового не видно?",
                    text = "Если вы оставили прежнюю работу сети, часть нового выключена. Откройте «Работа сети» и выберите «Всё новое».",
                    target = WhatsNewTarget.SettingsCompat,
                    openLabel = "Открыть «Работа сети»"
                )
            )
        ),
        WhatsNewRelease(
            version = "1.0.7",
            items = listOf(
                WhatsNewItem(
                    id = WhatsNewIds.PLAY_PROTECT_107,
                    title = "Google Play Защита больше не блокирует NetFix",
                    text = "Обновления, SmartTube и NoDpiTube теперь скачиваются через загрузки Android, поэтому Защита не считает NetFix вредоносным. Установить файл нужно одним нажатием."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.VIDEO_107,
                    title = "Видео YouTube грузится стабильнее",
                    text = "NetFix сам подбирает способ для каждого сервера видео и запоминает его. Если сервер закрыт, YouTube сразу берёт запасной.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть «Ютуб»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.VIDEO_FALLBACK_107,
                    title = "Если видео всё равно не идёт",
                    text = "Помощник может включить «Видео без QUIC»: YouTube будет грузить видео через обычное соединение, где работают способы NetFix. Переключатель есть и в «Тонкой настройке». Ещё помощник и выбор клиента YouTube теперь предлагают NoDpiTube. Это SmartTube со своим обходом блокировок, NetFix скачает его сам. NoDpiTube идёт мимо NetFix, чтобы два обхода не мешали друг другу."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TV_YOUTUBE_107,
                    title = "YouTube на ТВ подбирается сам",
                    text = "На ТВ NetFix сначала предлагает обычный YouTube. Когда вы вернётесь из него, NetFix спросит, идёт ли видео. Если нет, предложит SmartTube, а потом NoDpiTube и скачает их сам. Если обычного YouTube на приставке нет, NetFix сразу предложит SmartTube."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.COMMUNITY_107,
                    title = "Способы от пользователей",
                    text = "Подбор теперь пробует и способы, которые прислали пользователи в чате, если они лучше подходят вашей сети. Загрузчик видео YTDLnis сам добавляется в список NetFix.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть способы"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.SHARE_107,
                    title = "Поделиться способом",
                    text = "Нашли способ, который у вас работает? В его карточке нажмите «Поделиться способом» и отправьте другу в Telegram. Друг нажмёт «Поделиться», выберет NetFix, и способ добавится. Можно и вставить сообщение целиком в поле своего способа.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть способы"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TV_REMOTE_107,
                    title = "Удобнее с пультом",
                    text = "Если на телевизоре стоит обычная версия NetFix, при управлении пультом теперь видно, какая кнопка выбрана. А на ТВ появился быстрый автозапуск: включите NetFix в «Специальных возможностях», и он подключится сразу после включения телевизора. Строка для этого есть в настройках под «Автозапуском». Меню слева можно закрепить, чтобы оно не пряталось: «Настройки», затем «Интерфейс». Стрелка вправо из меню сразу ведёт к содержимому экрана."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.RECONNECT_107,
                    title = "Кнопка «Заново»",
                    text = "Она есть в уведомлении NetFix. Если после пропажи сети YouTube и другие приложения зависли, нажмите её, и обход подключится заново. Открывать NetFix не нужно."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_NO_POPUP,
                    title = "Больше нет окна «некорректные настройки»",
                    text = "Telegram иногда отключал прокси с этим окном, чаще всего при отправке фото и стикеров. Причина найдена по вашим журналам и устранена. Спасибо всем, кто присылал диагностику!",
                    target = WhatsNewTarget.TelegramTab,
                    openLabel = "Открыть «Прокси»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_FAILOVER,
                    title = "Telegram не зависает, если сервер перестал отвечать",
                    text = "Если сервер, через который работает прокси, замолчал, NetFix сам переключается на другой. А если у вас не работает Cloudflare, Telegram за пару секунд уходит на прямой путь, а не висит на «Подключении».",
                    target = WhatsNewTarget.TelegramTab,
                    openLabel = "Открыть «Прокси»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_RECONNECT_107,
                    title = "Кнопка «Переподключить прокси»",
                    text = "Если Telegram завис на «Подключении», на вкладке «Прокси» нажмите «Переподключить прокси». NetFix перезапустит прокси, забудет пути, которые не сработали, и подберёт их заново.",
                    target = WhatsNewTarget.TelegramTab,
                    openLabel = "Открыть «Прокси»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_STALE_PROXY,
                    title = "Подсказка про старый прокси в Telegram",
                    text = "Если в Telegram остался старый прокси NetFix, вкладка «Прокси» подскажет, как его убрать, а помощник «Telegram не подключается» сразу предложит подключить заново. После переустановки той же версии ключ прокси остаётся прежним.",
                    target = WhatsNewTarget.TelegramTab,
                    openLabel = "Открыть «Прокси»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.CLEAN_UPDATE,
                    title = "Обновление без переустановки",
                    text = "Раньше после обновления иногда ничего не работало, пока не переустановишь NetFix. Теперь он сам убирает устаревшие данные, а ваши способы, список приложений и настройки остаются."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.AI_DNS,
                    title = "Ваш DNS для ChatGPT и Gemini",
                    text = "Если вы выбрали DNS внутри NetFix, ChatGPT и Gemini теперь сначала спрашивают его. Проверка DNS честнее: ChatGPT отмечается рабочим, только если открываются адреса его приложения, а для Gemini видно, что проверить нужно в самом приложении.",
                    target = WhatsNewTarget.SettingsDns,
                    openLabel = "Открыть настройки DNS"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.FIXES_107,
                    title = "Мелкие исправления",
                    text = "Обход больше не выключается сам при смене сети. Если Android забрал у NetFix разрешение на VPN, NetFix попросит его снова, а не выключится молча. Исправлены импорт настроек и поворот экрана во время подбора. Telegram стабильнее работает с большими сообщениями. Кнопка «Частный DNS» на многих телефонах открывает сразу нужный экран. Помощник для Telegram в конце предлагает выключить «Экономию батареи». Если выбранный DNS сменил адрес, NetFix найдёт новый."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.COMPAT,
                    title = "Не заработало после обновления?",
                    text = "Если в окне после обновления вы нажали «Пропустить», новое для Telegram выключено. Включите его: «Работа сети», затем «Всё новое».",
                    target = WhatsNewTarget.SettingsCompat,
                    openLabel = "Открыть «Работа сети»"
                )
            )
        ),
        WhatsNewRelease(
            version = "1.0.6",
            items = listOf(
                WhatsNewItem(
                    id = WhatsNewIds.TG_BLOCKS,
                    title = "Telegram работает при новых блокировках",
                    text = "Операторы начали закрывать серверы, через которые работает прокси, и Telegram зависал на «Подключение…». Теперь NetFix подключается к ним по-другому, а если и так закрыто, сам находит рабочий адрес."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_DIRECT,
                    title = "Telegram подключается сразу",
                    text = "При автовыборе адресов DC прокси сначала идёт к Telegram напрямую, как в tg-ws-proxy на компьютере. Вписывать адреса вручную больше не нужно."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_WAKE,
                    title = "Без долгого «Подключение…» после сна",
                    text = "Раньше после блокировки экрана или смены Wi-Fi на мобильную Telegram долго не мог подключиться. Теперь NetFix готовит соединения заранее и помнит, что работает в каждой сети."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TG_DC_ADDRESSES,
                    title = "Адреса Telegram обновляются сами",
                    text = "Если Telegram сменит адреса серверов, NetFix подтянет новые сам, раз в день. Проверить сразу можно кнопкой «Адреса Telegram».",
                    target = WhatsNewTarget.TelegramTab,
                    openLabel = "Открыть «Прокси»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.HELP_TELEGRAM,
                    title = "Помощник лучше чинит Telegram",
                    text = "Новая проблема «Telegram медленно грузит фото и видео». А если не работает YouTube, помощник сначала спросит, нужен ли вам Discord: без него способ находится быстрее.",
                    target = WhatsNewTarget.Help,
                    openLabel = "Открыть помощник"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.FIXES_106,
                    title = "Мелкие исправления",
                    text = "Пинг на главной больше не зависает на «Измеряем», на маленьких экранах надписи не вылезают за края, а проверка способов точнее там, где провайдер мешает открывать сайты."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.COMPAT,
                    title = "Не заработало после обновления?",
                    text = "Если в окне после обновления вы нажали «Пропустить», новое для Telegram выключено. Включите его: «Работа сети», затем «Всё новое».",
                    target = WhatsNewTarget.SettingsCompat,
                    openLabel = "Открыть «Работа сети»"
                )
            )
        ),
        WhatsNewRelease(
            version = "1.0.5",
            items = listOf(
                WhatsNewItem(
                    id = WhatsNewIds.AI_APPS,
                    title = "ChatGPT и Gemini без VPN",
                    text = "Больше никаких «недоступно в вашей стране». ChatGPT и Gemini уже в списке NetFix, нужный DNS он подставляет сам. Просто включите NetFix.",
                    target = WhatsNewTarget.SettingsLaunch,
                    openLabel = "Открыть настройку"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.VIDEO_START,
                    title = "Видео YouTube стартует быстрее",
                    text = "Раньше YouTube мог секунды ждать заблокированный сервер видео. Теперь NetFix сразу говорит ему взять другой, а зависшее видео сам перезапускает."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.HELP,
                    title = "Помощник починит сам",
                    text = "Что-то не работает? Нажмите «?» и выберите, что именно. NetFix проверит сеть и предложит решение по шагам. Не помогло, вернёт как было. Не справился, соберёт отчёт для поддержки.",
                    target = WhatsNewTarget.Help,
                    openLabel = "Открыть помощник"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.CLOUDFLARE,
                    title = "Discord больше не замирает",
                    text = "Оператор обрывал Discord, ChatGPT и другие сайты на Cloudflare через пару секунд. Теперь NetFix сам находит адрес, который не тормозят, и запоминает его для каждой сети."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.SECURE_DNS,
                    title = "YouTube открывается с любым DNS",
                    text = "Оператор подменяет ответы DNS 1.1.1.1 и 8.8.8.8, и YouTube из-за этого не открывался. NetFix получает настоящие адреса сам, ничего включать не нужно.",
                    target = WhatsNewTarget.SettingsDns,
                    openLabel = "Открыть DNS"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.SCAN,
                    title = "Способ выбирается по видео",
                    text = "Подбор проверяет, как грузится настоящее видео YouTube, а не только сайт. Появились новые способы для серверов видео. С SmartTube проверяются и его серверы.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть способы"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.YOUTUBE_APP,
                    title = "Любое приложение YouTube",
                    text = "SmartTube, ReVanced, NewPipe или другое: кнопка YouTube на главной откроет ваше приложение, а NetFix сам добавит его в список. Там же ссылки, где их скачать.",
                    target = WhatsNewTarget.SettingsLaunch,
                    openLabel = "Открыть настройку"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TELEGRAM,
                    title = "Telegram стабильнее",
                    text = "Если прокси завис, NetFix перезапустит его сам. Если порт занят другим приложением, возьмёт свободный.",
                    target = WhatsNewTarget.SettingsCompat,
                    openLabel = "Открыть настройки"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.BATTERY,
                    title = "Меньше расход батареи",
                    text = "Когда экран выключен, прокси Telegram не держит лишние соединения, а анимации не работают в фоне. Сообщения приходят так же."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.DISCORD,
                    title = "Discord с голосом",
                    text = "Включите «Проверять Discord», и NetFix подберёт способ, при котором работают и чат, и голосовые.",
                    target = WhatsNewTarget.SettingsLaunch,
                    openLabel = "Открыть настройку"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TUNNEL_DNS,
                    title = "Проверка DNS",
                    text = "Нажмите на значок рядом с DNS и увидите, какие сервисы с ним открываются и как быстро он отвечает. Добавлены WLRus и Bezmezhau, нерабочие DNS убраны.",
                    target = WhatsNewTarget.SettingsDns,
                    openLabel = "Открыть DNS"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.CF_SERVERS,
                    title = "Серверы для Telegram",
                    text = "Во вкладке «Прокси» видно, какие серверы Cloudflare для Telegram работают и как быстро. Лучший можно закрепить.",
                    target = WhatsNewTarget.None
                ),
                WhatsNewItem(
                    id = WhatsNewIds.TV,
                    title = "Удобнее на ТВ-приставке",
                    text = "Помощник, выбор плеера и проверка DNS управляются пультом. Отчёт в поддержку отправляется с телефона по QR-коду."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.COMPAT,
                    title = "Можно вернуть как было",
                    text = "Если после обновления что-то сломалось, выберите прошлую версию в «Работе сети», и всё заработает как раньше.",
                    target = WhatsNewTarget.SettingsCompat,
                    openLabel = "Открыть «Работа сети»"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.ROOT,
                    title = "Без VPN на телефонах с root",
                    text = "С root NetFix может работать без значка VPN. Включается в «Тонкой настройке».",
                    target = WhatsNewTarget.SettingsCompat,
                    openLabel = "Открыть настройки"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.SORTING,
                    title = "Сортировка способов",
                    text = "Способы можно сортировать как удобно: по работе, YouTube, Discord или задержке.",
                    target = WhatsNewTarget.YoutubeTab,
                    openLabel = "Открыть способы"
                ),
                WhatsNewItem(
                    id = WhatsNewIds.BACKUP,
                    title = "Перенос настроек",
                    text = "«Экспорт всех данных» сохраняет не только способы, но и список приложений, DNS и выбор YouTube. Удобно при переустановке."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.HOME,
                    title = "Главный экран",
                    text = "Видно, через какую сеть работает NetFix. На Xiaomi и Realme есть подсказка про «Сетевой ассистент»."
                ),
                WhatsNewItem(
                    id = WhatsNewIds.POLISH,
                    title = "Мелкие улучшения",
                    text = "Плавнее полосы проверки, спокойнее навигация в настройках, понятнее тексты. Если после обновления что-то не так, «Начать с чистого листа» сбросит настройки, а способы останутся."
                )
            )
        )
    )

    fun settingRowFor(id: String): String = when (id) {
        WhatsNewIds.ROOT -> WhatsNewIds.TELEGRAM
        WhatsNewIds.AI_DNS, WhatsNewIds.TUNNEL_DNS -> WhatsNewIds.DNS_108
        else -> id
    }

    fun releaseFor(versionName: String): WhatsNewRelease? = releases.firstOrNull { it.version == versionName }

    private val improvedOnly = setOf(WhatsNewIds.HELP_108, WhatsNewIds.DNS_108, WhatsNewIds.COMPAT)

    fun hasBadge(id: String, versionName: String): Boolean = id !in improvedOnly && isNew(id, versionName)

    fun isNew(id: String, versionName: String): Boolean {
        if (id == WhatsNewIds.WHATS_NEW) return releaseFor(versionName) != null
        val activeReleases = when (versionName) {
            "1.0.5" -> releases.filter { it.version == "1.0.5" }
            "1.0.6" -> releases.filter { it.version == "1.0.6" || it.version == "1.0.5" }
            else -> listOfNotNull(releaseFor(versionName))
        }
        return activeReleases.any { r -> r.items.any { it.id == id } }
    }
}
