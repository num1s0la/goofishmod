# Goofish BL Flag

An LSPosed module for **Goofish / Xianyu** (`com.taobao.idlefish`) that tells you when a listing mentions an unlocked bootloader, root or a custom ROM. Handy when you buy second-hand phones and want to know whether the bootloader is already open.

Модуль LSPosed для **Goofish (Xianyu)**: сообщает, что в объявлении упоминается открытый загрузчик, root или кастомная прошивка.

## Features / Возможности

- **Listing check.** Opening an item shows a "bootloader unlocked 🔓" popup if the listing data mentions it.
- **Multi-language keywords.** English, Chinese, Russian, Japanese, Korean: unlocked BL, 解BL, root, Magisk, KernelSU, SukiSU, ReSukiSU, BakaSU, APatch, custom ROM, 刷机, 官改, разблокированный загрузчик, кастомная прошивка and more. Simple negations ("no root", "未root") are skipped.
- **Copy link button.** A 🔗 button at the bottom of the item screen copies `https://www.goofish.com/item?id=...` without using Goofish's own share flow.

---

- **Проверка объявления.** При открытии товара показывается плашка «bootloader unlocked 🔓», если в данных объявления есть нужные слова.
- **Ключевые слова на разных языках**: английский, китайский, русский, японский, корейский. Простые отрицания («no root», «未root», «без рута») пропускаются.
- **Кнопка копирования ссылки** 🔗 внизу экрана товара, без встроенной кнопки «Поделиться».

## Install / Установка

1. Download the APK from [Releases](../../releases) and install it.
2. LSPosed → Modules → enable **Goofish BL Flag**.
3. In the scope select **only Goofish**.
4. Force stop Goofish and open it again.

1. Скачай APK из [Releases](../../releases) и установи.
2. LSPosed → Модули → включи **Goofish BL Flag**.
3. В области действия отметь **только Goofish**.
4. Принудительно останови Goofish и открой заново.

No reboot is needed. Перезагрузка не нужна.

## How it works / Как это работает

The module runs inside the Goofish process only. It hooks the app's network layer (`MtopResponse.getBytedata`) and reads listing data the app has already received. Keywords are matched against text values, not against keys or links. It also hooks `Activity.onResume` to draw the copy button and show the popup.

- It does not touch system partitions, other apps or your account.
- It has no network access and sends nothing anywhere.
- To remove it, disable the module in LSPosed and restart Goofish.

Модуль работает только внутри процесса Goofish. Он перехватывает сетевой слой приложения и читает данные объявлений, которые приложение уже получило. Системные разделы, другие приложения и аккаунт он не трогает, в интернет ничего не отправляет. Чтобы убрать, выключи модуль в LSPosed и перезапусти Goofish.

## Limitations / Ограничения

- Search feeds often don't contain the full description, so the popup usually appears when you open an item, not in the list.
- Matching is keyword-based, so false positives and misses are possible. The popup shows the matched keyword.
- Built for Goofish `7.28.40`. App updates may require changes.

- В списке выдачи часто нет полного описания, поэтому плашка обычно появляется при открытии товара.
- Поиск идёт по ключевым словам, возможны ложные срабатывания и пропуски. Плашка показывает найденное слово.
- Сделано под Goofish `7.28.40`. После обновления приложения могут понадобиться правки.

## Customize / Настройка

Edit `app/src/main/java/dev/blflag/Hook.java`:

- `PATTERNS`: keyword list (regular expressions, case-insensitive).
- `DEBUG_HIT`: set to `false` to hide the matched keyword in the popup.
- `bottomMargin` in `attachCopyButton`: moves the 🔗 button up or down.

## Build / Сборка

Open the project in Android Studio and run Build → Build APK, or push to GitHub: the workflow in `.github/workflows/main.yml` builds the APK and publishes it as an artifact.

Откройте проект в Android Studio и соберите APK, либо запушьте в GitHub: workflow в `.github/workflows/main.yml` соберёт APK сам.

## Disclaimer / Отказ от ответственности

This is an unofficial project and is not affiliated with Alibaba, Goofish or Xianyu. It is provided as is, without warranty. Use it at your own risk and in line with the app's terms.

Неофициальный проект, не связан с Alibaba, Goofish и Xianyu. Предоставляется «как есть», без гарантий. Используйте на свой риск.
