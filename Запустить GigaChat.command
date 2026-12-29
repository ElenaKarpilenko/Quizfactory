#!/bin/zsh
set -o pipefail
cd "${0:A:h}" || exit 1
adb="$HOME/Library/Android/sdk/platform-tools/adb"
for target in -e -d; do
    if "$adb" "$target" get-state >/dev/null 2>&1; then
        "$adb" "$target" reverse tcp:18765 tcp:18765 || exit 1
    fi
done
/usr/bin/osascript -e 'activate' -e 'text returned of (display dialog "Вставьте ключ авторизации GigaChat (⌘V). Сервер использует ключ до закрытия окна." default answer "" with hidden answer buttons {"Отмена", "Запустить"} default button "Запустить" cancel button "Отмена" with title "Quizfactory")' | /usr/bin/python3 -I check_gigachat.py --pipe --serve
