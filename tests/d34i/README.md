# D34.1.I isolated benchmark

Use a disposable checkout with Python 3.14 and assertions enabled. Historical
responses are not distributed. Replay requires locally generated inputs.
Do not dispatch live requests without explicit authorization.

Run `python -B verify.py --contracts-only` for offline checks. The panel fixture generator
is in `panel/prepare.py`. Run only against a disposable reactor copy.
