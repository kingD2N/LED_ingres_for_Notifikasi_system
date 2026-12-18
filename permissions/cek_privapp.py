#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
#
# Penjaga build (dipanggil addons.mk): izin privileged yang diminta app priv-app ingres tapi
# belum ada di daftar privapp-permissions. ROM dengan ro.control_privapp_permissions=enforce
# bootloop karena itu (system_server berhenti di PermissionService.onSystemReady).
#
# Pakai: cek_privapp.py <frameworks/base/core/res/AndroidManifest.xml> <privapp.xml> <AndroidManifest app>...
# Keluaran: "paket:izin" yang kurang, dipisah spasi. Kosong = aman (juga bila file tidak terbaca).
# Hanya modul re (tanpa pyexpat), supaya jalan juga di python3 prebuilt saat kati membaca produk.
import re
import sys

COMMENT = re.compile(r"<!--.*?-->", re.S)
TAG = r"<{}\b([^>]*)>"


def read(path):
    with open(path, encoding="utf-8") as f:
        return COMMENT.sub("", f.read())


def attr(body, name):
    m = re.search(r"\b" + re.escape(name) + r'\s*=\s*"([^"]*)"', body)
    return m.group(1) if m else None


def privileged(framework):
    out = set()
    for body in re.findall(TAG.format("permission"), read(framework)):
        lv = (attr(body, "android:protectionLevel") or "").split("|")
        if "privileged" in lv or "signatureOrSystem" in lv:
            out.add(attr(body, "android:name"))
    return out


def allowlist(path):
    allow = {}
    for pkg, inner in re.findall(r'<privapp-permissions\b[^>]*\bpackage\s*=\s*"([^"]*)"[^>]*>(.*?)</privapp-permissions>',
                                 read(path), re.S):
        allow.setdefault(pkg, set()).update(attr(b, "name") for b in re.findall(TAG.format("permission"), inner))
    return allow


def main(argv):
    if len(argv) < 4:
        return
    try:
        priv = privileged(argv[1])
        allow = allowlist(argv[2])
        missing = set()
        for m in argv[3:]:
            s = read(m)
            pkg = attr(re.search(TAG.format("manifest"), s).group(1), "package")
            for body in re.findall(TAG.format("uses-permission"), s):
                name = attr(body, "android:name")
                if name in priv and name not in allow.get(pkg, set()):
                    missing.add(pkg + ":" + name)
        print(" ".join(sorted(missing)))
    except Exception:
        # Jangan menggagalkan build karena file tidak terbaca; penjaga ini hanya pelengkap.
        print("")


if __name__ == "__main__":
    main(sys.argv)
