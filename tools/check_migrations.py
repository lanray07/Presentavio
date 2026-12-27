"""Replay production migration statements over populated exported Room schemas."""
import json
from pathlib import Path
import re
import sqlite3

source = Path("app/src/main/java/com/presentavio/Data.kt").read_text(encoding="utf8")


def database(version):
    conn = sqlite3.connect(":memory:")
    path = Path(f"app/schemas/com.presentavio.Studio/{version}.json")
    spec = json.loads(path.read_text(encoding="utf8"))["database"]
    assert spec["version"] == version
    for table in spec["entities"]:
        conn.execute(table["createSql"].replace("${TABLE_NAME}", table["tableName"]))
    return conn


def columns(conn):
    return {row[1]: row[2:] for row in conn.execute("pragma table_info(Entry)")}


for start in (1, 2):
    db = database(start)
    fields = columns(db)
    for index, kind in enumerate(("take", "script", "answer")):
        values = {"id": str(index), "kind": kind, "body": "مرحبا • Hello 終", "duration": 17325}
        data = [values.get(key, {"BLOB": b"\x00\xff", "INTEGER": 12, "REAL": 1.25,
                                 "TEXT": "fixture"}[spec[0]]) for key, spec in fields.items()]
        db.execute("insert into Entry values (" + ",".join("?" * len(data)) + ")", data)
    select = "select " + ",".join(f"`{key}`" for key in fields) + " from Entry order by id"
    original = db.execute(select).fetchall()
    for v in range(start, 3):
        block = source.split(f"val migrate{v}to{v+1} =", 1)[1].split("override fun migrate", 1)[1].split("}", 1)[0]
        statements = re.findall(r'db\.execSQL\("([^"]+)"\)', block)
        assert statements
        for sql in statements:
            db.execute(sql)
        assert columns(db) == columns(database(v + 1))
        assert db.execute(select).fetchall() == original
    assert db.execute("select meta,session,turn,confirmed from Entry").fetchall() == [("", "", 0, 0)] * 3
    assert db.execute("pragma integrity_check").fetchone() == ("ok",)
    print(f"PASS Room {start} to 3, populated SQLite fixture")
