import http.client
import json
import tempfile
import threading
import unittest
from pathlib import Path
from unittest.mock import patch
from http.server import ThreadingHTTPServer

import app


class ExpenseApiTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.database_path = Path(self.temp_dir.name) / "api.sqlite3"
        self.database_patch = patch.object(app, "DATABASE_PATH", self.database_path)
        self.database_patch.start()
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), app.ExpenseTrackerHandler)
        self.server_thread = threading.Thread(target=self.server.serve_forever)
        self.server_thread.start()
        self.connection = http.client.HTTPConnection(
            "127.0.0.1", self.server.server_address[1], timeout=3
        )

    def tearDown(self):
        self.connection.close()
        self.server.shutdown()
        self.server.server_close()
        self.server_thread.join()
        self.database_patch.stop()
        self.temp_dir.cleanup()

    def request_json(self, method, path, body=None):
        encoded_body = json.dumps(body) if body is not None else None
        self.connection.request(
            method,
            path,
            body=encoded_body,
            headers={"Content-Type": "application/json"},
        )
        response = self.connection.getresponse()
        payload = json.loads(response.read())
        return response.status, payload

    def test_api_create_filter_update_delete_and_input_validation(self):
        transaction = {
            "amount": 20000,
            "type": "INCOME",
            "category": "Salary",
            "date": "2026-12-01",
            "description": "Monthly pay",
        }
        status, created = self.request_json("POST", "/api/transactions", transaction)
        self.assertEqual(201, status)
        transaction_id = created["transaction"]["id"]

        status, month_result = self.request_json("GET", "/api/transactions?month=2026-12")
        self.assertEqual(200, status)
        self.assertEqual(1, len(month_result["transactions"]))

        status, invalid = self.request_json(
            "POST", "/api/transactions", {**transaction, "amount": 0}
        )
        self.assertEqual(400, status)
        self.assertIn("Amount", invalid["error"])

        status, updated = self.request_json(
            "PUT",
            f"/api/transactions/{transaction_id}",
            {**transaction, "amount": 21000},
        )
        self.assertEqual(200, status)
        self.assertEqual(21000, updated["transaction"]["amount"])

        status, deleted = self.request_json(
            "DELETE", f"/api/transactions/{transaction_id}"
        )
        self.assertEqual(200, status)
        self.assertTrue(deleted["deleted"])


class ExpenseStoreTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.database_path = Path(self.temp_dir.name) / "test.sqlite3"
        self.database_patch = patch.object(app, "DATABASE_PATH", self.database_path)
        self.database_patch.start()
        app.connect_database().close()

    def tearDown(self):
        self.database_patch.stop()
        self.temp_dir.cleanup()

    def test_income_and_expense_totals_can_be_summarized_from_saved_rows(self):
        app.save_transaction({
            "amount": 20000,
            "type": "INCOME",
            "category": "Salary",
            "date": "2026-12-01",
        })
        app.save_transaction({
            "amount": 5000,
            "type": "EXPENSE",
            "category": "Food",
            "date": "2026-12-02",
        })

        rows = app.get_transactions("2026-12")
        income = sum(row["amount"] for row in rows if row["type"] == "INCOME")
        expenses = sum(row["amount"] for row in rows if row["type"] == "EXPENSE")

        self.assertEqual(20000, income)
        self.assertEqual(5000, expenses)
        self.assertEqual(15000, income - expenses)

    def test_update_changes_existing_transaction(self):
        transaction = app.save_transaction({
            "amount": 100,
            "type": "EXPENSE",
            "category": "Food",
            "date": "2026-12-02",
            "description": "lunch",
        })

        updated = app.save_transaction({
            "amount": 125,
            "type": "EXPENSE",
            "category": "Food",
            "date": "2026-12-03",
            "description": "dinner",
        }, transaction["id"])

        self.assertEqual(125, updated["amount"])
        self.assertEqual("2026-12-03", updated["date"])
        self.assertEqual("dinner", updated["description"])
        self.assertEqual(1, len(app.get_transactions()))

    def test_delete_removes_existing_transaction(self):
        transaction = app.save_transaction({
            "amount": 10,
            "type": "EXPENSE",
            "category": "Food",
            "date": "2026-12-02",
        })

        app.delete_transaction(transaction["id"])

        self.assertEqual([], app.get_transactions())

    def test_invalid_amount_and_category_are_rejected(self):
        invalid_amount = {
            "amount": 0,
            "type": "INCOME",
            "category": "Salary",
            "date": "2026-12-01",
        }
        invalid_category = {
            "amount": 100,
            "type": "INCOME",
            "category": "Food",
            "date": "2026-12-01",
        }

        with self.assertRaises(ValueError):
            app.normalize_transaction(invalid_amount)
        with self.assertRaises(ValueError):
            app.normalize_transaction(invalid_category)

    def test_month_filter_excludes_other_months(self):
        for transaction_date in ("2026-12-31", "2027-01-01"):
            app.save_transaction({
                "amount": 50,
                "type": "EXPENSE",
                "category": "Food",
                "date": transaction_date,
            })

        december = app.get_transactions("2026-12")

        self.assertEqual(["2026-12-31"], [row["date"] for row in december])

    def test_month_filter_rejects_malformed_month(self):
        with self.assertRaises(ValueError):
            app.get_transactions("2026-13")


if __name__ == "__main__":
    unittest.main()
