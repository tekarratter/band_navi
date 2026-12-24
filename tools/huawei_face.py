"""Trial: put a Band_Navi picture into a Huawei watch face (.hwt), to install with Gadgetbridge.

    python huawei_face.py info  template.hwt
    python huawei_face.py make  template.hwt picture.png out.hwt [--record N] [--clear-others]
    python huawei_face.py test

It needs a face as a template, one you made or may change; none comes with this project. The picture
must be as large as the one it replaces, or a whole number of times larger. Nothing here signs a face:
a band that asks for Huawei's signature refuses the result. Not tried on a band yet.

File layout, all numbers little-endian. A .hwt is a zip; its member com.huawei.watchface is the face
itself or again a zip with one .bin:
    u16 version, u16 layout length, u32 map length, u32 body length + 8, u32 unknown
    layout | map: (u32 offset, u32 size) per record, offsets from 8 | 8 bytes unknown | records
A picture record: 45 23 88 88, u16 width, u16 height, BGRA pixels; a run of one colour is
89 67 45 23, the colour, u32 count.
"""
import io
import struct
import sys
import zipfile
import zlib

FACE = 'com.huawei.watchface'
PICTURE = b'\x45\x23\x88\x88'
RUN = b'\x89\x67\x45\x23'


class FaceError(Exception):
    pass


# --- pictures

def encode(width, height, pixels):
    """pixels: BGRA bytes, row by row."""
    if len(pixels) != width * height * 4:
        raise FaceError('wrong number of pixels')
    out = bytearray(PICTURE + struct.pack('<HH', width, height))
    i, count = 0, width * height
    while i < count:
        colour = pixels[4 * i:4 * i + 4]
        j = i + 1
        while j < count and pixels[4 * j:4 * j + 4] == colour:
            j += 1
        # A pixel that looks like the run mark must be written as a run.
        if j - i > 3 or colour == RUN:
            out += RUN + colour + struct.pack('<I', j - i)
        else:
            out += colour * (j - i)
        i = j
    return bytes(out)


def decode(record):
    """(width, height, BGRA bytes), or None when the record is no picture."""
    if len(record) < 8 or record[:4] != PICTURE:
        return None
    width, height = struct.unpack_from('<HH', record, 4)
    want, out, at = width * height * 4, bytearray(), 8
    while len(out) < want:
        four = record[at:at + 4]
        if len(four) < 4:
            raise FaceError('picture ends early')
        at += 4
        if four == RUN:
            if at + 8 > len(record):
                raise FaceError('picture ends early')
            count = struct.unpack_from('<I', record, at + 4)[0]
            if not 0 < count <= (want - len(out)) // 4:
                raise FaceError('bad run in a picture')
            out += record[at:at + 4] * count
            at += 8
        else:
            out += four
    return width, height, bytes(out)


def read_png(data):
    """(width, height, BGRA bytes) of an 8-bit RGB or RGBA PNG without interlace."""
    if data[:8] != b'\x89PNG\r\n\x1a\n':
        raise FaceError('not a PNG')
    at, packed, head = 8, b'', None
    while at + 8 <= len(data):
        size, kind = struct.unpack_from('>I4s', data, at)
        part = data[at + 8:at + 8 + size]
        if kind == b'IHDR':
            head = struct.unpack('>IIBBBBB', part)
        elif kind == b'IDAT':
            packed += part
        at += 12 + size
    if head is None or head[2] != 8 or head[3] not in (2, 6) or head[6] != 0:
        raise FaceError('the PNG must be 8-bit RGB or RGBA, not interlaced')
    width, height, step = head[0], head[1], 3 if head[3] == 2 else 4
    raw, stride = zlib.decompress(packed), width * step
    if len(raw) != height * (stride + 1):
        raise FaceError('the PNG is damaged')
    before, out = bytearray(stride), bytearray()
    for y in range(height):
        start = y * (stride + 1)
        way, row = raw[start], bytearray(raw[start + 1:start + 1 + stride])
        for x in range(stride):
            a = row[x - step] if x >= step else 0
            b = before[x]
            c = before[x - step] if x >= step else 0
            if way == 1:
                add = a
            elif way == 2:
                add = b
            elif way == 3:
                add = (a + b) // 2
            elif way == 4:
                p = a + b - c
                near = min((abs(p - a), 0, a), (abs(p - b), 1, b), (abs(p - c), 2, c))
                add = near[2]
            else:
                add = 0
            row[x] = (row[x] + add) & 255
        for x in range(0, stride, step):
            out += bytes((row[x + 2], row[x + 1], row[x], row[x + 3] if step == 4 else 255))
        before = row
    return width, height, bytes(out)


def fit(picture, width, height):
    """The picture in the wanted size: as it is, or a whole number of times smaller."""
    w, h, pixels = picture
    times = w // width
    if times < 1 or (w, h) != (width * times, height * times):
        raise FaceError('the picture is %dx%d; it must be %dx%d or a whole number of times larger'
                        % (w, h, width, height))
    if times == 1:
        return pixels
    out, area = bytearray(), times * times
    for y in range(height):
        for x in range(width):
            for c in range(4):
                total = 0
                for dy in range(times):
                    start = 4 * ((y * times + dy) * w + x * times) + c
                    total += sum(pixels[start:start + 4 * times:4])
                out.append((total + area // 2) // area)
    return bytes(out)


# --- the face

class Face:
    def __init__(self, data):
        if len(data) < 24:
            raise FaceError('the face is too short')
        self.version, layout, table, body, self.unknown = struct.unpack_from('<HHIII', data, 0)
        start = 16 + layout + table + 8
        if table % 8 or start > len(data) or start + body - 8 != len(data):
            raise FaceError('unknown face layout: the lengths do not fit')
        self.layout = data[16:16 + layout]
        self.gap = data[start - 8:start]
        self.records, expected = [], 8
        for at in range(16 + layout, 16 + layout + table, 8):
            offset, size = struct.unpack_from('<II', data, at)
            if offset != expected:
                raise FaceError('unknown face layout: the records do not follow each other')
            self.records.append(data[start + offset - 8:start + offset - 8 + size])
            expected += size
        if expected != body:
            raise FaceError('unknown face layout: bytes left after the records')

    def pack(self):
        table, offset = b'', 8
        for r in self.records:
            table += struct.pack('<II', offset, len(r))
            offset += len(r)
        return (struct.pack('<HHIII', self.version, len(self.layout), len(table), offset, self.unknown)
                + self.layout + table + self.gap + b''.join(self.records))

    def sizes(self):
        """(record, width, height) of every picture."""
        return [(i, *struct.unpack_from('<HH', r, 4)) for i, r in enumerate(self.records)
                if len(r) >= 8 and r[:4] == PICTURE]


def rewrite(archive, change):
    """The same zip with its face changed. change: bytes of the face -> bytes."""
    out, found = io.BytesIO(), 0
    with zipfile.ZipFile(io.BytesIO(archive)) as source, zipfile.ZipFile(out, 'w') as target:
        for item in source.infolist():
            data = source.read(item)
            if item.filename.split('/')[-1] == FACE:
                found += 1
                data = inner(data, change)
            target.writestr(item, data)
    if found != 1:
        raise FaceError('%d members named %s, expected one' % (found, FACE))
    return out.getvalue()


def inner(data, change):
    if not zipfile.is_zipfile(io.BytesIO(data)):
        return change(data)
    out, found = io.BytesIO(), 0
    with zipfile.ZipFile(io.BytesIO(data)) as source, zipfile.ZipFile(out, 'w') as target:
        for item in source.infolist():
            part = source.read(item)
            if item.filename.endswith('.bin'):
                found += 1
                part = change(part)
            target.writestr(item, part)
    if found != 1:
        raise FaceError('%d .bin files inside the face, expected one' % found)
    return out.getvalue()


def make(archive, png, record=None, clear=False):
    """(new .hwt, record replaced, its width, its height)"""
    picture, done = read_png(png), []

    def change(data):
        face = Face(data)
        sizes = face.sizes()
        if not sizes:
            raise FaceError('no pictures of the known kind in this face')
        chosen = max(sizes, key=lambda s: s[1] * s[2]) if record is None else next(
            (s for s in sizes if s[0] == record), None)
        if chosen is None:
            raise FaceError('record %d is not a picture' % record)
        index, width, height = chosen
        face.records[index] = encode(width, height, fit(picture, width, height))
        if clear:
            for i, w, h in sizes:
                if i != index:
                    face.records[i] = encode(w, h, bytes(4 * w * h))
        done.append(chosen)
        return face.pack()

    return (rewrite(archive, change), *done[0])


# --- checks without a band

def write_png(width, height, rgba, ways=(0,)):
    """For the checks: a PNG whose rows use the given filters in turn."""
    stride, before, raw = width * 4, bytes(width * 4), b''
    for y in range(height):
        row, way = rgba[y * stride:(y + 1) * stride], ways[y % len(ways)]
        line = bytearray()
        for x in range(stride):
            a = row[x - 4] if x >= 4 else 0
            b = before[x]
            c = before[x - 4] if x >= 4 else 0
            p = a + b - c
            pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
            paeth = a if pa <= pb and pa <= pc else b if pb <= pc else c
            line.append((row[x] - (0, a, b, (a + b) // 2, paeth)[way]) & 255)
        raw += bytes((way,)) + bytes(line)
        before = row

    def part(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    return (b'\x89PNG\r\n\x1a\n' + part(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))
            + part(b'IDAT', zlib.compress(raw)) + part(b'IEND', b''))


def test():
    def check(name, good):
        print('ok  ' if good else 'FAIL', name)
        if not good:
            raise SystemExit(1)

    def refused(name, call):
        try:
            call()
        except FaceError:
            return check(name, True)
        check(name, False)

    w, h = 194, 368
    noisy = bytes((x * 7 + y * 3 + c * 50) & 255 for y in range(h) for x in range(w) for c in range(4))
    flat = bytes((0, 0, 0, 255)) * (w * h)
    marks = RUN * 5 + bytes((1, 2, 3, 4)) + RUN + bytes((9, 9, 9, 9)) * 3 + bytes((8, 8, 8, 8)) * 4
    check('noisy picture comes back', decode(encode(w, h, noisy)) == (w, h, noisy))
    check('flat picture comes back', decode(encode(w, h, flat)) == (w, h, flat))
    check('flat picture is small', len(encode(w, h, flat)) == 20)
    check('pixels like the run mark come back', decode(encode(len(marks) // 4, 1, marks))[2] == marks)
    refused('cut picture is refused', lambda: decode(encode(w, h, noisy)[:-4]))

    rgba = bytes(v for i in range(0, len(noisy), 4) for v in (noisy[i + 2], noisy[i + 1], noisy[i], noisy[i + 3]))
    check('PNG with every row filter', read_png(write_png(w, h, rgba, (0, 1, 2, 3, 4))) == (w, h, noisy))
    refused('no PNG is refused', lambda: read_png(b'GIF89a'))
    twice = b''.join(b''.join(noisy[4 * (y * w + x):][:4] * 2 for x in range(w)) * 2 for y in range(h))
    check('twice as large fits', fit((2 * w, 2 * h, twice), w, h) == noisy)
    refused('another shape is refused', lambda: fit((200, 368, bytes(200 * 368 * 4)), w, h))

    face = Face.__new__(Face)
    face.version, face.unknown, face.layout, face.gap = 1, 7, b'layout!', b'12345678'
    small = bytes((5, 6, 7, 255)) * 400
    face.records = [encode(20, 20, small), b'something else', encode(w, h, flat)]
    plain = face.pack()
    check('face unchanged when repacked', Face(plain).pack() == plain)
    refused('cut face is refused', lambda: Face(plain[:-1]))

    def zipped(members):
        out = io.BytesIO()
        with zipfile.ZipFile(out, 'w') as z:
            for name, data in members:
                z.writestr(name, data)
        return out.getvalue()

    png = write_png(w, h, rgba, (4,))
    for name, data in (('plain', plain), ('zip in zip', zipped([('watchface.bin', plain), ('x.txt', b'x')]))):
        archive = zipped([('description.xml', b'<HwTheme/>'), (FACE, data), ('preview/cover.jpg', b'jpg')])
        made, index, gw, gh = make(archive, png)
        got = []
        rewrite(made, lambda d: got.append(Face(d)) or d)
        check(name + ': largest picture replaced', (index, gw, gh) == (2, w, h)
              and decode(got[0].records[2]) == (w, h, noisy))
        check(name + ': the rest kept', got[0].records[:2] == face.records[:2] and got[0].layout == face.layout
              and got[0].gap == face.gap and got[0].unknown == 7)
        with zipfile.ZipFile(io.BytesIO(made)) as z:
            check(name + ': other files kept', z.namelist() == ['description.xml', FACE, 'preview/cover.jpg']
                  and z.read('preview/cover.jpg') == b'jpg')
        got.clear()
        rewrite(make(archive, png, None, True)[0], lambda d: got.append(Face(d)) or d)
        check(name + ': others cleared', decode(got[0].records[0]) == (20, 20, bytes(1600))
              and got[0].records[1] == b'something else')
    refused('no picture in that record', lambda: make(archive, png, 1))
    refused('zip without a face', lambda: make(zipped([('a', b'b')]), png))
    print('ALL PASSED')


def main(args):
    if args == ['test']:
        return test()
    if len(args) == 2 and args[0] == 'info':
        def show(data):
            face = Face(data)
            print('version %d, %d records, layout %d bytes' % (face.version, len(face.records), len(face.layout)))
            for i, w, h in face.sizes():
                print('record %d: %dx%d, %d bytes' % (i, w, h, len(face.records[i])))
            return data
        with open(args[1], 'rb') as f:
            rewrite(f.read(), show)
        return None
    clear = '--clear-others' in args
    args = [a for a in args if a != '--clear-others']
    record = None
    if '--record' in args[:-1]:
        at = args.index('--record')
        record = int(args[at + 1])
        del args[at:at + 2]
    if len(args) != 4 or args[0] != 'make':
        raise SystemExit(__doc__)
    if args[3] == args[1]:
        raise SystemExit('The new face must not replace the template.')
    with open(args[1], 'rb') as f, open(args[2], 'rb') as p:
        made, index, w, h = make(f.read(), p.read(), record, clear)
    with open(args[3], 'wb') as f:
        f.write(made)
    print('record %d (%dx%d) replaced, %d KB: %s' % (index, w, h, len(made) // 1024, args[3]))


if __name__ == '__main__':
    try:
        main(sys.argv[1:])
    except (FaceError, OSError, ValueError, zipfile.BadZipFile) as e:
        raise SystemExit('Failed: %s' % e)
