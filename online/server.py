"""Private Quizfactory server. Bind to loopback behind an HTTPS proxy."""
import hashlib
import json
import os
import random
import secrets
import sqlite3
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

BANK = json.loads(Path(__file__).with_name("questions.json").read_text())
DB = os.getenv("QUIZ_DB", "quiz.sqlite3")


def require(ok, message="Проверьте данные"):
    if not ok:
        raise ValueError(message)


def play(db, data):
    token = data["token"]
    require(isinstance(token, str) and len(token) == 36)
    uid = hashlib.sha256(token.encode()).hexdigest()
    action = data["action"]
    now = int(time.time())
    db.execute("begin immediate")
    db.execute("delete from rooms where expires <= ?", (now,))
    if action == "restore":
        row = db.execute("select backup from users where id=?", (uid,)).fetchone()
        require(row and row[0], "Нет копии. Проверьте личный код.")
        return {"history": json.loads(row[0])}
    if action == "backup":
        games = data["history"]
        require(isinstance(games, list) and games)
        db.execute("""insert into users(id,backup) values(?,?)
                      on conflict(id) do update set backup=excluded.backup""",
                   (uid, json.dumps(games, ensure_ascii=False)))
        return {"message": "Сохранено игр: " + str(len(games))}
    if action == "rank":
        rows = db.execute("select name,points,id from users where name is not null order by points desc,id")
        return {"ranking": [f"{i}. {name}{' (вы)' if key == uid else ''} · {score}"
                            for i, (name, score, key) in enumerate(rows, 1)]}
    code = data.get("code", "")
    require(isinstance(code, str))
    if action == "create":
        while True:
            code = str(100000 + secrets.randbelow(900000))
            if not db.execute("select 1 from rooms where code=?", (code,)).fetchone():
                break
        room = dict(players={}, questions=random.sample(BANK, 5), started=False)
    else:
        row = db.execute("select state from rooms where code=?", (code,)).fetchone()
        require(row, "Комната не найдена или прошёл час")
        room = json.loads(row[0])
    players = room["players"]
    if action in ("create", "join") and uid not in players:
        require(not room["started"], "Игра уже началась")
        require(len(players) < 6, "Комната заполнена")
        name = data["name"].strip()
        require(0 < len(name) <= 32 and name.isprintable())
        players[uid] = dict(name=name, count=0, score=0)
    require(uid in players, "Вы не в комнате")
    host = next(iter(players)) == uid
    me = players[uid]
    index = min(p["count"] for p in players.values())
    if action == "start":
        require(host and len(players) >= 2, "Дождитесь друга")
        room["started"] = True
    if action == "answer":
        require(room["started"] and index < 5 and me["count"] == data["index"] == index,
                "Ответ уже принят. Обновите игру.")
        choice = data["choice"]
        require(type(choice) is int and choice in range(4))
        me["count"] += 1
        if choice == room["questions"][index][2]:
            me["score"] += 10
        index = min(p["count"] for p in players.values())
        if index == 5:
            for key, p in players.items():
                db.execute("""insert into users(id,name,points) values(?,?,?)
                              on conflict(id) do update set name=excluded.name,
                              points=points+excluded.points""", (key, p["name"], p["score"]))
    if action != "poll":
        db.execute("insert or replace into rooms values(?,?,?)",
                   (code, json.dumps(room), now + 3600))
    result = dict(code=code, host=host, started=room["started"], index=index,
                  players=[p["name"] + (" (вы)" if k == uid else "") +
                           (f" · {p['score']} б." if index == 5 else "")
                           for k, p in sorted(players.items(), key=lambda pair: -pair[1]["score"] if index == 5 else 0)])
    if room["started"] and me["count"] == index < 5:
        result["question"], result["options"], _ = room["questions"][index]
    return result


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        prefix = os.getenv("QUIZ_INVITE")
        outputs = Path(__file__).resolve().parents[1] / "app/build/outputs"
        files = {
            "": (Path(__file__).with_name("invite.html"), "text/html; charset=utf-8"),
            "QR.png": (outputs / "Quizfactory-QR.png", "image/png"),
            "Quizfactory.apk": (outputs / "Quizfactory-Online-Test.apk", "application/vnd.android.package-archive"),
        }
        name = self.path[len(prefix):] if prefix and self.path.startswith(prefix) else None
        if name not in files or not files[name][0].is_file():
            return self.send_error(404)
        path, mime = files[name]
        with path.open("rb") as source:
            self.send_response(200)
            self.send_header("Content-Type", mime)
            self.send_header("Content-Length", str(os.fstat(source.fileno()).st_size))
            self.send_header("Cache-Control", "no-store")
            self.send_header("Referrer-Policy", "no-referrer")
            self.send_header("X-Content-Type-Options", "nosniff")
            if name == "Quizfactory.apk":
                self.send_header("Content-Disposition", 'attachment; filename="Quizfactory.apk"')
            self.end_headers()
            while chunk := source.read(65536):
                self.wfile.write(chunk)

    def do_POST(self):
        status = 200
        try:
            require(self.path == "/play")
            size = int(self.headers["Content-Length"])
            require(0 < size <= 1000000, "Слишком большая копия")
            data = json.loads(self.rfile.read(size))
            with sqlite3.connect(DB) as db:
                result = play(db, data)
        except (ValueError, KeyError, TypeError, AttributeError, RecursionError) as err:
            status = 400
            result = {"error": str(err) if type(err) is ValueError else "Проверьте запрос"}
        except sqlite3.Error:
            status, result = 503, {"error": "Сервер занят"}
        body = json.dumps(result, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


def init(db):
    db.executescript("""
        create table if not exists users(id text primary key,name text,points integer default 0,backup text);
        create table if not exists rooms(code text primary key,state text,expires integer);
    """)


if __name__ == "__main__":
    with sqlite3.connect(DB) as conn:
        init(conn)
    ThreadingHTTPServer(("127.0.0.1", 18766), Handler).serve_forever()
