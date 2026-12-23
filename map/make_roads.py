"""Turns an OpenStreetMap extract (.osm.pbf) into the small roads file Band_Navi draws from.

usage: python make_roads.py roads.bin Saigon.osm.pbf baria.json ...
.json files are Overpass answers to: way[highway](south,west,north,east); out tags geom;
Data (c) OpenStreetMap contributors, ODbL.

roads.bin, big endian:
  "BNR1", int cells, then per cell (sorted by key): int key, int offset, int count
  int names, then per name: UTF (short length + bytes)
  way refs, per cell: int offset of each way
  ways: byte class, short maxspeed (0 unknown), byte oneway, int name (-1 none), short points,
        then points as int lat, int lon in 1e-6 degrees
Offsets count from the start of the file. A cell is 0.005 degrees square: key = row * 100000 + col.
"""
import json
import re
import struct
import sys
import zlib

CLASSES = {
    'motorway': 0, 'motorway_link': 0, 'trunk': 0, 'trunk_link': 0,
    'primary': 1, 'primary_link': 1, 'secondary': 1, 'secondary_link': 1,
    'tertiary': 2, 'tertiary_link': 2,
    'unclassified': 3, 'residential': 3, 'living_street': 3,
}
CELL = 5000  # 1e-6 degrees


def varint(b, i):
    r = s = 0
    while True:
        c = b[i]
        i += 1
        r |= (c & 127) << s
        if c < 128:
            return r, i
        s += 7


def fields(b):
    i, n = 0, len(b)
    while i < n:
        k, i = varint(b, i)
        t = k & 7
        if t == 0:
            v, i = varint(b, i)
        elif t == 2:
            ln, i = varint(b, i)
            v = b[i:i + ln]
            i += ln
        elif t == 1:
            v = b[i:i + 8]
            i += 8
        else:
            v = b[i:i + 4]
            i += 4
        yield k >> 3, v


def packed(b):
    out = []
    r = s = 0
    for c in b:
        if c < 128:
            out.append(r | c << s)
            r = s = 0
        else:
            r |= (c & 127) << s
            s += 7
    return out


def deltas(b):
    out = []
    a = 0
    for v in packed(b):
        a += (v >> 1) ^ -(v & 1)
        out.append(a)
    return out


def blocks(path):
    with open(path, 'rb') as f:
        while True:
            head = f.read(4)
            if len(head) < 4:
                return
            h = dict(fields(f.read(struct.unpack('>I', head)[0])))
            blob = dict(fields(f.read(h[3])))
            if h[1] == b'OSMData':
                yield blob[1] if 1 in blob else zlib.decompress(blob[3])


def way(tags, pts):
    cls = CLASSES.get(tags.get('highway', ''))
    if cls is None:
        return None
    speed = re.match(r'\d+$', tags.get('maxspeed', ''))
    one = tags.get('oneway', '')
    return (cls, int(speed[0]) if speed else 0,
            1 if one in ('yes', '1', 'true') else 2 if one == '-1' else 0,
            tags.get('name') or tags.get('ref') or '', pts)


def from_json(src):
    with open(src, encoding='utf-8') as f:
        for e in json.load(f)['elements']:
            w = way(e.get('tags', {}), [(round(p['lat'] * 1e6), round(p['lon'] * 1e6))
                                        for p in e.get('geometry', []) if p])
            if w:
                yield w


def from_pbf(src):
    ways = []
    node_blocks = []
    for data in blocks(src):
        strings, groups, gran, lat0, lon0 = [], [], 100, 0, 0
        for k, v in fields(data):
            if k == 1:
                strings = [s for _, s in fields(v)]
            elif k == 2:
                groups.append(v)
            elif k == 17:
                gran = v
            elif k == 19:
                lat0 = v
            elif k == 20:
                lon0 = v
        for g in groups:
            for k, v in fields(g):
                if k == 2:
                    d = dict(fields(v))
                    node_blocks.append((d[1], d[8], d[9], gran, lat0, lon0))
                elif k == 1:
                    raise SystemExit('plain nodes are not supported')
                elif k == 3:
                    d = dict(fields(v))
                    if 2 not in d or 8 not in d:
                        continue
                    tags = {strings[a].decode(): strings[b].decode()
                            for a, b in zip(packed(d[2]), packed(d[3]))}
                    w = way(tags, deltas(d[8]))
                    if w:
                        ways.append(w)
    need = {n for w in ways for n in w[4]}
    where = {}
    for ids, lats, lons, gran, lat0, lon0 in node_blocks:
        for i, a, o in zip(deltas(ids), deltas(lats), deltas(lons)):
            if i in need:
                where[i] = ((lat0 + gran * a) // 1000, (lon0 + gran * o) // 1000)

    for w in ways:
        yield w[:4] + ([where[r] for r in w[4] if r in where],)


def main(dst, sources):
    ways = [w for s in sources for w in (from_json if s.endswith('.json') else from_pbf)(s)]
    names, order = {}, []
    body, cells = bytearray(), {}
    kept = 0
    for cls, speed, one, name, pts in ways:
        if len(pts) < 2:
            continue
        if name and name not in names:
            names[name] = len(order)
            order.append(name.encode())
        at = len(body)
        body += struct.pack('>BHBiH', cls, min(speed, 999), one, names[name] if name else -1, len(pts))
        for p in pts:
            body += struct.pack('>ii', *p)
        kept += 1
        seen = set()
        for (a1, o1), (a2, o2) in zip(pts, pts[1:]):
            for r in range(min(a1, a2) // CELL, max(a1, a2) // CELL + 1):
                for c in range(min(o1, o2) // CELL, max(o1, o2) // CELL + 1):
                    seen.add(r * 100000 + c)
        for key in seen:
            cells.setdefault(key, []).append(at)
    table = b''.join(struct.pack('>H', len(n)) + n for n in order)
    refs_at = 8 + 12 * len(cells) + 4 + len(table)
    body_at = refs_at + 4 * sum(map(len, cells.values()))
    index, refs = bytearray(), bytearray()
    for key in sorted(cells):
        index += struct.pack('>iii', key, refs_at + len(refs), len(cells[key]))
        for at in cells[key]:
            refs += struct.pack('>i', body_at + at)
    with open(dst, 'wb') as f:
        f.write(b'BNR1' + struct.pack('>i', len(cells)) + index + struct.pack('>i', len(order))
                + table + refs + body)


main(sys.argv[1], sys.argv[2:])
