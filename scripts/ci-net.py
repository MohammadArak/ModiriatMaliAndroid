#!/usr/bin/env python3
"""Network helper for the self-hosted runner, standard library only.

  ci-net.py probe HOST:PORT        prints "http", "socks" or "none"
  ci-net.py fetch URL SHA256 OUT   downloads through $PROXY_MODE/$PROXY_HOST/$PROXY_PORT

Google hosts are blocked from some regions, so the runner may need a local proxy.
Both HTTP CONNECT and SOCKS5 proxies are supported without extra packages.
"""
import hashlib
import http.client
import os
import socket
import ssl
import struct
import sys
from urllib.parse import urlsplit

PROBE_HOST = "dl.google.com"
TIMEOUT = 30


def _recv_exact(sock, size):
    data = b""
    while len(data) < size:
        chunk = sock.recv(size - len(data))
        if not chunk:
            raise OSError("proxy closed the connection")
        data += chunk
    return data


def http_tunnel(proxy_host, proxy_port, host, port):
    sock = socket.create_connection((proxy_host, proxy_port), timeout=TIMEOUT)
    sock.sendall(f"CONNECT {host}:{port} HTTP/1.1\r\nHost: {host}:{port}\r\n\r\n".encode())
    response = b""
    while b"\r\n\r\n" not in response:
        chunk = sock.recv(4096)
        if not chunk:
            raise OSError("proxy closed the connection")
        response += chunk
    status = response.split(b"\r\n", 1)[0].split()
    if len(status) < 2 or status[1] != b"200":
        sock.close()
        raise OSError(f"HTTP CONNECT refused: {response.splitlines()[0]!r}")
    return sock


def socks_tunnel(proxy_host, proxy_port, host, port):
    sock = socket.create_connection((proxy_host, proxy_port), timeout=TIMEOUT)
    sock.sendall(b"\x05\x01\x00")
    if _recv_exact(sock, 2) != b"\x05\x00":
        sock.close()
        raise OSError("SOCKS5 proxy requires authentication or is not SOCKS5")
    name = host.encode()
    sock.sendall(b"\x05\x01\x00\x03" + bytes([len(name)]) + name + struct.pack(">H", port))
    reply = _recv_exact(sock, 4)
    if reply[1] != 0:
        sock.close()
        raise OSError(f"SOCKS5 connect failed with code {reply[1]}")
    atyp = reply[3]
    skip = {1: 4, 4: 16}.get(atyp)
    if skip is None:
        skip = _recv_exact(sock, 1)[0]
    _recv_exact(sock, skip + 2)
    return sock


def open_socket(host, port):
    mode = os.environ.get("PROXY_MODE", "")
    if mode in ("http", "socks"):
        proxy = (os.environ["PROXY_HOST"], int(os.environ["PROXY_PORT"]))
        tunnel = http_tunnel if mode == "http" else socks_tunnel
        return tunnel(*proxy, host, port)
    return socket.create_connection((host, port), timeout=TIMEOUT)


class TunnelledHTTPSConnection(http.client.HTTPSConnection):
    def connect(self):
        raw = open_socket(self.host, self.port)
        self.sock = ssl.create_default_context().wrap_socket(raw, server_hostname=self.host)


def probe(target):
    host, _, port = target.rpartition(":")
    for mode, tunnel in (("http", http_tunnel), ("socks", socks_tunnel)):
        try:
            tunnel(host, int(port), PROBE_HOST, 443).close()
            return mode
        except (OSError, ValueError):
            continue
    return "none"


def fetch(url, expected_sha256, out_path):
    parts = urlsplit(url)
    for _ in range(5):
        conn = TunnelledHTTPSConnection(parts.hostname, parts.port or 443, timeout=300)
        conn.request("GET", parts.path + (f"?{parts.query}" if parts.query else ""), headers={"User-Agent": "ci-net"})
        response = conn.getresponse()
        if response.status in (301, 302, 303, 307, 308):
            parts = urlsplit(response.getheader("Location"))
            conn.close()
            continue
        if response.status != 200:
            sys.exit(
                f"Download failed: HTTP {response.status} for {url}. Google blocks some regions; "
                "make sure the runner proxy (workflow input 'proxy') is running."
            )
        data = response.read()
        break
    else:
        sys.exit(f"Too many redirects for {url}")
    actual = hashlib.sha256(data).hexdigest()
    if actual != expected_sha256:
        sys.exit(f"Checksum mismatch for {url}: {actual}")
    with open(out_path, "wb") as handle:
        handle.write(data)


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "probe":
        print(probe(sys.argv[2]))
    elif len(sys.argv) == 5 and sys.argv[1] == "fetch":
        fetch(sys.argv[2], sys.argv[3], sys.argv[4])
    else:
        sys.exit(__doc__)
