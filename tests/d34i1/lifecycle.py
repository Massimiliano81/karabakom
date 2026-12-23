# SPDX-License-Identifier: Apache-2.0
"""Offline state model only. Run python -B tests/d34i1/lifecycle.py."""
from dataclasses import dataclass, replace
from hashlib import sha256


@dataclass(frozen=True)
class Content:
    contract: str = "v1"
    meaning: str = "original"
    edition: str = "e1"
    owner: str = "provider"


class Registry:
    def __init__(self):
        self.calls = 0
        self.history = {}
        self.active = {}
        self.edition = "e1"

    def intake(self, content, *, allowed=True, online=True, model="m1", complete=False):
        if not allowed or content.edition != self.edition:
            return "denied"
        if content in self.active:
            return self.active[content]
        if any(c == content and state == "rejected"
               for c, state in self.history.values()):
            return "rejected"
        if not complete:
            if not online:
                return "triage"
            self.calls += 1
        # A fixed synthetic selection with no English-3 corroboration.
        targets = ("operation", "field", "English" if complete else model)
        digest = sha256(repr((content, targets)).encode()).hexdigest()
        pin = (len(self.history) + 1, digest)
        self.history[pin] = content, "pending"
        return pin

    def decide(self, pin, actor, *, reject=False, authorized=True, valid=True):
        content, state = self.history.get(pin, (None, None))
        if (state != "pending" or actor == content.owner or not authorized
                or not valid or content.edition != self.edition):
            return False
        self.history[pin] = content, "rejected" if reject else "confirmed"
        if not reject:
            self.active[content] = pin
        return True


def exercise():
    store = Registry()
    item = Content()
    assert store.intake(item, allowed=False) == "denied"
    assert store.intake(item, online=False) == "triage"
    assert store.calls == 0
    pin = store.intake(item)
    assert not store.active
    assert not store.decide(pin, item.owner)
    assert not store.decide(pin, "reader", authorized=False)
    assert not store.decide((pin[0], "changed"), "reviewer")
    assert not store.decide((99, pin[1]), "reviewer")
    assert not store.decide(pin, "reviewer", valid=False)
    assert store.decide(pin, "reviewer")
    # Provider restart, second instance and retry use the same store.
    for model in ("m1", "m2", "m2"):
        assert store.intake(item, online=False, model=model) == pin
    assert store.calls == 1
    assert store.intake(item, allowed=False) == "denied"
    changed = replace(item, contract="v2")
    revision = store.intake(changed)
    assert store.decide(revision, "reviewer", reject=True)
    assert store.intake(changed, model="m2") == "rejected"
    assert store.active == {item: pin}
    corrected = replace(changed, meaning="corrected")
    pending = store.intake(corrected)
    assert store.calls == 3
    store.edition = "e2"
    assert not store.decide(pending, "reviewer")
    assert store.intake(item) == "denied"
    successor = replace(corrected, edition="e2")
    fresh = store.intake(successor, complete=True)
    assert store.decide(fresh, "reviewer")
    del store.active[item]  # Explicit predecessor removed on supersession.
    del store.active[successor]  # Withdrawal.
    assert store.intake(successor, online=False) == "triage"
    assert store.calls == 3
    print("PASS offline lifecycle model, 3 simulated calls")


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Enable assertions")
    exercise()
