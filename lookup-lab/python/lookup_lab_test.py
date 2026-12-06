import unittest

from lookup_lab import Ticket, TicketStore, build_index, build_records, find_indexed, find_linear


class LookupLabTest(unittest.TestCase):
    def test_store_mutations_preserve_order_index_and_rejected_state(self):
        store = TicketStore([Ticket("T-01", "open"), Ticket("T-02", "open")])
        store.add(Ticket("T-03", "open"))
        before = store.snapshot()
        for bad in (Ticket("T-02", "closed"), Ticket(" ", "open"), Ticket("T-04", "invalid")):
            with self.assertRaises(ValueError):
                store.add(bad)
            self.assertEqual(store.snapshot(), before)
        with self.assertRaises(ValueError):
            store.update(Ticket("T-02", "invalid"))
        with self.assertRaises(ValueError):
            store.update(Ticket("T-99", "closed"))
        self.assertEqual(store.snapshot(), before)
        store.update(Ticket("T-02", "closed"))
        self.assertEqual(store.find("T-02"), Ticket("T-02", "closed"))
        self.assertTrue(store.delete("T-02"))
        self.assertIsNone(store.find("T-02"))
        after_delete = store.snapshot()
        self.assertFalse(store.delete("T-99"))
        self.assertEqual(store.snapshot(), after_delete)
        store.add(Ticket("T-02", "open"))
        self.assertEqual([t.id for t in store.snapshot()], ["T-01", "T-03", "T-02"])
        for ticket in store.snapshot():
            self.assertEqual(store.find(ticket.id), ticket)
        self.assertEqual([t.status for t in before], ["open", "open", "open"])

    def test_store_constructor_copies_input_and_rejects_duplicate(self):
        items = [Ticket("T-01", "open")]
        store = TicketStore(items)
        items.clear()
        self.assertEqual(store.snapshot(), (Ticket("T-01", "open"),))
        with self.assertRaisesRegex(ValueError, "duplicate ticket ID"):
            TicketStore([Ticket("T-01", "open"), Ticket("T-01", "closed")])

    def test_linear_scan_counts_first_middle_last_and_missing(self):
        records, _ = build_records(1000)
        self.assertEqual(find_linear(records, "T-00000")[1], 1)
        self.assertEqual(find_linear(records, "T-00500")[1], 501)
        self.assertEqual(find_linear(records, "T-00999")[1], 1000)
        self.assertEqual(find_linear(records, "T-MISSING"), (None, 1000))

    def test_index_lookup_returns_the_same_record_and_one_lookup(self):
        records, by_id = build_records(1000)
        self.assertIs(find_indexed(by_id, "T-00500")[0], records[500])
        self.assertEqual(find_indexed(by_id, "T-00500")[1], 1)
        self.assertEqual(find_indexed(by_id, "T-MISSING"), (None, 1))

    def test_index_rejects_duplicate_ids(self):
        with self.assertRaisesRegex(ValueError, "duplicate ticket ID"):
            build_index([{"id": "T-1"}, {"id": "T-1"}])


if __name__ == "__main__":
    unittest.main()
