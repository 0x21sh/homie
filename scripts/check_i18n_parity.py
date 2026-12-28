#!/usr/bin/env python3
"""Report i18n gaps between the EN base catalog (values/) and DE (values-de/).

Usage: python3 scripts/check_i18n_parity.py [--strict-file strings_homie_i18n.xml]
Prints keys missing in DE (translatable only) per file and keys only present in DE.
Exits 1 if any --strict-file has differing key sets.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")


def keys(path):
    if not os.path.exists(path):
        return set()
    out = set()
    for el in ET.parse(path).getroot():
        if el.tag in ("string", "plurals", "string-array") and el.get("translatable") != "false":
            out.add(el.get("name"))
    return out


strict = sys.argv[sys.argv.index("--strict-file") + 1] if "--strict-file" in sys.argv else None
fail = False
total = 0
de_all = set()
for p in glob.glob(os.path.join(RES, "values-de", "*.xml")):
    de_all |= keys(p)
for p in sorted(glob.glob(os.path.join(RES, "values", "*strings*.xml"))):
    name = os.path.basename(p)
    en = keys(p)
    de = keys(os.path.join(RES, "values-de", name))
    missing = sorted(en - de_all)
    extra = sorted(de - en)
    total += len(missing)
    print(f"{name}: en={len(en)} missing_de={len(missing)} only_de={len(extra)}")
    if strict == name and (en != de):
        fail = True
        print("  STRICT mismatch:", sorted(en ^ de))
print("total missing in de:", total)
sys.exit(1 if fail else 0)
