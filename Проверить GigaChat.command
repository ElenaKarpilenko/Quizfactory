#!/bin/zsh
set -o pipefail
cd "${0:A:h}" || exit 1
result=$(/usr/bin/osascript -e 'text returned of (display dialog "Вставьте ключ авторизации GigaChat (Authorization Key) с помощью ⌘V. Ключ будет отправлен в Сбер для проверки." default answer "" with hidden answer buttons {"Отмена", "Проверить"} default button "Проверить" cancel button "Отмена" with title "Quizfactory")' | /usr/bin/python3 -I check_gigachat.py --pipe) || exit 1
/usr/bin/osascript -e 'on run argv' -e 'display dialog (item 1 of argv) buttons {"Закрыть"} default button 1 with title "Quizfactory"' -e 'end run' "$result"
