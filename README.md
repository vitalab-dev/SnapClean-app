# SnapClean

[English ↓](#english)

Лёгкий офлайн-менеджер и автоочистка временных скриншотов для Android на **Kotlin**, **Jetpack Compose** и **Material 3**.

- **100% офлайн** — без разрешения на интернет (`INTERNET` отсутствует), без рекламы, трекеров и подписки
- **3 вкладки с таймерами** — «Новые», «На удаление» (с обратным отсчётом) и «Оставлены»
- **Быстрые таймеры** — `1 ч`, `1 д`, `3 д`, `7 д`, «Оставить» и массовый выбор
- **Безопасное удаление пачкой** — только с системным подтверждением `MediaStore.createDeleteRequest()` (без `MANAGE_EXTERNAL_STORAGE`)
- **Сценарий для чатов и ИИ** — приём `image/*` через системное «Поделиться» и кнопка «Поделиться и удалить позже»
- **Мгновенная карточка после скриншота** — опциональный плавающий оверлей поверх окон или уведомление с кнопками таймера
- **Ежедневные напоминания** — через WorkManager (по желанию), если накопились просроченные скриншоты
- **Гибкое оформление** — системная/светлая/тёмная темы, 6 цветовых акцентов, интерфейс **RU / EN** и счётчик освобождённого места

## Скриншоты

### Светлая тема

<p align="center">
  <img src="screenshots/01-main-light.jpg" width="31%" alt="Главный экран — светлая тема" />
  <img src="screenshots/02-scheduled-light.jpg" width="31%" alt="На удаление — светлая тема" />
  <img src="screenshots/03-settings-light.jpg" width="31%" alt="Настройки — светлая тема" />
</p>

### Тёмная тема

<p align="center">
  <img src="screenshots/04-main-dark.jpg" width="31%" alt="Главный экран — тёмная тема" />
  <img src="screenshots/05-scheduled-dark.jpg" width="31%" alt="На удаление — тёмная тема" />
  <img src="screenshots/06-settings-dark.jpg" width="31%" alt="Настройки — тёмная тема" />
</p>

## Установка и обновления

1. Скачай последний подписанный APK (`SnapClean-v*.apk`) в разделе [Releases](https://github.com/vitalab-dev/snapclean-app/releases).
2. При желании проверь контрольную сумму по файлу `SHA256SUMS`.
3. Для автоматических обновлений можно добавить ссылку `https://github.com/vitalab-dev/snapclean-app` в **Obtainium**.

## Информация

- **Package ID:** `dev.vitalab.snapclean`
- **Минимальная версия Android:** Android 10 (API 29)
- **Политика конфиденциальности:** https://vitalab-dev.github.io/snapclean-privacy/
- **Разработчик:** `vitalab-dev` (`vitalab.dev@gmail.com`) · [Telegram](https://t.me/vitalab_dev)
- **Лицензия:** MIT

## English

**SnapClean** is a lightweight, 100% offline Android screenshot manager and expiration cleaner built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

- **100% offline** — no `INTERNET` permission, no ads, trackers, analytics, or subscriptions
- **Three tabs** — New, Scheduled (with countdown and expired badge), and Kept
- **Quick expiration timers** — `1 h`, `1 d`, `3 d`, `7 d`, Keep, and multi-select batch actions
- **Safe batch delete** — always uses Android's `MediaStore.createDeleteRequest()` confirmation dialog (no `MANAGE_EXTERNAL_STORAGE`)
- **Share-to-clean workflow** — accepts `ACTION_SEND` `image/*` and offers an in-app "Share & delete later" action
- **Instant post-screenshot triage** — optional floating overlay card or heads-up notification with quick timer buttons
- **Optional daily reminders** via WorkManager when expired screenshots pile up
- **Customization** — System/Light/Dark themes, 6 accent colors, **EN / RU** language switch, and total space freed counter · **MIT License** · **Android 10+**

Download the latest signed APK + `SHA256SUMS` from [Releases](https://github.com/vitalab-dev/snapclean-app/releases) (or track updates in **Obtainium**).  
Privacy Policy: https://vitalab-dev.github.io/snapclean-privacy/
