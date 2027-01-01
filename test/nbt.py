"""Reads and writes the files the game saves with a world. Only what playtest.py needs: no arrays of bytes."""
import gzip, struct
from pathlib import Path

NUMBERS = {1: '>b', 2: '>h', 3: '>i', 4: '>q', 5: '>f', 6: '>d'}
ARRAYS = {11: '>i', 12: '>q'}


class Num(float):
    """A number of a given kind: Num.byte(1)."""

    def __new__(cls, kind, value):
        made = super().__new__(cls, value)
        made.kind, made.value = kind, value
        return made


def byte(value):
    return Num(1, value)


def long(value):
    return Num(4, value)


def double(value):
    return Num(6, value)


class Ints(list):
    """An array, where a plain list is a list of tags."""


def kind_of(value):
    if isinstance(value, Num):
        return value.kind
    return 3 if isinstance(value, int) else 8 if isinstance(value, str) else 10 if isinstance(value, dict) else 11 if isinstance(value, Ints) else 9


def _text(text):
    raw = text.encode()
    return struct.pack('>H', len(raw)) + raw


def _pack(value):
    kind = kind_of(value)
    if kind in NUMBERS:
        return struct.pack(NUMBERS[kind], getattr(value, 'value', value))
    if kind == 8:
        return _text(value)
    if kind == 10:
        return b''.join(bytes([kind_of(part)]) + _text(name) + _pack(part) for name, part in value.items()) + b'\0'
    if kind == 11:
        return struct.pack(f'>i{len(value)}i', len(value), *value)
    return bytes([kind_of(value[0]) if value else 0]) + struct.pack('>i', len(value)) + b''.join(map(_pack, value))


def write(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(b'\x0a\0\0' + _pack(value)))


def read(path):
    """As plain Python: every number is a number, every array a list."""
    raw, at = gzip.decompress(Path(path).read_bytes()), 0

    def take(form):
        nonlocal at
        found = struct.unpack_from(form, raw, at)[0]
        at += struct.calcsize(form)
        return found

    def text():
        nonlocal at
        size = take('>H')
        at += size
        return raw[at - size:at].decode('utf-8', 'replace')

    def value(kind):
        if kind in NUMBERS:
            return take(NUMBERS[kind])
        if kind == 7:
            return [take('>b') for _ in range(take('>i'))]
        if kind == 8:
            return text()
        if kind in ARRAYS:
            return [take(ARRAYS[kind]) for _ in range(take('>i'))]
        if kind == 9:
            inner = take('>b')
            return [value(inner) for _ in range(take('>i'))]
        found = {}
        while inner := take('>b'):
            name = text()
            found[name] = value(inner)
        return found

    kind = take('>b')
    text()
    return value(kind)
