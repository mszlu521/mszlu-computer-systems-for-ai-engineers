import json
from dataclasses import dataclass


@dataclass(frozen=True)
class Ticket:
    id: str
    status: str


class TicketStore:
    """Single-threaded in-memory exercise answer; rebuild a consistent snapshot."""
    def __init__(self, tickets=()):
        self._commit(tickets)

    def _commit(self, tickets):
        items = tuple(tickets)
        index = {}
        for ticket in items:
            if (not isinstance(ticket, Ticket) or not isinstance(ticket.id, str)
                    or not ticket.id.strip() or ticket.status not in ("open", "closed")):
                raise ValueError("ticket needs a non-blank ID and open/closed status")
            if ticket.id in index:
                raise ValueError("duplicate ticket ID: " + ticket.id)
            index[ticket.id] = ticket
        self._items, self._by_id = items, index

    def snapshot(self):
        return self._items

    def find(self, ticket_id):
        return self._by_id.get(ticket_id)

    def add(self, ticket):
        self._commit((*self._items, ticket))

    def update(self, ticket):
        if not isinstance(ticket, Ticket) or ticket.id not in self._by_id:
            raise ValueError("unknown ticket ID")
        self._commit(ticket if old.id == ticket.id else old for old in self._items)

    def delete(self, ticket_id):
        if ticket_id not in self._by_id:
            return False
        self._commit(old for old in self._items if old.id != ticket_id)
        return True


def build_records(size):
    records = [{"id": f"T-{index:05d}"} for index in range(size)]
    return records, build_index(records)


def build_index(records):
    by_id = {}
    for record in records:
        if record["id"] in by_id:
            raise ValueError(f"duplicate ticket ID: {record['id']}")
        by_id[record["id"]] = record
    return by_id


def find_linear(records, target):
    for checks, record in enumerate(records, start=1):
        if record["id"] == target:
            return record, checks
    return None, len(records)


def find_indexed(by_id, target):
    return by_id.get(target), 1


def report(size):
    records, by_id = build_records(size)
    targets = {
        "first": records[0]["id"],
        "middle": records[size // 2]["id"],
        "last": records[-1]["id"],
        "missing": "T-MISSING",
    }
    return [
        {
            "size": size,
            "query": label,
            "list_checks": find_linear(records, target)[1],
            "map_lookups": find_indexed(by_id, target)[1],
        }
        for label, target in targets.items()
    ]


if __name__ == "__main__":
    for size in (10, 100, 1000, 10000):
        for result in report(size):
            print(json.dumps(result, ensure_ascii=False))
