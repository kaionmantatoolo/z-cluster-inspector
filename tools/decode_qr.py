#!/usr/bin/env python3
"""Reassemble offline ZCQR1 pages from a local UTF-8 text file."""
import argparse
import base64
import gzip
import hashlib
import io
import json
import re
from pathlib import Path

def decode(pages):
    matches = re.findall(r"ZCQR1 ([0-9a-f]{64}) (\d+)/(\d+)\s+([A-Za-z0-9_-]+)", pages)
    if not matches:
        raise ValueError("No QR pages found")
    digest, _, total, _ = matches[0]
    total = int(total)
    if not 1 <= total <= 2000:
        raise ValueError("Invalid total")
    chunks = {}
    for h, i, n, chunk in matches:
        i = int(i)
        if h != digest or int(n) != total or not 1 <= i <= total or len(chunk) > 640:
            raise ValueError("Mixed or invalid QR pages")
        if i in chunks and chunks[i] != chunk:
            raise ValueError("Conflicting duplicate page")
        chunks[i] = chunk
    if len(chunks) != total:
        raise ValueError(f"Missing pages: {sorted(set(range(1, total+1)) - chunks.keys())}")
    encoded = "".join(chunks[i] for i in range(1, total+1))
    with gzip.GzipFile(fileobj=io.BytesIO(base64.urlsafe_b64decode(encoded + "=" * (-len(encoded) % 4)))) as f:
        raw = f.read(512 * 1024 + 1)
    if len(raw) > 512 * 1024 or hashlib.sha256(raw).hexdigest() != digest:
        raise ValueError("Size or checksum mismatch")
    return json.loads(raw.decode("utf-8"))

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pages", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.write_text(json.dumps(decode(args.pages.read_text(encoding="utf-8")), ensure_ascii=False, indent=2), encoding="utf-8")
