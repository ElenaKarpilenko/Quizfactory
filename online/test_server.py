import sqlite3
import unittest
import uuid
from server import init, play


class Game(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        init(self.db)
        self.tokens = [str(uuid.uuid4()) for _ in range(3)]
        self.code = self.send(0, "create")["code"]

    def send(self, user, action, **kwargs):
        with self.db:
            return play(self.db, dict(action=action, token=self.tokens[user], name=str(user),
                                      code=getattr(self, "code", ""), **kwargs))

    def test_round(self):
        with self.assertRaises(ValueError):
            self.send(0, "start")
        self.send(1, "join")
        with self.assertRaises(ValueError):
            self.send(1, "start")
        self.send(0, "start")
        with self.assertRaises(ValueError):
            self.send(2, "join")
        for i in range(5):
            self.assertEqual(self.send(0, "poll")["options"], self.send(1, "poll")["options"])
            self.assertNotIn("question", self.send(0, "answer", choice=0, index=i))
            with self.assertRaises(ValueError):
                self.send(0, "answer", choice=0, index=i)
            self.send(1, "answer", choice=1, index=i)
        self.assertEqual(self.send(1, "poll")["index"], 5)
        self.assertEqual(len(self.send(2, "rank")["ranking"]), 2)
        with self.assertRaises(ValueError):
            self.send(1, "answer", choice=1, index=4)

    def test_backup(self):
        games = [{"score": 5}]
        self.send(0, "backup", history=games)
        self.assertEqual(self.send(0, "restore")["history"], games)
        with self.assertRaises(ValueError):
            self.send(1, "restore")
        self.assertFalse(self.send(1, "rank")["ranking"])
