#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Disposable localhost callbacks for the browser PKCE qualification."""

import argparse
import http.server
import ssl
import threading
import urllib.parse


class Callback(http.server.BaseHTTPRequestHandler):
    def log_message(self, *_args):
        pass  # Authorization codes must not enter the terminal or logs.

    def do_GET(self):
        parsed = urllib.parse.urlsplit(self.path)
        query = urllib.parse.parse_qs(parsed.query, strict_parsing=False)
        if self.headers.get("Host") != self.server.expected_host or query.get("state") != [self.server.expected_state]:
            self.reply(403, "Denied")
            return
        if parsed.path == "/callback":
            code = query.get("code", [""])[0]
            if not code or len(code) > 4096 or not code.isascii() or self.server.code is not None:
                self.reply(400, "Invalid callback")
                return
            self.server.code = code
            self.reply(200, "Authorization received. You may close this tab.")
        elif parsed.path == "/result" and self.server.code is not None:
            code, self.server.code = self.server.code, None
            self.reply(200, code)
        else:
            self.reply(404, "No authorization result")

    def reply(self, status, value):
        payload = value.encode("ascii")
        self.send_response(status)
        self.send_header("Content-Type", "text/plain; charset=us-ascii")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)


def server(host, port, expected_host, state):
    listener = http.server.ThreadingHTTPServer((host, port), Callback)
    listener.expected_host = expected_host
    listener.expected_state = state
    listener.code = None
    return listener


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--cert", required=True)
    parser.add_argument("--key", required=True)
    parser.add_argument("--web-state", required=True)
    parser.add_argument("--desktop-state", required=True)
    args = parser.parse_args()
    web = server("127.0.0.1", 8397, "localhost:8397", args.web_state)
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(args.cert, args.key)
    web.socket = context.wrap_socket(web.socket, server_side=True)
    desktop = server("127.0.0.1", 8398, "127.0.0.1:8398", args.desktop_state)
    threading.Thread(target=web.serve_forever, daemon=True).start()
    print("READY HTTPS-web HTTP-desktop", flush=True)
    try:
        desktop.serve_forever()
    finally:
        web.shutdown()
        desktop.server_close()
        web.server_close()


if __name__ == "__main__":
    main()
