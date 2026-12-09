# LinkUnzip support

Upstream: https://github.com/CincaAlex/LinkUnzip (GPL-3.0-or-later), browser extension plus an optional Windows helper. This app does **not** ship or install that extension/helper. CEdiNeuro implements the same selective-read idea natively in `remote_zip` for one ZIP link.

## What works

```text
load_tools group=core
remote_zip action=inspect url=https://example.com/big.zip
remote_zip action=extract url=https://example.com/big.zip entry=path/inside.zip/file.bin out=remote/file.bin
```

The ZIP index is read from the end of the file with a tail Range request, then the central directory. Only the selected entry's local header and compressed bytes are fetched. The entry is inflated (stored or deflate), checked for size and CRC-32, and only then written.

## Limits

- server must answer **206 Partial Content** and report the total size;
- only stored and deflate entries;
- no password/ZipCrypto/WinZip AES, no nested ZIP extraction, no RAR/7z;
- no multi-disk or self-extracting archives;
- max 64 MB output and max 8 MB central directory;
- no preview UI, no image grid, no resume, no parallel spans;
- output path is project-relative; unsafe entry names are reduced to a basename.

The upstream browser extension has a whole UI, previews, parallel spans, resume, nested ZIPs and passwords; this tool is deliberately smaller and refuses what it cannot verify.
