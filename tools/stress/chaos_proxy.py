#!/usr/bin/env python3
"""Fake network for Layby's stress test: the emulator sends ALL its traffic here (-http-proxy) and this never
connects to any real server. Each connection gets, at random from a seed: refused, slow (2-10 s) then closed,
cut mid-way, an HTTP error (401, 404, 429, 500), an empty or broken body, fields missing or null, or a hang.
So no real server, statistics, purchase or email is ever reached. Usage: chaos_proxy.py PORT SEED LOGFILE"""
import random, socket, sys, threading, time

PORT, SEED, LOG = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
rnd = random.Random(SEED)
lock = threading.Lock()
counts = {}

BODIES = [b"", b"{", b"null", b"[]", b"{}", b'{"events":null}', b'{"data":[{"name":null,"url":null}]}',
          b"<rss><channel><item><title>", b"#EXTM3U\n#EXTINF:-1,\n", b"\x00\xff\xfe garbage", b'{"ok":true,"code":null}',
          b'[{"stationuuid":null,"name":"","url_resolved":"http://"}]', b"<html><body>error</body></html>",
          b'{"until":"not a date","forever":"yes","member":7}', b'{"count":"12","items":"none"}',
          b"[" + b",".join([b'{"name":"x","url":"http://a/b.m3u8"}'] * 20000) + b"]"]
CAPTIVE = b"<!doctype html><html><head><title>Wi-Fi login</title></head><body><form>Accept the terms</form></body></html>"

def pick():
    with lock:
        k = rnd.choices(["refuse", "slow", "cut", "status", "body", "hang", "captive"], [18, 18, 14, 24, 14, 6, 6])[0]
        counts[k] = counts.get(k, 0) + 1
        return k, rnd.randint(2, 10), rnd.choice([400, 401, 403, 404, 408, 429, 500, 502, 503]), rnd.choice(BODIES)

def handle(c):
    try:
        c.settimeout(30)
        head = c.recv(4096)
        kind, delay, status, body = pick()
        target = head.split(b"\r\n", 1)[0][:120].decode("latin-1", "replace")
        with open(LOG, "a") as f: f.write(f"{time.strftime('%H:%M:%S')} {kind} {status} {target}\n")
        if kind == "refuse": return
        if kind == "slow": time.sleep(delay); return
        if kind == "hang": time.sleep(15 + rnd.random() * 10); return
        if kind == "captive":
            # "Connected" network that answers every request with its login page (status 200).
            if head.startswith(b"CONNECT"): c.sendall(b"HTTP/1.1 200 Connection established\r\n\r\n" + CAPTIVE)
            else: c.sendall(b"HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: %d\r\n\r\n" % len(CAPTIVE) + CAPTIVE)
            return
        if kind == "cut":
            if head.startswith(b"CONNECT"): c.sendall(b"HTTP/1.1 200 Connection established\r\n\r\n"); time.sleep(rnd.random()); c.sendall(b"\x16\x03\x01\x00")
            else: c.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 5000\r\n\r\n{\"partial\":")
            return
        if head.startswith(b"CONNECT"):
            # An HTTPS client sees the proxy refuse with this status (no server behind it).
            c.sendall(b"HTTP/1.1 %d Error\r\nContent-Length: 0\r\n\r\n" % status); return
        code = status if kind == "status" else 200
        extra = b"Retry-After: %d\r\n" % rnd.randint(0, 120) if code == 429 and rnd.random() < 0.5 else b""
        c.sendall(b"HTTP/1.1 %d X\r\nContent-Type: application/json\r\n%sContent-Length: %d\r\n\r\n" % (code, extra, len(body)) + body)
    except Exception:
        pass
    finally:
        try: c.close()
        except Exception: pass

s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("127.0.0.1", PORT)); s.listen(200)
def stats():
    while True:
        time.sleep(30)
        with lock, open(LOG + ".counts", "w") as f: f.write(repr(counts))
threading.Thread(target=stats, daemon=True).start()
while True:
    c, _ = s.accept()
    threading.Thread(target=handle, args=(c,), daemon=True).start()
