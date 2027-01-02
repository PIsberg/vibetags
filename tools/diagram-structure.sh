#!/bin/sh
# Canonical structural fingerprint of the code-karta SVGs under a directory: per file, the
# sorted multiset of <title> elements (node identity plus kind, e.g. "WriteCache [CLASS]").
#
# Why structure and not bytes: code-karta 0.5.0 still places the nodes of the two largest
# diagrams (the processor's and the rendering layer's) differently on NTFS and ext4; the other
# three came out byte-identical on both (2027-01-02). The title set - which types exist, and as
# what kind - is the same on both, and is exactly what an architecture drift gate exists to pin.
# Since 0.5.0 it includes nested types and the sequence diagram's participants. Edges and member
# signatures are NOT covered by this fingerprint; a change visible only there will not fail the
# gate. A code-karta release that draws all five alike would allow a byte-level comparison.
#
# Usage: sh tools/diagram-structure.sh docs/diagrams/codekarta
set -eu
dir="$1"
find "$dir" -name '*.svg' | LC_ALL=C sort | while IFS= read -r f; do
  echo "== $f"
  # grep exits 1 on zero matches; an SVG with no titles is a valid (empty) contribution.
  grep -o '<title>[^<]*</title>' "$f" | LC_ALL=C sort || true
done
