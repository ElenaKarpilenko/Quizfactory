import base64
import binascii
import getpass
import json
import os
import re
import sys
import socket
import ssl
import time
import uuid
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, HTTPSHandler, Request, build_opener


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def read_key():
    if "--pipe" in sys.argv:
        key = sys.stdin.read()
    elif "--input" in sys.argv:
        key = getpass.getpass("Вставьте ключ авторизации и нажмите Enter (ввод скрыт): ")
    else:
        key = os.getenv("GIGACHAT_API_KEY", "")
    key = key.strip().removeprefix("Basic ").strip()
    if not key:
        print("Вставка пустая. Скопируйте ключ авторизации ещё раз.")
        return
    if re.fullmatch(r"[a-fA-F0-9-]{36}", key):
        print("Похоже, это Client ID. Нужен Authorization Key.")
        return
    try:
        decoded = base64.b64decode(key, validate=True)
    except (ValueError, binascii.Error):
        decoded = b""
    client, _, secret = decoded.partition(b":")
    if not client or not secret:
        print("Формат не подходит. Скопируйте только Authorization Key целиком.")
        return
    return key


def authorize(key, opener):
    request = Request(
        "https://ngw.devices.sberbank.ru:9443/api/v2/oauth",
        data=b"scope=GIGACHAT_API_PERS",
        headers={"Authorization": "Basic " + key, "RqUID": str(uuid.uuid4()),
                 "Content-Type": "application/x-www-form-urlencoded", "Accept": "application/json"},
    )
    with opener.open(request, timeout=15) as response:
        return json.load(response)["access_token"]


def available_models(opener, token):
    request = Request("https://api.giga.chat/v1/models",
                      headers={"Authorization": "Bearer " + token, "Accept": "application/json"})
    with opener.open(request, timeout=15) as response:
        names = [item["id"] for item in json.load(response)["data"]]
    models = [name for name in names if name.lower().startswith("gigachat")
              and not any(word in name.lower() for word in ("embed", "vision", "image", "audio"))]
    def priority(name):
        if "lite" in name.lower():
            return 0
        if name in ("GigaChat-2", "GigaChat-3"):
            return 1
        if "pro" in name.lower():
            return 2
        return 3
    return sorted(models, key=priority)


def parse_questions(content):
    decoder = json.JSONDecoder()
    pos = 0
    while pos < len(content):
        if content[pos] not in "[{":
            pos += 1
            continue
        try:
            value, pos = decoder.raw_decode(content, pos)
        except ValueError:
            pos += 1
            continue
        if isinstance(value, dict):
            value = value.get("questions", value.get("quiz", [value]))
        if not isinstance(value, list):
            continue
        for item in value:
            if not isinstance(item, dict):
                continue
            prompt = item.get("question")
            answers = item.get("answers", item.get("options"))
            if not isinstance(prompt, str) or not 1 <= len(prompt.strip()) <= 500:
                continue
            if not isinstance(answers, list) or len(answers) != 4:
                continue
            if not all(isinstance(a, str) and 1 <= len(a.strip()) <= 200 for a in answers):
                continue
            answers = [a.strip() for a in answers]
            if len(set(answers)) != 4:
                continue
            correct = item.get("correct", item.get("correct_answer"))
            if isinstance(correct, str) and correct in answers:
                correct = answers.index(correct)
            if type(correct) is not int or correct not in range(4):
                continue
            yield dict(question=prompt.strip(), answers=answers, correct=correct,
                       explanation=str(item.get("explanation") or "")[:500],
                       fact=str(item.get("fact") or "")[:500])


def request_questions(opener, token, topic, count, model, previous):
    instructions = (
        'Составляй викторины на русском языке. Возвращай только JSON-массив. '
        'Каждый объект имеет поля question (вопрос), answers (четыре разных кратких ответа), '
        'correct (индекс правильного ответа от 0 до 3), explanation и fact (по одному предложению). '
        'Пример элемента: {"question":"Сколько минут в часе?",'
        '"answers":["30","60","45","90"],"correct":1,'
        '"explanation":"Час равен 60 минутам.","fact":"В сутках 24 часа."}.'
    )
    prompt = f"Создай ровно {count} разных вопросов. Тема: {topic}. Верни JSON-массив."
    if previous:
        prompt += " Исключи эти вопросы: " + json.dumps(previous, ensure_ascii=False)
    body = {"model": model, "max_tokens": 3000,
            "messages": [{"role": "system", "content": instructions},
                         {"role": "user", "content": prompt}]}
    request = Request("https://api.giga.chat/v1/chat/completions",
                      data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
                      headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
    with opener.open(request, timeout=100) as response:
        choice = json.load(response)["choices"][0]
    content = choice["message"]["content"]
    if not isinstance(content, str):
        raise ValueError()
    items = list(parse_questions(content))
    print("Ответ модели", model, "символов", len(content), "вопросов", len(items), flush=True)
    return items


def generate(opener, token, topic, count, model):
    questions = []
    previous = []
    for _ in range(count // 5 + 1):
        items = request_questions(opener, token, topic, min(5, count - len(questions)), model, previous)
        for item in items:
            if item["question"] in previous:
                continue
            previous.append(item["question"])
            questions.append(item)
            if len(questions) == count:
                break
        if len(questions) == count:
            break
    if len(questions) != count:
        raise ValueError()
    return {"title": topic, "questions": questions}


class QuizHandler(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.connection.settimeout(10)

    def log_message(self, *args):
        pass

    def do_POST(self):
        if (self.path != "/quiz" or self.headers.get("Host") != "127.0.0.1:18765"
                or self.headers.get("X-Quizfactory") != "1"):
            self.send_error(403)
            return
        try:
            size = int(self.headers.get("Content-Length", "0"))
            if not 0 < size <= 2048:
                raise ValueError()
            data = json.loads(self.rfile.read(size))
            topic = data["topic"].strip()
            count = data["count"]
            if not 1 <= len(topic) <= 80 or count not in (5, 10, 15, 20):
                raise ValueError()
        except (ValueError, KeyError, TypeError, AttributeError):
            self.send_error(400)
            return
        try:
            if time.monotonic() >= self.server.refresh_at:
                self.server.token = authorize(self.server.key, self.server.opener)
                self.server.refresh_at = time.monotonic() + 1500
            if not self.server.models:
                self.server.models = available_models(self.server.opener, self.server.token)
            if not self.server.models:
                self.send_error(503)
                return
            for model in self.server.models[:3]:
                try:
                    quiz = generate(self.server.opener, self.server.token, topic, count, model)
                except ValueError as error:
                    last_error = error
                    continue
                except HTTPError as error:
                    if error.code != 404:
                        raise
                    last_error = error
                else:
                    self.server.models.remove(model)
                    self.server.models.insert(0, model)
                    break
            else:
                raise last_error
            raw = json.dumps(quiz, ensure_ascii=False).encode()
        except HTTPError as error:
            stage = "Авторизация" if error.url.endswith("/oauth") else "Генерация"
            print(f"{stage} — Сбер вернул HTTP {error.code}", flush=True)
            if error.code == 401:
                self.server.refresh_at = 0
            self.send_response(error.code if error.code in (401, 403, 429) else 502)
            self.send_header("X-GigaChat-Status", str(error.code))
            self.send_header("X-GigaChat-Stage", error.url.rsplit("/", 1)[-1])
            self.end_headers()
            return
        except OSError:
            self.send_error(503)
            return
        except (KeyError, ValueError, IndexError, TypeError, AttributeError):
            self.send_error(422)
            return
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)


def check():
    key = read_key()
    if not key:
        return
    try:
        root = Path(__file__).with_name("russian_trusted_root_ca.pem")
        context = ssl.create_default_context(cafile=str(root))
        opener = build_opener(NoRedirect(), HTTPSHandler(context=context))
        token = authorize(key, opener)
        if not token:
            print("Сбер не вернул токен")
            return
        print("Сбер принял ключ")
        if "--serve" in sys.argv:
            with HTTPServer(("127.0.0.1", 18765), QuizHandler) as server:
                server.key = key
                server.token = token
                server.models = []
                server.refresh_at = time.monotonic() + 1500
                server.opener = opener
                print("GigaChat готов. Откройте генератор в Quizfactory. Для остановки нажмите Control+C.")
                try:
                    server.serve_forever()
                except KeyboardInterrupt:
                    pass
    except HTTPError as error:
        print("Ошибка авторизации HTTP", error.code)
    except (URLError, OSError) as error:
        reason = getattr(error, "reason", error) if isinstance(error, URLError) else error
        if isinstance(reason, FileNotFoundError):
            print("Рядом со скриптом нет файла russian_trusted_root_ca.pem")
        elif isinstance(reason, socket.gaierror):
            print("DNS не нашёл адрес Сбера")
        elif isinstance(reason, (TimeoutError, socket.timeout)):
            print("Сбер не ответил за 15 секунд")
        elif isinstance(reason, ssl.SSLCertVerificationError):
            print("Ошибка проверки сертификата", reason.verify_code)
        elif "CERTIFICATE_VERIFY_FAILED" in str(error):
            print("Не удалось проверить сертификат Сбера")
        elif isinstance(reason, ssl.SSLError):
            print("Ошибка защищённого соединения", reason.reason)
        elif isinstance(reason, ConnectionResetError):
            print("Соединение со Сбером прервано")
        elif isinstance(reason, ConnectionRefusedError):
            print("Соединение на порту 9443 отклонено")
        else:
            print("Ошибка сети", type(reason).__name__, getattr(reason, "errno", ""))
    except (ValueError, AttributeError, KeyError):
        print("Неожиданный формат ответа")


if __name__ == "__main__":
    check()
