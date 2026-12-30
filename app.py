
from __future__ import annotations

import json
import math
import os
import re
import sqlite3
from contextlib import contextmanager
from datetime import date
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse


ROOT = Path(__file__).resolve().parent
DATABASE_PATH = Path(
    os.environ.get("EXPENSE_TRACKER_DB", str(ROOT / "expense_tracker.sqlite3"))
).expanduser()
HOST = "127.0.0.1"
PORT = int(os.environ.get("EXPENSE_TRACKER_PORT", "8000"))
MAX_BODY_SIZE = 16_384
ALLOWED_TYPES = {"INCOME", "EXPENSE"}
ALLOWED_CATEGORIES = {
    "INCOME": {"Salary", "Business", "Investment", "Gift", "Other"},
    "EXPENSE": {
        "Food",
        "Transport",
        "Shopping",
        "Bills",
        "Health",
        "Entertainment",
        "Other",
    },
}


def connect_database() -> sqlite3.Connection:
    DATABASE_PATH.parent.mkdir(parents=True, exist_ok=True)
    connection = sqlite3.connect(DATABASE_PATH, timeout=10)
    connection.row_factory = sqlite3.Row
    connection.execute(
        """
        CREATE TABLE IF NOT EXISTS transactions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            amount REAL NOT NULL CHECK (amount > 0),
            type TEXT NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
            category TEXT NOT NULL,
            date TEXT NOT NULL,
            description TEXT NOT NULL DEFAULT ''
        )
        """
    )
    return connection


@contextmanager
def database_connection():
    connection = connect_database()
    try:
        with connection:
            yield connection
    finally:
        connection.close()


def normalize_transaction(data: object) -> dict[str, object]:
    if not isinstance(data, dict):
        raise ValueError("Request body must be a JSON object.")

    raw_amount = data.get("amount")
    if isinstance(raw_amount, bool) or not isinstance(raw_amount, (int, float)):
        raise ValueError("Amount must be a number greater than zero.")
    amount = float(raw_amount)
    if not math.isfinite(amount) or amount <= 0:
        raise ValueError("Amount must be a number greater than zero.")

    raw_type = data.get("type")
    if not isinstance(raw_type, str) or raw_type.upper() not in ALLOWED_TYPES:
        raise ValueError("Choose Income or Expense.")
    transaction_type = raw_type.upper()

    category = data.get("category")
    if (
        not isinstance(category, str)
        or category not in ALLOWED_CATEGORIES[transaction_type]
    ):
        raise ValueError("Choose a valid category for this transaction type.")

    raw_date = data.get("date")
    if not isinstance(raw_date, str):
        raise ValueError("Choose a valid transaction date.")
    try:
        parsed_date = date.fromisoformat(raw_date)
    except ValueError as exc:
        raise ValueError("Choose a valid transaction date.") from exc
    if parsed_date.isoformat() != raw_date:
        raise ValueError("Choose a valid transaction date.")

    description = data.get("description", "")
    if not isinstance(description, str) or len(description) > 100:
        raise ValueError("Description must be 100 characters or fewer.")

    return {
        "amount": amount,
        "type": transaction_type,
        "category": category,
        "date": parsed_date.isoformat(),
        "description": description.strip(),
    }


def transaction_json(row: sqlite3.Row) -> dict[str, object]:
    return {
        "id": row["id"],
        "amount": row["amount"],
        "type": row["type"],
        "category": row["category"],
        "date": row["date"],
        "description": row["description"],
    }


def get_transactions(month: str | None = None) -> list[dict[str, object]]:
    query = "SELECT * FROM transactions"
    parameters: tuple[str, ...] = ()
    if month is not None:
        if not re.fullmatch(r"\d{4}-(0[1-9]|1[0-2])", month):
            raise ValueError("Month must use YYYY-MM format.")
        query += " WHERE date >= ? AND date < ?"
        year, month_number = (int(part) for part in month.split("-"))
        if month_number == 12:
            until = f"{year + 1:04d}-01-01"
        else:
            until = f"{year:04d}-{month_number + 1:02d}-01"
        query += " ORDER BY date DESC, id DESC"
        parameters = (f"{month}-01", until)
    else:
        query += " ORDER BY date DESC, id DESC"
    with database_connection() as connection:
        rows = connection.execute(query, parameters).fetchall()
    return [transaction_json(row) for row in rows]


def save_transaction(data: object, transaction_id: int | None = None) -> dict[str, object]:
    transaction = normalize_transaction(data)
    with database_connection() as connection:
        if transaction_id is None:
            cursor = connection.execute(
                """
                INSERT INTO transactions (amount, type, category, date, description)
                VALUES (:amount, :type, :category, :date, :description)
                """,
                transaction,
            )
            saved_id = cursor.lastrowid
        else:
            cursor = connection.execute(
                """
                UPDATE transactions
                SET amount = :amount, type = :type, category = :category,
                    date = :date, description = :description
                WHERE id = :id
                """,
                {**transaction, "id": transaction_id},
            )
            if cursor.rowcount == 0:
                raise LookupError("Transaction not found.")
            saved_id = transaction_id
        row = connection.execute(
            "SELECT * FROM transactions WHERE id = ?", (saved_id,)
        ).fetchone()
    return transaction_json(row)


def delete_transaction(transaction_id: int) -> None:
    with database_connection() as connection:
        cursor = connection.execute(
            "DELETE FROM transactions WHERE id = ?", (transaction_id,)
        )
        if cursor.rowcount == 0:
            raise LookupError("Transaction not found.")


class ExpenseTrackerHandler(BaseHTTPRequestHandler):
    server_version = "ExpenseTrackerWeb/1.0"

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        if parsed.path == "/api/transactions":
            query = parse_qs(parsed.query)
            month_values = query.get("month", [])
            if len(month_values) > 1:
                self.send_json(400, {"error": "Provide at most one month filter."})
                return
            month = month_values[0] if month_values else None
            try:
                self.send_json(200, {"transactions": get_transactions(month)})
            except ValueError as exc:
                self.send_json(400, {"error": str(exc)})
            return

        if parsed.path == "/":
            self.serve_static(ROOT / "index.html")
        elif parsed.path in {"/styles.css", "/app.js"}:
            self.serve_static(ROOT / parsed.path.lstrip("/"))
        else:
            self.send_json(404, {"error": "Not found."})

    def do_POST(self) -> None:
        if urlparse(self.path).path != "/api/transactions":
            self.send_json(404, {"error": "Not found."})
            return
        try:
            saved = save_transaction(self.read_json())
        except json.JSONDecodeError:
            self.send_json(400, {"error": "Request body must contain valid JSON."})
            return
        except ValueError as exc:
            self.send_json(400, {"error": str(exc)})
            return
        self.send_json(201, {"transaction": saved})

    def do_PUT(self) -> None:
        transaction_id = self.transaction_id_from_path()
        if transaction_id is None:
            self.send_json(404, {"error": "Not found."})
            return
        try:
            saved = save_transaction(self.read_json(), transaction_id)
        except json.JSONDecodeError:
            self.send_json(400, {"error": "Request body must contain valid JSON."})
            return
        except ValueError as exc:
            self.send_json(400, {"error": str(exc)})
            return
        except LookupError as exc:
            self.send_json(404, {"error": str(exc)})
            return
        self.send_json(200, {"transaction": saved})

    def do_DELETE(self) -> None:
        transaction_id = self.transaction_id_from_path()
        if transaction_id is None:
            self.send_json(404, {"error": "Not found."})
            return
        try:
            delete_transaction(transaction_id)
        except LookupError as exc:
            self.send_json(404, {"error": str(exc)})
            return
        self.send_json(200, {"deleted": True})

    def transaction_id_from_path(self) -> int | None:
        match = re.fullmatch(r"/api/transactions/(\d+)", urlparse(self.path).path)
        return int(match.group(1)) if match else None

    def read_json(self) -> object:
        raw_length = self.headers.get("Content-Length", "")
        try:
            length = int(raw_length)
        except ValueError as exc:
            raise ValueError("Invalid request body size.") from exc
        if length < 0 or length > MAX_BODY_SIZE:
            raise ValueError("Request body is too large.")
        raw_body = self.rfile.read(length)
        try:
            return json.loads(raw_body)
        except (json.JSONDecodeError, UnicodeDecodeError) as exc:
            raise json.JSONDecodeError("Invalid JSON", "", 0) from exc

    def serve_static(self, path: Path) -> None:
        if not path.is_file():
            self.send_json(404, {"error": "Not found."})
            return
        content_type = {
            ".html": "text/html; charset=utf-8",
            ".css": "text/css; charset=utf-8",
            ".js": "text/javascript; charset=utf-8",
        }.get(path.suffix, "application/octet-stream")
        content = path.read_bytes()
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(content)))
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy", "default-src 'self'; style-src 'self'; script-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'")
        self.end_headers()
        self.wfile.write(content)

    def send_json(self, status_code: int, payload: dict[str, object]) -> None:
        content = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(content)))
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        self.wfile.write(content)

    def log_message(self, format_string: str, *args: object) -> None:
        print(f"{self.address_string()} - {format_string % args}")


def main() -> None:
    with database_connection():
        pass
    server = ThreadingHTTPServer((HOST, PORT), ExpenseTrackerHandler)
    print(f"Expense Tracker web companion running at http://{HOST}:{PORT}")
    print(f"SQLite data file: {DATABASE_PATH}")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopping Expense Tracker web companion.")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
